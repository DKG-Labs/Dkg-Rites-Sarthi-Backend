package com.sarthi.processcall.repository;

import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Process calls with their latest workflow row (ERC EP / Rail Pad RPP). Pending / overdue filtering on the
 * status is done in Java against the allow-lists in ProcessCallConstants.
 */
public interface ProcessCallQueryRepository extends Repository<RailInspectionCall, Long> {

    /**
     * ERC process calls raised before :cutoff.
     * [0] callNo, [1] poNo, [2] poSr, [3] vendor, [4] unit, [5] createdAt, [6] latest wf status, [7] latest job status,
     * [8] call status, [9] latest workflowtransitionid
     */
    @Query(value = """
        SELECT ic.ic_number, ic.po_no, ic.po_serial_no, ic.vendor_id, COALESCE(ic.unit_name, ic.place_of_inspection),
               ic.created_at, wt.STATUS, wt.job_status, ic.status, wt.workflowtransitionid
        FROM inspection_calls ic
        LEFT JOIN workflow_transition wt ON wt.workflowtransitionid = (
            SELECT MAX(w2.workflowtransitionid) FROM workflow_transition w2
            WHERE w2.requestid COLLATE utf8mb4_unicode_ci = ic.ic_number COLLATE utf8mb4_unicode_ci)
        WHERE UPPER(ic.type_of_call) = 'PROCESS'
          AND ic.created_at < :cutoff
        """, nativeQuery = true)
    List<Object[]> findErcProcessCallsRaisedBefore(@Param("cutoff") LocalDateTime cutoff);

    /**
     * Rail Pad process calls raised before :cutoff.
     * [0] callNo, [1] poNo, [2] poSr, [3] vendor, [4] plant, [5] createdAt, [6] latest action, [7] latest status, [8] call status
     */
    @Query(value = """
        SELECT ic.call_no, ic.po_no, ic.po_sr, ic.vendor_code, ic.plant_id, ic.created_at,
               wt.action, wt.status, ic.status
        FROM rail_inspection_call ic
        LEFT JOIN rail_workflow_transaction wt ON wt.workflow_transition_id = (
            SELECT MAX(w2.workflow_transition_id) FROM rail_workflow_transaction w2
            WHERE w2.request_id COLLATE utf8mb4_unicode_ci = ic.call_no COLLATE utf8mb4_unicode_ci)
        WHERE ic.call_no LIKE 'RPP-%'
          AND ic.created_at < :cutoff
        """, nativeQuery = true)
    List<Object[]> findRailProcessCallsRaisedBefore(@Param("cutoff") LocalDateTime cutoff);

    /**
     * Rail Pad process calls of one plant + PO + Sr. (any age), same columns as findRailProcessCallsRaisedBefore.
     */
    @Query(value = """
        SELECT ic.call_no, ic.po_no, ic.po_sr, ic.vendor_code, ic.plant_id, ic.created_at,
               wt.action, wt.status, ic.status
        FROM rail_inspection_call ic
        LEFT JOIN rail_workflow_transaction wt ON wt.workflow_transition_id = (
            SELECT MAX(w2.workflow_transition_id) FROM rail_workflow_transaction w2
            WHERE w2.request_id COLLATE utf8mb4_unicode_ci = ic.call_no COLLATE utf8mb4_unicode_ci)
        WHERE ic.call_no LIKE 'RPP-%'
          AND TRIM(LEADING ':' FROM TRIM(ic.plant_id)) = :plantId
          AND TRIM(ic.po_no) = :poNo
          AND COALESCE(TRIM(ic.po_sr), '') = :poSr
        """, nativeQuery = true)
    List<Object[]> findRailProcessCallsOfPlantPoSr(@Param("plantId") String plantId, @Param("poNo") String poNo,
                                                   @Param("poSr") String poSr);
}
