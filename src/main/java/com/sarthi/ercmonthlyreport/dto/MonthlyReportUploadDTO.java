package com.sarthi.ercmonthlyreport.dto;

import com.sarthi.ercmonthlyreport.entity.MonthlyReportUpload;

import java.time.LocalDateTime;

/** Metadata of one uploaded monthly report version (no blob location exposed). */
public record MonthlyReportUploadDTO(
        Long id, String product, Integer year, Integer month, Integer versionNo,
        String fileName, String fileType, Long fileSize, String remarks,
        boolean active, boolean deleted,
        String uploadedBy, LocalDateTime uploadedAt, String deletedBy, LocalDateTime deletedAt) {

    public static MonthlyReportUploadDTO of(MonthlyReportUpload u) {
        return new MonthlyReportUploadDTO(u.getId(), u.getProduct(), u.getReportYear(), u.getReportMonth(),
                u.getVersionNo(), u.getFileName(), u.getFileType(), u.getFileSize(), u.getRemarks(),
                Boolean.TRUE.equals(u.getActive()), Boolean.TRUE.equals(u.getDeleted()),
                u.getUploadedBy(), u.getUploadedAt(), u.getDeletedBy(), u.getDeletedAt());
    }
}
