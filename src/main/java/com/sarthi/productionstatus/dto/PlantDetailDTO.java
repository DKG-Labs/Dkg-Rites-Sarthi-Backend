package com.sarthi.productionstatus.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Plant detail: KPIs for the filtered rows + pending/eligible for the current FY (1 April .. To date), one page of rows, and the filter options.
 */
public record PlantDetailDTO(
        String product,
        String plantKey,
        String plantName,
        LocalDate from,
        LocalDate to,
        PlantStatusDTO kpis,
        List<ProductionEntryDTO> rows,
        long totalRows,
        int page,
        int size,
        List<String> productTypes,
        FilterOptionsDTO options) {
}
