package com.sarthi.repository.finalmaterial;

import com.sarthi.entity.finalmaterial.FinalCumulativeResults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;

import java.util.List;
import java.util.Optional;

/**
 * Repository for Final Cumulative Results
 */
@Repository
public interface FinalCumulativeResultsRepository extends JpaRepository<FinalCumulativeResults, Long> {

    /**
     * Find cumulative results by inspection call number
     */
    Optional<FinalCumulativeResults> findByInspectionCallNo(String inspectionCallNo);

    /**
     * Find cumulative results by PO number
     */
    List<FinalCumulativeResults> findByPoNo(String poNo);

    /**
     * Check if cumulative results exist for a call
     */
    boolean existsByInspectionCallNo(String inspectionCallNo);
    /*
     * @Query(value = """
     * SELECT
     * p.id,
     * p.company_name,
     * p.poi_code,
     * u.username,
     * ip.rio,
     * 'FINAL' AS stage,
     * SUM(f.qty_now_offered),
     * SUM(f.qty_now_passed),
     * SUM(f.qty_now_rejected)
     * 
     * FROM final_cumulative_results f
     * JOIN inspection_calls ic ON ic.ic_number = f.inspection_call_no
     * JOIN pincode_poi_mapping p ON p.poi_code = ic.place_of_inspection
     * LEFT JOIN ie_pincode_poi_mapping ipm ON ipm.poi_code = p.poi_code AND
     * ipm.ie_type = 'PRIMARY'
     * LEFT JOIN ie_profile ip ON ip.employee_code = ipm.employee_code
     * LEFT JOIN po_header ph ON ph.po_no = f.po_no
     * 
     * JOIN user_master u ON u.userid = f.created_by
     * 
     * WHERE (:startDate IS NULL OR DATE(f.created_at) >= :startDate)
     * AND (:endDate IS NULL OR DATE(f.created_at) <= :endDate)
     * AND (:rio IS NULL OR :rio = '' OR UPPER(ip.rio) = UPPER(:rio))
     * AND (:zone IS NULL OR :zone = '' OR ph.rly_short_name = :zone)
     * AND (:vendor IS NULL OR :vendor = '' OR p.company_name = :vendor)
     * 
     * GROUP BY
     * p.id,
     * p.company_name,
     * p.poi_code,
     * u.username,
     * ip.rio
     * """, countQuery = "SELECT COUNT(*) FROM pincode_poi_mapping", nativeQuery =
     * true)
     * Page<Object[]> fetchFinal(@Param("startDate") LocalDate startDate,
     * 
     * @Param("endDate") LocalDate endDate,
     * 
     * @Param("rio") String rio,
     * 
     * @Param("zone") String zone,
     * 
     * @Param("vendor") String vendor,
     * Pageable pageable);
     * 
     */
    /*
     * @Query(value = """
     * SELECT
     * p.id,
     * p.company_name,
     * p.poi_code,
     * u.username,
     * ip.rio,
     * 'FINAL' AS stage,
     * 
     * (f.accepted_qty + f.rejected_qty) AS inspected_qty,
     * f.accepted_qty,
     * f.rejected_qty
     * 
     * FROM (
     * SELECT
     * inspection_call_no,
     * created_by,
     * 
     * SUM(COALESCE(qty_now_passed,0)) AS accepted_qty,
     * SUM(COALESCE(qty_now_rejected,0)) AS rejected_qty
     * 
     * FROM final_cumulative_results
     * WHERE (:startDate IS NULL OR DATE(created_at) >= :startDate)
     * AND (:endDate IS NULL OR DATE(created_at) <= :endDate)
     * 
     * GROUP BY inspection_call_no, created_by
     * ) f
     * 
     * JOIN inspection_calls ic ON ic.ic_number = f.inspection_call_no
     * JOIN pincode_poi_mapping p ON p.poi_code = ic.place_of_inspection
     * LEFT JOIN ie_pincode_poi_mapping ipm
     * ON ipm.poi_code = p.poi_code AND ipm.ie_type = 'PRIMARY'
     * LEFT JOIN ie_profile ip
     * ON ip.employee_code = ipm.employee_code
     * LEFT JOIN po_header ph
     * ON ph.po_no = ic.po_no
     * JOIN user_master u
     * ON u.userid = f.created_by
     * 
     * WHERE (:rio IS NULL OR :rio = '' OR UPPER(ip.rio) = UPPER(:rio))
     * AND (:zone IS NULL OR :zone = '' OR ph.rly_short_name = :zone)
     * AND (:vendor IS NULL OR :vendor = '' OR p.company_name = :vendor)
     * 
     * GROUP BY
     * p.id,
     * p.company_name,
     * p.poi_code,
     * u.username,
     * ip.rio,
     * f.accepted_qty,
     * f.rejected_qty
     * """,
     * countQuery = "SELECT COUNT(*) FROM final_cumulative_results",
     * nativeQuery = true)
     * Page<Object[]> fetchFinal(
     * 
     * @Param("startDate") LocalDate startDate,
     * 
     * @Param("endDate") LocalDate endDate,
     * 
     * @Param("rio") String rio,
     * 
     * @Param("zone") String zone,
     * 
     * @Param("vendor") String vendor,
     * Pageable pageable);
     */

