package com.sarthi.SRailPad.controller;

import com.sarthi.SRailPad.dto.RailTransitionActionReqDto;
import com.sarthi.SRailPad.service.RailWorkflowService;
import com.sarthi.util.ResponseBuilder;
import com.sarthi.constant.AppConstant;
import com.sarthi.exception.ErrorDetails;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.sarthi.SRailPad.dto.RailpadRemapSubmitDto;

@RestController
@RequestMapping({"/railpad-workflow", "/api/railpad-workflow"})
@AllArgsConstructor
@Slf4j
public class RailWorkFlowController {

    private RailWorkflowService workflowService;

    @PostMapping("/initiateWorkflow")
    public ResponseEntity<Object> initiateWorkflow(@RequestParam String requestId, @RequestParam Long moduleId, @RequestParam Long workflowId, @RequestParam Long createdBy, @RequestParam String vendorCode, @RequestParam String plantId,  @RequestParam String shift)  {
        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.initiateWorkflow(requestId, moduleId, workflowId, createdBy, vendorCode, plantId, shift)), HttpStatus.OK);
    }

    @PostMapping("/performTransitionAction")
    public ResponseEntity<Object> performTransitionAction(@RequestBody RailTransitionActionReqDto railTransitionActionReqDto)  {
        System.out.println("[Workflow Controller] performTransitionAction hit for Request: " + railTransitionActionReqDto.getRequestId() + ", Action: " + railTransitionActionReqDto.getAction());
        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.performTransitionAction(railTransitionActionReqDto)), HttpStatus.OK);
    }

    @GetMapping("/allPendingWorkflowTransition")
    public ResponseEntity<Object> allPendingWorkflowTransition(
            @RequestParam String roleName,
            @RequestParam(required = false) Long assignedTo,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String plantId,
            @RequestParam(required = false) Long workflowId,
            @RequestParam(required = false) Long moduleId)  {

        Long effectiveAssignedTo = assignedTo != null ? assignedTo : userId;
        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.allPendingWorkflowTransitions(roleName, effectiveAssignedTo, plantId, workflowId, moduleId)), HttpStatus.OK);
    }

    @GetMapping("/WorkflowTransitionHistory")
    public ResponseEntity<Object> WorkflowTransitionHistory(@RequestParam String requestId)  {
        System.out.println("[Workflow Controller] WorkflowTransitionHistory hit for Request: " + requestId);
        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.workflowTransitionHistory(requestId)), HttpStatus.OK);
    }

    @GetMapping("/allCompletedCalls")
    public ResponseEntity<Object> AllCompletedTransition(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String plantId,
            @RequestParam(required = false) Long workflowId,
            @RequestParam(required = false) Long moduleId) {

        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.allCompletedWorkflowTransitions(userId, plantId, workflowId, moduleId)), HttpStatus.OK);
    }

    @GetMapping("/allFInalCallCompletedCalls")
    public ResponseEntity<Object> AllFinalCallCompletedTransition(
            @RequestParam(required = false) String plantId)  {
        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.allFinalCompletedWorkflowTransitions(plantId)), HttpStatus.OK);
    }

    @GetMapping({"/allClosedCalls", "/closed-calls", "/allFinalClosedCalls"})
    public ResponseEntity<Object> allClosedCalls(
            @RequestParam(required = false) String plantId,
            @RequestParam(required = false) Long userId)  {
        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.allFinalClosedWorkflowTransitions(plantId, userId)), HttpStatus.OK);
    }

    @GetMapping("/getMappedCompanyNames")
    public ResponseEntity<Object> getMappedCompanyNames(@RequestParam Long userId) {
        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.getMappedCompanyNames(userId)), HttpStatus.OK);
    }

    @GetMapping("/getPlantsByCompanyName")
    public ResponseEntity<Object> getPlantsByCompanyName(@RequestParam String companyName) {
        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(workflowService.getPlantsByCompanyName(companyName)), HttpStatus.OK);
    }

    @GetMapping("/mapped-plant-ids")
    public ResponseEntity<Object> getMappedPlantIds(@RequestParam Integer userId, @RequestParam String ieType) {
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(workflowService.getMappedPlantIdsForUser(userId, ieType)), HttpStatus.OK);
    }

    @GetMapping("/pendingVerifiedCalls")
    public ResponseEntity<Object> getPendingVerifiedCalls() {
        try {
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(workflowService.getPendingVerifiedCalls()),
                    HttpStatus.OK
            );
        } catch (Exception e) {
            return new ResponseEntity<>(
                    java.util.Map.of("status", "error", "message", e.getMessage() != null ? e.getMessage() : "Unknown error"),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    @GetMapping("/remap-available-users")
    public ResponseEntity<Object> getRemapAvailableUsers(
            @RequestParam(required = false) String rio,
            @RequestParam(required = false) String ieRole) {
        try {
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(workflowService.getRailpadRemapAvailableUsers(rio, ieRole)),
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

    @PostMapping("/reassign-user")
    public ResponseEntity<Object> reassignUser(@RequestBody RailpadRemapSubmitDto dto) {
        try {
            workflowService.submitRailpadRemap(dto);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse("User reassigned successfully"),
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
                    java.util.Map.of("status", "error", "message", "Reassignment failed: " + e.getMessage()),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    @PostMapping("/remap-submit")
    public ResponseEntity<Object> submitRemap(@RequestBody RailpadRemapSubmitDto dto) {
        try {
            workflowService.submitRailpadRemap(dto);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse("User reassigned successfully"),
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
                    java.util.Map.of("status", "error", "message", "Reassignment failed: " + e.getMessage()),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    @PostMapping("/remap-pending")
    public ResponseEntity<Object> submitPendingRemap(@RequestBody RailpadRemapSubmitDto dto) {
        try {
            workflowService.submitRailpadPendingRemap(dto);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse("Remapping successful"),
                    HttpStatus.OK
            );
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
        try {
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(workflowService.getCancelledCallsForPayment(plantId, vendorCode)),
                    HttpStatus.OK
            );
        } catch (Exception e) {
            return new ResponseEntity<>(
                    java.util.Map.of("status", "error", "message", "Failed to fetch cancelled calls: " + e.getMessage()),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    @GetMapping("/checkPlantPaymentBlock")
    public ResponseEntity<Object> checkPlantPaymentBlock(
            @RequestParam(required = false) String plantId,
            @RequestParam(required = false) String vendorCode) {
        try {
            boolean isBlocked = workflowService.isPlantBlockedForCallRaising(plantId, vendorCode);
            java.util.Map<String, Object> result = new java.util.HashMap<>();
            result.put("isBlocked", isBlocked);
            if (isBlocked) {
                result.put("message", "Call raising is blocked for this plant due to pending cancellation charges.");
            }
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(result),
                    HttpStatus.OK
            );
        } catch (Exception e) {
            return new ResponseEntity<>(
                    java.util.Map.of("status", "error", "message", "Failed to check plant block status: " + e.getMessage()),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    @GetMapping("/cancellation-details")
    public ResponseEntity<Object> getCancellationDetails(@RequestParam String callNo) {
        try {
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(workflowService.getCancellationDetails(callNo)),
                    HttpStatus.OK
            );
        } catch (Exception e) {
            return new ResponseEntity<>(
                    java.util.Map.of("status", "error", "message", "Failed to fetch cancellation details: " + e.getMessage()),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    /**
     * Proxies the IBS get-bill-details API call from the vendor frontend.
     * Keeps the IBS Bearer token server-side (never exposed to browser).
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

            // If IBS verified (resultFlag 1 = Both bill & payment, 2 = Bill confirmed / payment cleared) and callNo is provided, update liability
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
     * This unblocks call raising for the plant/vendor.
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
        try {
            workflowService.revertToInspection(requestId, deletedBy);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse("Call " + requestId + " reverted to Inspection stage successfully."),
                    HttpStatus.OK
            );
        } catch (Exception e) {
            log.error("Failed to revert call {} to inspection: ", requestId, e);
            return new ResponseEntity<>(
                    ResponseBuilder.getErrorResponse(new ErrorDetails(
                            HttpStatus.BAD_REQUEST.value(),
                            HttpStatus.BAD_REQUEST.value(),
                            AppConstant.ERROR_TYPE_ERROR,
                            "Failed to revert call: " + e.getMessage()
                    )),
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    @DeleteMapping("/back-to-ic-issuance/{requestId}")
    public ResponseEntity<Object> revertToIcIssuance(
            @PathVariable String requestId,
            @RequestParam(required = false) Integer deletedBy) {
        try {
            workflowService.revertToIcIssuance(requestId, deletedBy);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse("Call " + requestId + " reverted to IC Issuance stage successfully."),
                    HttpStatus.OK
            );
        } catch (Exception e) {
            log.error("Failed to revert call {} to IC issuance: ", requestId, e);
            return new ResponseEntity<>(
                    ResponseBuilder.getErrorResponse(new ErrorDetails(
                            HttpStatus.BAD_REQUEST.value(),
                            HttpStatus.BAD_REQUEST.value(),
                            AppConstant.ERROR_TYPE_ERROR,
                            "Failed to revert call: " + e.getMessage()
                    )),
                    HttpStatus.BAD_REQUEST
            );
        }
    }
}

