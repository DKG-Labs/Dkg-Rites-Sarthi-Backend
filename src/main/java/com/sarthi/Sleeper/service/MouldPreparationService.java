package com.sarthi.Sleeper.service;

import com.sarthi.Sleeper.dto.MouldPreparationRequestDTO;
import com.sarthi.Sleeper.dto.MouldPreparationResponseDTO;
import com.sarthi.Sleeper.util.SleeperShiftKey;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public interface MouldPreparationService {

   public MouldPreparationResponseDTO create(
            MouldPreparationRequestDTO dto);

  public  MouldPreparationResponseDTO getById(Long id);

   public MouldPreparationResponseDTO update(
            Long id,
            MouldPreparationRequestDTO dto);

   public List<MouldPreparationResponseDTO> getAll();;

  public void delete(Long id);

    public List<MouldPreparationResponseDTO> getRecordsByDate(
            String plantId,
            String vendorCode,
            String shift,
            int createdBy, String date);

    // Process annexure: every IE's records of the plant in the date range, keyed by shift date and shift
    Map<SleeperShiftKey, List<MouldPreparationResponseDTO>> getShiftAnnexureRecords(
            String plantId,
            String vendorCode,
            List<String> shifts,
            LocalDate fromDate,
            LocalDate toDate);


}
