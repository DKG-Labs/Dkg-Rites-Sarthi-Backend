package com.sarthi.SRailPad.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rail Pad process rejection buckets — order matches the IE production-verification dropdown:
 * 0 Short Moulding, 1 Bubbles/Blisters, 2 Surface Roughness, 3 Nylon Cord Exposure, 4 Uneven Edges,
 * 5 Unclean Cut Sides, 6 Blow Holes, 7 Porosity, 8 Improper Grooves, 9 Other.
 */
public final class RailPadRejectionBuckets {

    public static final int SIZE = 10;
    /** Display names, same order as the buckets. */
    public static final String[] LABELS = {"Short Moulding", "Bubbles/Blisters", "Surface Roughness", "Nylon Cord Exposure",
            "Uneven Edges", "Unclean Cut Sides", "Blow Holes", "Porosity", "Improper Grooves", "Other"};
    public static final int SHORT_MOULDING = 0;
    public static final int BUBBLES_BLISTERS = 1;
    public static final int SURFACE_ROUGHNESS = 2;
    public static final int UNEVEN_EDGES = 4;
    public static final int UNCLEAN_CUT_SIDES = 5;

    private static final Pattern REASON_QTY = Pattern.compile(
            "([^,;(]+?)\\s*\\(\\s*(\\d+)\\s*(?:nos?|pcs)?\\.?\\s*\\)", Pattern.CASE_INSENSITIVE);

    private RailPadRejectionBuckets() {
    }

    /** Parses "Reason (n Nos)[, Reason (n Nos)]" and adds qty to the matching bucket. */
    public static void add(long[] buckets, String reasonText, long sumQty, long rowCount) {
        Matcher m = REASON_QTY.matcher(reasonText == null ? "" : reasonText);
        List<String> names = new ArrayList<>();
        List<Long> qtys = new ArrayList<>();
        while (m.find()) {
            names.add(m.group(1).trim());
            qtys.add(Long.parseLong(m.group(2)));
        }
        if (names.size() <= 1) {
            // single reason (or no count in text): qty_rejected is authoritative
            buckets[bucketOf(names.isEmpty() ? reasonText : names.get(0))] += sumQty;
            return;
        }
        for (int i = 0; i < names.size(); i++) {
            buckets[bucketOf(names.get(i))] += qtys.get(i) * rowCount;
        }
    }

    public static int bucketOf(String reason) {
        String r = reason == null ? "" : reason.toLowerCase();
        if (r.contains("short")) return 0;
        if (r.contains("bubble") || r.contains("blister")) return 1;
        if (r.contains("rough")) return 2;
        if (r.contains("nylon")) return 3;
        if (r.contains("uneven")) return 4;
        if (r.contains("unclean") || r.contains("cut side")) return 5;
        if (r.contains("blow")) return 6;
        if (r.contains("poros")) return 7;
        if (r.contains("groove")) return 8;
        return 9;
    }

    public static long total(long[] b) {
        long t = 0;
        for (long v : b) t += v;
        return t;
    }

    public static long sizeShape(long[] b) {
        return b[UNEVEN_EDGES] + b[UNCLEAN_CUT_SIDES];
    }

    public static long other(long[] b) {
        return total(b) - b[SHORT_MOULDING] - b[BUBBLES_BLISTERS] - b[SURFACE_ROUGHNESS] - sizeShape(b);
    }
}
