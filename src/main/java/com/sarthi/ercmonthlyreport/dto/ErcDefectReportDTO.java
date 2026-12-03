package com.sarthi.ercmonthlyreport.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/** ERC monthly firm-wise defect-wise rejection: one row per firm plus the total row. */
@Data
public class ErcDefectReportDTO {
    private LocalDate startDate;
    private LocalDate endDate;
    private List<ErcDefectRowDTO> rows;
    private ErcDefectRowDTO total;
}
