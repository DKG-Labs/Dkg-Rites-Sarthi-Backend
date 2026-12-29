package com.sarthi.controller;

import com.sarthi.dto.PoInspection2ndLevelSerialStatusDto;

import com.sarthi.dto.reports.FourthLevelInspectionDto;
import com.sarthi.dto.reports.PoInspection1stLevelStatusDto;
import com.sarthi.dto.reports.PoInspection3rdLevelCallStatusDto;
import com.sarthi.dto.reports.PoIssuedDetailDto;
import com.sarthi.dto.reports.IcAnnexuresReportDto;

import com.sarthi.dto.reports.*;

import com.sarthi.dto.summaryDtos.PoWiseDefectsData;
import com.sarthi.service.reports;
import com.sarthi.util.ResponseBuilder;
import com.sarthi.exception.ErrorDetails;
import jakarta.persistence.Access;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import com.sarthi.repository.WorkflowTransitionRepository;
import com.sarthi.dto.reports.IcIssuedCountDto;

@RestController
@RequestMapping("/api/reports")
public class reportsController {
        // Limits cm-* call lists to the logged-in CM (from JWT)
        @Autowired
        private com.sarthi.service.CmCallScopeService cmCallScopeService;

        @Autowired
        private reports reportService;

        @Autowired
        private WorkflowTransitionRepository workflowTransitionRepository;

        @Autowired
        private com.sarthi.SRailPad.repository.RailWorkflowTransactionRepository railWorkflowTransactionRepository;

        @Autowired
        private com.sarthi.Sleeper.repository.SleeperWorkflowRepository sleeperWorkflowRepository;

        @Autowired
        private com.sarthi.service.CmCallDocumentService cmCallDocumentService;

