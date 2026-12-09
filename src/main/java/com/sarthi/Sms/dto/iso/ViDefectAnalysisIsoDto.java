package com.sarthi.Sms.dto.iso;

/**
 * One cell of the VI defect analysis ISO: report code (NMI, ASY, C-R/C ...), section block ("52" / "60"),
 * length bucket ("SHORT" = 13M column, "LONG" = 78M / 65-130M column) and number of rails.
 * ieName = IE(s) who filled the VI duties of the report (same on every cell).
 */
public record ViDefectAnalysisIsoDto(String code, String section, String length, long rails, String ieName) {
}
