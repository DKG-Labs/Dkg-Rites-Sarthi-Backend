package com.sarthi.Sms.dto.qct;

import lombok.Data;

/**
 * One QCT Record row = sample month + mill + rail grade + rail section + manufacturer.
 * Each test column lists one line per sample ("heat-strand : value"), lines separated by "\n".
 */
@Data
public class QctMonthlyRecordDto {
    /** e.g. "Feb 2024" */
    private String sampleMonth;
    private String mill;
    private String railGrade;
    private String railSection;
    /** Manufacturing plant: BSP / JSPL (blank for samples declared before plant was captured). */
    private String manufacturer;
    /** IE(s) who declared the samples, distinct names joined with ", ". */
    private String ieName;
    private String residualStress;
    private String fractureToughness;
    private String fatigue;
    private String fcgr;
    private String centrelineHardness;
    /** Test remarks, distinct, one per line. */
    private String testResults;
}
