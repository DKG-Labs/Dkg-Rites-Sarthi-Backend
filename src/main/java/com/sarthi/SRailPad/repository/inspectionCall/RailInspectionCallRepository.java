package com.sarthi.SRailPad.repository.inspectionCall;

import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import com.sarthi.SRailPad.util.RailPadDrawingNo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

@Repository
public interface RailInspectionCallRepository extends JpaRepository<RailInspectionCall, Long> {

    /**
     * CM dashboard row for Rail Pad calls (same column order as the ERC / Sleeper reports):
     * callNumber, productAndStage, poNumber, deliveryDate, expectedDeliveryDate, vendorName,
     * desiredDate, callDate, ieName, cmName, ritesRio, status.
     * IE = latest workflow assignee, else the plant's Main IE; CM = that IE's user_master.controlling_manager_id.
     * Latest workflow row is found once per call (derived table), not per column.
     */
    String RAIL_CM_CALLS_SELECT = """
        SELECT
            rc.call_no AS callNumber,
            CASE
                WHEN rc.call_no LIKE 'RPP%' OR (rc.call_no LIKE 'RP%' AND rc.call_no NOT LIKE 'RPF%' AND rc.call_no NOT LIKE 'RPR%')
                    THEN 'Rail Pad - Process'
                ELSE 'Rail Pad - Final'
            END AS productAndStageOfInspection,
            CONCAT(rc.po_no, CASE WHEN rc.po_sr IS NOT NULL AND TRIM(rc.po_sr) <> '' THEN CONCAT('-', rc.po_sr) ELSE '' END) AS poNumber,
            (SELECT pi.delivery_date FROM po_header ph JOIN po_item pi ON pi.po_header_id = ph.id
              WHERE (ph.po_no COLLATE utf8mb4_unicode_ci = rc.po_no COLLATE utf8mb4_unicode_ci
                     OR ph.po_no COLLATE utf8mb4_unicode_ci = SUBSTRING_INDEX(rc.po_no, '/', 1) COLLATE utf8mb4_unicode_ci
                     OR (rc.po_no LIKE '%/%/%' AND ph.po_no COLLATE utf8mb4_unicode_ci = SUBSTRING_INDEX(SUBSTRING_INDEX(rc.po_no, '/', 2), '/', -1) COLLATE utf8mb4_unicode_ci))
                AND pi.item_sr_no COLLATE utf8mb4_unicode_ci = COALESCE(NULLIF(TRIM(rc.po_sr), ''), SUBSTRING_INDEX(rc.po_no, '/', -1)) COLLATE utf8mb4_unicode_ci
              LIMIT 1) AS deliveryDate,
            (SELECT pi.extended_delivery_date FROM po_header ph JOIN po_item pi ON pi.po_header_id = ph.id
              WHERE (ph.po_no COLLATE utf8mb4_unicode_ci = rc.po_no COLLATE utf8mb4_unicode_ci
                     OR ph.po_no COLLATE utf8mb4_unicode_ci = SUBSTRING_INDEX(rc.po_no, '/', 1) COLLATE utf8mb4_unicode_ci
                     OR (rc.po_no LIKE '%/%/%' AND ph.po_no COLLATE utf8mb4_unicode_ci = SUBSTRING_INDEX(SUBSTRING_INDEX(rc.po_no, '/', 2), '/', -1) COLLATE utf8mb4_unicode_ci))
                AND pi.item_sr_no COLLATE utf8mb4_unicode_ci = COALESCE(NULLIF(TRIM(rc.po_sr), ''), SUBSTRING_INDEX(rc.po_no, '/', -1)) COLLATE utf8mb4_unicode_ci
              LIMIT 1) AS expectedDeliveryDate,
            (SELECT ph.vendor_details FROM po_header ph
              WHERE (ph.po_no COLLATE utf8mb4_unicode_ci = rc.po_no COLLATE utf8mb4_unicode_ci
                     OR ph.po_no COLLATE utf8mb4_unicode_ci = SUBSTRING_INDEX(rc.po_no, '/', 1) COLLATE utf8mb4_unicode_ci
                     OR (rc.po_no LIKE '%/%/%' AND ph.po_no COLLATE utf8mb4_unicode_ci = SUBSTRING_INDEX(SUBSTRING_INDEX(rc.po_no, '/', 2), '/', -1) COLLATE utf8mb4_unicode_ci))
              LIMIT 1) AS vendorName,
            rc.inspection_date AS inspectionDesiredDate,
            rc.created_at AS callDate,
            CONCAT(ie.full_name, ' - ', ie.employee_code) AS ieName,
            CONCAT(cm.employee_code, ' - ', cm.full_name) AS cmName,
            COALESCE(
                NULLIF(TRIM(ie.Region), ''),
                NULLIF(TRIM(lw.rio), ''),
                (SELECT NULLIF(TRIM(w_rio.rio), '')
                 FROM rail_workflow_transaction w_rio
                 WHERE w_rio.request_id COLLATE utf8mb4_unicode_ci = rc.call_no COLLATE utf8mb4_unicode_ci
                   AND w_rio.rio IS NOT NULL AND TRIM(w_rio.rio) <> ''
                 ORDER BY w_rio.workflow_transition_id DESC
                 LIMIT 1),
                NULLIF(TRIM(ie.Region), '')
            ) AS ritesRio,
            CASE
                WHEN lw.action IS NULL OR lw.action = 'CREATED' THEN 'Pending for Call Desk Verification'
                WHEN lw.action IN ('VERIFY', 'RIO_VERIFIED') THEN 'Pending - Assigned to IE'
                WHEN lw.action IN ('MAIN_IE_SCHEDULE_CALL', 'SCHEDULE_CALL', 'SCHEDULE') THEN 'Pending - Schedule'
                WHEN lw.action = 'SEND_CALL_TO_IBS' THEN 'Completed'
                WHEN lw.action IN ('CANCELLED', 'CANCEL') OR lw.status IN ('CANCELLED', 'CANCEL') THEN 'Completed (Cancelled)'
                WHEN lw.action IN ('WITHDRAW', 'WITHDRAWN') OR lw.status IN ('WITHDRAW', 'WITHDRAWN') THEN 'Completed (Withdrawn)'
                WHEN lw.action IN ('REJECTED', 'REJECT') OR lw.status IN ('REJECTED', 'REJECT') THEN 'Completed (Rejected)'
                WHEN (lw.action = 'FINISH' AND lw.status = 'COMPLETED') OR lw.action IN ('GENERATE_IC', 'IC_GENERATION', 'DSC_SIGN_IC') THEN 'Pending for IC Issue'
                WHEN lw.action = 'RETURNED' THEN 'Returned'
                ELSE 'Under Inspection'
            END AS status
        FROM rail_inspection_call rc
        LEFT JOIN (
            SELECT DISTINCT w.request_id COLLATE utf8mb4_unicode_ci AS request_id, w.action, w.status, w.rio, w.assigned_to_user
            FROM rail_workflow_transaction w
            JOIN (SELECT request_id, MAX(workflow_transition_id) AS max_id
                  FROM rail_workflow_transaction GROUP BY request_id) m
              ON m.max_id = w.workflow_transition_id
        ) lw ON lw.request_id = rc.call_no COLLATE utf8mb4_unicode_ci
        LEFT JOIN (
            SELECT DISTINCT w3.request_id COLLATE utf8mb4_unicode_ci AS request_id, w3.assigned_to_user
            FROM rail_workflow_transaction w3
            JOIN (SELECT request_id, MAX(workflow_transition_id) AS mid
                  FROM rail_workflow_transaction
                  WHERE assigned_to_user IS NOT NULL GROUP BY request_id) m3
              ON m3.mid = w3.workflow_transition_id
        ) la ON la.request_id = rc.call_no COLLATE utf8mb4_unicode_ci
        LEFT JOIN user_master ie ON ie.userid = COALESCE(
            la.assigned_to_user,
            (SELECT rpm.ie_user_id FROM rail_poi_ie_mapping rpm
              WHERE REPLACE(rpm.plant_id, ':', '') COLLATE utf8mb4_unicode_ci = REPLACE(rc.plant_id, ':', '') COLLATE utf8mb4_unicode_ci
                AND UPPER(REPLACE(rpm.ie_type, ' ', '_')) = CASE
                    WHEN rc.call_no LIKE 'RPP%' OR (rc.call_no LIKE 'RP%' AND rc.call_no NOT LIKE 'RPF%' AND rc.call_no NOT LIKE 'RPR%')
                        THEN 'PROCESS_IE'
                    ELSE 'MAIN_IE'
                END
              LIMIT 1))
        LEFT JOIN user_master cm ON cm.userid = ie.controlling_manager_id
        LEFT JOIN (
            SELECT DISTINCT wa.request_id COLLATE utf8mb4_unicode_ci AS rid
            FROM rail_workflow_transaction wa
            JOIN user_master ieu ON ieu.userid = wa.assigned_to_user
            WHERE (ieu.controlling_manager_id = :cmUserId OR wa.assigned_to_user = :cmUserId)
        ) cmc ON cmc.rid = rc.call_no COLLATE utf8mb4_unicode_ci
        WHERE rc.created_at BETWEEN :startDate AND :endDate
          AND (:cmUserId = 0 OR cmc.rid IS NOT NULL)
        """;

