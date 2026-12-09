package com.sarthi.Sms.dto.iso;

import java.util.List;

/**
 * Weld Panel Inspection Report (RITES Central Region, Bhilai): joints of the date/shift plus the latest
 * TLT / Hardness / Macro joint and date up to that day and joints welded since the last TLT / Macro.
 * Electrode status, hole Go/No-Go gauges and chamfering are not captured, so they are filled by hand.
 */
public record WeldPanelInspIsoDto(
        List<Joint> joints,
        String tltJointNo, String tltDate,
        String hardnessJointNo, String hardnessDate,
        String macroJointNo, String macroDate,
        Long jointsSinceTlt, Long jointsSinceMacro,
        String ieName) {

    public record Joint(String jointNumber, String panelId) {
    }
}
