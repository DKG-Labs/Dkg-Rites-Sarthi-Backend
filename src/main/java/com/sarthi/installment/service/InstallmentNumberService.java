package com.sarthi.installment.service;

import com.sarthi.installment.dto.InstallmentNumbers;

/**
 * Offered / Passed installment numbers per PO + stage (docs/IC_Installment_Number_Plan.md):
 * Offered +1 for every non-withdrawn call in raise order; Passed +1 only for Accepted / Partially Accepted calls.
 * Sleeper Final uses the same rule in SQL (SleeperInspectionCallRepository.getSleeperIcData).
 */
public interface InstallmentNumberService {

    /** ERC RM / Process / Final call; null when the call is not found. */
    InstallmentNumbers forErcCall(String callNo);

    /** Rail Pad Process / Final call; null when the call is not found. */
    InstallmentNumbers forRailPadCall(String callNo);
}
