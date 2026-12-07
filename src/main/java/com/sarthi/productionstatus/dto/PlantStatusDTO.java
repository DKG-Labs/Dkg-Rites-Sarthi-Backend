package com.sarthi.productionstatus.dto;

/**
 * Summary row per plant (unit): productType / railway / drawingNo list the plant's values comma-separated (only the filtered
 * ones when a filter is set); null on the total and plant-detail KPIs. produced / accepted = within the selected range; pending / eligible = running balance
 * (all production up to the To date - all Final IC qty up to the To date, never below 0). Eligible = pending.
 */
public record PlantStatusDTO(
        String plantKey,
        String plantName,
        String productType,
        String railway,
        String drawingNo,
        long produced,
        long accepted,
        long pending,
        long eligible) {
}
