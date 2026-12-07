package com.sarthi.SRailPad.dto;

import lombok.Data;

@Data
public class RailpadRemapSubmitDto {
    private String callNo;
    private String plantId;
    private Integer oldUserId;
    private Integer newUserId;

    /** User confirmed assigning a >= Rs 50 lakh call to a non-regular IE (call value rule). */
    private Boolean overrideConfirmed;
    /** Logged-in user doing the remap (for the override history note). */
    private Integer actionBy;
}
