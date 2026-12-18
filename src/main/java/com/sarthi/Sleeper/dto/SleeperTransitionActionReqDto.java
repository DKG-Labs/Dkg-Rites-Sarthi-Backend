package com.sarthi.Sleeper.dto;

import lombok.Data;

@Data
public class SleeperTransitionActionReqDto {

    private Long workflowTransitionId;

    private Long moduleId;

    private String requestId;

    private String action;

    private String remarks;

    private Long actionBy;

    private String bookNo;

    private String setNo;

    /** "old" = paper book (IBS verify not needed), "new"/null = must pass IBS verify. */
    private String icType;

    // Cancellation specific fields
    private String cancellationBasis;
    private String visitStatus;
    private String reasons;
    private java.util.List<String> cancellationReasons;
    private String cancellationDescription;
    private java.math.BigDecimal materialValue;
    private java.math.BigDecimal percentage;
    private java.math.BigDecimal cancellationPercentage;
    private java.math.BigDecimal calculatedCharges;
    private java.math.BigDecimal maximumCap;
    private java.math.BigDecimal finalCancellationCharges;
    private String documentName;
    private String vendorCode;
    private String pincode;
    private String materialAvailable;
    private String updatedBy;

    // Call Result Dispatch & Pause fields
    private String callResult;
    private String systemStatus;
    private String resultStatus;
    private String pauseReason;

    /** User confirmed assigning a >= Rs 50 lakh call to a non-regular IE (call value rule). */
    private Boolean overrideConfirmed;
}
