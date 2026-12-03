package com.sarthi.ercmonthlyreport.dto;

import java.util.List;

/** A month's uploads: the active version (or null), the full history and whether the caller may upload/delete. */
public record MonthlyReportMonthDTO(MonthlyReportUploadDTO active, List<MonthlyReportUploadDTO> history, boolean canUpload) {
}
