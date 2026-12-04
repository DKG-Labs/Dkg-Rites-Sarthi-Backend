package com.sarthi.Sms.dto.ndt;

import java.util.List;

import lombok.Data;

/** NDT report request: date range (dd/MM/yyyy as other rail-mill reports), view SHIFT or DAY, optional filters. */
@Data
public class NdtReportFilterDto {
    private String startDate;
    private String endDate;
    private String view;
    private List<String> ndtStations;
    private List<String> railSections;
    private List<String> railGrades;
    private List<Integer> railLengths;
}
