package com.sarthi.installment.repository;

import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * All calls of the same PO + stage as the given call, in raise order (created_at, id), with what the
 * installment rule needs. Each row: [0] callNo, [1] statuses (call status + latest workflow status/action,
 * upper case, to spot WITHDRAW / CANCEL), [2] accepted qty of the call (0 = rejected or no result yet).
 */
public interface InstallmentQueryRepository extends Repository<RailInspectionCall, Long> {

    /** ERC: same po_no + type_of_call (Raw Material / Process / Final). Process accepted = shearing manufactured - rejected. */
    @Query(value = """
        SELECT ic.ic_number,
               UPPER(CONCAT(COALESCE(ic.status, ''), ' ', COALESCE(wt.STATUS, ''), ' ', COALESCE(wt.ACTION, ''))),
               CASE UPPER(TRIM(ic.type_of_call))
                   WHEN 'PROCESS' THEN (SELECT COALESCE(SUM(GREATEST(0, COALESCE(p.shearing_manufactured, 0) - COALESCE(p.total_rejected, 0))), 0)
                                        FROM process_line_final_result p WHERE p.inspection_call_no = ic.ic_number)
                   WHEN 'FINAL'   THEN (SELECT COALESCE(SUM(f.qty_now_passed), 0)
                                        FROM final_cumulative_results f WHERE f.inspection_call_no = ic.ic_number)
                   ELSE                (SELECT COALESCE(SUM(r.weight_accepted_mt), 0)
                                        FROM rm_heat_final_result r WHERE r.inspection_call_no = ic.ic_number)
               END
        FROM inspection_calls ic
        JOIN inspection_calls t ON t.ic_number = :callNo
        LEFT JOIN workflow_transition wt ON wt.workflowtransitionid = (
            SELECT MAX(w2.workflowtransitionid) FROM workflow_transition w2
            WHERE w2.requestid COLLATE utf8mb4_unicode_ci = ic.ic_number COLLATE utf8mb4_unicode_ci)
        WHERE TRIM(ic.po_no) = TRIM(t.po_no)
          AND UPPER(TRIM(ic.type_of_call)) = UPPER(TRIM(t.type_of_call))
        ORDER BY ic.created_at, ic.id
        """, nativeQuery = true)
    List<Object[]> findErcCallsOfSamePoAndStage(@Param("callNo") String callNo);

    /** Rail Pad: same po_no + call_type (PROCESS / FINAL). Accepted = process result / final lot results accepted qty. */
    @Query(value = """
        SELECT c.call_no,
               UPPER(CONCAT(COALESCE(c.status, ''), ' ', COALESCE(wt.status, ''), ' ', COALESCE(wt.action, ''))),
               CASE WHEN UPPER(TRIM(c.call_type)) = 'PROCESS'
                    THEN (SELECT COALESCE(SUM(r.total_accepted_qty), 0) FROM rail_process_inspection_result r WHERE r.inspection_call_id = c.id)
                    ELSE (SELECT COALESCE(SUM(l.accepted_qty), 0) FROM rail_final_inspection_lot_results l WHERE l.call_no = c.call_no)
               END
        FROM rail_inspection_call c
        JOIN rail_inspection_call t ON t.call_no = :callNo
        LEFT JOIN rail_workflow_transaction wt ON wt.workflow_transition_id = (
            SELECT MAX(w2.workflow_transition_id) FROM rail_workflow_transaction w2
            WHERE w2.request_id COLLATE utf8mb4_unicode_ci = c.call_no COLLATE utf8mb4_unicode_ci)
        WHERE TRIM(c.po_no) = TRIM(t.po_no)
          AND UPPER(TRIM(COALESCE(c.call_type, 'FINAL'))) = UPPER(TRIM(COALESCE(t.call_type, 'FINAL')))
        ORDER BY c.created_at, c.id
        """, nativeQuery = true)
    List<Object[]> findRailPadCallsOfSamePoAndStage(@Param("callNo") String callNo);
}
