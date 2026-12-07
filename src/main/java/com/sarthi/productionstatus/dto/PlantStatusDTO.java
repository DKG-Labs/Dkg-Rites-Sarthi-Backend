package com.sarthi.productionstatus.dto;

/**
 * Summary row per plant x product type x drawing no. (Rail Pad) (ERC type / sleeper category / rail pad type) x zonal railway; null type
 * and railway on the total and plant-detail KPIs. produced / accepted = within the selected range; pending / eligible = running balance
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
