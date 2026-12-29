package com.sarthi.itpobservation.service.impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import com.sarthi.itpobservation.dto.ItpObservationDto;
import com.sarthi.itpobservation.dto.ItpObservationSaveRequest;
import com.sarthi.itpobservation.entity.ItpObservationHistory;
import com.sarthi.itpobservation.entity.ItpObservationOverride;
import com.sarthi.itpobservation.repository.ItpObservationHistoryRepository;
import com.sarthi.itpobservation.repository.ItpObservationOverrideRepository;
import com.sarthi.itpobservation.service.ItpObservationService;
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
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class ItpObservationServiceImpl implements ItpObservationService {

    /** Raw material, process and final ITPs are stored separately by stage. */
    private static final Set<String> STAGES = Set.of("ER", "EP", "EF");
    private static final int MAX_TEXT = 4000;
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final ItpObservationOverrideRepository overrideRepository;
    private final ItpObservationHistoryRepository historyRepository;
    private final InspectingEngineerGuard ieGuard;

    @Override
    @Transactional(readOnly = true)
    public List<ItpObservationDto> getByCallNo(String callNo, String stage) {
        return overrideRepository.findByCallNoAndStage(requireCall(callNo), requireStage(stage)).stream()
                .map(this::toDto).toList();
    }

    @Override
    @Transactional
    public List<ItpObservationDto> save(String callNo, ItpObservationSaveRequest request) {
        String call = requireCall(callNo);
        String stage = requireStage(request == null ? null : request.getStage());
        String user = ieGuard.requireIe("edit ITP observations");
        List<ItpObservationDto> rows = request.getObservations() == null ? List.of() : request.getObservations();
        List<ItpObservationDto> saved = new ArrayList<>();
        for (ItpObservationDto row : rows) {
            String rowKey = requireRowKey(row.getRowKey());
            String text = row.getObservation() == null ? "" : row.getObservation().trim();
            if (text.length() > MAX_TEXT) throw invalid("Observation is too long (max " + MAX_TEXT + " characters)");
            if (text.isEmpty()) {
                resetRow(call, stage, rowKey, user);
            } else {
                saved.add(toDto(upsert(call, stage, rowKey, text, user)));
            }
        }
        log.info("ITP observations saved by {} for call {} stage {}: {} row(s)", user, call, stage, rows.size());
        return saved;
    }

    @Override
    @Transactional
    public void reset(String callNo, String stage, String rowKey) {
        String user = ieGuard.requireIe("edit ITP observations");
        resetRow(requireCall(callNo), requireStage(stage), requireRowKey(rowKey), user);
    }

    private ItpObservationOverride upsert(String call, String stage, String rowKey, String text, String user) {
        ItpObservationOverride row = overrideRepository.findByCallNoAndStageAndRowKey(call, stage, rowKey)
                .orElseGet(() -> ItpObservationOverride.builder().callNo(call).stage(stage).rowKey(rowKey).build());
        if (Objects.equals(row.getObservation(), text)) return row;
        audit(call, stage, rowKey, ItpObservationHistory.EDIT, row.getObservation(), text, user);
        row.setObservation(text);
        row.setUpdatedBy(user);
        row.setUpdatedAt(LocalDateTime.now(IST));
        return overrideRepository.save(row);
    }

    private void resetRow(String call, String stage, String rowKey, String user) {
        overrideRepository.findByCallNoAndStageAndRowKey(call, stage, rowKey).ifPresent(row -> {
            audit(call, stage, rowKey, ItpObservationHistory.RESET, row.getObservation(), null, user);
            overrideRepository.delete(row);
        });
    }

    private void audit(String call, String stage, String rowKey, String action, String oldText, String newText, String user) {
        historyRepository.save(ItpObservationHistory.builder().callNo(call).stage(stage).rowKey(rowKey).action(action)
                .oldText(oldText).newText(newText).changedBy(user).changedAt(LocalDateTime.now(IST)).build());
    }

    private ItpObservationDto toDto(ItpObservationOverride row) {
        return new ItpObservationDto(row.getRowKey(), row.getObservation(), row.getUpdatedBy(),
                row.getUpdatedAt() == null ? null : row.getUpdatedAt().format(SHOWN));
    }

    private static String requireCall(String callNo) {
        if (callNo == null || callNo.isBlank()) throw invalid("Call number is required");
        return callNo.trim();
    }

    private static String requireStage(String stage) {
        String s = stage == null ? "" : stage.trim().toUpperCase();
        if (!STAGES.contains(s)) throw invalid("Stage must be ER (raw material) or EF (final)");
        return s;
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
