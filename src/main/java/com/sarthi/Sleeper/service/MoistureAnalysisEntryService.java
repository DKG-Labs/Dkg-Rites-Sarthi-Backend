package com.sarthi.Sleeper.service;


import com.sarthi.Sleeper.dto.MoistureAnalysisListDTO;
import com.sarthi.Sleeper.dto.MoistureAnalysisRequestDTO;
import com.sarthi.Sleeper.dto.MoistureAnalysisResponseDTO;
import com.sarthi.Sleeper.dto.PlantProfile.PlantProfileResponseDto;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public interface MoistureAnalysisEntryService {

  public MoistureAnalysisResponseDTO create(MoistureAnalysisRequestDTO dto);

   public List<MoistureAnalysisResponseDTO> getAll();

    public MoistureAnalysisResponseDTO getById(Long id);

   public MoistureAnalysisResponseDTO update(Long id, MoistureAnalysisRequestDTO dto);

    void delete(Long id);

    public List<MoistureAnalysisListDTO> getLastFiveMoistureRecords();

    public List<com.sarthi.Sleeper.dto.MoistureAnalysisLiteDTO> getAllLite(String plantId, Integer days);

    public com.sarthi.Sleeper.dto.PagedResponse<com.sarthi.Sleeper.dto.MoistureAnalysisLiteDTO> getPage(
            String plantId, Integer days, Integer page, Integer size);

    // Process annexure: entries of the plant per (entry date, shift) for the requested shifts and dates
    java.util.Map<com.sarthi.Sleeper.util.SleeperShiftKey, List<MoistureAnalysisResponseDTO>> getShiftAnnexureRecords(
            String plantId,
            List<String> shifts,
            java.time.LocalDate fromDate,
            java.time.LocalDate toDate);
}
