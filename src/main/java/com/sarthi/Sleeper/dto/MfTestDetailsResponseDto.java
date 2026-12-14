package com.sarthi.Sleeper.dto;


import lombok.Data;

import java.time.LocalDate;

@Data
public class MfTestDetailsResponseDto {

    private Long id;

    private Long modulusOfFailureId;

    private LocalDate testingDate;

    private Double strength;
    private Double loadKn;

    private Double finalStrength;

    private Double rs1;

    private Double rs2;

    private String result;

    private String remarks;

    private String shift;
    private String vendorCode;
    private String plantId;

    private Long createdBy;

    private String batchNo;

    private LocalDate castingDate;
    private String sampleIdentification;

    private String concreteGrade;

    /** Drawing No. and production_declaration.id of the sample tested (from its modulus_of_failure record) */
    private String sleeperType;
    private Long declarationId;

    /** Declaration details of the sample tested (from its modulus_of_failure record) */
    private String plantType;
    private String mrResult;
    private String sampleType;

}