    @Query(value = """
            SELECT
                MAX(p.id) AS id,
                p.company_name,
                p.poi_code,
                u.username,
                ip.rio,
                'FINAL' AS stage,

                SUM(f.accepted_qty + f.rejected_qty) AS inspected_qty,
                SUM(f.accepted_qty) AS accepted_qty,
                SUM(f.rejected_qty) AS rejected_qty

            FROM (

                SELECT
                    inspection_call_no,
                    created_by,
                    SUM(COALESCE(qty_now_passed,0)) AS accepted_qty,
                    SUM(COALESCE(qty_now_rejected,0)) AS rejected_qty
                FROM final_cumulative_results
                WHERE (:startDate IS NULL OR DATE(created_at) >= :startDate)
                  AND (:endDate IS NULL OR DATE(created_at) <= :endDate)
                GROUP BY inspection_call_no, created_by
            ) f


            JOIN inspection_calls ic
                ON ic.ic_number = f.inspection_call_no

            JOIN pincode_poi_mapping p
                ON p.poi_code = ic.place_of_inspection


            JOIN user_master u
                ON u.userid = f.created_by

            JOIN ie_profile ip
                ON ip.employee_code = u.employee_code

            LEFT JOIN po_header ph
                ON ph.po_no = ic.po_no

            WHERE (:rio IS NULL OR :rio = '' OR UPPER(ip.rio) = UPPER(:rio))
              AND (:zone IS NULL OR :zone = '' OR ph.rly_short_name = :zone)
              AND (:vendor IS NULL OR :vendor = '' OR p.company_name = :vendor)

            GROUP BY
                p.company_name,
                p.poi_code,
                u.username,
                ip.rio
            """, countQuery = """
            SELECT COUNT(DISTINCT inspection_call_no, created_by)
            FROM final_cumulative_results
            """, nativeQuery = true)
    Page<Object[]> fetchFinal(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("rio") String rio,
            @Param("zone") String zone,
            @Param("vendor") String vendor,
            Pageable pageable);

    /**
     * Aggregation query: computes cumulative sums directly in the database.
     * Uses native SQL with explicit COLLATE to handle collation mismatch between
     * final_cumulative_results (utf8mb4_unicode_ci) and inspection_calls
     * (utf8mb4_0900_ai_ci).
     * Returns a single Object[] row: [SUM(passed), SUM(rejected), SUM(offered)]
     */
    @Query(value = """
                SELECT
                    COALESCE(SUM(fcr.qty_now_passed), 0),
                    COALESCE(SUM(fcr.qty_now_rejected), 0),
                    COALESCE(SUM(fcr.qty_now_offered), 0)
                FROM final_cumulative_results fcr
                WHERE (
                    fcr.po_no COLLATE utf8mb4_unicode_ci = :poNo COLLATE utf8mb4_unicode_ci
                    OR fcr.po_no COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', :poNo, '%')
                )
                  AND (
                      :currentCallNo IS NULL 
                      OR :currentCallNo = '' 
                      OR fcr.inspection_call_no COLLATE utf8mb4_unicode_ci != :currentCallNo COLLATE utf8mb4_unicode_ci
                  )
                  AND (
                      :currentCallId IS NULL
                      OR :currentCallId = 0
                      OR fcr.id != :currentCallId
                  )
                  AND (
                      :beforeOrAt IS NULL
                      OR fcr.created_at < :beforeOrAt
                  )
                  AND (
                      :serialNo IS NULL
                      OR :serialNo = ''
                      OR fcr.po_no COLLATE utf8mb4_unicode_ci LIKE CONCAT('%/', :serialNo)
                      OR fcr.po_no COLLATE utf8mb4_unicode_ci LIKE CONCAT('%/', LPAD(:serialNo, 3, '0'))
                      OR fcr.po_no COLLATE utf8mb4_unicode_ci LIKE CONCAT('%/', LPAD(:serialNo, 2, '0'))
                      OR fcr.po_no COLLATE utf8mb4_unicode_ci LIKE CONCAT('%/ ', :serialNo)
                      OR fcr.po_no COLLATE utf8mb4_unicode_ci LIKE CONCAT('%/ ', LPAD(:serialNo, 3, '0'))
                      OR fcr.po_no COLLATE utf8mb4_unicode_ci LIKE CONCAT('%/ ', LPAD(:serialNo, 2, '0'))
                  )
            """, nativeQuery = true)
    List<Object[]> sumCumulativeByPoNoAndSerialNoExcludingCall(
            @Param("poNo") String poNo,
            @Param("serialNo") String serialNo,
            @Param("currentCallId") Long currentCallId,
            @Param("currentCallNo") String currentCallNo,
            @Param("beforeOrAt") LocalDateTime beforeOrAt);

