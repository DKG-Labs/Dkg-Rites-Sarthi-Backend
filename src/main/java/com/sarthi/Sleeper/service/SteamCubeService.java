package com.sarthi.Sleeper.service;

import com.sarthi.Sleeper.dto.SteamCubeDtos.SteamCubeSampleDeclarationRequestDto;
import com.sarthi.Sleeper.dto.SteamCubeDtos.SteamCubeSampleDeclarationResponseDto;
import com.sarthi.Sleeper.util.SleeperShiftKey;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public interface SteamCubeService {

  public SteamCubeSampleDeclarationResponseDto create(
            SteamCubeSampleDeclarationRequestDto dto);

    public SteamCubeSampleDeclarationResponseDto update(
            Long id,
            SteamCubeSampleDeclarationRequestDto dto);

   public SteamCubeSampleDeclarationResponseDto getById(Long id);

   public List<SteamCubeSampleDeclarationResponseDto> getAll();

    void delete(Long id);

    public List<SteamCubeSampleDeclarationResponseDto> getRecordsByDate(
            String plantId,
            String vendorCode,
            String shift,
            int createdBy,
            String date);

    // Process annexure: every IE's records of the plant in the date range, keyed by shift date and shift
    Map<SleeperShiftKey, List<SteamCubeSampleDeclarationResponseDto>> getShiftAnnexureRecords(
            String plantId,
            String vendorCode,
            List<String> shifts,
            LocalDate fromDate,
            LocalDate toDate);
}
