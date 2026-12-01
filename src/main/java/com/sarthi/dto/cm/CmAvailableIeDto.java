package com.sarthi.dto.cm;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CmAvailableIeDto {
    private Integer userId;
    private String employeeCode;
    private String fullName;
    private String roleName;
    private List<String> roleNames;
    private String productType;
    private String rio;
    private Integer controllingManagerId;
    private boolean underMyTeam;
}