    @Query(value = """
            SELECT
                COALESCE(SUM(fcr.qty_now_passed), 0),
                COALESCE(SUM(fcr.qty_now_rejected), 0),
                COALESCE(SUM(fcr.qty_now_offered), 0)
            FROM final_cumulative_results fcr
            WHERE (
                fcr.inspection_call_no IN (:callNos)
                OR REPLACE(fcr.inspection_call_no, '000', '00') IN (:callNos)
                OR REPLACE(fcr.inspection_call_no, '00', '000') IN (:callNos)
            )
              AND (:currentCallNo IS NULL OR :currentCallNo = '' OR fcr.inspection_call_no COLLATE utf8mb4_unicode_ci != :currentCallNo COLLATE utf8mb4_unicode_ci)
            """, nativeQuery = true)
    List<Object[]> sumCumulativeByCallNumbers(
            @Param("callNos") List<String> callNos,
            @Param("currentCallNo") String currentCallNo);

    @org.springframework.data.jpa.repository.Query("SELECT SUM(fcr.qtyNowPassed) FROM FinalCumulativeResults fcr")
    Long sumTotalQtyNowPassed();

    @org.springframework.data.jpa.repository.Query(value = """
                SELECT SUM(fcr.qty_now_passed)
                FROM final_cumulative_results fcr
                LEFT JOIN inspection_calls ic ON fcr.inspection_call_no = ic.ic_number
                LEFT JOIN po_header ph ON fcr.po_no = ph.po_no
                WHERE (:startDate IS NULL OR :startDate = '' OR :endDate IS NULL OR :endDate = '' OR (CASE WHEN fcr.date_of_inspection IS NOT NULL THEN DATE(fcr.date_of_inspection) ELSE DATE(fcr.created_at) END) BETWEEN :startDate AND :endDate)
                AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
                AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR ic.place_of_inspection = :vendorPlantCode)
            """, nativeQuery = true)
    Long sumFilteredTotalQtyNowPassed(
            @org.springframework.data.repository.query.Param("startDate") String startDate,
            @org.springframework.data.repository.query.Param("endDate") String endDate,
            @org.springframework.data.repository.query.Param("vendorPlantCode") String vendorPlantCode,
            @org.springframework.data.repository.query.Param("zonalRailway") String zonalRailway);

    @org.springframework.data.jpa.repository.Query("SELECT SUM(fcr.qtyNowPassed) FROM FinalCumulativeResults fcr WHERE fcr.createdAt >= :date")
    Long sumTotalQtyNowPassedLast30Days(
            @org.springframework.data.repository.query.Param("date") java.time.LocalDateTime date);

    @org.springframework.data.jpa.repository.Query("SELECT SUM(fcr.qtyNowRejected), SUM(fcr.qtyNowOffered) FROM FinalCumulativeResults fcr WHERE fcr.createdAt >= :date")
    List<Object[]> sumFinalRejectionLast30Days(
            @org.springframework.data.repository.query.Param("date") java.time.LocalDateTime date);

    @Query(value = """
                SELECT
                    SUM(COALESCE(fcr.qty_now_rejected, 0)),
                    SUM(COALESCE(fcr.qty_now_offered, 0))
                FROM final_cumulative_results fcr
                LEFT JOIN inspection_calls ic ON fcr.inspection_call_no = ic.ic_number
                LEFT JOIN po_header ph ON ic.po_no = ph.po_no
                WHERE (CASE WHEN fcr.date_of_inspection IS NOT NULL THEN DATE(fcr.date_of_inspection) ELSE DATE(fcr.created_at) END) BETWEEN :startDate AND :endDate
                AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR ic.place_of_inspection = :vendorPlantCode)
                AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
            """, nativeQuery = true)
    List<Object[]> sumFinalRejectionWithFilters(
            @org.springframework.data.repository.query.Param("startDate") java.time.LocalDate startDate,
            @org.springframework.data.repository.query.Param("endDate") java.time.LocalDate endDate,
            @org.springframework.data.repository.query.Param("vendorPlantCode") String vendorPlantCode,
            @org.springframework.data.repository.query.Param("zonalRailway") String zonalRailway);

    @Query("""
             SELECT
                 SUM(f.qtyNowPassed),
                 SUM(f.qtyNowRejected)
             FROM FinalCumulativeResults f
             WHERE f.inspectionCallNo IN :callNos
            """)
    List<Object[]> findFinalInspectionQty(@Param("callNos") List<String> callNos);

    @Query("""
             SELECT
                 f.inspectionCallNo,
                 SUM(f.qtyNowPassed),
                 SUM(f.qtyNowRejected)
             FROM FinalCumulativeResults f
             WHERE f.inspectionCallNo IN :callNos
             GROUP BY f.inspectionCallNo
            """)
    List<Object[]> findFinalInspectionQtyBatched(@Param("callNos") List<String> callNos);

    @Query("SELECT COALESCE(SUM(f.qtyNowPassed), 0), COALESCE(SUM(f.qtyNowRejected), 0) FROM FinalCumulativeResults f")
    List<Object[]> sumFinalAcceptedAndRejected();

