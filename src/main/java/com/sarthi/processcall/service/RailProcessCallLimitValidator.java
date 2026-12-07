package com.sarthi.processcall.service;

import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import com.sarthi.constant.AppConstant;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.processcall.ProcessCallConstants;
import com.sarthi.processcall.repository.ProcessCallQueryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Rail Pad process call (RPP) raise check: max 5 calls per plant + PO Sr. that are not yet under inspection.
 * A call that goes under inspection (or is withdrawn / cancelled) frees a slot.
 */
@Component
@RequiredArgsConstructor
public class RailProcessCallLimitValidator {

    private final ProcessCallQueryRepository queryRepository;

    public void validate(RailInspectionCall call) {
        if (call == null || !"PROCESS".equalsIgnoreCase(call.getCallType())) return;
        String plant = clean(call.getPlantId());
        String poNo = call.getPoNo() == null ? "" : call.getPoNo().trim();
        String poSr = call.getPoSr() == null ? "" : call.getPoSr().trim();
        if (plant.isEmpty() || poNo.isEmpty()) return;

        List<String> pending = queryRepository.findRailProcessCallsOfPlantPoSr(plant, poNo, poSr).stream()
                .filter(ProcessCallStatusRules::isRailPending)
                .map(r -> String.valueOf(r[0]))
                .toList();
        if (pending.size() >= ProcessCallConstants.MAX_PENDING_PROCESS_CALLS) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.RECORD_ALREADY_EXIST,
                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                    AppConstant.ERROR_TYPE_VALIDATION,
                    String.format("Call limit reached: %d process calls are already pending (not yet under inspection) "
                                    + "for plant '%s' and PO Sr. '%s/%s' (%s). A new call can be raised when one of them "
                                    + "goes under inspection or is withdrawn.",
                            pending.size(), plant, poNo, poSr, String.join(", ", pending))));
        }
    }

    private static String clean(String plantId) {
        String p = plantId == null ? "" : plantId.trim();
        return p.startsWith(":") ? p.substring(1).trim() : p;
    }
}
