package com.sarthi.Sms.entity.welding;

import java.math.BigDecimal;

import lombok.Data;
import lombok.NoArgsConstructor;

/** Weld Joint Periodic Test report: one row per marked test sample (TLT / HARDNESS / MACRO / MICRO). */
@Data
@NoArgsConstructor
public class TestSampleReportDto {
    private String mill;
    private String railSection;
    private String railGrade;
    private String inspectionWorkspot;
    private String weldingMachineNumber;
    private String tltJointNo;
    private String tltMarkingDateShift;
    private String tltTestingStatus;
    private String tltLoadDeflection;
    private String tltRemark;
    private String hardnessJointNo;
    private String hardnessMarkingDate;
    private String hardnessTestingStatus;
    private String hardnessDeviation;
    private String hardnessRemark;
    private String macroMicroJointNo;
    private String macroMicroMarkingDate;
    private String macroMicroTestingStatus;
    private String macroMicroHazFullRailFoot;
    private String macroMicroHazOneSideFoot;
    private String macroMicroRemark;
    private BigDecimal railLength1;
    private BigDecimal railLength2;
    private String ieName;

    /** BSP / JSPL: welding_test_sample.plant, else the duty's organisation. */
    private String manufacturer;
    /** TLT / HARDNESS / MACRO / MICRO */
    private String testType;
    /** Marking duty date (dd/MM/yyyy) and shift – used for Shift wise / Day wise. */
    private String markingDate;
    private String markingShift;
    private String weldingLine;
    /** MICRO: "Micro free" / "Not micro free" (+ ", ASTM coarser"), "Pending" until tested. */
    private String microResult;
    /** Joints welded on the same mill + line since the last TLT/hardness marking, and since the last macro/micro marking (up to the To date). */
    private Long jointsSinceTltHardness;
    private Long jointsSinceMacro;
}