    @Query(value = RAIL_CM_CALLS_SELECT + " ORDER BY rc.created_at DESC", nativeQuery = true)
    List<Object[]> getRailCmInspectionCalls(@Param("startDate") java.time.LocalDateTime startDate,
                                            @Param("endDate") java.time.LocalDateTime endDate,
                                            @Param("cmUserId") Integer cmUserId);

    /** Overdue: desired date passed while the call is still assigned and not yet scheduled/started. */
    @Query(value = RAIL_CM_CALLS_SELECT
            + " AND rc.inspection_date < CURDATE() AND lw.action IN ('VERIFY', 'RIO_VERIFIED')"
            + " ORDER BY rc.created_at DESC", nativeQuery = true)
    List<Object[]> getRailCmOverdueCalls(@Param("startDate") java.time.LocalDateTime startDate,
                                         @Param("endDate") java.time.LocalDateTime endDate,
                                            @Param("cmUserId") Integer cmUserId);

    @Query(value = "SELECT call_no FROM rail_inspection_call WHERE call_no LIKE ?1 ORDER BY id DESC LIMIT 1", nativeQuery = true)
    Optional<String> findLastCallNoByPattern(String pattern);

    @Query("SELECT SUM(c.totalQty) FROM RailInspectionCall c WHERE c.poNo = :poNo")
    Integer findTotalQtyByPoNo(String poNo);

