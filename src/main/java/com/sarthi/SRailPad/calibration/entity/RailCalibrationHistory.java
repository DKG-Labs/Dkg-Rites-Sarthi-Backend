package com.sarthi.SRailPad.calibration.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/** Audit trail of a Rail Pad plant calibration register: one row per save and per item added / changed / removed. */
@Entity
@Table(name = "rail_calibration_history")
@Data
public class RailCalibrationHistory {

    public static final String CREATE = "CREATE";
    public static final String UPDATE = "UPDATE";
    public static final String ITEM_ADDED = "ITEM_ADDED";
    public static final String ITEM_UPDATED = "ITEM_UPDATED";
    public static final String ITEM_REMOVED = "ITEM_REMOVED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "register_id", nullable = false)
    private Long registerId;

    @Column(name = "plant_id", nullable = false, length = 100)
    private String plantId;

    @Column(name = "action", nullable = false, length = 20)
    private String action;

    @Column(name = "item_name", length = 255)
    private String itemName;

    @Column(name = "details", length = 1000)
    private String details;

    @Column(name = "changed_by", length = 50)
    private String changedBy;

    @Column(name = "changed_date", nullable = false)
    private LocalDateTime changedDate;
}
