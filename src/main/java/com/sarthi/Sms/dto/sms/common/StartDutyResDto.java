package com.sarthi.Sms.dto.sms.common;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class StartDutyResDto {
    private String date;
    private String startTime;
    private String sms;
    private String shift;
    private String dutyId;
    private String mill;
    private String organisation;
    private String railSection;
    private String railGrade;
    private String ndt;
    private Integer lineNo;
    private BigDecimal stdOffLength;
    private String ieName1;
    private String ieName2;
    private String ieName3;
    private String rclIeName1;
    private String rclIeName2;
    private String rclIeName3;
    private String weldingLine;
    private String qct;
    /** SMS: YES / NO (No Casting); null until set. */
    private String castingStatus;
    /** SMS: heats worked in this duty – No Casting is allowed only when 0. */
    private Long heatCount;
}
