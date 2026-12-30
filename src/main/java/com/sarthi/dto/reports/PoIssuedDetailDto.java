package com.sarthi.dto.reports;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PoIssuedDetailDto {
    private String railwayZone;
    private String poNumber;
    private LocalDateTime poDate;
    private String vendor;
    private Long poQuantity;
    private String uom;
    private Long acceptedQtyAfterFinalInspection;
    private Long balanceQuantity;
    private String pdfPath;
    // Number of Final ICs issued (call sent to IBS) against this PO; null where the product does not report it
    private Long icIssuedCount;
    // Rail Pad only: number of Process ICs issued against this PO (set after construction)
    private Long processIcIssuedCount;
    // ERC POs ordered in MT only: quantities in MT (accepted clips converted at 1.088 kg each); null otherwise
    private Double poQuantityMt;
    private Double acceptedQtyMt;
    private Double balanceQuantityMt;

    public PoIssuedDetailDto(String railwayZone, String poNumber, LocalDateTime poDate, String vendor,
                             Long poQuantity, String uom, Long acceptedQtyAfterFinalInspection,
                             Long balanceQuantity, String pdfPath, Long icIssuedCount) {
        this(railwayZone, poNumber, poDate, vendor, poQuantity, uom, acceptedQtyAfterFinalInspection,
                balanceQuantity, pdfPath, icIssuedCount, null, null, null, null);
    }
}
