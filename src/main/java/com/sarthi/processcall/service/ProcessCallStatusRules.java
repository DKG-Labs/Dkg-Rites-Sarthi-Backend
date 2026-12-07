package com.sarthi.processcall.service;

import com.sarthi.processcall.ProcessCallConstants;

/** "Pending = raised, not yet under inspection" rules on the query rows of ProcessCallQueryRepository. */
final class ProcessCallStatusRules {

    private ProcessCallStatusRules() {
    }

    /** ERC row: latest wf status (or job status, or call status) is in the pre-inspection allow-list. */
    static boolean isErcPending(Object[] r) {
        return ProcessCallConstants.ERC_PRE_INSPECTION_STATUSES.contains(ercStatus(r));
    }

    static String ercStatus(Object[] r) {
        String wf = upper(r[6]);
        if (!wf.isEmpty()) return wf;
        String job = upper(r[7]);
        return !job.isEmpty() ? job : upper(r[8]);
    }

    /** Rail row: not withdrawn / cancelled, and latest action (none = just created) is before INITIATE_CALL. */
    static boolean isRailPending(Object[] r) {
        String action = upper(r[6]);
        String status = upper(r[7]) + " " + upper(r[8]);
        if (status.contains("WITHDRAW") || status.contains("CANCEL") || status.contains("COMPLETED")) return false;
        return action.isEmpty() || ProcessCallConstants.RAIL_PRE_INSPECTION_ACTIONS.contains(action);
    }

    static String railStatus(Object[] r) {
        String action = upper(r[6]);
        return action.isEmpty() ? "CREATED" : action;
    }

    static String upper(Object o) {
        return o == null ? "" : o.toString().trim().toUpperCase();
    }
}
