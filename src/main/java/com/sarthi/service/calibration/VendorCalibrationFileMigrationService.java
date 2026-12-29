package com.sarthi.service.calibration;

import com.sarthi.entity.VendorCalibrationDetail;
import com.sarthi.entity.VendorCalibrationHeader;
import com.sarthi.repository.VendorCalibrationDetailRepository;
import com.sarthi.repository.VendorCalibrationHeaderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongConsumer;
import java.util.function.Supplier;

/**
 * One-time move of ERC / Sleeper calibration files still stored inline (base64 in vendor_calibration_header /
 * _details) to Azure Blob. Runs in the background in batches, one row per transaction; a failed row is logged and
 * skipped. Safe to run again: blobs are named by content hash and only inline rows are picked up.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VendorCalibrationFileMigrationService {

    private static final int BATCH = 20;

    private final VendorCalibrationHeaderRepository headerRepository;
    private final VendorCalibrationDetailRepository detailRepository;
    private final VendorCalibrationFileStore fileStore;
    private final TransactionTemplate transactionTemplate;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile Status status = new Status("IDLE", 0, 0, 0, null, null, null);

    /** Progress of the last / current run. */
    public record Status(String state, int headersMoved, int itemsMoved, int failed,
                         LocalDateTime startedAt, LocalDateTime finishedAt, String lastError) {}

    public Status status() {
        return status;
    }

    /** True when a run was started; false when one is already running (on this server). */
    public boolean tryStart(String startedBy) {
        if (!running.compareAndSet(false, true)) return false;
        status = new Status("RUNNING", 0, 0, 0, LocalDateTime.now(), null, null);
        log.info("Calibration file move to Azure Blob started by user {}", startedBy);
        return true;
    }

    @Async
    public void run() {
        try {
            int headers = moveAll(() -> headerRepository.findIdsWithInlineFile(PageRequest.of(0, BATCH)), this::moveHeader);
            int items = moveAll(() -> detailRepository.findIdsWithInlineFile(PageRequest.of(0, BATCH)), this::moveItem);
            status = new Status("DONE", headers, items, status.failed(), status.startedAt(), LocalDateTime.now(), status.lastError());
            log.info("Calibration file move finished: {} headers, {} items, {} failed", headers, items, status.failed());
        } catch (RuntimeException e) {
            status = new Status("FAILED", status.headersMoved(), status.itemsMoved(), status.failed(), status.startedAt(), LocalDateTime.now(), e.getMessage());
            log.error("Calibration file move stopped", e);
        } finally {
            running.set(false);
        }
    }

    /** Moves batches until no inline rows are left; rows that fail are remembered so they are not retried forever. */
    private int moveAll(Supplier<List<Long>> nextBatch, LongConsumer move) {
        Set<Long> failed = new HashSet<>();
        int moved = 0;
        while (true) {
            List<Long> ids = nextBatch.get().stream().filter(id -> !failed.contains(id)).toList();
            if (ids.isEmpty()) return moved;
            for (Long id : ids) {
                try {
                    transactionTemplate.executeWithoutResult(t -> move.accept(id));
                    moved++;
                } catch (RuntimeException e) {
                    failed.add(id);
                    status = new Status("RUNNING", status.headersMoved(), status.itemsMoved(), status.failed() + 1, status.startedAt(), null, "Row " + id + ": " + e.getMessage());
                    log.warn("Calibration file of row {} could not be moved: {}", id, e.getMessage());
                }
            }
        }
    }

    private void moveHeader(long id) {
        VendorCalibrationHeader h = headerRepository.findById(id).orElseThrow();
        h.setCertificateFilePath(fileStore.store(h.getVendorCode(), h.getCertificateFilePath(), "combined"));
        headerRepository.save(h);
        status = new Status("RUNNING", status.headersMoved() + 1, status.itemsMoved(), status.failed(), status.startedAt(), null, status.lastError());
    }

    private void moveItem(long id) {
        VendorCalibrationDetail d = detailRepository.findById(id).orElseThrow();
        d.setItemCertificateFile(fileStore.store(d.getVendorCalibrationHeader().getVendorCode(), d.getItemCertificateFile(), "items"));
        detailRepository.save(d);
        status = new Status("RUNNING", status.headersMoved(), status.itemsMoved() + 1, status.failed(), status.startedAt(), null, status.lastError());
    }
}
