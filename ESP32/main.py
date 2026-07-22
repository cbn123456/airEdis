"""
=============================================================================
飞机机轮温度检测与电子放行系统 v2.1 — ESP32固件
Aircraft Wheel Temperature Detection & Electronic Release System

模块清单（12个模块）:
  01. LED指示灯×2         (GPIO15 WiFi / GPIO2 系统心跳)
  02. 热敏传感器 NTC       (GPIO34 ADC)  - 刹车温度
  03. BMP280 气压传感器     (I2C: SCL=25, SDA=26) - 环境温度/气压/海拔
  04. DHT11 温湿度传感器    (GPIO27)     - 环境温湿度
  05. 雨滴传感器            (GPIO35 ADC)  - 降雨检测
  06. 光敏传感器            (GPIO32 ADC)  - 能见度/光照
  07. 振动传感器            (GPIO14 中断) - 异常振动
  08. 倾斜传感器            (GPIO13 中断) - 机体倾斜
  09. 干簧管传感器          (GPIO12)     - 起落架/舱门状态
  10. 烟雾传感器 MQ-2       (GPIO33 ADC)  - 刹车烟雾
  11. 火焰传感器             (GPIO36 ADC)  - 火情检测
  12. SG90 舵机             (GPIO17 PWM)  - 放行闸门控制
  13. 触摸传感器            (TOUCH0 GPIO4) - 人工认证/确认按钮
  14. 无源蜂鸣器            (GPIO16 PWM)  - 声光告警

注: RFID和OLED模块已移除，使用账号密码登录认证

MQTT数据格式 (JSON):
  {"deviceId":1,"brakeTemp":45.2,"ambientTemp":28.5, ...}
=============================================================================
"""

from machine import Pin, ADC, SoftI2C, PWM, TouchPad, Timer
import time
import network
import dht
import math
import ujson
from simple import MQTTClient
import bmp280
from servo import Servo

# ===================== 系统配置 =====================

DEVICE_ID = 1
FIRMWARE_VERSION = "v2.1.0"

# WiFi
WIFI_SSID = "nova 11 Pro"
WIFI_PASSWORD = "zy708869zxyy"

# MQTT
MQTT_SERVER = "192.168.235.202"
MQTT_PORT = 1883
MQTT_CLIENT_ID = "ESP32-AIRCRAFT-01"
MQTT_USER = "admin"
MQTT_PASSWORD = "zy708869zxyy"

TOPIC_SENSORS = "/collectedData/esp32-01/sensors"
TOPIC_ALERT   = "/alert/esp32-01"
TOPIC_CMD     = "/cmd/esp32-01/control"

# 采集间隔(ms)
SENSOR_INTERVAL = 2000

# ===================== 引脚定义 =====================

LED_WIFI    = Pin(15, Pin.OUT)
LED_STATUS  = Pin(2, Pin.OUT)
BUZZER      = PWM(Pin(16), freq=2000, duty=0)

DHT11_PIN   = Pin(27)
# BMP280 I2C (SCL=25, SDA=26) — 已验证正常
I2C_SCL     = Pin(25)
I2C_SDA     = Pin(26)

ADC_THERMISTOR = Pin(34)
ADC_RAIN    = Pin(35)
ADC_LIGHT   = Pin(32)
ADC_SMOKE   = Pin(33)
ADC_FLAME   = Pin(36)  # 火焰传感器

PIN_VIB     = Pin(14, Pin.IN, Pin.PULL_UP)
PIN_TILT    = Pin(13, Pin.IN, Pin.PULL_UP)
PIN_REED    = Pin(12, Pin.IN, Pin.PULL_UP)

TOUCH_PAD   = TouchPad(Pin(4))

# 舵机
SERVO_PIN   = Pin(17)

# ===================== 全局状态 =====================

vibration_count = 0
touch_last_state = 0
system_uptime = 0
servo_angle = 0        # 0=关闭闸门, 90=打开闸门
buzzer_active = 0
led_color = "GREEN"
threshold = 80.0       # 告警阈值
locked_flag = 1        # 系统锁定 (触摸传感器认证后解锁)
sensor_error_flag = 0
auth_user = ""         # 当前操作员名
mqtt_connected_flag = 0

# MQTT命令响应
cmd_response = None

# ===================== 中断回调 =====================

