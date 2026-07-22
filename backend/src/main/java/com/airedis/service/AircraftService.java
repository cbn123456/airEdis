package com.airedis.service;

import com.airedis.dao.mapper.SensorDataMapper;
import com.airedis.entity.SensorData;
import com.airedis.entity.User;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class AircraftService {

    @Autowired
    private SensorDataMapper sensorDataMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private volatile User currentOperator;

    private static final Map<String, Integer> METRIC_SENSOR_ID = new LinkedHashMap<>();
    static {
        METRIC_SENSOR_ID.put("brake_temp",       1);
        METRIC_SENSOR_ID.put("amb_temp",         2);
        METRIC_SENSOR_ID.put("hum",              3);
        METRIC_SENSOR_ID.put("baro_pressure",    4);
        METRIC_SENSOR_ID.put("rainfall",         5);
        METRIC_SENSOR_ID.put("vis",              6);
        METRIC_SENSOR_ID.put("vib",              7);
        METRIC_SENSOR_ID.put("tilt",             8);
        METRIC_SENSOR_ID.put("magnet_close",     9);
        METRIC_SENSOR_ID.put("smoke",           10);
        METRIC_SENSOR_ID.put("flame",           11);
        METRIC_SENSOR_ID.put("w601_temp",       12);
        METRIC_SENSOR_ID.put("w601_hum",        13);
    }

    private static final Map<String, String> JSON_FIELD_TO_METRIC = new LinkedHashMap<>();
    static {
        JSON_FIELD_TO_METRIC.put("brakeTemp",       "brake_temp");
        JSON_FIELD_TO_METRIC.put("ambientTemp",     "amb_temp");
        JSON_FIELD_TO_METRIC.put("ambientHumidity", "hum");
        JSON_FIELD_TO_METRIC.put("baroPressure",    "baro_pressure");
        JSON_FIELD_TO_METRIC.put("rainfall",        "rainfall");
        JSON_FIELD_TO_METRIC.put("visibility",      "vis");
        JSON_FIELD_TO_METRIC.put("vibration",       "vib");
        JSON_FIELD_TO_METRIC.put("tilt",            "tilt");
        JSON_FIELD_TO_METRIC.put("magnetClose",     "magnet_close");
        JSON_FIELD_TO_METRIC.put("smoke",           "smoke");
        JSON_FIELD_TO_METRIC.put("flame",           "flame");
    }

    // W601 温湿度采集节点的字段映射 (独立metric，不与ESP32混用)
    private static final Map<String, String> W601_FIELD_TO_METRIC = new LinkedHashMap<>();
    static {
        W601_FIELD_TO_METRIC.put("temp",     "w601_temp");
        W601_FIELD_TO_METRIC.put("humidity", "w601_hum");
    }

    public void storeSensorData(int deviceId, String rawData) {
        try {
            JsonNode root = objectMapper.readTree(rawData);

            // 根据设备类型选择不同的字段映射
            boolean isW601 = (deviceId == 2);
            Map<String, String> fieldMap = isW601 ? W601_FIELD_TO_METRIC : JSON_FIELD_TO_METRIC;

            List<SensorData> batch = new ArrayList<>();
            for (Map.Entry<String, String> entry : fieldMap.entrySet()) {
                String jsonField = entry.getKey();
                String metric = entry.getValue();
                Integer sensorId = METRIC_SENSOR_ID.get(metric);
                if (sensorId == null) continue;

                double value = 0.0;
                if (root.has(jsonField)) {
                    value = root.get(jsonField).asDouble();
                    if ("smoke".equals(metric) || "flame".equals(metric)) {
                        value = (value > 0) ? 1.0 : 0.0;
                    }
                }
                SensorData data = SensorData.builder()
                        .sensorId(sensorId).metric(metric).value(value).build();
                batch.add(data);
            }

            sensorDataMapper.batchInsert(batch);
            log.debug("Inserted {} sensor data rows for deviceId={} {}", batch.size(), deviceId,
                      isW601 ? "(W601)" : "(ESP32)");
        } catch (Exception e) {
            log.error("Failed to parse/store sensor data: {}", e.getMessage(), e);
        }
    }

    public User getCurrentOperator() {
        return currentOperator;
    }

    public void setCurrentOperator(User operator) {
        this.currentOperator = operator;
        if (operator != null) {
            log.info("Operator set: {} ({})", operator.getRealName(), operator.getEngineerId());
        }
    }

    public void logoutOperator() {
        if (currentOperator != null) {
            log.info("Operator logged out: {} ({})", currentOperator.getRealName(), currentOperator.getEngineerId());
            this.currentOperator = null;
        }
    }
}
