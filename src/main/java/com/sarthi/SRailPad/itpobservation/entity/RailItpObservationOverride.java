package com.sarthi.SRailPad.itpobservation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** IE-edited Observation text of one Rail Pad (RPF) ITP row; the ITP shows it instead of the system text. */
@Entity
@Table(name = "rail_itp_observation_override",
        uniqueConstraints = @UniqueConstraint(name = "uk_rail_itp_obs_call_row", columnNames = {"call_no", "row_key"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RailItpObservationOverride {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "call_no", nullable = false, length = 50)
    private String callNo;

    /** ITP row S.No., e.g. (a), d.5, f.2. */
    @Column(name = "row_key", nullable = false, length = 60)
    private String rowKey;

    @Column(name = "observation", columnDefinition = "TEXT")
    private String observation;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
