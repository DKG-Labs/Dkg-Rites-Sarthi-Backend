package com.sarthi.rejectioncharge.service;

import com.sarthi.rejectioncharge.dto.RejectionTestChargeDto;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;

public interface RejectionTestChargeService {

    /** Saves (or updates) the IE's test charges for a call. Only IE roles; amount must be 0 or more. */
    RejectionTestChargeDto save(RejectionTestChargeDto dto);

    /** Test charges of one call; testCharges is null when none is entered yet. */
    RejectionTestChargeDto get(String callNumber);

    /** Test charges by call number (upper case) for many calls in one query; calls without an entry are absent. */
    Map<String, BigDecimal> testChargesByCall(Collection<String> callNumbers);
}
