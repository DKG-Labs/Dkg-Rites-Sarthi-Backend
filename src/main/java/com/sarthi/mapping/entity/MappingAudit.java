package com.sarthi.mapping.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDateTime;

/** One mapping change made from Admin -> Mapping (table created by V20261130_002__mapping_audit.sql). */
@Entity
@Table(name = "mapping_audit")
@Data
public class MappingAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "category", nullable = false, length = 20)
    private String category;

    @Column(name = "product", length = 20)
    private String product;

    @Column(name = "entity_a", nullable = false, length = 100)
    private String entityA;

    @Column(name = "entity_b", nullable = false, length = 100)
    private String entityB;

    @Column(name = "action", nullable = false, length = 20)
    private String action;

    @Column(name = "prev_id", length = 100)
    private String prevId;

    @Column(name = "new_id", length = 100)
    private String newId;

    @Column(name = "source", nullable = false, length = 30)
    private String source;

    @Column(name = "prev_value", length = 255)
    private String prevValue;

    @Column(name = "new_value", length = 255)
    private String newValue;

    @Column(name = "remarks", length = 500)
    private String remarks;

    @Column(name = "changed_by", nullable = false, length = 50)
    private String changedBy;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt;
}
