package com.sarthi.dto.WorkflowDtos;

import lombok.Data;

import jakarta.persistence.Column;
import java.util.Date;
import java.util.List;

@Data
public class WorkflowTransitionDto {

    private Integer workflowTransitionId;
    private Integer workflowId;
    private Integer transitionId;

    private String requestId;

    private String status;      // SUBMITTED / VERIFIED / RETURNED / ROUTED_CORRECTION
    private String action;      // VERIFY / RETURN_TO_VENDOR / FIX_ROUTING
    private String remarks;

    private String currentRole;
    private String nextRole;

    private String createdBy;
    private Date createdDate;
    /** Original call date: createdDate of the 'Created' workflow row (additive field). */
    private Date callCreatedDate;

    private Integer transitionOrder;
    private Integer workflowSequence;
    private Integer assignedToUser;
    private String assignedToUserName;

    private String modifiedBy;

    private String poNo;
    private String rawPoNo;
    private String vendorName;
    private String productType;
    private String desiredInspectionDate;
    private String ibsCaseNo;

    // Inspection date range (start - end)
    private String inspectionDate;

    private String rio;

    private List<Integer> processIes;

    private List<Integer> finalIes;
    private String placeOfInspection;
    private String dpDate;
    private String extDpDate;

    /** Call value rule: why the call was parked at Call Desk, or the override note. */
    private String parkReason;
    /** Call value incl. GST (Rs) when the rule was applied. */
    private java.math.BigDecimal callValue;

    /** IE pending-calls display: ERC type, offered qty + UoM, heats (RM) / lots (Process, Final). */
    private String ercType;
    private String offeredQty;
    private String uom;
    private List<String> heatNumbers;
    private List<String> lotNumbers;
}