    boolean existsByCallNo(String callNo);

    @Query("SELECT DISTINCT ric.callNo FROM RailInspectionCall ric WHERE UPPER(COALESCE(ric.status, '')) LIKE '%SEND_CALL_TO_IBS%' OR UPPER(COALESCE(ric.status, '')) LIKE '%SENT_TO_IBS%'")
    List<String> findPendingIbsCallNumbers();

    @Query("SELECT DISTINCT rwt.requestId FROM RailWorkflowTransaction rwt WHERE UPPER(COALESCE(rwt.status, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS') OR UPPER(COALESCE(rwt.action, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'SEND CALL TO IBS')")
    List<String> findPendingWorkflowCallNumbers();

    long countByPoNo(String poNo);

    List<RailInspectionCall> findAllByVendorCode(String vendorCode);

    List<RailInspectionCall> findAllByPlantId(String plantId);

    Page<RailInspectionCall> findByVendorCodeOrderByCreatedAtDesc(String vendorCode, Pageable pageable);

    Page<RailInspectionCall> findByPlantIdOrderByCreatedAtDesc(String plantId, Pageable pageable);

    @Query(value = """
            SELECT c.* FROM rail_inspection_call c 
            WHERE REPLACE(c.plant_id, ':', '') = REPLACE(:plantId, ':', '') 
            AND UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) NOT IN (:statuses)
            AND UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) NOT LIKE '%CANCEL%'
            AND UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) NOT LIKE '%WITHDRAW%'
            AND UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) NOT LIKE '%REJECT%'
            AND UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) NOT LIKE '%IBS%'
            AND UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) <> 'CLOSED'
            ORDER BY c.created_at DESC
            """,
           countQuery = """
            SELECT count(c.id) FROM rail_inspection_call c 
            WHERE REPLACE(c.plant_id, ':', '') = REPLACE(:plantId, ':', '') 
            AND UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) NOT IN (:statuses)
            AND UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) NOT LIKE '%CANCEL%'
            AND UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) NOT LIKE '%WITHDRAW%'
            AND UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) NOT LIKE '%REJECT%'
            AND UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) NOT LIKE '%IBS%'
            AND UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) <> 'CLOSED'
            """,
           nativeQuery = true)
    Page<RailInspectionCall> findPendingCallsForPlantNative(@Param("plantId") String plantId, @Param("statuses") List<String> statuses, Pageable pageable);
    
