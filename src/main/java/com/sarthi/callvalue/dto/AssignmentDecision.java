package com.sarthi.callvalue.dto;

import java.math.BigDecimal;

/**
 * Result of the call value rule for one call.
 *
 * @param callValue  call value incl. GST (Rs), null when it could not be calculated
 * @param parkReason null = auto-assign allowed; otherwise the call stays at Call Desk with this reason
 */
public record AssignmentDecision(BigDecimal callValue, String parkReason) {

    public boolean parked() {
        return parkReason != null;
    }
}
