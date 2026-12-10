package com.sarthi.SRailPad.rawmaterial.entity;

import com.sarthi.entity.BaseAuditEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Rail Pad raw material stock movement: Vendor enters INCOMING / CONSUMPTION, Process IE verifies.
 * Only VERIFIED rows count towards the ledger balance.
 */
@Entity
@Table(name = "rail_rm_transaction")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RailRmTransaction extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** INCOMING or CONSUMPTION */
    @Column(name = "txn_type", nullable = false, length = 20)
    private String txnType;

    @Column(name = "vendor_code", length = 50)
    private String vendorCode;

    @Column(name = "plant_id", length = 50)
    private String plantId;

    /** virgin, carbon, silica, nylon, chemical */
    @Column(name = "material_category", nullable = false, length = 30)
    private String materialCategory;

    @Column(name = "material_sub_type", length = 100)
    private String materialSubType;

    /** Chemical sub-type / particle size / denier etc. */
    @Column(name = "spec_value", length = 100)
    private String specValue;

    @Column(name = "source_of_supply", length = 200)
    private String sourceOfSupply;

    @Column(name = "txn_date", nullable = false)
    private LocalDate txnDate;

    @Column(name = "invoice_number", length = 100)
    private String invoiceNumber;

    @Column(name = "invoice_date")
    private LocalDate invoiceDate;

    @Column(name = "eway_bill_number", length = 100)
    private String ewayBillNumber;

    @Column(name = "eway_bill_date")
    private LocalDate ewayBillDate;

    @Column(name = "tc_number", length = 100)
    private String tcNumber;

    @Column(name = "tc_date")
    private LocalDate tcDate;

    /** Consumption: Manufacturing of Rail Pads / Wastage */
    @Column(name = "used_for", length = 100)
    private String usedFor;

    @Column(name = "batch_ref", length = 100)
    private String batchRef;

    @Column(name = "quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    @Column(name = "remarks", length = 500)
    private String remarks;

    @Column(name = "document_url", length = 1000)
    private String documentUrl;

    /** PENDING, RETURNED, VERIFIED */
    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "ie_remarks", length = 500)
    private String ieRemarks;

    @Column(name = "verified_by", length = 100)
    private String verifiedBy;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "is_deleted", nullable = false)
    private Boolean deleted;
}
