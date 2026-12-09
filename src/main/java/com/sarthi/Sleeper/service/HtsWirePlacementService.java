package com.sarthi.Sleeper.service;


import com.sarthi.Sleeper.dto.HtsWirePlacementRequestDTO;
import com.sarthi.Sleeper.dto.HtsWirePlacementResponseDTO;
import com.sarthi.Sleeper.util.SleeperShiftKey;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public interface HtsWirePlacementService {


   public HtsWirePlacementResponseDTO create(HtsWirePlacementRequestDTO dto);

   public HtsWirePlacementResponseDTO getById(Long id);

   public List<HtsWirePlacementResponseDTO> getAll();

   public HtsWirePlacementResponseDTO update(Long id, HtsWirePlacementRequestDTO dto);

    void delete(Long id);

    public List<HtsWirePlacementResponseDTO> getRecordsByDate(
            String plantId,
            String vendorCode,
            String shift,
            int createdBy,
            String date);

    // Process annexure: every IE's records of the plant in the date range, keyed by shift date and shift
    Map<SleeperShiftKey, List<HtsWirePlacementResponseDTO>> getShiftAnnexureRecords(
            String plantId,
            String vendorCode,
            List<String> shifts,
            LocalDate fromDate,
            LocalDate toDate);
}
