package com.sarthi.Sleeper.repository.dashboard;

import com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * Railway Board → Sleeper → Process Inspection Quality (plant-wise).
 * Every quantity is in Nos. Plant ids are stored with / without a leading ':' and with stray spaces and mixed case
 * ("57226/ DAUND", ":35452/MIrza"), so every query groups on the same cleaned plant key (PK).
 * Inspected / accepted / rejected come from the IC-issued calls (latest workflow status SEND_CALL_TO_IBS) whose IC date
 * is inside the range — the same rule as the dashboard's IC Issued card. Bulk GROUP BY queries, no N+1.
 */
public interface SleeperProcessQualityRepository extends Repository<SleeperInspectionCall, Long> {

    /** Cleaned plant key: no leading ':', no spaces, upper case. */
    String SIC_PK = "UPPER(REPLACE(TRIM(LEADING ':' FROM TRIM(sic.plant_id)), ' ', ''))";
    String PD_PK = "UPPER(REPLACE(TRIM(LEADING ':' FROM TRIM(pd.plant_id)), ' ', ''))";

    /** Latest workflow-2 transition of every call. */
    String LATEST_CALL_TXN = """
            (SELECT CONVERT(TRIM(request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_key,
                    MAX(workflow_transition_id) AS max_id
             FROM sleeper_workflow_transaction
             WHERE workflow_id = 2
             GROUP BY CONVERT(TRIM(request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci)
            """;

    String IC_ISSUED = " (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS') ";

    /** IC-issued calls with their final result (Nos), plant key and IC date. One row per call. */
    String ISSUED_CALLS = "(SELECT sf.call_key, " + SIC_PK + " AS pk," + """

                    sf.offered, sf.accepted, sf.rejected, sf.offered_sets,
                    DATE(COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date, sf.created_at)) AS ic_day
             FROM (SELECT CONVERT(TRIM(call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_key,
                          SUM(COALESCE(total_offered_quantity, 0)) AS offered,
                          SUM(COALESCE(total_accepted, 0)) AS accepted,
                          SUM(COALESCE(total_rejected, 0)) AS rejected,
                          SUM(COALESCE(offered_sets_quantity, 0)) AS offered_sets,
                          MAX(created_at) AS created_at
                   FROM sleeper_final_result
                   GROUP BY CONVERT(TRIM(call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci) sf
             JOIN """ + " " + LATEST_CALL_TXN + """
              latest ON latest.call_key = sf.call_key
             JOIN sleeper_workflow_transaction swt ON swt.workflow_transition_id = latest.max_id
             JOIN sleeper_inspection_call sic ON sic.call_no = sf.call_key
             LEFT JOIN (SELECT CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_no,
                               MIN(certificate_no) AS cert_no, MIN(created_on) AS created_on
                        FROM sleeper_inspection_complete_details
                        GROUP BY CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci) sicd ON sicd.call_no = sf.call_key
             LEFT JOIN (SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt
                        FROM sleeper_final_ic_edit
                        GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci) sfied
                    ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.cert_no, sf.call_key)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
             WHERE """ + IC_ISSUED + ") ic ";

    /** [0] plantKey, [1] plantId, [2] plantName, [3] companyName */
    @Query(value = "SELECT " + "UPPER(REPLACE(TRIM(LEADING ':' FROM TRIM(vp.plant_id)), ' ', ''))"
            + ", MAX(vp.plant_id), MAX(vp.plant_name), MAX(vp.company_name)"
            + " FROM vendor_plant vp GROUP BY 1", nativeQuery = true)
    List<Object[]> findPlantNames();

