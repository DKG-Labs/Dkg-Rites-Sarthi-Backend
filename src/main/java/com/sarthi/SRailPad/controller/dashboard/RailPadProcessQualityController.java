package com.sarthi.SRailPad.controller.dashboard;

import com.sarthi.SRailPad.service.dashboard.RailPadProcessQualityService;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Railway Board → Rail Pad → Process Inspection Quality (list view, popups). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/rail-dashboard/process-quality")
public class RailPadProcessQualityController {

    private final RailPadProcessQualityService service;

    @GetMapping
    public ResponseEntity<Object> getPlantWiseQuality(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.getPlantWiseQuality(startDate, endDate)));
    }

    /** Reports → Monthly Analysis of Process Inspection (FY + period, Nos, qty under process). */
    @GetMapping("/monthly-analysis")
    public ResponseEntity<Object> getMonthlyAnalysis(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.getMonthlyAnalysis(startDate, endDate)));
    }

    @GetMapping("/month-wise")
    public ResponseEntity<Object> getPlantMonthWise(
            @RequestParam String plantId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.getPlantMonthWise(plantId, startDate, endDate)));
    }

    @GetMapping("/po-details")
    public ResponseEntity<Object> getPlantPoDetails(@RequestParam String plantId) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.getPlantPoDetails(plantId)));
    }

    @GetMapping("/open-calls")
    public ResponseEntity<Object> getPoOpenCalls(@RequestParam String poNo, @RequestParam String plantId) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.getPoOpenCalls(poNo, plantId)));
    }
}
