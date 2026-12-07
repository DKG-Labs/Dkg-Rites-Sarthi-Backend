package com.sarthi.service.Impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.dto.IcDtos.InspectionCallRequestDto;
import com.sarthi.entity.WorkflowTransition;
import com.sarthi.entity.rawmaterial.InspectionCall;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.repository.WorkflowTransitionRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Validates and serializes ERC Inspection Call creation to block duplicate active calls
 * for the same Vendor + Unit/Place of Inspection + PO Serial Number + Inspection Stage,
 * while allowing simultaneous calls across different Units/POIs, PO Serial Numbers, or Stages.
 */
@Component
public class ErcCallDuplicateValidator {

    private static final Logger logger = LoggerFactory.getLogger(ErcCallDuplicateValidator.class);

    private static final int STRIPE_COUNT = 256;

    /**
     * Statuses from which a new call (any stage: RM, Process, Final) for the same unit + PO serial is allowed:
     * the earlier call's inspection has started. Only pending calls (created / verified / registered / scheduled) block.
     */
    private static final Set<String> INSPECTION_STARTED_STATUSES = Set.of(
            "INITIATE_INSPECTION",
            "VERIFY_PO_DETAILS",
            "ENTER_SHIFT_DETAILS_AND_START_INSPECTION",
            "PAUSE_INSPECTION_RESUME_NEXT_DAY",
            // inspection done, IC pending
            "INSPECTION_COMPLETE_CONFIRM",
            "GENERATE_IC",
            "DSC_SIGN_IC"
    );

    private final InspectionCallRepository inspectionCallRepository;
    private final WorkflowTransitionRepository workflowTransitionRepository;
    private final TransactionTemplate transactionTemplate;
    private final ReentrantLock[] lockStripes;

    @Autowired
    public ErcCallDuplicateValidator(
            InspectionCallRepository inspectionCallRepository,
            WorkflowTransitionRepository workflowTransitionRepository,
            @Autowired(required = false) PlatformTransactionManager transactionManager) {
        this.inspectionCallRepository = inspectionCallRepository;
        this.workflowTransitionRepository = workflowTransitionRepository;
        if (transactionManager != null) {
            TransactionTemplate template = new TransactionTemplate(transactionManager);
            template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
            template.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
            this.transactionTemplate = template;
        } else {
            this.transactionTemplate = null;
        }
        this.lockStripes = new ReentrantLock[STRIPE_COUNT];
        for (int i = 0; i < STRIPE_COUNT; i++) {
            this.lockStripes[i] = new ReentrantLock();
        }
    }

    /**
     * Acquires a striped lock keyed by (Vendor, Unit/POI, PO + Serial, Stage), commits the creation
     * within a READ_COMMITTED transaction before releasing the lock, and prevents concurrent double-creates.
     */
    public <T> T executeWithDuplicateLock(InspectionCallRequestDto request, Supplier<T> action) {
        String lockKey = buildLockKey(request);
        if (lockKey == null) {
            return runInTransaction(action);
        }

        ReentrantLock lock = lockStripes[Math.floorMod(lockKey.hashCode(), STRIPE_COUNT)];
        lock.lock();
        try {
            return runInTransaction(action);
        } finally {
            lock.unlock();
        }
    }

    private <T> T runInTransaction(Supplier<T> action) {
        if (transactionTemplate == null) {
            return action.get();
        }
        return transactionTemplate.execute(status -> action.get());
    }

