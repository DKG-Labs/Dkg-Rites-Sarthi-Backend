package com.sarthi.Sms.repository.welding;

import com.sarthi.Sms.entity.welding.WeldingDetailEntity;
import com.sarthi.Sms.entity.welding.WeldingMasterEntity;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;


@Repository
public interface WeldingMasterRepository extends JpaRepository<WeldingMasterEntity, Integer> {

    Optional<WeldingMasterEntity> findByPanelId(String panelId);

    Optional<WeldingMasterEntity> findByInspectionMasterId(Integer inspectionMasterId);

    /**
     * Flash butt welded joints of a shift per mill (RSM = long rail stationary welding, URM), optional manufacturer.
     * Columns: 0 mill, 1 "section / length" list, 2 joints offered, 3 dimension OK, 4 result Refinish, 5 dimension Not OK,
     * 6 UT offered, 7 UT OK, 8 UT Not OK, 9 IE names.
     */
    @Query(value = """
        SELECT wid.mill,
               GROUP_CONCAT(DISTINCT CONCAT(wid.rail_section, COALESCE(CONCAT(' / ', widetail.rail_id_1_length), '')) SEPARATOR ', '),
               COUNT(*),
               SUM(CASE WHEN widetail.dimension = TRUE THEN 1 ELSE 0 END),
               SUM(CASE WHEN UPPER(TRIM(widetail.result)) = 'REFINISH' THEN 1 ELSE 0 END),
               SUM(CASE WHEN widetail.dimension = FALSE THEN 1 ELSE 0 END),
               SUM(CASE WHEN widetail.usfd IS NOT NULL THEN 1 ELSE 0 END),
               SUM(CASE WHEN widetail.usfd = TRUE THEN 1 ELSE 0 END),
               SUM(CASE WHEN widetail.usfd = FALSE THEN 1 ELSE 0 END),
               GROUP_CONCAT(DISTINCT TRIM(um.username) SEPARATOR ', ')
        FROM welding_inspection_duty wid
        JOIN welding_duty_inspection_relation wdir ON wdir.duty_id = wid.duty_id
        JOIN welding_inspection_master wim ON wim.inspection_master_id = wdir.inspection_master_id
        JOIN welding_inspection_detail widetail ON widetail.inspection_master_id = wim.inspection_master_id
        LEFT JOIN user_master um ON um.userid = wid.user_id
        WHERE wid.date = :date AND wid.shift = :shift AND wid.mill IN ('RSM', 'URM')
          AND (:organisation IS NULL OR wid.organisation = :organisation)
        GROUP BY wid.mill
    """, nativeQuery = true)
    List<Object[]> findFlashButtJointsByMill(@Param("date") LocalDate date,
                                             @Param("shift") String shift,
                                             @Param("organisation") String organisation);

    @Query(value = """
        SELECT 
            wid.date AS "Date",
            wid.shift AS "Shift",
            CONCAT(wid.mill, ' - ', wid.welding_line) AS "Inspection Workspot",
            wid.rail_section AS "Rail Section",
            wid.rail_grade AS "Rail Grade",
            wim.panel_id AS "Panel ID",
            widetail.joint_number AS "Joint Number",
            widetail.result AS "Weld Joint Inspection(Result)",
            CASE 
                WHEN widetail.result != 'OK' THEN 
                    CONCAT(COALESCE(widetail.dimension_detail, ''), 
                           COALESCE(widetail.usfd_detail, ''), 
                           ' ', COALESCE(widetail.remark, ''))
                ELSE NULL 
            END AS "Weld Joint Inspection(Reason, if rejected)",
            widetail.remark AS "Weld Joint Inspection(Remark)",
            widetail.rail_id_1 AS "Rail IDs used for weld Joint(Rail ID 1)",
            widetail.rail_id_2 AS "Rail IDs used for weld Joint(Rail ID 2)",
            wim.panel_length AS "Panel Length",
            wim.panel_decision AS "Panel Decision",
            wim.panel_remark AS "Remark",
            widetail.rail_id_1_length AS "Welding Rail Length 1",
            widetail.rail_id_2_length AS "Welding Rail Length 2",
            (SELECT TRIM(um.username) FROM user_master um WHERE um.userid = wid.user_id) AS "IE Name",
            wid.organisation AS "Manufacturer"
        FROM
            welding_inspection_duty wid
        INNER JOIN
            welding_duty_inspection_relation wdir ON wid.duty_id = wdir.duty_id
        INNER JOIN 
            welding_inspection_master wim ON wdir.inspection_master_id = wim.inspection_master_id
        INNER JOIN 
            welding_inspection_detail widetail ON wim.inspection_master_id = widetail.inspection_master_id
        WHERE
            wid.date BETWEEN :startDate AND :endDate
        ORDER BY
            wid.date, wid.shift, wim.panel_id, widetail.joint_number
        """, nativeQuery = true)
    List<Object[]> getNewWeldingReport(@Param("startDate") LocalDateTime startDate,
                        @Param("endDate") LocalDateTime endDate);


