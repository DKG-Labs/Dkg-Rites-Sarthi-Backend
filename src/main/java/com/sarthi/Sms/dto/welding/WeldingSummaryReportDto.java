package com.sarthi.Sms.dto.welding;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Welding Summary row = date + shift + rail section + grade + workspot + welding machine + rail length.
 * The screen sums rows for Day wise / filters; panel id lists let it count each panel once.
 * Joint: accepted = OK / Accepted, rejected = Reject / Rejected / Cut & Reweld (Hold / Refinish in neither).
 * Dimensional / UT: the joint's dimension / usfd flag (OK = accepted, Not OK = rejected).
 */
@Data
@NoArgsConstructor
public class WeldingSummaryReportDto {
    private String date;
    private String shift;
    private String railSection;
    private String railGrade;
    private String inspectionWorkspot;
    /** From the joint number's suffix, e.g. 03421124BSP1 → BSP1 */
    private String weldingMachineNumber;
    private Integer numberOfJointsOfferedForInspection = 0;
    private Integer numberOfPanelsOfferedForInspection = 0;
    private Integer dimensionalCheckAccepted = 0;
    private Integer dimensionalCheckRejected = 0;
    private Integer utCheckAccepted = 0;
    private Integer utCheckRejected = 0;
    private Integer numberOfJointsAccepted = 0;
    private Integer numberOfJointsRejected = 0;
    private Integer numberOfPanelsAccepted = 0;
    private Integer numberOfPanelsRejected = 0;
    /** Rail length used for welding (rail ID 1 length) */
    private String railLength;
    private String ieName;
    private String manufacturer;
    private List<String> panelIds = new ArrayList<>();
    private List<String> acceptedPanelIds = new ArrayList<>();
    private List<String> rejectedPanelIds = new ArrayList<>();
}
