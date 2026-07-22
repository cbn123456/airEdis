-- ============================================================
-- airEdis 数据库 — 飞机机轮温度检测与电子放行系统 v3.0
-- 基于数据字典 2026-07-10
-- ============================================================

CREATE DATABASE IF NOT EXISTS `airedis` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `airedis`;

-- 禁用外键检查，允许任意顺序删表
SET FOREIGN_KEY_CHECKS = 0;

-- ============================================================
-- 1. sensor — 传感器阈值配置表
-- ============================================================
DROP TABLE IF EXISTS `sensor`;
CREATE TABLE `sensor` (
    `sensor_id`   INT          NOT NULL AUTO_INCREMENT COMMENT '传感器唯一ID',
    `sensor_name` VARCHAR(30)  NOT NULL              COMMENT '传感器名称：刹车温度/环境温度/...',
    `metric`      VARCHAR(30)  NOT NULL              COMMENT '指标名: brake_temp/amb_temp/hum/baro_pressure/rainfall/vis/vib/tilt/magnet_close/smoke/flame',
    `normal_low`  INT          NOT NULL DEFAULT 0    COMMENT '正常范围下限',
    `normal_high` INT          NOT NULL DEFAULT 4095 COMMENT '正常范围上限',
    `update_time` TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间',
    PRIMARY KEY (`sensor_id`),
    UNIQUE KEY `uk_metric` (`metric`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='传感器阈值配置表';

-- 11个传感器阈值
INSERT INTO `sensor` (sensor_id, sensor_name, metric, normal_low, normal_high) VALUES
(1,  '刹车温度', 'brake_temp',      0,    80),
(2,  '环境温度', 'amb_temp',       -20,   50),
(3,  '环境湿度', 'hum',              0,   95),
(4,  '场面气压', 'baro_pressure', 70000, 110000),
(5,  '降雨量',   'rainfall',      1000,  4095),
(6,  '能见度',   'vis',            100,  4095),
(7,  '振动',     'vib',              0,    0),
(8,  '倾斜',     'tilt',             0,    0),
(9,  '起落架',   'magnet_close',     0,    0),
(10, '烟雾',     'smoke',            0,    0),
(11, '火焰',     'flame',            0,    0);

-- ============================================================
-- 2. sensordata — 传感器采集数据表 (每2秒一条)
-- ============================================================
DROP TABLE IF EXISTS `sensordata`;
CREATE TABLE `sensordata` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '数据记录唯一ID',
    `sensor_id`   INT          NOT NULL              COMMENT '传感器ID → sensor.sensor_id',
    `metric`      VARCHAR(30)  NOT NULL              COMMENT '指标名',
    `value`       INT          NOT NULL              COMMENT '传感器采集值',
    `record_time` TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '采集时间',
    PRIMARY KEY (`id`),
    KEY `idx_sensor_time` (`sensor_id`, `record_time`),
    KEY `idx_metric_time` (`metric`, `record_time`),
    KEY `idx_record_time` (`record_time`),
    CONSTRAINT `fk_sensordata_sensor` FOREIGN KEY (`sensor_id`) REFERENCES `sensor` (`sensor_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='传感器采集数据历史表';

-- ============================================================
-- 3. user — 操作员表 (账号密码登录)
-- ============================================================
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
    `user_id`     INT          NOT NULL AUTO_INCREMENT COMMENT '操作员唯一ID',
    `real_name`   VARCHAR(30)  NOT NULL              COMMENT '操作员姓名',
    `role`        VARCHAR(15)  NOT NULL DEFAULT 'ENGINEER' COMMENT '角色: ENGINEER=机务, DISPATCHER=签派员',
    `engineer_id` VARCHAR(20)  NOT NULL              COMMENT '执照号(登录账号)',
    `password`    VARCHAR(100) NOT NULL DEFAULT '123456' COMMENT '登录密码',
    `phone`       VARCHAR(15)  DEFAULT NULL          COMMENT '手机号码',
    `is_active`   TINYINT(1)   NOT NULL DEFAULT 1    COMMENT '账号状态: 1=启用, 0=停用',
    `created_at`  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`user_id`),
    UNIQUE KEY `uk_engineer_id` (`engineer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='操作员表(账号密码登录)';

INSERT INTO `user` (user_id, real_name, role, engineer_id, password, phone) VALUES
(1, '张三', 'ENGINEER',    'ME-2024-001', '123456', '13800001001'),
(2, '李四', 'DISPATCHER', 'DP-2024-001', '123456', '13800001002'),
(3, '王五', 'ENGINEER',    'ME-2024-002', '123456', '13800001003'),
(4, '孙六', 'ENGINEER',    'ME-TEST-001', '123456', '13800001004');

-- ============================================================
-- 4. aircraft — 飞机信息表
-- ============================================================
DROP TABLE IF EXISTS `aircraft`;
CREATE TABLE `aircraft` (
    `aircraft_id`  INT         NOT NULL AUTO_INCREMENT,
    `registration` VARCHAR(20) NOT NULL              COMMENT '注册号/机号，如B-1234',
    `model`        VARCHAR(30) NOT NULL              COMMENT '机型，如B737-800',
    `airline`      VARCHAR(30) NOT NULL              COMMENT '所属航空公司',
    `is_active`    TINYINT(1)  NOT NULL DEFAULT 1    COMMENT '运营状态: 1=运营中',
    `created_at`   TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`aircraft_id`),
    UNIQUE KEY `uk_reg` (`registration`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='飞机信息表';

INSERT INTO `aircraft` (aircraft_id, registration, model, airline) VALUES
(1, 'B-1234', 'B737-800', '中国国际航空'),
(2, 'B-5678', 'A320-200', '东方航空');

-- ============================================================
-- 5. flight — 航班信息表
-- ============================================================
DROP TABLE IF EXISTS `flight`;
CREATE TABLE `flight` (
    `flight_id`      INT         NOT NULL AUTO_INCREMENT,
    `flight_num`     VARCHAR(20) NOT NULL              COMMENT '航班号，如CA1234',
    `aircraft_id`    INT         NOT NULL              COMMENT '执飞飞机ID → aircraft',
    `departure`      VARCHAR(20) NOT NULL              COMMENT '起飞机场ICAO',
    `arrival`        VARCHAR(20) NOT NULL              COMMENT '到达机场ICAO',
    `scheduled_time` TIMESTAMP   NOT NULL              COMMENT '计划起飞时间',
    `status`         VARCHAR(45) NOT NULL DEFAULT '已安排' COMMENT '已安排/登机/已起飞/已到达/已取消',
    PRIMARY KEY (`flight_id`),
    UNIQUE KEY `uk_flight_num` (`flight_num`),
    KEY `idx_aircraft` (`aircraft_id`),
    KEY `idx_scheduled` (`scheduled_time`),
    CONSTRAINT `fk_flight_aircraft` FOREIGN KEY (`aircraft_id`) REFERENCES `aircraft` (`aircraft_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='航班信息表';

INSERT INTO `flight` (flight_id, flight_num, aircraft_id, departure, arrival, scheduled_time, status) VALUES
(1, 'CA1234', 1, 'ZSSS', 'ZSSS', '2026-07-14 15:00:00', '已安排'),
(2, 'MU5678', 2, 'ZSSS', 'ZGGG', '2026-07-14 16:00:00', '已安排'),
(3, 'CZ8901', 1, 'ZGSZ', 'ZBAD', '2026-07-14 17:00:00', '已安排'),
(4, 'CA4567', 2, 'ZSPD', 'ZUUU', '2026-07-14 18:00:00', '已安排'),
(5, 'MU9012', 1, 'ZUCK', 'ZLXY', '2026-07-14 19:00:00', '已安排');

-- ============================================================
-- 6. dispatch_record — 放行记录表
-- ============================================================
DROP TABLE IF EXISTS `dispatch_record`;
CREATE TABLE `dispatch_record` (
    `dispatch_id`   INT         NOT NULL AUTO_INCREMENT COMMENT '放行记录唯一ID',
    `flight_id`     INT         NOT NULL              COMMENT '航班ID → flight',
    `aircraft_id`   INT         NOT NULL              COMMENT '飞机ID → aircraft',
    `op_id`         INT         NOT NULL              COMMENT '操作员ID → user',
    `status`        VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PASS=通过 / FAIL=不通过 / PENDING=检测中',
    `dispatch_time` TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '检测开始时间',
    `confirm_time`  TIMESTAMP   NULL                  COMMENT '确认放行时间',
    PRIMARY KEY (`dispatch_id`),
    KEY `idx_flight` (`flight_id`),
    KEY `idx_aircraft` (`aircraft_id`),
    KEY `idx_op` (`op_id`),
    KEY `idx_status` (`status`),
    KEY `idx_dispatch_time` (`dispatch_time`),
    CONSTRAINT `fk_dispatch_flight`   FOREIGN KEY (`flight_id`)   REFERENCES `flight` (`flight_id`),
    CONSTRAINT `fk_dispatch_aircraft` FOREIGN KEY (`aircraft_id`) REFERENCES `aircraft` (`aircraft_id`),
    CONSTRAINT `fk_dispatch_op`       FOREIGN KEY (`op_id`)       REFERENCES `user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='放行记录表';

-- ============================================================
-- 7. system_status — 放行时系统状态快照表
--   每次检测插入一条，通过 dispatch_id 关联放行记录
-- ============================================================
DROP TABLE IF EXISTS `system_status`;
CREATE TABLE `system_status` (
    `id`            INT            NOT NULL AUTO_INCREMENT,
    `dispatch_id`   INT            NOT NULL              COMMENT '放行记录ID → dispatch_record',
    `wheel_temp`    INT            NOT NULL              COMMENT '刹车温度(NTC热敏,°C)',
    `temp`          DECIMAL(5,2)   NOT NULL              COMMENT '环境温度(BMP280,°C)',
    `hum`           DECIMAL(5,2)   NOT NULL              COMMENT '环境湿度(DHT11,%RH)',
    `baro_pressure` INT            NOT NULL              COMMENT '场面气压(BMP280,Pa)',
    `rainfall`      INT            NOT NULL              COMMENT '降雨量(ADC)',
    `vis`           INT            NOT NULL              COMMENT '能见度/光照(ADC)',
    `vib`           TINYINT        NOT NULL DEFAULT 0    COMMENT '振动: 0=正常, 1=异常',
    `tilt`          TINYINT        NOT NULL DEFAULT 0    COMMENT '倾斜: 0=水平, 1=倾斜',
    `magnet_close`  TINYINT        NOT NULL DEFAULT 0    COMMENT '干簧管: 0=远离, 1=磁铁靠近(闭合)',
    `smoke`         TINYINT        NOT NULL DEFAULT 0    COMMENT '烟雾: 0=无烟, 1=有烟',
    `flame`         TINYINT        NOT NULL DEFAULT 0    COMMENT '火焰: 0=无火, 1=有火',
    `record_time`   TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '状态记录时间',
    PRIMARY KEY (`id`),
    KEY `idx_dispatch` (`dispatch_id`),
    CONSTRAINT `fk_status_dispatch` FOREIGN KEY (`dispatch_id`) REFERENCES `dispatch_record` (`dispatch_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='放行时系统状态快照表';

-- ============================================================
-- 8. alert_event — 告警事件表
-- ============================================================
DROP TABLE IF EXISTS `alert_event`;
CREATE TABLE `alert_event` (
    `alert_id`     INT         NOT NULL AUTO_INCREMENT,
    `sensor_id`    INT         NOT NULL              COMMENT '传感器ID → sensor',
    `alert_metric` VARCHAR(30) NOT NULL              COMMENT '触发告警的指标名',
    `alert_value`  INT         NOT NULL              COMMENT '触发告警时的传感器值',
    `alert_type`   VARCHAR(20) NOT NULL DEFAULT 'OVER' COMMENT 'OVER=超上限, BELOW=低于下限',
    `status`       VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE=活跃中, RESOLVED=已恢复',
    `event_time`   TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '告警发生时间',
    `resolve_time` TIMESTAMP   NULL                  COMMENT '恢复时间(NULL=仍在告警)',
    PRIMARY KEY (`alert_id`),
    KEY `idx_sensor` (`sensor_id`),
    KEY `idx_status` (`status`),
    KEY `idx_event_time` (`event_time`),
    CONSTRAINT `fk_alert_sensor` FOREIGN KEY (`sensor_id`) REFERENCES `sensor` (`sensor_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='告警事件表';

-- ============================================================
-- 9. flight_log — 飞行记录表
-- ============================================================
DROP TABLE IF EXISTS `flight_log`;
CREATE TABLE `flight_log` (
    `log_id`          INT       NOT NULL AUTO_INCREMENT,
    `dispatch_id`     INT       NOT NULL              COMMENT '放行记录ID → dispatch_record',
    `aircraft_id`     INT       NOT NULL              COMMENT '飞机ID → aircraft',
    `flight_id`       INT       NOT NULL              COMMENT '航班ID → flight',
    `takeoff_time`    TIMESTAMP NULL                  COMMENT '起飞时间',
    `landing_time`    TIMESTAMP NULL                  COMMENT '降落时间',
    `flight_duration` INT       NULL                  COMMENT '飞行时长(分钟)',
    `landing_count`   TINYINT   NOT NULL DEFAULT 1    COMMENT '起落次数',
    `remarks`         TEXT      NULL                  COMMENT '备注',
    `created_at`      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`log_id`),
    KEY `idx_dispatch` (`dispatch_id`),
    KEY `idx_flight` (`flight_id`),
    CONSTRAINT `fk_log_dispatch` FOREIGN KEY (`dispatch_id`) REFERENCES `dispatch_record` (`dispatch_id`),
    CONSTRAINT `fk_log_flight`   FOREIGN KEY (`flight_id`)   REFERENCES `flight` (`flight_id`),
    CONSTRAINT `fk_log_aircraft` FOREIGN KEY (`aircraft_id`) REFERENCES `aircraft` (`aircraft_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='飞行记录表';

-- ============================================================
-- 完成
-- ============================================================
SET FOREIGN_KEY_CHECKS = 1;
SELECT 'airEdis 数据库创建完成!' AS result;
SHOW TABLES;
