package com.sarthi.Sleeper.service;

import com.sarthi.Sleeper.dto.BatchIdNumberDto;
import com.sarthi.Sleeper.dto.BatchWeighmentDtos.BatchWeighmentRequestDto;
import com.sarthi.Sleeper.dto.BatchWeighmentDtos.BatchWeighmentResponseDto;
import com.sarthi.Sleeper.util.SleeperShiftKey;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public interface BatchWeighmentService {

    BatchWeighmentResponseDto create(BatchWeighmentRequestDto dto);

    BatchWeighmentResponseDto update(Long id, BatchWeighmentRequestDto dto);

    BatchWeighmentResponseDto getById(Long id);

    List<BatchWeighmentResponseDto> getAll();

    void delete(Long id);

    public List<BatchWeighmentResponseDto> getRecordsByDate(
            String plantId,
            String vendorCode,
            String shift,
            int createdBy,
            String date);

    public List<BatchIdNumberDto> getBatchIdsAndNumbers(LocalDate entryDate, String location);

    // Process annexure: every IE's records of the plant in the date range, keyed by shift date and shift
    Map<SleeperShiftKey, List<BatchWeighmentResponseDto>> getShiftAnnexureRecords(
            String plantId,
            String vendorCode,
            List<String> shifts,
            LocalDate fromDate,
            LocalDate toDate);
}