    @Query(value = """
                SELECT
                    SUM(CASE WHEN LOWER(COALESCE(pi.uom, 'nos')) IN ('mt', 'mts', 'mts.', 'metric ton')
                             THEN 0
                             ELSE COALESCE(f.qty_now_passed, 0) END),
                    SUM(COALESCE(f.qty_now_rejected, 0)),
                    SUM(CASE WHEN LOWER(COALESCE(pi.uom, 'nos')) IN ('mt', 'mts', 'mts.', 'metric ton')
                             THEN CASE WHEN COALESCE(f.qty_now_passed, 0) > 500 THEN COALESCE(f.qty_now_passed, 0) * 1.088 / 1000 ELSE COALESCE(f.qty_now_passed, 0) END
                             ELSE 0.0 END)
                FROM inspection_calls ic
                INNER JOIN po_header ph ON ic.po_no = ph.po_no
                LEFT JOIN po_item pi ON pi.po_header_id = ph.id AND (pi.item_sr_no = SUBSTRING_INDEX(ic.po_serial_no, '/', -1) OR pi.item_sr_no = ic.po_serial_no)
                INNER JOIN final_cumulative_results f ON f.inspection_call_no = ic.ic_number
                INNER JOIN (
                    SELECT w.REQUESTID, w.STATUS, w.CREATEDDATE
                    FROM WORKFLOW_TRANSITION w
                    INNER JOIN (
                        SELECT REQUESTID, MAX(WORKFLOWTRANSITIONID) AS max_id
                        FROM WORKFLOW_TRANSITION
                        GROUP BY REQUESTID
                    ) latest ON w.REQUESTID = latest.REQUESTID AND w.WORKFLOWTRANSITIONID = latest.max_id
                ) wf ON wf.REQUESTID = ic.ic_number
                LEFT JOIN (SELECT call_no, MAX(certificate_no) AS cert_no FROM inspection_complete_details GROUP BY call_no) icd ON icd.call_no = ic.ic_number
                LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM FINAL_IC_EDIT GROUP BY ic_number) ied
                       ON ied.ic_no = COALESCE(icd.cert_no, ic.ic_number) COLLATE utf8mb4_unicode_ci
                WHERE (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR ic.place_of_inspection = :vendorPlantCode)
                AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
                AND wf.STATUS = 'SEND_CALL_TO_IBS'
                AND DATE(COALESCE(ied.ic_dt, wf.CREATEDDATE)) BETWEEN :startDate AND :endDate
            """, nativeQuery = true)
    List<Object[]> sumFinalAcceptedAndRejectedRevisedLogic(
            @Param("startDate") java.time.LocalDate startDate,
            @Param("endDate") java.time.LocalDate endDate,
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway);

    /*
     * @Query(value = """
     * 
     * SELECT
     * ph.case_no AS caseNumber,
     * 
     * DATE(ic.created_at) AS callDate,
     * 
     * ic.place_of_inspection AS placeOfInspection,
     * 
     * CAST(um.employee_code AS CHAR) AS ieEmployeeNumber,
     * 
     * 'IC Generated' AS callStatus,
     * 
     * ic.po_serial_no AS poItemSerialNumber,
     * 
     * CAST(f.book_no AS CHAR) AS bkNumber,
     * 
     * CAST(f.set_no AS CHAR) AS setNumber,
     * 
     * DATE(f.created_at) AS icDate,
     * 
     * COALESCE(fr.qty_now_offered,0)
     * AS quantityOffered,
     * 
     * COALESCE(fr.qty_now_passed,0)
     * AS quantityPassed,
     * 
     * COALESCE(fr.qty_now_rejected,0)
     * AS quantityRejected,
     * ic.ic_number AS callNo
     * 
     * FROM final_ic_edit f
     * 
     * INNER JOIN inspection_calls ic
     * ON ic.ic_number =
     * SUBSTRING_INDEX(
     * SUBSTRING_INDEX(f.ic_number,'/',2),
     * '/',
     * -1
     * )
     * 
     * INNER JOIN po_header ph
     * ON ph.po_no = ic.po_no
     * 
     * INNER JOIN user_master um
     * ON um.userid = f.created_by
     * 
     * LEFT JOIN final_cumulative_results fr
     * ON fr.inspection_call_no = ic.ic_number
     * 
     * LEFT JOIN ibs_call_registration icr
     * ON icr.call_number = ic.ic_number
     * 
     * WHERE icr.call_number IS NULL
     * OR icr.status = 'Failed'
     * 
     * """,
     * nativeQuery = true)
     * List<Object[]> getFinalInspectionCalls();
     */

