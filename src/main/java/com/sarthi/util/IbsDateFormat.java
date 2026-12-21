package com.sarthi.util;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * IBS APIs expect dates as yyyy-MM-dd ("Invalid call date format ... (e.g. 2024-05-17)").
 * Screens send what they show (dd-MM-yyyy, dd/MM/yyyy, dd/MM/yy) or ISO date-times; normalise before calling IBS.
 */
public final class IbsDateFormat {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final List<DateTimeFormatter> INPUTS = List.of(
            ISO,
            DateTimeFormatter.ofPattern("dd-MM-yyyy"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("dd.MM.yyyy"),
            DateTimeFormatter.ofPattern("dd-MM-yy"),
            DateTimeFormatter.ofPattern("dd/MM/yy"));

    private IbsDateFormat() {
    }

    /** "18-11-2026", "18/11/26", "2026-11-18T06:28:13" → "2026-11-18". Unparseable input is returned unchanged. */
    public static String toIbsDate(String date) {
        if (date == null || date.isBlank()) return date;
        String d = date.trim();
        if (d.length() > 10 && d.charAt(4) == '-' && (d.charAt(10) == 'T' || d.charAt(10) == ' ')) d = d.substring(0, 10);
        for (DateTimeFormatter f : INPUTS) {
            try {
                return LocalDate.parse(d, f).format(ISO);
            } catch (DateTimeParseException ignored) {
                // try next pattern
            }
        }
        return date;
    }
}
