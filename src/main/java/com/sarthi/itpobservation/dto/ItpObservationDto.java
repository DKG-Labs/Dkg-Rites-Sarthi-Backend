package com.sarthi.itpobservation.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One edited ITP row: row key (e.g. partA.chemical, d.5) and its Observation text. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ItpObservationDto {
    private String rowKey;
    private String observation;
    private String updatedBy;
    private String updatedAt;
}
