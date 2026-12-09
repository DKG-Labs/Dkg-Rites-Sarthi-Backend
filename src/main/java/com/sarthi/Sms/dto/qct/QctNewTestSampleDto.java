package com.sarthi.Sms.dto.qct;

import lombok.Data;

@Data
public class QctNewTestSampleDto {
    private Integer qctId;
    private String heatNo;
    private String mill;
    private String railGrade;
    private String railSection;
    private Integer strandNo;
    private String sampleId;
    private String qctType;
    private String dutyId;
    /** Manufacturing plant: BSP / JSPL */
    private String organisation;
}