        //                 @Query(value = """
        // SELECT 
        //     wid.date AS date,
        //     wid.rail_section AS railSection,
        //     wid.rail_grade AS railGrade,
        //     wid.shift_remarks AS inspectionWorkspot,
        //     wt.machine_number AS weldingMachineNumber,
        //     SUM(wim.number_of_joints) AS numberOfJointsOfferedForInspection,
        //     COUNT(DISTINCT wim.panel_id) AS numberOfPanelsOfferedForInspection,
        //     SUM(CASE WHEN wid.result = 'Accepted' AND wid.dimension = TRUE THEN 1 ELSE 0 END) AS dimensionalCheckAccepted,
        //     SUM(CASE WHEN wid.result = 'Rejected' AND wid.dimension = TRUE THEN 1 ELSE 0 END) AS dimensionalCheckRejected,
        //     SUM(CASE WHEN wid.result = 'Accepted' AND wid.usfd = TRUE THEN 1 ELSE 0 END) AS utCheckAccepted,
        //     SUM(CASE WHEN wid.result = 'Rejected' AND wid.usfd = TRUE THEN 1 ELSE 0 END) AS utCheckRejected,
        //     SUM(CASE WHEN wid.result = 'Accepted' THEN 1 ELSE 0 END) AS numberOfJointsAccepted,
        //     SUM(CASE WHEN wid.result = 'Rejected' THEN 1 ELSE 0 END) AS numberOfJointsRejected,
        //     SUM(CASE WHEN wim.panel_decision = 'Accepted' THEN 1 ELSE 0 END) AS numberOfPanelsAccepted,
        //     SUM(CASE WHEN wim.panel_decision = 'Rejected' THEN 1 ELSE 0 END) AS numberOfPanelsRejected,
        //     wid.rail_id_1_length AS railLength
        // FROM 
        //     welding_inspection_duty wid
        // LEFT JOIN 
        //     welding_duty_inspection_relation widr ON wid.duty_id = widr.duty_id
        // LEFT JOIN 
        //     welding_inspection_master wim ON widr.inspection_master_id = wim.inspection_master_id
        // LEFT JOIN 
        //     welding_inspection_detail wid ON wid.inspection_master_id = wim.inspection_master_id
        // LEFT JOIN 
        //     welding_tlt wt ON wt.duty_id = wid.duty_id
        // WHERE 
        //     wid.date BETWEEN :startDate AND :endDate
        // GROUP BY 
        //     wid.date, wid.rail_section, wid.rail_grade, wid.shift_remarks, wt.machine_number
        // ORDER BY 
        //     wid.date
        // """, nativeQuery = true)

        @Query(value = """
    SELECT
        wid.date,                                           -- 0
        wid.shift,                                          -- 1
        wid.rail_section,                                   -- 2
        wid.rail_grade,                                     -- 3
        CONCAT(wid.mill, ' - ', wid.welding_line),          -- 4 inspection workspot
        widetail.joint_number,                              -- 5 (machine = suffix)
        widetail.result,                                    -- 6
        widetail.dimension,                                 -- 7
        widetail.usfd,                                      -- 8
        widetail.rail_id_1_length,                          -- 9
        wim.panel_id,                                       -- 10
        wim.panel_decision,                                 -- 11
        (SELECT TRIM(um.username) FROM user_master um WHERE um.userid = wid.user_id), -- 12 IE
        wid.organisation                                    -- 13 manufacturer
    FROM welding_inspection_duty wid
    JOIN welding_duty_inspection_relation widr ON widr.duty_id = wid.duty_id
    JOIN welding_inspection_master wim ON wim.inspection_master_id = widr.inspection_master_id
    JOIN welding_inspection_detail widetail ON widetail.inspection_master_id = wim.inspection_master_id
    WHERE wid.date BETWEEN :startDate AND :endDate
    ORDER BY wid.date, wid.shift, wid.mill, wid.welding_line, widetail.joint_number
    """, nativeQuery = true)
    List<Object[]> getWeldingSummaryReport(@Param("startDate") LocalDateTime startDate,
    @Param("endDate") LocalDateTime endDate);

