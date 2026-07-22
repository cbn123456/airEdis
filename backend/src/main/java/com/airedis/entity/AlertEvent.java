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
public class AlertEvent {
    private Integer alertId;
    private Integer sensorId;
    private String alertMetric;
    private Integer alertValue;
    private String alertType;
    private String status;
    private LocalDateTime eventTime;
    private LocalDateTime resolveTime;
}
