package com.sarthi.ercmonthlyreport.service;

import com.sarthi.ercmonthlyreport.dto.MonthlyReportMonthDTO;
import com.sarthi.ercmonthlyreport.dto.MonthlyReportUploadDTO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Uploaded (modified) monthly reports per product + calendar month, with version history. */
public interface MonthlyReportUploadService {

    MonthlyReportUploadDTO upload(String product, int year, int month, MultipartFile file, String remarks);

    MonthlyReportMonthDTO getMonth(String product, int year, int month);

    /** Months (1-12) of the calendar year that have an active upload. */
    List<Integer> uploadedMonths(String product, int year);

    /** File bytes + metadata of one version. */
    FileContent getFile(String product, long id);

    /** Throws 403 unless the caller may see the system-generated monthly report. */
    void requireSystemView();

    /** Soft delete; the newest remaining version becomes active. */
    MonthlyReportUploadDTO delete(String product, long id);

    record FileContent(String fileName, String contentType, byte[] bytes) {
    }
}