    @Query(value = """
            SELECT c.* FROM rail_inspection_call c 
            WHERE REPLACE(c.plant_id, ':', '') = REPLACE(:plantId, ':', '') 
            AND (
                UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) IN (:statuses)
                OR UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) LIKE '%CANCEL%'
                OR UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) LIKE '%WITHDRAW%'
                OR UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) LIKE '%REJECT%'
                OR UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) LIKE '%IBS%'
                OR UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) = 'CLOSED'
            )
            ORDER BY c.created_at DESC
            """,
           countQuery = """
            SELECT count(c.id) FROM rail_inspection_call c 
            WHERE REPLACE(c.plant_id, ':', '') = REPLACE(:plantId, ':', '') 
            AND (
                UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) IN (:statuses)
                OR UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) LIKE '%CANCEL%'
                OR UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) LIKE '%WITHDRAW%'
                OR UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) LIKE '%REJECT%'
                OR UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) LIKE '%IBS%'
                OR UPPER(COALESCE((SELECT w.status FROM rail_workflow_transaction w WHERE w.request_id = c.call_no ORDER BY w.workflow_transition_id DESC LIMIT 1), c.status, 'PENDING')) = 'CLOSED'
            )
            """,
           nativeQuery = true)
    Page<RailInspectionCall> findCompletedCallsForPlantNative(@Param("plantId") String plantId, @Param("statuses") List<String> statuses, Pageable pageable);


    Optional<RailInspectionCall> findByCallNo(String callNo);
    List<RailInspectionCall> findByCallNoIn(List<String> callNos);

    @Query(value = """
        SELECT ric.call_no AS callNo, ric.process_ic_no AS processIcNo
        FROM rail_inspection_call ric
        WHERE ric.call_no IN (:callNos)
          AND ric.process_ic_no IS NOT NULL
          AND ric.process_ic_no != ''
    """, nativeQuery = true)
    List<Object[]> findBatchProcessIcByRailpadCallNos(@Param("callNos") java.util.Collection<String> callNos);

    // ICs issued (process + final calls with status SEND_CALL_TO_IBS) for one PO item
    @Query(value = """
        SELECT COUNT(DISTINCT ic.call_no)
        FROM rail_inspection_call ic
        WHERE ic.status = 'SEND_CALL_TO_IBS' AND
            (CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END) COLLATE utf8mb4_unicode_ci = :poNo COLLATE utf8mb4_unicode_ci
            AND (CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', -1) ELSE ic.po_sr END) COLLATE utf8mb4_unicode_ci = :poSr COLLATE utf8mb4_unicode_ci
    """, nativeQuery = true)
    Long countCallsByPoAndSr(@org.springframework.data.repository.query.Param("poNo") String poNo, @org.springframework.data.repository.query.Param("poSr") String poSr);

    /**
     * Process calls (RPP-) of one PO item for the lifecycle drill-down.
     * Row: [0] callNo, [1] status, [2] processIcNo, [3] offeredQty, [4] acceptedQty, [5] manufacturedNos, [6] rejectedNos
     */
    @Query(value = """
        SELECT ic.call_no, ic.status, ic.process_ic_no, ic.total_qty,
               COALESCE(r.accepted_sets, r.total_accepted_qty),
               r.total_manufactured_qty, r.total_rejected_qty
        FROM rail_inspection_call ic
        LEFT JOIN rail_process_inspection_result r ON r.inspection_call_id = ic.id
        WHERE ic.call_no LIKE 'RPP-%' AND
            (CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END) COLLATE utf8mb4_unicode_ci = :poNo COLLATE utf8mb4_unicode_ci
            AND (CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', -1) ELSE ic.po_sr END) COLLATE utf8mb4_unicode_ci = :poSr COLLATE utf8mb4_unicode_ci
        ORDER BY ic.id
        """, nativeQuery = true)
    List<Object[]> findProcessCallsByPoAndSr(@org.springframework.data.repository.query.Param("poNo") String poNo, @org.springframework.data.repository.query.Param("poSr") String poSr);

