package com.sarthi.dto.reports;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RailPadPoLifeCycle3rdLevelDto {
    private Integer slNo;
    private String callNo;
    private Double offeredQty;
    private Double acceptedQty;
    private Double rejectedQty;
    private Double rejectionPercentage;
    /** PROCESS or FINAL */
    private String stage;
    /** Call status: SEND_CALL_TO_IBS (IC issued), PENDING, WITHDRAW, CANCELLED */
    private String status;
    /** Process IC no (process calls only) */
    private String icNo;

    public RailPadPoLifeCycle3rdLevelDto(Integer slNo, String callNo, Double offeredQty, Double acceptedQty,
                                         Double rejectedQty, Double rejectionPercentage) {
        this(slNo, callNo, offeredQty, acceptedQty, rejectedQty, rejectionPercentage, null, null, null);
    }
}
