package com.sarthi.rejectioncharge.util;

/** Inspection-charge slab rate by total PO value (sum of all PO serials), used for rejection charges. */
public final class InspectionChargeSlab {

    private static final double CRORE = 1_00_00_000d;
    public static final double GST_FACTOR = 1.18;

    private InspectionChargeSlab() { }

    /** Rate % : <= 1 cr 0.522, <= 25 cr 0.116, <= 100 cr 0.053, above 0.035. */
    public static double ratePercent(double poTotalValue) {
        if (poTotalValue <= CRORE) return 0.522;
        if (poTotalValue <= 25 * CRORE) return 0.116;
        if (poTotalValue <= 100 * CRORE) return 0.053;
        return 0.035;
    }

    /** Rejection charge before GST = material value x slab rate % + test charges (Rs). */
    public static double rejectionChargeBeforeGst(double materialValue, double poTotalValue, double testCharges) {
        return materialValue * ratePercent(poTotalValue) / 100.0 + testCharges;
    }
}
