package com.sarthi.ercmonthlyreport.repository;

import com.sarthi.ercmonthlyreport.entity.MonthlyReportUpload;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MonthlyReportUploadRepository extends JpaRepository<MonthlyReportUpload, Long> {

    /** All versions of the month, newest first (history, deleted included). */
    List<MonthlyReportUpload> findByProductAndReportYearAndReportMonthOrderByVersionNoDesc(
            String product, Integer reportYear, Integer reportMonth);

    /** Same rows, locked – serialises parallel uploads / deletes of one month. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u FROM MonthlyReportUpload u
        WHERE u.product = :product AND u.reportYear = :year AND u.reportMonth = :month
        ORDER BY u.versionNo DESC
    """)
    List<MonthlyReportUpload> lockMonth(@Param("product") String product, @Param("year") Integer year,
                                        @Param("month") Integer month);

    /** Months of the year that have an active (not deleted) upload. */
    @Query("""
        SELECT DISTINCT u.reportMonth FROM MonthlyReportUpload u
        WHERE u.product = :product AND u.reportYear = :year AND u.active = true AND u.deleted = false
    """)
    List<Integer> uploadedMonths(@Param("product") String product, @Param("year") Integer year);

    Optional<MonthlyReportUpload> findByIdAndProduct(Long id, String product);
}
