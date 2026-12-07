package com.sarthi.productionstatus.dto;

import java.util.List;

/**
 * Report filters shared by the summary and plant detail: zonal railways (PO railway code), product types
 * (ERC type / sleeper category / rail pad type), drawing nos. (Rail Pad) - each multi-select, empty = all -
 * and a free-text search.
 */
public record ProductionStatusFilterDTO(List<String> zones, List<String> productTypes, List<String> drawingNos,
                                        String search) {
}
