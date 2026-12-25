package com.sarthi.itpobservation.service;

import com.sarthi.itpobservation.dto.ItpObservationDto;
import com.sarthi.itpobservation.dto.ItpObservationSaveRequest;

import java.util.List;

/**
 * IE-edited ERC ITP observations (raw material ER and final EF, stored separately). Rail Pad has its own tables/API.
 * Only Observation text is editable; edited text replaces the system text on the ITP. Every change is audited.
 */
public interface ItpObservationService {

    /** Edited rows of a call and stage. */
    List<ItpObservationDto> getByCallNo(String callNo, String stage);

    /** Saves the given rows (blank text resets the row to the system text). IE roles only. */
    List<ItpObservationDto> save(String callNo, ItpObservationSaveRequest request);

    /** Resets one row to the system text. IE roles only. */
    void reset(String callNo, String stage, String rowKey);
}
