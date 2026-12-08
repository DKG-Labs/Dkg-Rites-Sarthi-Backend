package com.sarthi.installment.dto;

/**
 * Offered / Passed installment numbers of one call, as shown on its IC
 * (docs/IC_Installment_Number_Plan.md). "–" when the number does not apply.
 */
public record InstallmentNumbers(String offered, String passed) {

    /** Shown when a call takes no number (withdrawn; or not Accepted / Partially Accepted for Passed). */
    public static final String NOT_APPLICABLE = "–";
}