    /**
     * Lifecycle Sets / Nos per PO from IC-issued calls (status SEND_CALL_TO_IBS), one pass over the calls.
     * Row: [0] poNo, [1] procInspSets, [2] procInspNos, [3] procAccSets, [4] procAccNos, [5] finalAccSets, [6] finalAccNos
     * Final accepted sets = no_of_sets of issued final calls; final accepted Nos = lot accepted pieces.
     */
    @Query(value = """
        SELECT c.po_no,
               SUM(c.proc_insp_sets), SUM(c.proc_insp_nos), SUM(c.proc_acc_sets), SUM(c.proc_acc_nos),
               SUM(c.final_sets), SUM(c.final_nos)
        FROM (
            SELECT CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END AS po_no,
                   CASE WHEN ic.call_no LIKE 'RPP-%' THEN COALESCE(r.offered_sets, 0) ELSE 0 END AS proc_insp_sets,
                   CASE WHEN ic.call_no LIKE 'RPP-%' THEN COALESCE(r.total_manufactured_qty, 0) ELSE 0 END AS proc_insp_nos,
                   CASE WHEN ic.call_no LIKE 'RPP-%' THEN COALESCE(r.accepted_sets, 0) ELSE 0 END AS proc_acc_sets,
                   CASE WHEN ic.call_no LIKE 'RPP-%' THEN COALESCE(r.total_accepted_qty, 0) ELSE 0 END AS proc_acc_nos,
                   CASE WHEN ic.call_no LIKE 'RPF-%' THEN COALESCE(ic.no_of_sets, 0) ELSE 0 END AS final_sets,
                   CASE WHEN ic.call_no LIKE 'RPF-%' THEN COALESCE(f.acc, 0) ELSE 0 END AS final_nos
            FROM rail_inspection_call ic
            LEFT JOIN rail_process_inspection_result r ON r.inspection_call_id = ic.id
            LEFT JOIN (SELECT call_no, SUM(COALESCE(accepted_qty, 0)) AS acc
                       FROM rail_final_inspection_lot_results GROUP BY call_no) f ON f.call_no = ic.call_no
            WHERE ic.status = 'SEND_CALL_TO_IBS'
        ) c
        GROUP BY c.po_no
        """, nativeQuery = true)
    List<Object[]> findLifecycleSetNosByPo();

    /** Same figures as findLifecycleSetNosByPo for one PO, per item. Row: [0] poSr, then the same 6 columns. */
    @Query(value = """
        SELECT c.po_sr,
               SUM(c.proc_insp_sets), SUM(c.proc_insp_nos), SUM(c.proc_acc_sets), SUM(c.proc_acc_nos),
               SUM(c.final_sets), SUM(c.final_nos)
        FROM (
            SELECT CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', -1) ELSE ic.po_sr END AS po_sr,
                   CASE WHEN ic.call_no LIKE 'RPP-%' THEN COALESCE(r.offered_sets, 0) ELSE 0 END AS proc_insp_sets,
                   CASE WHEN ic.call_no LIKE 'RPP-%' THEN COALESCE(r.total_manufactured_qty, 0) ELSE 0 END AS proc_insp_nos,
                   CASE WHEN ic.call_no LIKE 'RPP-%' THEN COALESCE(r.accepted_sets, 0) ELSE 0 END AS proc_acc_sets,
                   CASE WHEN ic.call_no LIKE 'RPP-%' THEN COALESCE(r.total_accepted_qty, 0) ELSE 0 END AS proc_acc_nos,
                   CASE WHEN ic.call_no LIKE 'RPF-%' THEN COALESCE(ic.no_of_sets, 0) ELSE 0 END AS final_sets,
                   CASE WHEN ic.call_no LIKE 'RPF-%' THEN COALESCE(f.acc, 0) ELSE 0 END AS final_nos
            FROM rail_inspection_call ic
            LEFT JOIN rail_process_inspection_result r ON r.inspection_call_id = ic.id
            LEFT JOIN (SELECT call_no, SUM(COALESCE(accepted_qty, 0)) AS acc
                       FROM rail_final_inspection_lot_results GROUP BY call_no) f ON f.call_no = ic.call_no
            WHERE ic.status = 'SEND_CALL_TO_IBS'
              AND ic.po_no LIKE CONCAT(:poNo, '%')
              AND (CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END) = :poNo
        ) c
        GROUP BY c.po_sr
        """, nativeQuery = true)
    List<Object[]> findLifecycleSetNosByPoSr(@org.springframework.data.repository.query.Param("poNo") String poNo);

    @Query(value = """
        SELECT 
            CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END AS poNo,
            GROUP_CONCAT(DISTINCT ic.rail_pad_type SEPARATOR ', ') AS railpadTypes
        FROM rail_inspection_call ic
        WHERE ic.rail_pad_type IS NOT NULL AND ic.rail_pad_type <> ''
        GROUP BY 
            CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END
    """, nativeQuery = true)
    List<Object[]> findDistinctRailpadTypesGroupByPo();

    @Query(value = """
        SELECT COALESCE(SUM(ic.total_qty), 0)
        FROM rail_inspection_call ic
        WHERE 
            (CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END) = :poNo
            AND (CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', -1) ELSE ic.po_sr END) = :poSr
            AND ic.call_type = 'FINAL'
            AND ic.created_at < :createdAt
    """, nativeQuery = true)
    Double sumTotalQtyByPoAndSrBeforeDate(@org.springframework.data.repository.query.Param("poNo") String poNo, @org.springframework.data.repository.query.Param("poSr") String poSr, @org.springframework.data.repository.query.Param("createdAt") java.time.LocalDateTime createdAt);

