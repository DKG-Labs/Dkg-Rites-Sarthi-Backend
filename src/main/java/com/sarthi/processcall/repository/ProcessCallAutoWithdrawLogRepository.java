package com.sarthi.processcall.repository;

import com.sarthi.processcall.entity.ProcessCallAutoWithdrawLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

public interface ProcessCallAutoWithdrawLogRepository extends JpaRepository<ProcessCallAutoWithdrawLog, Long> {

    Page<ProcessCallAutoWithdrawLog> findByRunDateBetweenOrderByIdDesc(LocalDate from, LocalDate to, Pageable pageable);

    /** Claims today's run; returns 0 when another instance already ran (row exists). */
    @Modifying
    @Query(value = "INSERT IGNORE INTO process_call_auto_withdraw_run (run_date, started_at, status) "
            + "VALUES (:runDate, NOW(), 'RUNNING')", nativeQuery = true)
    int claimRun(@Param("runDate") LocalDate runDate);

    @Modifying
    @Query(value = "UPDATE process_call_auto_withdraw_run SET finished_at = NOW(), status = 'DONE', "
            + "withdrawn = :withdrawn, failed = :failed WHERE run_date = :runDate", nativeQuery = true)
    int finishRun(@Param("runDate") LocalDate runDate, @Param("withdrawn") int withdrawn, @Param("failed") int failed);
}