    @Query(value = """
    SELECT 
        wid.joint_number,
        MAX(CASE WHEN wid.dimension = 'LH' THEN 'YES' ELSE 'NO' END) AS LH,
        MAX(CASE WHEN wid.dimension = '1m RH' THEN 'YES' ELSE 'NO' END) AS `1m RH`,
        MAX(CASE WHEN wid.dimension = '1m Vertical' THEN 'YES' ELSE 'NO' END) AS `1m Vertical`,
        MAX(CASE WHEN wid.dimension = '10cm LH' THEN 'YES' ELSE 'NO' END) AS `10cm LH`,
        MAX(CASE WHEN wid.dimension = '10cm RH' THEN 'YES' ELSE 'NO' END) AS `10cm RH`,
        MAX(CASE WHEN wid.dimension = '10cm Vertical' THEN 'YES' ELSE 'NO' END) AS `10cm Vertical`,
        MAX(CASE WHEN wid.visual = TRUE THEN 'YES' ELSE 'NO' END) AS visual,
        MAX(CASE WHEN wid.marking = TRUE THEN 'YES' ELSE 'NO' END) AS marking,
        wid.remark
    FROM welding_inspection_detail wid
    JOIN welding_inspection_master wim ON wid.inspection_master_id = wim.inspection_master_id
    JOIN welding_inspection_duty widuty ON wim.panel_id = widuty.duty_id
    WHERE widuty.rail_grade = :railGrade
    AND widuty.rail_section = :railSection
    AND widuty.date = :date
    AND widuty.shift = :shift
    AND (:organisation IS NULL OR widuty.organisation = :organisation)
    GROUP BY wid.joint_number, wid.remark
    """, nativeQuery = true)
List<Object[]> findWeldingInspDimensionalCheck(
    @Param("date") LocalDate date,
    @Param("shift") String shift,
    @Param("railGrade") String railGrade,
    @Param("railSection") String railSection,
    @Param("organisation") String organisation
);

@Query(value = """
    SELECT 
        wid.joint_number,
        wid.weld_operator,
        wid.usfd_operator,
        wid.result,
        wid.remark,
        wim.panel_remark
    FROM welding_inspection_detail wid
    JOIN welding_inspection_master wim ON wid.inspection_master_id = wim.inspection_master_id
    JOIN welding_inspection_duty widuty ON wim.panel_id = widuty.duty_id
    WHERE widuty.rail_grade = :railGrade
    AND widuty.rail_section = :railSection
    AND widuty.date = :date
    AND widuty.shift = :shift
    AND (:organisation IS NULL OR widuty.organisation = :organisation)
    """, nativeQuery = true)
List<Object[]> findJointTestingDtl(
    @Param("date") LocalDate date,
    @Param("shift") String shift,
    @Param("railGrade") String railGrade,
    @Param("railSection") String railSection,
    @Param("organisation") String organisation
);

    @Query(value = "SELECT wm FROM WeldingMasterEntity wm WHERE wm.dutyId = :dutyId")
    List<WeldingMasterEntity> findByDutyId(@Param("dutyId") String dutyId);

    @Query(value = "SELECT wd FROM WeldingDetailEntity wd WHERE wd.inspectionMasterId = :inspectionMasterId")
    List<WeldingDetailEntity> findDetailsByInspectionMasterId(@Param("inspectionMasterId") Integer inspectionMasterId);

    // ---- Weld Panel Inspection ISO -------------------------------------------------------------

