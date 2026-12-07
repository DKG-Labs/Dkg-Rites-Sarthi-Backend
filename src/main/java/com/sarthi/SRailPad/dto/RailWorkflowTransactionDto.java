package com.sarthi.SRailPad.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class RailWorkflowTransactionDto {

        private Long workflowTransitionId;

        private Long moduleId;

        private Long workflowId;

        private String requestId;

        private String action;

        private String status;

        private String remarks;

        private Long assignedToUser;
        private String assignedToUserName;
        private String assignedToUserEmployeeCode;

        private Long actionBy;

        private LocalDateTime createdDate;

        private String currentRole;
        private String nextRole;
        private String shift;

        private String vendorCode;
        private String vendorName;
        private String rlyPoSrNo;
        private String rlyShortName;
        private String poNo;
        private String poSr;
        private String caseNo;
        private String ibsCaseNo;
        private String dpDate;
        private String extDpDate;
        private String placeOfInspection;
        private LocalDateTime callDate;
        private java.time.LocalDate desiredInspectionDate;
        private Integer offeredQty;
        private Integer totalQty;
        private java.time.LocalDate scheduleDate;
        private java.time.LocalDate scheduledDate;
        private Integer noOfSets;
        private Integer noOfLots;
        private String railPadType;
        private String productType;
        private String productStage;
        private String stageOfInspection;
        private String callType;
        private String plantId;

        private String poiCode;

        private List<Integer> accessibleUserIds;

        private Long createdBy;

        private String rio;
        private Long modifiedBy;

        private String jobStatus;


        private LocalDateTime updatedDate;

        private String ibsStatus;
        private String ibsReason;

    /** Call value rule: why the call was parked at Call Desk, or the override note. */
    private String parkReason;
    /** Call value incl. GST (Rs) when the rule was applied. */
    private java.math.BigDecimal callValue;
}
