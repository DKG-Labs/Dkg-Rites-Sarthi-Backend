package com.sarthi.Sms.dto.iso;

import java.util.List;

import lombok.Data;

@Data
public class SriFinalInspDto {
    ShortRailMasterDto masterDtls;
    List<ShortRailRejectionAnalysisDto> rejectionAnalysisDtls;
    /** Manufacturer the report was asked for (BSP / JSPL), null = all */
    String manufacturer;
    /** IE(s) who filled the short-rail duty of the shift, distinct names joined with ", " */
    String ieName;
    /** Page 2: USFD on-line report (short rails) – NDT station SR of the shift */
    UsfdOnline usfdOnline;
    /** Page 2: flash butt welded joints – long rail stationary welding (RSM) and URM */
    WeldJoints weldRsm;
    WeldJoints weldUrm;

    @Data
    public static class UsfdOnline {
        private String railSectionLength;
        private Integer throughMachine;
        private Integer suspected;
        private Integer recycled;
        private Integer declaredRejected;
        private String ieName;
    }

    /** Joints of the shift: dimensional check (refinish = result Refinish) and ultrasonic testing */
    @Data
    public static class WeldJoints {
        private String railSectionLength;
        private Integer dimOffered;
        private Integer dimAccepted;
        private Integer dimRefinish;
        private Integer dimRejected;
        private Integer utOffered;
        private Integer utAccepted;
        private Integer utRejected;
        private String ieName;
    }
}
