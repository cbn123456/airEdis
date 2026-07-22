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
public class SensorData {
    private Long id;
    private Integer sensorId;
    private String metric;
    private Double value;
    private LocalDateTime recordTime;
}
