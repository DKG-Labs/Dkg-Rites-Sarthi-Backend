package com.sarthi.SRailPad.service.dashboard;

import com.sarthi.SRailPad.dto.dashboard.RailPadProcessAnalysisDto;
import com.sarthi.SRailPad.dto.dashboard.RailPadProcessQualityDto;
import com.sarthi.SRailPad.dto.dashboard.RailPadProcessQualityMonthDto;
import com.sarthi.dto.reports.ManufacturerPoDetailsDto;
import com.sarthi.dto.reports.PoOpenCallDetailsDto;

import java.time.LocalDate;
import java.util.List;

/** Railway Board → Rail Pad → Process Inspection Quality dashboard. */
public interface RailPadProcessQualityService {

    List<RailPadProcessQualityDto> getPlantWiseQuality(LocalDate startDate, LocalDate endDate);

    List<RailPadProcessAnalysisDto> getMonthlyAnalysis(LocalDate startDate, LocalDate endDate);

    List<RailPadProcessQualityMonthDto> getPlantMonthWise(String plantId, LocalDate startDate, LocalDate endDate);

    List<ManufacturerPoDetailsDto> getPlantPoDetails(String plantId);

    List<PoOpenCallDetailsDto> getPoOpenCalls(String poNo, String plantId);
}
