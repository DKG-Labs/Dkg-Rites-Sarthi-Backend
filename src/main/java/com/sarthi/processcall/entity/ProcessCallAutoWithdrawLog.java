package com.sarthi.processcall.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Audit row for each process call the daily job withdrew (or failed to). Script V20261207_005. */
@Data
@Entity
@Table(name = "process_call_auto_withdraw_log")
public class ProcessCallAutoWithdrawLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_date", nullable = false)
    private LocalDate runDate;

    @Column(name = "product", nullable = false, length = 20)
    private String product;

    @Column(name = "call_no", nullable = false, length = 50)
    private String callNo;

    @Column(name = "po_no", length = 100)
    private String poNo;

    @Column(name = "po_sr", length = 50)
    private String poSr;

    @Column(name = "vendor_code", length = 100)
    private String vendorCode;

    @Column(name = "unit_or_plant", length = 255)
    private String unitOrPlant;

    @Column(name = "call_date")
    private LocalDateTime callDate;

    @Column(name = "age_days")
    private Integer ageDays;

    @Column(name = "status_at_check", length = 100)
    private String statusAtCheck;

    @Column(name = "result", nullable = false, length = 20)
    private String result;

    @Column(name = "message", length = 1000)
    private String message;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
