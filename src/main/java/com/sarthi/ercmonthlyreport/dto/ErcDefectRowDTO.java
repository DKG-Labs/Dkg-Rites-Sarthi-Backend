package com.sarthi.ercmonthlyreport.dto;

import lombok.Data;

/** One firm in the ERC monthly firm-wise defect-wise rejection table (process inspection, Nos.). */
@Data
public class ErcDefectRowDTO {
    private String vendorCode;
    private String manufacturer;
    private String rio;
    private long inspected;
    private long accepted;
    private long rejected;
    private double rejectionPct;

    private long rodDia;
    private long cutBarLength;
    private long shearedEdges;
    private long surfaceDefects;
    private long turningLength;
    private long turningDiameter;
    private long mpi;
    private long dimension;
    private long forgingEmbossing;
    private long marking;
    private long hardness;
    /** Rejected minus all classified defects above (temperature / duration, toe load, weight, paint, coating ...). */
    private long others;
}
