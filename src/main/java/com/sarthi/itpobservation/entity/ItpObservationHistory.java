package com.sarthi.itpobservation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Audit trail of ITP observation edits and resets. */
@Entity
@Table(name = "erc_itp_observation_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ItpObservationHistory {

    public static final String EDIT = "EDIT";
    public static final String RESET = "RESET";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "call_no", nullable = false, length = 50)
    private String callNo;

    @Column(name = "stage", nullable = false, length = 10)
    private String stage;

    @Column(name = "row_key", nullable = false, length = 60)
    private String rowKey;

    @Column(name = "action", nullable = false, length = 10)
    private String action;

    @Column(name = "old_text", columnDefinition = "TEXT")
    private String oldText;

    @Column(name = "new_text", columnDefinition = "TEXT")
    private String newText;

    @Column(name = "changed_by", length = 100)
    private String changedBy;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt;
}