    @Query(value = """
            SELECT
                COALESCE(ph.case_no, '')                                AS caseNumber,
                DATE(ic.created_at)                                     AS callDate,
                COALESCE(ic.place_of_inspection, '')                    AS placeOfInspection,
                COALESCE(pm.ibs_vendor_code, ic.place_of_inspection)    AS ibsManufacturedCode,
                CAST(COALESCE(
                    NULLIF(TRIM(um_f.employee_code), ''),
                    NULLIF(TRIM(CAST(um_f.rites_employee_code AS CHAR)), '')
                ) AS CHAR)                                              AS ieEmployeeNumber,
                'A'                                                     AS callStatus,
                'F'                                                     AS typeOfCall,
                (CASE 
                    WHEN ic.po_no LIKE '%/%' AND SUBSTRING_INDEX(ic.po_no, '/', -1) <> '' THEN SUBSTRING_INDEX(ic.po_no, '/', -1)
                    WHEN ic.po_serial_no IS NOT NULL AND TRIM(ic.po_serial_no) <> '' THEN TRIM(ic.po_serial_no)
                    ELSE '1'
                END)                                                    AS poItemSerialNumber,
                CAST(COALESCE(f.book_no, '') AS CHAR)                   AS bkNumber,
                CAST(COALESCE(f.set_no, '') AS CHAR)                    AS setNumber,
                DATE(f.created_at)                                      AS icDate,
                COALESCE(fr.offered_qty, 0)                             AS quantityOffered,
                COALESCE(fr.total_accepted, 0)                          AS quantityPassed,
                COALESCE(fr.total_rejected, 0)                          AS quantityRejected,
                ic.ic_number                                            AS callNo,
                (CASE WHEN f.ic_number LIKE '%/%' THEN f.ic_number ELSE NULLIF(f.ic_number, '') END) AS callNumber,
                0.0                                                     AS cancelCharges,
                0.0                                                     AS rejectCharges,
                COALESCE(NULLIF(TRIM(wt_latest.rio), ''), '')           AS plantRio
            FROM inspection_calls ic
            LEFT JOIN final_ic_edit f
                   ON CONVERT(f.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(SUBSTRING_INDEX(SUBSTRING_INDEX(f.ic_number, '/', 2), '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(SUBSTRING_INDEX(f.ic_number, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(f.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(ic.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%')
            LEFT JOIN (
                SELECT icd1.call_no, icd1.certificate_no, icd1.created_on
                FROM inspection_complete_details icd1
                INNER JOIN (
                    SELECT call_no, MAX(id) AS max_id
                    FROM inspection_complete_details
                    GROUP BY call_no
                ) latest_icd ON icd1.id = latest_icd.max_id
            ) icd ON CONVERT(icd.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN po_header ph
                   ON CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = 
                      CONVERT((CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN sarthi_ibs_poi_mapping pm
                   ON CONVERT(pm.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.place_of_inspection USING utf8mb4) COLLATE utf8mb4_unicode_ci
                  AND pm.product_type = 'erc'
            LEFT JOIN (
                SELECT wt1.requestid, wt1.status, wt1.action, wt1.job_status, wt1.createdby, wt1.assigned_to_user, wt1.rio
                FROM workflow_transition wt1
                INNER JOIN (
                    SELECT requestid, MAX(workflowtransitionid) AS max_wt_id
                    FROM workflow_transition
                    GROUP BY requestid
                ) latest_wt ON wt1.workflowtransitionid = latest_wt.max_wt_id
            ) wt_latest
                   ON CONVERT(wt_latest.requestid USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR (f.ic_number IS NOT NULL AND CONVERT(wt_latest.requestid USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(f.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci)
            LEFT JOIN user_master um_f
                   ON CONVERT(um_f.userid USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(f.created_by USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(um_f.employee_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(f.created_by USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (
                SELECT 
                    fr_sub.inspection_call_no,
                    SUM(COALESCE(fr_sub.qty_now_offered, 0)) AS offered_qty,
                    SUM(COALESCE(fr_sub.qty_now_passed, 0)) AS total_accepted,
                    SUM(COALESCE(fr_sub.qty_now_rejected, 0)) AS total_rejected
                FROM final_cumulative_results fr_sub
                GROUP BY fr_sub.inspection_call_no
            ) fr ON CONVERT(fr.inspection_call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (
                SELECT icr1.*
                FROM ibs_call_registration icr1
                INNER JOIN (
                    SELECT call_number, MAX(version) AS max_version
                    FROM ibs_call_registration
                    GROUP BY call_number
                ) latest ON CONVERT(latest.call_number USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(icr1.call_number USING utf8mb4) COLLATE utf8mb4_unicode_ci
                       AND latest.max_version = icr1.version
            ) icr ON CONVERT(icr.call_number USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci
            WHERE (
                UPPER(COALESCE(ic.type_of_call, '')) LIKE '%FINAL%' 
                OR UPPER(COALESCE(ic.type_of_call, '')) = 'F' 
                OR UPPER(COALESCE(ic.ic_number, '')) LIKE 'EF%'
            )
            AND (
                UPPER(COALESCE(wt_latest.status, '')) LIKE '%SEND_CALL_TO_IBS%'
                OR UPPER(COALESCE(wt_latest.action, '')) LIKE '%SEND_CALL_TO_IBS%'
                OR UPPER(COALESCE(wt_latest.status, '')) LIKE '%SENT_TO_IBS%'
                OR UPPER(COALESCE(wt_latest.action, '')) LIKE '%SENT_TO_IBS%'
                OR UPPER(COALESCE(wt_latest.action, '')) LIKE '%SEND CALL TO IBS%'
            )
            AND (
                icr.call_number IS NULL
                OR UPPER(icr.status) = 'FAILED'
            )
            GROUP BY
                ph.case_no,
                ic.created_at,
                ic.place_of_inspection,
                pm.ibs_vendor_code,
                um_f.employee_code,
                um_f.rites_employee_code,
                f.created_by,
                ic.po_no,
                ic.po_serial_no,
                f.book_no,
                f.set_no,
                f.created_at,
                icd.created_on,
                ic.updated_at,
                ic.ic_number,
                f.ic_number,
                fr.offered_qty,
                fr.total_accepted,
                fr.total_rejected,
                wt_latest.rio,
                ic.id
            """, nativeQuery = true)
    List<Object[]> getFinalInspectionCalls();

