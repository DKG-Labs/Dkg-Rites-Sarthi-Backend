package com.sarthi.repository.rawmaterial;

import com.sarthi.dto.InspectionDataDto;
import com.sarthi.dto.reports.InspectionCallsReportDto;
import com.sarthi.entity.rawmaterial.InspectionCall;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository for InspectionCall entity.
 * Provides CRUD operations and custom queries for inspection calls.
 */
@Repository
public interface InspectionCallRepository extends JpaRepository<InspectionCall, Integer> {
    List<InspectionCall> findByPoSerialNo(String poSerialNo);

    /* ==================== Find by IC Number ==================== */

    Optional<InspectionCall> findByIcNumber(String icNumber);

    Optional<InspectionCall> findFirstByIcNumber(String icNumber);

    Optional<InspectionCall> findFirstById(Long id);

    List<InspectionCall> findByIcNumberContaining(String icNumber);

    /**
     * Batch fetch inspection calls by IC numbers (for performance optimization)
     */
    List<InspectionCall> findByIcNumberIn(List<String> icNumbers);

    /* ==================== Find by Status ==================== */

    List<InspectionCall> findByStatusIgnoreCaseOrderByCreatedAtDesc(String status);

    List<InspectionCall> findByStatusInOrderByCreatedAtDesc(List<String> statuses);

    @Query("SELECT DISTINCT ic.icNumber FROM InspectionCall ic WHERE UPPER(COALESCE(ic.status, '')) LIKE '%SEND_CALL_TO_IBS%' OR UPPER(COALESCE(ic.status, '')) LIKE '%SENT_TO_IBS%'")
    List<String> findPendingIbsCallNumbers();

    @Query("SELECT DISTINCT wt.requestId FROM WorkflowTransition wt WHERE UPPER(COALESCE(wt.status, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS') OR UPPER(COALESCE(wt.action, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'SEND CALL TO IBS')")
    List<String> findPendingWorkflowCallNumbers();

    /* ==================== Find by Type of Call ==================== */

    List<InspectionCall> findByTypeOfCallOrderByCreatedAtDesc(String typeOfCall);

    List<InspectionCall> findByTypeOfCallAndStatusIgnoreCaseOrderByCreatedAtDesc(
            String typeOfCall, String status);

    List<InspectionCall> findByPoNoOrderByCreatedAtDesc(String poNo);

    @Query("SELECT ic.icNumber, ic.poSerialNo FROM InspectionCall ic WHERE ic.poNo = :poNo")
    List<Object[]> findIcNumbersAndSerialNumbersByPoNo(@Param("poNo") String poNo);

    @Query(value = """
            SELECT ic.ic_number 
            FROM inspection_calls ic 
            WHERE (
                ic.po_no = :poNo 
                OR ic.po_no LIKE CONCAT('%', :poNo, '%')
            )
              AND (
                  ic.type_of_call = 'Final' 
                  OR ic.ic_number LIKE 'EF-%' 
                  OR ic.ic_number LIKE 'RPF-%' 
                  OR ic.ic_number LIKE '%/F%'
              )
              AND (
                  :currentCallId IS NULL 
                  OR :currentCallId = 0 
                  OR ic.id != :currentCallId
              )
              AND (
                  :createdAt IS NULL OR ic.created_at < :createdAt
              )
              AND (
                  :serialNo IS NULL 
                  OR :serialNo = '' 
                  OR ic.po_serial_no = :serialNo
                  OR ic.po_serial_no LIKE CONCAT('%/', :serialNo)
                  OR ic.po_serial_no LIKE CONCAT('%/', LPAD(:serialNo, 3, '0'))
                  OR ic.po_serial_no LIKE CONCAT('%/ ', :serialNo)
                  OR ic.po_serial_no LIKE CONCAT('%/ ', LPAD(:serialNo, 3, '0'))
              )
            """, nativeQuery = true)
    List<String> findPreviousCallNumbersByPoAndSerial(
            @Param("poNo") String poNo,
            @Param("serialNo") String serialNo,
            @Param("currentCallId") Long currentCallId,
            @Param("createdAt") LocalDateTime createdAt);

    /* ==================== Find by Company ==================== */

    List<InspectionCall> findByCompanyNameContainingIgnoreCaseOrderByCreatedAtDesc(String companyName);

    /* ==================== Find by Vendor ID ==================== */

    @EntityGraph(attributePaths = {"rmInspectionDetails", "processInspectionDetails", "finalInspectionDetails"})
    List<InspectionCall> findByVendorIdOrderByCreatedAtDesc(String vendorId);

    /** Same as above for several spellings of one vendor code (e.g. ":1084223" and "1084223"). */
    @EntityGraph(attributePaths = {"rmInspectionDetails", "processInspectionDetails", "finalInspectionDetails"})
    List<InspectionCall> findByVendorIdInOrderByCreatedAtDesc(java.util.Collection<String> vendorIds);

    /* ==================== Custom Queries ==================== */

    /**
     * Find all Raw Material inspection calls with details eagerly loaded
     */
    @Query("SELECT DISTINCT ic FROM InspectionCall ic " +
            "LEFT JOIN FETCH ic.rmInspectionDetails " +
            "WHERE ic.typeOfCall = 'Raw Material' " +
            "ORDER BY ic.createdAt DESC")
    List<InspectionCall> findAllRawMaterialCallsWithDetails();

    /**
     * Find Raw Material calls by status with details
     */
    @Query("SELECT DISTINCT ic FROM InspectionCall ic " +
            "LEFT JOIN FETCH ic.rmInspectionDetails " +
            "WHERE ic.typeOfCall = 'Raw Material' AND UPPER(ic.status) = UPPER(:status) " +
            "ORDER BY ic.createdAt DESC")
    List<InspectionCall> findRawMaterialCallsByStatusWithDetails(@Param("status") String status);

    /**
     * Count calls by status and type
     */
    @Query("SELECT COUNT(ic) FROM InspectionCall ic " +
            "WHERE ic.typeOfCall = :type AND UPPER(ic.status) = UPPER(:status)")
    long countByTypeAndStatus(@Param("type") String type, @Param("status") String status);

    /**
     * Count calls by type
     */
    @Query("SELECT COUNT(ic) FROM InspectionCall ic WHERE ic.typeOfCall = :type")
    long countByTypeOfCall(@Param("type") String type);

    /**
     * Count calls by type and created date (for daily sequence)
     * Counts ICs created on a specific date for a given type
     */
    @Query("SELECT COUNT(ic) FROM InspectionCall ic " +
            "WHERE ic.typeOfCall = :type " +
            "AND FUNCTION('DATE', ic.createdAt) = :date")
    long countByTypeOfCallAndCreatedDate(@Param("type") String type, @Param("date") java.time.LocalDate date);

    /**
     * Check if IC number exists
     */
    boolean existsByIcNumber(String icNumber);

    @Query("""
            SELECT new com.sarthi.dto.InspectionDataDto(
                ic.icNumber,
                ic.poNo,
                ic.poSerialNo,
                ic.vendorId,
                ic.typeOfCall,
                ic.desiredInspectionDate,
                ic.placeOfInspection,
                ic.unitAddress,
                ic.companyName,
                pi.deliveryDate,
                pi.extendedDeliveryDate
            )
            FROM InspectionCall ic
            JOIN PoHeader ph ON ic.poNo = ph.poNo
            JOIN ph.items pi ON ic.poSerialNo LIKE CONCAT('%/', pi.itemSrNo)
            WHERE ic.icNumber IN :icNumbers
            """)
    List<InspectionDataDto> findLiteByIcNumberIn(
            @Param("icNumbers") List<String> icNumbers);

    // IE pending-calls display helpers (read-only)
    @Query("SELECT ic.icNumber, ic.ercType FROM InspectionCall ic WHERE ic.icNumber IN :icNumbers")
    List<Object[]> findErcTypeByIcNumberIn(@Param("icNumbers") List<String> icNumbers);

    @Query("SELECT ic.icNumber, d.heatNumbers, d.totalOfferedQtyMt, d.unitOfMeasurement, d.offeredQtyErc FROM RmInspectionDetails d JOIN d.inspectionCall ic WHERE ic.icNumber IN :icNumbers")
    List<Object[]> findRmPendingDetailsByIcNumberIn(@Param("icNumbers") List<String> icNumbers);

    @Query("SELECT ic.icNumber, p.lotNumber, p.offeredQty FROM ProcessInspectionDetails p JOIN p.inspectionCall ic WHERE ic.icNumber IN :icNumbers ORDER BY p.id")
    List<Object[]> findProcessLotsByIcNumberIn(@Param("icNumbers") List<String> icNumbers);

    @Query("SELECT ic.icNumber, l.lotNumber, l.offeredQty FROM FinalInspectionLotDetails l, FinalInspectionDetails f JOIN f.inspectionCall ic WHERE l.finalDetailId = f.id AND ic.icNumber IN :icNumbers ORDER BY l.id")
    List<Object[]> findFinalLotsByIcNumberIn(@Param("icNumbers") List<String> icNumbers);

    // @Query("SELECT ic.icNumber FROM InspectionCall ic WHERE ic.poSerialNo =
    // :poSerialNo")
    // List<String> findCallNumbersByPoNo(@Param("poSerialNo") String poSerialNo);

    @Query("""
            SELECT ic.icNumber
            FROM InspectionCall ic
            WHERE ic.poSerialNo LIKE CONCAT('%/', :poSerialNo)
            """)
    List<String> findCallNumbersByPoNo(@Param("poSerialNo") String poSerialNo);

    @Query("""
            SELECT ic.icNumber
            FROM InspectionCall ic
            WHERE (
                (:companyName IS NOT NULL AND :companyName != '' AND (ic.companyName = :companyName OR UPPER(ic.companyName) = UPPER(:companyName)))
                OR (:vendorId IS NOT NULL AND :vendorId != '' AND ic.vendorId = :vendorId)
            )
            AND (:poNo IS NULL OR :poNo = '' OR ic.poNo = :poNo)
            AND (
                :poSerialNo IS NULL OR :poSerialNo = ''
                OR ic.poSerialNo = :poSerialNo
                OR ic.poSerialNo LIKE CONCAT('%/', :poSerialNo)
                OR ic.poSerialNo LIKE CONCAT('%/ ', :poSerialNo)
            )
            """)
    List<String> findCallNumbersByVendorAndPoAndSerial(
            @Param("companyName") String companyName,
            @Param("vendorId") String vendorId,
            @Param("poNo") String poNo,
            @Param("poSerialNo") String poSerialNo);

    @Query("""
            SELECT ic.icNumber
            FROM InspectionCall ic
            WHERE (
                :vendorId IS NULL OR :vendorId = ''
                OR ic.vendorId = :vendorId
                OR UPPER(ic.companyName) = UPPER(:vendorId)
                OR ic.companyName LIKE CONCAT('%', :vendorId, '%')
            )
            AND (
                :poSerialNo IS NULL OR :poSerialNo = ''
                OR ic.poSerialNo = :poSerialNo
                OR ic.poSerialNo LIKE CONCAT('%/', :poSerialNo)
                OR ic.poSerialNo LIKE CONCAT('%/ ', :poSerialNo)
                OR ic.poNo = :poSerialNo
            )
            """)
    List<String> findCallNumbersByVendorAndPo(
            @Param("vendorId") String vendorId,
            @Param("poSerialNo") String poSerialNo);

    @Query("""
            SELECT ic.icNumber
            FROM InspectionCall ic
            WHERE ic.poNo = :poNo
            """)
    List<String> findCallNumbersByPo(@Param("poNo") String poNo);

    @Query("""
                SELECT
                    CASE
                        WHEN SUM(r.weightOfferedMt) = 0 THEN 0.0
                        ELSE (SUM(r.weightRejectedMt) * 100.0) / SUM(r.weightOfferedMt)
                    END
                FROM InspectionCall ic
                JOIN RmHeatFinalResult r
                    ON r.inspectionCallNo = ic.icNumber
                WHERE ic.poNo = :poNo
            """)
    Double findRmRejectionPct(@Param("poNo") String poNo);

    @Query("""
                SELECT ic.poNo,
                    CASE
                        WHEN SUM(r.weightOfferedMt) = 0 THEN 0.0
                        ELSE (SUM(r.weightRejectedMt) * 100.0) / SUM(r.weightOfferedMt)
                    END
                FROM InspectionCall ic
                JOIN RmHeatFinalResult r
                    ON r.inspectionCallNo = ic.icNumber
                WHERE ic.poNo IN :poNos
                GROUP BY ic.poNo
            """)
    List<Object[]> findRmRejectionPctForPos(@Param("poNos") List<String> poNos);

    @Query("""
                SELECT ic.poNo, ic.icNumber
                FROM InspectionCall ic
                WHERE ic.poNo IN :poNos
            """)
    List<Object[]> findCallNumbersByPos(@Param("poNos") List<String> poNos);


    @Query("""
                SELECT ic.icNumber
                FROM InspectionCall ic
                WHERE ic.poNo = :poNo
                  AND ic.poSerialNo LIKE CONCAT('%/', :poSerialNo)
            """)
    List<String> findCallNosByPoAndSerial(
            @Param("poNo") String poNo,
            @Param("poSerialNo") String poSerialNo);

    @Query("""
                SELECT ic
                FROM InspectionCall ic
                WHERE ic.poSerialNo LIKE CONCAT('%/', :serialNo)
            """)
    List<InspectionCall> findBySerialNo(@Param("serialNo") String serialNo);

    @Query("""
                SELECT ic
                FROM InspectionCall ic
                WHERE ic.poNo = :poNo
                  AND ic.poSerialNo LIKE CONCAT('%/', :serialNo)
            """)
    Page<InspectionCall> findByPoNoAndSerialNo(
            @Param("poNo") String poNo,
            @Param("serialNo") String serialNo,
            Pageable pageable);

    @Query("""
                SELECT ic
                FROM InspectionCall ic
                WHERE ic.poNo = :poNo
                  AND ic.poSerialNo LIKE CONCAT('%/', :serialNo)
            """)
    List<InspectionCall> findByPoNoAndSerialNo(
            @Param("poNo") String poNo,
            @Param("serialNo") String serialNo);

    /**
     * Check if an inspection call already exists for a given PO Serial No
     *
     * @param poSerialNo - PO Serial Number to check
     * @return true if at least one inspection call exists, false otherwise
     */
    @Query("""
                SELECT CASE WHEN COUNT(ic) > 0 THEN true ELSE false END
                FROM InspectionCall ic
                WHERE ic.poSerialNo LIKE CONCAT('%/', :poSerialNo)
            """)
    boolean existsByPoSerialNo(@Param("poSerialNo") String poSerialNo);

    @Query("SELECT COUNT(ic) FROM InspectionCall ic WHERE ic.poNo = :poNo")
    long countByPoNo(@Param("poNo") String poNo);

    @Query("SELECT COUNT(ic) FROM InspectionCall ic WHERE ic.poNo = :poNo AND UPPER(ic.status) IN :statuses")
    long countByPoNoAndStatusIn(@Param("poNo") String poNo, @Param("statuses") List<String> statuses);

