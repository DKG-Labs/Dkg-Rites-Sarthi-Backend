package com.sarthi.dto;

import lombok.Data;

@Data
public class RemapSubmitDto {
    private String callNo;
    private String poiCode;
    private String previousEmpCode;
    private String newEmpCode;
    private String stage; // "ER" or "EF" or "EP"
    /** User confirmed assigning a >= Rs 50 lakh call to a non-regular IE (call value rule). */
    private Boolean overrideConfirmed;
    /** Logged-in user doing the remap (for the override history note). */
    private Integer actionBy;
}