    @Query(value = """

            SELECT
                COALESCE(ph.case_no, '')                                AS caseNumber,
                DATE(ic.created_at)                                     AS callDate,
                COALESCE(ic.place_of_inspection, '')                    AS placeOfInspection,
                COALESCE(pm.ibs_vendor_code, ic.place_of_inspection)    AS ibsManufacturedCode,
                CAST(COALESCE(
                    NULLIF(TRIM(um_f.employee_code), ''),
                    NULLIF(TRIM(CAST(um_f.rites_employee_code AS CHAR)), ''),
                    NULLIF(TRIM(COALESCE(um_cert.employee_code, um_cert2.employee_code)), ''),
                    NULLIF(TRIM(CAST(COALESCE(um_cert.rites_employee_code, um_cert2.rites_employee_code) AS CHAR)), ''),
                    NULLIF(TRIM(um_assigned.employee_code), ''),
                    NULLIF(TRIM(CAST(um_assigned.rites_employee_code AS CHAR)), ''),
                    NULLIF(TRIM(um_wt.employee_code), ''),
                    NULLIF(TRIM(CAST(um_wt.rites_employee_code AS CHAR)), ''),
                    NULLIF(TRIM(um_ic.employee_code), ''),
                    NULLIF(TRIM(CAST(um_ic.rites_employee_code AS CHAR)), '')
                ) AS CHAR)                                              AS ieEmployeeNumber,
                'A'                                                     AS callStatus,
                'F'                                                     AS typeOfCall,
                (CASE 
                    WHEN ic.po_no LIKE '%/%' AND SUBSTRING_INDEX(ic.po_no, '/', -1) <> '' THEN SUBSTRING_INDEX(ic.po_no, '/', -1)
                    WHEN ic.po_serial_no IS NOT NULL AND TRIM(ic.po_serial_no) <> '' THEN TRIM(ic.po_serial_no)
                    ELSE '1'
                END)                                                    AS poItemSerialNumber,
                CAST(COALESCE(f.book_no, '') AS CHAR)                   AS bkNumber,
                CAST(COALESCE(f.set_no, '') AS CHAR)                    AS setNumber,
                DATE(f.created_at)                                      AS icDate,
                -- Quantities as printed on the IC (final_ic_edit QTY_NOW_*, Nos, may be edited by the IE);
                -- when the IC has no number there, the inspection results as before
                COALESCE(
                    (CASE WHEN REPLACE(TRIM(f.qty_now_offered), ',', '') REGEXP '^[0-9]+([.][0-9]+)?$'
                          THEN CAST(REPLACE(TRIM(f.qty_now_offered), ',', '') AS DECIMAL(18,3)) END),
                    fr.offered_qty,
                    0
                ) AS quantityOffered,
                COALESCE(
                    (CASE WHEN REPLACE(TRIM(f.qty_now_passed), ',', '') REGEXP '^[0-9]+([.][0-9]+)?$'
                          THEN CAST(REPLACE(TRIM(f.qty_now_passed), ',', '') AS DECIMAL(18,3)) END),
                    NULLIF(fr.total_accepted, 0),
                    (SELECT fid.total_accepted_qty FROM final_inspection_details fid WHERE fid.ic_id = ic.id ORDER BY fid.id DESC LIMIT 1),
                    (SELECT COALESCE(fid.total_offered_qty, icd_sub.call_qty) FROM inspection_call_details icd_sub LEFT JOIN final_inspection_details fid ON fid.ic_id = ic.id WHERE icd_sub.inspection_call_no = ic.ic_number ORDER BY icd_sub.id DESC LIMIT 1),
                    0
                ) AS quantityPassed,
                COALESCE(
                    (CASE WHEN REPLACE(TRIM(f.qty_now_rejected), ',', '') REGEXP '^[0-9]+([.][0-9]+)?$'
                          THEN CAST(REPLACE(TRIM(f.qty_now_rejected), ',', '') AS DECIMAL(18,3)) END),
                    NULLIF(fr.total_rejected, 0),
                    (SELECT fid.total_rejected_qty FROM final_inspection_details fid WHERE fid.ic_id = ic.id ORDER BY fid.id DESC LIMIT 1),
                    0
                ) AS quantityRejected,
                ic.ic_number                                            AS callNo,
                (CASE WHEN f.ic_number LIKE '%/%' THEN f.ic_number ELSE NULLIF(f.ic_number, '') END) AS callNumber,
                0.0                                                     AS cancelCharges,
                0.0                                                     AS rejectCharges,
                COALESCE(NULLIF(TRIM(COALESCE(wt_latest.rio, wt_b.rio)), ''), '')           AS plantRio
            FROM inspection_calls ic
            LEFT JOIN (
                SELECT e.*, k.call_key
                FROM final_ic_edit e
                JOIN (
                    SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_key, id FROM final_ic_edit
                    UNION SELECT CONVERT(SUBSTRING_INDEX(SUBSTRING_INDEX(ic_number, '/', 2), '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci, id FROM final_ic_edit WHERE ic_number LIKE '%/%'
                    UNION SELECT CONVERT(SUBSTRING_INDEX(ic_number, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci, id FROM final_ic_edit WHERE ic_number LIKE '%/%'
                ) k ON k.id = e.id
            ) f ON f.call_key = ic.ic_number
            LEFT JOIN (
                SELECT icd1.call_no, icd1.certificate_no, icd1.created_on
                FROM inspection_complete_details icd1
                INNER JOIN (
                    SELECT call_no, MAX(id) AS max_id
                    FROM inspection_complete_details
                    WHERE call_no IN (:callNumbers)
                    GROUP BY call_no
                ) latest_icd ON icd1.id = latest_icd.max_id
            ) icd ON icd.call_no = ic.ic_number
            LEFT JOIN po_header ph
                   ON ph.po_no = 
                      CONVERT((CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN sarthi_ibs_poi_mapping pm
                   ON pm.poi_code = ic.place_of_inspection
                  AND pm.product_type = 'erc'
            LEFT JOIN (
                SELECT wt1.requestid, wt1.assigned_to_user, wt1.createdby, wt1.status, wt1.action, wt1.rio
                FROM workflow_transition wt1
                INNER JOIN (
                    SELECT requestid, MAX(workflowtransitionid) AS max_wt_id
                    FROM workflow_transition
                    WHERE requestid IN (:callNumbers)
                    GROUP BY requestid
                ) latest_wt ON wt1.workflowtransitionid = latest_wt.max_wt_id
            ) wt_latest
                   ON wt_latest.requestid = ic.ic_number
            LEFT JOIN (
                SELECT wt1.requestid, wt1.assigned_to_user, wt1.createdby, wt1.status, wt1.action, wt1.rio
                FROM workflow_transition wt1
                INNER JOIN (
                    SELECT requestid, MAX(workflowtransitionid) AS max_wt_id
                    FROM workflow_transition
                    WHERE requestid IN (:callNumbers)
                    GROUP BY requestid
                ) latest_wt ON wt1.workflowtransitionid = latest_wt.max_wt_id
            ) wt_b
                   ON wt_latest.requestid IS NULL AND f.ic_number IS NOT NULL AND wt_b.requestid = CONVERT(f.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN user_master um_f
                   ON CONVERT(um_f.userid USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(f.created_by USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR um_f.employee_code = CONVERT(f.created_by USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN user_master um_cert
                   ON um_cert.short_name = CONVERT(SUBSTRING_INDEX(f.ic_number, '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN user_master um_cert2
                   ON um_cert.userid IS NULL AND um_cert2.short_name = CONVERT(SUBSTRING_INDEX(icd.certificate_no, '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN user_master um_assigned
                   ON CONVERT(um_assigned.userid USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(CAST(COALESCE(wt_latest.assigned_to_user, wt_b.assigned_to_user) AS CHAR) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR um_assigned.employee_code = CONVERT(CAST(COALESCE(wt_latest.assigned_to_user, wt_b.assigned_to_user) AS CHAR) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN user_master um_wt
                   ON CONVERT(um_wt.userid USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(CAST(COALESCE(wt_latest.createdby, wt_b.createdby) AS CHAR) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR um_wt.employee_code = CONVERT(CAST(COALESCE(wt_latest.createdby, wt_b.createdby) AS CHAR) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN user_master um_ic
                   ON CONVERT(um_ic.userid USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(CAST(ic.created_by AS CHAR) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR um_ic.employee_code = CONVERT(CAST(ic.created_by AS CHAR) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (
                SELECT 
                    fr_sub.inspection_call_no,
                    SUM(COALESCE(fr_sub.qty_now_offered, 0)) AS offered_qty,
                    SUM(COALESCE(fr_sub.qty_now_passed, 0)) AS total_accepted,
                    SUM(COALESCE(fr_sub.qty_now_rejected, 0)) AS total_rejected
                FROM final_cumulative_results fr_sub
                GROUP BY fr_sub.inspection_call_no
            ) fr ON fr.inspection_call_no = ic.ic_number
                 OR (f.ic_number IS NOT NULL AND fr.inspection_call_no = CONVERT(f.ic_number USING utf8mb4) COLLATE utf8mb4_unicode_ci)
            WHERE ic.ic_number IN (:callNumbers)
              AND (ic.ic_number LIKE 'EF%' OR UPPER(COALESCE(ic.type_of_call, '')) LIKE '%FINAL%' OR UPPER(COALESCE(ic.type_of_call, '')) = 'F' OR f.ic_number IS NOT NULL)
            GROUP BY
                ph.case_no,
                ic.created_at,
                ic.place_of_inspection,
                pm.ibs_vendor_code,
                um_f.employee_code,
                um_f.rites_employee_code,
                um_cert.employee_code, um_cert2.employee_code,
                um_cert.rites_employee_code, um_cert2.rites_employee_code,
                um_assigned.employee_code,
                um_assigned.rites_employee_code,
                um_wt.employee_code,
                um_wt.rites_employee_code,
                um_ic.employee_code,
                um_ic.rites_employee_code,
                f.created_by,
                ic.po_no,
                ic.po_serial_no,
                f.book_no,
                f.set_no,
                f.created_at,
                icd.created_on,
                ic.updated_at,
                ic.ic_number,
                f.ic_number,
                fr.offered_qty,
                fr.total_accepted,
                fr.total_rejected,
                f.qty_now_offered,
                f.qty_now_passed,
                f.qty_now_rejected,
                wt_latest.rio, wt_b.rio,
                ic.id
""", nativeQuery = true)
    List<Object[]> getFinalCompletedInspectionCalls(@Param("callNumbers") java.util.Collection<String> callNumbers);