    /*
     *
     * @Query(value = """
     * SELECT
     * ph.rly_short_name,
     * ic.po_no,
     * ph.firm_details,
     *
     * COALESCE((
     * SELECT SUM(pi.qty)
     * FROM po_item pi
     * WHERE pi.po_header_id = ph.id
     * ),0) AS poQty,
     *
     * COALESCE((
     * SELECT SUM(r.accepted_qty_mt)
     * FROM rm_heat_final_result r
     * WHERE r.inspection_call_no IN (
     * SELECT ic2.ic_number
     * FROM inspection_calls ic2
     * WHERE ic2.po_no = ic.po_no
     * AND ic2.created_at BETWEEN :startDate AND :endDate
     * )
     * ),0) AS monthlyRm,
     *
     * COALESCE((
     * SELECT SUM(pq.INSPECTED_QTY)
     * FROM process_ie_qty pq
     * WHERE pq.REQUEST_ID IN (
     * SELECT ic2.ic_number
     * FROM inspection_calls ic2
     * WHERE ic2.po_no = ic.po_no
     * AND ic2.created_at BETWEEN :startDate AND :endDate
     * )
     * ),0) AS monthlyProcess,
     *
     * COALESCE((
     * SELECT SUM(f.qty_now_passed)
     * FROM final_cumulative_results f
     * WHERE f.inspection_call_no IN (
     * SELECT ic2.ic_number
     * FROM inspection_calls ic2
     * WHERE ic2.po_no = ic.po_no
     * AND ic2.created_at BETWEEN :startDate AND :endDate
     * )
     * ),0) AS monthlyFinal,
     *
     * COALESCE((
     * SELECT SUM(f.qty_now_passed)
     * FROM final_cumulative_results f
     * WHERE f.inspection_call_no IN (
     * SELECT ic3.ic_number
     * FROM inspection_calls ic3
     * WHERE ic3.po_no = ic.po_no
     * )
     * ),0) AS totalFinalInspected
     *
     * FROM (
     * SELECT DISTINCT po_no
     * FROM inspection_calls
     * WHERE created_at BETWEEN :startDate AND :endDate
     * ) ic
     *
     * LEFT JOIN po_header ph
     * ON ph.po_no COLLATE utf8mb4_unicode_ci = ic.po_no COLLATE utf8mb4_unicode_ci
     *
     * """,
     * countQuery = """
     * SELECT COUNT(DISTINCT po_no)
     * FROM inspection_calls
     * WHERE created_at BETWEEN :startDate AND :endDate
     * """,
     * nativeQuery = true)
     * Page<Object[]> fetchMonthlyProgress(
     *
     * @Param("startDate") LocalDate startDate,
     *
     * @Param("endDate") LocalDate endDate,
     * Pageable pageable);
     */
    @Query(value = """
            SELECT
                ph.rly_short_name,
                ic.po_no,
                ph.firm_details,

                COALESCE((
                    SELECT SUM(pi.qty)
                    FROM po_item pi
                    WHERE pi.po_header_id = ph.id
                ),0) AS poQty,

                COALESCE((
                    SELECT SUM(r.accepted_qty_mt)
                    FROM rm_heat_final_result r
                    WHERE r.inspection_call_no IN (
                        SELECT ic2.ic_number
                        FROM inspection_calls ic2
                        INNER JOIN (
                            SELECT w.REQUESTID, w.STATUS, COALESCE(CASE WHEN w.REQUESTID LIKE 'ER-%' THEN red.ic_dt WHEN w.REQUESTID LIKE 'EP-%' THEN ped.ic_dt WHEN w.REQUESTID LIKE 'EF-%' THEN fed.ic_dt END, w.CREATEDDATE) AS CREATEDDATE
                            FROM WORKFLOW_TRANSITION w
                            INNER JOIN (SELECT REQUESTID, MAX(WORKFLOWTRANSITIONID) AS max_id
                                        FROM WORKFLOW_TRANSITION GROUP BY REQUESTID) l
                              ON w.REQUESTID = l.REQUESTID AND w.WORKFLOWTRANSITIONID = l.max_id
                            LEFT JOIN (SELECT call_no, MAX(certificate_no) AS cert_no FROM inspection_complete_details GROUP BY call_no) icd ON icd.call_no = w.REQUESTID
                            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM rm_ic_edit GROUP BY ic_number) red
                                   ON red.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM PROCESS_IC_EDIT GROUP BY ic_number) ped
                                   ON ped.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM FINAL_IC_EDIT GROUP BY ic_number) fed
                                   ON fed.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                        ) wf2 ON wf2.REQUESTID = ic2.ic_number
                        WHERE ic2.po_no = ic.po_no
                          AND wf2.STATUS = 'SEND_CALL_TO_IBS'
                          AND (:startDate IS NULL OR DATE(wf2.CREATEDDATE) >= :startDate)
                          AND (:endDate IS NULL OR DATE(wf2.CREATEDDATE) <= :endDate)
                    )
                ),0) AS monthlyRm,

              COALESCE((
                                           SELECT SUM(pl.total_manufactured - pl.total_rejected)
                                           FROM process_line_final_result pl
                                           WHERE pl.inspection_call_no IN (
                                               SELECT ic2.ic_number
                                               FROM inspection_calls ic2
                                               INNER JOIN (
                                                   SELECT w.REQUESTID, w.STATUS, COALESCE(CASE WHEN w.REQUESTID LIKE 'ER-%' THEN red.ic_dt WHEN w.REQUESTID LIKE 'EP-%' THEN ped.ic_dt WHEN w.REQUESTID LIKE 'EF-%' THEN fed.ic_dt END, w.CREATEDDATE) AS CREATEDDATE
                                                   FROM WORKFLOW_TRANSITION w
                                                   INNER JOIN (SELECT REQUESTID, MAX(WORKFLOWTRANSITIONID) AS max_id
                                                               FROM WORKFLOW_TRANSITION GROUP BY REQUESTID) l
                                                     ON w.REQUESTID = l.REQUESTID AND w.WORKFLOWTRANSITIONID = l.max_id
                                                   LEFT JOIN (SELECT call_no, MAX(certificate_no) AS cert_no FROM inspection_complete_details GROUP BY call_no) icd ON icd.call_no = w.REQUESTID
                                                   LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM rm_ic_edit GROUP BY ic_number) red
                                                          ON red.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                                                   LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM PROCESS_IC_EDIT GROUP BY ic_number) ped
                                                          ON ped.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                                                   LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM FINAL_IC_EDIT GROUP BY ic_number) fed
                                                          ON fed.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                                               ) wf2 ON wf2.REQUESTID = ic2.ic_number
                                               WHERE ic2.po_no = ic.po_no
                                                 AND wf2.STATUS = 'SEND_CALL_TO_IBS'
                                                 AND (:startDate IS NULL OR DATE(wf2.CREATEDDATE) >= :startDate)
                                                 AND (:endDate IS NULL OR DATE(wf2.CREATEDDATE) <= :endDate)
                                           )
                                       ),0) AS monthlyProcess,

                COALESCE((
                    SELECT SUM(f.qty_now_passed)
                    FROM final_cumulative_results f
                    WHERE f.inspection_call_no IN (
                        SELECT ic2.ic_number
                        FROM inspection_calls ic2
                        INNER JOIN (
                            SELECT w.REQUESTID, w.STATUS, COALESCE(CASE WHEN w.REQUESTID LIKE 'ER-%' THEN red.ic_dt WHEN w.REQUESTID LIKE 'EP-%' THEN ped.ic_dt WHEN w.REQUESTID LIKE 'EF-%' THEN fed.ic_dt END, w.CREATEDDATE) AS CREATEDDATE
                            FROM WORKFLOW_TRANSITION w
                            INNER JOIN (SELECT REQUESTID, MAX(WORKFLOWTRANSITIONID) AS max_id
                                        FROM WORKFLOW_TRANSITION GROUP BY REQUESTID) l
                              ON w.REQUESTID = l.REQUESTID AND w.WORKFLOWTRANSITIONID = l.max_id
                            LEFT JOIN (SELECT call_no, MAX(certificate_no) AS cert_no FROM inspection_complete_details GROUP BY call_no) icd ON icd.call_no = w.REQUESTID
                            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM rm_ic_edit GROUP BY ic_number) red
                                   ON red.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM PROCESS_IC_EDIT GROUP BY ic_number) ped
                                   ON ped.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM FINAL_IC_EDIT GROUP BY ic_number) fed
                                   ON fed.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                        ) wf2 ON wf2.REQUESTID = ic2.ic_number
                        WHERE ic2.po_no = ic.po_no
                          AND wf2.STATUS = 'SEND_CALL_TO_IBS'
                          AND (:startDate IS NULL OR DATE(wf2.CREATEDDATE) >= :startDate)
                          AND (:endDate IS NULL OR DATE(wf2.CREATEDDATE) <= :endDate)
                    )
                ),0) AS monthlyFinal,

                --  TOTAL FINAL WITHOUT DATE FILTER (calls sent to IBS only)
               COALESCE((
                                              SELECT SUM(f.qty_now_passed)
                                              FROM final_cumulative_results f
                                              WHERE f.po_no COLLATE utf8mb4_unicode_ci
                                                    LIKE CONCAT('%', ic.po_no, '%')
                                                AND f.inspection_call_no IN (
                                                    SELECT w3.REQUESTID
                                                    FROM WORKFLOW_TRANSITION w3
                                                    INNER JOIN (SELECT REQUESTID, MAX(WORKFLOWTRANSITIONID) AS max_id
                                                                FROM WORKFLOW_TRANSITION GROUP BY REQUESTID) l3
                                                      ON w3.REQUESTID = l3.REQUESTID AND w3.WORKFLOWTRANSITIONID = l3.max_id
                                                    WHERE w3.STATUS = 'SEND_CALL_TO_IBS'
                                                )
                                          ),0) AS totalFinalInspected,
                ph.po_date AS poDate

            FROM (
                SELECT DISTINCT ic_sub.po_no
                FROM inspection_calls ic_sub

                JOIN pincode_poi_mapping p ON p.poi_code = ic_sub.place_of_inspection
                LEFT JOIN ie_pincode_poi_mapping ipm ON ipm.poi_code = p.poi_code AND ipm.ie_type = 'PRIMARY'
                LEFT JOIN ie_profile ip ON ip.employee_code = ipm.employee_code
                LEFT JOIN po_header ph_sub ON ph_sub.po_no = ic_sub.po_no
                INNER JOIN (
                    SELECT w.REQUESTID, w.STATUS, COALESCE(CASE WHEN w.REQUESTID LIKE 'ER-%' THEN red.ic_dt WHEN w.REQUESTID LIKE 'EP-%' THEN ped.ic_dt WHEN w.REQUESTID LIKE 'EF-%' THEN fed.ic_dt END, w.CREATEDDATE) AS CREATEDDATE
                    FROM WORKFLOW_TRANSITION w
                    INNER JOIN (SELECT REQUESTID, MAX(WORKFLOWTRANSITIONID) AS max_id
                                FROM WORKFLOW_TRANSITION GROUP BY REQUESTID) l
                      ON w.REQUESTID = l.REQUESTID AND w.WORKFLOWTRANSITIONID = l.max_id
                    LEFT JOIN (SELECT call_no, MAX(certificate_no) AS cert_no FROM inspection_complete_details GROUP BY call_no) icd ON icd.call_no = w.REQUESTID
                    LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM rm_ic_edit GROUP BY ic_number) red
                           ON red.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                    LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM PROCESS_IC_EDIT GROUP BY ic_number) ped
                           ON ped.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                    LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM FINAL_IC_EDIT GROUP BY ic_number) fed
                           ON fed.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                ) wf_sub ON wf_sub.REQUESTID = ic_sub.ic_number

                WHERE wf_sub.STATUS = 'SEND_CALL_TO_IBS'
                  AND (:startDate IS NULL OR DATE(wf_sub.CREATEDDATE) >= :startDate)
                  AND (:endDate IS NULL OR DATE(wf_sub.CREATEDDATE) <= :endDate)
                  AND (:rio IS NULL OR :rio = '' OR UPPER(ip.rio) = UPPER(:rio))
                  AND (:zone IS NULL OR :zone = '' OR ph_sub.rly_short_name = :zone)
                  AND (:vendor IS NULL OR :vendor = '' OR p.company_name = :vendor)
            ) ic

            LEFT JOIN po_header ph
                ON ph.po_no COLLATE utf8mb4_unicode_ci = ic.po_no COLLATE utf8mb4_unicode_ci
            """, countQuery = """
                SELECT COUNT(DISTINCT ic_sub.po_no)
                FROM inspection_calls ic_sub
                JOIN pincode_poi_mapping p ON p.poi_code = ic_sub.place_of_inspection
                LEFT JOIN ie_pincode_poi_mapping ipm ON ipm.poi_code = p.poi_code AND ipm.ie_type = 'PRIMARY'
                LEFT JOIN ie_profile ip ON ip.employee_code = ipm.employee_code
                LEFT JOIN po_header ph_sub ON ph_sub.po_no = ic_sub.po_no
                INNER JOIN (
                    SELECT w.REQUESTID, w.STATUS, COALESCE(CASE WHEN w.REQUESTID LIKE 'ER-%' THEN red.ic_dt WHEN w.REQUESTID LIKE 'EP-%' THEN ped.ic_dt WHEN w.REQUESTID LIKE 'EF-%' THEN fed.ic_dt END, w.CREATEDDATE) AS CREATEDDATE
                    FROM WORKFLOW_TRANSITION w
                    INNER JOIN (SELECT REQUESTID, MAX(WORKFLOWTRANSITIONID) AS max_id
                                FROM WORKFLOW_TRANSITION GROUP BY REQUESTID) l
                      ON w.REQUESTID = l.REQUESTID AND w.WORKFLOWTRANSITIONID = l.max_id
                    LEFT JOIN (SELECT call_no, MAX(certificate_no) AS cert_no FROM inspection_complete_details GROUP BY call_no) icd ON icd.call_no = w.REQUESTID
                    LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM rm_ic_edit GROUP BY ic_number) red
                           ON red.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                    LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM PROCESS_IC_EDIT GROUP BY ic_number) ped
                           ON ped.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                    LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM FINAL_IC_EDIT GROUP BY ic_number) fed
                           ON fed.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                ) wf_sub ON wf_sub.REQUESTID = ic_sub.ic_number
                WHERE wf_sub.STATUS = 'SEND_CALL_TO_IBS'
                  AND (:startDate IS NULL OR DATE(wf_sub.CREATEDDATE) >= :startDate)
                  AND (:endDate IS NULL OR DATE(wf_sub.CREATEDDATE) <= :endDate)
                  AND (:rio IS NULL OR :rio = '' OR UPPER(ip.rio) = UPPER(:rio))
                  AND (:zone IS NULL OR :zone = '' OR ph_sub.rly_short_name = :zone)
                  AND (:vendor IS NULL OR :vendor = '' OR p.company_name = :vendor)
            """, nativeQuery = true)
    Page<Object[]> fetchMonthlyProgress(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("rio") String rio,
            @Param("zone") String zone,
            @Param("vendor") String vendor,
            Pageable pageable);

    /** Latest workflow row per call; CREATEDDATE is the IC date (IC edit date, falling back to the IBS date). */
    String LATEST_WF_WITH_IC_DATE = """
            SELECT w.REQUESTID, w.STATUS, COALESCE(CASE WHEN w.REQUESTID LIKE 'ER-%' THEN red.ic_dt WHEN w.REQUESTID LIKE 'EP-%' THEN ped.ic_dt WHEN w.REQUESTID LIKE 'EF-%' THEN fed.ic_dt END, w.CREATEDDATE) AS CREATEDDATE
            FROM WORKFLOW_TRANSITION w
            INNER JOIN (SELECT REQUESTID, MAX(WORKFLOWTRANSITIONID) AS max_id
                        FROM WORKFLOW_TRANSITION GROUP BY REQUESTID) l
              ON w.REQUESTID = l.REQUESTID AND w.WORKFLOWTRANSITIONID = l.max_id
            LEFT JOIN (SELECT call_no, MAX(certificate_no) AS cert_no FROM inspection_complete_details GROUP BY call_no) icd ON icd.call_no = w.REQUESTID
            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM rm_ic_edit GROUP BY ic_number) red
                   ON red.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM PROCESS_IC_EDIT GROUP BY ic_number) ped
                   ON ped.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM FINAL_IC_EDIT GROUP BY ic_number) fed
                   ON fed.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
            """;

    /** The POs with at least one IC (by IC date) in the range, after the RIO / zone / vendor filters. */
    String PO_SET_FOR_MONTHLY_PROGRESS = """
            SELECT DISTINCT ic_sub.po_no AS po_no
            FROM inspection_calls ic_sub
            JOIN pincode_poi_mapping p ON p.poi_code = ic_sub.place_of_inspection
            LEFT JOIN ie_pincode_poi_mapping ipm ON ipm.poi_code = p.poi_code AND ipm.ie_type = 'PRIMARY'
            LEFT JOIN ie_profile ip ON ip.employee_code = ipm.employee_code
            LEFT JOIN po_header ph_sub ON ph_sub.po_no = ic_sub.po_no
            INNER JOIN (
            """ + LATEST_WF_WITH_IC_DATE + """
            ) wf_sub ON wf_sub.REQUESTID = ic_sub.ic_number
            WHERE wf_sub.STATUS = 'SEND_CALL_TO_IBS'
              AND (:startDate IS NULL OR DATE(wf_sub.CREATEDDATE) >= :startDate)
              AND (:endDate IS NULL OR DATE(wf_sub.CREATEDDATE) <= :endDate)
              AND (:rio IS NULL OR :rio = '' OR UPPER(ip.rio) = UPPER(:rio))
              AND (:zone IS NULL OR :zone = '' OR ph_sub.rly_short_name = :zone)
              AND (:vendor IS NULL OR :vendor = '' OR p.company_name = :vendor)
            """;

    /** PO quantity per PO header and unit of measurement (MT / Set / Nos.). */
    String PO_QTY_BY_UOM = """
            SELECT phu.id AS ph_id,
                   CASE WHEN LOWER(TRIM(piu.uom)) IN ('mt', 'mts', 'mts.', 'metric ton', 'ton', 'tons') THEN 'MT'
                        WHEN LOWER(TRIM(piu.uom)) LIKE 'set%' THEN 'Set'
                        ELSE 'Nos.' END AS uom,
                   COALESCE(SUM(piu.qty), 0) AS po_qty
            FROM po_header phu
            JOIN po_item piu ON piu.po_header_id = phu.id
            GROUP BY phu.id,
                     CASE WHEN LOWER(TRIM(piu.uom)) IN ('mt', 'mts', 'mts.', 'metric ton', 'ton', 'tons') THEN 'MT'
                          WHEN LOWER(TRIM(piu.uom)) LIKE 'set%' THEN 'Set'
                          ELSE 'Nos.' END
            """;

    /**
     * PO Wise Monthly Progress, one row per PO and unit of measurement.
     * Columns: rly, po_no, firm, po_qty, rm_accepted, process_accepted, final_accepted, total_final_accepted, po_date, uom.
     * Raw material accepted is always MT, process accepted is always Nos, and final accepted follows the PO unit
     * (MT rows convert piece counts above 500 at 1.088 kg per piece, Nos / Set rows stay as stored).
     * Range columns use the IC date, the total covers all Final ICs of the PO and unit.
     */
    @Query(value = """
            SELECT ph.rly_short_name,
                   ps.po_no,
                   ph.firm_details,
                   COALESCE(pu.po_qty, 0) AS poQty,
                   COALESCE(a.rm_acc, 0) AS rmAccepted,
                   COALESCE(a.proc_acc, 0) AS processAccepted,
                   COALESCE(a.final_acc, 0) AS finalAccepted,
                   COALESCE(a.total_final, 0) AS totalFinalAccepted,
                   ph.po_date AS poDate,
                   pu.uom AS uom
            FROM (
            """ + PO_SET_FOR_MONTHLY_PROGRESS + """
            ) ps
            JOIN po_header ph ON ph.po_no COLLATE utf8mb4_unicode_ci = ps.po_no COLLATE utf8mb4_unicode_ci
            JOIN (
            """ + PO_QTY_BY_UOM + """
            ) pu ON pu.ph_id = ph.id
            LEFT JOIN (
                SELECT c.po_no AS po_no,
                       c.uom AS uom,
                       SUM(CASE WHEN (:startDate IS NULL OR DATE(c.ic_dt) >= :startDate) AND (:endDate IS NULL OR DATE(c.ic_dt) <= :endDate)
                                THEN COALESCE(c.rm_acc, 0) ELSE 0 END) AS rm_acc,
                       SUM(CASE WHEN (:startDate IS NULL OR DATE(c.ic_dt) >= :startDate) AND (:endDate IS NULL OR DATE(c.ic_dt) <= :endDate)
                                THEN COALESCE(c.proc_acc, 0)
                                ELSE 0 END) AS proc_acc,
                       SUM(CASE WHEN (:startDate IS NULL OR DATE(c.ic_dt) >= :startDate) AND (:endDate IS NULL OR DATE(c.ic_dt) <= :endDate)
                                THEN (CASE WHEN c.uom = 'MT' AND COALESCE(c.final_acc, 0) > 500 THEN c.final_acc * 1.088 / 1000 ELSE COALESCE(c.final_acc, 0) END)
                                ELSE 0 END) AS final_acc,
                       SUM(CASE WHEN c.uom = 'MT' AND COALESCE(c.final_acc, 0) > 500 THEN c.final_acc * 1.088 / 1000 ELSE COALESCE(c.final_acc, 0) END) AS total_final
                FROM (
                    SELECT c0.po_no AS po_no,
                           CASE WHEN LOWER(TRIM(c0.uom_raw)) IN ('mt', 'mts', 'mts.', 'metric ton', 'ton', 'tons') THEN 'MT'
                                WHEN LOWER(TRIM(c0.uom_raw)) LIKE 'set%' THEN 'Set'
                                ELSE 'Nos.' END AS uom,
                           c0.ic_dt AS ic_dt,
                           c0.rm_acc AS rm_acc,
                           c0.proc_acc AS proc_acc,
                           c0.final_acc AS final_acc
                    FROM (
                        SELECT ic.po_no AS po_no,
                               wfc.CREATEDDATE AS ic_dt,
                               COALESCE(
                                   (SELECT pi2.uom FROM po_item pi2
                                     WHERE pi2.po_header_id = phc.id
                                       AND (pi2.item_sr_no = SUBSTRING_INDEX(ic.po_serial_no, '/', -1) OR pi2.item_sr_no = ic.po_serial_no)
                                     ORDER BY pi2.id LIMIT 1),
                                   (SELECT pi3.uom FROM po_item pi3 WHERE pi3.po_header_id = phc.id ORDER BY pi3.id LIMIT 1),
                                   ''
                               ) AS uom_raw,
                               cr.rm_acc AS rm_acc,
                               cp.proc_acc AS proc_acc,
                               cf.final_acc AS final_acc
                        FROM inspection_calls ic
                        INNER JOIN (
            """ + LATEST_WF_WITH_IC_DATE + """
                        ) wfc ON wfc.REQUESTID = ic.ic_number AND wfc.STATUS = 'SEND_CALL_TO_IBS'
                        LEFT JOIN po_header phc ON phc.po_no COLLATE utf8mb4_unicode_ci = ic.po_no COLLATE utf8mb4_unicode_ci
                        LEFT JOIN (SELECT inspection_call_no, SUM(weight_accepted_mt) AS rm_acc
                                   FROM rm_heat_final_result GROUP BY inspection_call_no) cr
                               ON cr.inspection_call_no = ic.ic_number
                        LEFT JOIN (SELECT inspection_call_no, SUM(GREATEST(0, COALESCE(shearing_manufactured, 0) - COALESCE(total_rejected, 0))) AS proc_acc
                                   FROM process_line_final_result GROUP BY inspection_call_no) cp
                               ON cp.inspection_call_no = ic.ic_number
                        LEFT JOIN (SELECT inspection_call_no, SUM(qty_now_passed) AS final_acc
                                   FROM final_cumulative_results GROUP BY inspection_call_no) cf
                               ON cf.inspection_call_no = ic.ic_number
                    ) c0
                ) c
                GROUP BY c.po_no, c.uom
            ) a ON a.po_no COLLATE utf8mb4_unicode_ci = ps.po_no COLLATE utf8mb4_unicode_ci AND a.uom = pu.uom
            ORDER BY ps.po_no, CASE pu.uom WHEN 'Nos.' THEN 0 WHEN 'MT' THEN 1 ELSE 2 END
            """, countQuery = """
            SELECT COUNT(*)
            FROM (
            """ + PO_SET_FOR_MONTHLY_PROGRESS + """
            ) ps
            JOIN po_header ph ON ph.po_no COLLATE utf8mb4_unicode_ci = ps.po_no COLLATE utf8mb4_unicode_ci
            JOIN (
            """ + PO_QTY_BY_UOM + """
            ) pu ON pu.ph_id = ph.id
            """, nativeQuery = true)
    Page<Object[]> fetchPoWiseProgressByUom(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("rio") String rio,
            @Param("zone") String zone,
            @Param("vendor") String vendor,
            Pageable pageable);

