package com.sarthi.SRailPad.itpobservation.service;

import com.sarthi.SRailPad.itpobservation.dto.RailItpObservationDto;

import java.util.List;

/** IE-edited Rail Pad (RPF) ITP observations; edited text replaces the system text. Every change is audited. */
public interface RailItpObservationService {

    List<RailItpObservationDto> getByCallNo(String callNo);

    /** Saves the given rows (blank text resets the row to the system text). IE roles only. */
    List<RailItpObservationDto> save(String callNo, List<RailItpObservationDto> observations);
}
