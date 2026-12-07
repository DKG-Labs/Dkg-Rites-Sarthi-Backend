package com.sarthi.service.Impl;

import com.sarthi.Sleeper.dto.SleeperRemapSubmitDto;
import com.sarthi.Sleeper.entity.SleeperWorkflowTransaction;
import com.sarthi.Sleeper.repository.SleeperWorkflowRepository;
import com.sarthi.Sleeper.service.SleeperWorkflowService;
import com.sarthi.SRailPad.dto.RailpadRemapSubmitDto;
import com.sarthi.SRailPad.entity.RailWorkflowTransaction;
import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import com.sarthi.SRailPad.repository.RailWorkflowTransactionRepository;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCallRepository;
import com.sarthi.SRailPad.service.RailWorkflowService;
import com.sarthi.dto.RemapSubmitDto;
import com.sarthi.dto.cm.CmAvailableIeDto;
import com.sarthi.dto.cm.CmBulkAssignRequestDto;
import com.sarthi.dto.cm.CmBulkAssignResponseDto;
import com.sarthi.dto.cm.CmBulkAssignResultItemDto;
import com.sarthi.entity.UserMaster;
import com.sarthi.entity.WorkflowTransition;
import com.sarthi.repository.IeProfileRepository;
import com.sarthi.repository.RioUserRepository;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.repository.UserRoleMasterRepository;
import com.sarthi.repository.WorkflowTransitionRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.service.CmCallAssignmentService;
import com.sarthi.service.WorkflowService;
import com.sarthi.util.RioUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Controlling Manager bulk assignment / reassignment service across ERC, Sleeper, and Rail Pad.
 * Delegates mutations to each module's existing remap service inside isolated per-call transactions
 * so Call Desk and IE workflows stay consistent without partial outer-transaction rollbacks.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class CmCallAssignmentServiceImpl implements CmCallAssignmentService {

    private static final Set<String> AUTHORIZED_MANAGER_ROLES = Set.of(
            "cm", "control manager", "controlling manager",
            "sbu head", "admin", "super admin", "rites admin",
            "rio help desk", "call_desk", "call desk"
    );

    private static final Set<String> MULTI_RIO_MANAGER_ROLES = Set.of(
            "sbu head", "admin", "super admin", "rites admin", "railway board"
    );

    private static final Set<String> TERMINAL_ERC_TOKENS = Set.of(
            "SEND_CALL_TO_IBS", "SENT_TO_IBS",
            "INSPECTION_COMPLETE_CONFIRM", "GENERATE_IC", "DSC_SIGN_IC",
            "CANCEL", "CANCELLED", "CALL_CANCELLED",
            "WITHDRAW", "WITHDRAWN",
            "REJECT", "REJECTED", "CALL_REJECTED",
            "COMPLETED", "CLOSED"
    );

    private static final Set<String> TERMINAL_MODULAR_TOKENS = Set.of(
            "SEND_CALL_TO_IBS", "SENT_TO_IBS",
            "GENERATE_IC", "DSC_SIGN_IC", "IC_ISSUE", "IC_GENERATION",
            "CANCEL", "CANCELLED", "CALL_CANCELLED",
            "WITHDRAW", "WITHDRAWN",
            "REJECT", "REJECTED", "CALL_REJECTED",
            "CLOSED"
    );

    private final UserMasterRepository userMasterRepository;
    private final UserRoleMasterRepository userRoleMasterRepository;
    private final IeProfileRepository ieProfileRepository;
    private final RioUserRepository rioUserRepository;
    private final WorkflowService workflowService;
    private final WorkflowTransitionRepository workflowTransitionRepository;
    private final InspectionCallRepository inspectionCallRepository;
    private final SleeperWorkflowService sleeperWorkflowService;
    private final SleeperWorkflowRepository sleeperWorkflowRepository;
    private final RailWorkflowService railWorkflowService;
    private final RailWorkflowTransactionRepository railWorkflowTransactionRepository;
    private final RailInspectionCallRepository railInspectionCallRepository;
    private final PlatformTransactionManager transactionManager;

    @Override
    public List<CmAvailableIeDto> getAvailableIes(String product, String stage, String rio, Boolean teamOnly) {
        return getAvailableIes(product, stage, rio, teamOnly, null);
    }

    @Override
    public List<CmAvailableIeDto> getAvailableIes(
            String product,
            String stage,
            String rio,
            Boolean teamOnly,
            List<String> callNumbers) {
        CallerContext caller = requireAuthorizedCaller();

        String targetProduct = RioUtil.normalizeProduct(product);
        String targetRole = (stage != null && !stage.isBlank()) ? RioUtil.normalizeIeRole(stage) : "";
        boolean onlyMyTeam = Boolean.TRUE.equals(teamOnly);

        List<UserMaster> allUsers = userMasterRepository.findAllUsersOptimized();
        if (allUsers == null || allUsers.isEmpty()) {
            return List.of();
        }

        Map<String, String> ieProfileRioMap = RioUtil.loadIeProfileRioMap(ieProfileRepository);
        Map<String, String> rioUserMap = RioUtil.loadRioUserMap(rioUserRepository);
        Map<Integer, List<String>> userRolesMap = RioUtil.loadUserRolesMap(userRoleMasterRepository, allUsers);

        String callRio = resolveRioFromCalls(callNumbers, ieProfileRioMap, rioUserMap);
        if (rio != null && !rio.trim().isEmpty() && callRio != null && !callRio.isBlank()
                && !RioUtil.isRioMatching(rio.trim(), callRio)) {
            throw new IllegalArgumentException("Selected calls belong to " + RioUtil.toDisplayRioName(callRio)
                    + ", which does not match requested RIO " + RioUtil.toDisplayRioName(rio) + ".");
        }
        String explicitOrCallRio = (rio != null && !rio.trim().isEmpty()) ? rio.trim() : callRio;
        String resolvedCallerRio = resolveCallerOwnRio(caller, ieProfileRioMap, rioUserMap);
        CallerContext scopedCaller = new CallerContext(caller.userId(), caller.employeeCode(), caller.cmOnly(), resolvedCallerRio);
        String requestedRio = resolveEffectiveFilterRio(scopedCaller, explicitOrCallRio, ieProfileRioMap, rioUserMap);
        Integer callerId = caller.userId();

        List<CmAvailableIeDto> result = new ArrayList<>();
        for (UserMaster u : allUsers) {
            if (u == null || u.getUserId() == null || !isUserActive(u)) {
                continue;
            }
            boolean underMyTeam = callerId != null && callerId.equals(u.getControllingManagerId());
            if (onlyMyTeam && !underMyTeam) {
                continue;
            }

            List<String> effectiveRoles = RioUtil.resolveEffectiveRoles(u, userRolesMap);
            boolean matchesAnyIeProduct = !targetProduct.isEmpty() || !targetRole.isEmpty()
                    ? RioUtil.isProductAndRoleMatching(effectiveRoles, u.getRoleName(), u.getProductType(), targetProduct, targetRole)
                    : (RioUtil.isProductAndRoleMatching(effectiveRoles, u.getRoleName(), u.getProductType(), "ERC", "")
                    || RioUtil.isProductAndRoleMatching(effectiveRoles, u.getRoleName(), u.getProductType(), "SLEEPER", "")
                    || RioUtil.isProductAndRoleMatching(effectiveRoles, u.getRoleName(), u.getProductType(), "RAILPAD", ""));

            if (!matchesAnyIeProduct) {
                continue;
            }

            String userRio = RioUtil.resolveUserRio(u, ieProfileRioMap, rioUserMap);
            if (requestedRio != null && !RioUtil.isRioMatching(requestedRio, userRio)) {
                continue;
            }

            String fullName = (u.getFullName() != null && !u.getFullName().isBlank())
                    ? u.getFullName().trim()
                    : u.getUsername();
            String roleCsv = (u.getRoleName() != null && !u.getRoleName().isBlank())
                    ? u.getRoleName()
                    : String.join(", ", effectiveRoles);

            result.add(new CmAvailableIeDto(
                    u.getUserId(),
                    u.getEmployeeCode(),
                    fullName,
                    roleCsv,
                    effectiveRoles,
                    u.getProductType(),
                    userRio,
                    u.getControllingManagerId(),
                    underMyTeam
            ));
        }

        result.sort(Comparator
                .comparing(CmAvailableIeDto::isUnderMyTeam).reversed()
                .thenComparing(d -> d.getFullName() != null ? d.getFullName().toLowerCase(Locale.ROOT) : ""));

        return result;
    }

    @Override
    public CmBulkAssignResponseDto bulkAssignCalls(CmBulkAssignRequestDto request) {
        CallerContext caller = requireAuthorizedCaller();

        if (request == null || request.getCallNumbers() == null || request.getCallNumbers().isEmpty()) {
            throw new IllegalArgumentException("At least one call number is required.");
        }
        if (request.getTargetUserId() == null) {
            throw new IllegalArgumentException("Target Inspection Engineer (targetUserId) is required.");
        }

        UserMaster targetUser = userMasterRepository.findByUserId(request.getTargetUserId())
                .orElseThrow(() -> new IllegalArgumentException("Target Inspection Engineer not found."));

        if (!isUserActive(targetUser)) {
            throw new IllegalArgumentException("Selected Inspection Engineer is inactive.");
        }

        Map<Integer, List<String>> roleMap = RioUtil.loadUserRolesMap(userRoleMasterRepository, List.of(targetUser));
        List<String> targetEffectiveRoles = RioUtil.resolveEffectiveRoles(targetUser, roleMap);
        Map<String, String> ieProfileRioMap = RioUtil.loadIeProfileRioMap(ieProfileRepository);
        Map<String, String> rioUserMap = RioUtil.loadRioUserMap(rioUserRepository);
        String targetUserRio = RioUtil.resolveUserRio(targetUser, ieProfileRioMap, rioUserMap);
        String resolvedCallerRio = resolveCallerOwnRio(caller, ieProfileRioMap, rioUserMap);
        CallerContext scopedCaller = new CallerContext(caller.userId(), caller.employeeCode(), caller.cmOnly(), resolvedCallerRio);

        if (scopedCaller.cmOnly() && scopedCaller.ownRio() != null && !scopedCaller.ownRio().isBlank()
                && targetUserRio != null && !targetUserRio.isBlank()
                && !RioUtil.isRioMatching(scopedCaller.ownRio(), targetUserRio)) {
            throw new IllegalArgumentException(
                    "Controlling Manager (" + RioUtil.toDisplayRioName(scopedCaller.ownRio())
                            + ") cannot assign calls to an IE from " + RioUtil.toDisplayRioName(targetUserRio) + ".");
        }
        String targetName = (targetUser.getFullName() != null && !targetUser.getFullName().isBlank())
                ? targetUser.getFullName().trim()
                : targetUser.getUsername();
        String targetDisplay = (targetUser.getEmployeeCode() != null && !targetUser.getEmployeeCode().isBlank())
                ? targetUser.getEmployeeCode().trim() + " - " + targetName
                : targetName;

        Set<String> uniqueCalls = new LinkedHashSet<>();
        for (String raw : request.getCallNumbers()) {
            if (raw != null && !raw.trim().isEmpty()) {
                uniqueCalls.add(raw.trim());
            }
        }
        if (uniqueCalls.isEmpty()) {
            throw new IllegalArgumentException("No valid call numbers provided.");
        }

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        List<CmBulkAssignResultItemDto> results = new ArrayList<>();
        int successCount = 0;
        int failureCount = 0;

        for (String callNo : uniqueCalls) {
            String product = detectProduct(callNo);
            try {
                String previousIe = txTemplate.execute(status ->
                        assignSingleCall(callNo, product, scopedCaller, targetUser, targetEffectiveRoles, targetUserRio, ieProfileRioMap, rioUserMap,
                                request.getOverrideConfirmed()));
                results.add(new CmBulkAssignResultItemDto(
                        callNo,
                        product,
                        true,
                        "Assigned successfully",
                        previousIe,
                        targetDisplay
                ));
                successCount++;
            } catch (Exception ex) {
                log.warn("CM bulk assign failed for call {} (targetUserId={}): {}", callNo, targetUser.getUserId(), ex.getMessage());
                results.add(new CmBulkAssignResultItemDto(
                        callNo,
                        product,
                        false,
                        ex.getMessage() != null ? ex.getMessage() : "Assignment failed",
                        null,
                        null
                ));
                failureCount++;
            }
        }

        log.info("CM bulk assign by user {} ({}) -> target {} ({}): total={}, success={}, failed={}, remarks={}",
                caller.userId(), caller.employeeCode(),
                targetUser.getUserId(), targetUser.getEmployeeCode(),
                uniqueCalls.size(), successCount, failureCount,
                request.getRemarks());

        return new CmBulkAssignResponseDto(
                uniqueCalls.size(),
                successCount,
                failureCount,
                targetUser.getUserId(),
                targetName,
                targetUser.getEmployeeCode(),
                results
        );
    }

    private String assignSingleCall(
            String callNo,
            String product,
            CallerContext caller,
            UserMaster targetUser,
            List<String> targetEffectiveRoles,
            String targetUserRio,
            Map<String, String> ieProfileRioMap,
            Map<String, String> rioUserMap,
            Boolean overrideConfirmed
    ) {
        String upperCall = callNo.toUpperCase(Locale.ROOT);
        String requiredIeRole = resolveRequiredIeRole(upperCall, product);

        if (!RioUtil.isProductAndRoleMatching(
                targetEffectiveRoles,
                targetUser.getRoleName(),
                targetUser.getProductType(),
                RioUtil.normalizeProduct(product),
                requiredIeRole)) {
            throw new IllegalArgumentException(
                    "Selected IE is not eligible for " + product + " ("
                            + ("PROCESS_IE".equals(requiredIeRole) ? "Process IE" : "Main IE") + ").");
        }

        String callRio = resolveSingleCallRio(callNo, ieProfileRioMap, rioUserMap);
        if (caller.cmOnly() && caller.ownRio() != null && !caller.ownRio().isBlank()
                && callRio != null && !callRio.isBlank()
                && !RioUtil.isRioMatching(caller.ownRio(), callRio)) {
            throw new IllegalArgumentException(
                    "Call " + callNo + " belongs to " + RioUtil.toDisplayRioName(callRio)
                            + " and cannot be reassigned by a " + RioUtil.toDisplayRioName(caller.ownRio()) + " Controlling Manager.");
        }
        if (callRio != null && !callRio.isBlank()
                && targetUserRio != null && !targetUserRio.isBlank()
                && !RioUtil.isRioMatching(callRio, targetUserRio)) {
            throw new IllegalArgumentException(
                    "Call " + callNo + " belongs to " + RioUtil.toDisplayRioName(callRio)
                            + " and cannot be assigned to an IE mapped to " + RioUtil.toDisplayRioName(targetUserRio) + ".");
        }

        if ("Sleeper".equals(product)) {
            return assignSleeperCall(callNo, targetUser, overrideConfirmed, caller.userId());
        }
        if ("Rail Pad".equals(product)) {
            return assignRailpadCall(callNo, targetUser, overrideConfirmed, caller.userId());
        }
        return assignErcCall(callNo, upperCall, targetUser, overrideConfirmed, caller.userId());
    }

    private String assignErcCall(String callNo, String upperCall, UserMaster targetUser,
                                 Boolean overrideConfirmed, Integer actionBy) {
        WorkflowTransition latest = workflowTransitionRepository.findTopByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
        if (latest == null) {
            throw new IllegalArgumentException("No workflow record found for ERC call " + callNo);
        }

        validateNotTerminalErc(latest, callNo);

        String stageCode = upperCall.startsWith("EP") ? "EP" : (upperCall.startsWith("EF") ? "EF" : "ER");
        String poiCode = inspectionCallRepository.findPoiByCallNo(callNo);

        Integer prevUserId = latest.getAssignedToUser();
        String prevEmpCode = null;
        String prevDisplay = "Unassigned";
        if (prevUserId != null) {
            Optional<UserMaster> prevUser = userMasterRepository.findByUserId(prevUserId);
            if (prevUser.isPresent()) {
                prevEmpCode = prevUser.get().getEmployeeCode();
                prevDisplay = formatUserDisplay(prevUser.get());
            } else {
                prevEmpCode = String.valueOf(prevUserId);
            }
        }

        String newEmpCode = (targetUser.getEmployeeCode() != null && !targetUser.getEmployeeCode().isBlank())
                ? targetUser.getEmployeeCode().trim()
                : String.valueOf(targetUser.getUserId());

        if (Objects.equals(prevUserId, targetUser.getUserId())) {
            throw new IllegalArgumentException("Call " + callNo + " is already assigned to " + formatUserDisplay(targetUser) + ".");
        }

        RemapSubmitDto dto = new RemapSubmitDto();
        dto.setCallNo(callNo);
        dto.setPoiCode(poiCode);
        dto.setPreviousEmpCode(prevEmpCode);
        dto.setNewEmpCode(newEmpCode);
        dto.setStage(stageCode);
        dto.setOverrideConfirmed(overrideConfirmed);
        dto.setActionBy(actionBy);
        workflowService.submitRemap(dto);

        return prevDisplay;
    }

    private String assignSleeperCall(String callNo, UserMaster targetUser, Boolean overrideConfirmed, Integer actionBy) {
        List<SleeperWorkflowTransaction> txList = sleeperWorkflowRepository.findByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
        SleeperWorkflowTransaction latestTx = (txList != null && !txList.isEmpty()) ? txList.get(0) : null;
        if (latestTx == null) {
            throw new IllegalArgumentException("No workflow record found for Sleeper call " + callNo);
        }

        validateNotTerminalModular(latestTx.getAction(), latestTx.getStatus(), latestTx.getJobStatus(), callNo);

        Integer oldUserId = latestTx.getAssignedToUser() != null ? latestTx.getAssignedToUser().intValue() : null;
        String prevDisplay = resolveUserDisplay(oldUserId);

        if (Objects.equals(oldUserId, targetUser.getUserId())) {
            throw new IllegalArgumentException("Call " + callNo + " is already assigned to " + formatUserDisplay(targetUser) + ".");
        }

        boolean isPendingVerification = isPendingVerificationState(latestTx.getAction(), latestTx.getStatus());

        SleeperRemapSubmitDto dto = new SleeperRemapSubmitDto();
        dto.setCallNo(callNo);
        dto.setPlantId(latestTx.getPlantId());
        dto.setOldUserId(oldUserId);
        dto.setNewUserId(targetUser.getUserId());
        dto.setUpdatePlantMapping(isPendingVerification);
        dto.setOverrideConfirmed(overrideConfirmed);
        dto.setActionBy(actionBy);
        sleeperWorkflowService.submitSleeperRemap(dto);

        return prevDisplay;
    }

    private String assignRailpadCall(String callNo, UserMaster targetUser, Boolean overrideConfirmed, Integer actionBy) {
        List<RailWorkflowTransaction> txList = railWorkflowTransactionRepository.findByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
        RailWorkflowTransaction latestTx = (txList != null && !txList.isEmpty()) ? txList.get(0) : null;

        String plantId = latestTx != null ? latestTx.getPlantId() : null;
        if ((plantId == null || plantId.isBlank())) {
            Optional<RailInspectionCall> optCall = railInspectionCallRepository.findByCallNo(callNo);
            if (optCall.isPresent()) {
                plantId = optCall.get().getPlantId();
            }
        }
        if (latestTx == null && (plantId == null || plantId.isBlank())) {
            throw new IllegalArgumentException("No workflow record found for Rail Pad call " + callNo);
        }

        if (latestTx != null) {
            validateNotTerminalModular(latestTx.getAction(), latestTx.getStatus(), latestTx.getJobStatus(), callNo);
        }

        Integer oldUserId = (latestTx != null && latestTx.getAssignedToUser() != null)
                ? latestTx.getAssignedToUser().intValue() : null;
        String prevDisplay = resolveUserDisplay(oldUserId);

        if (Objects.equals(oldUserId, targetUser.getUserId())) {
            throw new IllegalArgumentException("Call " + callNo + " is already assigned to " + formatUserDisplay(targetUser) + ".");
        }

        RailpadRemapSubmitDto dto = new RailpadRemapSubmitDto();
        dto.setCallNo(callNo);
        dto.setPlantId(plantId);
        dto.setOldUserId(oldUserId);
        dto.setNewUserId(targetUser.getUserId());
        dto.setOverrideConfirmed(overrideConfirmed);
        dto.setActionBy(actionBy);

        boolean isPendingVerification = latestTx == null
                || (isPendingVerificationState(latestTx.getAction(), latestTx.getStatus())
                && latestTx.getAssignedToUser() == null);

        if (isPendingVerification) {
            railWorkflowService.submitRailpadPendingRemap(dto);
        } else {
            railWorkflowService.submitRailpadRemap(dto);
        }

        return prevDisplay;
    }

    private static void validateNotTerminalErc(WorkflowTransition latest, String callNo) {
        String st = normalizeUpper(latest.getStatus());
        String act = normalizeUpper(latest.getAction());
        String job = normalizeUpper(latest.getJobStatus());

        if (TERMINAL_ERC_TOKENS.contains(st)
                || TERMINAL_ERC_TOKENS.contains(act)
                || TERMINAL_ERC_TOKENS.contains(job)
                || st.contains("CANCEL") || st.contains("WITHDRAW") || st.contains("REJECT")) {
            throw new IllegalArgumentException("Call " + callNo + " cannot be reassigned in status: "
                    + (latest.getStatus() != null ? latest.getStatus() : latest.getAction()));
        }
    }

    private static void validateNotTerminalModular(String action, String status, String jobStatus, String callNo) {
        String act = normalizeUpper(action);
        String st = normalizeUpper(status);
        String job = normalizeUpper(jobStatus);

        boolean finishCompleted = "FINISH".equals(act) && "COMPLETED".equals(st);
        if (finishCompleted
                || TERMINAL_MODULAR_TOKENS.contains(act)
                || TERMINAL_MODULAR_TOKENS.contains(st)
                || TERMINAL_MODULAR_TOKENS.contains(job)
                || act.contains("CANCEL") || st.contains("CANCEL")
                || act.contains("WITHDRAW") || st.contains("WITHDRAW")
                || act.contains("REJECT") || st.contains("REJECT")) {
            throw new IllegalArgumentException("Call " + callNo + " cannot be reassigned in status: "
                    + (action != null ? action : status));
        }
    }

    private static boolean isPendingVerificationState(String action, String status) {
        String act = normalizeUpper(action);
        String st = normalizeUpper(status);
        return "CREATED".equals(act)
                || "CREATED".equals(st)
                || "SUBMITTED".equals(st)
                || "PENDING_VERIFICATION".equals(st)
                || "RESUBMITTED".equals(st)
                || "RETURNED".equals(act)
                || "RETURNED".equals(st);
    }

    private static String detectProduct(String callNo) {
        String u = callNo.trim().toUpperCase(Locale.ROOT);
        if (u.startsWith("SR") || u.startsWith("SP") || u.startsWith("SF")) {
            return "Sleeper";
        }
        if (u.startsWith("RR") || u.startsWith("RP") || u.startsWith("RF")) {
            return "Rail Pad";
        }
        return "ERC";
    }

    private static String resolveRequiredIeRole(String upperCall, String product) {
        if ("Rail Pad".equals(product)) {
            if (upperCall.startsWith("RPP") || upperCall.startsWith("RP-")
                    || (upperCall.startsWith("RP") && !upperCall.startsWith("RPF") && !upperCall.startsWith("RPR"))) {
                return "PROCESS_IE";
            }
            return "MAIN_IE";
        }
        if ("Sleeper".equals(product)) {
            return upperCall.startsWith("SP") ? "PROCESS_IE" : "MAIN_IE";
        }
        return upperCall.startsWith("EP") ? "PROCESS_IE" : "MAIN_IE";
    }

    private String resolveCallerOwnRio(
            CallerContext caller,
            Map<String, String> ieProfileRioMap,
            Map<String, String> rioUserMap) {
        if (caller.ownRio() != null && !caller.ownRio().isBlank()) {
            return caller.ownRio();
        }
        String empCode = caller.employeeCode();
        if (empCode != null && !empCode.isBlank()) {
            String key = empCode.trim();
            if (rioUserMap != null && rioUserMap.get(key) != null && !rioUserMap.get(key).isBlank()) {
                return rioUserMap.get(key).trim();
            }
            if (ieProfileRioMap != null && ieProfileRioMap.get(key) != null && !ieProfileRioMap.get(key).isBlank()) {
                return ieProfileRioMap.get(key).trim();
            }
        }
        return null;
    }

    private String resolveEffectiveFilterRio(
            CallerContext caller,
            String explicitOrCallRio,
            Map<String, String> ieProfileRioMap,
            Map<String, String> rioUserMap) {
        String cleanRequested = (explicitOrCallRio != null && !explicitOrCallRio.trim().isEmpty())
                ? explicitOrCallRio.trim()
                : null;
        if (caller.cmOnly()) {
            // Pure Controlling Manager stays restricted to their own mapped RIO
            if (caller.ownRio() != null && !caller.ownRio().isBlank()) {
                return caller.ownRio();
            }
            return RioUtil.loggedInUserRio(cleanRequested, ieProfileRioMap, rioUserMap);
        }
        // Admin / SBU Head / multi-RIO manager: prefer the selected call's RIO so only that RIO's IEs load
        if (cleanRequested != null) {
            return cleanRequested;
        }
        return RioUtil.loggedInUserRio(null, ieProfileRioMap, rioUserMap);
    }

    private String resolveRioFromCalls(
            List<String> callNumbers,
            Map<String, String> ieProfileRioMap,
            Map<String, String> rioUserMap) {
        if (callNumbers == null || callNumbers.isEmpty()) {
            return null;
        }
        Set<String> resolvedCodes = new LinkedHashSet<>();
        for (String raw : callNumbers) {
            if (raw == null || raw.trim().isEmpty()) {
                continue;
            }
            String callRio = resolveSingleCallRio(raw.trim(), ieProfileRioMap, rioUserMap);
            String code = RioUtil.normalizeRio(callRio);
            if (!code.isEmpty()) {
                resolvedCodes.add(code);
                if (resolvedCodes.size() > 1) {
                    throw new IllegalArgumentException(
                            "Selected calls belong to multiple RIOs ("
                                    + resolvedCodes.stream().map(RioUtil::toDisplayRioName).collect(Collectors.joining(", "))
                                    + "). Please keep one RIO before assigning.");
                }
            }
        }
        if (resolvedCodes.size() == 1) {
            return RioUtil.toDisplayRioName(resolvedCodes.iterator().next());
        }
        return null;
    }

    private String resolveSingleCallRio(
            String callNo,
            Map<String, String> ieProfileRioMap,
            Map<String, String> rioUserMap) {
        String product = detectProduct(callNo);
        if ("Sleeper".equals(product)) {
            List<SleeperWorkflowTransaction> txList = sleeperWorkflowRepository.findByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
            if (txList != null) {
                for (SleeperWorkflowTransaction tx : txList) {
                    if (tx != null && tx.getRio() != null && !tx.getRio().isBlank()) {
                        return tx.getRio().trim();
                    }
                }
                for (SleeperWorkflowTransaction tx : txList) {
                    if (tx != null && tx.getAssignedToUser() != null) {
                        Optional<UserMaster> ie = userMasterRepository.findByUserId(tx.getAssignedToUser().intValue());
                        if (ie.isPresent()) {
                            String r = RioUtil.resolveUserRio(ie.get(), ieProfileRioMap, rioUserMap);
                            if (r != null && !r.isBlank()) return r;
                        }
                    }
                }
            }
            return null;
        }

        if ("Rail Pad".equals(product)) {
            List<RailWorkflowTransaction> txList = railWorkflowTransactionRepository.findByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
            if (txList != null) {
                for (RailWorkflowTransaction tx : txList) {
                    if (tx != null && tx.getRio() != null && !tx.getRio().isBlank()) {
                        return tx.getRio().trim();
                    }
                }
                for (RailWorkflowTransaction tx : txList) {
                    if (tx != null && tx.getAssignedToUser() != null) {
                        Optional<UserMaster> ie = userMasterRepository.findByUserId(tx.getAssignedToUser().intValue());
                        if (ie.isPresent()) {
                            String r = RioUtil.resolveUserRio(ie.get(), ieProfileRioMap, rioUserMap);
                            if (r != null && !r.isBlank()) return r;
                        }
                    }
                }
            }
            return null;
        }

        WorkflowTransition withRio = workflowTransitionRepository.findFirstByRequestIdAndRioIsNotNullOrderByWorkflowTransitionIdDesc(callNo);
        if (withRio != null && withRio.getRio() != null && !withRio.getRio().isBlank()) {
            return withRio.getRio().trim();
        }
        WorkflowTransition latest = workflowTransitionRepository.findTopByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
        if (latest != null && latest.getAssignedToUser() != null) {
            Optional<UserMaster> ie = userMasterRepository.findByUserId(latest.getAssignedToUser());
            if (ie.isPresent()) {
                String r = RioUtil.resolveUserRio(ie.get(), ieProfileRioMap, rioUserMap);
                if (r != null && !r.isBlank()) return r;
            }
        }
        return null;
    }

    private record CallerContext(Integer userId, String employeeCode, boolean cmOnly, String ownRio) {}

    private CallerContext requireAuthorizedCaller() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication required.");
        }

        Object principal = auth.getPrincipal();
        if (principal instanceof UserMaster caller) {
            String roleCsv = caller.getRoleName();
            if (roleCsv == null || roleCsv.isBlank()) {
                throw new AccessDeniedException("Insufficient permissions for CM call assignment.");
            }
            List<String> roles = Arrays.stream(roleCsv.split(","))
                    .map(r -> r.trim().toLowerCase(Locale.ROOT))
                    .filter(s -> !s.isEmpty())
                    .toList();
            boolean authorized = roles.stream().anyMatch(AUTHORIZED_MANAGER_ROLES::contains);
            if (!authorized) {
                throw new AccessDeniedException("Only Controlling Manager / SBU Head / Admin can assign calls.");
            }
            boolean multiRio = roles.stream().anyMatch(MULTI_RIO_MANAGER_ROLES::contains);
            String ownRio = (caller.getRio() != null && !caller.getRio().isBlank()) ? caller.getRio().trim() : null;
            return new CallerContext(caller.getUserId(), caller.getEmployeeCode(), !multiRio, ownRio);
        }

        boolean hasAuthorityRole = auth.getAuthorities() != null && auth.getAuthorities().stream()
                .map(a -> a.getAuthority() == null ? "" : a.getAuthority().replaceFirst("^ROLE_", "").replace('_', ' ').trim().toLowerCase(Locale.ROOT))
                .anyMatch(AUTHORIZED_MANAGER_ROLES::contains);
        if (hasAuthorityRole) {
            return new CallerContext(null, auth.getName(), false, null);
        }

        throw new AccessDeniedException("Only Controlling Manager / SBU Head / Admin can assign calls.");
    }

    private static boolean isUserActive(UserMaster u) {
        if (u.getStatus() == null || u.getStatus().isBlank()) {
            return true;
        }
        String s = u.getStatus().trim().toUpperCase(Locale.ROOT);
        return !"INACTIVE".equals(s) && !"DISABLED".equals(s) && !"DELETED".equals(s);
    }

    private String resolveUserDisplay(Integer userId) {
        if (userId == null) {
            return "Unassigned";
        }
        return userMasterRepository.findByUserId(userId)
                .map(CmCallAssignmentServiceImpl::formatUserDisplay)
                .orElse(String.valueOf(userId));
    }

    private static String formatUserDisplay(UserMaster u) {
        if (u == null) {
            return "Unassigned";
        }
        String name = (u.getFullName() != null && !u.getFullName().isBlank())
                ? u.getFullName().trim() : u.getUsername();
        return (u.getEmployeeCode() != null && !u.getEmployeeCode().isBlank())
                ? u.getEmployeeCode().trim() + " - " + name
                : name;
    }

    private static String normalizeUpper(String s) {
        return s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
    }
}
