package com.sarthi.productionstatus.dto;

import java.time.LocalDate;

/**
 * One row of the plant detail: a production declaration or a Final IC acceptance, aggregated per
 * date x entry type x PO x product type (x IC for acceptance). All quantities in Nos.
 */
public record ProductionEntryDTO(
        LocalDate date,
        String entryType,
        String plantKey,
        String plantName,
        String poNo,
        String railway,
        String productType,
        String drawingNo,
        String shift,
        long qtyProduced,
        long qtyAccepted,
        String icNo) {
}
