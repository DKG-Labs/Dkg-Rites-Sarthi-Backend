package com.sarthi.processcall.dto;

import java.time.LocalDateTime;

/** A pending process call raised more than 3 days ago (auto-withdraw candidate / dry-run row). */
public record OverdueProcessCallDto(
        String product,
        String callNo,
        String poNo,
        String poSr,
        String vendorCode,
        String unitOrPlant,
        LocalDateTime callDate,
        int ageDays,
        String status,
        Integer ercWorkflowTransitionId) {
}
