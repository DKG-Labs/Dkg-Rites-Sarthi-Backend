package com.sarthi.processcall.controller;

import com.sarthi.mapping.service.MappingAccess;
import com.sarthi.processcall.service.ProcessCallAutoWithdrawService;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneId;

/** Admin: auto-withdrawn process calls log + dry-run preview of the next run (Admin / Super Admin only). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/process-call-auto-withdraw")
public class ProcessCallAutoWithdrawController {

    private final ProcessCallAutoWithdrawService service;
    private final MappingAccess access;

    /** Calls the next daily run would withdraw – nothing is changed. */
    @GetMapping("/preview")
    public ResponseEntity<Object> preview() {
        access.requireAdmin();
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.findOverdue()));
    }

    @GetMapping("/logs")
    public ResponseEntity<Object> logs(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        access.requireAdmin();
        LocalDate end = to != null ? to : LocalDate.now(ZoneId.of("Asia/Kolkata"));
        LocalDate start = from != null ? from : end.minusDays(30);
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.getLogs(start, end, page, size)));
    }
}
