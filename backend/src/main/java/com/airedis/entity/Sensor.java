package com.airedis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Sensor {
    private Integer sensorId;
    private String sensorName;
    private String metric;
    private Double normalLow;
    private Double normalHigh;
    private LocalDateTime updateTime;
}
