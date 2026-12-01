package com.sarthi.controller;

import com.sarthi.dto.cm.CmAvailableIeDto;
import com.sarthi.dto.cm.CmBulkAssignRequestDto;
import com.sarthi.dto.cm.CmBulkAssignResponseDto;
import com.sarthi.service.CmCallAssignmentService;
import com.sarthi.util.ResponseBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cm/calls")
public class CmCallAssignmentController {

    @Autowired
    private CmCallAssignmentService cmCallAssignmentService;

    @Autowired(required = false)
    private com.sarthi.service.CallIeStatusSnapshotService callIeStatusSnapshotService;

    @GetMapping("/available-ies")
    public ResponseEntity<Object> getAvailableIes(
            @RequestParam(required = false) String product,
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String rio,
            @RequestParam(required = false, defaultValue = "false") Boolean teamOnly,
            @RequestParam(required = false) List<String> callNumbers) {
        try {
            List<CmAvailableIeDto> ies = cmCallAssignmentService.getAvailableIes(product, stage, rio, teamOnly, callNumbers);
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(ies), HttpStatus.OK);
        } catch (AccessDeniedException e) {
            return new ResponseEntity<>(Map.of("status", "error", "message", e.getMessage()), HttpStatus.FORBIDDEN);
        } catch (IllegalArgumentException e) {
            return new ResponseEntity<>(Map.of("status", "error", "message", e.getMessage()), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            return new ResponseEntity<>(
                    Map.of("status", "error", "message", e.getMessage() != null ? e.getMessage() : "Failed to load IEs"),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PostMapping("/bulk-assign")
    public ResponseEntity<Object> bulkAssignCalls(@RequestBody CmBulkAssignRequestDto request) {
        try {
            CmBulkAssignResponseDto response = cmCallAssignmentService.bulkAssignCalls(request);
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(response), HttpStatus.OK);
        } catch (AccessDeniedException e) {
            return new ResponseEntity<>(Map.of("status", "error", "message", e.getMessage()), HttpStatus.FORBIDDEN);
        } catch (IllegalArgumentException e) {
            return new ResponseEntity<>(Map.of("status", "error", "message", e.getMessage()), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            return new ResponseEntity<>(
                    Map.of("status", "error", "message", e.getMessage() != null ? e.getMessage() : "Bulk assignment failed"),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @GetMapping("/{callNo}/ie-snapshots")
    public ResponseEntity<Object> getSnapshotsForCall(@PathVariable String callNo) {
        try {
            java.util.List<com.sarthi.dto.CallIeStatusSnapshotDto> snapshots = callIeStatusSnapshotService != null
                    ? callIeStatusSnapshotService.getSnapshotsByCallNo(callNo)
                    : java.util.Collections.emptyList();
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(snapshots), HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>(
                    Map.of("status", "error", "message", e.getMessage() != null ? e.getMessage() : "Failed to load IE snapshots"),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @GetMapping("/ie-snapshots")
    public ResponseEntity<Object> searchSnapshots(
            @RequestParam(required = false) String callNo,
            @RequestParam(required = false) String product,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate fromDate,
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate toDate,
            @RequestParam(required = false) String callRio,
            @RequestParam(required = false) String ieRio,
            @RequestParam(required = false) Integer ieUserId,
            @RequestParam(required = false) Integer cmUserId,
            @RequestParam(required = false) Integer limit) {
        try {
            if (callIeStatusSnapshotService == null) {
                return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(java.util.Collections.emptyList()), HttpStatus.OK);
            }
            java.util.List<com.sarthi.dto.CallIeStatusSnapshotDto> snapshots =
                    (callNo != null && !callNo.trim().isEmpty())
                            ? callIeStatusSnapshotService.getSnapshotsByCallNo(callNo)
                            : callIeStatusSnapshotService.searchSnapshots(
                                    product, eventType, fromDate, toDate, callRio, ieRio, ieUserId, cmUserId, limit);
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(snapshots), HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>(
                    Map.of("status", "error", "message", e.getMessage() != null ? e.getMessage() : "Failed to search IE snapshots"),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }
}
