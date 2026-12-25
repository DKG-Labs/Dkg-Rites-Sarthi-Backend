package com.sarthi.SRailPad.annexure.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** IC header printed on every RPF annexure page (IC edit first, IC save-changes draft as fallback). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RailpadAnnexureHeaderDto {
    private String icNo;
    private String date;
    private String bookNo;
    private String setNo;
    private String ieName;
    /** IC description: carries the RDSO drawing no. used for the CGRSP dimension sheet. */
    private String description;
    /** ITP header: date(s) of inspection and place of inspection from the IC. */
    private String inspectionDate;
    private String placeOfInspection;
    /** IC sealing / packing details entered during inspection (ITP packing observation). */
    private String sealingPattern;
}