    @Query(value = """
                SELECT
                    inspection_call_no,
                    qty_now_offered,
                    qty_now_passed
                FROM final_cumulative_results
                WHERE inspection_call_no IN (:callNos)
            """, nativeQuery = true)
    List<Object[]> findFinalSummaryByCallNos(@Param("callNos") List<String> callNos);

    /** Bulk fetch: SUM(qty_now_passed) per inspection_call_no for a list of Final call numbers */
    @Query(value = """
        SELECT f.inspection_call_no, COALESCE(SUM(f.qty_now_passed), 0)
        FROM final_cumulative_results f
        WHERE f.inspection_call_no IN :icNumbers
        GROUP BY f.inspection_call_no
        """, nativeQuery = true)
    List<Object[]> sumAcceptedQtyByIcNumbers(@Param("icNumbers") List<String> icNumbers);

    @Query(value = """
        SELECT
            DATE_FORMAT(IFNULL(f.date_of_inspection, f.created_at), '%b-%y') AS Month_Year,
            SUM(COALESCE(f.qty_now_rejected, 0)) AS Total_Rejected,
            SUM(COALESCE(f.qty_now_offered, 0)) AS Total_Offered
        FROM final_cumulative_results f
        WHERE IFNULL(f.date_of_inspection, f.created_at) BETWEEN :startDate AND :endDate
        GROUP BY
            YEAR(IFNULL(f.date_of_inspection, f.created_at)),
            MONTH(IFNULL(f.date_of_inspection, f.created_at)),
            Month_Year
        ORDER BY MIN(IFNULL(f.date_of_inspection, f.created_at)) ASC
        """, nativeQuery = true)
    List<Object[]> findMonthlyFinalRejectionTrend(
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);

