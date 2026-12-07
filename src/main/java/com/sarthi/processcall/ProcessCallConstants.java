package com.sarthi.processcall;

import java.util.Set;

/** Process calls (ERC EP / Rail Pad RPP): pending limit and daily auto-withdraw (docs/Process_Call_Limit_AutoWithdraw_Plan.md). */
public final class ProcessCallConstants {

    /** Max process calls per unit/plant + PO Sr. that are raised but not yet under inspection. */
    public static final int MAX_PENDING_PROCESS_CALLS = 5;

    /** A pending process call raised more than this many days ago is withdrawn by the daily job. */
    public static final int AUTO_WITHDRAW_AFTER_DAYS = 3;

    public static final String PRODUCT_ERC = "ERC";
    public static final String PRODUCT_RAIL_PAD = "RAIL_PAD";

    public static final String RESULT_WITHDRAWN = "WITHDRAWN";
    public static final String RESULT_FAILED = "FAILED";

    /**
     * ERC workflow statuses before inspection starts. Only these are auto-withdrawn; any other status
     * (inspection started, IC, unknown) is left alone.
     */
    public static final Set<String> ERC_PRE_INSPECTION_STATUSES = Set.of(
            "CREATED", "SUBMITTED", "RESUBMITTED", "VERIFIED", "CALL_REGISTERED",
            "IE_SCHEDULED", "SCHEDULED", "RESCHEDULED", "RE_SCHEDULED",
            "RETURNED", "RETURNED_BY_CM", "RETURN_TO_VENDOR", "ROUTED_CORRECTION",
            "PARKED", "PENDING", "PENDING_VERIFICATION");

    /** Rail Pad workflow actions before inspection starts (inspection starts at INITIATE_CALL). */
    public static final Set<String> RAIL_PRE_INSPECTION_ACTIONS = Set.of(
            "CREATED", "VERIFY", "MAIN_IE_SCHEDULE_CALL", "RESCHEDULE_CALL", "RESUBMIT",
            "RETURN", "RETURNED", "RETURN_TO_VENDOR", "FIX_ROUTING");

    private ProcessCallConstants() {
    }

    /** Remark written on the withdrawn call (visible in call history). */
    public static String autoWithdrawRemark(String callDate) {
        return "Auto-withdrawn by system: not under inspection within " + AUTO_WITHDRAW_AFTER_DAYS
                + " days of call date (" + callDate + ")";
    }
}
