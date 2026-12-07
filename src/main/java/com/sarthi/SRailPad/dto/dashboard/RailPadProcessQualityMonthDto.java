package com.sarthi.SRailPad.dto.dashboard;

import lombok.Data;

/** Month-wise process rejection of one plant + UOM (rejection % popup). Quantities in Nos. */
@Data
public class RailPadProcessQualityMonthDto {
    private String month; // yyyy-MM
    private long inspected;
    private long processRejected;
    private double processRejPercent;
    private long shortMoulding;
    private long bubblesBlisters;
    private long surfaceRoughness;
    private long sizeShape;
    private long other;
}
