package com.sarthi.dto.reports;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RailPadPoLifeCycle1stLevelDto {
    private Integer slNo;
    private String rly;
    private String poNo;
    private LocalDateTime poDate;
    private String vendor;
    private String rio;
    private Long totalQty;
    private Long acceptedQty;
    private Long overallPoBalance;
    private String railPadType;
    /** PO unit: Set or Nos. */
    private String uom;
    /** Sets / Nos split (set after construction). */
    private RailPadSetNosQty setNos;

    public RailPadPoLifeCycle1stLevelDto(Integer slNo, String rly, String poNo, LocalDateTime poDate, String vendor,
                                         String rio, Long totalQty, Long acceptedQty, Long overallPoBalance,
                                         String railPadType) {
        this(slNo, rly, poNo, poDate, vendor, rio, totalQty, acceptedQty, overallPoBalance, railPadType, null, null);
    }
}
