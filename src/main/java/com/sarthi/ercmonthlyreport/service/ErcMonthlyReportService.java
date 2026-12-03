package com.sarthi.ercmonthlyreport.service;

import com.sarthi.ercmonthlyreport.dto.ErcDefectReportDTO;
import com.sarthi.ercmonthlyreport.dto.ErcPlantRowDTO;

import java.time.YearMonth;
import java.util.List;

public interface ErcMonthlyReportService {

    /** Firm-wise defect-wise process rejection for process ICs issued in the month. */
    ErcDefectReportDTO getDefectReport(YearMonth month);

    /** Unit-wise (place of inspection) process inspection: month, FY up to month end, live qty under process. */
    List<ErcPlantRowDTO> getPlantReport(YearMonth month);
}
