package com.sarthi.Sleeper.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data

public class SleeperWorkflowTransactionDto {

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
    private String plantId;

    private String poiCode;

    private List<Integer> accessibleUserIds;

    private Long createdBy;

    private String rio;
    private Long modifiedBy;

    private String jobStatus;


    private LocalDateTime updatedDate;

    private String productionUnit;

    private String batchNumber;

    private LocalDate castingDate;

    private Integer totalCastedSleepers;

//mix design
    private String mixId;
    private String concreteGrade;
    private String authorityOfApproval;

//plant profile
    private String plantName;
   // private String vendorCode;
    private String plantType;
    private Integer numberOfSheds;

//rawmaterial

    // Incoming RM (modules 5-10: HTS Wire, Cement, Admixture, Aggregates, SGCI, Dowel)
    private String manufacturer;
    private String source;
    private String gradeSpec;
    private String invoiceNumber;
    private String challanNumber;
    private String ritesIcNumber;
    private LocalDate dateOfReceipt;
    private Double totalQtyReceived;

    // RM consumption (modules 13-18)
    private String dateOfUse;
    private String rawMaterial;
    private String subType;
    private String usedFor;
    private Integer sleepersMade;
    private Double estimatedQty;
    private Double actualQty;

    private String rawMaterialType;
    private String supplierName;
    private String approvalReference;
    private LocalDate validFrom;
    private LocalDate validTo;

    // Call Desk & Inspection details
    private String poNo;
    private String poSr;
    private String rlyShortName;
    private String rlyPoSrNo;
    private String caseNo;
    private String vendorName;
    private String stageOfInspection;
    private String placeOfInspection;
    private LocalDate desiredInspectionDate;
    private String dpDate;
    private String extDpDate;
    private String ieName;
    private String productType;
    private String sleeperType;
    private java.math.BigDecimal offeredQty;
    private java.math.BigDecimal acceptedQty;
    private String icNo;
    private LocalDate icDate;
    private String uom;
    private LocalDate scheduleDate;
    private LocalDateTime callDate;

    // IBS Integration details
    private String ibsStatus;
    private String ibsReason;
    private String ibsCaseNo;

    /** Call value rule: why the call was parked at Call Desk, or the override note. */
    private String parkReason;
    /** Call value incl. GST (Rs) when the rule was applied. */
    private java.math.BigDecimal callValue;
}
