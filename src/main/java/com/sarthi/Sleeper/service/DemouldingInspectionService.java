package com.sarthi.Sleeper.service;


import com.sarthi.Sleeper.dto.DemouldingInspectionRequestDTO;
import com.sarthi.Sleeper.dto.DemouldingInspectionResponseDTO;
import com.sarthi.Sleeper.util.SleeperShiftKey;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public interface DemouldingInspectionService {


   public DemouldingInspectionResponseDTO create(
            DemouldingInspectionRequestDTO dto);

   public DemouldingInspectionResponseDTO update(
            Long id,
            DemouldingInspectionRequestDTO dto);

   public DemouldingInspectionResponseDTO getById(Long id);

   public List<DemouldingInspectionResponseDTO> getAll();

   public void delete(Long id);


   public List<DemouldingInspectionResponseDTO> getTodayRecords(
           String plantId,
           String vendorCode,
           String shift,
           String createdBy, String date);

   public List<DemouldingInspectionResponseDTO> getByBatchNo(String batchNo);

    // Process annexure: every IE's records of the plant in the date range, keyed by shift date and shift
    Map<SleeperShiftKey, List<DemouldingInspectionResponseDTO>> getShiftAnnexureRecords(
            String plantId,
            String vendorCode,
            List<String> shifts,
            LocalDate fromDate,
            LocalDate toDate);
}
