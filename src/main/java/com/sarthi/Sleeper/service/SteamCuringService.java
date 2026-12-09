package com.sarthi.Sleeper.service;

import com.sarthi.Sleeper.dto.SteamCuring.SteamCuringRequestDto;
import com.sarthi.Sleeper.dto.SteamCuring.SteamCuringResponseDto;
import com.sarthi.Sleeper.util.SleeperShiftKey;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public interface SteamCuringService {


   public SteamCuringResponseDto create(SteamCuringRequestDto dto);

   public SteamCuringResponseDto update(Long id, SteamCuringRequestDto dto);

   public SteamCuringResponseDto getById(Long id);

   public List<SteamCuringResponseDto> getAll();

   public void delete(Long id);

   public List<SteamCuringResponseDto> getRecordsByDate(
           String plantId,
           String vendorCode,
           String shift,
           int createdBy,
           String date);

    // Process annexure: every IE's records of the plant in the date range, keyed by shift date and shift
    Map<SleeperShiftKey, List<SteamCuringResponseDto>> getShiftAnnexureRecords(
            String plantId,
            String vendorCode,
            List<String> shifts,
            LocalDate fromDate,
            LocalDate toDate);
}