def vibration_isr(pin):
    global vibration_count
    vibration_count += 1

def tilt_isr(pin):
    pass  # 主循环中直接读取

# ===================== 初始化 =====================

def init_sensors():
    """初始化所有传感器和模块"""
    global servo, dht11, bmp, adc_thermistor
    global adc_rain, adc_light, adc_smoke, adc_flame

    # DHT11
    dht11 = dht.DHT11(DHT11_PIN)

    # BMP280 I2C总线 (SDA=26, SCL=25) — 已验证 0x76
    bmp_i2c = SoftI2C(sda=I2C_SDA, scl=I2C_SCL, freq=100000)
    devs = bmp_i2c.scan()
    print("[I2C-BMP] 扫描: {}".format([hex(d) for d in devs]))
    if 0x76 not in devs and 0x77 not in devs:
        print("[I2C-BMP] WARN: 未检测到BMP280!")
    bmp = bmp280.BMP280(bmp_i2c)

    # ADC
    adc_thermistor = ADC(ADC_THERMISTOR)
    adc_thermistor.atten(ADC.ATTN_11DB)
    adc_rain = ADC(ADC_RAIN)
    adc_rain.atten(ADC.ATTN_11DB)
    adc_light = ADC(ADC_LIGHT)
    adc_light.atten(ADC.ATTN_11DB)
    adc_smoke = ADC(ADC_SMOKE)
    adc_smoke.atten(ADC.ATTN_11DB)
    adc_flame = ADC(ADC_FLAME)
    adc_flame.atten(ADC.ATTN_11DB)

    # 舵机自检: 先到90°再归零，确认硬件正常
    servo = Servo(SERVO_PIN)
    print("[SERVO] 自检: 归零...")
    servo.write_angle(0)
    time.sleep_ms(300)
    print("[SERVO] 自检: 90°...")
    servo.write_angle(90)
    time.sleep_ms(500)
    print("[SERVO] 自检: 归零...")
    servo.write_angle(0)
    time.sleep_ms(300)
    print("[SERVO] ✅ 自检完成")

    # 振动中断
    PIN_VIB.irq(trigger=Pin.IRQ_FALLING, handler=vibration_isr)
    # 倾斜中断
    PIN_TILT.irq(trigger=Pin.IRQ_RISING | Pin.IRQ_FALLING, handler=tilt_isr)

    print("[INIT] 所有传感器初始化完成 (v2.1, 无RFID/OLED)")


# ===================== 传感器读取 =====================