    @Query(value = """
SELECT

    CONCAT(
        p.company_name,
        ' - ',
        p.unit_name
    ) AS plantName,

    COUNT(DISTINCT ic.po_no) AS noOfPos,

    COALESCE(SUM(
        DISTINCT (
            SELECT COALESCE(SUM(pi.qty),0)
            FROM po_item pi
            JOIN po_header ph
                ON ph.id = pi.po_header_id
            WHERE ph.po_no = ic.po_no
        )
    ),0) AS poQty,

    COALESCE(SUM(r.accepted_qty_mt),0) AS rawMaterialAccepted,

    COALESCE(SUM(pl.total_manufactured - pl.total_rejected),0)
        AS processInspectionAcceptance,

    COALESCE(SUM(f.qty_now_passed),0)
        AS finalAcceptance,

    COALESCE(SUM(f.qty_now_passed),0)
        AS totalFinalAccepted,

    (
        COALESCE(SUM(
            DISTINCT (
                SELECT COALESCE(SUM(pi.qty),0)
                FROM po_item pi
                JOIN po_header ph
                    ON ph.id = pi.po_header_id
                WHERE ph.po_no = ic.po_no
            )
        ),0)
        -
        COALESCE(SUM(f.qty_now_passed),0)
    ) AS balance

FROM inspection_calls ic

JOIN pincode_poi_mapping p
    ON p.poi_code = ic.place_of_inspection

LEFT JOIN rm_heat_final_result r
    ON r.inspection_call_no = ic.ic_number

LEFT JOIN process_line_final_result pl
    ON pl.inspection_call_no = ic.ic_number

LEFT JOIN final_cumulative_results f
    ON f.inspection_call_no = ic.ic_number

WHERE ic.place_of_inspection = :poiCode
  AND ic.created_at BETWEEN :startDate AND :endDate

GROUP BY
    p.company_name,
    p.unit_name
""",
            countQuery = """
SELECT COUNT(*)
FROM pincode_poi_mapping p
WHERE p.poi_code = :poiCode
""",
            nativeQuery = true)
    Page<Object[]> fetchPlantPoWiseSummary(
            @Param("poiCode") String poiCode,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable);
/*
    @Query(value = """
            SELECT
                ic.company_name AS manufacturer,

                COALESCE(SUM(
                    CASE
                        WHEN f.qty_now_offered IS NOT NULL
                             THEN f.qty_now_offered
                        ELSE p.manufacture_qty
                    END
                ),0) AS manufactured,

                COALESCE(SUM(f.qty_now_passed),0) AS inspected,
                COALESCE(SUM(f.qty_now_rejected),0) AS rejected,

                COALESCE(SUM(r.weight_rejected_mt),0) AS rmRejected,
                COALESCE(SUM(p.rejected_qty),0) AS processRejected,
                COALESCE(SUM(f.qty_now_rejected),0) AS finalRejected

            FROM inspection_calls ic

            LEFT JOIN final_cumulative_results f
                   ON f.inspection_call_no = ic.ic_number

            LEFT JOIN rm_heat_final_result r
                   ON r.inspection_call_no = ic.ic_number

            LEFT JOIN process_ie_qty p
                   ON p.REQUEST_ID = ic.ic_number

            JOIN pincode_poi_mapping poi ON poi.poi_code = ic.place_of_inspection
            LEFT JOIN ie_pincode_poi_mapping ipm ON ipm.poi_code = poi.poi_code AND ipm.ie_type = 'PRIMARY'
            LEFT JOIN ie_profile ip ON ip.employee_code = ipm.employee_code
            LEFT JOIN po_header ph ON ph.po_no = ic.po_no

            WHERE (:startDate IS NULL OR ic.created_at >= :startDate)
              AND (:endDate IS NULL OR ic.created_at <= :endDate)
              AND (:rio IS NULL OR :rio = '' OR UPPER(ip.rio) = UPPER(:rio))
              AND (:zone IS NULL OR :zone = '' OR ph.rly_short_name = :zone)
              AND (:vendor IS NULL OR :vendor = '' OR poi.company_name = :vendor)

            GROUP BY ic.company_name
            """, countQuery = """
            SELECT COUNT(DISTINCT ic.company_name)
            FROM inspection_calls ic
            JOIN pincode_poi_mapping poi ON poi.poi_code = ic.place_of_inspection
            LEFT JOIN ie_pincode_poi_mapping ipm ON ipm.poi_code = poi.poi_code AND ipm.ie_type = 'PRIMARY'
            LEFT JOIN ie_profile ip ON ip.employee_code = ipm.employee_code
            LEFT JOIN po_header ph ON ph.po_no = ic.po_no
            WHERE (:startDate IS NULL OR ic.created_at >= :startDate)
              AND (:endDate IS NULL OR ic.created_at <= :endDate)
              AND (:rio IS NULL OR :rio = '' OR UPPER(ip.rio) = UPPER(:rio))
              AND (:zone IS NULL OR :zone = '' OR ph.rly_short_name = :zone)
              AND (:vendor IS NULL OR :vendor = '' OR poi.company_name = :vendor)
            """, nativeQuery = true)
    Page<Object[]> fetchManufacturerSummary(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("rio") String rio,
            @Param("zone") String zone,
            @Param("vendor") String vendor,
            Pageable pageable);*/

    /*
@Query(value = """
    SELECT
        poi.company_name AS manufacturer,
        ie.rio AS rio,

        COALESCE(SUM(
            CASE
                WHEN f.qty_now_offered IS NOT NULL
                     THEN f.qty_now_offered
                ELSE p.manufacture_qty
            END
        ),0) AS manufactured,

        COALESCE(SUM(f.qty_now_passed),0) AS inspected,
        COALESCE(SUM(f.qty_now_rejected),0) AS rejected,

        COALESCE(SUM(r.weight_rejected_mt),0) AS rmRejected,
        COALESCE(SUM(p.rejected_qty),0) AS processRejected,
        COALESCE(SUM(f.qty_now_rejected),0) AS finalRejected

    FROM inspection_calls ic

    LEFT JOIN final_cumulative_results f
           ON f.inspection_call_no = ic.ic_number

    LEFT JOIN rm_heat_final_result r
           ON r.inspection_call_no = ic.ic_number

    LEFT JOIN process_ie_qty p
           ON p.REQUEST_ID = ic.ic_number

    JOIN pincode_poi_mapping poi
           ON poi.poi_code = ic.place_of_inspection

    LEFT JOIN ie_fields_mapping ie
           ON ie.pin_code = poi.pin_code
          AND ie.product = 'ERC'

    WHERE ic.created_at BETWEEN :startDate AND :endDate

    GROUP BY poi.company_name, ie.rio
    """,
        countQuery = """
    SELECT COUNT(DISTINCT CONCAT(poi.company_name,'-',COALESCE(ie.rio,'')))
    FROM inspection_calls ic
    JOIN pincode_poi_mapping poi
           ON poi.poi_code = ic.place_of_inspection
    LEFT JOIN ie_fields_mapping ie
           ON ie.pin_code = poi.pin_code
          AND ie.product = 'ERC'
    WHERE ic.created_at BETWEEN :startDate AND :endDate
    """,
        nativeQuery = true)
Page<Object[]> fetchManufacturerSummary(
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate,
        Pageable pageable);
*/
    @Query(value = """
    SELECT
        poi.company_name AS manufacturer,
        ie.rio AS rio,

        COALESCE(SUM(
            CASE
                WHEN f.qty_now_offered IS NOT NULL
                     THEN f.qty_now_offered
                ELSE p.manufacture_qty
            END
        ),0) AS manufactured,

        COALESCE(SUM(f.qty_now_passed),0) AS inspected,
        COALESCE(SUM(f.qty_now_rejected),0) AS rejected,

        COALESCE(SUM(r.weight_rejected_mt),0) AS rmRejected,
        COALESCE(SUM(p.rejected_qty),0) AS processRejected,
        COALESCE(SUM(f.qty_now_rejected),0) AS finalRejected,

        (
            SELECT COUNT(DISTINCT ph.id)
            FROM po_header ph
            WHERE ph.vendor_code = poi.vendor_code
        ) AS noOfPos,

        (
            SELECT COALESCE(SUM(pi.qty),0)
            FROM po_header ph
            JOIN po_item pi ON pi.po_header_id = ph.id
            WHERE ph.vendor_code = poi.vendor_code
        ) AS poQty,

        (
            SELECT GROUP_CONCAT(DISTINCT pi.uom)
            FROM po_header ph
            JOIN po_item pi ON pi.po_header_id = ph.id
            WHERE ph.vendor_code = poi.vendor_code
        ) AS uom

    FROM inspection_calls ic

    LEFT JOIN final_cumulative_results f
           ON f.inspection_call_no = ic.ic_number

    LEFT JOIN rm_heat_final_result r
           ON r.inspection_call_no = ic.ic_number

    LEFT JOIN process_ie_qty p
           ON p.REQUEST_ID = ic.ic_number

    JOIN pincode_poi_mapping poi
           ON poi.poi_code = ic.place_of_inspection

    LEFT JOIN ie_fields_mapping ie
           ON ie.pin_code = poi.pin_code
          AND ie.product = 'ERC'

    WHERE ic.created_at BETWEEN :startDate AND :endDate

    GROUP BY poi.company_name, ie.rio, poi.vendor_code
    """,
            countQuery = """
    SELECT COUNT(DISTINCT CONCAT(poi.company_name,'-',COALESCE(ie.rio,'')))
    FROM inspection_calls ic
    JOIN pincode_poi_mapping poi
           ON poi.poi_code = ic.place_of_inspection
    LEFT JOIN ie_fields_mapping ie
           ON ie.pin_code = poi.pin_code
          AND ie.product = 'ERC'
    WHERE ic.created_at BETWEEN :startDate AND :endDate
    """,
            nativeQuery = true)
    Page<Object[]> fetchManufacturerSummary(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable);