    /**
     * Validates that no active inspection call already exists for the same
     * Vendor, Unit/Place of Inspection, PO Serial Number (with PO Number), and Inspection Stage.
     */
    public void validateNoDuplicateActiveCall(InspectionCallRequestDto request) {
        if (request == null) {
            return;
        }

        List<String> vendorVariants = buildVendorVariants(request.getVendorId());
        String normalizedStage = normalizeStage(request.getTypeOfCall());
        String normalizedSerial = extractNormalizedSerial(request.getPoSerialNo());
        String unitOrPoiKey = buildUnitOrPoiPresenceKey(request);

        // Preserve behavior when required identifying fields are absent
        if (vendorVariants.isEmpty() || normalizedStage.isEmpty()
                || normalizedSerial.isEmpty() || unitOrPoiKey.isEmpty()) {
            return;
        }

        String normalizedPoNo = extractNormalizedPoNo(request.getPoNo(), request.getPoSerialNo());

        List<InspectionCall> vendorCalls = inspectionCallRepository.findByVendorIdInOrderByCreatedAtDesc(vendorVariants);
        if (vendorCalls == null || vendorCalls.isEmpty()) {
            return;
        }

        List<InspectionCall> matchingKeyCalls = new ArrayList<>();
        for (InspectionCall existing : vendorCalls) {
            if (existing == null || existing.getIcNumber() == null) {
                continue;
            }
            if (!normalizedStage.equals(normalizeStage(existing.getTypeOfCall()))) {
                continue;
            }
            if (!normalizedSerial.equals(extractNormalizedSerial(existing.getPoSerialNo()))) {
                continue;
            }
            String existingPoNo = extractNormalizedPoNo(existing.getPoNo(), existing.getPoSerialNo());
            if (!normalizedPoNo.isEmpty() && !existingPoNo.isEmpty() && !normalizedPoNo.equals(existingPoNo)) {
                continue;
            }
            if (!isSameUnitOrPoi(request, existing)) {
                continue;
            }
            matchingKeyCalls.add(existing);
        }

        if (matchingKeyCalls.isEmpty()) {
            return;
        }

        List<String> icNumbers = new ArrayList<>(matchingKeyCalls.size());
        for (InspectionCall call : matchingKeyCalls) {
            icNumbers.add(call.getIcNumber());
        }

        Map<String, WorkflowTransition> latestTransitions = new HashMap<>();
        List<WorkflowTransition> transitions = workflowTransitionRepository.findLatestByRequestIds(icNumbers);
        if (transitions != null) {
            for (WorkflowTransition wt : transitions) {
                if (wt != null && wt.getRequestId() != null) {
                    latestTransitions.put(wt.getRequestId(), wt);
                }
            }
        }

        // Pending (not yet under inspection) calls for the same key. Process: up to 5 allowed, others: 1.
        List<String> pending = new ArrayList<>();
        String lastStatus = "";
        for (InspectionCall existing : matchingKeyCalls) {
            WorkflowTransition wt = latestTransitions.get(existing.getIcNumber());
            String effectiveStatus = resolveEffectiveStatus(existing, wt);
            if (isCallBlockingDuplicate(normalizedStage, existing.getIcNumber(), effectiveStatus)) {
                pending.add(existing.getIcNumber());
                lastStatus = effectiveStatus;
            }
        }
        int limit = maxPendingCalls(normalizedStage);
        if (pending.size() < limit) {
            return;
        }

        String unitLabel = !safeTrim(request.getUnitName()).isEmpty()
                ? safeTrim(request.getUnitName())
                : safeTrim(request.getPlaceOfInspection());
        String displaySerial = !safeTrim(request.getPoSerialNo()).isEmpty()
                ? safeTrim(request.getPoSerialNo())
                : normalizedSerial;
        String displayStage = !safeTrim(request.getTypeOfCall()).isEmpty()
                ? safeTrim(request.getTypeOfCall())
                : normalizedStage;

        String message = limit > 1
                ? String.format(
                        "Call limit reached: %d %s calls are already pending (not yet under inspection) for Unit/POI '%s' and PO Serial No '%s' (%s). A new call can be raised when one of them goes under inspection or is withdrawn.",
                        pending.size(), displayStage, unitLabel, displaySerial, String.join(", ", pending))
                : String.format(
                        "Duplicate inspection call blocked: an active %s call (%s, status: %s) already exists for Unit/POI '%s' and PO Serial No '%s'.",
                        displayStage, pending.get(0), lastStatus.isEmpty() ? "PENDING" : lastStatus, unitLabel, displaySerial);

        logger.warn("ERC call rejected (pending limit {}): vendor={}, stage={}, po={}, serial={}, unit={}, poi={}, pending={}",
                limit, vendorVariants.get(0), normalizedStage, normalizedPoNo, normalizedSerial,
                request.getUnitName(), request.getPlaceOfInspection(), pending);

        throw new BusinessException(new ErrorDetails(
                AppConstant.RECORD_ALREADY_EXIST,
                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION,
                message));
    }

    /** Max pending (not yet under inspection) calls per vendor + unit/POI + PO Sr. + stage. */
    static int maxPendingCalls(String normalizedStage) {
        return "PROCESS".equals(normalizedStage)
                ? com.sarthi.processcall.ProcessCallConstants.MAX_PENDING_PROCESS_CALLS
                : 1;
    }

    static String resolveEffectiveStatus(InspectionCall existing, WorkflowTransition latestTransition) {
        if (latestTransition != null && !safeTrim(latestTransition.getStatus()).isEmpty()) {
            return safeUpper(latestTransition.getStatus());
        }
        if (latestTransition != null && !safeTrim(latestTransition.getJobStatus()).isEmpty()) {
            return safeUpper(latestTransition.getJobStatus());
        }
        return safeUpper(existing != null ? existing.getStatus() : null);
    }

    static boolean isCallBlockingDuplicate(String normalizedStage, String icNumber, String status) {
        String normalizedStatus = safeUpper(status);
        if (normalizedStatus.isEmpty()) {
            return true;
        }

        if (isTerminalNonBlockingStatus(normalizedStatus)) {
            return false;
        }

        // Earlier call's inspection has started (any stage): a new call for the same unit + PO serial is allowed
        if (INSPECTION_STARTED_STATUSES.contains(normalizedStatus)) {
            return false;
        }

        return true;
    }

    static boolean isTerminalNonBlockingStatus(String normalizedStatus) {
        if (normalizedStatus.isEmpty()) {
            return false;
        }
        return normalizedStatus.contains("WITHDRAW")
                || normalizedStatus.contains("CANCEL")
                || normalizedStatus.contains("REJECT")
                || normalizedStatus.contains("IBS")
                || "CLOSED".equals(normalizedStatus);
    }

