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
public class SystemStatus {
    private Long id;
    private Integer dispatchId;
    private Integer wheelTemp;
    private Double temp;
    private Double hum;
    private Integer baroPressure;
    private Integer rainfall;
    private Integer vis;
    private Integer vib;
    private Integer tilt;
    private Integer magnetClose;
    private Integer smoke;
    private Integer flame;
    private LocalDateTime recordTime;
}