    /**
     * Monthly Analysis of Units: one row per manufacturer (vendor) and UoM (Nos. first, then MT).
     * PO count and PO quantity are the vendor's POs in that UoM. Manufactured / inspected / rejected come
     * only from calls whose latest workflow status is SEND_CALL_TO_IBS, dated inside the range.
     * Column order must match SummaryServiceImpl.mapMonthlyAnalysisRow.
     */
    /*
     * Monthly Analysis of Units - Process Inspection.
     * Per vendor + UoM: quantity processed and rejected in all Process ICs ISSUED (process_ic_edit.created_at,
     * not deleted) in [startDate, endDate] for calls sent to IBS. Row: vendor_code, uom, inspected, rejected.
     */
    @Query(value = """
    SELECT x.vendor_code,
           CASE WHEN LOWER(TRIM(x.uom_raw)) IN ('mt', 'mts', 'mts.', 'metric ton', 'ton', 'tons') THEN 'MT'
                WHEN LOWER(TRIM(x.uom_raw)) LIKE 'set%' THEN 'Set'
                ELSE 'Nos.' END AS uom,
           SUM(x.inspected) AS inspected,
           SUM(x.rejected)  AS rejected
    FROM (
        SELECT poi.vendor_code AS vendor_code,
               COALESCE(
                   (SELECT pi2.uom FROM po_item pi2
                     WHERE pi2.po_header_id = ph.id
                       AND (pi2.item_sr_no = SUBSTRING_INDEX(ic.po_serial_no, '/', -1) OR pi2.item_sr_no = ic.po_serial_no)
                     ORDER BY pi2.id LIMIT 1),
                   (SELECT pi3.uom FROM po_item pi3 WHERE pi3.po_header_id = ph.id ORDER BY pi3.id LIMIT 1),
                   ''
               ) AS uom_raw,
               COALESCE(pl.inspected, 0) AS inspected,
               COALESCE(pl.rejected, 0)  AS rejected
        FROM inspection_calls ic
        JOIN pincode_poi_mapping poi ON poi.poi_code = ic.place_of_inspection
        JOIN (SELECT inspection_call_no,
                     SUM(COALESCE(total_manufactured, 0)) AS inspected,
                     SUM(COALESCE(total_rejected, 0))     AS rejected
              FROM process_line_final_result GROUP BY inspection_call_no) pl
          ON pl.inspection_call_no = ic.ic_number
        LEFT JOIN po_header ph ON ph.po_no COLLATE utf8mb4_unicode_ci = ic.po_no COLLATE utf8mb4_unicode_ci
        WHERE UPPER(ic.status) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS')
          AND (SELECT MAX(pe.created_at) FROM process_ic_edit pe
                WHERE pe.deleted_by IS NULL
                  AND pe.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', ic.ic_number COLLATE utf8mb4_unicode_ci, '%'))
              BETWEEN :startDate AND DATE_ADD(:endDate, INTERVAL 1 DAY) - INTERVAL 1 SECOND
    ) x
    GROUP BY x.vendor_code, uom
    """, nativeQuery = true)
    List<Object[]> fetchProcessIcStatsByVendorUom(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    /**
     * ERC monthly report – process IC figures per unit (place of inspection). Same rule as the RB dashboard:
     * status SEND_CALL_TO_IBS, latest process IC (process_ic_edit, matched by call no.) dated in the range,
     * accepted = tempering accepted only, all PO units. Columns: poi_code, unit name, rio, accepted, rejected.
     */
    @Query(value = """
    SELECT x.poi_code, MAX(x.unit_name) AS unit_name, MAX(x.rio) AS rio,
           SUM(x.accepted) AS accepted, SUM(x.rejected) AS rejected
    FROM (
        SELECT ic.place_of_inspection AS poi_code,
               CONCAT_WS(' - ', NULLIF(TRIM(poi.company_name), ''), NULLIF(TRIM(poi.unit_name), '')) AS unit_name,
               (SELECT MAX(ie.rio) FROM ie_fields_mapping ie WHERE ie.pin_code = poi.pin_code AND ie.product = 'ERC') AS rio,
               COALESCE(pl.accepted, 0) AS accepted,
               COALESCE(pl.rejected, 0)  AS rejected
        FROM inspection_calls ic
        JOIN pincode_poi_mapping poi ON poi.poi_code = ic.place_of_inspection
        JOIN (SELECT inspection_call_no,
                     SUM(GREATEST(0, COALESCE(shearing_manufactured, 0) - COALESCE(total_rejected, 0))) AS accepted,
                     SUM(COALESCE(total_rejected, 0))     AS rejected
              FROM process_line_final_result GROUP BY inspection_call_no) pl
          ON pl.inspection_call_no = ic.ic_number
        WHERE UPPER(ic.status) = 'SEND_CALL_TO_IBS'
          AND (SELECT MAX(pe.created_at) FROM process_ic_edit pe
                WHERE pe.deleted_by IS NULL
                  AND pe.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', ic.ic_number COLLATE utf8mb4_unicode_ci, '%'))
              BETWEEN :startDate AND DATE_ADD(:endDate, INTERVAL 1 DAY) - INTERVAL 1 SECOND
    ) x
    GROUP BY x.poi_code
    """, nativeQuery = true)
    List<Object[]> fetchProcessIcStatsByPoi(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    /**
     * Qty under process per unit (place of inspection) for a month ending :endDate:
     * tempered    = tempering accepted, all lots up to today, of every process call except withdrawn / rejected /
     *               cancelled (pending, under inspection, inspection complete and IC issued);
     * ic_accepted = tempering accepted of the process calls whose IC was issued up to :endDate.
     */
    @Query(value = """
    SELECT c.poi_code,
           SUM(l.tempered) AS tempered,
           SUM(CASE WHEN c.ic_dt < DATE_ADD(:endDate, INTERVAL 1 DAY) THEN l.tempered ELSE 0 END) AS ic_accepted
    FROM (
        SELECT ic.ic_number, ic.place_of_inspection AS poi_code,
               (SELECT MAX(pe.created_at) FROM process_ic_edit pe
                 WHERE pe.deleted_by IS NULL
                   AND pe.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', ic.ic_number COLLATE utf8mb4_unicode_ci, '%')) AS ic_dt,
               (SELECT UPPER(wt.STATUS) FROM workflow_transition wt
                 WHERE wt.REQUESTID = ic.ic_number ORDER BY wt.WORKFLOWTRANSITIONID DESC LIMIT 1) AS latest_status
        FROM inspection_calls ic
        WHERE ic.ic_number LIKE 'EP%'
    ) c
    JOIN (SELECT inspection_call_no, SUM(GREATEST(0, COALESCE(shearing_manufactured, 0) - COALESCE(total_rejected, 0))) AS tempered
          FROM process_line_final_result GROUP BY inspection_call_no) l
      ON l.inspection_call_no = c.ic_number
    WHERE COALESCE(c.latest_status, '') NOT IN ('CANCELLED', 'WITHDRAW', 'WITHDRAWN', 'REJECTED')
    GROUP BY c.poi_code
    """, nativeQuery = true)
    List<Object[]> fetchQtyUnderProcessByPoi(@Param("endDate") LocalDate endDate);

    /**
     * ERC monthly report – unit-wise (place of inspection) defect-wise rejection for process ICs issued in the range
     * (same rule as fetchProcessIcStatsByPoi: inspected = tempering accepted + rejected). Columns: poi_code, unit name, rio, inspected, rejected, rod_dia, cut_length,
     * sheared_edges, surface, turning_length, turning_dia, mpi, dimension, forging_embossing, marking, hardness.
     * Stage tables are summed per call first, so no row multiplication.
     */
    @Query(value = """
    SELECT ic.place_of_inspection AS poi_code,
           MAX(CONCAT_WS(' - ', NULLIF(TRIM(poi.company_name), ''), NULLIF(TRIM(poi.unit_name), ''))) AS manufacturer,
           MAX((SELECT MAX(ie.rio) FROM ie_fields_mapping ie WHERE ie.pin_code = poi.pin_code AND ie.product = 'ERC')) AS rio,
           SUM(COALESCE(pl.inspected, 0)) AS inspected,
           SUM(COALESCE(pl.rejected, 0))  AS rejected,
           SUM(COALESCE(sh.rod_dia, 0))   AS rod_dia,
           SUM(COALESCE(sh.cut_length, 0)) AS cut_length,
           SUM(COALESCE(sh.edges, 0))     AS sheared_edges,
           SUM(COALESCE(fc.surface, 0))   AS surface,
           SUM(COALESCE(tu.t_length, 0))  AS turning_length,
           SUM(COALESCE(tu.t_dia, 0))     AS turning_dia,
           SUM(COALESCE(mp.mpi, 0))       AS mpi,
           SUM(COALESCE(fc.dim, 0) + COALESCE(qu.dim, 0)) AS dimension,
           SUM(COALESCE(fo.forging, 0) + COALESCE(fc.emboss, 0)) AS forging_embossing,
           SUM(COALESCE(fc.marking, 0))   AS marking,
           SUM(COALESCE(fc.hardness, 0) + COALESCE(qu.hardness, 0)) AS hardness
    FROM inspection_calls ic
    JOIN pincode_poi_mapping poi ON poi.poi_code = ic.place_of_inspection
    JOIN (SELECT inspection_call_no,
                 SUM(COALESCE(shearing_manufactured, 0)) AS inspected,
                 SUM(COALESCE(total_rejected, 0))     AS rejected
          FROM process_line_final_result GROUP BY inspection_call_no) pl
      ON pl.inspection_call_no = ic.ic_number
    LEFT JOIN (SELECT inspection_call_no,
                      SUM(COALESCE(improper_dia_rejected, 0)) AS rod_dia,
                      SUM(COALESCE(length_cut_bar_rejected, 0)) AS cut_length,
                      SUM(COALESCE(sharp_edges_rejected, 0) + COALESCE(cracked_edges_rejected, 0)) AS edges
               FROM process_shearing_data GROUP BY inspection_call_no) sh ON sh.inspection_call_no = ic.ic_number
    LEFT JOIN (SELECT inspection_call_no,
                      SUM(COALESCE(parallel_length_rejected, 0) + COALESCE(full_turning_length_rejected, 0)) AS t_length,
                      SUM(COALESCE(turning_dia_rejected, 0)) AS t_dia
               FROM process_turning_data GROUP BY inspection_call_no) tu ON tu.inspection_call_no = ic.ic_number
    LEFT JOIN (SELECT inspection_call_no, SUM(COALESCE(mpi_rejected, 0)) AS mpi
               FROM process_mpi_data GROUP BY inspection_call_no) mp ON mp.inspection_call_no = ic.ic_number
    LEFT JOIN (SELECT inspection_call_no,
                      SUM(COALESCE(improper_forging_rejected, 0) + COALESCE(forging_defect_rejected, 0)
                          + COALESCE(embossing_defect_rejected, 0)) AS forging
               FROM process_forging_data GROUP BY inspection_call_no) fo ON fo.inspection_call_no = ic.ic_number
    LEFT JOIN (SELECT inspection_call_no,
                      SUM(COALESCE(box_gauge_rejected, 0) + COALESCE(flat_bearing_area_rejected, 0)
                          + COALESCE(falling_gauge_rejected, 0)) AS dim,
                      SUM(COALESCE(quenching_hardness_rejected, 0)) AS hardness
               FROM process_quenching_data GROUP BY inspection_call_no) qu ON qu.inspection_call_no = ic.ic_number
    LEFT JOIN (SELECT inspection_call_no,
                      SUM(COALESCE(surface_defect_rejected, 0)) AS surface,
                      SUM(COALESCE(box_gauge_rejected, 0) + COALESCE(flat_bearing_area_rejected, 0)
                          + COALESCE(falling_gauge_rejected, 0)) AS dim,
                      SUM(COALESCE(embossing_defect_rejected, 0)) AS emboss,
                      SUM(COALESCE(marking_rejected, 0)) AS marking,
                      SUM(COALESCE(tempering_hardness_rejected, 0)) AS hardness
               FROM process_final_check_data GROUP BY inspection_call_no) fc ON fc.inspection_call_no = ic.ic_number
    WHERE UPPER(ic.status) = 'SEND_CALL_TO_IBS'
          AND (SELECT MAX(pe.created_at) FROM process_ic_edit pe
                WHERE pe.deleted_by IS NULL
                  AND pe.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', ic.ic_number COLLATE utf8mb4_unicode_ci, '%'))
              BETWEEN :startDate AND DATE_ADD(:endDate, INTERVAL 1 DAY) - INTERVAL 1 SECOND
    GROUP BY ic.place_of_inspection
    ORDER BY manufacturer
    """, nativeQuery = true)
    List<Object[]> fetchProcessDefectsByPoi(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query(value = """
    SELECT
        v.company_name AS manufacturer,
        v.rio AS rio,
        COALESCE(m.manufactured, 0) AS manufactured,
        COALESCE(a.inspected, 0) AS inspected,
        COALESCE(a.rejected, 0) AS rejected,
        COALESCE(a.rm_rejected, 0) AS rmRejected,
        COALESCE(a.process_rejected, 0) AS processRejected,
        COALESCE(a.final_rejected, 0) AS finalRejected,
        pu.no_of_pos AS noOfPos,
        pu.po_qty AS poQty,
        pu.uom AS uom,
        v.vendor_code AS vendorCode
    FROM (
        SELECT DISTINCT poi_v.company_name AS company_name, ie_v.rio AS rio, poi_v.vendor_code AS vendor_code
        FROM inspection_calls icv
        JOIN pincode_poi_mapping poi_v ON poi_v.poi_code = icv.place_of_inspection
        LEFT JOIN ie_fields_mapping ie_v ON ie_v.pin_code = poi_v.pin_code AND ie_v.product = 'ERC'
        INNER JOIN (
            SELECT w.REQUESTID, w.STATUS, COALESCE(CASE WHEN w.REQUESTID LIKE 'ER-%' THEN red.ic_dt WHEN w.REQUESTID LIKE 'EP-%' THEN ped.ic_dt WHEN w.REQUESTID LIKE 'EF-%' THEN fed.ic_dt END, w.CREATEDDATE) AS CREATEDDATE
            FROM WORKFLOW_TRANSITION w
            INNER JOIN (SELECT REQUESTID, MAX(WORKFLOWTRANSITIONID) AS max_id
                        FROM WORKFLOW_TRANSITION GROUP BY REQUESTID) l
              ON w.REQUESTID = l.REQUESTID AND w.WORKFLOWTRANSITIONID = l.max_id
            LEFT JOIN (SELECT call_no, MAX(certificate_no) AS cert_no FROM inspection_complete_details GROUP BY call_no) icd ON icd.call_no = w.REQUESTID
            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM rm_ic_edit GROUP BY ic_number) red
                   ON red.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM PROCESS_IC_EDIT GROUP BY ic_number) ped
                   ON ped.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM FINAL_IC_EDIT GROUP BY ic_number) fed
                   ON fed.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
        ) wfv ON wfv.REQUESTID = icv.ic_number
        WHERE wfv.STATUS = 'SEND_CALL_TO_IBS'
          AND (:startDate IS NULL OR DATE(wfv.CREATEDDATE) >= :startDate)
          AND (:endDate IS NULL OR DATE(wfv.CREATEDDATE) <= :endDate)
        UNION
        SELECT DISTINCT poi_s.company_name AS company_name, ie_s.rio AS rio, poi_s.vendor_code AS vendor_code
        FROM process_line_final_result ps
        JOIN inspection_calls ics ON ics.ic_number = ps.inspection_call_no
        JOIN pincode_poi_mapping poi_s ON poi_s.poi_code = ics.place_of_inspection
        LEFT JOIN ie_fields_mapping ie_s ON ie_s.pin_code = poi_s.pin_code AND ie_s.product = 'ERC'
        WHERE COALESCE(ps.shearing_manufactured, 0) > 0
          AND (:startDate IS NULL OR DATE(ps.date_of_inspection) >= :startDate)
          AND (:endDate IS NULL OR DATE(ps.date_of_inspection) <= :endDate)
    ) v
    INNER JOIN (
        SELECT phu.vendor_code AS vendor_code,
               CASE WHEN LOWER(TRIM(piu.uom)) IN ('mt', 'mts', 'mts.', 'metric ton', 'ton', 'tons') THEN 'MT'
                    WHEN LOWER(TRIM(piu.uom)) LIKE 'set%' THEN 'Set'
                    ELSE 'Nos.' END AS uom,
               COUNT(DISTINCT phu.id) AS no_of_pos,
               COALESCE(SUM(piu.qty), 0) AS po_qty
        FROM po_header phu
        JOIN po_item piu ON piu.po_header_id = phu.id
        GROUP BY phu.vendor_code,
                 CASE WHEN LOWER(TRIM(piu.uom)) IN ('mt', 'mts', 'mts.', 'metric ton', 'ton', 'tons') THEN 'MT'
                      WHEN LOWER(TRIM(piu.uom)) LIKE 'set%' THEN 'Set'
                      ELSE 'Nos.' END
    ) pu ON pu.vendor_code = v.vendor_code
    LEFT JOIN (
        SELECT cx.vendor_code AS vendor_code,
               cx.uom AS uom,
               SUM(cx.manufactured) AS manufactured,
               SUM(cx.inspected) AS inspected,
               SUM(cx.rejected) AS rejected,
               SUM(cx.rm_rejected) AS rm_rejected,
               SUM(cx.process_rejected) AS process_rejected,
               SUM(cx.final_rejected) AS final_rejected
        FROM (
            SELECT c0.vendor_code AS vendor_code,
                   CASE WHEN LOWER(TRIM(c0.uom_raw)) IN ('mt', 'mts', 'mts.', 'metric ton', 'ton', 'tons') THEN 'MT'
                        WHEN LOWER(TRIM(c0.uom_raw)) LIKE 'set%' THEN 'Set'
                        ELSE 'Nos.' END AS uom,
                   c0.manufactured AS manufactured,
                   c0.inspected AS inspected,
                   c0.rejected AS rejected,
                   c0.rm_rejected AS rm_rejected,
                   c0.process_rejected AS process_rejected,
                   c0.final_rejected AS final_rejected
            FROM (
                SELECT poi_c.vendor_code AS vendor_code,
                       COALESCE(
                           (SELECT pi2.uom FROM po_item pi2
                             WHERE pi2.po_header_id = phc.id
                               AND (pi2.item_sr_no = SUBSTRING_INDEX(ic.po_serial_no, '/', -1) OR pi2.item_sr_no = ic.po_serial_no)
                             ORDER BY pi2.id LIMIT 1),
                           (SELECT pi3.uom FROM po_item pi3
                             WHERE pi3.po_header_id = phc.id ORDER BY pi3.id LIMIT 1),
                           ''
                       ) AS uom_raw,
                       COALESCE(cps.shearing_acc, 0) AS manufactured,
                       COALESCE(cps.total_proc, 0) AS inspected,
                       COALESCE(cf.rejected, 0) AS rejected,
                       COALESCE(cr.rm_rej, 0) AS rm_rejected,
                       COALESCE(cp.rej, 0) AS process_rejected,
                       COALESCE(cf.rejected, 0) AS final_rejected
                FROM inspection_calls ic
                JOIN pincode_poi_mapping poi_c ON poi_c.poi_code = ic.place_of_inspection
                INNER JOIN (
                    SELECT w.REQUESTID, w.STATUS, COALESCE(CASE WHEN w.REQUESTID LIKE 'ER-%' THEN red.ic_dt WHEN w.REQUESTID LIKE 'EP-%' THEN ped.ic_dt WHEN w.REQUESTID LIKE 'EF-%' THEN fed.ic_dt END, w.CREATEDDATE) AS CREATEDDATE
                    FROM WORKFLOW_TRANSITION w
                    INNER JOIN (SELECT REQUESTID, MAX(WORKFLOWTRANSITIONID) AS max_id
                                FROM WORKFLOW_TRANSITION GROUP BY REQUESTID) l
                      ON w.REQUESTID = l.REQUESTID AND w.WORKFLOWTRANSITIONID = l.max_id
                    LEFT JOIN (SELECT call_no, MAX(certificate_no) AS cert_no FROM inspection_complete_details GROUP BY call_no) icd ON icd.call_no = w.REQUESTID
                    LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM rm_ic_edit GROUP BY ic_number) red
                           ON red.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                    LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM PROCESS_IC_EDIT GROUP BY ic_number) ped
                           ON ped.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                    LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM FINAL_IC_EDIT GROUP BY ic_number) fed
                           ON fed.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
                ) wfc ON wfc.REQUESTID = ic.ic_number
                LEFT JOIN po_header phc ON phc.po_no COLLATE utf8mb4_unicode_ci = ic.po_no COLLATE utf8mb4_unicode_ci
                LEFT JOIN (SELECT inspection_call_no,
                                  SUM(qty_now_offered) AS offered,
                                  SUM(qty_now_passed) AS passed,
                                  SUM(qty_now_rejected) AS rejected
                           FROM final_cumulative_results GROUP BY inspection_call_no) cf
                       ON cf.inspection_call_no = ic.ic_number
                LEFT JOIN (SELECT inspection_call_no, SUM(weight_rejected_mt) AS rm_rej
                           FROM rm_heat_final_result GROUP BY inspection_call_no) cr
                       ON cr.inspection_call_no = ic.ic_number
                LEFT JOIN (SELECT REQUEST_ID, SUM(manufacture_qty) AS manu, SUM(rejected_qty) AS rej
                           FROM process_ie_qty GROUP BY REQUEST_ID) cp
                       ON cp.REQUEST_ID = ic.ic_number
                LEFT JOIN (SELECT inspection_call_no,
                                  SUM(COALESCE(shearing_accepted, 0)) AS shearing_acc,
                                  SUM(COALESCE(total_manufactured, 0)) AS total_proc
                           FROM process_line_final_result GROUP BY inspection_call_no) cps
                       ON cps.inspection_call_no = ic.ic_number
                WHERE wfc.STATUS = 'SEND_CALL_TO_IBS'
                  AND (:startDate IS NULL OR DATE(wfc.CREATEDDATE) >= :startDate)
                  AND (:endDate IS NULL OR DATE(wfc.CREATEDDATE) <= :endDate)
            ) c0
        ) cx
        GROUP BY cx.vendor_code, cx.uom
    ) a ON a.vendor_code = v.vendor_code AND a.uom = pu.uom
    LEFT JOIN (
        SELECT mm.vendor_code AS vendor_code,
               mm.uom AS uom,
               SUM(mm.shearing) AS manufactured
        FROM (
            SELECT m0.vendor_code AS vendor_code,
                   CASE WHEN LOWER(TRIM(m0.uom_raw)) IN ('mt', 'mts', 'mts.', 'metric ton', 'ton', 'tons') THEN 'MT'
                        WHEN LOWER(TRIM(m0.uom_raw)) LIKE 'set%' THEN 'Set'
                        ELSE 'Nos.' END AS uom,
                   m0.shearing AS shearing
            FROM (
                SELECT poi_m.vendor_code AS vendor_code,
                       COALESCE(
                           (SELECT pi2.uom FROM po_item pi2
                             WHERE pi2.po_header_id = phm.id
                               AND (pi2.item_sr_no = SUBSTRING_INDEX(icm.po_serial_no, '/', -1) OR pi2.item_sr_no = icm.po_serial_no)
                             ORDER BY pi2.id LIMIT 1),
                           (SELECT pi3.uom FROM po_item pi3 WHERE pi3.po_header_id = phm.id ORDER BY pi3.id LIMIT 1),
                           ''
                       ) AS uom_raw,
                       COALESCE(pm.shearing_manufactured, 0) AS shearing
                FROM process_line_final_result pm
                JOIN inspection_calls icm ON icm.ic_number = pm.inspection_call_no
                JOIN pincode_poi_mapping poi_m ON poi_m.poi_code = icm.place_of_inspection
                LEFT JOIN po_header phm ON phm.po_no COLLATE utf8mb4_unicode_ci = icm.po_no COLLATE utf8mb4_unicode_ci
                WHERE (:startDate IS NULL OR DATE(pm.date_of_inspection) >= :startDate)
                  AND (:endDate IS NULL OR DATE(pm.date_of_inspection) <= :endDate)
            ) m0
        ) mm
        GROUP BY mm.vendor_code, mm.uom
    ) m ON m.vendor_code = v.vendor_code AND m.uom = pu.uom
    ORDER BY v.company_name,
             CASE pu.uom WHEN 'Nos.' THEN 0 WHEN 'MT' THEN 1 ELSE 2 END
    """,
            countQuery = """
    SELECT COUNT(*)
    FROM (
        SELECT DISTINCT poi_v.company_name AS company_name, ie_v.rio AS rio, poi_v.vendor_code AS vendor_code
        FROM inspection_calls icv
        JOIN pincode_poi_mapping poi_v ON poi_v.poi_code = icv.place_of_inspection
        LEFT JOIN ie_fields_mapping ie_v ON ie_v.pin_code = poi_v.pin_code AND ie_v.product = 'ERC'
        INNER JOIN (
            SELECT w.REQUESTID, w.STATUS, COALESCE(CASE WHEN w.REQUESTID LIKE 'ER-%' THEN red.ic_dt WHEN w.REQUESTID LIKE 'EP-%' THEN ped.ic_dt WHEN w.REQUESTID LIKE 'EF-%' THEN fed.ic_dt END, w.CREATEDDATE) AS CREATEDDATE
            FROM WORKFLOW_TRANSITION w
            INNER JOIN (SELECT REQUESTID, MAX(WORKFLOWTRANSITIONID) AS max_id
                        FROM WORKFLOW_TRANSITION GROUP BY REQUESTID) l
              ON w.REQUESTID = l.REQUESTID AND w.WORKFLOWTRANSITIONID = l.max_id
            LEFT JOIN (SELECT call_no, MAX(certificate_no) AS cert_no FROM inspection_complete_details GROUP BY call_no) icd ON icd.call_no = w.REQUESTID
            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM rm_ic_edit GROUP BY ic_number) red
                   ON red.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM PROCESS_IC_EDIT GROUP BY ic_number) ped
                   ON ped.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM FINAL_IC_EDIT GROUP BY ic_number) fed
                   ON fed.ic_no = COALESCE(icd.cert_no, w.REQUESTID) COLLATE utf8mb4_unicode_ci
        ) wfv ON wfv.REQUESTID = icv.ic_number
        WHERE wfv.STATUS = 'SEND_CALL_TO_IBS'
          AND (:startDate IS NULL OR DATE(wfv.CREATEDDATE) >= :startDate)
          AND (:endDate IS NULL OR DATE(wfv.CREATEDDATE) <= :endDate)
        UNION
        SELECT DISTINCT poi_s.company_name AS company_name, ie_s.rio AS rio, poi_s.vendor_code AS vendor_code
        FROM process_line_final_result ps
        JOIN inspection_calls ics ON ics.ic_number = ps.inspection_call_no
        JOIN pincode_poi_mapping poi_s ON poi_s.poi_code = ics.place_of_inspection
        LEFT JOIN ie_fields_mapping ie_s ON ie_s.pin_code = poi_s.pin_code AND ie_s.product = 'ERC'
        WHERE COALESCE(ps.shearing_manufactured, 0) > 0
          AND (:startDate IS NULL OR DATE(ps.date_of_inspection) >= :startDate)
          AND (:endDate IS NULL OR DATE(ps.date_of_inspection) <= :endDate)
    ) v
    INNER JOIN (
        SELECT phu.vendor_code AS vendor_code,
               CASE WHEN LOWER(TRIM(piu.uom)) IN ('mt', 'mts', 'mts.', 'metric ton', 'ton', 'tons') THEN 'MT'
                    WHEN LOWER(TRIM(piu.uom)) LIKE 'set%' THEN 'Set'
                    ELSE 'Nos.' END AS uom
        FROM po_header phu
        JOIN po_item piu ON piu.po_header_id = phu.id
        GROUP BY phu.vendor_code,
                 CASE WHEN LOWER(TRIM(piu.uom)) IN ('mt', 'mts', 'mts.', 'metric ton', 'ton', 'tons') THEN 'MT'
                      WHEN LOWER(TRIM(piu.uom)) LIKE 'set%' THEN 'Set'
                      ELSE 'Nos.' END
    ) pu ON pu.vendor_code = v.vendor_code
    """,
            nativeQuery = true)
    Page<Object[]> fetchManufacturerSummaryByUom(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable);

  /*  @Query(value = """
            SELECT DISTINCT ic.ic_number
            FROM inspection_calls ic
            JOIN ie_poi_mapping ipm
                ON ic.place_of_inspection = ipm.POI_CODE
            WHERE ic.type_of_call = 'process'
            AND (
                    ipm.IE_USER_ID = :userId
                 OR ipm.IE_USER_ID IN (
                        SELECT IE_USER_ID
                        FROM process_ie_users
                        WHERE PROCESS_USER_ID = :userId
                    )
                )
            """, nativeQuery = true)
    List<String> findIcNumbersByUserId(@Param("userId") Long userId);
*/
  @Query(value = """
        SELECT DISTINCT ic.ic_number
        FROM inspection_calls ic

        LEFT JOIN ie_poi_mapping ipm
            ON ic.place_of_inspection = ipm.POI_CODE

        LEFT JOIN user_master um
            ON um.userid = :userId

        LEFT JOIN poi_process_ie_mapping ppim
            ON ic.place_of_inspection = ppim.poi_code

        WHERE ic.type_of_call = 'process'
        AND (
                ipm.IE_USER_ID = :userId
                OR ppim.employee_code = um.EMPLOYEE_CODE
            )
        """, nativeQuery = true)
  List<String> findIcNumbersByUserId(@Param("userId") Long userId);

  /** All process (EP) inspection call numbers, newest first. Used by the admin Process Defect Summary. */
  @Query(value = """
        SELECT ic.ic_number
        FROM inspection_calls ic
        WHERE ic.type_of_call = 'process'
          AND ic.ic_number IS NOT NULL AND ic.ic_number <> ''
        GROUP BY ic.ic_number
        ORDER BY MAX(ic.id) DESC
        """, nativeQuery = true)
  List<String> findAllProcessIcNumbers();

  // ---------- ERC Raw Material Status report (Railway Board), one row per unit (POI) ----------

  /** b. RM procured = RM offered qty (MT) of all raw material calls: [poi, company, unit, offeredMt]. */
  @Query(value = """
        SELECT ic.place_of_inspection, MAX(ic.company_name), MAX(ic.unit_name),
               COALESCE(SUM(rmd.total_offered_qty_mt), 0),
               COALESCE(SUM(rmd.offered_qty_erc), 0),
               COALESCE(SUM(rmd.offered_qty_erc), 0)
        FROM inspection_calls ic
        JOIN rm_inspection_details rmd ON rmd.ic_id = ic.id
        WHERE (UPPER(ic.type_of_call) LIKE '%RAW%' OR ic.ic_number LIKE 'ER%')
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%CANCEL%'
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%WITHDRAW%'
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%REJECT%'
          AND UPPER(COALESCE(ic.status, '')) <> 'BLOCKED'
          AND UPPER(COALESCE(ic.call_category, '')) NOT LIKE '%DIVERT%'
          AND UPPER(COALESCE(ic.call_nature, '')) NOT LIKE '%DIVERT%'
          AND COALESCE(ic.is_diverted_material, 0) = 0
          AND (ic.diversion_request_no IS NULL OR TRIM(ic.diversion_request_no) = '')
          AND NOT EXISTS (
              SELECT 1 FROM workflow_transition wt
              WHERE wt.requestid = ic.ic_number
                AND (
                    UPPER(COALESCE(wt.status, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.status, '')) LIKE '%CANCEL%'
                    OR UPPER(COALESCE(wt.status, '')) LIKE '%REJECT%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%CANCEL%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%REJECT%'
                    OR UPPER(COALESCE(wt.job_status, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.job_status, '')) LIKE '%CANCEL%'
                )
          )
          AND NOT EXISTS (
              SELECT 1 FROM call_cancellation_details ccd
              WHERE ccd.call_number = ic.ic_number
          )
          AND ic.place_of_inspection IS NOT NULL AND ic.place_of_inspection <> ''
          AND (:fromDate IS NULL OR DATE(ic.created_at) >= :fromDate)
          AND (:toDate IS NULL OR DATE(ic.created_at) <= :toDate)
        GROUP BY ic.place_of_inspection
        """, nativeQuery = true)
  List<Object[]> sumRmOfferedMtByPoi(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);

  /**
   * c. RM inspected, from the heat results of each RM call (rm_heat_final_result):
   * MT = weight_accepted_mt, Nos = accepted_qty_mt (holds the ERC count despite the name).
   * Returns [poi, company, unit, inspectedMt, inspectedNos]. Heats still PENDING are not counted.
   */
  @Query(value = """
        SELECT ic.place_of_inspection, MAX(ic.company_name), MAX(ic.unit_name),
               COALESCE(SUM(r.weight_accepted_mt), 0),
               COALESCE(SUM(r.accepted_qty_mt), 0)
        FROM inspection_calls ic
        JOIN rm_heat_final_result r
          ON r.inspection_call_no COLLATE utf8mb4_unicode_ci = ic.ic_number COLLATE utf8mb4_unicode_ci
        WHERE UPPER(COALESCE(r.status, '')) <> 'PENDING'
          AND (UPPER(ic.type_of_call) LIKE '%RAW%' OR ic.ic_number LIKE 'ER%')
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%CANCEL%'
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%WITHDRAW%'
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%REJECT%'
          AND UPPER(COALESCE(ic.status, '')) <> 'BLOCKED'
          AND UPPER(COALESCE(ic.call_category, '')) NOT LIKE '%DIVERT%'
          AND UPPER(COALESCE(ic.call_nature, '')) NOT LIKE '%DIVERT%'
          AND COALESCE(ic.is_diverted_material, 0) = 0
          AND (ic.diversion_request_no IS NULL OR TRIM(ic.diversion_request_no) = '')
          AND NOT EXISTS (
              SELECT 1 FROM workflow_transition wt
              WHERE wt.requestid = ic.ic_number
                AND (
                    UPPER(COALESCE(wt.status, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.status, '')) LIKE '%CANCEL%'
                    OR UPPER(COALESCE(wt.status, '')) LIKE '%REJECT%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%CANCEL%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%REJECT%'
                    OR UPPER(COALESCE(wt.job_status, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.job_status, '')) LIKE '%CANCEL%'
                )
          )
          AND NOT EXISTS (
              SELECT 1 FROM call_cancellation_details ccd
              WHERE ccd.call_number = ic.ic_number
          )
          AND ic.place_of_inspection IS NOT NULL AND ic.place_of_inspection <> ''
          AND (:fromDate IS NULL OR DATE(ic.created_at) >= :fromDate)
          AND (:toDate IS NULL OR DATE(ic.created_at) <= :toDate)
        GROUP BY ic.place_of_inspection
        """, nativeQuery = true)
  List<Object[]> sumRmInspectedMtByPoi(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);

  /**
   * e. Processed = offered qty of process calls: [poi, company, unit, offeredPieces, offeredMt].
   * Pieces -> MT with the vendor call form's kg-per-ERC factors: MK-III 0.91, J 0.915, otherwise MK-V 1.14.
   */
  @Query(value = """
        SELECT ic.place_of_inspection, MAX(ic.company_name), MAX(ic.unit_name),
               COALESCE(SUM(pid.offered_qty), 0),
               COALESCE(SUM(COALESCE(pid.offered_qty, 0) *
                   CASE
                     WHEN UPPER(COALESCE(ic.erc_type, '')) LIKE '%MK-III%' OR UPPER(COALESCE(ic.erc_type, '')) LIKE '%MKIII%'
                       OR UPPER(COALESCE(ic.erc_type, '')) LIKE '%MK 3%' OR UPPER(COALESCE(ic.erc_type, '')) LIKE '%MK-3%' THEN 0.91
                     WHEN UPPER(COALESCE(ic.erc_type, '')) LIKE '%J%' THEN 0.915
                     ELSE 1.14
                   END) / 1000, 0)
        FROM inspection_calls ic
        JOIN process_inspection_details pid ON pid.ic_id = ic.id
        WHERE (UPPER(ic.type_of_call) LIKE '%PROCESS%' OR ic.ic_number LIKE 'EP%')
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%CANCEL%'
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%WITHDRAW%'
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%REJECT%'
          AND UPPER(COALESCE(ic.status, '')) <> 'BLOCKED'
          AND UPPER(COALESCE(ic.call_category, '')) NOT LIKE '%DIVERT%'
          AND UPPER(COALESCE(ic.call_nature, '')) NOT LIKE '%DIVERT%'
          AND COALESCE(ic.is_diverted_material, 0) = 0
          AND (ic.diversion_request_no IS NULL OR TRIM(ic.diversion_request_no) = '')
          AND NOT EXISTS (
              SELECT 1 FROM workflow_transition wt
              WHERE wt.requestid = ic.ic_number
                AND (
                    UPPER(COALESCE(wt.status, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.status, '')) LIKE '%CANCEL%'
                    OR UPPER(COALESCE(wt.status, '')) LIKE '%REJECT%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%CANCEL%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%REJECT%'
                    OR UPPER(COALESCE(wt.job_status, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.job_status, '')) LIKE '%CANCEL%'
                )
          )
          AND NOT EXISTS (
              SELECT 1 FROM call_cancellation_details ccd
              WHERE ccd.call_number = ic.ic_number
          )
          AND ic.place_of_inspection IS NOT NULL AND ic.place_of_inspection <> ''
          AND (:fromDate IS NULL OR DATE(ic.created_at) >= :fromDate)
          AND (:toDate IS NULL OR DATE(ic.created_at) <= :toDate)
        GROUP BY ic.place_of_inspection
        """, nativeQuery = true)
  List<Object[]> sumProcessOfferedByPoi(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);

  /** c. RM offered qty (MT) grouped by vendor: [vendor_code, company, offeredMt]. */
  @Query(value = """
        SELECT COALESCE(NULLIF(poi.vendor_code, ''), ic.place_of_inspection) AS vendor_code,
               MAX(COALESCE(NULLIF(poi.company_name, ''), ic.company_name)),
               COALESCE(SUM(rmd.total_offered_qty_mt), 0),
               COALESCE(SUM(rmd.offered_qty_erc), 0)
        FROM inspection_calls ic
        JOIN rm_inspection_details rmd ON rmd.ic_id = ic.id
        LEFT JOIN pincode_poi_mapping poi ON (poi.poi_code = ic.place_of_inspection OR TRIM(LEADING ':' FROM poi.poi_code) = TRIM(LEADING ':' FROM ic.place_of_inspection))
        WHERE (UPPER(ic.type_of_call) LIKE '%RAW%' OR ic.ic_number LIKE 'ER%')
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%CANCEL%'
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%WITHDRAW%'
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%REJECT%'
          AND UPPER(COALESCE(ic.status, '')) <> 'BLOCKED'
          AND UPPER(COALESCE(ic.call_category, '')) NOT LIKE '%DIVERT%'
          AND UPPER(COALESCE(ic.call_nature, '')) NOT LIKE '%DIVERT%'
          AND COALESCE(ic.is_diverted_material, 0) = 0
          AND (ic.diversion_request_no IS NULL OR TRIM(ic.diversion_request_no) = '')
          AND NOT EXISTS (
              SELECT 1 FROM workflow_transition wt
              WHERE wt.requestid = ic.ic_number
                AND (
                    UPPER(COALESCE(wt.status, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.status, '')) LIKE '%CANCEL%'
                    OR UPPER(COALESCE(wt.status, '')) LIKE '%REJECT%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%CANCEL%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%REJECT%'
                    OR UPPER(COALESCE(wt.job_status, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.job_status, '')) LIKE '%CANCEL%'
                )
          )
          AND NOT EXISTS (
              SELECT 1 FROM call_cancellation_details ccd
              WHERE ccd.call_number = ic.ic_number
          )
          AND ic.place_of_inspection IS NOT NULL AND ic.place_of_inspection <> ''
          AND (:fromDate IS NULL OR DATE(ic.created_at) >= :fromDate)
          AND (:toDate IS NULL OR DATE(ic.created_at) <= :toDate)
        GROUP BY COALESCE(NULLIF(poi.vendor_code, ''), ic.place_of_inspection)
        """, nativeQuery = true)
  List<Object[]> sumRmOfferedMtByVendor(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);

  /** e. Process calls offered qty (MT & pieces) grouped by vendor: [vendor_code, company, offeredPieces, offeredMt]. */
  @Query(value = """
        SELECT COALESCE(NULLIF(poi.vendor_code, ''), ic.place_of_inspection) AS vendor_code,
               MAX(COALESCE(NULLIF(poi.company_name, ''), ic.company_name)),
               COALESCE(SUM(pid.offered_qty), 0),
               COALESCE(SUM(COALESCE(pid.offered_qty, 0) *
                   CASE
                     WHEN UPPER(COALESCE(ic.erc_type, '')) LIKE '%MK-III%' OR UPPER(COALESCE(ic.erc_type, '')) LIKE '%MKIII%'
                       OR UPPER(COALESCE(ic.erc_type, '')) LIKE '%MK 3%' OR UPPER(COALESCE(ic.erc_type, '')) LIKE '%MK-3%' THEN 0.91
                     WHEN UPPER(COALESCE(ic.erc_type, '')) LIKE '%J%' THEN 0.915
                     ELSE 1.14
                   END) / 1000, 0)
        FROM inspection_calls ic
        JOIN process_inspection_details pid ON pid.ic_id = ic.id
        LEFT JOIN pincode_poi_mapping poi ON (poi.poi_code = ic.place_of_inspection OR TRIM(LEADING ':' FROM poi.poi_code) = TRIM(LEADING ':' FROM ic.place_of_inspection))
        WHERE (UPPER(ic.type_of_call) LIKE '%PROCESS%' OR ic.ic_number LIKE 'EP%')
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%CANCEL%'
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%WITHDRAW%'
          AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%REJECT%'
          AND UPPER(COALESCE(ic.status, '')) <> 'BLOCKED'
          AND UPPER(COALESCE(ic.call_category, '')) NOT LIKE '%DIVERT%'
          AND UPPER(COALESCE(ic.call_nature, '')) NOT LIKE '%DIVERT%'
          AND COALESCE(ic.is_diverted_material, 0) = 0
          AND (ic.diversion_request_no IS NULL OR TRIM(ic.diversion_request_no) = '')
          AND NOT EXISTS (
              SELECT 1 FROM workflow_transition wt
              WHERE wt.requestid = ic.ic_number
                AND (
                    UPPER(COALESCE(wt.status, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.status, '')) LIKE '%CANCEL%'
                    OR UPPER(COALESCE(wt.status, '')) LIKE '%REJECT%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%CANCEL%'
                    OR UPPER(COALESCE(wt.action, '')) LIKE '%REJECT%'
                    OR UPPER(COALESCE(wt.job_status, '')) LIKE '%WITHDRAW%'
                    OR UPPER(COALESCE(wt.job_status, '')) LIKE '%CANCEL%'
                )
          )
          AND NOT EXISTS (
              SELECT 1 FROM call_cancellation_details ccd
              WHERE ccd.call_number = ic.ic_number
          )
          AND ic.place_of_inspection IS NOT NULL AND ic.place_of_inspection <> ''
          AND (:fromDate IS NULL OR DATE(ic.created_at) >= :fromDate)
          AND (:toDate IS NULL OR DATE(ic.created_at) <= :toDate)
        GROUP BY COALESCE(NULLIF(poi.vendor_code, ''), ic.place_of_inspection)
        """, nativeQuery = true)
  List<Object[]> sumProcessOfferedByVendor(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);

    @Query(value = """
    SELECT place_of_inspection 
    FROM inspection_calls 
    WHERE ic_number = :callNo
    LIMIT 1
""", nativeQuery = true)
    String findPoiByCallNo(@Param("callNo") String callNo);


    @Query(value = """
    SELECT place_of_inspection
    FROM inspection_calls
    WHERE ic_number = :icNumber
""", nativeQuery = true)
    String findPlaceOfInspectionByIcNumber(@Param("icNumber") String icNumber);

    @Query(value = """
        SELECT
            DATE_FORMAT(ic.created_at, '%Y-%m') AS month,

            COALESCE(SUM(
                CASE
                    WHEN f.qty_now_offered IS NOT NULL
                         THEN f.qty_now_offered
                    ELSE p.manufacture_qty
                END
            ),0) AS manufactured,

            COALESCE(SUM(f.qty_now_passed),0) AS inspected,
            COALESCE(SUM(f.qty_now_rejected),0) AS rejected,

            COALESCE(SUM(r.weight_rejected_mt),0) AS rmRejected,
            COALESCE(SUM(p.rejected_qty),0) AS processRejected,
            COALESCE(SUM(f.qty_now_rejected),0) AS finalRejected

        FROM inspection_calls ic

        LEFT JOIN final_cumulative_results f
               ON f.inspection_call_no = ic.ic_number

        LEFT JOIN rm_heat_final_result r
               ON r.inspection_call_no = ic.ic_number

        LEFT JOIN process_ie_qty p
               ON p.REQUEST_ID = ic.ic_number

        JOIN pincode_poi_mapping poi
               ON poi.poi_code = ic.place_of_inspection

        WHERE ic.created_at BETWEEN :startDate AND :endDate
          AND poi.company_name = :companyName

        GROUP BY DATE_FORMAT(ic.created_at, '%Y-%m')
        ORDER BY month
        """, nativeQuery = true)
    List<Object[]> fetchCompanyMonthWiseSummary(
            LocalDate startDate,
            LocalDate endDate,
            String companyName);

    @Query(value = """

SELECT
    COALESCE(ic.company_name, poi.company_name) AS manufacturer,
    DATE_FORMAT(ic.created_at, '%Y-%m') AS month,

    -- PROCESS TOTALS
    COALESCE(SUM(pl.total_manufactured),0) AS inspected,

    COALESCE(SUM(pl.shearing_accepted),0) AS accepted,

    COALESCE(SUM(pl.total_rejected),0) AS processRejected,

    CASE 
        WHEN SUM(pl.total_manufactured) = 0 THEN 0
        ELSE (SUM(pl.total_rejected) * 100.0 / SUM(pl.total_manufactured))
    END AS processRejPercent,

    -- SHEARING
    COALESCE(SUM(psd.length_cut_bar_rejected),0),
    COALESCE(SUM(psd.improper_dia_rejected),0),
    COALESCE(SUM(psd.sharp_edges_rejected),0),
    COALESCE(SUM(psd.cracked_edges_rejected),0),

    -- TURNING
    COALESCE(SUM(ptd.parallel_length_rejected),0),
    COALESCE(SUM(ptd.full_turning_length_rejected),0),
    COALESCE(SUM(ptd.turning_dia_rejected),0),

    -- FORGING
    COALESCE(SUM(pfd.forging_temp_rejected),0),
    COALESCE(SUM(pfd.forging_stabilisation_rejection_rejected),0),
    COALESCE(SUM(pfd.improper_forging_rejected),0),
    COALESCE(SUM(pfd.forging_defect_rejected),0),
    COALESCE(SUM(pfd.embossing_defect_rejected),0),

    -- TEMPERING
    COALESCE(SUM(tpd.tempering_temperature_rejected),0),
    COALESCE(SUM(tpd.tempering_duration_rejected),0),

    -- QUENCHING
    COALESCE(SUM(qd.quenching_temperature_rejected),0),
    COALESCE(SUM(qd.quenching_duration_rejected),0),
    COALESCE(SUM(qd.quenching_hardness_rejected),0),
    COALESCE(SUM(qd.box_gauge_rejected),0),
    COALESCE(SUM(qd.flat_bearing_area_rejected),0),

    -- MPI
    COALESCE(SUM(mpi.mpi_rejected),0),

    -- FINISHING
    COALESCE(SUM(fd.paint_identification_rejected),0),
    COALESCE(SUM(fd.erc_coating_rejected),0)

FROM inspection_calls ic

LEFT JOIN pincode_poi_mapping poi
    ON poi.poi_code = ic.place_of_inspection

-- AGGREGATED PL (NO INFLATION)
LEFT JOIN (
    SELECT inspection_call_no,
           SUM(total_manufactured) AS total_manufactured,
           SUM(total_rejected) AS total_rejected,
            SUM(shearing_accepted) AS shearing_accepted
    FROM process_line_final_result
    GROUP BY inspection_call_no
) pl ON pl.inspection_call_no = ic.ic_number

-- SHEARING
LEFT JOIN (
    SELECT inspection_call_no,
           SUM(length_cut_bar_rejected) AS length_cut_bar_rejected,
           SUM(improper_dia_rejected) AS improper_dia_rejected,
           SUM(sharp_edges_rejected) AS sharp_edges_rejected,
           SUM(cracked_edges_rejected) AS cracked_edges_rejected
    FROM process_shearing_data
    GROUP BY inspection_call_no
) psd ON psd.inspection_call_no = ic.ic_number

-- TURNING
LEFT JOIN (
    SELECT inspection_call_no,
           SUM(parallel_length_rejected) AS parallel_length_rejected,
           SUM(full_turning_length_rejected) AS full_turning_length_rejected,
           SUM(turning_dia_rejected) AS turning_dia_rejected
    FROM process_turning_data
    GROUP BY inspection_call_no
) ptd ON ptd.inspection_call_no = ic.ic_number

-- FORGING
LEFT JOIN (
    SELECT inspection_call_no,
           SUM(forging_temp_rejected) AS forging_temp_rejected,
           SUM(forging_stabilisation_rejection_rejected) AS forging_stabilisation_rejection_rejected,
           SUM(improper_forging_rejected) AS improper_forging_rejected,
           SUM(forging_defect_rejected) AS forging_defect_rejected,
           SUM(embossing_defect_rejected) AS embossing_defect_rejected
    FROM process_forging_data
    GROUP BY inspection_call_no
) pfd ON pfd.inspection_call_no = ic.ic_number

-- TEMPERING
LEFT JOIN (
    SELECT inspection_call_no,
           SUM(tempering_temperature_rejected) AS tempering_temperature_rejected,
           SUM(tempering_duration_rejected) AS tempering_duration_rejected
    FROM process_tempering_data
    GROUP BY inspection_call_no
) tpd ON tpd.inspection_call_no = ic.ic_number

-- QUENCHING
LEFT JOIN (
    SELECT inspection_call_no,
           SUM(quenching_temperature_rejected) AS quenching_temperature_rejected,
           SUM(quenching_duration_rejected) AS quenching_duration_rejected,
           SUM(quenching_hardness_rejected) AS quenching_hardness_rejected,
           SUM(box_gauge_rejected) AS box_gauge_rejected,
           SUM(flat_bearing_area_rejected) AS flat_bearing_area_rejected
    FROM process_quenching_data
    GROUP BY inspection_call_no
) qd ON qd.inspection_call_no = ic.ic_number

-- MPI
LEFT JOIN (
    SELECT inspection_call_no,
           SUM(mpi_rejected) AS mpi_rejected
    FROM process_mpi_data
    GROUP BY inspection_call_no
) mpi ON mpi.inspection_call_no = ic.ic_number

-- FINISHING
LEFT JOIN (
    SELECT inspection_call_no,
           SUM(paint_identification_rejected) AS paint_identification_rejected,
           SUM(erc_coating_rejected) AS erc_coating_rejected
    FROM process_testing_finishing_data
    GROUP BY inspection_call_no
) fd ON fd.inspection_call_no = ic.ic_number

WHERE ic.created_at BETWEEN :startDate AND :endDate
  AND COALESCE(ic.company_name, poi.company_name) = :companyName

GROUP BY
    COALESCE(ic.company_name, poi.company_name),
    DATE_FORMAT(ic.created_at, '%Y-%m')

ORDER BY month

""", nativeQuery = true)
    List<Object[]> fetchProcessMonthWiseData(
            LocalDate startDate,
            LocalDate endDate,
            String companyName);

    List<InspectionCall> findByPoNo(String poNo);

    /**
     * Fetch distinct company + unit combinations with their latest ic_number,
     * used for SQC report Cp/Cpk calculation.
     * Returns: [company_name, unit_address, ic_number]
     */
    @Query(value = """
        SELECT ic.company_name, ic.unit_address, ic.ic_number
        FROM inspection_calls ic
        WHERE ic.type_of_call = 'process'
          AND ic.unit_address IS NOT NULL
          AND ic.ic_number IS NOT NULL
        ORDER BY ic.company_name, ic.unit_address, ic.id DESC
        """, nativeQuery = true)
    List<Object[]> findCompanyUnitIcNumbers();

    @Query(value = """
            SELECT DISTINCT ic.po_no, ph.rly_short_name
            FROM inspection_calls ic
            JOIN po_header ph ON ph.po_no COLLATE utf8mb4_unicode_ci = ic.po_no COLLATE utf8mb4_unicode_ci
            WHERE ic.company_name = :manufacturer
            """, nativeQuery = true)
    List<Object[]> findPoNumbersByManufacturer(@Param("manufacturer") String manufacturer);

    @Query(value = """
            SELECT DISTINCT ic.ic_number
            FROM inspection_calls ic
            WHERE ic.po_no = :poNo AND ic.company_name = :manufacturer
            """, nativeQuery = true)
    List<String> findCallNumbersByPoNoAndManufacturer(@Param("poNo") String poNo, @Param("manufacturer") String manufacturer);


    @Query(value = """

    SELECT

        ic.ic_number AS callNumber,

        CASE
            WHEN ic.ic_number LIKE 'ER%' THEN 'Raw Material'
            WHEN ic.ic_number LIKE 'EP%' THEN 'Process'
            WHEN ic.ic_number LIKE 'EF%' THEN 'Final'
            ELSE NULL
        END AS productAndStageOfInspection,

        CONCAT(ph.rly_short_name, '-', ic.po_serial_no) AS poNumber,

        pi.delivery_date AS deliveryDate,

        pi.extended_delivery_date AS expectedDeliveryDate,

        ph.vendor_details AS vendorName,

        ic.desired_inspection_date AS inspectionDesiredDate,

        ic.created_at AS callDate,

        COALESCE(
            CASE
                WHEN ic.ic_number LIKE 'EP%' THEN (
                    SELECT GROUP_CONCAT(DISTINCT CONCAT(ieu.full_name, ' - ', ieu.employee_code) SEPARATOR ', ')
                    FROM workflow_transition wa JOIN user_master ieu ON ieu.userid = wa.assigned_to_user
                    WHERE wa.requestid = ic.ic_number
                )
                ELSE (
                    SELECT CONCAT(ieu.full_name, ' - ', ieu.employee_code)
                    FROM workflow_transition wa JOIN user_master ieu ON ieu.userid = wa.assigned_to_user
                    WHERE wa.requestid = ic.ic_number
                      AND wa.assigned_to_user IS NOT NULL
                    ORDER BY wa.workflowtransitionid DESC
                    LIMIT 1
                )
            END,
        CASE
                
                    WHEN ic.ic_number LIKE 'EP%' THEN (
                
                        SELECT GROUP_CONCAT(
                            CONCAT(
                                ppim.employee_code,
                                ' - ',
                                um.full_name
                            )
                        )
                
                        FROM poi_process_ie_mapping ppim
                
                        JOIN user_master um
                            ON um.employee_code COLLATE utf8mb4_unicode_ci = ppim.employee_code COLLATE utf8mb4_unicode_ci

                        WHERE ppim.poi_code = ic.place_of_inspection
                    )
                
                    ELSE (
                
                        SELECT CONCAT(
                            ipm.employee_code,
                            ' - ',
                            um.full_name
                        )
                
                        FROM ie_pincode_poi_mapping ipm
                
                        JOIN user_master um
                            ON um.employee_code COLLATE utf8mb4_unicode_ci = ipm.employee_code COLLATE utf8mb4_unicode_ci

                        WHERE ipm.poi_code = ic.place_of_inspection

                        LIMIT 1
                    )
                
                END) AS ieName,

        COALESCE(
            CASE
                WHEN ic.ic_number LIKE 'EP%' THEN (
                    SELECT GROUP_CONCAT(DISTINCT CONCAT(cmu.employee_code, ' - ', cmu.full_name) SEPARATOR ', ')
                    FROM workflow_transition wa JOIN user_master ieu ON ieu.userid = wa.assigned_to_user
                    JOIN user_master cmu ON cmu.userid = ieu.controlling_manager_id
                    WHERE wa.requestid = ic.ic_number
                )
                ELSE (
                    SELECT CONCAT(cmu.employee_code, ' - ', cmu.full_name)
                    FROM workflow_transition wa JOIN user_master ieu ON ieu.userid = wa.assigned_to_user
                    JOIN user_master cmu ON cmu.userid = ieu.controlling_manager_id
                    WHERE wa.requestid = ic.ic_number
                      AND wa.assigned_to_user IS NOT NULL
                    ORDER BY wa.workflowtransitionid DESC
                    LIMIT 1
                )
            END,
            (CASE WHEN ic.ic_number LIKE 'EP%' THEN (
                 SELECT GROUP_CONCAT(DISTINCT CONCAT(cmu.employee_code, ' - ', cmu.full_name) SEPARATOR ', ')
                 FROM poi_process_ie_mapping ppim
                 JOIN user_master ieu ON ieu.employee_code COLLATE utf8mb4_unicode_ci = ppim.employee_code COLLATE utf8mb4_unicode_ci
                 JOIN user_master cmu ON cmu.userid = ieu.controlling_manager_id
                 WHERE ppim.poi_code = ic.place_of_inspection)
             ELSE (
                 SELECT CONCAT(cmu.employee_code, ' - ', cmu.full_name)
                 FROM user_master ieu
                 JOIN user_master cmu ON cmu.userid = ieu.controlling_manager_id
                 WHERE ieu.employee_code COLLATE utf8mb4_unicode_ci = (
                     SELECT ipm.employee_code FROM ie_pincode_poi_mapping ipm
                     WHERE ipm.poi_code = ic.place_of_inspection LIMIT 1) COLLATE utf8mb4_unicode_ci
                 LIMIT 1)
             END)) AS cmName,

        COALESCE(
            (
                SELECT NULLIF(TRIM(um_ie0.Region), '')
                FROM workflow_transition wt_ie0
                JOIN user_master um_ie0 ON um_ie0.userid = wt_ie0.assigned_to_user
                WHERE wt_ie0.requestid = ic.ic_number AND um_ie0.Region IS NOT NULL AND TRIM(um_ie0.Region) <> ''
                ORDER BY wt_ie0.workflowtransitionid DESC
                LIMIT 1
            ),
            (
                SELECT ifm.rio
                FROM pincode_poi_mapping ppm
                JOIN ie_fields_mapping ifm
                    ON ifm.pin_code = ppm.pin_code
                    AND ifm.product = 'ERC'
                WHERE ppm.poi_code = ic.place_of_inspection
                   OR TRIM(LEADING ':' FROM ppm.poi_code) = TRIM(LEADING ':' FROM ic.place_of_inspection)
                LIMIT 1
            ),
            (
                SELECT wt_rio.rio
                FROM workflow_transition wt_rio
                WHERE wt_rio.requestid = ic.ic_number AND wt_rio.rio IS NOT NULL AND TRIM(wt_rio.rio) <> ''
                ORDER BY wt_rio.workflowtransitionid DESC
                LIMIT 1
            ),
            (
                SELECT um_ie.Region
                FROM workflow_transition wt_ie
                JOIN user_master um_ie ON um_ie.userid = wt_ie.assigned_to_user
                WHERE wt_ie.requestid = ic.ic_number AND um_ie.Region IS NOT NULL AND TRIM(um_ie.Region) <> ''
                ORDER BY wt_ie.workflowtransitionid DESC
                LIMIT 1
            ),
            (
                SELECT ip_fallback.rio
                FROM ie_pincode_poi_mapping ipm
                JOIN ie_profile ip_fallback ON ip_fallback.employee_code = ipm.employee_code
                WHERE ipm.poi_code = ic.place_of_inspection
                   OR TRIM(LEADING ':' FROM ipm.poi_code) = TRIM(LEADING ':' FROM ic.place_of_inspection)
                LIMIT 1
            )
        ) AS ritesRio,

        (

            SELECT

                CASE

                    WHEN wt.status = 'CREATED'
                        THEN 'Pending for Call Desk Verification'

                    WHEN wt.status IN ('VERIFIED', 'CALL_REGISTERED')
                        THEN 'Pending - Assigned to IE'

                    WHEN wt.status = 'IE_SCHEDULED'
                        THEN 'Pending - Schedule'

                    WHEN wt.status IN (
                        'INITIATE_INSPECTION',
                        'VERIFY_PO_DETAILS',
                        'ENTER_SHIFT_DETAILS_AND_START_INSPECTION',
                        'PAUSE_INSPECTION_RESUME_NEXT_DAY'
                    )
                        THEN 'Under Inspection'

                    WHEN wt.status IN ('INSPECTION_COMPLETE_CONFIRM', 'GENERATE_IC', 'DSC_SIGN_IC')
                        THEN 'Pending for IC Issue'

                    WHEN wt.status = 'SEND_CALL_TO_IBS'
                        THEN 'Completed'

                    WHEN wt.status IN ('CANCELLED', 'CANCEL', 'CALL_CANCELLED')
                        THEN 'Completed (Cancelled)'

                    WHEN wt.status IN ('WITHDRAW', 'WITHDRAWN')
                        THEN 'Completed (Withdrawn)'

                    WHEN wt.status IN ('REJECTED', 'REJECT', 'CALL_REJECTED')
                        THEN 'Completed (Rejected)'

                    ELSE wt.status

                END

            FROM workflow_transition wt

            WHERE wt.workflowtransitionid = (

                SELECT MAX(wt2.workflowtransitionid)

                FROM workflow_transition wt2

                WHERE wt2.requestid = ic.ic_number
            )

        ) AS status

    FROM inspection_calls ic

    LEFT JOIN po_header ph
        ON ph.po_no = ic.po_no

    LEFT JOIN po_item pi
                ON pi.po_header_id = ph.id
                AND pi.item_sr_no =
                    SUBSTRING_INDEX(ic.po_serial_no, '/', -1)

    LEFT JOIN (

        SELECT DISTINCT wa.requestid AS rid

        FROM workflow_transition wa

        JOIN user_master ieu ON ieu.userid = wa.assigned_to_user

        WHERE (ieu.controlling_manager_id = :cmUserId OR wa.assigned_to_user = :cmUserId)

    ) cmc ON cmc.rid = ic.ic_number


    WHERE ic.created_at BETWEEN :startDateTime AND :endDateTime

      AND (:cmUserId = 0 OR cmc.rid IS NOT NULL)

    ORDER BY ic.created_at DESC

    """,
            nativeQuery = true)
    List<Object[]> getInspectionCallsReport(
            @Param("startDateTime") LocalDateTime startDateTime,
            @Param("endDateTime") LocalDateTime endDateTime,
            @Param("cmUserId") Integer cmUserId
    );


    @Query(value = """

    SELECT

        ic.ic_number AS callNumber,

        CASE
            WHEN ic.ic_number LIKE 'ER%' THEN 'Raw Material'
            WHEN ic.ic_number LIKE 'EP%' THEN 'Process'
            WHEN ic.ic_number LIKE 'EF%' THEN 'Final'
            ELSE NULL
        END AS productAndStageOfInspection,

        CONCAT(ph.rly_short_name, '-', ic.po_serial_no) AS poNumber,

        pi.delivery_date AS deliveryDate,

        pi.extended_delivery_date AS expectedDeliveryDate,

        ph.vendor_details AS vendorName,

        ic.desired_inspection_date AS inspectionDesiredDate,

        ic.created_at AS callDate,

        COALESCE(
            CASE
                WHEN ic.ic_number LIKE 'EP%' THEN (
                    SELECT GROUP_CONCAT(DISTINCT CONCAT(ieu.full_name, ' - ', ieu.employee_code) SEPARATOR ', ')
                    FROM workflow_transition wa JOIN user_master ieu ON ieu.userid = wa.assigned_to_user
                    WHERE wa.requestid = ic.ic_number
                )
                ELSE (
                    SELECT CONCAT(ieu.full_name, ' - ', ieu.employee_code)
                    FROM workflow_transition wa JOIN user_master ieu ON ieu.userid = wa.assigned_to_user
                    WHERE wa.requestid = ic.ic_number
                      AND wa.assigned_to_user IS NOT NULL
                    ORDER BY wa.workflowtransitionid DESC
                    LIMIT 1
                )
            END,
        CASE

            WHEN ic.ic_number LIKE 'EP%' THEN (

                SELECT GROUP_CONCAT(DISTINCT CONCAT(
                    um.FULL_NAME,
                    ' - ',
                    ppim.employee_code
                ) SEPARATOR ', ')

                FROM poi_process_ie_mapping ppim

                LEFT JOIN user_master um
                    ON um.EMPLOYEE_CODE COLLATE utf8mb4_unicode_ci =
                       ppim.employee_code COLLATE utf8mb4_unicode_ci

                WHERE ppim.poi_code = ic.place_of_inspection
            )

            ELSE (

                SELECT CONCAT(
                    um.FULL_NAME,
                    ' - ',
                    ipm.employee_code
                )

                FROM ie_pincode_poi_mapping ipm

                LEFT JOIN user_master um
                    ON um.EMPLOYEE_CODE COLLATE utf8mb4_unicode_ci =
                       ipm.employee_code COLLATE utf8mb4_unicode_ci

                WHERE ipm.poi_code = ic.place_of_inspection

                LIMIT 1
            )

        END) AS ieName,

        COALESCE(
            CASE
                WHEN ic.ic_number LIKE 'EP%' THEN (
                    SELECT GROUP_CONCAT(DISTINCT CONCAT(cmu.employee_code, ' - ', cmu.full_name) SEPARATOR ', ')
                    FROM workflow_transition wa JOIN user_master ieu ON ieu.userid = wa.assigned_to_user
                    JOIN user_master cmu ON cmu.userid = ieu.controlling_manager_id
                    WHERE wa.requestid = ic.ic_number
                )
                ELSE (
                    SELECT CONCAT(cmu.employee_code, ' - ', cmu.full_name)
                    FROM workflow_transition wa JOIN user_master ieu ON ieu.userid = wa.assigned_to_user
                    JOIN user_master cmu ON cmu.userid = ieu.controlling_manager_id
                    WHERE wa.requestid = ic.ic_number
                      AND wa.assigned_to_user IS NOT NULL
                    ORDER BY wa.workflowtransitionid DESC
                    LIMIT 1
                )
            END,
            (CASE WHEN ic.ic_number LIKE 'EP%' THEN (
                 SELECT GROUP_CONCAT(DISTINCT CONCAT(cmu.employee_code, ' - ', cmu.full_name) SEPARATOR ', ')
                 FROM poi_process_ie_mapping ppim
                 JOIN user_master ieu ON ieu.employee_code COLLATE utf8mb4_unicode_ci = ppim.employee_code COLLATE utf8mb4_unicode_ci
                 JOIN user_master cmu ON cmu.userid = ieu.controlling_manager_id
                 WHERE ppim.poi_code = ic.place_of_inspection)
             ELSE (
                 SELECT CONCAT(cmu.employee_code, ' - ', cmu.full_name)
                 FROM user_master ieu
                 JOIN user_master cmu ON cmu.userid = ieu.controlling_manager_id
                 WHERE ieu.employee_code COLLATE utf8mb4_unicode_ci = (
                     SELECT ipm.employee_code FROM ie_pincode_poi_mapping ipm
                     WHERE ipm.poi_code = ic.place_of_inspection LIMIT 1) COLLATE utf8mb4_unicode_ci
                 LIMIT 1)
             END)) AS cmName,

        COALESCE(
            (
                SELECT NULLIF(TRIM(um_ie0.Region), '')
                FROM workflow_transition wt_ie0
                JOIN user_master um_ie0 ON um_ie0.userid = wt_ie0.assigned_to_user
                WHERE wt_ie0.requestid = ic.ic_number AND um_ie0.Region IS NOT NULL AND TRIM(um_ie0.Region) <> ''
                ORDER BY wt_ie0.workflowtransitionid DESC
                LIMIT 1
            ),
            (
                SELECT ifm.rio
                FROM pincode_poi_mapping ppm
                JOIN ie_fields_mapping ifm
                    ON ifm.pin_code = ppm.pin_code
                    AND ifm.product = 'ERC'
                WHERE ppm.poi_code = ic.place_of_inspection
                   OR TRIM(LEADING ':' FROM ppm.poi_code) = TRIM(LEADING ':' FROM ic.place_of_inspection)
                LIMIT 1
            ),
            (
                SELECT wt_rio.rio
                FROM workflow_transition wt_rio
                WHERE wt_rio.requestid = ic.ic_number AND wt_rio.rio IS NOT NULL AND TRIM(wt_rio.rio) <> ''
                ORDER BY wt_rio.workflowtransitionid DESC
                LIMIT 1
            ),
            (
                SELECT um_ie.Region
                FROM workflow_transition wt_ie
                JOIN user_master um_ie ON um_ie.userid = wt_ie.assigned_to_user
                WHERE wt_ie.requestid = ic.ic_number AND um_ie.Region IS NOT NULL AND TRIM(um_ie.Region) <> ''
                ORDER BY wt_ie.workflowtransitionid DESC
                LIMIT 1
            ),
            (
                SELECT ip_fallback.rio
                FROM ie_pincode_poi_mapping ipm
                JOIN ie_profile ip_fallback ON ip_fallback.employee_code = ipm.employee_code
                WHERE ipm.poi_code = ic.place_of_inspection
                   OR TRIM(LEADING ':' FROM ipm.poi_code) = TRIM(LEADING ':' FROM ic.place_of_inspection)
                LIMIT 1
            )
        ) AS ritesRio,

        (

            SELECT

                CASE

                    WHEN wt.status = 'CREATED'
                        THEN 'Pending for Call Desk Verification'

                    WHEN wt.status IN ('VERIFIED', 'CALL_REGISTERED')
                        THEN 'Pending - Assigned to IE'

                    WHEN wt.status = 'IE_SCHEDULED'
                        THEN 'Pending - Schedule'

                    WHEN wt.status IN (
                        'INITIATE_INSPECTION',
                        'VERIFY_PO_DETAILS',
                        'ENTER_SHIFT_DETAILS_AND_START_INSPECTION',
                        'PAUSE_INSPECTION_RESUME_NEXT_DAY'
                    )
                        THEN 'Under Inspection'

                    WHEN wt.status IN ('INSPECTION_COMPLETE_CONFIRM', 'GENERATE_IC', 'DSC_SIGN_IC')
                        THEN 'Pending for IC Issue'

                    WHEN wt.status = 'SEND_CALL_TO_IBS'
                        THEN 'Completed'

                    WHEN wt.status IN ('CANCELLED', 'CANCEL', 'CALL_CANCELLED')
                        THEN 'Completed (Cancelled)'

                    WHEN wt.status IN ('WITHDRAW', 'WITHDRAWN')
                        THEN 'Completed (Withdrawn)'

                    WHEN wt.status IN ('REJECTED', 'REJECT', 'CALL_REJECTED')
                        THEN 'Completed (Rejected)'

                    ELSE wt.status

                END

            FROM workflow_transition wt

            WHERE wt.workflowtransitionid = (

                SELECT MAX(wt2.workflowtransitionid)

                FROM workflow_transition wt2

                WHERE wt2.requestid = ic.ic_number
            )

        ) AS status

    FROM inspection_calls ic

    LEFT JOIN po_header ph
        ON ph.po_no = ic.po_no

    LEFT JOIN po_item pi
        ON pi.po_header_id = ph.id
        AND pi.item_sr_no =
            SUBSTRING_INDEX(ic.po_serial_no, '/', -1)

    LEFT JOIN (

        SELECT DISTINCT wa.requestid AS rid

        FROM workflow_transition wa

        JOIN user_master ieu ON ieu.userid = wa.assigned_to_user

        WHERE (ieu.controlling_manager_id = :cmUserId OR wa.assigned_to_user = :cmUserId)

    ) cmc ON cmc.rid = ic.ic_number


    WHERE ic.created_at BETWEEN :startDateTime AND :endDateTime

      AND (:cmUserId = 0 OR cmc.rid IS NOT NULL)

      AND ic.desired_inspection_date < CURDATE()

      AND (

            SELECT wt.status

            FROM workflow_transition wt

            WHERE wt.workflowtransitionid = (

                SELECT MAX(wt2.workflowtransitionid)

                FROM workflow_transition wt2

                WHERE wt2.requestid = ic.ic_number

            )

        ) = 'CALL_REGISTERED'

    ORDER BY ic.created_at DESC

    """,
            nativeQuery = true)
    List<Object[]> getOverduePendingInspectionCallsReport(
            @Param("startDateTime") LocalDateTime startDateTime,
            @Param("endDateTime") LocalDateTime endDateTime,
            @Param("cmUserId") Integer cmUserId
    );

    @Query(value = """

    SELECT

        um.employee_code AS ieId,

        um.username AS ieName,

        COALESCE((
            SELECT COUNT(*)

            FROM inspection_calls ic

            WHERE

                (
                    (
                        ic.ic_number LIKE 'EP%'

                        AND EXISTS (

                            SELECT 1

                            FROM poi_process_ie_mapping ppim

                            WHERE ppim.poi_code = ic.place_of_inspection
                              AND ppim.employee_code = um.employee_code
                        )
                    )

                    OR

                    (
                        ic.ic_number NOT LIKE 'EP%'

                        AND EXISTS (

                            SELECT 1

                            FROM ie_pincode_poi_mapping ipm

                            WHERE ipm.poi_code = ic.place_of_inspection
                              AND ipm.employee_code = um.employee_code
                        )
                    )
                )

                AND (

                    SELECT wt.status

                    FROM workflow_transition wt

                    WHERE wt.workflowtransitionid = (

                        SELECT MAX(wt2.workflowtransitionid)

                        FROM workflow_transition wt2

                        WHERE wt2.requestid = ic.ic_number
                    )

                ) IN (
                    'VERIFIED',
                    'CALL_REGISTERED'
                )

        ),0) AS noOfCallsPending,

        COALESCE((
            SELECT COUNT(*)

            FROM inspection_calls ic

            WHERE

                (
                    (
                        ic.ic_number LIKE 'EP%'

                        AND EXISTS (

                            SELECT 1

                            FROM poi_process_ie_mapping ppim

                            WHERE ppim.poi_code = ic.place_of_inspection
                              AND ppim.employee_code = um.employee_code
                        )
                    )

                    OR

                    (
                        ic.ic_number NOT LIKE 'EP%'

                        AND EXISTS (

                            SELECT 1

                            FROM ie_pincode_poi_mapping ipm

                            WHERE ipm.poi_code = ic.place_of_inspection
                              AND ipm.employee_code = um.employee_code
                        )
                    )
                )

                AND (

                    SELECT wt.status

                    FROM workflow_transition wt

                    WHERE wt.workflowtransitionid = (

                        SELECT MAX(wt2.workflowtransitionid)

                        FROM workflow_transition wt2

                        WHERE wt2.requestid = ic.ic_number
                    )

                ) IN (
                    'INITIATE_INSPECTION',
                    'VERIFY_PO_DETAILS',
                    'ENTER_SHIFT_DETAILS_AND_START_INSPECTION',
                    'PAUSE_INSPECTION_RESUME_NEXT_DAY'
                )

        ),0) AS noOfCallsUnderInspection,

        COALESCE((
            SELECT COUNT(*)

            FROM inspection_calls ic

            WHERE

                (
                    (
                        ic.ic_number LIKE 'EP%'

                        AND EXISTS (

                            SELECT 1

                            FROM poi_process_ie_mapping ppim

                            WHERE ppim.poi_code = ic.place_of_inspection
                              AND ppim.employee_code = um.employee_code
                        )
                    )

                    OR

                    (
                        ic.ic_number NOT LIKE 'EP%'

                        AND EXISTS (

                            SELECT 1

                            FROM ie_pincode_poi_mapping ipm

                            WHERE ipm.poi_code = ic.place_of_inspection
                              AND ipm.employee_code = um.employee_code
                        )
                    )
                )

                AND (

                    SELECT wt.status

                    FROM workflow_transition wt

                    WHERE wt.workflowtransitionid = (

                        SELECT MAX(wt2.workflowtransitionid)

                        FROM workflow_transition wt2

                        WHERE wt2.requestid = ic.ic_number
                    )

                ) IN (
                    'INSPECTION_COMPLETE_CONFIRM',
                    'GENERATE_IC'
                )

        ),0) AS noOfCallsPendingForIc,

        COALESCE((
            SELECT COUNT(*)

            FROM inspection_calls ic

            WHERE

                ic.desired_inspection_date < CURDATE()

                AND

                (
                    (
                        ic.ic_number LIKE 'EP%'

                        AND EXISTS (

                            SELECT 1

                            FROM poi_process_ie_mapping ppim

                            WHERE ppim.poi_code = ic.place_of_inspection
                              AND ppim.employee_code = um.employee_code
                        )
                    )

                    OR

                    (
                        ic.ic_number NOT LIKE 'EP%'

                        AND EXISTS (

                            SELECT 1

                            FROM ie_pincode_poi_mapping ipm

                            WHERE ipm.poi_code = ic.place_of_inspection
                              AND ipm.employee_code = um.employee_code
                        )
                    )
                )

                AND (

                    SELECT wt.status

                    FROM workflow_transition wt

                    WHERE wt.workflowtransitionid = (

                        SELECT MAX(wt2.workflowtransitionid)

                        FROM workflow_transition wt2

                        WHERE wt2.requestid = ic.ic_number
                    )

                ) = 'CALL_REGISTERED'

        ),0) AS noOfCallsOverdue

    FROM user_master um


    JOIN user_master upcm
        ON upcm.userid = um.controlling_manager_id

    WHERE CONCAT(',', REPLACE(REPLACE(LOWER(TRIM(um.role_name)), ' ,', ','), ', ', ','), ',') REGEXP ',(ie|process ie|erc ie|erc process ie|erc main ie),'

      AND upcm.employee_code = :cmEmployeeCode

    ORDER BY um.employee_code

    """, nativeQuery = true)
    List<Object[]> getIeWiseCallStatusWorkloadSummary(
            @Param("cmEmployeeCode") String cmEmployeeCode
    );



    @Query(value = """

SELECT

    um.employee_code AS ieId,

    um.username AS ieName,

    COUNT(DISTINCT fc.ic_number) AS totalCalls,

    COUNT(DISTINCT CASE
        WHEN fc.isOverdue = 1
        THEN fc.ic_number
    END) AS overdueCallsAttended,

    COUNT(DISTINCT CASE
        WHEN fc.finalStatus = 'CANCELLED'
        THEN fc.ic_number
    END) AS callsCancelled,

    COUNT(DISTINCT CASE
        WHEN fc.finalStatus = 'ACCEPTED'
        THEN fc.ic_number
    END) AS callsAccepted,

    COUNT(DISTINCT CASE
        WHEN fc.finalStatus = 'REJECTED'
        THEN fc.ic_number
    END) AS callsRejected,

    COUNT(DISTINCT CASE
        WHEN fc.finalStatus = 'PARTIAL'
        THEN fc.ic_number
    END) AS callsPartiallyAcceptedRejected,

    COUNT(DISTINCT CASE
        WHEN fc.finalStatus = 'WITHDRAW'
        THEN fc.ic_number
    END) AS callsWithheld,

    COUNT(DISTINCT CASE
        WHEN fc.icIssued = 1
        THEN fc.ic_number
    END) AS icIssued

FROM user_master um


LEFT JOIN user_master upcm
        ON upcm.userid = um.controlling_manager_id

LEFT JOIN (

    SELECT DISTINCT

        ic.ic_number,

        ic.place_of_inspection,

        CASE

           -- ACCEPTED / REJECTED / PARTIAL LOGIC
         
            -- ER ACCEPTED
            WHEN ic.ic_number LIKE 'ER%'
             AND EXISTS (
                SELECT 1
                FROM rm_heat_final_result rhfr
                WHERE rhfr.inspection_call_no = ic.ic_number
                  AND rhfr.overall_status = 'ACCEPTED'
             )
            THEN 'ACCEPTED'

            -- ER REJECTED
            WHEN ic.ic_number LIKE 'ER%'
             AND EXISTS (
                SELECT 1
                FROM rm_heat_final_result rhfr
                WHERE rhfr.inspection_call_no = ic.ic_number
                  AND rhfr.overall_status = 'REJECTED'
             )
            THEN 'REJECTED'

            -- ER PARTIAL
            WHEN ic.ic_number LIKE 'ER%'
             AND EXISTS (
                SELECT 1
                FROM rm_heat_final_result rhfr
                WHERE rhfr.inspection_call_no = ic.ic_number
                  AND rhfr.overall_status = 'PARTIALLY_ACCEPTED'
             )
            THEN 'PARTIAL'

            -- EF ACCEPTED
           WHEN ic.ic_number LIKE 'EF%'
             AND EXISTS (
                SELECT 1
                FROM final_inspection_lot_results filr
                WHERE filr.inspection_call_no = ic.ic_number
             )
             AND NOT EXISTS (
                SELECT 1
                FROM final_inspection_lot_results filr
                WHERE filr.inspection_call_no = ic.ic_number
                  AND filr.lot_status <> 'ACCEPTED'
             )
            THEN 'ACCEPTED'

            -- EF REJECTED
            WHEN ic.ic_number LIKE 'EF%'
             AND EXISTS (
                SELECT 1
                FROM final_inspection_lot_results filr
                WHERE filr.inspection_call_no = ic.ic_number
             )
             AND NOT EXISTS (
                SELECT 1
                FROM final_inspection_lot_results filr
                WHERE filr.inspection_call_no = ic.ic_number
                  AND filr.lot_status <> 'REJECTED'
             )
            THEN 'REJECTED'

            -- EF PARTIAL
           WHEN ic.ic_number LIKE 'EF%'
             AND EXISTS (
                SELECT 1
                FROM final_inspection_lot_results filr
                WHERE filr.inspection_call_no = ic.ic_number
                  AND filr.lot_status = 'ACCEPTED'
             )
             AND EXISTS (
                SELECT 1
                FROM final_inspection_lot_results filr
                WHERE filr.inspection_call_no = ic.ic_number
                  AND filr.lot_status = 'REJECTED'
             )
            THEN 'PARTIAL'

            -- EP ACCEPTED
           WHEN ic.ic_number LIKE 'EP%'
             AND EXISTS (
                SELECT 1
                FROM process_line_final_result plfr
                WHERE plfr.inspection_call_no = ic.ic_number
             )
             AND NOT EXISTS (

                SELECT 1

                FROM (

                    SELECT
                        plfr.lot_number,
                        MAX(plfr.offered_qty) AS offeredQty,
                        SUM(GREATEST(0, COALESCE(plfr.shearing_manufactured, 0) - COALESCE(plfr.total_rejected, 0))) AS acceptedQty

                    FROM process_line_final_result plfr

                    WHERE plfr.inspection_call_no = ic.ic_number

                    GROUP BY plfr.lot_number

                ) x

                WHERE x.acceptedQty < x.offeredQty

             )
            THEN 'ACCEPTED'

            -- EP REJECTED
           WHEN ic.ic_number LIKE 'EP%'
             AND EXISTS (
                SELECT 1
                FROM process_line_final_result plfr
                WHERE plfr.inspection_call_no = ic.ic_number
             )
             AND NOT EXISTS (

                SELECT 1

                FROM (

                    SELECT
                        plfr.lot_number,
                        MAX(plfr.offered_qty) AS offeredQty,
                        SUM(plfr.total_rejected) AS rejectedQty

                    FROM process_line_final_result plfr

                    WHERE plfr.inspection_call_no = ic.ic_number

                    GROUP BY plfr.lot_number

                ) x

                WHERE x.rejectedQty < x.offeredQty

             )
            THEN 'REJECTED'

            -- EP PARTIAL
            WHEN ic.ic_number LIKE 'EP%'
             AND EXISTS (

                SELECT 1

                FROM (

                    SELECT
                        plfr.lot_number,
                        MAX(plfr.offered_qty) AS offeredQty,
                        SUM(GREATEST(0, COALESCE(plfr.shearing_manufactured, 0) - COALESCE(plfr.total_rejected, 0))) AS acceptedQty,
                        SUM(plfr.total_rejected) AS rejectedQty

                    FROM process_line_final_result plfr

                    WHERE plfr.inspection_call_no = ic.ic_number

                    GROUP BY plfr.lot_number

                ) x

                WHERE x.acceptedQty > 0
                  AND x.rejectedQty > 0

             )
            THEN 'PARTIAL'

            ELSE NULL

        END AS finalStatus,

        CASE

            WHEN ic.desired_inspection_date < (

                SELECT DATE(wt.createddate)

                FROM workflow_transition wt

                WHERE wt.workflowtransitionid = (

                    SELECT MIN(wt2.workflowtransitionid)

                    FROM workflow_transition wt2

                    WHERE wt2.requestid = ic.ic_number
                      AND wt2.status = 'IE_SCHEDULED'
                )

            )

            THEN 1
            ELSE 0

        END AS isOverdue,

        CASE

            WHEN (
                SELECT wt.status
                FROM workflow_transition wt
                WHERE wt.workflowtransitionid = (
                    SELECT MAX(wt2.workflowtransitionid)
                    FROM workflow_transition wt2
                    WHERE wt2.requestid = ic.ic_number
                )
            ) IN ('DSC_SIGN_IC', 'SEND_CALL_TO_IBS')

            THEN 1
            ELSE 0

        END AS icIssued

    FROM inspection_calls ic

    WHERE (

        SELECT wt.status

        FROM workflow_transition wt

        WHERE wt.workflowtransitionid = (

            SELECT MAX(wt2.workflowtransitionid)

            FROM workflow_transition wt2

            WHERE wt2.requestid = ic.ic_number
        )

    ) IN (
        'INSPECTION_COMPLETE_CONFIRM',
        'GENERATE_IC',
        'DSC_SIGN_IC',
        'SEND_CALL_TO_IBS'
    )

) fc

ON (

    (
        fc.ic_number LIKE 'EP%'

        AND EXISTS (
            SELECT 1
            FROM poi_process_ie_mapping ppim
            WHERE ppim.poi_code = fc.place_of_inspection
              AND ppim.employee_code = um.employee_code
        )
    )

    OR

    (
        fc.ic_number NOT LIKE 'EP%'

        AND EXISTS (
            SELECT 1
            FROM ie_pincode_poi_mapping ipm
            WHERE ipm.poi_code = fc.place_of_inspection
              AND ipm.employee_code = um.employee_code
        )
    )
)

WHERE CONCAT(',', REPLACE(REPLACE(LOWER(TRIM(um.role_name)), ' ,', ','), ', ', ','), ',') REGEXP ',(ie|process ie|erc ie|erc process ie|erc main ie),'

AND (:cmEmployeeCode IS NULL OR TRIM(:cmEmployeeCode) = '' OR upcm.employee_code = :cmEmployeeCode)

GROUP BY
    um.employee_code,
    um.username

ORDER BY um.employee_code

""", nativeQuery = true)
    List<Object[]> getIeOperationalSlaPerformanceSummary(
            @Param("cmEmployeeCode") String cmEmployeeCode
    );

    @Query(value = """
SELECT
    NULL AS rlyZone,
    ph.po_no AS poNumber,
    ph.po_date AS poDate,

    (
        SELECT COALESCE(SUM(pi.qty),0)
        FROM po_item pi
        WHERE pi.po_header_id = ph.id
    ) AS poQty,

    COALESCE(SUM(
        CASE
            WHEN f.qty_now_offered IS NOT NULL
                THEN f.qty_now_offered
            ELSE COALESCE(p.manufacture_qty,0)
        END
    ),0) AS manufactured,

    COALESCE(SUM(f.qty_now_passed),0) AS inspected,
    COALESCE(SUM(f.qty_now_rejected),0) AS rejected,

    COALESCE(SUM(r.weight_rejected_mt),0) AS rmRejected,
    COALESCE(SUM(p.rejected_qty),0) AS processRejected,
    COALESCE(SUM(f.qty_now_rejected),0) AS finalRejected

FROM inspection_calls ic

JOIN pincode_poi_mapping poi
    ON poi.poi_code = ic.place_of_inspection

JOIN po_header ph
    ON ph.po_no = ic.po_no

LEFT JOIN final_cumulative_results f
    ON f.inspection_call_no = ic.ic_number

LEFT JOIN rm_heat_final_result r
    ON r.inspection_call_no = ic.ic_number

LEFT JOIN process_ie_qty p
    ON p.request_id = ic.ic_number

WHERE poi.poi_code = :poiCode
  AND ic.created_at BETWEEN :startDate AND :endDate

GROUP BY ph.id, ph.po_no, ph.po_date

ORDER BY ph.po_date DESC
""",
            countQuery = """
SELECT COUNT(DISTINCT ph.id)
FROM inspection_calls ic
JOIN pincode_poi_mapping poi
    ON poi.poi_code = ic.place_of_inspection
JOIN po_header ph
    ON ph.po_no = ic.po_no
WHERE poi.poi_code = :poiCode
  AND ic.created_at BETWEEN :startDate AND :endDate
""",
            nativeQuery = true)
    Page<Object[]> fetchPoWiseSummary(
            @Param("poiCode") String poiCode,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable);


    /*
     * PO Wise Quality Report (ERC).
     * Everything is driven by the ICs ISSUED (rm/process/final *_ic_edit rows, not deleted) whose issue date
     * (created_at) falls in the selected range, for CLOSED calls only. A PO appears only if it has at least
     * one such IC. Column order is relied upon by reportsImpl.getPoInspectionTracking (row[0]..row[37]).
     */
    @Query(value = """
WITH issued_raw AS (
    SELECT 'RM' AS kind, e.id AS edit_id, e.ic_number AS cert_no, e.created_at AS issued_at,
           NULL AS qty_offered, NULL AS qty_passed,
           ic.ic_number AS call_no, ic.po_no AS po_no, ic.erc_type AS erc_type
    FROM rm_ic_edit e
    JOIN inspection_calls ic
      ON e.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', ic.ic_number COLLATE utf8mb4_unicode_ci, '%')
    WHERE e.deleted_by IS NULL
      AND UPPER(ic.status) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS')
      AND e.created_at >= :startDate AND e.created_at < DATE_ADD(:endDate, INTERVAL 1 DAY)
    UNION ALL
    SELECT 'PROCESS', e.id, e.ic_number, e.created_at, NULL, NULL,
           ic.ic_number, ic.po_no, ic.erc_type
    FROM process_ic_edit e
    JOIN inspection_calls ic
      ON e.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', ic.ic_number COLLATE utf8mb4_unicode_ci, '%')
    WHERE e.deleted_by IS NULL
      AND UPPER(ic.status) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS')
      AND e.created_at >= :startDate AND e.created_at < DATE_ADD(:endDate, INTERVAL 1 DAY)
    UNION ALL
    SELECT 'FINAL', e.id, e.IC_NUMBER, e.CREATED_AT, e.QTY_NOW_OFFERED, e.QTY_NOW_PASSED,
           ic.ic_number, ic.po_no, ic.erc_type
    FROM final_ic_edit e
    JOIN inspection_calls ic
      ON e.IC_NUMBER COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', ic.ic_number COLLATE utf8mb4_unicode_ci, '%')
    WHERE e.deleted_by IS NULL
      AND UPPER(ic.status) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS')
      AND e.CREATED_AT >= :startDate AND e.CREATED_AT < DATE_ADD(:endDate, INTERVAL 1 DAY)
),
/* one row per issued certificate (latest edit row wins) */
issued AS (
    SELECT * FROM (
        SELECT r.*, ROW_NUMBER() OVER (PARTITION BY r.kind, r.cert_no ORDER BY r.edit_id DESC) AS rn
        FROM issued_raw r
    ) x WHERE x.rn = 1
),
/* per issued Process IC: processed / accepted / stage-wise rejections */
process_per_call AS (
    SELECT i.po_no,
           SUM(COALESCE(pl.shearing_manufactured,0))       AS inspected,
           SUM(COALESCE(pl.total_rejected,0))              AS total_rej,
           SUM(COALESCE(pl.shearing_rejected,0))           AS shearing_rej,
           SUM(COALESCE(pl.mpi_rejected,0))                AS mpi_rej,
           SUM(COALESCE(pl.turning_rejected,0))            AS turning_rej,
           SUM(COALESCE(pl.forging_rejected,0))            AS forging_rej,
           SUM(COALESCE(pl.quenching_rejected,0))          AS quenching_rej,
           SUM(COALESCE(pl.tempering_rejected,0))          AS tempering_rej,
           SUM(COALESCE(pl.dimensions_check_rejected,0))   AS dimension_rej,
           SUM(COALESCE(pl.hardness_check_rejected,0))     AS hardness_rej
    FROM issued i
    JOIN process_line_final_result pl
      ON pl.inspection_call_no COLLATE utf8mb4_unicode_ci = i.call_no COLLATE utf8mb4_unicode_ci
    WHERE i.kind = 'PROCESS'
    GROUP BY i.po_no
),
/* per issued Final IC: test-wise rejections */
final_calls AS (
    SELECT DISTINCT i.po_no, i.call_no FROM issued i WHERE i.kind = 'FINAL'
),
final_rej AS (
    SELECT fc.po_no,
           SUM(COALESCE((SELECT SUM(t.rejected) FROM final_depth_of_decarburization t WHERE t.inspection_call_no COLLATE utf8mb4_unicode_ci = fc.call_no COLLATE utf8mb4_unicode_ci),0)) AS decarb_rej,
           SUM(COALESCE((SELECT SUM(t.rejected) FROM final_dimensional_inspection t WHERE t.inspection_call_no COLLATE utf8mb4_unicode_ci = fc.call_no COLLATE utf8mb4_unicode_ci),0)) AS dim_rej,
           SUM(COALESCE((SELECT SUM(t.rejected) FROM final_application_deflection t WHERE t.inspection_call_no COLLATE utf8mb4_unicode_ci = fc.call_no COLLATE utf8mb4_unicode_ci),0)) AS app_rej,
           SUM(COALESCE((SELECT SUM(t.rejected) FROM final_toe_load_test t WHERE t.inspection_call_no COLLATE utf8mb4_unicode_ci = fc.call_no COLLATE utf8mb4_unicode_ci),0)) AS toe_rej,
           SUM(COALESCE((SELECT SUM(t.rejected) FROM final_weight_test t WHERE t.inspection_call_no COLLATE utf8mb4_unicode_ci = fc.call_no COLLATE utf8mb4_unicode_ci),0)) AS weight_rej,
           SUM(COALESCE((SELECT SUM(t.total_rejected) FROM final_visual_inspection t WHERE t.inspection_call_no COLLATE utf8mb4_unicode_ci = fc.call_no COLLATE utf8mb4_unicode_ci),0)) AS visual_rej,
           SUM(COALESCE((SELECT SUM(t.rejected) FROM final_microstructure_test t WHERE t.inspection_call_no COLLATE utf8mb4_unicode_ci = fc.call_no COLLATE utf8mb4_unicode_ci),0)) AS micro_rej,
           SUM(COALESCE((SELECT SUM(t.rejected) FROM final_freedom_from_defects_test t WHERE t.inspection_call_no COLLATE utf8mb4_unicode_ci = fc.call_no COLLATE utf8mb4_unicode_ci),0)) AS freedom_rej
    FROM final_calls fc
    GROUP BY fc.po_no
),
/* per issued RM IC: rejected heats (RM is inspected heat-wise in MT, so rejections are counted per heat) */
rm_calls AS (
    SELECT DISTINCT i.po_no, i.call_no FROM issued i WHERE i.kind = 'RM'
),
rm_rej AS (
    SELECT rc.po_no,
           SUM(CASE WHEN UPPER(COALESCE(r.material_test_status,'')) IN ('REJECTED','FAIL','FAILED','NOT OK','NOT_OK') THEN 1 ELSE 0 END) AS material_rej,
           SUM(CASE WHEN UPPER(COALESCE(r.dimensional_status,'')) IN ('REJECTED','FAIL','FAILED','NOT OK','NOT_OK') THEN 1 ELSE 0 END) AS diameter_rej
    FROM rm_calls rc
    JOIN rm_heat_final_result r
      ON r.inspection_call_no COLLATE utf8mb4_unicode_ci = rc.call_no COLLATE utf8mb4_unicode_ci
    GROUP BY rc.po_no
),
po_issued AS (
    SELECT i.po_no,
           MAX(i.erc_type)                                            AS erc_type,
           COUNT(*)                                                   AS ic_count,
           SUM(CASE WHEN i.kind = 'FINAL' THEN COALESCE(i.qty_offered,0) ELSE 0 END) AS final_offered,
           SUM(CASE WHEN i.kind = 'FINAL' THEN COALESCE(i.qty_passed,0)  ELSE 0 END) AS final_passed,
           MAX(i.issued_at)                                           AS last_issued
    FROM issued i
    GROUP BY i.po_no
)
SELECT
    ph.rly_short_name                                               AS zonalRailway,        -- 0
    ph.firm_details                                                 AS vendor,              -- 1
    pis.erc_type                                                    AS ercType,             -- 2
    ph.po_no                                                        AS poNumber,            -- 3
    ph.po_date                                                      AS poDate,              -- 4
    NULL                                                            AS specification,       -- 5
    (SELECT COALESCE(SUM(pi.qty),0) FROM po_item pi WHERE pi.po_header_id = ph.id) AS poQty, -- 6
    COALESCE(pp.inspected,0)                                        AS processInspectedQty, -- 7
    GREATEST(0, COALESCE(pp.inspected,0) - COALESCE(pp.total_rej,0)) AS processAcceptedQty, -- 8
    pis.final_offered                                               AS offeredForFinal,     -- 9
    pis.final_passed                                                AS finalAcceptedQty,    -- 10
    pis.ic_count                                                    AS noOfIcIssued,        -- 11
    DATE(pis.last_issued)                                           AS lastIcIssuedDate,    -- 12
    /* Raw material (rejected heats) */
    COALESCE(rr.material_rej,0)                                     AS chemicalCompositionRej, -- 13
    COALESCE(rr.diameter_rej,0)                                     AS diameterBarRej,      -- 14
    0                                                               AS grainSizeRej,        -- 15
    0                                                               AS inclusionRatingRej,  -- 16
    0                                                               AS depthOfDecarbRej,    -- 17
    0                                                               AS hardnessRawRej,      -- 18
    /* Process */
    COALESCE(pp.shearing_rej,0)                                     AS shearingRej,         -- 19
    COALESCE(pp.mpi_rej,0)                                          AS mpiRej,              -- 20
    COALESCE(pp.turning_rej,0)                                      AS turningRej,          -- 21
    COALESCE(pp.forging_rej,0)                                      AS forgingRej,          -- 22
    COALESCE(pp.quenching_rej,0)                                    AS quenchingRej,        -- 23
    COALESCE(pp.tempering_rej,0)                                    AS temperingRej,        -- 24
    COALESCE(pp.dimension_rej,0)                                    AS dimensionFinishedErcRej, -- 25
    COALESCE(pp.hardness_rej,0)                                     AS hardnessProcessRej,  -- 26
    /* Final acceptance */
    COALESCE(fr.decarb_rej,0)                                       AS depthOfDecarburizationRej, -- 27
    COALESCE(fr.dim_rej,0)                                          AS dimensionToleranceRej, -- 28
    COALESCE(fr.app_rej,0)                                          AS applicationAndDeflectionTestRej, -- 29
    COALESCE(fr.toe_rej,0)                                          AS toeLoadTestRej,      -- 30
    COALESCE(fr.weight_rej,0)                                       AS weightRej,           -- 31
    COALESCE(fr.visual_rej,0)                                       AS visualTestRej,       -- 32
    COALESCE(fr.micro_rej,0)                                        AS microStructureRej,   -- 33
    COALESCE(fr.freedom_rej,0)                                      AS freedomFromDefectsRej, -- 34
    0                                                               AS otherRejections,     -- 35
    NULL                                                            AS remarks,             -- 36
    (SELECT MAX(pi.uom) FROM po_item pi WHERE pi.po_header_id = ph.id) AS uom              -- 37
FROM po_issued pis
JOIN po_header ph
  ON ph.po_no COLLATE utf8mb4_unicode_ci = pis.po_no COLLATE utf8mb4_unicode_ci
LEFT JOIN process_per_call pp ON pp.po_no COLLATE utf8mb4_unicode_ci = pis.po_no COLLATE utf8mb4_unicode_ci
LEFT JOIN final_rej fr       ON fr.po_no COLLATE utf8mb4_unicode_ci = pis.po_no COLLATE utf8mb4_unicode_ci
LEFT JOIN rm_rej rr          ON rr.po_no COLLATE utf8mb4_unicode_ci = pis.po_no COLLATE utf8mb4_unicode_ci
ORDER BY ph.po_date DESC, ph.po_no
""",
            countQuery = """
SELECT COUNT(DISTINCT ph.po_no)
FROM inspection_calls ic
JOIN po_header ph
  ON ph.po_no COLLATE utf8mb4_unicode_ci = ic.po_no COLLATE utf8mb4_unicode_ci
WHERE UPPER(ic.status) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS')
  AND (
       EXISTS (SELECT 1 FROM rm_ic_edit e WHERE e.deleted_by IS NULL
               AND e.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', ic.ic_number COLLATE utf8mb4_unicode_ci, '%')
               AND e.created_at >= :startDate AND e.created_at < DATE_ADD(:endDate, INTERVAL 1 DAY))
    OR EXISTS (SELECT 1 FROM process_ic_edit e WHERE e.deleted_by IS NULL
               AND e.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', ic.ic_number COLLATE utf8mb4_unicode_ci, '%')
               AND e.created_at >= :startDate AND e.created_at < DATE_ADD(:endDate, INTERVAL 1 DAY))
    OR EXISTS (SELECT 1 FROM final_ic_edit e WHERE e.deleted_by IS NULL
               AND e.IC_NUMBER COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', ic.ic_number COLLATE utf8mb4_unicode_ci, '%')
               AND e.CREATED_AT >= :startDate AND e.CREATED_AT < DATE_ADD(:endDate, INTERVAL 1 DAY))
  )
""",
            nativeQuery = true)
    Page<Object[]> fetchPoInspectionTracking(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable);

    @Query(value = """
            SELECT 
                ic.po_no AS poNumber,
                DATE_FORMAT(MAX(ph.po_date), '%d-%m-%Y') AS poDate,
                COALESCE((
                    SELECT SUM(COALESCE(pi.qty, 0))
                    FROM po_item pi
                    WHERE pi.po_header_id = (SELECT id FROM po_header WHERE po_no = ic.po_no LIMIT 1)
                ), 0) AS poQuantity,
                COALESCE((
                    SELECT SUM(COALESCE(fid.total_accepted_qty, 0))
                    FROM final_inspection_details fid
                    JOIN inspection_calls ic_f ON fid.ic_id = ic_f.id
                    WHERE ic_f.po_no = ic.po_no
                ), 0) AS totalFinalInspected,
                COUNT(DISTINCT CASE WHEN ic.status NOT IN ('COMPLETED', 'CLOSED', 'CANCELLED', 'REJECTED', 'IC_ISSUED', 'SEND_CALL_TO_IBS') THEN ic.id END) AS openInspectionCalls
            FROM inspection_calls ic
            LEFT JOIN po_header ph ON ph.po_no = ic.po_no
            WHERE (ic.company_name = :companyName OR ic.company_name LIKE CONCAT('%', :companyName, '%'))
              AND ic.po_no IS NOT NULL AND TRIM(ic.po_no) != ''
            GROUP BY ic.po_no
            ORDER BY MAX(ic.created_at) DESC
            """, nativeQuery = true)
    List<Object[]> getManufacturerPoDetails(@Param("companyName") String companyName);

    @Query(value = """
            SELECT 
                ic.ic_number AS callNo,
                DATE_FORMAT(ic.created_at, '%d-%m-%Y') AS callDate,
                DATE_FORMAT(ic.desired_inspection_date, '%d-%m-%Y') AS desiredDate,
                COALESCE(
                    CASE 
                        WHEN ic.ic_number LIKE '%ER%' THEN (
                            SELECT COALESCE(rm.tc_quantity, rm.total_offered_qty_mt, rm.offered_qty_erc)
                            FROM rm_inspection_details rm WHERE rm.ic_id = ic.id ORDER BY rm.id DESC LIMIT 1
                        )
                        WHEN ic.ic_number LIKE '%EP%' THEN (
                            SELECT SUM(pid.offered_qty)
                            FROM process_inspection_details pid WHERE pid.ic_id = ic.id
                        )
                        WHEN ic.ic_number LIKE '%EF%' THEN (
                            SELECT fid.total_offered_qty
                            FROM final_inspection_details fid WHERE fid.ic_id = ic.id ORDER BY fid.id DESC LIMIT 1
                        )
                    END,
                    (SELECT icd.call_qty FROM inspection_call_details icd WHERE icd.inspection_call_no = ic.ic_number ORDER BY icd.id DESC LIMIT 1),
                    0
                ) AS offeredQty,
                COALESCE(ic.type_of_call, 
                    CASE 
                        WHEN ic.ic_number LIKE '%ER%' THEN 'Raw Material'
                        WHEN ic.ic_number LIKE '%EP%' THEN 'Process Inspection'
                        WHEN ic.ic_number LIKE '%EF%' THEN 'Final Inspection'
                        ELSE '-'
                    END
                ) AS stage,
                ic.status AS status,
                ic.place_of_inspection AS placeOfInspection
            FROM inspection_calls ic
            WHERE ic.po_no = :poNo 
              AND ic.status NOT IN ('COMPLETED', 'CLOSED', 'CANCELLED', 'REJECTED', 'IC_ISSUED', 'SEND_CALL_TO_IBS')
            ORDER BY ic.created_at DESC
            """, nativeQuery = true)
    List<Object[]> getPoOpenCalls(@Param("poNo") String poNo);

    /** IBS row of a cancelled / blocked ERC call; the IBS filter goes between this and {@link #ERC_CANCELLED_GROUP_BY}. */
    String ERC_CANCELLED_SELECT = """
            SELECT
                COALESCE(ph.case_no, '')                                AS caseNumber,
                DATE(ic.created_at)                                     AS callDate,
                COALESCE(CONVERT(pm.poi_code USING utf8mb4), CONVERT(ic.place_of_inspection USING utf8mb4)) AS placeOfInspection,
                COALESCE(CONVERT(pm.ibs_vendor_code USING utf8mb4), CONVERT(ic.place_of_inspection USING utf8mb4)) AS ibsManufacturedCode,
                CAST(COALESCE(
                    NULLIF(TRIM(um_cd.employee_code), ''),
                    NULLIF(TRIM(CAST(um_cd.rites_employee_code AS CHAR)), ''),
                    NULLIF(TRIM(um_cd.employee_id), ''),
                    NULLIF(TRIM(um_assigned.employee_code), ''),
                    NULLIF(TRIM(CAST(um_assigned.rites_employee_code AS CHAR)), ''),
                    NULLIF(TRIM(um_wt.employee_code), ''),
                    NULLIF(TRIM(CAST(um_wt.rites_employee_code AS CHAR)), ''),
                    NULLIF(TRIM(cd.created_by), ''),
                    NULLIF(TRIM(CAST(wt_latest.createdby AS CHAR)), ''),
                    NULLIF(TRIM(CAST(ic.created_by AS CHAR)), '')
                ) AS CHAR)                                              AS ieEmployeeNumber,
                'C'                                                     AS callStatus,
                (CASE 
                    WHEN ic.ic_number LIKE 'ER%' OR UPPER(COALESCE(ic.type_of_call, '')) LIKE '%RAW%' THEN 'S'
                    WHEN ic.ic_number LIKE 'EP%' OR UPPER(COALESCE(ic.type_of_call, '')) LIKE '%PROCESS%' THEN 'P'
                    ELSE 'F'
                END)                                                    AS typeOfCall,
                (CASE 
                    WHEN ic.po_no LIKE '%/%' AND SUBSTRING_INDEX(ic.po_no, '/', -1) <> '' THEN SUBSTRING_INDEX(ic.po_no, '/', -1)
                    WHEN ic.po_serial_no IS NOT NULL AND TRIM(ic.po_serial_no) <> '' THEN TRIM(ic.po_serial_no)
                    ELSE '1'
                END)                                                    AS poItemSerialNumber,
                ''                                                      AS bkNumber,
                ''                                                      AS setNumber,
                DATE(COALESCE(cd.created_date, wt_latest.createddate, ic.updated_at, ic.created_at)) AS icDate,
                COALESCE(
                    CASE 
                        WHEN ic.ic_number LIKE '%ER%' THEN (
                            SELECT COALESCE(rm.tc_quantity, rm.total_offered_qty_mt, rm.offered_qty_erc)
                            FROM rm_inspection_details rm WHERE rm.ic_id = ic.id ORDER BY rm.id DESC LIMIT 1
                        )
                        WHEN ic.ic_number LIKE '%EP%' THEN (
                            SELECT SUM(pid.offered_qty)
                            FROM process_inspection_details pid WHERE pid.ic_id = ic.id
                        )
                        WHEN ic.ic_number LIKE '%EF%' THEN (
                            SELECT fid.total_offered_qty
                            FROM final_inspection_details fid WHERE fid.ic_id = ic.id ORDER BY fid.id DESC LIMIT 1
                        )
                    END,
                    (SELECT icd_sub.call_qty FROM inspection_call_details icd_sub WHERE icd_sub.inspection_call_no = ic.ic_number ORDER BY icd_sub.id DESC LIMIT 1),
                    0
                )                                                       AS quantityOffered,
                0                                                       AS quantityPassed,
                0                                                       AS quantityRejected,
                ic.ic_number                                            AS callNo,
                CAST(NULL AS CHAR)                                      AS callNumber,
                COALESCE(
                    (CASE WHEN cd.cancellation_basis = 'CHARGEABLE' THEN COALESCE(cd.final_cancellation_charges, cd.calculated_charges, 0) ELSE 0 END),
                    0
                )                                                       AS cancellationCharges,
                0.0                                                     AS rejectionCharges,
                COALESCE(NULLIF(TRIM(wt_latest.rio), ''), '')           AS plantRio
            FROM inspection_calls ic
            LEFT JOIN (
                SELECT DISTINCT call_number
                FROM call_cancellation_details
            ) cd_exist ON cd_exist.call_number COLLATE utf8mb4_unicode_ci = ic.ic_number
            LEFT JOIN (
                SELECT DISTINCT requestid
                FROM workflow_transition
                WHERE UPPER(COALESCE(status, '')) LIKE '%CANCEL%'
                   OR UPPER(COALESCE(job_status, '')) LIKE '%CANCEL%'
                   OR UPPER(COALESCE(status, '')) = 'BLOCKED'
                   OR UPPER(COALESCE(job_status, '')) = 'BLOCKED'
            ) wt_exist ON wt_exist.requestid = ic.ic_number
            LEFT JOIN (
                SELECT cd_e.id, cd_e.call_number, cd_e.created_by, cd_e.action_by,
                       cd_e.cancellation_basis, cd_e.final_cancellation_charges, cd_e.calculated_charges,
                       cd_e.created_date
                FROM call_cancellation_details cd_e
                INNER JOIN (
                    SELECT call_number, MAX(id) AS max_id
                    FROM call_cancellation_details
                    GROUP BY call_number
                ) latest_cd ON cd_e.id = latest_cd.max_id
            ) cd ON cd.call_number COLLATE utf8mb4_unicode_ci = ic.ic_number
            LEFT JOIN user_master um_cd
                   ON (cd.action_by IS NOT NULL AND cd.action_by > 0 AND um_cd.userid = cd.action_by)
                   OR CONVERT(um_cd.userid USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(cd.created_by USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(um_cd.employee_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(cd.created_by USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(um_cd.username USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(cd.created_by USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (
                SELECT wt_s.workflowtransitionid, wt_s.requestid, wt_s.createdby, wt_s.createddate,
                       wt_s.assigned_to_user, wt_s.rio, wt_s.status, wt_s.job_status
                FROM workflow_transition wt_s
                INNER JOIN (
                    SELECT requestid, MAX(workflowtransitionid) AS max_wt_id
                    FROM workflow_transition
                    GROUP BY requestid
                ) latest_wt ON wt_s.workflowtransitionid = latest_wt.max_wt_id
            ) wt_latest ON wt_latest.requestid = ic.ic_number
            LEFT JOIN po_header ph
                   ON CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci =
                      CONVERT((CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN sarthi_ibs_poi_mapping pm
                   ON CONVERT(pm.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.place_of_inspection USING utf8mb4) COLLATE utf8mb4_unicode_ci
                  AND pm.product_type = 'erc'
            LEFT JOIN user_master um_assigned
                   ON CONVERT(um_assigned.userid USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(CAST(wt_latest.assigned_to_user AS CHAR) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(um_assigned.employee_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(CAST(wt_latest.assigned_to_user AS CHAR) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN user_master um_wt
                   ON CONVERT(um_wt.userid USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(CAST(wt_latest.createdby AS CHAR) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(um_wt.employee_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(CAST(wt_latest.createdby AS CHAR) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (
                SELECT icr_e.id, icr_e.call_number, icr_e.status
                FROM ibs_call_registration icr_e
                INNER JOIN (
                    SELECT call_number, MAX(id) AS max_id
                    FROM ibs_call_registration
                    GROUP BY call_number
                ) latest_icr ON icr_e.id = latest_icr.max_id
            ) icr ON icr.call_number COLLATE utf8mb4_unicode_ci = ic.ic_number
            WHERE (
                UPPER(COALESCE(ic.status, '')) LIKE '%CANCEL%'
                OR UPPER(COALESCE(ic.status, '')) = 'BLOCKED'
                OR cd_exist.call_number IS NOT NULL
                OR wt_exist.requestid IS NOT NULL
            )
            """;

    String ERC_CANCELLED_GROUP_BY = """
            GROUP BY
                ph.case_no,
                ic.created_at,
                ic.place_of_inspection,
                pm.poi_code,
                pm.ibs_vendor_code,
                um_cd.employee_code,
                um_cd.rites_employee_code,
                um_cd.employee_id,
                um_assigned.employee_code,
                um_assigned.rites_employee_code,
                um_wt.employee_code,
                um_wt.rites_employee_code,
                cd.created_by,
                wt_latest.createdby,
                ic.created_by,
                ic.ic_number,
                ic.type_of_call,
                ic.po_no,
                ic.po_serial_no,
                cd.created_date,
                wt_latest.createddate,
                ic.updated_at,
                cd.cancellation_basis,
                cd.final_cancellation_charges,
                cd.calculated_charges,
                wt_latest.rio,
                ic.id
            """;

    /** IBS pending list: cancelled / blocked calls not yet acknowledged by IBS (or FAILED there). */
    @Query(value = ERC_CANCELLED_SELECT + """
            AND (
                icr.call_number IS NULL
                OR UPPER(icr.status) = 'FAILED'
            )
            """ + ERC_CANCELLED_GROUP_BY, nativeQuery = true)
    List<Object[]> getErcCancelledInspectionCalls();

    /** IBS completed list: the same cancelled / blocked calls for the given (acknowledged) call numbers. */
    @Query(value = ERC_CANCELLED_SELECT + """
            AND ic.ic_number IN (:callNos)
            """ + ERC_CANCELLED_GROUP_BY, nativeQuery = true)
    List<Object[]> getErcCancelledInspectionCallsFor(@Param("callNos") java.util.Collection<String> callNos);

}



