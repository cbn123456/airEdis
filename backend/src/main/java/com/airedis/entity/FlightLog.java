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
public class FlightLog {
    private Integer logId;
    private Integer dispatchId;
    private Integer aircraftId;
    private Integer flightId;
    private LocalDateTime takeoffTime;
    private LocalDateTime landingTime;
    private Integer flightDuration;
    private Integer landingCount;
    private String remarks;
    private LocalDateTime createdAt;
}
