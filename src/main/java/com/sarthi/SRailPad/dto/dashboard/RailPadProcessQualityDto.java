package com.sarthi.SRailPad.dto.dashboard;

import lombok.Data;

/**
 * One row of the RB Rail Pad Process Inspection Quality table: one plant, every quantity in Nos (pieces).
 * {@code inspectedSets} = offered sets of calls on a "Set" PO item (info only). Every % = rejected ÷ inspected Nos.
 */
@Data
public class RailPadProcessQualityDto {
    private String vendorCode;
    private String plantId;
    private String plantName;
    private String companyName;

    private long totalProduced;
    private long totalInspected;
    private long inspectedSets;
    private long totalAccepted;
    private long totalRejected;
    private double rejectionPercent;

    private long shortMouldingRejected;
    private double shortMouldingPercent;
    private long bubblesBlistersRejected;
    private double bubblesBlistersPercent;
    private long surfaceRoughnessRejected;
    private double surfaceRoughnessPercent;
    private long sizeShapeRejected;
    private double sizeShapePercent;
    private long otherRejected;
    private double otherPercent;
}
