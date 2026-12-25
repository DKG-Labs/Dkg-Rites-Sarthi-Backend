package com.sarthi.SRailPad.itpobservation.service.Impl;

import com.sarthi.SRailPad.itpobservation.dto.RailItpObservationDto;
import com.sarthi.SRailPad.itpobservation.entity.RailItpObservationHistory;
import com.sarthi.SRailPad.itpobservation.entity.RailItpObservationOverride;
import com.sarthi.SRailPad.itpobservation.repository.RailItpObservationHistoryRepository;
import com.sarthi.SRailPad.itpobservation.repository.RailItpObservationOverrideRepository;
import com.sarthi.SRailPad.itpobservation.service.RailItpObservationService;
import com.sarthi.constant.AppConstant;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import com.sarthi.util.InspectingEngineerGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class RailItpObservationServiceImpl implements RailItpObservationService {

    private static final int MAX_TEXT = 4000;
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final RailItpObservationOverrideRepository overrideRepository;
    private final RailItpObservationHistoryRepository historyRepository;
    private final InspectingEngineerGuard ieGuard;

    @Override
    @Transactional(readOnly = true)
    public List<RailItpObservationDto> getByCallNo(String callNo) {
        return overrideRepository.findByCallNo(requireCall(callNo)).stream().map(this::toDto).toList();
    }

    @Override
    @Transactional
    public List<RailItpObservationDto> save(String callNo, List<RailItpObservationDto> observations) {
        String call = requireCall(callNo);
        String user = ieGuard.requireIe("edit ITP observations");
        List<RailItpObservationDto> saved = new ArrayList<>();
        for (RailItpObservationDto row : observations == null ? List.<RailItpObservationDto>of() : observations) {
            String rowKey = requireRowKey(row.getRowKey());
            String text = row.getObservation() == null ? "" : row.getObservation().trim();
            if (text.length() > MAX_TEXT) throw invalid("Observation is too long (max " + MAX_TEXT + " characters)");
            if (text.isEmpty()) resetRow(call, rowKey, user);
            else saved.add(toDto(upsert(call, rowKey, text, user)));
        }
        log.info("Rail Pad ITP observations saved by {} for call {}", user, call);
        return saved;
    }

    private RailItpObservationOverride upsert(String call, String rowKey, String text, String user) {
        RailItpObservationOverride row = overrideRepository.findByCallNoAndRowKey(call, rowKey)
                .orElseGet(() -> RailItpObservationOverride.builder().callNo(call).rowKey(rowKey).build());
        if (Objects.equals(row.getObservation(), text)) return row;
        audit(call, rowKey, RailItpObservationHistory.EDIT, row.getObservation(), text, user);
        row.setObservation(text);
        row.setUpdatedBy(user);
        row.setUpdatedAt(LocalDateTime.now(IST));
        return overrideRepository.save(row);
    }

    private void resetRow(String call, String rowKey, String user) {
        overrideRepository.findByCallNoAndRowKey(call, rowKey).ifPresent(row -> {
            audit(call, rowKey, RailItpObservationHistory.RESET, row.getObservation(), null, user);
            overrideRepository.delete(row);
        });
    }

    private void audit(String call, String rowKey, String action, String oldText, String newText, String user) {
        historyRepository.save(RailItpObservationHistory.builder().callNo(call).rowKey(rowKey).action(action)
                .oldText(oldText).newText(newText).changedBy(user).changedAt(LocalDateTime.now(IST)).build());
    }

    private RailItpObservationDto toDto(RailItpObservationOverride row) {
        return new RailItpObservationDto(row.getRowKey(), row.getObservation(), row.getUpdatedBy(),
                row.getUpdatedAt() == null ? null : row.getUpdatedAt().format(SHOWN));
    }

    private static String requireCall(String callNo) {
        if (callNo == null || callNo.isBlank()) throw invalid("Call number is required");
        return callNo.trim();
    }

    private static String requireRowKey(String rowKey) {
        if (rowKey == null || rowKey.isBlank() || rowKey.length() > 60) throw invalid("Invalid ITP row");
        return rowKey.trim();
    }

    private static InvalidInputException invalid(String message) {
        return new InvalidInputException(new ErrorDetails(AppConstant.INVALID_INPUT, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION, message));
    }
}
