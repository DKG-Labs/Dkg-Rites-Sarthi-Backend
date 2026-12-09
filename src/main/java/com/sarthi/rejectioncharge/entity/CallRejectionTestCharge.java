package com.sarthi.rejectioncharge.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Actual test charges the IE enters for a fully rejected call (Rs, before GST); one row per call. */
@Entity
@Table(name = "call_rejection_test_charges")
@Getter
@Setter
public class CallRejectionTestCharge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "call_number", nullable = false, length = 100, unique = true)
    private String callNumber;

    /** ERC / SLEEPER / RAILPAD */
    @Column(name = "product_type", nullable = false, length = 20)
    private String productType;

    @Column(name = "test_charges", nullable = false, precision = 15, scale = 2)
    private BigDecimal testCharges;

    @Column(name = "remarks", length = 500)
    private String remarks;

    @Column(name = "created_by", length = 50)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_by", length = 50)
    private String updatedBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