    @Query(value = """
        SELECT COALESCE(SUM(fcr.qty_now_rejected), 0)
        FROM final_cumulative_results fcr
        LEFT JOIN inspection_calls ic ON fcr.inspection_call_no = ic.ic_number
        WHERE ic.place_of_inspection = :poiCode
          AND DATE(COALESCE(fcr.date_of_inspection, fcr.created_at)) <= :toDate
    """, nativeQuery = true)
    Long sumRejectedByPoiUpToDate(@Param("poiCode") String poiCode,
                                   @Param("toDate") LocalDate toDate);

    @Query(value = """
        SELECT
            fcr.date_of_inspection                                        AS entryDate,
            COALESCE(SUM(fcr.qty_now_rejected), 0)                       AS rejectedQty,
            MAX(COALESCE(um.full_name, um.short_name, um.employee_code)) AS ieName
        FROM final_cumulative_results fcr
        JOIN inspection_calls ic ON fcr.inspection_call_no = ic.ic_number
        LEFT JOIN user_master um ON um.userid = fcr.created_by
        WHERE ic.place_of_inspection = :poiCode
        GROUP BY fcr.date_of_inspection
        ORDER BY fcr.date_of_inspection DESC
    """, nativeQuery = true)
    List<Object[]> findFinalRejectionRowsByPoiCode(@Param("poiCode") String poiCode);



    @Query(value = """
        SELECT ic.place_of_inspection AS poiCode,
               COALESCE(SUM(fcr.qty_now_rejected), 0) AS totalRejected
        FROM final_cumulative_results fcr
        JOIN inspection_calls ic ON fcr.inspection_call_no = ic.ic_number
        WHERE ic.place_of_inspection IS NOT NULL
        GROUP BY ic.place_of_inspection
    """, nativeQuery = true)
    List<Object[]> sumFinalRejectedGroupByPoi();

    /** Final rejections per place of inspection, inspected between the two dates (Railway Board date filter) */
    @Query(value = """
        SELECT ic.place_of_inspection AS poiCode,
               COALESCE(SUM(fcr.qty_now_rejected), 0) AS totalRejected
        FROM final_cumulative_results fcr
        JOIN inspection_calls ic ON fcr.inspection_call_no = ic.ic_number
        WHERE ic.place_of_inspection IS NOT NULL
          AND fcr.date_of_inspection BETWEEN :fromDate AND :toDate
        GROUP BY ic.place_of_inspection
    """, nativeQuery = true)
    List<Object[]> sumFinalRejectedGroupByPoiBetween(@org.springframework.data.repository.query.Param("fromDate") java.time.LocalDate fromDate,
                                                     @org.springframework.data.repository.query.Param("toDate") java.time.LocalDate toDate);

    @Query(value = """
        SELECT DISTINCT fcr.inspection_call_no
        FROM final_cumulative_results fcr
        JOIN inspection_calls ic ON fcr.inspection_call_no = ic.ic_number
        WHERE ic.place_of_inspection = :poiCode
          AND fcr.date_of_inspection = :date
    """, nativeQuery = true)
    List<String> findCallNosByPoiAndDate(
            @Param("poiCode") String poiCode,
            @Param("date") java.time.LocalDate date);

}