package com.sarthi.Sleeper.service;

import com.sarthi.Sleeper.dto.CompactionDtos.CompactionRequestDto;
import com.sarthi.Sleeper.dto.CompactionDtos.CompactionResponseDto;
import com.sarthi.Sleeper.util.SleeperShiftKey;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public interface CompactionService {

   public CompactionResponseDto create(CompactionRequestDto dto);

   public CompactionResponseDto update(Long id, CompactionRequestDto dto);

   public CompactionResponseDto getById(Long id);

   public List<CompactionResponseDto> getAll();

   public void delete(Long id);

   public List<CompactionResponseDto> getRecordsByDate(
           String plantId,
           String vendorCode,
           String shift,
           int createdBy,
           String date);

    // Process annexure: every IE's records of the plant in the date range, keyed by shift date and shift
    Map<SleeperShiftKey, List<CompactionResponseDto>> getShiftAnnexureRecords(
            String plantId,
            String vendorCode,
            List<String> shifts,
            LocalDate fromDate,
            LocalDate toDate);

}
