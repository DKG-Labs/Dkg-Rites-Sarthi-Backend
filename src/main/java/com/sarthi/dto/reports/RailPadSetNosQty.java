package com.sarthi.dto.reports;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Rail Pad lifecycle quantities split into Sets and Nos (pieces).
 * GRSP / NCGRSP POs are ordered in Sets, CGRSP in Nos; the PO side is filled from the PO item UOM.
 * Inspection figures come from IC-issued calls only; final accepted sets = no_of_sets of issued final calls.
 */
@Data
@NoArgsConstructor
public class RailPadSetNosQty {
    private long poQtySets;
    private long poQtyNos;
    private long processInspectedSets;
    private long processInspectedNos;
    private long processAcceptedSets;
    private long processAcceptedNos;
    private long finalAcceptedSets;
    private long finalAcceptedNos;
    private long balanceSets;
    private long balanceNos;

    /** Fills the inspection columns from a lifecycle query row ([1]..[6]) and works out both balances. */
    public static RailPadSetNosQty of(long poQtySets, long poQtyNos, Object[] row) {
        RailPadSetNosQty q = new RailPadSetNosQty();
        q.poQtySets = poQtySets;
        q.poQtyNos = poQtyNos;
        if (row != null) {
            q.processInspectedSets = num(row, 1);
            q.processInspectedNos = num(row, 2);
            q.processAcceptedSets = num(row, 3);
            q.processAcceptedNos = num(row, 4);
            q.finalAcceptedSets = num(row, 5);
            q.finalAcceptedNos = num(row, 6);
        }
        q.balanceSets = Math.max(poQtySets - q.finalAcceptedSets, 0);
        q.balanceNos = Math.max(poQtyNos - q.finalAcceptedNos, 0);
        return q;
    }

    private static long num(Object[] row, int i) {
        return row.length > i && row[i] != null ? ((Number) row[i]).longValue() : 0L;
    }
}
