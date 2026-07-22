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
public class Aircraft {
    private Integer aircraftId;
    private String registration;
    private String model;
    private String airline;
    private Integer isActive;
    private LocalDateTime createdAt;
}
