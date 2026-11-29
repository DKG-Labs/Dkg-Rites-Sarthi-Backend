package com.sarthi.service;

import com.sarthi.dto.cm.CmAvailableIeDto;
import com.sarthi.dto.cm.CmBulkAssignRequestDto;
import com.sarthi.dto.cm.CmBulkAssignResponseDto;

import java.util.List;

public interface CmCallAssignmentService {

    List<CmAvailableIeDto> getAvailableIes(String product, String stage, String rio, Boolean teamOnly);

    default List<CmAvailableIeDto> getAvailableIes(String product, String stage, String rio, Boolean teamOnly, List<String> callNumbers) {
        return getAvailableIes(product, stage, rio, teamOnly);
    }

    CmBulkAssignResponseDto bulkAssignCalls(CmBulkAssignRequestDto request);
}
