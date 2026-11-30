package com.sarthi.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the call no. out of an IC (certificate) number by its pattern, not its position, so it works for
 * the current "W/ER-26112301/DSF" and the planned "W/NWR/ER-26112301/DSF" (railway added) alike.
 * A plain call no. ("ER-26112301") comes back unchanged.
 */
public final class IcNumbers {

    /** Call prefixes: ERC RM / Process / Final, Sleeper Final, Rail Pad Process / Final (+ old diversion RDP / RDF). */
    public static final Pattern CALL_NO = Pattern.compile("(?i)\\b(ER|EP|EF|SF|RPP|RPF|RDP|RDF)-\\d+");

    private IcNumbers() {
    }

    /**
     * IC number "RIO-letter / RAILWAY / call no. / IE short name", e.g. W/NWR/ER-26112301/DSF.
     * rioDefault / ieDefault are used when the RIO or IE name is missing (each product keeps its old defaults).
     */
    public static String build(String rio, String railway, String callNo, String ieShortName,
                               String rioDefault, String ieDefault) {
        String r = (rio != null && !rio.trim().isEmpty()) ? rio.trim().substring(0, 1).toUpperCase() : rioDefault;
        String rly = (railway != null && !railway.trim().isEmpty()) ? railway.trim().toUpperCase() : IcRailwayResolver.UNKNOWN;
        String ie = (ieShortName != null && !ieShortName.trim().isEmpty()) ? ieShortName.trim().toUpperCase() : ieDefault;
        return r + "/" + rly + "/" + callNo + "/" + ie;
    }

    /** Call no. inside an IC number (or the call no. itself); null when there is none. */
    public static String callNoOf(String icOrCallNo) {
        if (icOrCallNo == null) return null;
        Matcher m = CALL_NO.matcher(icOrCallNo);
        return m.find() ? m.group().toUpperCase() : null;
    }

    /** Call no. inside an IC number, or the input unchanged when no call no. is found (old fallback behaviour). */
    public static String callNoOrSelf(String icOrCallNo) {
        String c = callNoOf(icOrCallNo);
        return c != null ? c : icOrCallNo;
    }
}
