package com.sarthi.Sleeper.dto.processQuality;

import lombok.Data;

/** Month-wise (IC month) figures of one plant, for the rejection % popup. Nos. */
@Data
public class SleeperProcessQualityMonthDto {
    private String month; // yyyy-MM
    private long inspected;
    private long rejected;
    private double rejectionPercent;
}