    /** Verified production declared (cast inside the range). [0] plantKey, [1] produced Nos */
    @Query(value = "SELECT " + PD_PK + " AS pk, COALESCE(SUM(pd.total_casted_sleepers), 0)"
            + " FROM production_declaration pd"
            + " WHERE pd.casting_date BETWEEN :startDate AND :endDate"
            + " AND COALESCE(pd.lot_status, 'ACTIVE') <> 'REJECTED'"
            + " AND EXISTS (SELECT 1 FROM sleeper_workflow_transaction wt WHERE wt.module_id = 11"
            + "   AND wt.request_id = CAST(pd.id AS CHAR) AND wt.action = 'VERIFY' AND wt.status = 'Completed')"
            + " GROUP BY pk", nativeQuery = true)
    List<Object[]> findProducedByPlant(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /** IC-issued calls in the range. [0] plantKey, [1] offered, [2] accepted, [3] rejected, [4] offered sets */
    @Query(value = "SELECT ic.pk, SUM(ic.offered), SUM(ic.accepted), SUM(ic.rejected), SUM(ic.offered_sets)"
            + " FROM " + ISSUED_CALLS
            + " WHERE ic.ic_day BETWEEN :startDate AND :endDate"
            + " GROUP BY ic.pk", nativeQuery = true)
    List<Object[]> findInspectedByPlant(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /** Month-wise (IC month) figures for one plant. [0] yyyy-MM, [1] offered, [2] rejected */
    @Query(value = "SELECT DATE_FORMAT(ic.ic_day, '%Y-%m') AS ym, SUM(ic.offered), SUM(ic.rejected)"
            + " FROM " + ISSUED_CALLS
            + " WHERE ic.pk = :plantKey AND ic.ic_day BETWEEN :startDate AND :endDate"
            + " GROUP BY ym ORDER BY ym", nativeQuery = true)
    List<Object[]> findMonthlyByPlant(@Param("plantKey") String plantKey,
                                      @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /** Month-wise (IC month) figures of all plants. [0] yyyy-MM, [1] offered, [2] rejected */
    @Query(value = "SELECT DATE_FORMAT(ic.ic_day, '%Y-%m') AS ym, SUM(ic.offered), SUM(ic.rejected)"
            + " FROM " + ISSUED_CALLS
            + " WHERE ic.ic_day BETWEEN :startDate AND :endDate"
            + " GROUP BY ym ORDER BY ym", nativeQuery = true)
    List<Object[]> findMonthlyAll(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /**
     * Rejected sleepers by defect group, for the batches on IC-issued calls in the range (final Visual, Critical and
     * Non-critical tests). A sleeper rejected for several reasons counts once, in its first group in this order:
     * 1 Surface (surface defect, end damage, honeycomb), 2 Dimensional (toe gap, outer gauge, rail seat slope, length),
     * 3 Insert tilt / missing, 4 Dowel missing, 5 Other. "Previously rejected" carry-over rows are skipped.
     * [0] plantKey, [1] group (1-5), [2] sleepers
     */
    @Query(value = """
            SELECT s.pk, s.grp, COUNT(*)
            FROM (
                SELECT """ + " " + PD_PK + """
             AS pk, pd.id, TRIM(itr.sleeper_no) AS sleeper_no,
                       MIN(CASE
                           WHEN itr.rejection_reason LIKE '%Surface Defect%' OR itr.rejection_reason LIKE '%End Damage%'
                             OR itr.rejection_reason LIKE '%Honeycomb%' THEN 1
                           WHEN itr.rejection_reason LIKE 'Toe Gap%' OR itr.rejection_reason LIKE '%Outer Gauge%'
                             OR itr.rejection_reason LIKE 'Rail Seat Slope%' OR itr.rejection_reason LIKE 'Length of Sleeper%' THEN 2
                           WHEN itr.rejection_reason LIKE '%Insert Missing%' THEN 3
                           WHEN itr.rejection_reason LIKE '%Dowel Missing%' THEN 4
                           ELSE 5 END) AS grp
                FROM (
                    SELECT DISTINCT TRIM(ibs.batch_no) AS b, DATE(ibs.date_casted) AS d,
                           UPPER(REPLACE(TRIM(LEADING ':' FROM TRIM(ibs.plant_id)), ' ', '')) AS p
                    FROM ie_batch_summary ibs
                    JOIN """ + " " + LATEST_CALL_TXN + """
                     latest ON latest.call_key = CONVERT(TRIM(ibs.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                    JOIN sleeper_workflow_transaction swt ON swt.workflow_transition_id = latest.max_id
                    LEFT JOIN (SELECT CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_no,
                                      MIN(certificate_no) AS cert_no, MIN(created_on) AS created_on
                               FROM sleeper_inspection_complete_details
                               GROUP BY CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci) sicd
                           ON sicd.call_no = CONVERT(TRIM(ibs.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                    LEFT JOIN (SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt
                               FROM sleeper_final_ic_edit
                               GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci) sfied
                           ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.cert_no, ibs.call_no)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                    WHERE """ + " " + IC_ISSUED + """
                      AND DATE(COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date)) BETWEEN :startDate AND :endDate
                ) cb
                JOIN production_declaration pd
                     ON TRIM(pd.batch_number) = CONVERT(cb.b USING utf8mb4) COLLATE utf8mb4_unicode_ci
                    AND pd.casting_date = cb.d
                    AND """ + " " + PD_PK + """
             = CONVERT(cb.p USING utf8mb4) COLLATE utf8mb4_unicode_ci
                JOIN inspection_test_header ith ON ith.batch_id = pd.id AND ith.module_id IN (1, 2, 3)
                JOIN inspection_test_result itr ON itr.test_header_id = ith.id
                WHERE itr.result = 'REJECTED'
                  AND COALESCE(itr.rejection_reason, '') <> ''
                  AND LOWER(itr.rejection_reason) NOT LIKE 'previously rejected%'
                GROUP BY pk, pd.id, TRIM(itr.sleeper_no)
            ) s
            GROUP BY s.pk, s.grp
            """, nativeQuery = true)
    List<Object[]> findDefectGroupsByPlant(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /** Calls not yet IC-issued, withdrawn, cancelled or completed (latest workflow status), or with no workflow yet. */
    String OPEN_CALL = """
             UPPER(COALESCE(swt.status, '')) NOT IN ('SEND_CALL_TO_IBS', 'WITHDRAW', 'WITHDRAWN', 'CANCELLED', 'CANCEL', 'COMPLETED')
             AND UPPER(COALESCE(swt.action, '')) NOT IN ('SEND_CALL_TO_IBS', 'WITHDRAW', 'CANCEL')
             AND UPPER(COALESCE(sic.status, '')) NOT IN ('WITHDRAWN', 'CANCELLED', 'COMPLETED', 'SEND_CALL_TO_IBS')
            """;

    String CALL_TXN_JOIN = " LEFT JOIN " + LATEST_CALL_TXN + " latest ON latest.call_key = sic.call_no"
            + " LEFT JOIN sleeper_workflow_transaction swt ON swt.workflow_transition_id = latest.max_id ";

    /**
     * PO items supplied from one plant. [0] PO no / Sr (as shown), [1] PO date, [2] PO qty (PO item unit),
     * [3] open calls, [4] base PO no
     */
    @Query(value = "SELECT CONCAT(SUBSTRING_INDEX(TRIM(sic.po_no), '/', 1), '/', SUBSTRING_INDEX(TRIM(sic.sr_no), '/', -1)),"
            + " MAX(DATE(ph.po_date)), MAX(COALESCE(pi.qty, 0)),"
            + " SUM(CASE WHEN " + OPEN_CALL + " THEN 1 ELSE 0 END),"
            + " SUBSTRING_INDEX(TRIM(sic.po_no), '/', 1)"
            + " FROM sleeper_inspection_call sic"
            + CALL_TXN_JOIN
            + " LEFT JOIN po_header ph ON ph.po_no = CONVERT(SUBSTRING_INDEX(TRIM(sic.po_no), '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci"
            + " LEFT JOIN po_item pi ON pi.po_header_id = ph.id"
            + "  AND pi.item_sr_no = CONVERT(SUBSTRING_INDEX(TRIM(sic.sr_no), '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci"
            + " WHERE " + SIC_PK + " = :plantKey AND TRIM(COALESCE(sic.po_no, '')) <> ''"
            + " GROUP BY 1, 5 ORDER BY 2 DESC, 1", nativeQuery = true)
    List<Object[]> findPlantPoDetails(@Param("plantKey") String plantKey);

    /**
     * Open calls of one PO item (PO no / Sr) at one plant.
     * [0] callNo, [1] callDate, [2] desiredDate, [3] offeredQty, [4] stage, [5] status, [6] place
     */
    @Query(value = "SELECT sic.call_no, DATE(sic.created_at), sic.desired_inspection_date, COALESCE(sic.total_offered, 0),"
            + " COALESCE(swt.action, '-'), COALESCE(swt.status, sic.status),"
            + " (SELECT MAX(vp.plant_name) FROM vendor_plant vp"
            + "   WHERE UPPER(REPLACE(TRIM(LEADING ':' FROM TRIM(vp.plant_id)), ' ', '')) = :plantKey)"
            + " FROM sleeper_inspection_call sic"
            + CALL_TXN_JOIN
            + " WHERE " + SIC_PK + " = :plantKey"
            + " AND CONCAT(SUBSTRING_INDEX(TRIM(sic.po_no), '/', 1), '/', SUBSTRING_INDEX(TRIM(sic.sr_no), '/', -1)) = :poNo"
            + " AND " + OPEN_CALL
            + " ORDER BY sic.created_at DESC", nativeQuery = true)
    List<Object[]> findOpenCalls(@Param("poNo") String poNo, @Param("plantKey") String plantKey);
}
