package com.sarthi.SRailPad.util;

/**
 * Spelling-insensitive Rail Pad drawing numbers (docs/RailPad_Drawing_Masters_Plan.md).
 * "RDSO/T-6154", "1 in 12 RDSO/T-6154" and "RT-6154" all give "6154";
 * "RT-4865 (52 KG)" and "RT-4865 (60E1)" stay different ("486552KG" / "486560E1").
 * The SQL_KEY_OF_* constants apply the same rule in queries (MySQL 8 REGEXP_REPLACE).
 */
public final class RailPadDrawingNo {

    private RailPadDrawingNo() {
    }

    /** Upper case; drop "1 in 12" / "1 in 8.5", "RDSO", spaces and punctuation; drop a leading RT / T before digits. */
    public static String normalize(String drawingNo) {
        if (drawingNo == null) return "";
        String s = drawingNo.toUpperCase()
                .replaceAll("1 IN (12|8.5)", "")
                .replaceAll("RDSO|[^A-Z0-9]", "");
        return s.replaceFirst("^R?T([0-9])", "$1");
    }

    /** True when both are blank-free and normalize to the same key. */
    public static boolean same(String a, String b) {
        String ka = normalize(a);
        return !ka.isEmpty() && ka.equals(normalize(b));
    }

    /** Key of the :drawingNo parameter, as a compile-time constant for @Query. */
    public static final String SQL_KEY_OF_PARAM =
            "function('REGEXP_REPLACE', function('REGEXP_REPLACE', function('REGEXP_REPLACE', UPPER(:drawingNo), "
                    + "'1 IN (12|8.5)', ''), 'RDSO|[^A-Z0-9]', ''), '^R?T([0-9])', '$1')";

    /** Key of b.drawingNo (RailInspectionBatch), compile-time constant for @Query. */
    public static final String SQL_KEY_OF_BATCH =
            "function('REGEXP_REPLACE', function('REGEXP_REPLACE', function('REGEXP_REPLACE', UPPER(b.drawingNo), "
                    + "'1 IN (12|8.5)', ''), 'RDSO|[^A-Z0-9]', ''), '^R?T([0-9])', '$1')";

    /** Key of d.drawingNo (RailProcessCallDetails), compile-time constant for @Query. */
    public static final String SQL_KEY_OF_PROCESS_DETAIL =
            "function('REGEXP_REPLACE', function('REGEXP_REPLACE', function('REGEXP_REPLACE', UPPER(d.drawingNo), "
                    + "'1 IN (12|8.5)', ''), 'RDSO|[^A-Z0-9]', ''), '^R?T([0-9])', '$1')";
}
