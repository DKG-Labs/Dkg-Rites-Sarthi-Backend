package com.sarthi.Sleeper.service;

import com.sarthi.Sleeper.dto.WireTensioningDtos.WireTensioningRequestDto;
import com.sarthi.Sleeper.dto.WireTensioningDtos.WireTensioningResponseDto;
import com.sarthi.Sleeper.util.SleeperShiftKey;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
@Service
public interface wireTensioningService {

    WireTensioningResponseDto create(WireTensioningRequestDto dto);

    WireTensioningResponseDto update(Long id, WireTensioningRequestDto dto);

    WireTensioningResponseDto getById(Long id);

    List<WireTensioningResponseDto> getAll();

    void delete(Long id);

    public List<WireTensioningResponseDto> getRecordsByDate(
            String plantId,
            String vendorCode,
            String shift,
            int createdBy,
            String date);

    // Process annexure: every IE's records of the plant in the date range, keyed by shift date and shift
    Map<SleeperShiftKey, List<WireTensioningResponseDto>> getShiftAnnexureRecords(
            String plantId,
            String vendorCode,
            List<String> shifts,
            LocalDate fromDate,
            LocalDate toDate);
}