def read_thermistor(samples=8):
    """读取NTC热敏电阻温度(刹车温度), 多次采样取中值"""
    global sensor_error_flag
    readings = []
    for _ in range(samples):
        readings.append(adc_thermistor.read())
        time.sleep_ms(3)
    readings.sort()
    adc_val = readings[samples // 2]  # 中值滤波

    voltage = adc_val * 3.3 / 4095.0
    if voltage >= 3.28:
        sensor_error_flag = 1
        return -99.0
    if voltage <= 0.02:
        sensor_error_flag = 1
        return 999.0
    sensor_error_flag = 0

    # NTC: R_ntc = R_fixed * (Vref/V - 1), R_fixed=10K, Vref=3.3V
    try:
        ntc_r = 10000.0 * (3.3 / voltage - 1.0)
        # Beta formula: T(K) = 1 / (1/T0 + ln(R/R0)/B)
        temp_k = 1.0 / (1.0 / 298.15 + math.log(ntc_r / 10000.0) / 3950.0)
        return round(temp_k - 273.15, 1)
    except:
        sensor_error_flag = 1
        return -99.0


def read_dht11():
    """读取DHT11"""
    try:
        dht11.measure()
        return dht11.temperature(), dht11.humidity()
    except:
        return None, None


def read_bmp280():
    """读取BMP280"""
    try:
        t = bmp.getTemp()
        p = bmp.getPress()
        a = float(bmp.getAltitude())
        return round(t, 1), round(p, 0), round(a, 1)
    except:
        return None, None, None


def read_touch():
    """读取触摸传感器, 返回是否被触摸"""
    try:
        val = TOUCH_PAD.read()
        return 1 if val < 300 else 0  # 触摸阈值
    except:
        return 0


# ===================== 执行器控制 =====================

def servo_open(angle=90):
    """打开闸门(舵机转到指定角度)"""
    global servo_angle
    print("[SERVO] 执行: 打开到{}°".format(angle))
    servo.write_angle(angle)
    servo_angle = angle
    time.sleep_ms(200)
    print("[SERVO] ✅ 闸门已打开 {}°".format(angle))


def servo_close():
    """关闭闸门"""
    global servo_angle
    print("[SERVO] 执行: 关闭")
    servo.write_angle(0)
    servo_angle = 0
    time.sleep_ms(200)
    print("[SERVO] ✅ 闸门已关闭")


def set_led(color="GREEN"):
    """设置状态LED颜色/闪烁模式"""
    global led_color
    led_color = color
    if color == "GREEN":
        LED_STATUS.value(1)
    elif color == "YELLOW":
        # 慢闪
        LED_STATUS.value(not LED_STATUS.value())
    elif color == "RED":
        # 快闪由buzzer_alarm处理
        LED_STATUS.value(0)
    elif color == "BLUE":
        LED_STATUS.value(1)


# ===================== 数据采集与发布 =====================

def collect_and_publish():
    """采集全部传感器并发布MQTT"""
    global vibration_count, system_uptime

    # ---- 传感器采集 ----
    brake_temp = read_thermistor()
    dht_temp, dht_humi = read_dht11()
    bmp_temp, bmp_press, bmp_alt = read_bmp280()
    smoke_val = adc_smoke.read()
    flame_val = adc_flame.read()
    rain_val = adc_rain.read()
    light_val = adc_light.read()
    vib_state = 1 if vibration_count > 0 else 0
    tilt_state = PIN_TILT.value()
    reed_state = PIN_REED.value()
    touch_state = read_touch()

    # ---- 本地告警判断 ----
    global buzzer_active
    if brake_temp is not None and brake_temp != -99.0 and brake_temp != 999.0:
        if brake_temp >= threshold:
            set_led("RED")
            if not buzzer_active:
                BUZZER.freq(2000)
                BUZZER.duty(512)
                buzzer_active = 1
        elif brake_temp >= threshold * 0.85:
            set_led("YELLOW")
            BUZZER.duty(0)
            buzzer_active = 0
        else:
            if buzzer_active:
                BUZZER.duty(0)
                buzzer_active = 0

    # WiFi信号
    wlan = network.WLAN(network.STA_IF)
    wifi_rssi = wlan.status('rssi') if wlan.isconnected() else -100

    # ---- 构建JSON ----
    data = {
        "deviceId": DEVICE_ID,
        "brakeTemp": brake_temp,
        "ambientTemp": bmp_temp if bmp_temp else dht_temp,
        "ambientHumidity": dht_humi,
        "baroPressure": bmp_press,
        "rainfall": rain_val,
        "visibility": light_val,
        "vibration": vib_state,
        "tilt": tilt_state,
        "magnetClose": reed_state,
        "smoke": 1 if smoke_val > 2000 else 0,
        "smokeADC": smoke_val,
        "flame": 1 if flame_val < 500 else 0,    # 火焰传感器: ADC越小火焰越强
        "flameADC": flame_val,
        "touchTriggered": touch_state,
        "servoAngle": servo_angle,
        "buzzerActive": buzzer_active,
        "lockedFlag": locked_flag,
        "wifiRssi": wifi_rssi,
        "uptimeSeconds": system_uptime,
        "threshold": threshold,
        "authUser": auth_user,
        "sensorErrorFlag": sensor_error_flag,
        "firmware": FIRMWARE_VERSION
    }

    # 发布MQTT
    try:
        if mqtt_connected_flag:
            json_str = ujson.dumps(data)
            mqtt_client.publish(TOPIC_SENSORS, json_str, qos=1)
            print("[PUB] {}".format(json_str[:120]))
        else:
            print("[PUB] MQTT未连接，跳过发布")
    except Exception as e:
        print("[ERROR] MQTT发布失败: {}".format(e))

    # 重置振动计数（每次发布后清零，消除延时）
    vibration_count = 0

    # 打印摘要
    print("-" * 50)
    print("刹车:{:.1f}°C | 环境:{:.1f}°C | 湿度:{:.1f}%".format(
        brake_temp, bmp_temp if bmp_temp else -99, dht_humi if dht_humi else -1))
    print("气压:{:.0f}Pa | 雨量:{} | 光照:{} | 烟雾:{} | 火焰:{}".format(
        bmp_press if bmp_press else 0, rain_val, light_val, smoke_val, flame_val))
    print("振动:{} | 倾斜:{} | 干簧管:{} | 触摸:{}".format(
        vib_state, tilt_state, reed_state, touch_state))
    print("认证:{} | 舵机:{}° | LED:{} | 锁定:{}".format(
        auth_user if auth_user else "未认证", servo_angle, led_color, locked_flag))
    print("-" * 50)


# ===================== MQTT命令处理 =====================

def mqtt_callback(topic, msg):
    """处理服务器下发的控制命令"""
    global threshold, locked_flag, cmd_response, servo_angle, auth_user
    try:
        cmd = ujson.loads(msg.decode('utf-8'))
        cmd_type = cmd.get("cmd", "")
        reason = cmd.get("reason", "")
        print("\n[CMD] 收到命令: {} -> {}".format(cmd_type, reason))

        if cmd_type == "BUZZER_ON":
            # 检测不通过 → 蜂鸣器响一声(300ms)
            BUZZER.freq(2000)
            BUZZER.duty(512)
            time.sleep_ms(300)
            BUZZER.duty(0)
            print("[CMD] 蜂鸣器 响一声")

        elif cmd_type == "SERVO_OPEN":
            angle = cmd.get("angle", 90)
            servo_open(angle)

        elif cmd_type == "SERVO_CLOSE":
            servo_close()

        elif cmd_type == "SET_THRESHOLD":
            threshold = cmd.get("threshold", 80.0)
            print("[CMD] 阈值更新为: {:.1f}°C".format(threshold))

        elif cmd_type == "UNLOCK":
            locked_flag = 0
            set_led("GREEN")
            print("[CMD] 系统已解锁")

        elif cmd_type == "LOCK":
            locked_flag = 1
            servo_close()
            set_led("RED")
            print("[CMD] 系统已锁定")

        elif cmd_type == "REMOTE_AUTH":
            # 远程认证：服务器确认操作员身份后下发
            auth_user = cmd.get("operator", "远程操作员")
            locked_flag = 0
            set_led("GREEN")
            print("[CMD] 远程认证: {} 已解锁".format(auth_user))

        elif cmd_type == "RESET":
            import machine
            print("[CMD] 系统复位...")
            time.sleep(1)
            machine.reset()

        cmd_response = {"status": "OK", "cmd": cmd_type}

    except Exception as e:
        print("[CMD] 命令解析失败: {}".format(e))
        cmd_response = {"status": "ERROR", "error": str(e)}


# ===================== WiFi & MQTT =====================

def wifi_connect():
    wlan = network.WLAN(network.STA_IF)
    wlan.active(True)
    start = time.time()

    if not wlan.isconnected():
        print("[WIFI] 连接中: {}".format(WIFI_SSID))
        wlan.connect(WIFI_SSID, WIFI_PASSWORD)
        while not wlan.isconnected():
            LED_WIFI.value(not LED_WIFI.value())
            time.sleep_ms(200)
            if time.time() - start > 15:
                print("[WIFI] 连接超时!")
                LED_WIFI.value(0)
                return False
        LED_WIFI.value(1)
        print("[WIFI] 已连接 IP={} RSSI={}".format(
            wlan.ifconfig()[0], wlan.status('rssi')))
        return True
    else:
        LED_WIFI.value(1)
        return True


def mqtt_connect():
    global mqtt_client, mqtt_connected_flag
    try:
        print("[MQTT] 尝试连接 {}:{} ...".format(MQTT_SERVER, MQTT_PORT))
        mqtt_client = MQTTClient(MQTT_CLIENT_ID, MQTT_SERVER, MQTT_PORT,
                                 MQTT_USER, MQTT_PASSWORD, keepalive=60)
        mqtt_client.set_callback(mqtt_callback)
        mqtt_client.connect()
        mqtt_client.subscribe(TOPIC_CMD, qos=1)
        mqtt_connected_flag = 1
        print("[MQTT] ✅ 已连接 {} 订阅 {}".format(MQTT_SERVER, TOPIC_CMD))
        return True
    except Exception as e:
        mqtt_connected_flag = 0
        print("[MQTT] ❌ 连接失败 {}:{} → {}".format(MQTT_SERVER, MQTT_PORT, e))
        return False


# ===================== 主程序 =====================

def main():
    global system_uptime, locked_flag, auth_user, mqtt_connected_flag, led_color, buzzer_active

    print("\n" + "=" * 55)
    print("  飞机机轮温度检测与电子放行系统 v2.1")
    print("  Aircraft Wheel Temperature Detection")
    print("  & Electronic Release System")
    print("  (触摸认证模式 — 无RFID/OLED)")
    print("=" * 55)

    # 初始化
    init_sensors()

    if not wifi_connect():
        print("[FATAL] WiFi失败, 重启...")
        time.sleep(3)
        import machine; machine.reset()

    if not mqtt_connect():
        print("[WARN] MQTT失败, 继续尝试...")

    # 上电自检: 舵机归零
    servo_close()
    set_led("BLUE")
    time.sleep(1)

    print("[SYS] 开始运行 (触摸认证模式)...\n")

    # 定时器: 周期采集 (带异常保护的包装)
    def safe_collect(t):
        try:
            collect_and_publish()
        except Exception as ex:
            print("[TIMER] collect_and_publish异常: {}".format(ex))

    sensor_timer = Timer(0)
    sensor_timer.init(period=SENSOR_INTERVAL, mode=Timer.PERIODIC,
                      callback=safe_collect)

    # 主循环: MQTT消息检查 + 触摸认证 + 心跳 + 断线重连 + MQTT保活
    touch_hold_count = 0
    last_reconnect_attempt = -999  # 负数让首次立即尝试重连
    last_ping = 0

    while True:
        try:
            # MQTT消息 + 保活Ping (仅在已连接时操作)
            if mqtt_connected_flag:
                try:
                    mqtt_client.check_msg()
                    # 每30秒发一次MQTT Ping保活
                    now = time.time()
                    if now - last_ping > 30:
                        last_ping = now
                        mqtt_client.ping()
                except OSError as ce:
                    print("[MQTT] check_msg/ping异常: {}".format(ce))
                    mqtt_connected_flag = 0

            # 定期MQTT重连 (每10秒尝试一次)
            if not mqtt_connected_flag:
                now_sec = time.time()
                if now_sec - last_reconnect_attempt > 10:
                    last_reconnect_attempt = now_sec
                    print("[MQTT] 尝试重连...")
                    if mqtt_connect():
                        print("[MQTT] 重连成功!")
                    else:
                        print("[MQTT] 重连失败，10秒后重试...")

            # 触摸传感器 — 作为人工认证按钮
            #  短按(<1秒): 确认/消音
            #  长按(≥1秒): 认证解锁 (代替RFID刷卡)
            touch_val = read_touch()
            if touch_val == 1:
                touch_hold_count += 1
                if touch_hold_count == 10:  # 10 × 100ms = 1秒长按
                    # 长按: 认证解锁
                    auth_user = "现场操作员"
                    locked_flag = 0
                    set_led("GREEN")
                    BUZZER.duty(0)
                    buzzer_active = 0
                    print("[TOUCH] 长按认证: 系统已解锁 (操作员: {})".format(auth_user))
                    # 闪烁LED确认
                    for _ in range(3):
                        LED_STATUS.value(1)
                        time.sleep_ms(150)
                        LED_STATUS.value(0)
                        time.sleep_ms(150)
            else:
                if touch_hold_count >= 2 and touch_hold_count < 10:
                    # 短按: 消音确认
                    print("[TOUCH] 短按: 蜂鸣器消音")
                    BUZZER.duty(0)
                    if buzzer_active:
                        buzzer_active = 0
                touch_hold_count = 0

            # 系统心跳LED
            if system_uptime % 2 == 0:
                LED_STATUS.value(1 if led_color == "GREEN" or led_color == "BLUE" else not LED_STATUS.value())

            system_uptime += 1
            time.sleep_ms(100)

        except KeyboardInterrupt:
            print("\n[SYS] 用户停止")
            sensor_timer.deinit()
            if mqtt_connected_flag:
                try:
                    mqtt_client.disconnect()
                except:
                    pass
            servo_close()
            break


if __name__ == "__main__":
    main()
