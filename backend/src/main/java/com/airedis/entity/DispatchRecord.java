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
public class DispatchRecord {
    private Integer dispatchId;
    private Integer flightId;
    private Integer aircraftId;
    private Integer opId;
    private String status;
    private LocalDateTime dispatchTime;
    private LocalDateTime confirmTime;

    /** Transient join fields — populated by findRecent query */
    private transient String flightNum;
    private transient String aircraftReg;
    private transient String aircraftModel;
    private transient String opName;
    private transient String opLicense;
    private transient Double brakeTempAtRelease;
    private transient Double ambientTempAtRelease;
    private transient Double ambientHumidityAtRelease;
    private transient Integer baroPressure;
    private transient Integer visibility;
    private transient Integer rainfall;
    private transient Integer vib;
    private transient Integer tilt;
    private transient Integer smoke;
    private transient Integer flame;
    // For frontend display compatibility
    public String getEngineerName() { return opName; }
    public Integer getCheckPassCount() { return null; }
    public Integer getCheckTotalCount() { return null; }
    public String getFailReasons() { return null; }
    public String getReleaseStatus() { return status; }
    public String getRiskLevel() { return "GREEN"; }
    public String getDispatchSource() { return "LOCAL"; }
    public String getCreatedAt() { return dispatchTime != null ? dispatchTime.toString() : null; }
    public String getConfirmedAt() { return confirmTime != null ? confirmTime.toString() : null; }
}
