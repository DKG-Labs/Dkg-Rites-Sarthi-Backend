package com.sarthi.Sleeper.dto;

import com.sarthi.Sleeper.dto.FinalInspectionDtos.SleeperDto;
import lombok.Data;

import java.util.List;
@Data
public class BatchInspectionResponseDto {

    private Long batchId;
    private String batchNumber;
    private String castDate;

    private Long totalSleepers;
    private Long goodCount;
    private Long badCount;

    private List<SleeperDto> goodSleepers;
    private List<BadSleeperDto> badSleepers;
    private String plantId;

    /** Whole lot rejected after a failed test: every sleeper is in badSleepers, none can be offered as good */
    private Boolean lotRejected;
    private String lotRejectionReason;
}
