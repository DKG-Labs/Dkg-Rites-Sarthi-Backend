package com.sarthi.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DimensionalCheckResponseDTO {

    // ERC type of the call (inspection_calls.erc_type): MK-III / MK-V / ERC-J
    private String ercType;
    // Header information
    private String inspectionCallNo;
    private String manufacturer;
    private String certificateNo;
    private String sourceOfRawMaterial;
    private String colorCode;
    private String quantity;
    private String dateOfInspection;
    
    // Technical Data Rows (20 samples per heat)
    private List<RmDimensionalCheckDto> rows;
}
