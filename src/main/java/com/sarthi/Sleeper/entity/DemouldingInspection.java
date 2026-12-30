package com.sarthi.Sleeper.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "demoulding_inspection")
@Data
public class DemouldingInspection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String lineShedNo;

    private LocalDate inspectionDate;

    private String inspectionTime;

    private LocalDate castingDate;

    private String batchNo;

    private String benchNo;

    private String sleeperType;

    private String processStatus;

    private String visualCheck;

    private String dimCheck;

    private String overallRemarks;

    private String createdBy;

    private String updatedBy;

    private LocalDateTime createdDate;

    private LocalDateTime updatedDate;

    private String status;

    private String vendorCode;
    private String plantId;
    private String shift;

    /* One Inspection → Many Defects */

    @OneToMany(
            mappedBy = "inspection",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    // Lists that map many inspections (e.g. getAll) load the defective sleepers of up to 100 inspections per query
    // instead of one query per inspection (1,225 queries in 5 min on prod). Same rows, fewer round trips.
    @org.hibernate.annotations.BatchSize(size = 100)
    private List<DemouldingDefectiveSleeper> defectiveSleepers = new ArrayList<>();
}
