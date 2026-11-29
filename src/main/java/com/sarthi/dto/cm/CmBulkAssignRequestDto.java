package com.sarthi.dto.cm;

import lombok.Data;

import java.util.List;

@Data
public class CmBulkAssignRequestDto {
    private List<String> callNumbers;
    private Integer targetUserId;
    private String remarks;
}
