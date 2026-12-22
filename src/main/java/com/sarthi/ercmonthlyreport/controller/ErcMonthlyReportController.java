package com.sarthi.ercmonthlyreport.controller;

import com.sarthi.ercmonthlyreport.service.ErcMonthlyReportService;
import com.sarthi.ercmonthlyreport.service.MonthlyReportUploadService;
import com.sarthi.util.APIResponse;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

/** ERC monthly process inspection report (Railway Dashboard → Monthly Report). Read-only. */
@RestController
@RequestMapping("/api/erc-monthly-report")
@RequiredArgsConstructor
public class ErcMonthlyReportController {

    private final ErcMonthlyReportService service;
    /** Role check: Railway Board / Zonal Railway see only the uploaded report, not this system report. */
    private final MonthlyReportUploadService access;

    /** Firm-wise defect-wise rejection for the month, e.g. month=2026-11. */
    @GetMapping("/defects")
    public APIResponse defects(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        access.requireSystemView();
        return ResponseBuilder.getSuccessResponse(service.getDefectReport(month));
    }

    /** Unit-wise process inspection for the month (FY cumulative up to the month end), e.g. month=2026-11. */
    @GetMapping("/plants")
    public APIResponse plants(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        access.requireSystemView();
        return ResponseBuilder.getSuccessResponse(service.getPlantReport(month));
    }
}
