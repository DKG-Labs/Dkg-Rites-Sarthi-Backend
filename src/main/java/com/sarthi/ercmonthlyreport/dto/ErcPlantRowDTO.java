package com.sarthi.ercmonthlyreport.dto;

import lombok.Data;

/** One unit (place of inspection) in the ERC monthly plant-wise table (process inspection, Nos.). */
@Data
public class ErcPlantRowDTO {
    private String poiCode;
    private String manufacturer;
    private String rio;

    /** Cumulative for the FY, 1 April -> end of the month */
    private double fyInspected;
    private double fyAccepted;
    private double fyRejected;

    /** Process ICs issued in the month */
    private double processInspected;
    private double processAccepted;
    private double processRejectedQty;

    /** Live (current FY up to today): tempering accepted − process IC accepted */
    private double qtyUnderProcess;
}
