package com.sarthi.railpaddrawing.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * All Rail Pad drawing masters in one response (docs/RailPad_Drawing_Masters_Plan.md). Inactive rows are
 * included with active=false so old calls still show their drawing; screens offer only active ones.
 */
public record RailPadDrawingsDto(
        List<PadType> padTypes,
        List<MainDrawing> grsp,
        List<MainDrawing> cgrsp,
        List<NcrgrspDrawing> ncrgrsp,
        List<Part> productionList) {

    public record PadType(Long id, String name, String family, BigDecimal thicknessMm, int sortOrder, boolean active) {
    }

    /** GRSP / CGRSP main drawing of a pad type, with the final inspection weight limit. */
    public record MainDrawing(Long id, String padType, String drawingNo, String label, BigDecimal maxWeightG,
                              boolean weightTest, int sortOrder, boolean active) {
    }

    /** NCRGRSP main drawing with its catalog parts (sub drawings x qty per set), in catalog order. */
    public record NcrgrspDrawing(Long id, String code, String label, boolean is6mm, boolean is10mm, int sortOrder,
                                 boolean active, List<Part> parts) {
    }

    public record Part(Long id, String drawingNo, int qtyPerSet, String description, int sortOrder, boolean active) {
    }
}