    @Query("""
        SELECT DISTINCT c FROM RailInspectionCall c 
        LEFT JOIN RailProcessCallDetails d ON d.inspectionCall.id = c.id 
        WHERE c.callType = 'PROCESS' 
          AND (:plantId IS NULL OR :plantId = '' OR REPLACE(c.plantId, ':', '') = REPLACE(:plantId, ':', ''))
          AND (:railPadType IS NULL OR :railPadType = '' OR UPPER(REPLACE(c.railPadType, ' ', '')) = UPPER(REPLACE(:railPadType, ' ', '')))
          AND (:drawingNo IS NULL OR :drawingNo = '' OR""" + " " + RailPadDrawingNo.SQL_KEY_OF_PROCESS_DETAIL + " = " + RailPadDrawingNo.SQL_KEY_OF_PARAM + """
          )
          AND (:poNo IS NULL OR :poNo = '' OR c.poNo = :poNo OR c.poNo LIKE CONCAT(:poNo, '/%'))
          AND (:poSr IS NULL OR :poSr = '' OR c.poSr = :poSr OR LTRIM(RTRIM(c.poSr)) = LTRIM(RTRIM(:poSr)) OR c.poNo LIKE CONCAT('%/', :poSr) OR c.poNo LIKE CONCAT('%/0', :poSr) OR c.poNo LIKE CONCAT('%/00', :poSr))
    """)
    List<RailInspectionCall> findProcessCalls(
        @Param("railPadType") String railPadType, 
        @Param("drawingNo") String drawingNo, 
        @Param("plantId") String plantId,
        @Param("poNo") String poNo,
        @Param("poSr") String poSr
    );

    @Query("SELECT c FROM RailInspectionCall c JOIN RailProcessCallDetails d ON d.inspectionCall.id = c.id WHERE c.callType = 'PROCESS' AND c.railPadType = :railPadType AND " + RailPadDrawingNo.SQL_KEY_OF_PROCESS_DETAIL + " = " + RailPadDrawingNo.SQL_KEY_OF_PARAM + " AND REPLACE(c.plantId, ':', '') = REPLACE(:plantId, ':', '')")
    List<RailInspectionCall> findProcessCallsByTypeAndDrawingAndPlant(@Param("railPadType") String railPadType, @Param("drawingNo") String drawingNo, @Param("plantId") String plantId);

