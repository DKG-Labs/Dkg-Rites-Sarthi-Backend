package com.sarthi.Sleeper.dto.ShiftAnnexureDtos;

import com.sarthi.Sleeper.dto.BatchWeighmentDtos.BatchWeighmentResponseDto;
import com.sarthi.Sleeper.dto.CompactionDtos.CompactionResponseDto;
import com.sarthi.Sleeper.dto.DemouldingInspectionResponseDTO;
import com.sarthi.Sleeper.dto.HtsWirePlacementResponseDTO;
import com.sarthi.Sleeper.dto.MoistureAnalysisResponseDTO;
import com.sarthi.Sleeper.dto.MouldPreparationResponseDTO;
import com.sarthi.Sleeper.dto.SteamCubeDtos.SteamCubeSampleDeclarationResponseDto;
import com.sarthi.Sleeper.dto.SteamCubeTestingDtos.SteamCubeTestingResponseDto;
import com.sarthi.Sleeper.dto.SteamCuring.SteamCuringResponseDto;
import com.sarthi.Sleeper.dto.WireTensioningDtos.WireTensioningResponseDto;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * One process-annexure sheet: every IE's records of one shift, per process stage.
 * A stage with no records in the shift keeps its empty list, so the sheet always has all stages.
 */
@Data
public class SleeperShiftAnnexureSheetDto {

    /** Date the shift started (dd/MM/yyyy); shift C entries after midnight belong to this date. */
    private String shiftDate;
    private String shift;

    private List<MoistureAnalysisResponseDTO> moistureAnalysis = new ArrayList<>();
    private List<BatchWeighmentResponseDto> batchWeighment = new ArrayList<>();
    private List<MouldPreparationResponseDTO> mouldPreparation = new ArrayList<>();
    private List<HtsWirePlacementResponseDTO> htsWire = new ArrayList<>();
    private List<WireTensioningResponseDto> wireTensioning = new ArrayList<>();
    private List<CompactionResponseDto> compaction = new ArrayList<>();
    private List<SteamCuringResponseDto> steamCuring = new ArrayList<>();
    private List<SteamCubeSampleDeclarationResponseDto> steamCube = new ArrayList<>();
    private List<SteamCubeTestingResponseDto> steamCubeTesting = new ArrayList<>();
    private List<DemouldingInspectionResponseDTO> demoulding = new ArrayList<>();
}
