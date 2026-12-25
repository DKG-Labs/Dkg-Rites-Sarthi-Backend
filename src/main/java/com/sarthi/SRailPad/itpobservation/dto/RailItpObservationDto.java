package com.sarthi.SRailPad.itpobservation.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One edited Rail Pad ITP row: S.No. key (e.g. d.5) and its Observation text. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RailItpObservationDto {
    private String rowKey;
    private String observation;
    private String updatedBy;
    private String updatedAt;
}