    /** IBS row of a cancelled / blocked Rail Pad call; the IBS filter goes between this and {@link #RAILPAD_CANCELLED_GROUP_BY}. */
    String RAILPAD_CANCELLED_SELECT = """
            SELECT
                COALESCE(ph.case_no, '')                                AS caseNumber,
                DATE(ic.created_at)                                     AS callDate,
                COALESCE(CONVERT(pm.poi_code USING utf8mb4), CONVERT(rpp.poi_code USING utf8mb4), CONVERT(ic.plant_id USING utf8mb4)) AS placeOfInspection,
                COALESCE(CONVERT(pm.ibs_vendor_code USING utf8mb4), CONVERT(ic.plant_id USING utf8mb4)) AS ibsManufacturedCode,
                CAST(COALESCE(um_assigned.employee_code, um.employee_code, cd.created_by, wt.created_by, ic.created_by) AS CHAR) AS ieEmployeeNumber,
                'C'                                                     AS callStatus,
                (CASE WHEN ic.call_type = 'PROCESS' THEN 'P' ELSE 'F' END) AS typeOfCall,
                (CASE
                    WHEN ic.po_no LIKE '%/%' THEN TRIM(ic.po_no)
                    WHEN ic.po_sr LIKE '%/%' THEN TRIM(ic.po_sr)
                    WHEN ic.po_sr IS NOT NULL AND TRIM(ic.po_sr) <> '' AND ic.po_no IS NOT NULL AND TRIM(ic.po_no) <> ''
                        THEN CONCAT(TRIM(ic.po_no), '/', TRIM(ic.po_sr))
                    WHEN ic.po_sr IS NOT NULL AND TRIM(ic.po_sr) <> '' THEN TRIM(ic.po_sr)
                    WHEN ic.po_no IS NOT NULL AND TRIM(ic.po_no) <> '' THEN TRIM(ic.po_no)
                    ELSE '1'
                END)                                                    AS poItemSerialNumber,
                ''                                                      AS bkNumber,
                ''                                                      AS setNumber,
                DATE(COALESCE(cd.created_date, wt.created_date, ic.updated_at, ic.created_at)) AS icDate,
                COALESCE(ic.total_qty, 0)                               AS quantityOffered,
                0                                                       AS quantityPassed,
                0                                                       AS quantityRejected,
                ic.call_no                                              AS callNo,
                CAST(NULL AS CHAR)                                      AS callNumber,
                COALESCE(
                    (CASE WHEN cd.cancellation_basis = 'CHARGEABLE' THEN COALESCE(cd.final_cancellation_charges, cd.calculated_charges, 0) ELSE 0 END),
                    (CASE WHEN vfl_c.liability_type = 'CANCELLATION_CHARGES' THEN COALESCE(vfl_c.amount, 0) ELSE 0 END),
                    0
                )                                                       AS cancellationCharges,
                0.0                                                     AS rejectionCharges,
                COALESCE(NULLIF(TRIM(rvp.rio), ''), NULLIF(TRIM(wt_assigned.rio), ''), '') AS plantRio
            FROM rail_inspection_call ic
            LEFT JOIN (
                SELECT DISTINCT call_number
                FROM rail_call_cancellation_details
            ) cd_exist ON cd_exist.call_number COLLATE utf8mb4_unicode_ci = ic.call_no
            LEFT JOIN (
                SELECT DISTINCT request_id
                FROM rail_workflow_transaction
                WHERE UPPER(COALESCE(status, '')) LIKE '%CANCEL%'
                   OR UPPER(COALESCE(job_status, '')) LIKE '%CANCEL%'
                   OR UPPER(COALESCE(status, '')) = 'BLOCKED'
                   OR UPPER(COALESCE(job_status, '')) = 'BLOCKED'
            ) wt_exist ON wt_exist.request_id COLLATE utf8mb4_unicode_ci = ic.call_no
            LEFT JOIN (
                SELECT rwt1.workflow_transition_id, rwt1.request_id, rwt1.assigned_to_user, rwt1.rio
                FROM rail_workflow_transaction rwt1
                INNER JOIN (
                    SELECT request_id, MAX(workflow_transition_id) AS max_wt_id
                    FROM rail_workflow_transaction
                    WHERE assigned_to_user IS NOT NULL
                    GROUP BY request_id
                ) latest_rwt1 ON rwt1.workflow_transition_id = latest_rwt1.max_wt_id
            ) wt_assigned ON wt_assigned.request_id COLLATE utf8mb4_unicode_ci = ic.call_no
            LEFT JOIN rail_vendor_plant rvp
                   ON CONVERT(rvp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(REPLACE(TRIM(rvp.plant_id), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci =
                      CONVERT(REPLACE(TRIM(ic.plant_id), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(rvp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci =
                      CONVERT(SUBSTRING_INDEX(TRIM(ic.plant_id), '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(REPLACE(TRIM(rvp.plant_id), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci =
                      CONVERT(REPLACE(SUBSTRING_INDEX(TRIM(ic.plant_id), '/', 1), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(rvp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci =
                      CONVERT(SUBSTRING_INDEX(TRIM(ic.plant_id), '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(REPLACE(TRIM(rvp.vendor_code), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci =
                      CONVERT(REPLACE(SUBSTRING_INDEX(TRIM(ic.plant_id), '/', 1), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN user_master um_assigned
                   ON CONVERT(um_assigned.userid USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(wt_assigned.assigned_to_user USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (
                SELECT ricd1.id, ricd1.call_no, ricd1.certificate_no
                FROM rail_inspection_complete_details ricd1
                INNER JOIN (
                    SELECT call_no, MAX(id) AS max_id
                    FROM rail_inspection_complete_details
                    GROUP BY call_no
                ) latest_ricd ON ricd1.id = latest_ricd.max_id
            ) ricd ON ricd.call_no COLLATE utf8mb4_unicode_ci = ic.call_no
            LEFT JOIN (
                SELECT cd_r.id, cd_r.call_number, cd_r.created_by, cd_r.created_date,
                       cd_r.cancellation_basis, cd_r.final_cancellation_charges, cd_r.calculated_charges
                FROM rail_call_cancellation_details cd_r
                INNER JOIN (
                    SELECT call_number, MAX(id) AS max_id
                    FROM rail_call_cancellation_details
                    GROUP BY call_number
                ) latest_cd ON cd_r.id = latest_cd.max_id
            ) cd ON cd.call_number COLLATE utf8mb4_unicode_ci = ic.call_no
            LEFT JOIN (
                SELECT rwt2.workflow_transition_id, rwt2.request_id, rwt2.created_by, rwt2.created_date
                FROM rail_workflow_transaction rwt2
                INNER JOIN (
                    SELECT request_id, MAX(workflow_transition_id) AS max_wt_id
                    FROM rail_workflow_transaction
                    WHERE UPPER(COALESCE(status, '')) LIKE '%CANCEL%'
                       OR UPPER(COALESCE(job_status, '')) LIKE '%CANCEL%'
                       OR UPPER(COALESCE(status, '')) = 'BLOCKED'
                       OR UPPER(COALESCE(job_status, '')) = 'BLOCKED'
                    GROUP BY request_id
                ) latest_rwt2 ON rwt2.workflow_transition_id = latest_rwt2.max_wt_id
            ) wt ON wt.request_id COLLATE utf8mb4_unicode_ci = ic.call_no
            LEFT JOIN po_header ph
                   ON CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci =
                      CONVERT((CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN user_master um
                   ON CONVERT(um.userid USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(COALESCE(cd.created_by, wt.created_by) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(um.employee_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(COALESCE(cd.created_by, wt.created_by) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN railpad_pincode_poi_mapping rpp
                   ON CONVERT(REPLACE(TRIM(rpp.vendor_code), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci =
                      CONVERT(SUBSTRING_INDEX(TRIM(ic.plant_id), '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(REPLACE(TRIM(rpp.vendor_code), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci =
                      CONVERT(REPLACE(TRIM(COALESCE(ic.vendor_code, '')), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   OR CONVERT(REPLACE(TRIM(rpp.poi_code), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci =
                      CONVERT(SUBSTRING_INDEX(TRIM(ic.plant_id), '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN sarthi_ibs_poi_mapping pm
                   ON (
                       CONVERT(pm.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(rpp.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci
                       OR CONVERT(REPLACE(TRIM(pm.poi_code), ' ', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci =
                          CONVERT(REPLACE(TRIM(ic.plant_id), ' ', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci
                       OR CONVERT(REPLACE(TRIM(pm.poi_code), ' ', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci =
                          CONVERT(SUBSTRING_INDEX(TRIM(ic.plant_id), '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   )
                  AND pm.product_type = 'railpad'
            LEFT JOIN rail_vendor_financial_liability vfl_c
                   ON CONVERT(vfl_c.call_number USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
                  AND vfl_c.liability_type = 'CANCELLATION_CHARGES'
            LEFT JOIN (
                SELECT icr_r.id, icr_r.call_number, icr_r.status
                FROM ibs_call_registration icr_r
                INNER JOIN (
                    SELECT call_number, MAX(id) AS max_id
                    FROM ibs_call_registration
                    GROUP BY call_number
                ) latest_icr ON icr_r.id = latest_icr.max_id
            ) icr ON icr.call_number COLLATE utf8mb4_unicode_ci = ic.call_no
            WHERE (
                UPPER(COALESCE(ic.status, '')) LIKE '%CANCEL%'
                OR UPPER(COALESCE(ic.status, '')) = 'BLOCKED'
                OR cd_exist.call_number IS NOT NULL
                OR wt_exist.request_id IS NOT NULL
            )
            """;

