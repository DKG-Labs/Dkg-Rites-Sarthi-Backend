package com.sarthi.SRailPad.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;
@Entity
@jakarta.persistence.EntityListeners(com.sarthi.notification.sms.CallAssignmentEntityListener.class)
@Table(name = "rail_workflow_transaction")
@Data
public class RailWorkflowTransaction {


        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private Integer workflowTransitionId;

        private Long workflowId;

        private Long moduleId;

        private String requestId;

        private String action;

        private String status;

        @Column(columnDefinition = "TEXT")
        private String remarks;

        private String currentRole;
        private String nextRole;
        private String shift;

        private String poiCode;

        private String rio;

        private Long assignedToUser;

        private String vendorCode;
        private String plantId;

        private Long createdBy;

        private Long modifiedBy;

        private LocalDateTime createdDate;

        private LocalDateTime updatedDate;

        private String jobStatus;

    /** Why the call was parked at Call Desk / override note (call value rule). Script V20261207_001. */
    @jakarta.persistence.Column(name = "park_reason", length = 500)
    private String parkReason;

    /** Call value incl. GST (Rs) when the call value rule was applied. */
    @jakarta.persistence.Column(name = "call_value", precision = 15, scale = 2)
    private java.math.BigDecimal callValue;



}
