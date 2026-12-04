package com.sarthi.Sms.dto.ndt;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;

/** NDT report rows plus the filter options found in the date range. */
@Data
@AllArgsConstructor
public class NdtReportResponseDto {
    private List<NdtReportRowDto> rows;
    private List<String> ndtStations;
    private List<String> railSections;
    private List<String> railGrades;
    private List<Integer> railLengths;
}