    /** Joints welded on a date (optional shift / section): [joint_number, panel_id]. */
    @Query(value = """
        SELECT wid.joint_number, wim.panel_id
        FROM welding_inspection_detail wid
        JOIN welding_inspection_master wim ON wim.inspection_master_id = wid.inspection_master_id
        JOIN welding_inspection_duty d ON d.duty_id = wim.duty_id
        WHERE d.date = :date
          AND (:shift IS NULL OR :shift = '' OR d.shift = :shift)
          AND (:section IS NULL OR :section = '' OR d.rail_section = :section)
          AND (:organisation IS NULL OR d.organisation = :organisation)
        ORDER BY wim.panel_id, wid.joint_number
    """, nativeQuery = true)
    List<Object[]> findPanelJoints(@Param("date") java.time.LocalDate date, @Param("shift") String shift, @Param("section") String section,
                                   @Param("organisation") String organisation);

    /** IE(s) who filled welding duties of a shift (grade / section / manufacturer optional), distinct names joined with ", ". */
    @Query(value = """
        SELECT GROUP_CONCAT(DISTINCT TRIM(um.username) ORDER BY um.username SEPARATOR ', ')
        FROM welding_inspection_duty d
        JOIN user_master um ON um.userid = d.user_id
        WHERE d.date = :date
          AND (:shift IS NULL OR :shift = '' OR d.shift = :shift)
          AND (:railGrade IS NULL OR :railGrade = '' OR d.rail_grade = :railGrade)
          AND (:railSection IS NULL OR :railSection = '' OR d.rail_section = :railSection)
          AND (:organisation IS NULL OR d.organisation = :organisation)
    """, nativeQuery = true)
    String findWeldingIeNames(@Param("date") java.time.LocalDate date, @Param("shift") String shift,
                              @Param("railGrade") String railGrade, @Param("railSection") String railSection,
                              @Param("organisation") String organisation);

    /** Duty of a joint's test (TLT / HARDNESS / MACRO / MICRO): [IE name, organisation]. */
    @Query(value = """
        SELECT TRIM(um.username), d.organisation
        FROM (
            SELECT 'TLT' AS tt, joint_number, duty_id FROM welding_tlt
            UNION ALL SELECT 'HARDNESS', joint_number, duty_id FROM welding_hardness
            UNION ALL SELECT 'MACRO', joint_number, duty_id FROM welding_macro
            UNION ALL SELECT 'MICRO', joint_number, duty_id FROM welding_micro
        ) t
        JOIN welding_inspection_duty d ON d.duty_id = t.duty_id
        LEFT JOIN user_master um ON um.userid = d.user_id
        WHERE t.tt = :testType AND t.joint_number = :jointNo
        LIMIT 1
    """, nativeQuery = true)
    List<Object[]> findWeldTestDuty(@Param("testType") String testType, @Param("jointNo") String jointNo);

    /** Latest TLT up to a date: [joint_number, date]. */
    @Query(value = """
        SELECT t.joint_number, d.date FROM welding_tlt t JOIN welding_inspection_duty d ON d.duty_id = t.duty_id
        WHERE d.date <= :date ORDER BY d.date DESC, t.created_at DESC LIMIT 1
    """, nativeQuery = true)
    List<Object[]> findLatestTlt(@Param("date") java.time.LocalDate date);

    /** Latest hardness test up to a date: [joint_number, date]. */
    @Query(value = """
        SELECT t.joint_number, d.date FROM welding_hardness t JOIN welding_inspection_duty d ON d.duty_id = t.duty_id
        WHERE d.date <= :date ORDER BY d.date DESC, t.created_at DESC LIMIT 1
    """, nativeQuery = true)
    List<Object[]> findLatestHardness(@Param("date") java.time.LocalDate date);

    /** Latest macro test up to a date: [joint_number, date]. */
    @Query(value = """
        SELECT t.joint_number, d.date FROM welding_macro t JOIN welding_inspection_duty d ON d.duty_id = t.duty_id
        WHERE d.date <= :date ORDER BY d.date DESC, t.created_at DESC LIMIT 1
    """, nativeQuery = true)
    List<Object[]> findLatestMacro(@Param("date") java.time.LocalDate date);

    /** Joints welded after one date up to another (both by duty date). */
    @Query(value = """
        SELECT COUNT(*) FROM welding_inspection_detail wid
        JOIN welding_inspection_master wim ON wim.inspection_master_id = wid.inspection_master_id
        JOIN welding_inspection_duty d ON d.duty_id = wim.duty_id
        WHERE d.date > :after AND d.date <= :upTo
    """, nativeQuery = true)
    long countJointsBetween(@Param("after") java.time.LocalDate after, @Param("upTo") java.time.LocalDate upTo);

}
