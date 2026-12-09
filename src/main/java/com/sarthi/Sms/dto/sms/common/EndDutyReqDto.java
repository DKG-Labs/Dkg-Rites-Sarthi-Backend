package com.sarthi.Sms.dto.sms.common;

import lombok.Data;

@Data
public class EndDutyReqDto {
    private String dutyId;
    private String shiftRemarks;
    /** SMS End Duty: true when there was no casting in the shift (saved as casting_status NO, else YES). */
    private Boolean noCasting;
    private Boolean ieConfirmation;
    private String machineSNoHead;
    private String machineSNoFoot;
    private String probeDetailsHead;
    private String probeDetailsFoot;
    private String probeDbHead;
    private String probeDbFoot;
    private String remarksHead;
    private String remarksFoot;

    private Integer jointsWeldedPrevShiftBsp2;
    private Integer jointsWeldedPrevShiftBsp1;
    private Integer jointsWeldedPrevShiftBsp4;
}
