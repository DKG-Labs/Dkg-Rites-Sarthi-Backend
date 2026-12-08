package com.sarthi.callvalue.service;

import com.sarthi.callvalue.dto.AssignmentDecision;
import com.sarthi.callvalue.dto.CallValueInfoDto;

import java.math.BigDecimal;
import java.util.Collection;

/**
 * Call value (incl. GST) and the Regular-IE rule for automatic / manual IE assignment.
 * Call value = offered qty × PO item rate × (1 + GST % / 100); Rail Pad on a "Set" PO item uses sets.
 */
public interface CallValueService {

    /** Call value + mapped IEs (with Regular flag) of a call, for the Call Desk. */
    CallValueInfoDto getCallValueInfo(String product, String callNo);

    /** Call value incl. GST of a call of the given product (CallValueConstants.PRODUCT_*), null if not available. */
    BigDecimal getCallValue(String product, String callNo);

    /**
     * Auto-assignment check: below the limit → assign; at/above → every IE must be REGULAR, else park.
     * A call whose value cannot be calculated is parked.
     */
    AssignmentDecision checkAutoAssignment(String product, String callNo, Collection<Integer> mappedIeUserIds);

    /**
     * Manual assignment check: null when allowed without confirmation; otherwise the warning text
     * ("This call is ₹X (incl. GST); <IE> is not Regular. Assign anyway?").
     */
    String manualAssignmentWarning(String product, String callNo, Integer ieUserId);

    /** History note saved on the assignment row when a non-regular IE is confirmed for a high-value call. */
    String overrideNote(String product, String callNo, Integer ieUserId, Integer actionByUserId);

    /**
     * Guard for every manual assignment path (Call Desk verify, remap, CM assign).
     * No non-regular IE on a high-value call → returns null. Not confirmed → throws BusinessException with
     * errorType CALL_VALUE_CONFIRM (HTTP 400) and the warning text. Confirmed → returns the override note
     * to store in park_reason of the new workflow row (history).
     */
    String guardManualAssignment(String product, String callNo, Collection<Integer> ieUserIds,
                                 Boolean overrideConfirmed, Integer actionByUserId);

    /**
     * Runs the action (the workflow start / auto-forward) while the Rail Pad call being raised is not yet saved,
     * so its value is read from this object instead of rail_inspection_call.
     */
    void withPendingRailPadCall(com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall call, Runnable action);
}
