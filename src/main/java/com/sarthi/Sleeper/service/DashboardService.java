package com.sarthi.Sleeper.service;

import com.sarthi.Sleeper.dto.SleeperDashboardDtos.*;
import com.sarthi.dto.reports.IeOperationalSlaPerformanceSummaryDto;
import com.sarthi.dto.reports.IeWiseCallStatusWorkloadSummaryDto;
import com.sarthi.dto.reports.InspectionCallsReportDto;
import com.sarthi.dto.reports.PSCSleeperQualityReportDto;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public interface DashboardService {

    Long getRejectedSleepersCount();

    Long getTotalRejectedCount();

    Double getRejectionPercentage();

    public List<MonthlyAnalysisDto> getMonthlyAnalysis(String startDate, String endDate);


    public List<LifecycleReportDTO> getLifecycleReport(Long id, String batchNo);


    public List<BatchDTO> getBatches(String plantId);
    public List<CompanyDTO> getCompanies();
    public List<PlantDTO> getPlants(String vendorCode);

    public List<Level5BatchDTO> getBatchChecking(String batchNo, Long batchId);

    public List<Level4BatchDTO> getLevel4Report(String callNo);

    public List<Level3CallDTO> getLevel3Report(String poNo, String srNo);

    public List<Level2DTO> getLevel2(String poNo);

    public List<Level1DTO> getLevel1(LocalDate startDate, LocalDate endDate);

    public List<MprDTO> getMpr(LocalDate startDate, LocalDate endDate);

    public ManufacturerPerformanceResponseDto getLastYearPerformance(
            String plantId);

    public ProcessDefectDistributionResponseDto getProcessDefectDistribution(String plantId);

    public DefectDistributionResponseDto getDefectReasonDistribution(LocalDate fromDate,
            LocalDate toDate);

    public ParetoAnalysisResponseDto getParetoAnalysis(
            LocalDate fromDate,
            LocalDate toDate);

    public List<SleeperEmpPerformanceDto> getEmployeePerformance(
            LocalDate fromDate,
            LocalDate toDate);

    public List<ShiftWiseProductionReportDto> getReport(LocalDate fromDate,
                                                        LocalDate toDate, String plantId);

    public List<PSCSleeperQualityReportDto> getQtyPscSleeperReport(
            LocalDate startDate,
            LocalDate endDate
    );

    public List<String> getVendorPlantCompanyNames();
    public List<String> getVendorPlantCompanyNames(String zone);

    public List<PlantDTO> getVendorPlantsByCompanyName(String companyName);


    List<InspectionCallsReportDto> getInspectionCallsReport(String startDate, String endDate);

    public List<InspectionCallsReportDto> getSleeperOverduePendingCallsReport(
            String startDate,
            String endDate);

    public List<IeWiseCallStatusWorkloadSummaryDto> getSleeperIeWiseCallStatusWorkloadSummary(
            String cmEmployeeCode);

    public List<IeOperationalSlaPerformanceSummaryDto> getSleeperIeOperationalSlaPerformanceSummary(String cmEmployeeCode);

    java.util.Map<String, Long> getFinalInspectionCallStatusCounts();

    List<QualitySleeperReportDto> getQualitySleeperReport(
            String startDate,
            String endDate,
            String zone);

    public SleeperIcProjection getSleeperIcData(String callNo);

    public List<SleeperPoWiseAnalysisDTO> getPoWiseAnalysis(
            String plantId,
            String startDate,
            String endDate);

    /**
     * Consolidated summary for the Sleeper dashboard with optional vendor, zonal railway, and date filters.
     * Returns: rejectedInProcess, rejectedInFinal, rejectionPercentage, pendingCalls, underInspectionCalls, totalProduction, sleeperIcIssued, etc.
     */
    java.util.Map<String, Object> getSleeperDashboardSummary(String vendor, String zone, String startDate, String endDate);

    default java.util.Map<String, Object> getSleeperDashboardSummary(String vendor, String zone) {
        return getSleeperDashboardSummary(vendor, zone, null, null);
    }

    /** Vendor wise monthly defect breakup (closed ICs in the range): one row per plant. */
    List<java.util.Map<String, Object>> getVendorDefectBreakup(String startDate, String endDate);

    /** Monthly Analysis of Units – Process Inspection (demoulding): FY-to-date and selected period, one row per plant. */
    List<java.util.Map<String, Object>> getProcessInspectionAnalysis(String startDate, String endDate);
}
