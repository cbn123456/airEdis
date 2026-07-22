# -*- coding: utf-8 -*-
"""
正点原子 W601 开发板 — 温湿度采集节点
功能: AHT10 温湿度采集 -> LCD 显示 -> MQTT 上报
MQTT库: 使用 MicroPython 官方 umqtt.simple (ESP32验证通过)
"""

from machine import I2C, Pin, LCD
import network
import time
import json
from aht10 import AHT10
from umqtt_simple import MQTTClient

# ===================== 引脚定义 =====================
PIN_SCL = ("clk", 23)   # I2C SCL -> PA0
PIN_SDA = ("sda", 24)   # I2C SDA -> PA1

# ===================== WiFi =====================
WIFI_SSID = "Redmi Note 12T Pro"
WIFI_PASSWORD = "123qweasd"

# ===================== MQTT =====================
MQTT_BROKER = "192.168.235.202"
MQTT_PORT = 1883
MQTT_CLIENT_ID = "W601_TEMP_HUMI"
MQTT_USER = "admin"
MQTT_PASSWORD = "zy708869zxyy"
TOPIC_SENSOR = "/collectedData/w601-01/sensors"

PUBLISH_INTERVAL = 5  # 秒

# ===================== 全局变量 =====================
mqtt_client = None
last_publish_time = 0
sensor = None

# ===================== LCD 初始化 =====================
def init_lcd():
    lcd = LCD()
    lcd.light(True)
    lcd.fill(LCD.WHITE)
    lcd.set_color(LCD.BLACK, LCD.WHITE)
    lcd.text("W601 Monitor", 10, 10, 32)
    return lcd

# ===================== AHT10 初始化 =====================
def init_aht10():
    global sensor
    try:
        clk = Pin(PIN_SCL, Pin.OUT_OD)
        sda = Pin(PIN_SDA, Pin.OUT_OD)
        i2c = I2C(-1, clk, sda, freq=100000)
        devices = i2c.scan()
        print("I2C: " + str([hex(d) for d in devices]))
        if 56 not in devices:
            return False
        sensor = AHT10(i2c)
        sensor.sensor_init()
        time.sleep_ms(300)
        print("AHT10 OK: " + str(round(sensor.read_temperature(),1)) + "C")
        return True
    except Exception as e:
        print("AHT10 FAIL: " + str(e))
        return False

# ===================== WiFi =====================
def connect_wifi():
    wlan = network.WLAN(network.STA_IF)
    wlan.active(True)
    wlan.connect(WIFI_SSID, WIFI_PASSWORD)
    for _ in range(20):
        if wlan.isconnected() and wlan.ifconfig()[0] != "0.0.0.0":
            print("WiFi OK: " + wlan.ifconfig()[0])
            return True
        time.sleep(1)
    print("WiFi FAIL")
    return False

# ===================== MQTT =====================
def connect_mqtt():
    global mqtt_client
    try:
        mqtt_client = MQTTClient(MQTT_CLIENT_ID, MQTT_BROKER, MQTT_PORT,
                                 MQTT_USER, MQTT_PASSWORD, keepalive=60)
        mqtt_client.connect()
        print("MQTT OK")
        return True
    except Exception as e:
        print("MQTT FAIL: " + str(e))
        mqtt_client = None
        return False

# ===================== 读取 =====================
def read_temp_humi():
    global sensor
    if sensor is None:
        return None, None
    try:
        return sensor.read_temperature(), sensor.read_humidity()
    except:
        return None, None

# ===================== 发布 =====================
def publish_data(temp, humi):
    global mqtt_client
    if mqtt_client is None:
        return False
    try:
        data = {"deviceId": 2, "temp": round(temp,1),
                "humidity": round(humi,1), "firmware": "W601-v1.0"}
        mqtt_client.publish(TOPIC_SENSOR, json.dumps(data))
        return True
    except Exception as e:
        print("PUB FAIL: " + str(e))
        mqtt_client = None
        return False

# ===================== LCD 更新 =====================
_last_t = None
_last_h = None

def update_lcd(lcd, temp, humi):
    global _last_t, _last_h
    if temp is None or humi is None:
        return
    t = round(temp, 1)
    h = round(humi, 1)
    if t == _last_t and h == _last_h:
        return  # 值没变，不刷新
    _last_t = t; _last_h = h

    # 白字覆盖旧值（擦除），再写黑字
    ts = "Temp: {:.1f} C  ".format(t)
    hs = "Humi: {:.1f} %  ".format(h)
    lcd.set_color(LCD.WHITE, LCD.WHITE)
    lcd.text(ts, 20, 80, 32)
    lcd.text(hs, 20, 160, 32)
    lcd.set_color(LCD.BLACK, LCD.WHITE)
    lcd.text(ts, 20, 80, 32)
    lcd.text(hs, 20, 160, 32)

# ===================== 主程序 =====================
def main():
    global last_publish_time, mqtt_client
    print("=" * 40)
    print("W601 Temp & Humi Monitor")
    print("=" * 40)

    lcd = init_lcd()
    lcd.text("Init...", 10, 60, 24)
    time.sleep(1)

    aht10_ok = init_aht10()
    lcd.text("AHT10:" + ("OK" if aht10_ok else "FAIL"), 10, 90, 24)
    time.sleep(1)

    wifi_ok = connect_wifi()
    lcd.text("WiFi:" + ("OK" if wifi_ok else "FAIL"), 10, 120, 24)
    time.sleep(1)

    mqtt_ok = connect_mqtt()
    lcd.text("MQTT:" + ("OK" if mqtt_ok else "FAIL"), 10, 150, 24)
    time.sleep(1)

    print("System Ready!")

    # 初始化信息显示完毕，清屏
    lcd.fill(LCD.WHITE)

    while True:
        try:
            wlan = network.WLAN(network.STA_IF)
            wifi_ok = wlan.isconnected() and wlan.ifconfig()[0] != "0.0.0.0"
            if not wifi_ok:
                wifi_ok = connect_wifi()

            temp, humi = read_temp_humi()
            update_lcd(lcd, temp, humi)

            if wifi_ok and mqtt_client is not None and temp is not None:
                now = time.time()
                if now - last_publish_time >= PUBLISH_INTERVAL:
                    if publish_data(temp, humi):
                        print("PUB: " + str(round(temp,1)) + "C " + str(round(humi,1)) + "%")
                    last_publish_time = now

            time.sleep(1)
        except KeyboardInterrupt:
            break
        except Exception as e:
            print("ERR: " + str(e))
            time.sleep(2)

if __name__ == "__main__":
    main()
