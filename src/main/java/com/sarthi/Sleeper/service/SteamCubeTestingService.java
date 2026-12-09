package com.sarthi.Sleeper.service;

import com.sarthi.Sleeper.dto.SteamCubeTestingDtos.SteamCubeTestingRequestDto;
import com.sarthi.Sleeper.dto.SteamCubeTestingDtos.SteamCubeTestingResponseDto;
import com.sarthi.Sleeper.util.SleeperShiftKey;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public interface SteamCubeTestingService {

    SteamCubeTestingResponseDto create(SteamCubeTestingRequestDto dto);

    SteamCubeTestingResponseDto update(Long id, SteamCubeTestingRequestDto dto);

    SteamCubeTestingResponseDto getById(Long id);

    List<SteamCubeTestingResponseDto> getAll();

    void delete(Long id);

    public List<SteamCubeTestingResponseDto> getByDate(
            String plantId,
            String vendorCode,
            String shift,
            int createdBy,
            String date);

    // Process annexure: every IE's records of the plant in the date range, keyed by shift date and shift
    Map<SleeperShiftKey, List<SteamCubeTestingResponseDto>> getShiftAnnexureRecords(
            String plantId,
            String vendorCode,
            List<String> shifts,
            LocalDate fromDate,
            LocalDate toDate);
}
