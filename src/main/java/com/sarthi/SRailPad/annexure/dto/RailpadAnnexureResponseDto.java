package com.sarthi.SRailPad.annexure.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Data of one RPF final annexure: the call's lots, pad type, IC header and the saved
 * final test rows the annexure needs, keyed by test (e.g. "hardness" → hardness rows of every lot).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RailpadAnnexureResponseDto {
    private String callNo;
    /** IBS case no. of the call's PO (PO header, else the PO item of the call's Sr.), shown on the ITP. */
    private String ibsCaseNo;
    /** Rail pad type as raised in the call (falls back to the saved tests' pad type). */
    private String padType;
    /** RDSO drawing no. of the call. */
    private String drawingNo;
    /** Offered quantity of the call in Nos (sum of the lots' offered qty). */
    private Integer offeredQtyNos;
    private List<String> lots;
    /** Vendor's lot numbers as raised in the call, in call order. */
    private List<String> callLots;
    private RailpadAnnexureHeaderDto header;
    private Map<String, List<?>> tests;
}