    static String buildLockKey(InspectionCallRequestDto request) {
        if (request == null) {
            return null;
        }
        String bareVendor = stripLeadingColons(request.getVendorId());
        String stage = normalizeStage(request.getTypeOfCall());
        String serial = extractNormalizedSerial(request.getPoSerialNo());
        String unitOrPoiKey = buildUnitOrPoiPresenceKey(request);
        if (bareVendor.isEmpty() || stage.isEmpty() || serial.isEmpty() || unitOrPoiKey.isEmpty()) {
            return null;
        }
        String poNo = extractNormalizedPoNo(request.getPoNo(), request.getPoSerialNo());
        return bareVendor + "|" + unitOrPoiKey + "|" + poNo + "/" + serial + "|" + stage;
    }

    private static String buildUnitOrPoiPresenceKey(InspectionCallRequestDto request) {
        String poi = safeUpper(request.getPlaceOfInspection());
        if (!poi.isEmpty()) {
            return "POI:" + poi;
        }
        String unit = safeUpper(request.getUnitName());
        if (!unit.isEmpty()) {
            String company = safeUpper(request.getCompanyName());
            return company.isEmpty() ? "UNIT:" + unit : "UNIT:" + company + "::" + unit;
        }
        return "";
    }

    static boolean isSameUnitOrPoi(InspectionCallRequestDto request, InspectionCall existing) {
        String reqPoi = safeUpper(request.getPlaceOfInspection());
        String exPoi = safeUpper(existing.getPlaceOfInspection());
        if (!reqPoi.isEmpty() && !exPoi.isEmpty()) {
            return reqPoi.equals(exPoi);
        }

        String reqUnit = safeUpper(request.getUnitName());
        String exUnit = safeUpper(existing.getUnitName());
        if (!reqUnit.isEmpty() && !exUnit.isEmpty()) {
            if (!reqUnit.equals(exUnit)) {
                return false;
            }
            String reqCompany = safeUpper(request.getCompanyName());
            String exCompany = safeUpper(existing.getCompanyName());
            if (!reqCompany.isEmpty() && !exCompany.isEmpty() && !reqCompany.equals(exCompany)) {
                return false;
            }
            return true;
        }

        // Neither both POIs nor both UnitNames match cleanly
        if (!reqPoi.isEmpty() && !exUnit.isEmpty() && reqPoi.equals(exUnit)) {
            return true;
        }
        if (!reqUnit.isEmpty() && !exPoi.isEmpty() && reqUnit.equals(exPoi)) {
            return true;
        }
        return Objects.equals(reqPoi, exPoi) && Objects.equals(reqUnit, exUnit)
                && (!reqPoi.isEmpty() || !reqUnit.isEmpty());
    }

    static List<String> buildVendorVariants(String vendorId) {
        String trimmed = safeTrim(vendorId);
        if (trimmed.isEmpty()) {
            return List.of();
        }
        String bare = stripLeadingColons(trimmed);
        if (bare.isEmpty()) {
            return List.of(trimmed);
        }
        String prefixed = ":" + bare;
        if (trimmed.equals(bare) || trimmed.equals(prefixed)) {
            return Arrays.asList(bare, prefixed);
        }
        return Arrays.asList(trimmed, bare, prefixed);
    }

    static String normalizeStage(String typeOfCall) {
        String upper = safeUpper(typeOfCall);
        if (upper.isEmpty()) {
            return "";
        }
        if (upper.contains("RAW") || "RM".equals(upper)) {
            return "RAW_MATERIAL";
        }
        if (upper.contains("PROCESS")) {
            return "PROCESS";
        }
        if (upper.contains("FINAL")) {
            return "FINAL";
        }
        return upper;
    }

    static String extractNormalizedPoNo(String poNo, String poSerialNo) {
        String rawPo = safeUpper(poNo);
        if (!rawPo.isEmpty()) {
            int slashIdx = rawPo.indexOf('/');
            return slashIdx >= 0 ? rawPo.substring(0, slashIdx).trim() : rawPo;
        }
        String rawSerial = safeUpper(poSerialNo);
        int slashIdx = rawSerial.indexOf('/');
        if (slashIdx > 0) {
            return rawSerial.substring(0, slashIdx).trim();
        }
        return "";
    }

    static String extractNormalizedSerial(String poSerialNo) {
        String raw = safeUpper(poSerialNo);
        if (raw.isEmpty()) {
            return "";
        }
        int lastSlash = raw.lastIndexOf('/');
        String serialPart = lastSlash >= 0 ? raw.substring(lastSlash + 1).trim() : raw;
        if (serialPart.isEmpty()) {
            return "";
        }
        // Strip leading zeros for numeric serial equality (e.g., "001" == "1")
        String stripped = serialPart.replaceFirst("^0+(?!$)", "");
        return stripped;
    }

    private static String stripLeadingColons(String value) {
        String trimmed = safeTrim(value);
        return trimmed.replaceFirst("^:+", "").trim();
    }

    private static String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String safeUpper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}