    String RAILPAD_CANCELLED_GROUP_BY = """
            GROUP BY
                ph.case_no,
                ic.created_at,
                ic.updated_at,
                ic.plant_id,
                pm.poi_code,
                rpp.poi_code,
                pm.ibs_vendor_code,
                um_assigned.employee_code,
                um_assigned.short_name,
                um.employee_code,
                cd.created_by,
                wt.created_by,
                ic.created_by,
                ic.call_type,
                ic.po_no,
                ic.po_sr,
                cd.created_date,
                wt.created_date,
                ic.total_qty,
                ic.call_no,
                ricd.certificate_no,
                wt_assigned.rio,
                rvp.rio,
                cd.cancellation_basis,
                cd.final_cancellation_charges,
                cd.calculated_charges,
                vfl_c.liability_type,
                vfl_c.amount
            """;

    /** IBS pending list: cancelled / blocked calls not yet acknowledged by IBS (or FAILED there). */
    @Query(value = RAILPAD_CANCELLED_SELECT + """
            AND (
                icr.call_number IS NULL
                OR UPPER(icr.status) = 'FAILED'
            )
            """ + RAILPAD_CANCELLED_GROUP_BY, nativeQuery = true)
    List<Object[]> getRailpadCancelledInspectionCalls();

    /** IBS completed list: the same cancelled / blocked calls for the given (acknowledged) call numbers. */
    @Query(value = RAILPAD_CANCELLED_SELECT + """
            AND ic.call_no IN (:callNos)
            """ + RAILPAD_CANCELLED_GROUP_BY, nativeQuery = true)
    List<Object[]> getRailpadCancelledInspectionCallsFor(@Param("callNos") java.util.Collection<String> callNos);
}
