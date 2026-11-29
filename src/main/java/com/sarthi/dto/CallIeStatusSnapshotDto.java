package com.sarthi.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Historical snapshot of a Call's Region, assigned IE details (Region &amp; Role),
 * and the Controlling Manager (CM) assigned to that IE at the exact moment an
 * inspection call is FINISHED or PAUSED.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CallIeStatusSnapshotDto {

    private Long id;
    private String product;
    private String stage;
    private String callNo;
    private Long callRecordId;
    private String poNo;
    private Integer workflowTransitionId;

    private String eventType;
    private String eventAction;
    private String eventStatus;
    private LocalDate eventDate;
    private LocalDateTime capturedAt;
    private String source;

    private String callRio;
    private String callRioRaw;

    private Integer ieUserId;
    private String ieEmployeeCode;
    private String ieUsername;
    private String ieName;
    private String ieDisplayName;
    private String ieDesignation;
    private String ieRio;
    private String ieRioRaw;
    private String ieRole;
    private String ieProductType;

    private Integer cmUserId;
    private String cmEmployeeCode;
    private String cmName;
    private String cmDisplayName;
    private String cmRio;

    private Integer actionByUserId;
    private String remarks;
}
