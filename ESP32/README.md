# 飞机机轮温度检测与电子放行系统 v2.0

## ESP32 固件文件

| 文件 | 说明 |
|------|------|
| `main.py`     | 主程序 (传感器+RFID+舵机+蜂鸣器+触摸+MQTT) |
| `simple.py`   | MQTT客户端库 |
| `bmp280.py`   | BMP280气压传感器驱动 |
| `mfrc522.py`  | MFRC522 RFID读卡器驱动 |
| `servo.py`    | SG90舵机驱动 |

## 模块清单 (14个)

| 模块 | 引脚 | 功能 |
|------|------|------|
| LED_WiFi | GPIO15 | WiFi连接指示(快闪=连接中,常亮=已连接) |
| LED_SYS | GPIO2 | 系统心跳/状态灯(GREEN/YELLOW/RED/BLUE) |
| NTC热敏 | GPIO34 ADC | 刹车温度(-55~125°C) |
| BMP280 | I2C SCL=25,SDA=26 | 环境温度/气压/海拔 |
| DHT11 | GPIO27 | 环境温湿度 |
| 雨滴 | GPIO35 ADC | 降雨量(越小越湿) |
| 光敏 | GPIO32 ADC | 能见度/光照强度 |
| 振动 | GPIO14 中断 | 异常振动检测 |
| 倾斜 | GPIO13 中断 | 机体水平检测 |
| 干簧管 | GPIO12 | 起落架/舱门位置 |
| MQ-2烟雾 | GPIO33 ADC | 刹车烟雾/火灾 |
| MFRC522 RFID | SPI SCK18,MOSI23,MISO19,CS5,RST22 | 机务刷卡认证 |
| SG90舵机 | GPIO17 PWM | 放行闸门(0°=关闭,90°=打开) |
| 触摸 | TOUCH0 GPIO4 | 人工确认按钮 |
| 无源蜂鸣器 | GPIO16 PWM | 声光告警 |

## MQTT主题

| 主题 | 方向 | 说明 |
|------|------|------|
| `/collectedData/esp32-01/sensors` | →服务器 | 传感器JSON数据 |
| `/collectedData/esp32-01/rfid` | →服务器 | RFID刷卡事件 |
| `/alert/esp32-01` | →服务器 | 本地告警 |
| `/cmd/esp32-01/control` | ←服务器 | 控制命令(舵机/蜂鸣器/阈值/锁定) |

## 数据格式 (JSON)

```json
{
  "deviceId": 1,
  "brakeTemp": 45.2,
  "ambientTemp": 28.5,
  "ambientHumidity": 55.0,
  "baroPressure": 101325,
  "rainfall": 3500,
  "visibility": 800,
  "vibration": 0,
  "tilt": 0,
  "magnetClose": 1,
  "smoke": 0,
  "smokeADC": 320,
  "touchTriggered": 0,
  "servoAngle": 0,
  "buzzerActive": 0,
  "wifiRssi": -45,
  "uptimeSeconds": 120,
  "threshold": 80.0,
  "rfidCardUid": "A3F2C891",
  "sensorErrorFlag": 0,
  "firmware": "v2.0.0"
}
```

## 使用步骤

1. 用Thonny打开所有.py文件
2. 修改WiFi SSID/密码和MQTT服务器IP
3. 将所有文件下载到ESP32
4. 上电自动运行
