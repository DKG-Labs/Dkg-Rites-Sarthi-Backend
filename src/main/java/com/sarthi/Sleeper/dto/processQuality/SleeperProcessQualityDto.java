package com.sarthi.Sleeper.dto.processQuality;

import lombok.Data;

/** One plant row of RB → Sleeper → Process Inspection Quality. All quantities in Nos; every % is of inspected Nos. */
@Data
public class SleeperProcessQualityDto {
    private String plantId;
    private String plantName;
    private String companyName;
    private long totalProduced;      // verified production declared, cast in the period
    private long totalInspected;     // offered on IC-issued calls (accepted + rejected), IC date in the period
    private long inspectedSets;      // offered sets on Set PO items (info only)
    private long totalAccepted;
    private long totalRejected;
    private double rejectionPercent;
    private long surfaceRejected;
    private double surfacePercent;
    private long dimensionalRejected;
    private double dimensionalPercent;
    private long insertRejected;
    private double insertPercent;
    private long dowelRejected;
    private double dowelPercent;
    private long otherRejected;
    private double otherPercent;
}
