package com.sarthi.Sms.util;

import com.sarthi.Sms.constant.RailMillAppConstant;
import com.sarthi.Sms.exception.SmsErrorDetails;
import com.sarthi.Sms.exception.SmsInvalidArgumentException;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Start-duty rules for the Rolling, NDT and Testing duties (same as the start-duty forms):
 * date today or yesterday (IST); yesterday allows only shift C; organisation BSP / JSPL; JSPL has only mill URM.
 */
public final class RailMillDutyRules {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private RailMillDutyRules() {
    }

    public static void validate(LocalDate date, String shift, String organisation, String mill) {
        validate(date, shift, organisation);
        if ("JSPL".equalsIgnoreCase(trim(organisation)) && !"URM".equalsIgnoreCase(trim(mill))) {
            throw invalid("JSPL has only the URM mill");
        }
    }

    /** Duties without a mill (Testing): date / shift / organisation only. */
    public static void validate(LocalDate date, String shift, String organisation) {
        LocalDate today = LocalDate.now(IST);
        if (date == null || !(date.equals(today) || date.equals(today.minusDays(1)))) {
            throw invalid("Duty date must be today or yesterday");
        }
        if (date.equals(today.minusDays(1)) && !"C".equalsIgnoreCase(trim(shift))) {
            throw invalid("Only shift C can be started for yesterday's date");
        }
        validateOrganisation(organisation);
    }

    public static void validateOrganisation(String organisation) {
        String org = trim(organisation);
        if (!"BSP".equalsIgnoreCase(org) && !"JSPL".equalsIgnoreCase(org)) {
            throw invalid("Organisation must be BSP or JSPL");
        }
    }

    /** Welding: today / yesterday (yesterday shift C), organisation BSP / JSPL, mill URM only. */
    public static void validateWelding(java.time.LocalDate date, String shift, String organisation, String mill) {
        validate(date, shift, organisation);
        if (!"URM".equalsIgnoreCase(trim(mill))) {
            throw invalid("Welding duty is only for the URM mill");
        }
    }

    /** Visual Inspection: organisation, JSPL = URM mill + 117 m std. offered length, line 1-6. Date is not restricted. */
    public static void validateVi(String organisation, String mill, Integer lineNo, java.math.BigDecimal stdOffLength) {
        validateOrganisation(organisation);
        boolean jspl = "JSPL".equalsIgnoreCase(trim(organisation));
        if (jspl && !"URM".equalsIgnoreCase(trim(mill))) {
            throw invalid("JSPL has only the URM mill");
        }
        if (jspl && (stdOffLength == null || stdOffLength.compareTo(java.math.BigDecimal.valueOf(117)) != 0)) {
            throw invalid("For JSPL the std. offered length is 117 m");
        }
        if (lineNo == null || lineNo < 1 || lineNo > 6) {
            throw invalid("Line number must be 1 to 6");
        }
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private static SmsInvalidArgumentException invalid(String message) {
        return new SmsInvalidArgumentException(new SmsErrorDetails(RailMillAppConstant.ERROR_CODE_VALIDATION,
                RailMillAppConstant.ERROR_TYPE_CODE_VALIDATION, RailMillAppConstant.ERROR_TYPE_VALIDATION, message));
    }
}
