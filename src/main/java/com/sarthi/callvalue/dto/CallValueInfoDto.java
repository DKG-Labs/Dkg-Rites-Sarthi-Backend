package com.sarthi.callvalue.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Call value of a call and its mapped IEs with employment type (Call Desk: Regular in green, others in red).
 *
 * @param callValue   incl. GST (Rs), null if not available
 * @param limit       Regular-IE limit (Rs 50 lakh)
 * @param highValue   callValue >= limit (or value not available)
 * @param mappedIes   IEs the call is mapped to
 */
public record CallValueInfoDto(BigDecimal callValue, BigDecimal limit, boolean highValue, List<MappedIe> mappedIes) {

    public record MappedIe(Integer userId, String name, String employeeCode, String employmentType, boolean regular) {
    }
}
