package com.sarthi.dto.cm;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CmBulkAssignResponseDto {
    private int totalRequested;
    private int successCount;
    private int failureCount;
    private Integer targetUserId;
    private String targetIeName;
    private String targetEmployeeCode;
    private List<CmBulkAssignResultItemDto> results;
}
