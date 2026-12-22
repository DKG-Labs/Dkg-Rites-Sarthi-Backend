package com.sarthi.SRailPad.dto.dashboard;

import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Monthly Analysis of Process Inspection (Rail Pad) — one plant. All quantities in Nos, whatever the PO UOM.
 * fy* = FY (1 April) up to the period end; month* = the selected period.
 * qtyUnderProcess = production-verification accepted in the FY − final IC offered (Nos) in the FY, never below 0.
 */
@Data
public class RailPadProcessAnalysisDto {
    private String vendorCode;
    private String plantId;
    private String plantName;
    private String companyName;

    private long fyInspected;
    private long fyAcceptance;
    private long fyRejection;
    private double fyRejectionPercentage;

    private long monthInspected;
    private long monthAcceptance;
    private long monthRejection;
    private double monthRejectionPercentage;

    private long finalOffered;
    private long qtyUnderProcess;

    /** Month process rejections by reason (Nos), keyed by RailPadRejectionBuckets.LABELS, in that order. */
    private Map<String, Long> monthDefects = new LinkedHashMap<>();
}
