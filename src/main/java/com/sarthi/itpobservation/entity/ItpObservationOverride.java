package com.sarthi.itpobservation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** IE-edited Observation text of one ITP row; the ITP shows it instead of the system-generated text. */
@Entity
@Table(name = "erc_itp_observation_override",
        uniqueConstraints = @UniqueConstraint(name = "uk_erc_itp_obs_call_stage_row", columnNames = {"call_no", "stage", "row_key"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ItpObservationOverride {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "call_no", nullable = false, length = 50)
    private String callNo;

    /** ER (raw material) or EF (final): raw material and final are stored separately. */
    @Column(name = "stage", nullable = false, length = 10)
    private String stage;

    @Column(name = "row_key", nullable = false, length = 60)
    private String rowKey;

    @Column(name = "observation", columnDefinition = "TEXT")
    private String observation;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