        @GetMapping("/region")
        public ResponseEntity<Object> getRegionByCallNo(@RequestParam String callNo) {
                try {
                        String region = reportService.getRegionByCallNo(callNo);
                        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(region), HttpStatus.OK);
                } catch (Exception e) {
                        return new ResponseEntity<>(ResponseBuilder.getErrorResponse(
                                        new ErrorDetails(500, 500, "ERROR", e.getMessage())),
                                        HttpStatus.INTERNAL_SERVER_ERROR);
                }
        }

        @GetMapping("/icIssuedCounts")
        public ResponseEntity<Object> getIcIssuedCounts(
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate,
                        @RequestParam(required = false) String product) {
                try {
                        java.time.LocalDateTime sDate = null;
                        java.time.LocalDateTime eDate = null;
                        if (startDate != null && !startDate.trim().isEmpty() && !"null".equalsIgnoreCase(startDate.trim()) && !"undefined".equalsIgnoreCase(startDate.trim())) {
                                try {
                                        sDate = java.time.LocalDate.parse(startDate.trim().substring(0, Math.min(10, startDate.trim().length()))).atStartOfDay();
                                } catch (Exception ignored) {}
                        }
                        if (endDate != null && !endDate.trim().isEmpty() && !"null".equalsIgnoreCase(endDate.trim()) && !"undefined".equalsIgnoreCase(endDate.trim())) {
                                try {
                                        eDate = java.time.LocalDate.parse(endDate.trim().substring(0, Math.min(10, endDate.trim().length()))).atTime(23, 59, 59);
                                } catch (Exception ignored) {}
                        }

                        if (product != null && (product.equalsIgnoreCase("RailPad") || product.equalsIgnoreCase("Rail Pad"))) {
                                List<Object[]> raw = railWorkflowTransactionRepository.getRailPadStagewiseCallCountsRaw(
                                                (vendorPlantCode == null || "null".equalsIgnoreCase(vendorPlantCode) || "all".equalsIgnoreCase(vendorPlantCode)) ? "" : vendorPlantCode.trim(),
                                                (zonalRailway == null || "null".equalsIgnoreCase(zonalRailway) || "all".equalsIgnoreCase(zonalRailway)) ? "" : zonalRailway.trim(),
                                                sDate, eDate);

                                long processIcIssued = 0;
                                long finalIcIssued = 0;
                                if (raw != null) {
                                        for (Object[] row : raw) {
                                                String stage = row[0] != null ? row[0].toString() : "";
                                                long icIssued = row[4] != null ? ((Number) row[4]).longValue() : 0L;
                                                if ("Process".equalsIgnoreCase(stage)) {
                                                        processIcIssued += icIssued;
                                                } else {
                                                        finalIcIssued += icIssued;
                                                }
                                        }
                                }

                                IcIssuedCountDto dto = new IcIssuedCountDto();
                                dto.setRmCount(0);
                                dto.setProcessCount(processIcIssued);
                                dto.setFinalCount(finalIcIssued);
                                dto.setTotal(processIcIssued + finalIcIssued);
                                return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(dto), HttpStatus.OK);
                        }

                        if (product != null && (product.equalsIgnoreCase("Sleeper") || product.equalsIgnoreCase("PSC Mainline Sleeper"))) {
                                String vCode = (vendorPlantCode != null && !vendorPlantCode.trim().isEmpty() && !"null".equalsIgnoreCase(vendorPlantCode.trim()) && !"all".equalsIgnoreCase(vendorPlantCode.trim())) ? vendorPlantCode.trim() : "";
                                String zRly = (zonalRailway != null && !zonalRailway.trim().isEmpty() && !"null".equalsIgnoreCase(zonalRailway.trim()) && !"all".equalsIgnoreCase(zonalRailway.trim())) ? zonalRailway.trim() : "";

                                Long sleeperIcIssued;
                                if (vCode.isEmpty() && zRly.isEmpty() && sDate == null && eDate == null) {
                                        sleeperIcIssued = sleeperWorkflowRepository.countAllSleeperIcIssued();
                                } else {
                                        sleeperIcIssued = sleeperWorkflowRepository.countSleeperIcIssuedSmart(vCode, zRly, sDate, eDate);
                                }

                                long finalIcIssued = sleeperIcIssued != null ? sleeperIcIssued : 0L;
                                IcIssuedCountDto dto = new IcIssuedCountDto();
                                dto.setRmCount(0);
                                dto.setProcessCount(0);
                                dto.setFinalCount(finalIcIssued);
                                dto.setTotal(finalIcIssued);
                                return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(dto), HttpStatus.OK);
                        }

                        String sDateStr = (startDate != null && !startDate.trim().isEmpty() && !"null".equalsIgnoreCase(startDate.trim()) && !"undefined".equalsIgnoreCase(startDate.trim())) ? startDate.trim() : null;
                        String eDateStr = (endDate != null && !endDate.trim().isEmpty() && !"null".equalsIgnoreCase(endDate.trim()) && !"undefined".equalsIgnoreCase(endDate.trim())) ? endDate.trim() + " 23:59:59" : null;
                        String vCode = (vendorPlantCode != null && !vendorPlantCode.trim().isEmpty() && !"null".equalsIgnoreCase(vendorPlantCode.trim()) && !"all".equalsIgnoreCase(vendorPlantCode.trim())) ? vendorPlantCode.trim() : null;
                        String zRly = (zonalRailway != null && !zonalRailway.trim().isEmpty() && !"null".equalsIgnoreCase(zonalRailway.trim()) && !"all".equalsIgnoreCase(zonalRailway.trim())) ? zonalRailway.trim() : null;

                        Map<String, Object> result = workflowTransitionRepository.getIcIssuedCounts(vCode, zRly, sDateStr, eDateStr);

                        IcIssuedCountDto dto = new IcIssuedCountDto();
                        if (result != null) {
                                long rmCount = result.get("rmCount") != null ? ((Number) result.get("rmCount")).longValue() : 0;
                                long processCount = result.get("processCount") != null
                                                ? ((Number) result.get("processCount")).longValue()
                                                : 0;
                                long finalCount = result.get("finalCount") != null
                                                ? ((Number) result.get("finalCount")).longValue()
                                                : 0;
                                dto.setRmCount(rmCount);
                                dto.setProcessCount(processCount);
                                dto.setFinalCount(finalCount);
                                dto.setTotal(rmCount + processCount + finalCount);
                        }
                        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(dto), HttpStatus.OK);
                } catch (Exception e) {
                        return new ResponseEntity<>(ResponseBuilder.getErrorResponse(
                                        new ErrorDetails(500, 500, "ERROR", e.getMessage())),
                                        HttpStatus.INTERNAL_SERVER_ERROR);
                }
        }

        @GetMapping("/1stLevelReportPoData")
        public ResponseEntity<Object> get1stLevelReportPoData() {
                List<PoInspection1stLevelStatusDto> list = reportService.getPoInspection1stLevelStatusList();
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
        }

        @GetMapping("/2ndLevelReportPoSerialData/{poNumber}")
        public ResponseEntity<Object> getClustersByRegion(@PathVariable String poNumber) {
                List<PoInspection2ndLevelSerialStatusDto> list = reportService.getSerialStatusByPoNo(poNumber);
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
        }

        @GetMapping("/3rdLevelReportICData/{poNo}/{callNo}")
        public ResponseEntity<Object> getInspectionDataBasedOnSerialNo(@PathVariable String poNo,
                        @PathVariable String callNo) {
                List<PoInspection3rdLevelCallStatusDto> list = reportService.getCallWiseStatusBy(poNo, callNo);
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
        }

        @GetMapping("/3rdLevelReportICData")
        public ResponseEntity<Object> getInspectionDataBasedOnSerialNo(

                        @RequestParam String callNo,
                        @RequestParam String poNo,

                        @RequestParam(defaultValue = "0") int page,

                        @RequestParam(defaultValue = "20") int size) {

                Page<PoInspection3rdLevelCallStatusDto> result = reportService.getCallWiseStatusBySerialNo(poNo, callNo,
                                page,
                                size);
                ;

                return new ResponseEntity<>(
                                ResponseBuilder.getSuccessResponse(result),
                                HttpStatus.OK);
        }

        @GetMapping("/4thLevelReportICData/{callNo}")
        public ResponseEntity<Object> getProcessDataCallWise(@PathVariable String callNo) {
                List<FourthLevelInspectionDto> list = reportService.getFourthLevelReport(callNo);
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
        }

        @GetMapping("/process-defect-summary/{finalResultId}/hourly")
        public ResponseEntity<Object> getProcessDefectHourlyDetails(@PathVariable Long finalResultId) {
                ProcessDefectHourlyResponseDto data = reportService.getProcessDefectHourlyDetails(finalResultId);
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(data), HttpStatus.OK);
        }

        @PutMapping("/process-defect-summary/{finalResultId}")
        public ResponseEntity<Object> updateProcessDefectSummary(
                        @PathVariable Long finalResultId,
                        @RequestBody ProcessDefectSummaryUpdateRequest request,
                        @org.springframework.security.core.annotation.AuthenticationPrincipal Object principal) {
                reportService.updateProcessDefectSummary(finalResultId, request, isAdmin(principal));
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse("Process defect summary updated successfully"), HttpStatus.OK);
        }

        @DeleteMapping("/process-defect-summary/{finalResultId}")
        public ResponseEntity<Object> deleteProcessDefectSummary(
                        @PathVariable Long finalResultId,
                        @RequestParam(required = false) String userId,
                        @org.springframework.security.core.annotation.AuthenticationPrincipal Object principal) {
                reportService.deleteProcessDefectSummary(finalResultId, userId, isAdmin(principal));
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse("Process defect summary deleted successfully"), HttpStatus.OK);
        }

        /** All process (EP) call numbers; admin only. */
        @GetMapping("/process/ic-numbers-all")
        public ResponseEntity<Object> getAllProcessIcNumbers(
                        @org.springframework.security.core.annotation.AuthenticationPrincipal Object principal) {
                if (!isAdmin(principal)) {
                        return new ResponseEntity<Object>(
                                        ResponseBuilder.getErrorResponse(new ErrorDetails(403, 403, "FORBIDDEN", "Only admin can view all process calls")),
                                        HttpStatus.FORBIDDEN);
                }
                return new ResponseEntity<Object>(reportService.getAllProcessIcNumbers(), HttpStatus.OK);
        }

        /** Admin role is read from the logged-in user (JWT), never from request parameters. */
        private boolean isAdmin(Object principal) {
                if (!(principal instanceof com.sarthi.entity.UserMaster user) || user.getRoleName() == null) return false;
                return java.util.Arrays.stream(user.getRoleName().split(","))
                                .map(r -> r.trim().toUpperCase())
                                .anyMatch(r -> r.equals("ADMIN") || r.equals("RITES ADMIN") || r.equals("RITES_ADMIN") || r.equals("SUPER ADMIN") || r.equals("SUPER_ADMIN"));
        }

        @GetMapping("/process-defect-summary/lookup")
        public ResponseEntity<Object> lookupProcessDefectSummary(
                        @RequestParam String callNo,
                        @RequestParam(required = false) String shift,
                        @RequestParam(required = false) String lotNo,
                        @RequestParam(required = false) String lineNo) {
                Long id = reportService.lookupProcessFinalResultId(callNo, shift, lotNo, lineNo);
                if (id != null) {
                        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(id), HttpStatus.OK);
                }
                return new ResponseEntity<Object>(
                                ResponseBuilder.getErrorResponse(new ErrorDetails(404, 404, "NOT_FOUND", "Record ID not found")),
                                HttpStatus.NOT_FOUND);
        }

        @GetMapping("/poWise")
        public ResponseEntity<Object> getPoWise(@RequestParam(required = false) LocalDate startDate,
                        @RequestParam(required = false) LocalDate endDate) {
                List<PoWiseDefectsData> list = reportService.getPoWiseDefectsReport(startDate, endDate);
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
        }

        @GetMapping("/newPoWise")
        public ResponseEntity<Object> getNewPoWise(@RequestParam(defaultValue = "0") int page,

                        @RequestParam(defaultValue = "20") int size,
                        @RequestParam(required = false) LocalDate startDate,
                        @RequestParam(required = false) LocalDate endDate) {

                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(
                                reportService.getPoInspectionTracking(page, size, startDate, endDate)), HttpStatus.OK);
        }

        @GetMapping("/dashboardSummary")
        public ResponseEntity<Object> getDashboardSummary(
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate,
                        @RequestParam(required = false) String product) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getDashboardSummary(vendorPlantCode, zonalRailway,
                                                                startDate, endDate, product)),
                                HttpStatus.OK);
        }

        @GetMapping("/railpad-final-accepted-rejected")
        public ResponseEntity<Object> getRailPadFinalAcceptedRejected() {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(reportService.getRailPadFinalInspectionSummary()),
                                HttpStatus.OK);
        }

        @GetMapping("/railpad/1stLevelReportPoData")
        public ResponseEntity<Object> getRailPad1stLevelReportPoData() {
                List<RailPadPoLifeCycle1stLevelDto> list = reportService.getRailPadPo1stLevelStatus();
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
        }

        @GetMapping("/railpad/2ndLevelReportPoSerialData/{poNo}")
        public ResponseEntity<Object> getRailPad2ndLevelReportPoSerialData(@PathVariable String poNo) {
                List<RailPadPoLifeCycle2ndLevelDto> list = reportService.getRailPadPo2ndLevelStatus(poNo);
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
        }

        @GetMapping("/railpad/3rdLevelReportICData/{poNo}/{serialNo}")
        public ResponseEntity<Object> getRailPad3rdLevelReportICData(@PathVariable String poNo,
                        @PathVariable String serialNo) {
                List<RailPadPoLifeCycle3rdLevelDto> list = reportService.getRailPadPo3rdLevelStatus(poNo, serialNo);
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
        }

        @GetMapping("/railpad/monthly-progress")
        public ResponseEntity<Object> getRailPadMonthlyProgress(
                        @RequestParam int page,
                        @RequestParam int size,
                        @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate startDate,
                        @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate endDate,
                        @RequestParam(required = false) String rio,
                        @RequestParam(required = false) String zone,
                        @RequestParam(required = false) String vendor) {

                if (endDate == null) {
                        endDate = java.time.LocalDate.now();
                }
                if (startDate == null) {
                        startDate = endDate.minusMonths(6);
                }

                com.sarthi.dto.summaryDtos.PageResponseDTO<com.sarthi.dto.reports.RailPadMprReportDto> result = reportService
                                .getRailPadMprReport(page, size, startDate, endDate, rio, zone, vendor);
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(result), HttpStatus.OK);
        }

        @GetMapping("/railpad/monthly-analysis")
        public ResponseEntity<Object> getRailPadMonthlyAnalysis(
                        @RequestParam int page,
                        @RequestParam int size,
                        @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate startDate,
                        @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate endDate,
                        @RequestParam(required = false) String rio,
                        @RequestParam(required = false) String zone,
                        @RequestParam(required = false) String vendor) {

                if (endDate == null) {
                        endDate = java.time.LocalDate.now();
                }
                if (startDate == null) {
                        startDate = endDate.minusMonths(6);
                }

                com.sarthi.dto.summaryDtos.PageResponseDTO<com.sarthi.dto.reports.RailPadMauReportDto> result = reportService
                                .getRailPadMauReport(page, size, startDate, endDate, rio, zone, vendor);
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(result), HttpStatus.OK);
        }

        @GetMapping("/railpad/closed-loop/manufacturers")
        public ResponseEntity<Object> getRailPadClosedLoopManufacturers() {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(reportService.getRailPadClosedLoopManufacturers()),
                                HttpStatus.OK);
        }

        @GetMapping("/railpad/closed-loop/plants")
        public ResponseEntity<Object> getRailPadClosedLoopPlants(@RequestParam String vendorCode) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getRailPadClosedLoopPlants(vendorCode)),
                                HttpStatus.OK);
        }

        @GetMapping("/railpad/closed-loop/lots")
        public ResponseEntity<Object> getRailPadClosedLoopLots(@RequestParam String plantId, @RequestParam int year) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getRailPadClosedLoopLots(plantId, year)),
                                HttpStatus.OK);
        }

        @GetMapping("/railpad/closed-loop/details/{lotId}")
        public ResponseEntity<Object> getRailPadClosedLoopDetails(@PathVariable Long lotId) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(reportService.getRailPadLotClosedLoopDetails(lotId)),
                                HttpStatus.OK);
        }

        @GetMapping("/process/ic-numbers/{userId}")
        public ResponseEntity<List<String>> getIcNumbers(@PathVariable Long userId) {
                return ResponseEntity.ok(reportService.getProcessIcNumbersByUserId(userId));
        }

        @GetMapping("/avgProductionPerDay")
        public ResponseEntity<Object> getAvgProductionPerDay(
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {

                if (startDate != null && endDate != null) {
                        return new ResponseEntity<Object>(
                                        ResponseBuilder.getSuccessResponse(
                                                        reportService.getAvgProductionPerDayWithFilters(startDate,
                                                                        endDate, vendorPlantCode, zonalRailway)),
                                        HttpStatus.OK);
                } else {
                        return new ResponseEntity<Object>(
                                        ResponseBuilder.getSuccessResponse(reportService.getAvgProductionPerDay()),
                                        HttpStatus.OK);
                }
        }

        @GetMapping("/qualityRejection")
        public ResponseEntity<Object> getQualityRejection(
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getStageWiseRejection(startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/manufacturerRejection")
        public ResponseEntity<Object> getManufacturerRejection(
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getManufacturerRejection(startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/processPerformance")
        public ResponseEntity<Object> getProcessPerformance(
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getProcessPerformance(startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/dailyRejectionTrend")
        public ResponseEntity<Object> getDailyRejectionTrend(@RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getDailyRejectionTrend(startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/manufacturingStepWiseRejection")
        public ResponseEntity<Object> getManufacturingStepWiseRejection(
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getManufacturingStepWiseRejection(startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/inspectionCallStatus")
        public ResponseEntity<Object> getInspectionCallStatus(
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate,
                        @RequestParam(required = false) String product) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getInspectionCallStatus(vendorPlantCode, zonalRailway,
                                                                startDate, endDate, product)),
                                HttpStatus.OK);
        }

        @GetMapping("/paretoAnalysis")
        public ResponseEntity<Object> getParetoAnalysis(@RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate,
                        @RequestParam(required = false) String product) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getParetoAnalysis(startDate, endDate, product)),
                                HttpStatus.OK);
        }

        @GetMapping("/inspectionDetails")
        public ResponseEntity<Object> getInspectionDetails(@RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate,
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) String product) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getInspectionDetails(startDate, endDate, vendorPlantCode,
                                                                zonalRailway, product)),
                                HttpStatus.OK);
        }

        @GetMapping("/processOverallRejection")
        public ResponseEntity<Object> getProcessOverallRejection() {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getProcessOverallRejectionAllTime()),
                                HttpStatus.OK);
        }

        @GetMapping("/monthlyRejectionTrend")
        public ResponseEntity<Object> getMonthlyRejectionTrend(@RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate,
                        @RequestParam(required = false) String product) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getMonthlyRejectionTrend(startDate, endDate, product)),
                                HttpStatus.OK);
        }

        @GetMapping("/productionRejectionTrend")
        public ResponseEntity<Object> getProductionRejectionTrend(@RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate,
                        @RequestParam(required = false) String product) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getMonthlyRejectionTrend(startDate, endDate, product)),
                                HttpStatus.OK);
        }

        @GetMapping("/sleeperPoIssuedCount")
        public ResponseEntity<Object> getSleeperPoIssuedCount() {
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(reportService.getSleeperPoCount()),
                                HttpStatus.OK);
        }

        @GetMapping("/poIssuedDetails")
        public ResponseEntity<Object> getPoIssuedDetails(
                        @RequestParam String itemCatDescr,
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getPoIssuedDetails(itemCatDescr, vendorPlantCode,
                                                                zonalRailway, startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/inspectionCallStatusDetails")
        public ResponseEntity<Object> getInspectionCallStatusDetails(
                        @RequestParam String stage,
                        @RequestParam String status,
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getInspectionCallStatusDetails(stage, status,
                                                                vendorPlantCode, zonalRailway, startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/railPadInspectionCallStatusDetails")
        public ResponseEntity<Object> getRailPadInspectionCallStatusDetails(
                        @RequestParam(required = false, defaultValue = "ALL") String stage,
                        @RequestParam String status,
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getRailPadInspectionCallStatusDetails(stage, status,
                                                                vendorPlantCode, zonalRailway, startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/sleeperInspectionCallStatusDetails")
        public ResponseEntity<Object> getSleeperInspectionCallStatusDetails(
                        @RequestParam(required = false, defaultValue = "ALL") String stage,
                        @RequestParam String status,
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getSleeperInspectionCallStatusDetails(stage, status,
                                                                vendorPlantCode, zonalRailway, startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/sqcReport")
        public ResponseEntity<Object> getSqcReport() {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(reportService.getSqcReport()),
                                HttpStatus.OK);
        }

        @GetMapping("/railPadShiftWiseProduction")
        public ResponseEntity<Object> getRailPadShiftWiseProduction(
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate,
                        @RequestParam(required = false) String vendor,
                        @RequestParam(required = false) String plant) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getRailPadShiftWiseProductionReport(startDate, endDate,
                                                                vendor, plant)),
                                HttpStatus.OK);
        }

        @GetMapping("/railPadManufacturers")
        public ResponseEntity<Object> getRailPadManufacturers() {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(reportService.getRailPadDistinctVendors()),
                                HttpStatus.OK);
        }

        @GetMapping("/railPadPlaces")
        public ResponseEntity<Object> getRailPadPlaces(@RequestParam(required = false) String vendor) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(reportService.getRailPadDistinctPlants(vendor)),
                                HttpStatus.OK);
        }

        @GetMapping("/railPadVendorWiseQuality")
        public ResponseEntity<Object> getRailPadVendorWiseQuality(
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getRailPadVendorWiseQualityReport(startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/railPadQualityReport")
        public ResponseEntity<Object> getRailPadQualityReport(
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getRailPadQualityReport(startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/companies")
        public ResponseEntity<Object> getAllCompanies() {
                List<String> list = reportService.getAllCompanies();
                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
        }

        @GetMapping("/downloadIcAnnexures")
        public ResponseEntity<Object> getDownloadIcAnnexuresReport(
                        @RequestParam(required = false) String product,
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate startDate,
                        @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate endDate) {
                try {
                        List<IcAnnexuresReportDto> list = reportService.getDownloadIcAnnexuresReport(product,
                                        vendorPlantCode, zonalRailway, startDate, endDate);
                        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
                } catch (Exception e) {
                        e.printStackTrace();
                        ErrorDetails errorDetails = new ErrorDetails(
                                        500,
                                        500,
                                        "ERROR",
                                        "Error: " + e.getMessage() + " | Type: " + e.getClass().getName());
                        return new ResponseEntity<Object>(ResponseBuilder.getErrorResponse(errorDetails),
                                        HttpStatus.INTERNAL_SERVER_ERROR);
                }
        }

        @org.springframework.beans.factory.annotation.Autowired
        private com.sarthi.service.Impl.IcAnnexuresPageService icAnnexuresPageService;

        /**
         * Download IC & Annexures, one page at a time. Filters (stage, search, IC date, PO) apply to all ICs
         * before paging. page is 0-based; size=0 returns every matching row (Excel / PDF export).
         */
        @GetMapping("/downloadIcAnnexures/page")
        public ResponseEntity<Object> getDownloadIcAnnexuresPage(
                        @RequestParam(required = false) String product,
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate startDate,
                        @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate endDate,
                        @RequestParam(required = false) String stage,
                        @RequestParam(required = false) String search,
                        @RequestParam(required = false, defaultValue = "global") String searchType,
                        @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate icFrom,
                        @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate icTo,
                        @RequestParam(required = false) String poNumber,
                        @RequestParam(required = false) java.util.List<String> itemCategory,
                        @RequestParam(required = false, defaultValue = "poWise") String sortKey,
                        @RequestParam(required = false, defaultValue = "asc") String sortDir,
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "10") int size) {
                try {
                        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(
                                        icAnnexuresPageService.page(product, vendorPlantCode, zonalRailway, startDate, endDate,
                                                        stage, search, searchType, icFrom, icTo, poNumber, itemCategory,
                                                        sortKey, sortDir, page, Math.min(size, 500))), HttpStatus.OK);
                } catch (Exception e) {
                        e.printStackTrace();
                        ErrorDetails errorDetails = new ErrorDetails(500, 500, "ERROR",
                                        "Error: " + e.getMessage() + " | Type: " + e.getClass().getName());
                        return new ResponseEntity<Object>(ResponseBuilder.getErrorResponse(errorDetails),
                                        HttpStatus.INTERNAL_SERVER_ERROR);
                }
        }

        @GetMapping("/cm-inspection-calls")
        public ResponseEntity<Object> getInspectionCallsReport(
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {

                List<InspectionCallsReportDto> list = cmCallScopeService.scopeTimed(() -> reportService.getInspectionCallsReport(startDate, endDate));

                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
        }

        @GetMapping("/cm-erc-overduecalls")
        public ResponseEntity<Object> getCmOverDueErcCalls(
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {

                List<InspectionCallsReportDto> list = cmCallScopeService.scopeTimed(() -> reportService.getOverduePendingInspectionCallsReport(startDate, endDate));

                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
        }

        @GetMapping("/cm-ie-wise-callStatus")
        public ResponseEntity<Object> getCmIeWiseCallStatus(@RequestParam(required = false) String cmEmpId) {

                List<IeWiseCallStatusWorkloadSummaryDto> list = reportService
                                .getIeWiseCallStatusWorkloadSummary(cmEmpId);

                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
        }

        @GetMapping("/cm-completed-calls-analysis")
        public ResponseEntity<Object> getCmIeCompletedCalls(@RequestParam(required = false) String cmEmpId) {

                List<IeOperationalSlaPerformanceSummaryDto> list = reportService
                                .getIeOperationalSlaPerformanceSummary(cmEmpId);

                return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);

        }

        @GetMapping("/railpad/performance")
        public ResponseEntity<Object> getRailPadPerformance(
                        @RequestParam int page,
                        @RequestParam int size,
                        @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate startDate,
                        @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate endDate,
                        @RequestParam(required = false) String rio,
                        @RequestParam(required = false) String zone,
                        @RequestParam(required = false) String vendor) {

                try {
                        if (endDate == null) {
                                endDate = java.time.LocalDate.now();
                        }
                        if (startDate == null) {
                                startDate = endDate.minusMonths(6);
                        }

                        com.sarthi.dto.summaryDtos.PageResponseDTO<com.sarthi.dto.summaryDtos.ManufacturerInspectionSummaryDTO> result = reportService
                                        .getRailPadPerformanceReport(page, size, startDate, endDate, rio, zone, vendor);
                        return new ResponseEntity<Object>(ResponseBuilder.getSuccessResponse(result), HttpStatus.OK);
                } catch (Exception e) {
                        e.printStackTrace();
                        ErrorDetails errorDetails = new ErrorDetails(
                                        500,
                                        500,
                                        "ERROR",
                                        "Error fetching Rail Pad performance matrix: " + e.getMessage());
                        return new ResponseEntity<Object>(ResponseBuilder.getErrorResponse(errorDetails),
                                        HttpStatus.INTERNAL_SERVER_ERROR);
                }
        }

        @GetMapping("/ercDashboardTotalCalls")
        public ResponseEntity<Object> getTotalCallsDashboardSummary(
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<Object>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getTotalCallsSummary(vendorPlantCode, zonalRailway,
                                                                startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/ercDashboardOpenCalls")
        public ResponseEntity<Object> getOpenCalls(
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getOpenCalls(vendorPlantCode, zonalRailway, startDate,
                                                                endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/ercDashboardUnderInspectionCalls")
        public ResponseEntity<Object> getUnderInspectionCalls(
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getUnderInspectionCalls(vendorPlantCode, zonalRailway,
                                                                startDate, endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/ercDashboardPendingCalls")
        public ResponseEntity<Object> getPendingCalls(
                        @RequestParam(required = false) String vendorPlantCode,
                        @RequestParam(required = false) String zonalRailway,
                        @RequestParam(required = false) String startDate,
                        @RequestParam(required = false) String endDate) {
                return new ResponseEntity<>(
                                ResponseBuilder.getSuccessResponse(
                                                reportService.getPendingCalls(vendorPlantCode, zonalRailway, startDate,
                                                                endDate)),
                                HttpStatus.OK);
        }

        @GetMapping("/processInspectionQualityTable")
        public ResponseEntity<Object> getProcessInspectionQualityTable(
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
                try {
                        List<ProcessInspectionQualityTableDto> list = reportService.getProcessInspectionQualityTable(startDate, endDate);
                        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
                } catch (Exception e) {
                        return new ResponseEntity<>(ResponseBuilder.getErrorResponse(
                                        new ErrorDetails(500, 500, "ERROR", e.getMessage())),
                                        HttpStatus.INTERNAL_SERVER_ERROR);
                }
        }

        @GetMapping("/manufacturerPoDetails")
        public ResponseEntity<Object> getManufacturerPoDetails(@RequestParam String companyName) {
                try {
                        List<ManufacturerPoDetailsDto> list = reportService.getManufacturerPoDetails(companyName);
                        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
                } catch (Exception e) {
                        return new ResponseEntity<>(ResponseBuilder.getErrorResponse(
                                        new ErrorDetails(500, 500, "ERROR", e.getMessage())),
                                        HttpStatus.INTERNAL_SERVER_ERROR);
                }
        }

        @GetMapping("/poOpenCalls")
        public ResponseEntity<Object> getPoOpenCalls(@RequestParam String poNo) {
                try {
                        List<PoOpenCallDetailsDto> list = reportService.getPoOpenCalls(poNo);
                        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(list), HttpStatus.OK);
                } catch (Exception e) {
                        return new ResponseEntity<>(ResponseBuilder.getErrorResponse(
                                        new ErrorDetails(500, 500, "ERROR", e.getMessage())),
                                        HttpStatus.INTERNAL_SERVER_ERROR);
                }
        }

        @GetMapping("/call-documents")
        public ResponseEntity<Object> getCallDocuments(@RequestParam String callNo,
                        @RequestParam(required = false) String poNo) {
                try {
                        return new ResponseEntity<>(
                                        ResponseBuilder.getSuccessResponse(cmCallDocumentService.getCallDocuments(callNo, poNo)),
                                        HttpStatus.OK);
                } catch (Exception e) {
                        return new ResponseEntity<>(ResponseBuilder.getErrorResponse(
                                        new ErrorDetails(500, 500, "ERROR", e.getMessage())),
                                        HttpStatus.INTERNAL_SERVER_ERROR);
                }
        }

}

