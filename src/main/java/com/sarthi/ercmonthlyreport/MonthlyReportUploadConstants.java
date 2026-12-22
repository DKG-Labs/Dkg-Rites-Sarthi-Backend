package com.sarthi.ercmonthlyreport;

import java.util.Map;
import java.util.Set;

/** Limits and access rules for monthly report uploads. */
public final class MonthlyReportUploadConstants {

    private MonthlyReportUploadConstants() {
    }

    public static final String CONTAINER = "monthly-report";
    public static final long MAX_BYTES = 5L * 1024 * 1024;
    public static final int FIRST_YEAR = 2025;

    /** Products that have a monthly report today. */
    public static final Set<String> PRODUCTS = Set.of("ERC", "SLEEPER", "RAILPAD");

    /** Extension → [file type, content type]. */
    public static final Map<String, String[]> FILE_TYPES = Map.of(
            "pdf", new String[] { "PDF", "application/pdf" },
            "ppt", new String[] { "PPT", "application/vnd.ms-powerpoint" },
            "pptx", new String[] { "PPTX", "application/vnd.openxmlformats-officedocument.presentationml.presentation" });

    /** RITES Management (DB role "Rites Admin") only. */
    public static final Set<String> UPLOAD_ROLES = Set.of("RITES ADMIN");
    public static final Set<String> VIEW_ROLES = Set.of("RITES ADMIN", "ADMIN", "SUPER ADMIN", "RAILWAY BOARD", "RAILWAY_BOARD", "RB",
            "ZONAL RAILWAY", "CM", "CONTROL MANAGER", "CONTROLLING MANAGER", "SBU HEAD");
    /** See only the uploaded report (no system-generated report), unless they also hold another view role. */
    public static final Set<String> UPLOADED_ONLY_ROLES = Set.of("RAILWAY BOARD", "RAILWAY_BOARD", "RB", "ZONAL RAILWAY");
}
