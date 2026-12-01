package com.sarthi.dto.cm;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CmBulkAssignResultItemDto {
    private String callNumber;
    private String product;
    private boolean success;
    private String message;
    private String previousIe;
    private String newIe;
}
