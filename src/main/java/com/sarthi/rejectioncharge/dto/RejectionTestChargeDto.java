package com.sarthi.rejectioncharge.dto;

import lombok.Data;

import java.math.BigDecimal;

/** IE test charges for a fully rejected call (Rs, before GST). */
@Data
public class RejectionTestChargeDto {
    private String callNumber;
    /** ERC / SLEEPER / RAILPAD */
    private String productType;
    private BigDecimal testCharges;
    private String remarks;
}
