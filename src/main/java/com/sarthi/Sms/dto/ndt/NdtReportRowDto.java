package com.sarthi.Sms.dto.ndt;

import java.time.LocalDate;

import lombok.Data;

/** One NDT report row (a shift, or a day when view = DAY). Text columns join distinct values with ", ". */
@Data
public class NdtReportRowDto {
    private LocalDate date;
    private String shift;
    /** IE(s) who filled the shift(s), distinct names joined with ", ". */
    private String ieName;
    /** Manufacturer = ndt_duty.organisation (BSP / JSPL). */
    private String manufacturer;
    private String ndtStation;
    private String railGrade;
    private String railSection;
    private String railLength;
    private int railsTested;
    private int utMarkedSuspected;
    private int recycled;
    private int utRejected;
    private int ectSuspected;
    private int bodyStraightnessA;
    private int bodyStraightnessA1;
    private int bodyStraightnessMarked;
    private int pmgMarked;
    /** AI analysis – not captured yet, always null. */
    private Integer aiSurfaceDefect;
    private Integer aiDimensionalVariation;
    private Integer aiHeatNoOcr;
}
