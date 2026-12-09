package com.sarthi.Sms.repository.welding;

import com.sarthi.Sms.entity.welding.WeldingTestSampleEntity;
import com.sarthi.Sms.entity.welding.WeldingTestSampleKey;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface WeldingTestSampleRepository extends JpaRepository<WeldingTestSampleEntity, WeldingTestSampleKey> {

    @Query(value = """
                SELECT
                    wts.test_type AS testType,
                    wts.joint_number AS jointNo,
                    DATE_FORMAT(wid.date, '%d/%m/%Y') AS date,
                    wid.shift AS shift,
                    wts.plant AS machineNo
                FROM welding_test_sample wts
               LEFT JOIN welding_hardness wh
                 ON wts.test_type = wh.test_type AND wts.joint_number = wh.joint_number
                LEFT JOIN welding_micro wm
                    ON wts.test_type = wm.test_type AND wts.joint_number = wm.joint_number
                LEFT JOIN welding_macro wma
                    ON wts.test_type = wma.test_type AND wts.joint_number = wma.joint_number
                LEFT JOIN welding_tlt wt
                    ON wts.test_type = wt.test_type AND wts.joint_number = wt.joint_number
                JOIN welding_inspection_duty wid
                    ON wts.duty_id = wid.duty_id
                WHERE
                wh.test_type IS NULL
                    AND wm.test_type IS NULL
                    AND wma.test_type IS NULL
                    AND wt.test_type IS NULL
            """, nativeQuery = true)
    List<Object[]> findMissingRecords();

    @Query(value = """
                SELECT t.joint_number, COUNT(t.joint_number) AS row_count, d.date, d.shift, t.test_type
                FROM welding_tlt t
                JOIN welding_inspection_duty d ON t.duty_id = d.duty_id
                WHERE t.created_at = (
                    SELECT MAX(created_at)
                    FROM welding_tlt
                )
                GROUP BY t.joint_number, d.date, d.shift, t.test_type

                UNION ALL

                SELECT h.joint_number, COUNT(*) AS row_count, d.date, d.shift, h.test_type
                FROM welding_hardness h
                JOIN welding_inspection_duty d ON h.duty_id = d.duty_id
                WHERE h.created_at = (
                    SELECT MAX(created_at)
                    FROM welding_hardness
                )
                GROUP BY h.joint_number, d.date, d.shift, h.test_type

                UNION ALL

                SELECT m.joint_number, COUNT(m.joint_number) AS row_count, d.date, d.shift, m.test_type
                FROM welding_micro m
                JOIN welding_inspection_duty d ON m.duty_id = d.duty_id
                WHERE m.created_at = (
                    SELECT MAX(created_at)
                    FROM welding_micro
                )
                GROUP BY m.joint_number, d.date, d.shift, m.test_type

                UNION ALL

                SELECT ma.joint_number, COUNT(ma.joint_number) AS row_count, d.date, d.shift, ma.test_type
                FROM welding_macro ma
                JOIN welding_inspection_duty d ON ma.duty_id = d.duty_id
                WHERE ma.created_at = (
                    SELECT MAX(created_at)
                    FROM welding_macro
                )
                GROUP BY ma.joint_number, d.date, d.shift, ma.test_type
            """, nativeQuery = true)
    List<Object[]> getRecentTestSummary();

    @Query(value = """
                SELECT t.joint_number, d.date, d.shift, t.test_type, t.created_at
                FROM welding_tlt t
                JOIN welding_inspection_duty d ON t.duty_id = d.duty_id
                WHERE t.created_at = (SELECT MAX(created_at) FROM welding_tlt)

                UNION ALL

                SELECT h.joint_number, d.date, d.shift, h.test_type, h.created_at
                FROM welding_hardness h
                JOIN welding_inspection_duty d ON h.duty_id = d.duty_id
                WHERE h.created_at = (SELECT MAX(created_at) FROM welding_hardness)

                UNION ALL

                SELECT m.joint_number, d.date, d.shift, m.test_type, m.created_at
                FROM welding_micro m
                JOIN welding_inspection_duty d ON m.duty_id = d.duty_id
                WHERE m.created_at = (SELECT MAX(created_at) FROM welding_micro)

                UNION ALL

                SELECT ma.joint_number, d.date, d.shift, ma.test_type, ma.created_at
                FROM welding_macro ma
                JOIN welding_inspection_duty d ON ma.duty_id = d.duty_id
                WHERE ma.created_at = (SELECT MAX(created_at) FROM welding_macro)
            """, nativeQuery = true)
    List<Object[]> getRecentAddedRecord();

    @Query(value = """
                SELECT wtlt.test_type, COUNT(*) AS row_count FROM welding_tlt wtlt
                GROUP BY wtlt.test_type
                UNION ALL
                SELECT whdn.test_type, COUNT(*) AS row_count FROM welding_hardness whdn
                GROUP BY whdn.test_type
                UNION ALL
                SELECT wmic.test_type, COUNT(*) AS row_count FROM welding_micro wmic
                GROUP BY wmic.test_type
                UNION ALL
                SELECT wmac.test_type, COUNT(*) AS row_count FROM welding_macro wmac
                GROUP BY wmac.test_type
            """, nativeQuery = true)
    List<Object[]> getTestTypeJointCount();

    @Query(value = """
                SELECT
                    m.machine_number,
                    COALESCE(COUNT(DISTINCT t.machine_number), 0) AS tlt_count,
                    COALESCE(COUNT(DISTINCT h.machine_number), 0) AS hardness_count,
                    COALESCE(COUNT(DISTINCT ma.machine_number), 0) AS macro_count,
                    COALESCE(COUNT(DISTINCT mi.machine_number), 0) AS micro_count
                FROM (
                    SELECT 'BSP1' AS machine_number
                    UNION ALL
                    SELECT 'BSP2'
                    UNION ALL
                    SELECT 'BSP4'
                ) AS m
                LEFT JOIN welding_tlt t ON m.machine_number = t.machine_number
                LEFT JOIN welding_hardness h ON m.machine_number = h.machine_number
                LEFT JOIN welding_macro ma ON m.machine_number = ma.machine_number
                LEFT JOIN welding_micro mi ON m.machine_number = mi.machine_number
                GROUP BY m.machine_number
                ORDER BY m.machine_number
            """, nativeQuery = true)
    List<Object[]> getMachineWiseTestCount();

    @Query(value = """
            SELECT
                d.mill,                                                                   -- 0
                wts.rail_section,                                                         -- 1
                wts.rail_grade,                                                           -- 2
                CONCAT(d.mill, ' - ', d.welding_line),                                    -- 3 inspection workspot
                COALESCE(wt.machine_number, wh.machine_number, wm.machine_number, wmi.machine_number), -- 4
                wts.test_type,                                                            -- 5
                wts.joint_number,                                                         -- 6
                CASE WHEN wts.status IS NULL THEN NULL WHEN wts.status THEN 'Pass' ELSE 'Fail' END, -- 7 marking status
                -- TLT: 8 tested (1/0), 9 load/deflection, 10 remark
                CASE WHEN wt.joint_number IS NULL THEN 0 ELSE 1 END,
                CASE WHEN wt.joint_number IS NULL THEN NULL
                     ELSE CONCAT(COALESCE(wt.load_applied, '-'), ' T / ', COALESCE(wt.deflection, '-'), ' mm') END,
                wt.remark,
                -- HARDNESS: 11 tested (1/0), 12 status (deviation <= 20 HB both sides), 13 deviation, 14 remark
                CASE WHEN wh.joint_number IS NULL THEN 0 ELSE 1 END,
                CASE WHEN wh.joint_number IS NULL THEN NULL
                     WHEN wh.deviation_l <= 20 AND wh.deviation_r <= 20 THEN 'Pass' ELSE 'Fail' END,
                CASE WHEN wh.joint_number IS NULL THEN NULL
                     ELSE CONCAT('Left: ', COALESCE(wh.deviation_l, '-'), ', Right: ', COALESCE(wh.deviation_r, '-')) END,
                wh.remark,
                -- MACRO: 15 tested (1/0), 16 HAZ full rail foot (foot_l), 17 HAZ one side foot (foot_r), 18 remark
                CASE WHEN wm.joint_number IS NULL THEN 0 ELSE 1 END,
                wm.foot_l,
                wm.foot_r,
                wm.remarks,
                -- MICRO: 19 result, 20 remark
                CASE WHEN wmi.joint_number IS NULL THEN NULL
                     ELSE CONCAT(IF(wmi.is_micro_free, 'Micro free', 'Not micro free'),
                                 IF(wmi.is_astm_coarser, ', ASTM coarser', '')) END,
                wmi.remarks,
                -- 21 / 22 rail lengths of the joint (from its weld inspection)
                (SELECT MAX(x.rail_id_1_length) FROM welding_inspection_detail x WHERE x.joint_number = wts.joint_number),
                (SELECT MAX(x.rail_id_2_length) FROM welding_inspection_detail x WHERE x.joint_number = wts.joint_number),
                (SELECT TRIM(um.username) FROM user_master um WHERE um.userid = d.user_id), -- 23 IE
                COALESCE(NULLIF(TRIM(wts.plant), ''), d.organisation),                    -- 24 manufacturer
                d.date,                                                                   -- 25 marking date
                d.shift,                                                                  -- 26 marking shift
                d.welding_line                                                            -- 27
            FROM welding_test_sample wts
            JOIN welding_inspection_duty d ON d.duty_id = wts.duty_id
            LEFT JOIN welding_tlt wt ON wts.test_type = 'TLT' AND wt.joint_number = wts.joint_number
            LEFT JOIN welding_hardness wh ON wts.test_type = 'HARDNESS' AND wh.joint_number = wts.joint_number
            LEFT JOIN welding_macro wm ON wts.test_type = 'MACRO' AND wm.joint_number = wts.joint_number
            LEFT JOIN welding_micro wmi ON wts.test_type = 'MICRO' AND wmi.joint_number = wts.joint_number
            WHERE d.date BETWEEN :startDate AND :endDate
            ORDER BY d.date, d.shift, d.mill, d.welding_line, wts.joint_number
            """, nativeQuery = true)
    List<Object[]> getTestSampleReport(@Param("startDate") LocalDateTime startDate,
                        @Param("endDate") LocalDateTime endDate);

    /**
     * Per mill + welding line: latest TLT/hardness marking date, latest macro/micro marking date (up to a date),
     * and the joints welded on that line after each of them up to that date.
     * Columns: 0 mill, 1 welding line, 2 last TLT/HRD date, 3 joints since, 4 last macro date, 5 joints since.
     */
    @Query(value = """
            SELECT m.mill, m.welding_line, m.last_tlt,
                   (SELECT COUNT(*) FROM welding_inspection_detail x
                      JOIN welding_duty_inspection_relation r ON r.inspection_master_id = x.inspection_master_id
                      JOIN welding_inspection_duty j ON j.duty_id = r.duty_id
                     WHERE j.mill = m.mill AND j.welding_line = m.welding_line
                       AND j.date > m.last_tlt AND j.date <= :upTo),
                   m.last_macro,
                   (SELECT COUNT(*) FROM welding_inspection_detail x
                      JOIN welding_duty_inspection_relation r ON r.inspection_master_id = x.inspection_master_id
                      JOIN welding_inspection_duty j ON j.duty_id = r.duty_id
                     WHERE j.mill = m.mill AND j.welding_line = m.welding_line
                       AND j.date > m.last_macro AND j.date <= :upTo)
            FROM (
                SELECT d.mill, d.welding_line,
                       MAX(CASE WHEN s.test_type IN ('TLT', 'HARDNESS') THEN d.date END) AS last_tlt,
                       MAX(CASE WHEN s.test_type IN ('MACRO', 'MICRO') THEN d.date END) AS last_macro
                FROM welding_test_sample s
                JOIN welding_inspection_duty d ON d.duty_id = s.duty_id
                WHERE d.date <= :upTo
                GROUP BY d.mill, d.welding_line
            ) m
            """, nativeQuery = true)
    List<Object[]> getJointsSinceLastMarking(@Param("upTo") java.time.LocalDate upTo);

}
