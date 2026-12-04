package com.sarthi.util;

/**
 * Formats the CRIS/IMMS purchaser detail for display.
 * CRIS sends it tilde-coded as "Name~Designation~&lt;numeric code&gt;~#";
 * this drops the numeric codes and the "#" terminator and joins the rest with "/",
 * e.g. "Name~SMM/G~19~#" becomes "Name/SMM/G". Values without tilde coding are returned unchanged.
 */
public final class PurchaserFormatter {

    private PurchaserFormatter() {
    }

    public static String format(String raw) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        String formatted = raw.trim()
                .replaceAll("(~\\d*)*~?#$", "")
                .replaceAll("~\\d+~", "/")
                .replace("~", "/")
                .replaceAll("/+", "/")
                .replaceAll("\\s+", " ")
                .replaceAll("^/|/$", "")
                .trim();
        return formatted.isEmpty() ? raw.trim() : formatted;
    }
}
