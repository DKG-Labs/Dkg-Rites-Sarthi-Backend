package com.sarthi.railpaddrawing;

import java.util.List;

/**
 * Editable Rail Pad drawing master tables. Table / column names are fixed here (never taken from a request).
 * codeColumn = the drawing number / code that is locked once a call uses it (null = no lock).
 */
public enum RailPadDrawingFamily {

    PAD_TYPE("railpad_pad_type", null, List.of("name", "family", "thickness_mm", "sort_order")),
    GRSP("railpad_grsp_drawing", "drawing_no", List.of("pad_type_id", "drawing_no", "label", "max_weight_g", "weight_test", "sort_order")),
    CGRSP("railpad_cgrsp_drawing", "drawing_no", List.of("pad_type_id", "drawing_no", "label", "max_weight_g", "weight_test", "sort_order")),
    NCRGRSP("railpad_ncrgrsp_drawing", "code", List.of("code", "label", "is_6mm", "is_10mm", "sort_order")),
    NCRGRSP_PART("railpad_ncrgrsp_part", null, List.of("drawing_id", "part_drawing_no", "qty_per_set", "description", "sort_order"));

    private final String table;
    private final String codeColumn;
    private final List<String> columns;

    RailPadDrawingFamily(String table, String codeColumn, List<String> columns) {
        this.table = table;
        this.codeColumn = codeColumn;
        this.columns = columns;
    }

    public String table() {
        return table;
    }

    public String codeColumn() {
        return codeColumn;
    }

    public List<String> columns() {
        return columns;
    }
}
