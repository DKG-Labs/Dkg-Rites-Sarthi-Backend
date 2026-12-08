package com.sarthi.railpaddrawing.dto;

import java.math.BigDecimal;

/**
 * Add / edit one row of a Rail Pad drawing master. Only the fields of the chosen family are used:
 * PAD_TYPE: name, family, thicknessMm, sortOrder
 * GRSP / CGRSP: padTypeId, drawingNo, label, maxWeightG, weightTest, sortOrder
 * NCRGRSP: code, label, is6mm, is10mm, sortOrder
 * NCRGRSP_PART: drawingId (null = production declaration list), partDrawingNo, qtyPerSet, description, sortOrder
 */
public record RailPadDrawingSaveRequest(
        String name, String family, BigDecimal thicknessMm,
        Long padTypeId, String drawingNo, String label, BigDecimal maxWeightG, Boolean weightTest,
        String code, Boolean is6mm, Boolean is10mm,
        Long drawingId, String partDrawingNo, Integer qtyPerSet, String description,
        Integer sortOrder) {
}
