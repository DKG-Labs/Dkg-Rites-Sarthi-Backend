package com.sarthi.Sleeper.controller;

import com.sarthi.Sleeper.dto.SleeperTransitionActionReqDto;
import com.sarthi.Sleeper.dto.SleeperWorkflowTransactionDto;
import com.sarthi.Sleeper.service.SleeperWorkflowService;
import com.sarthi.dto.WorkflowDtos.TransitionActionReqDto;
import com.sarthi.service.WorkflowService;
import com.sarthi.util.ResponseBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.sarthi.Sleeper.dto.SleeperRemapSubmitDto;

@RestController
@RequestMapping({"/sleeper-workflow", "/api/sleeper-workflow"})
public class SleeperWorkflow {

    @Autowired
    SleeperWorkflowService workflowService;

    @Autowired
    com.sarthi.Sleeper.repository.SleeperWorkflowRepository sleeperWorkflowRepository;

    /** Incoming RM module ids (5-10) and RM consumption module ids (13-18) per material card. */
    private static final String[][] RM_CARDS = {
            {"cement", "6", "14"}, {"hts", "5", "13"}, {"aggregate", "8", "16"},
            {"sgci", "9", "17"}, {"dowel", "10", "18"}, {"admixture", "7", "15"},
    };

    /**
     * IE "RM Inventory Management" cards. Exactly two SQL statements:
     * one UNION ALL for received stock, one GROUP BY for pending counts of all 12 modules.
     */
    @GetMapping("/rm-inventory-summary")
    public ResponseEntity<Object> rmInventorySummary(@RequestParam(required = false) String plantId) {
        String p = plantId == null ? "" : plantId.replaceAll("^[:\\s]+", "").trim();
        String plantArg = p.isEmpty() ? null : p;

        java.util.Map<String, Double> stock = new java.util.HashMap<>();
        for (Object[] r : sleeperWorkflowRepository.sumRmReceivedStock(plantArg)) {
            stock.put((String) r[0], ((Number) r[1]).doubleValue());
        }

        java.util.List<Long> moduleIds = new java.util.ArrayList<>();
        for (String[] c : RM_CARDS) { moduleIds.add(Long.valueOf(c[1])); moduleIds.add(Long.valueOf(c[2])); }
        java.util.Map<Long, Long> pending = new java.util.HashMap<>();
        for (Object[] r : sleeperWorkflowRepository.countLatestPendingForIeByModules(moduleIds, plantArg)) {
            pending.put(((Number) r[0]).longValue(), ((Number) r[1]).longValue());
        }

        java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();
        for (String[] c : RM_CARDS) {
            java.util.Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("currentStock", stock.getOrDefault(c[0], 0d));
            row.put("pendingProcurement", pending.getOrDefault(Long.valueOf(c[1]), 0L));
            row.put("pendingConsumption", pending.getOrDefault(Long.valueOf(c[2]), 0L));
            result.put(c[0], row);
        }
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(result), HttpStatus.OK);
    }

    @PostMapping("/initiateWorkflow")
    public ResponseEntity<Object> initiateWorkflow(@RequestParam String requestId, @RequestParam Long moduleId, @RequestParam Long workflowId, @RequestParam Long createdBy,@RequestParam String vendorCode,@RequestParam String plantId)  {
        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.initiateWorkflow(requestId, moduleId, workflowId, createdBy, vendorCode, plantId)), HttpStatus.OK);
    }

    @PostMapping("/performTransitionAction")
    public ResponseEntity<Object> performTransitionAction(@RequestBody SleeperTransitionActionReqDto transitionActionReqDto)  {
        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.performTransitionAction(transitionActionReqDto)), HttpStatus.OK);
    }

    @GetMapping("/allPendingWorkflowTransition")
    public ResponseEntity<Object> allPendingWorkflowTransition(
            @RequestParam String roleName,
            @RequestParam(required = false) Long assignedTo,
            @RequestParam(required = false) String rio,
            @RequestParam(required = false) String plantId) {

        return new ResponseEntity<Object>(
                ResponseBuilder.getSuccessResponse(workflowService.allPendingWorkflowTransitions(roleName, assignedTo, rio, plantId)), 
                HttpStatus.OK
        );
    }

    @GetMapping("/allPendingWorkflowTransitionModuelWise")
    public ResponseEntity<Object> allPendingWorkflowTransition(
            @RequestParam String roleName,
            @RequestParam Integer moduleId,
            @RequestParam(required = false) String plantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "workflowTransitionId"));

        return new ResponseEntity<>(
                ResponseBuilder.getSuccessResponse(
                        workflowService.allPendingWorkflowTransitionsBasedOnModule(
                                roleName,
                                moduleId,
                                plantId,
                                pageable)),
                HttpStatus.OK);
    }

    @GetMapping("/WorkflowTransitionHistory")
    public ResponseEntity<Object> WorkflowTransitionHistory(@RequestParam String requestId)  {

        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.workflowTransitionHistory(requestId)), HttpStatus.OK);
    }

    @GetMapping("/allCompletedCalls")
    public ResponseEntity<Object> AllCompletedTransition()  {

        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.allCompletedWorkflowTransitions()), HttpStatus.OK);
    }

    @GetMapping("/pendingVerifiedCalls")
    public ResponseEntity<Object> getPendingVerifiedCalls()  {
        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.getPendingVerifiedCalls()), HttpStatus.OK);
    }

    @GetMapping({"/allFInalCallCompletedCalls", "/allFinalCallCompletedCalls"})
    public ResponseEntity<Object> AllFinalCallCompletedTransition(
            @RequestParam(required = false) String plantId,
            @RequestParam(required = false) Long assignedTo,
            @RequestParam(required = false) Long assignedToUser,
            @RequestParam(required = false) Long userId)  {
        Long effectiveUserId = assignedTo != null ? assignedTo : (assignedToUser != null ? assignedToUser : userId);
        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.allFinalCompletedWorkflowTransitions(plantId, effectiveUserId)), HttpStatus.OK);
    }

    @GetMapping({"/allClosedCalls", "/closed-calls", "/allFinalClosedCalls"})
    public ResponseEntity<Object> allClosedCalls(
            @RequestParam(required = false) String plantId,
            @RequestParam(required = false) Long userId)  {

        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.allFinalClosedWorkflowTransitions(plantId, userId)), HttpStatus.OK);
    }

    @GetMapping("/allCompletedWorkflowTransitionModuleWise")
    public ResponseEntity<Object> allCompletedWorkflowTransition(
            @RequestParam Integer moduleId,
            @RequestParam(required = false) String plantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "workflowTransitionId"));

        return new ResponseEntity<>(
                ResponseBuilder.getSuccessResponse(
                        workflowService.allCompletedWorkflowTransitions(moduleId, plantId, pageable)),
                HttpStatus.OK);
    }

    @GetMapping("/remap-available-users")
    public ResponseEntity<Object> getRemapAvailableUsers(
            @RequestParam(required = false) String rio,
            @RequestParam(required = false) String ieRole) {
        try {
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(workflowService.getSleeperRemapAvailableUsers(rio, ieRole)),
                    HttpStatus.OK
            );
        } catch (Exception e) {
            return new ResponseEntity<>(
                    java.util.Map.of("status", "error", "message", e.getMessage() != null ? e.getMessage() : "Unknown error"),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    @GetMapping("/call-mapped-ie/{callNo}")
    public ResponseEntity<Object> getCallMappedIe(@PathVariable String callNo) {
        try {
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(workflowService.getMappedMainIeNameByCallNo(callNo)),
                    HttpStatus.OK
            );
        } catch (Exception e) {
            return new ResponseEntity<>(
                    java.util.Map.of("status", "error", "message", e.getMessage() != null ? e.getMessage() : "Unknown error"),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    @PostMapping("/remap-submit")
    public ResponseEntity<Object> submitRemap(@RequestBody SleeperRemapSubmitDto dto) {
        try {
            workflowService.submitSleeperRemap(dto);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse("Remapping successful"),
                    HttpStatus.OK
            );
        } catch (com.sarthi.exception.BusinessException e) {
            // e.g. call value rule confirmation (errorType CALL_VALUE_CONFIRM) – keep the standard error shape
            return new ResponseEntity<>(ResponseBuilder.getErrorResponse(e.getErrorDetails()), HttpStatus.BAD_REQUEST);
        } catch (RuntimeException e) {
            return new ResponseEntity<>(
                    java.util.Map.of("status", "error", "message", e.getMessage()),
                    HttpStatus.BAD_REQUEST
            );
        } catch (Exception e) {
            return new ResponseEntity<>(
                    java.util.Map.of("status", "error", "message", "Remapping failed: " + e.getMessage()),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    @GetMapping("/cancelledCallsForPayment")
    public ResponseEntity<Object> getCancelledCallsForPayment(
            @RequestParam(required = false) String plantId,
            @RequestParam(required = false) String vendorCode) {
        return new ResponseEntity<>(
                ResponseBuilder.getSuccessResponse(workflowService.getCancelledCallsForPayment(plantId, vendorCode)),
                HttpStatus.OK
        );
    }

    @GetMapping("/checkPlantPaymentBlock")
    public ResponseEntity<Object> checkPlantPaymentBlock(
            @RequestParam(required = false) String plantId,
            @RequestParam(required = false) String vendorCode) {
        boolean isBlocked = workflowService.isPlantBlockedForCallRaising(plantId, vendorCode);
        return new ResponseEntity<>(
                ResponseBuilder.getSuccessResponse(java.util.Map.of(
                        "blocked", isBlocked,
                        "plantId", plantId != null ? plantId : "",
                        "vendorCode", vendorCode != null ? vendorCode : ""
                )),
                HttpStatus.OK
        );
    }

    @GetMapping("/cancellationDetails/{callNo}")
    public ResponseEntity<Object> getCancellationDetails(@PathVariable String callNo) {
        return new ResponseEntity<>(
                ResponseBuilder.getSuccessResponse(workflowService.getCancellationDetails(callNo)),
                HttpStatus.OK
        );
    }

    @GetMapping("/getCancellationDetails")
    public ResponseEntity<Object> getCancellationDetailsByParam(@RequestParam String callNo) {
        return new ResponseEntity<>(
                ResponseBuilder.getSuccessResponse(workflowService.getCancellationDetails(callNo)),
                HttpStatus.OK
        );
    }

    /**
     * Proxies the IBS get-bill-details API call from the sleeper vendor frontend.
     * Request body: { callNo, caseNo, callDate (DD-MM-YYYY), ibsCallSno }
     */
    @PostMapping("/verify-ibs-payment")
    public ResponseEntity<Object> verifyIbsPayment(@RequestBody java.util.Map<String, Object> req) {
        try {
            String caseNo = (String) req.get("caseNo");
            String callDate = (String) req.get("callDate");
            String callNo = (String) req.get("callNo");
            Object snoObj = req.get("ibsCallSno");
            int ibsCallSno = 0;
            if (snoObj instanceof Integer) {
                ibsCallSno = (Integer) snoObj;
            } else if (snoObj instanceof String && !((String) snoObj).isBlank()) {
                try { ibsCallSno = Integer.parseInt(((String) snoObj).trim()); } catch (NumberFormatException ignored) {}
            }

            if (caseNo == null || caseNo.isBlank() || callDate == null || callDate.isBlank() || ibsCallSno == 0) {
                return new ResponseEntity<>(
                        java.util.Map.of("status", "error", "message", "caseNo, callDate, and ibsCallSno are required."),
                        HttpStatus.BAD_REQUEST
                );
            }

            java.util.Map<String, Object> ibsResponse = workflowService.verifyIbsPayment(caseNo, callDate, ibsCallSno);

            if (ibsResponse != null && callNo != null && !callNo.isBlank()) {
                Object rfObj = ibsResponse.get("resultFlag");
                int resultFlag = 0;
                if (rfObj instanceof Integer) {
                    resultFlag = (Integer) rfObj;
                } else if (rfObj instanceof String && !((String) rfObj).isBlank()) {
                    try { resultFlag = Integer.parseInt(((String) rfObj).trim()); } catch (Exception ignored) {}
                }
                if (resultFlag == 1 || resultFlag == 2) {
                    workflowService.markPaymentApprovedByIbs(callNo.trim());
                }
            }

            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(ibsResponse), HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>(
                    java.util.Map.of("status", "error", "message", "IBS verification failed: " + e.getMessage()),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    /**
     * Marks a cancelled call's payment as "Approved by RITES Finance" after IBS confirms the bill.
     * Request body: { callNo }
     */
    @PostMapping("/mark-payment-approved")
    public ResponseEntity<Object> markPaymentApproved(@RequestBody java.util.Map<String, Object> req) {
        try {
            String callNo = (String) req.get("callNo");
            if (callNo == null || callNo.isBlank()) {
                return new ResponseEntity<>(
                        java.util.Map.of("status", "error", "message", "callNo is required."),
                        HttpStatus.BAD_REQUEST
                );
            }
            workflowService.markPaymentApprovedByIbs(callNo.trim());
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(
                            java.util.Map.of("message", "Payment approved successfully. Call raising is now unblocked.", "callNo", callNo.trim())
                    ),
                    HttpStatus.OK
            );
        } catch (Exception e) {
            return new ResponseEntity<>(
                    java.util.Map.of("status", "error", "message", "Failed to mark payment approved: " + e.getMessage()),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    @DeleteMapping("/back-to-inspection/{requestId}")
    public ResponseEntity<Object> revertToInspection(
            @PathVariable String requestId,
            @RequestParam(required = false) Integer deletedBy) {
        workflowService.revertToInspection(requestId, deletedBy);
        return new ResponseEntity<>(
                ResponseBuilder.getSuccessResponse("Call " + requestId + " reverted to Inspection stage successfully."),
                HttpStatus.OK
        );
    }

    @DeleteMapping("/back-to-ic-issuance/{requestId}")
    public ResponseEntity<Object> revertToIcIssuance(
            @PathVariable String requestId,
            @RequestParam(required = false) Integer deletedBy) {
        workflowService.revertToIcIssuance(requestId, deletedBy);
        return new ResponseEntity<>(
                ResponseBuilder.getSuccessResponse("Call " + requestId + " reverted to IC Issuance stage successfully."),
                HttpStatus.OK
        );
    }
}
