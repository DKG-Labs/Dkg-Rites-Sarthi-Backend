package com.sarthi.ercmonthlyreport.dto;

import java.util.List;

/**
 * A month's uploads: the active version (or null), the full history, whether the caller may upload/delete,
 * and whether the caller may see the system-generated report (false for Railway Board / Zonal Railway only).
 */
public record MonthlyReportMonthDTO(MonthlyReportUploadDTO active, List<MonthlyReportUploadDTO> history, boolean canUpload,
                                    boolean canViewSystem) {
}
