package com.sarthi.Sms.repository.ndt;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.sarthi.Sms.entity.ndt.NdtShiftSummaryEntity;
@Repository
public interface NdtShiftSummaryRepository extends JpaRepository<NdtShiftSummaryEntity, String> {

    // Custom query method to find shift summary by dutyId
    Optional<NdtShiftSummaryEntity> findByDutyId(String dutyId);

    @Query(value = """
        SELECT
            ndt_d.date,
            ndt_d.ndt,
            ndt_d.rail_grade,
            ndt_d.rail_section,
            ndt_s.total_rails_inspected,
            ndt_s.total_ut_marked_rails,
            ndt_s.total_ut_suspected_rails,
            ndt_s.total_recycled_rails,
            ndt_s.total_ut_rejected_rails,
            ndt_s.ect_suspected_rails,
            ndt_s.body_straightness_result_a,
            ndt_s.body_straightness_result_a_1,
            ndt_s.body_straightness_result_marked,
            ndt_s.total_profile_marked,
            ndt_s.rail_length
        FROM
            ndt_duty ndt_d
        JOIN
            ndt_shift_summary ndt_s ON ndt_d.duty_id = ndt_s.duty_id
        WHERE
            ndt_d.date BETWEEN :startDate AND :endDate
        ORDER BY
            ndt_d.duty_id
    """, nativeQuery = true)
    List<Object[]> getNdtReport(@Param("startDate") LocalDate startDate,
                        @Param("endDate") LocalDate endDate);

    /** NDT report rows per shift: date, shift, ndt, grade, section, rail length and the shift summary counts. */
    @Query(value = """
        SELECT d.date, d.shift, d.ndt, d.rail_grade, d.rail_section, s.rail_length,
               s.total_rails_inspected, s.total_ut_suspected_rails, s.total_recycled_rails,
               s.total_ut_rejected_rails, s.ect_suspected_rails, s.body_straightness_result_a,
               s.body_straightness_result_a_1, s.body_straightness_result_marked, s.total_profile_marked,
               d.organisation,
               TRIM(um.username) AS ie_name
        FROM ndt_duty d
        JOIN ndt_shift_summary s ON s.duty_id = d.duty_id
        LEFT JOIN user_master um ON um.userid = d.user_id
        WHERE d.date BETWEEN :startDate AND :endDate
        ORDER BY d.date, d.shift, d.ndt
    """, nativeQuery = true)
    List<Object[]> findNdtReportRows(@Param("startDate") LocalDate startDate,
                                     @Param("endDate") LocalDate endDate);

    /**
     * USFD on-line report (short rails): NDT station SR of a shift (optional manufacturer).
     * Columns: 0 "section / length m" list, 1 rails through on-line machine, 2 suspected, 3 recycled, 4 declared rejected, 5 IE names.
     */
    @Query(value = """
        SELECT GROUP_CONCAT(DISTINCT CONCAT(d.rail_section, COALESCE(CONCAT(' / ', s.rail_length, ' m'), '')) SEPARATOR ', '),
               SUM(s.total_rails_inspected), SUM(s.total_ut_suspected_rails), SUM(s.total_recycled_rails), SUM(s.total_ut_rejected_rails),
               GROUP_CONCAT(DISTINCT TRIM(um.username) SEPARATOR ', ')
        FROM ndt_duty d
        JOIN ndt_shift_summary s ON s.duty_id = d.duty_id
        LEFT JOIN user_master um ON um.userid = d.user_id
        WHERE d.date = :date AND d.shift = :shift AND d.ndt = 'SR'
          AND (:organisation IS NULL OR d.organisation = :organisation)
    """, nativeQuery = true)
    List<Object[]> findShortRailUsfdOnline(@Param("date") LocalDate date,
                                           @Param("shift") String shift,
                                           @Param("organisation") String organisation);

}
