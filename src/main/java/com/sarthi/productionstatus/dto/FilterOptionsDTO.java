package com.sarthi.productionstatus.dto;

import java.util.List;

/** Values available for the report filters (from the loaded history, sorted). */
public record FilterOptionsDTO(List<String> railways, List<String> productTypes, List<String> drawingNos) {
}
