package com.sarthi.installment.service.impl;

import com.sarthi.installment.dto.InstallmentNumbers;
import com.sarthi.installment.repository.InstallmentQueryRepository;
import com.sarthi.installment.service.InstallmentNumberService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.sarthi.installment.dto.InstallmentNumbers.NOT_APPLICABLE;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InstallmentNumberServiceImpl implements InstallmentNumberService {

    private final InstallmentQueryRepository repository;

    @Override
    public InstallmentNumbers forErcCall(String callNo) {
        return callNo == null || callNo.isBlank() ? null
                : number(callNo.trim(), safe(() -> repository.findErcCallsOfSamePoAndStage(callNo.trim()), callNo));
    }

    @Override
    public InstallmentNumbers forRailPadCall(String callNo) {
        return callNo == null || callNo.isBlank() ? null
                : number(callNo.trim(), safe(() -> repository.findRailPadCallsOfSamePoAndStage(callNo.trim()), callNo));
    }

    /**
     * Walks the PO + stage calls in raise order. Withdrawn: no number. Offered: count of non-withdrawn calls so far.
     * Passed: only when the call has accepted qty and is not cancelled – count of such calls so far.
     */
    private static InstallmentNumbers number(String callNo, List<Object[]> calls) {
        int offered = 0;
        int passed = 0;
        for (Object[] row : calls) {
            String statuses = row[1] == null ? "" : row[1].toString();
            boolean withdrawn = statuses.contains("WITHDRAW");
            boolean isPassed = !withdrawn && !statuses.contains("CANCEL") && accepted(row[2]);
            if (!withdrawn) offered++;
            if (isPassed) passed++;
            if (callNo.equalsIgnoreCase(String.valueOf(row[0]).trim())) {
                return new InstallmentNumbers(
                        withdrawn ? NOT_APPLICABLE : String.valueOf(offered),
                        isPassed ? String.valueOf(passed) : NOT_APPLICABLE);
            }
        }
        return null;
    }

    private static boolean accepted(Object qty) {
        return qty instanceof Number n && n.doubleValue() > 0;
    }

    private static List<Object[]> safe(java.util.function.Supplier<List<Object[]>> query, String callNo) {
        try {
            List<Object[]> rows = query.get();
            return rows == null ? List.of() : rows;
        } catch (Exception e) {
            log.warn("Installment numbers not available for {}: {}", callNo, e.getMessage());
            return List.of();
        }
    }
}
