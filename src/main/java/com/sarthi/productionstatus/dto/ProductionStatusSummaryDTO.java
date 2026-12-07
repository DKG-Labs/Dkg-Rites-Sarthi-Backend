package com.sarthi.productionstatus.dto;

import java.time.LocalDate;
import java.util.List;

/** Plant-wise summary for one product and date range, with grand totals. */
public record ProductionStatusSummaryDTO(
        String product,
        LocalDate from,
        LocalDate to,
        List<PlantStatusDTO> plants,
        PlantStatusDTO total,
        FilterOptionsDTO options) {
}
