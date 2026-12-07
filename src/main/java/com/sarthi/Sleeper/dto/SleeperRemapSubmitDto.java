package com.sarthi.Sleeper.dto;

import lombok.Data;

@Data
public class SleeperRemapSubmitDto {
    private String callNo;
    private String plantId;
    private Integer oldUserId;
    private Integer newUserId;
    // true only when remapping from Pending Verification: also moves the plant's IE mapping
    private Boolean updatePlantMapping;

    /** User confirmed assigning a >= Rs 50 lakh call to a non-regular IE (call value rule). */
    private Boolean overrideConfirmed;
    /** Logged-in user doing the remap (for the override history note). */
    private Integer actionBy;
}
