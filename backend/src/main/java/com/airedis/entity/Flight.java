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
public class Flight {
    private Integer flightId;
    private String flightNum;
    private Integer aircraftId;
    private String departure;
    private String arrival;
    private LocalDateTime scheduledTime;
    private String status;
}
