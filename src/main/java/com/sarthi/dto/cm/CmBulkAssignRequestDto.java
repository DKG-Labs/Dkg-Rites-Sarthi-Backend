package com.sarthi.dto.cm;

import lombok.Data;

import java.util.List;

@Data
public class CmBulkAssignRequestDto {
    private List<String> callNumbers;
    private Integer targetUserId;
    private String remarks;
    /** CM confirmed assigning >= Rs 50 lakh calls to a non-regular IE (call value rule). */
    private Boolean overrideConfirmed;
}
