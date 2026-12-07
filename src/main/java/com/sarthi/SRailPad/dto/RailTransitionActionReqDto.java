package com.sarthi.SRailPad.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data
public class RailTransitionActionReqDto {

    private Long workflowTransitionId;

    private Long moduleId;

    private String requestId;

    private String action;

    private String remarks;

    private Long actionBy;
    private String shift;

    // Cancellation specific fields
    private String materialAvailable;
    private String cancellationBasis;
    private String visitStatus;
    private List<String> cancellationReasons;
    private String cancellationDescription;
    private BigDecimal materialValue;
    private BigDecimal cancellationPercentage;
    private BigDecimal calculatedCharges;
    private BigDecimal maximumCap;
    private BigDecimal finalCancellationCharges;
    private String documentName;
    private String vendorCode;
    private String pincode;
    private String updatedBy;

    // Call Result Dispatch & Pause fields
    private String callResult;
    private String systemStatus;
    private String resultStatus;
    private String pauseReason;

    /** User confirmed assigning a >= Rs 50 lakh call to a non-regular IE (call value rule). */
    private Boolean overrideConfirmed;
}
