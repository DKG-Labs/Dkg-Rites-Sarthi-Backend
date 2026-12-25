package com.sarthi.itpobservation.dto;

import lombok.Data;

import java.util.List;

/** Bulk save of a call's edited ERC ITP observations for one stage (ER / EF). */
@Data
public class ItpObservationSaveRequest {
    private String stage;
    private List<ItpObservationDto> observations;
}
