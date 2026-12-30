package com.sarthi.repository;

import com.sarthi.entity.WorkflowTransition;
import org.springframework.beans.PropertyValues;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface WorkflowTransitionRepository extends JpaRepository<WorkflowTransition, Integer> {
    WorkflowTransition findByWorkflowIdAndRequestId(Integer workflowId, String requestId);
    List<WorkflowTransition> findByRequestIdOrderByWorkflowTransitionIdAsc(String requestId);
    List<WorkflowTransition> findByRequestIdAndStatus(String requestId, String status);

    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE WorkflowTransition wt SET wt.assignedToUser = :newUser WHERE wt.workflowTransitionId = (SELECT w2.workflowTransitionId FROM (SELECT MAX(workflowTransitionId) AS workflowTransitionId FROM WorkflowTransition WHERE requestId = :callNo) w2)")
    int updateAssignedToUserForLatestTransaction(@Param("callNo") String callNo, @Param("newUser") Integer newUser);

    @Query(value = """
            SELECT
                SUM(CASE WHEN wt.REQUESTID LIKE 'ER-%' THEN 1 ELSE 0 END) AS rmCount,
                SUM(CASE WHEN wt.REQUESTID LIKE 'EP-%' THEN 1 ELSE 0 END) AS processCount,
                SUM(CASE WHEN wt.REQUESTID LIKE 'EF-%' THEN 1 ELSE 0 END) AS finalCount
            FROM workflow_transition wt
            INNER JOIN (
                SELECT requestid, MAX(workflowtransitionid) latest_id
                FROM workflow_transition
                GROUP BY requestid
            ) x ON wt.workflowtransitionid = x.latest_id
            JOIN inspection_calls ic ON wt.REQUESTID = ic.ic_number
            JOIN po_header ph ON ic.po_no = ph.po_no
            LEFT JOIN (SELECT call_no, MAX(certificate_no) AS cert_no FROM inspection_complete_details GROUP BY call_no) icd ON icd.call_no = ic.ic_number
            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM rm_ic_edit GROUP BY ic_number) red
                   ON red.ic_no = COALESCE(icd.cert_no, ic.ic_number) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM PROCESS_IC_EDIT GROUP BY ic_number) ped
                   ON ped.ic_no = COALESCE(icd.cert_no, ic.ic_number) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (SELECT ic_number COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM FINAL_IC_EDIT GROUP BY ic_number) fed
                   ON fed.ic_no = COALESCE(icd.cert_no, ic.ic_number) COLLATE utf8mb4_unicode_ci
            WHERE wt.STATUS = 'SEND_CALL_TO_IBS'
            AND (:poiCode IS NULL OR :poiCode = '' OR ic.place_of_inspection = :poiCode)
            AND (:rlyShortName IS NULL OR :rlyShortName = '' OR ph.rly_short_name = :rlyShortName)
            AND (:startDate IS NULL OR :startDate = '' OR COALESCE(
                    CASE WHEN wt.REQUESTID LIKE 'ER-%' THEN red.ic_dt
                         WHEN wt.REQUESTID LIKE 'EP-%' THEN ped.ic_dt
                         WHEN wt.REQUESTID LIKE 'EF-%' THEN fed.ic_dt END,
                    wt.CREATEDDATE) >= :startDate)
            AND (:endDate IS NULL OR :endDate = '' OR COALESCE(
                    CASE WHEN wt.REQUESTID LIKE 'ER-%' THEN red.ic_dt
                         WHEN wt.REQUESTID LIKE 'EP-%' THEN ped.ic_dt
                         WHEN wt.REQUESTID LIKE 'EF-%' THEN fed.ic_dt END,
                    wt.CREATEDDATE) <= :endDate)
            """, nativeQuery = true)
    Map<String, Object> getIcIssuedCounts(
            @Param("poiCode") String poiCode,
            @Param("rlyShortName") String rlyShortName,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate);

    /**
     * Final ICs issued per PO: calls (EF-) whose latest workflow status is SEND_CALL_TO_IBS,
     * the same rule the IC Issued card uses.
     */
    @Query(value = """
            SELECT ic.po_no AS poNo,
                   COUNT(DISTINCT ic.ic_number) AS icCount
            FROM workflow_transition wt
            INNER JOIN (
                SELECT requestid, MAX(workflowtransitionid) latest_id
                FROM workflow_transition
                GROUP BY requestid
            ) x ON wt.workflowtransitionid = x.latest_id
            INNER JOIN inspection_calls ic ON wt.REQUESTID = ic.ic_number
            WHERE wt.STATUS = 'SEND_CALL_TO_IBS'
            AND wt.REQUESTID LIKE 'EF-%'
            AND ic.po_no IN (:poNos)
            GROUP BY ic.po_no
            """, nativeQuery = true)
    List<Object[]> countFinalIcIssuedByPoNos(@Param("poNos") java.util.Collection<String> poNos);

    /**
     * Final ICs issued per PO for Rail Pad.
     * Uses rail_workflow_transaction (Rail Pad's own workflow table, workflow_id=2).
     * rail_inspection_call.po_no stores "barePoNo/ZONE/item" so the first SUBSTRING_INDEX segment
     * gives the bare PO number — same extraction logic used by the accepted-qty query.
     */
    @Query(value = """
            SELECT
                CASE WHEN ric.po_no LIKE '%/%'
                    THEN SUBSTRING_INDEX(TRIM(SUBSTRING_INDEX(ric.po_no, '/', 1)), ' ', -1)
                    ELSE ric.po_no
                END AS barePoNo,
                COUNT(DISTINCT ric.call_no) AS icCount
            FROM rail_workflow_transaction rwt
            INNER JOIN (
                SELECT request_id, MAX(workflow_transition_id) AS max_id
                FROM rail_workflow_transaction
                WHERE workflow_id = 2
                GROUP BY request_id
            ) latest ON rwt.request_id = latest.request_id
                AND rwt.workflow_transition_id = latest.max_id
            INNER JOIN rail_inspection_call ric
                ON rwt.request_id COLLATE utf8mb4_unicode_ci = ric.call_no COLLATE utf8mb4_unicode_ci
            WHERE (
                UPPER(COALESCE(rwt.status, '')) = 'SEND_CALL_TO_IBS'
                OR UPPER(COALESCE(rwt.action, '')) = 'SEND_CALL_TO_IBS'
            )
            AND rwt.request_id LIKE 'RPF-%'
            AND CASE WHEN ric.po_no LIKE '%/%'
                THEN SUBSTRING_INDEX(TRIM(SUBSTRING_INDEX(ric.po_no, '/', 1)), ' ', -1)
                ELSE ric.po_no
            END IN (:poNos)
            GROUP BY CASE WHEN ric.po_no LIKE '%/%'
                THEN SUBSTRING_INDEX(TRIM(SUBSTRING_INDEX(ric.po_no, '/', 1)), ' ', -1)
                ELSE ric.po_no
            END
            """, nativeQuery = true)
    List<Object[]> countFinalIcIssuedByRailPadPoNos(@Param("poNos") java.util.Collection<String> poNos);

    /** Process ICs issued (latest step SEND_CALL_TO_IBS) per bare PO for Rail Pad (RPP- calls). */
    @Query(value = """
            SELECT
                CASE WHEN ric.po_no LIKE '%/%'
                    THEN SUBSTRING_INDEX(TRIM(SUBSTRING_INDEX(ric.po_no, '/', 1)), ' ', -1)
                    ELSE ric.po_no
                END AS barePoNo,
                COUNT(DISTINCT ric.call_no) AS icCount
            FROM rail_workflow_transaction rwt
            INNER JOIN (
                SELECT request_id, MAX(workflow_transition_id) AS max_id
                FROM rail_workflow_transaction
                WHERE request_id LIKE 'RPP-%'
                GROUP BY request_id
            ) latest ON rwt.workflow_transition_id = latest.max_id
            INNER JOIN rail_inspection_call ric
                ON rwt.request_id COLLATE utf8mb4_unicode_ci = ric.call_no COLLATE utf8mb4_unicode_ci
            WHERE (
                UPPER(COALESCE(rwt.status, '')) = 'SEND_CALL_TO_IBS'
                OR UPPER(COALESCE(rwt.action, '')) = 'SEND_CALL_TO_IBS'
            )
            AND CASE WHEN ric.po_no LIKE '%/%'
                THEN SUBSTRING_INDEX(TRIM(SUBSTRING_INDEX(ric.po_no, '/', 1)), ' ', -1)
                ELSE ric.po_no
            END IN (:poNos)
            GROUP BY barePoNo
            """, nativeQuery = true)
    List<Object[]> countProcessIcIssuedByRailPadPoNos(@Param("poNos") java.util.Collection<String> poNos);

    @Query(value = "SELECT * FROM WORKFLOW_TRANSITION WHERE WORKFLOWTRANSITIONID IN (" +
            "  SELECT MAX(wt.WORKFLOWTRANSITIONID) " +
            "  FROM WORKFLOW_TRANSITION wt " +
            "  WHERE (:rio IS NULL OR wt.RIO = :rio OR wt.REQUESTID IN (" +
            "    SELECT wt2.REQUESTID FROM WORKFLOW_TRANSITION wt2 WHERE wt2.RIO = :rio" +
            "  )) " +
            "  GROUP BY wt.REQUESTID" +
            ")", nativeQuery = true)
    List<WorkflowTransition> findLatestByRio(@Param("rio") String rio);

    // @Query("SELECT COUNT(w) FROM WorkflowTransition w " +
    // "WHERE w.assignedToUser = :ieUserId AND w.status IN
    // ('VERIFIED','ASSIGNED','INITIATED')")
    // int countActiveCallsForIE(@Param("ieUserId") Integer ieUserId);
    @Query("SELECT COUNT(w) FROM WorkflowTransition w " +
            "WHERE w.workflowTransitionId IN (" +
            "   SELECT MAX(w2.workflowTransitionId) FROM WorkflowTransition w2 " +
            "   WHERE w2.assignedToUser = :ieUserId GROUP BY w2.requestId" +
            ") AND w.jobStatus IN ('ASSIGNED','IN_PROGRESS','VERIFIED','INITIATED')")
    int countActiveCallsForIE(@Param("ieUserId") Integer ieUserId);

    @Query(value = "SELECT rio FROM WORKFLOW_TRANSITION WHERE requestid = :callNo AND job_status = 'Created' ORDER BY WORKFLOWTRANSITIONID ASC LIMIT 1", nativeQuery = true)
    String findRioByCallNoAndStatusCreated(@Param("callNo") String callNo);

    /** RIO of the call from its first workflow row that has one (diversion calls have no 'Created' row). */
    @Query(value = "SELECT rio FROM WORKFLOW_TRANSITION WHERE requestid = :callNo AND rio IS NOT NULL AND TRIM(rio) <> '' ORDER BY WORKFLOWTRANSITIONID ASC LIMIT 1", nativeQuery = true)
    String findFirstRioByCallNo(@Param("callNo") String callNo);

    WorkflowTransition findTopByRequestIdOrderByWorkflowTransitionIdDesc(String requestId);

    WorkflowTransition findFirstByRequestIdOrderByWorkflowTransitionIdDesc(String requestId);

    WorkflowTransition findFirstByRequestIdAndRioIsNotNullOrderByWorkflowTransitionIdDesc(String requestId);

    List<WorkflowTransition> findByRequestIdOrderByWorkflowTransitionIdDesc(String requestId);

    @Query(value = "SELECT * FROM WORKFLOW_TRANSITION WHERE WORKFLOWTRANSITIONID IN (" +
            "  SELECT MAX(WORKFLOWTRANSITIONID) " +
            "  FROM WORKFLOW_TRANSITION " +
            "  WHERE REQUESTID IN (:requestIds) " +
            "  GROUP BY REQUESTID" +
            ")", nativeQuery = true)
    List<WorkflowTransition> findLatestByRequestIds(@Param("requestIds") List<String> requestIds);

    /*
     * @Query("SELECT wt FROM WorkflowTransition wt " +
     * "WHERE wt.workflowTransitionId IN (" +
     * "    SELECT MAX(wt2.workflowTransitionId) " +
     * "    FROM WorkflowTransition wt2 " +
     * "    GROUP BY wt2.requestId" +
     * ") " +
     * "AND wt.nextRoleName = :roleName " +
     * "AND wt.jobStatus IN ('IN_PROGRESS','VERIFIED','APPROVED','REGISTERED','Created','ASSIGNED','REJECTED','PAUSED')"
     * )
     * List<WorkflowTransition> findPendingByRole(@Param("roleName") String
     * roleName);
     * 
     */
    @Query("SELECT wt FROM WorkflowTransition wt " +
            "WHERE wt.workflowTransitionId IN (" +
            "   SELECT MAX(wt2.workflowTransitionId) " +
            "   FROM WorkflowTransition wt2 " +
            "   WHERE wt2.transitionId NOT IN (42,44,45) " + // Exclude qty edit transitions
            "   GROUP BY wt2.requestId" +
            ") " +
            "AND wt.nextRoleName = :roleName " +
            "AND wt.jobStatus IN ('IN_PROGRESS','VERIFIED','APPROVED','REGISTERED','Created','ASSIGNED','REJECTED','PAUSED') " +
            "ORDER BY wt.workflowTransitionId DESC")
    List<WorkflowTransition> findPendingByRole(@Param("roleName") String roleName);

    @Query("""
            SELECT wt FROM WorkflowTransition wt
            WHERE wt.workflowTransitionId IN (
                SELECT MAX(wt2.workflowTransitionId)
                FROM WorkflowTransition wt2
                WHERE wt2.transitionId NOT IN (42,44,45)
                GROUP BY wt2.requestId
            )
            AND wt.nextRoleName IN :roleNames
            AND wt.jobStatus IN (
                'IN_PROGRESS','VERIFIED','APPROVED','REGISTERED',
                'Created','ASSIGNED','REJECTED','PAUSED'
            )
            ORDER BY wt.workflowTransitionId DESC
            """)
    List<WorkflowTransition> findPendingByRoles(
            @Param("roleNames") List<String> roleNames);

    /** Original call date per request: created date of the 'Created' workflow row (bulk, one query). Returns [requestId, Date]. */
    @Query("""
            SELECT wt.requestId, MIN(wt.createdDate)
            FROM WorkflowTransition wt
            WHERE wt.requestId IN :requestIds
              AND (UPPER(wt.status) = 'CREATED' OR UPPER(wt.action) = 'CREATED')
            GROUP BY wt.requestId
            """)
    List<Object[]> findCreatedDatesByRequestIdIn(@Param("requestIds") List<String> requestIds);

    @Query("SELECT wt FROM WorkflowTransition wt " +
            "WHERE wt.workflowTransitionId IN (" +
            "     SELECT MAX(wt2.workflowTransitionId) " +
            "     FROM WorkflowTransition wt2 " +
            "     WHERE wt2.transitionId IN (42, 44, 45) " +
            "     GROUP BY wt2.requestId" +
            ") " +
            "AND wt.nextRoleName = :roleName " +
            "ORDER BY wt.createdDate DESC")
    List<WorkflowTransition> findPendingQtyEditByRole(@Param("roleName") String roleName);

    List<WorkflowTransition> findByRequestId(String requestId);

    @Query("SELECT w FROM WorkflowTransition w " +
            "WHERE w.status = :status " +
            "AND w.requestId = :requestId " +
            "AND w.currentRoleName = :roleName")
    WorkflowTransition findByStatusRequestIdAndCurrentRoleName(
            @Param("status") String status,
            @Param("requestId") String requestId,
            @Param("roleName") String roleName);

    WorkflowTransition findTopByRequestIdAndStatus(String requestId, String initiateInspection);

    WorkflowTransition findTopByRequestIdAndStatusOrderByWorkflowTransitionIdDesc(String requestId,
            String callRegistered);

    @Query("SELECT w FROM WorkflowTransition w WHERE w.status = 'BLOCKED'")
    List<WorkflowTransition> findBlockedTransitions();

    List<WorkflowTransition> findAllByStatusAndCreatedBy(String status, Integer createdBy);

    @Query("""
            SELECT DISTINCT wt
            FROM WorkflowTransition wt
            LEFT JOIN ProcessIeUsers pm
                   ON wt.processIeUserId = pm.processUserId
            LEFT JOIN com.sarthi.entity.rawmaterial.InspectionCall ic
                   ON wt.requestId = ic.icNumber
            LEFT JOIN com.sarthi.entity.PoiProcessIeMapping pim
                   ON pim.poiCode = ic.placeOfInspection
            LEFT JOIN com.sarthi.entity.UserMaster um
                   ON um.employeeCode = pim.employeeCode
            WHERE NOT EXISTS (
                SELECT 1 FROM WorkflowTransition newer
                WHERE newer.requestId = wt.requestId
                  AND newer.workflowTransitionId > wt.workflowTransitionId
            )
            AND (wt.requestId IS NOT NULL OR wt.workflowTransitionId = (
                SELECT MAX(wn.workflowTransitionId) FROM WorkflowTransition wn WHERE wn.requestId IS NULL))
            AND wt.status IN ('INSPECTION_COMPLETE_CONFIRM', 'GENERATE_IC', 'DSC_SIGN_IC')
            AND UPPER(COALESCE(wt.status, '')) NOT LIKE '%CANCEL%'
            AND UPPER(COALESCE(wt.status, '')) <> 'BLOCKED'
            AND UPPER(COALESCE(wt.action, '')) NOT LIKE '%CANCEL%'
            AND UPPER(COALESCE(wt.action, '')) <> 'BLOCKED'
              AND (
                   (wt.requestId LIKE 'EP%' AND
                       (um.userId = :userId
                        OR pm.ieUserId = :userId
                        OR wt.processIeUserId = :userId)
                   )
                   OR
                   (wt.requestId NOT LIKE 'EP%'
                        AND (wt.modifiedBy = :userId OR wt.createdBy = :userId OR wt.assignedToUser = :userId)
                   )
              )
            """)
    List<WorkflowTransition> findCompletedByUserRule(
            @Param("userId") Long userId);

    @Query("""
            SELECT DISTINCT wt
            FROM WorkflowTransition wt
            LEFT JOIN ProcessIeUsers pm
                   ON wt.processIeUserId = pm.processUserId
            LEFT JOIN com.sarthi.entity.rawmaterial.InspectionCall ic
                   ON wt.requestId = ic.icNumber
            LEFT JOIN com.sarthi.entity.PoiProcessIeMapping pim
                   ON pim.poiCode = ic.placeOfInspection
            LEFT JOIN com.sarthi.entity.UserMaster um
                   ON um.employeeCode = pim.employeeCode
            WHERE NOT EXISTS (
                SELECT 1 FROM WorkflowTransition newer
                WHERE newer.requestId = wt.requestId
                  AND newer.workflowTransitionId > wt.workflowTransitionId
            )
            AND (wt.requestId IS NOT NULL OR wt.workflowTransitionId = (
                SELECT MAX(wn.workflowTransitionId) FROM WorkflowTransition wn WHERE wn.requestId IS NULL))
            AND wt.status IN ('DSC_SIGN_IC', 'Completed')
            AND UPPER(COALESCE(wt.status, '')) NOT LIKE '%CANCEL%'
            AND UPPER(COALESCE(wt.status, '')) <> 'BLOCKED'
            AND UPPER(COALESCE(wt.action, '')) NOT LIKE '%CANCEL%'
            AND UPPER(COALESCE(wt.action, '')) <> 'BLOCKED'
            AND UPPER(COALESCE(wt.status, '')) NOT IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED')
            AND UPPER(COALESCE(wt.action, '')) NOT IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'SEND CALL TO IBS')
              AND (
                   (wt.requestId LIKE 'EP%' AND
                       (um.userId = :userId
                        OR pm.ieUserId = :userId
                        OR wt.processIeUserId = :userId)
                   )
                   OR
                   (wt.requestId NOT LIKE 'EP%'
                        AND (wt.modifiedBy = :userId OR wt.createdBy = :userId OR wt.assignedToUser = :userId)
                   )
              )
            """)
    List<WorkflowTransition> findSignedByUserRule(
            @Param("userId") Long userId);

    @Query("""
            SELECT DISTINCT wt
            FROM WorkflowTransition wt
            LEFT JOIN ProcessIeUsers pm
                   ON wt.processIeUserId = pm.processUserId
            LEFT JOIN com.sarthi.entity.rawmaterial.InspectionCall ic
                   ON wt.requestId = ic.icNumber
            LEFT JOIN com.sarthi.entity.PoiProcessIeMapping pim
                   ON pim.poiCode = ic.placeOfInspection
            LEFT JOIN com.sarthi.entity.UserMaster um
                   ON um.employeeCode = pim.employeeCode
            WHERE NOT EXISTS (
                SELECT 1 FROM WorkflowTransition newer
                WHERE newer.requestId = wt.requestId
                  AND newer.workflowTransitionId > wt.workflowTransitionId
            )
            AND (wt.requestId IS NOT NULL OR wt.workflowTransitionId = (
                SELECT MAX(wn.workflowTransitionId) FROM WorkflowTransition wn WHERE wn.requestId IS NULL))
            AND (UPPER(COALESCE(wt.status, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'CANCELLED', 'CANCEL', 'COMPLETED-CANCELLED', 'BLOCKED') 
                 OR UPPER(COALESCE(wt.action, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'SEND CALL TO IBS', 'CANCEL', 'CANCEL_CALL', 'CANCELLED', 'BLOCKED')
                 OR UPPER(COALESCE(wt.status, '')) LIKE '%CANCEL%'
                 OR UPPER(COALESCE(wt.jobStatus, '')) LIKE '%CANCEL%'
                 OR UPPER(COALESCE(wt.jobStatus, '')) = 'BLOCKED')
              AND (
                   (wt.requestId LIKE 'EP%' AND
                       (um.userId = :userId
                        OR pm.ieUserId = :userId
                        OR wt.processIeUserId = :userId)
                   )
                   OR
                   (wt.requestId NOT LIKE 'EP%'
                        AND (wt.modifiedBy = :userId OR wt.createdBy = :userId OR wt.assignedToUser = :userId)
                   )
              )
            ORDER BY wt.workflowTransitionId DESC
            """)
    List<WorkflowTransition> findClosedByUserRule(
            @Param("userId") Long userId);


    @Query("""
                SELECT
                    MIN(w.createdDate),
                    MAX(
                        CASE
                            WHEN w.status = 'INSPECTION_COMPLETE_CONFIRM'
                            THEN w.createdDate
                            ELSE NULL
                        END
                    )
                FROM WorkflowTransition w
                WHERE w.requestId = :requestId
            """)
    List<Object[]> findStartAndEndDateByRequestId(
            @Param("requestId") String requestId);

    @Query("""
                SELECT
                    w.requestId,
                    MIN(w.createdDate),
                    MAX(
                        CASE
                            WHEN w.status = 'INSPECTION_COMPLETE_CONFIRM'
                            THEN w.createdDate
                        END
                    )
                FROM WorkflowTransition w
                WHERE w.requestId IN :requestIds
                GROUP BY w.requestId
            """)
    List<Object[]> findStartAndEndDateByRequestIds(
            @Param("requestIds") List<String> requestIds);

    @Query(value = """
            SELECT 'RM' as category,
                   COUNT(DISTINCT CASE WHEN has_initiate = 1 AND is_complete = 0 THEN requestId END) as under,
                   COUNT(DISTINCT CASE WHEN has_created = 1 AND has_initiate = 0 AND is_complete = 0 THEN requestId END) as pending
            FROM (
                SELECT requestId,
                       MAX(CASE WHEN UPPER(status) LIKE '%INITIATE%INSPECTION%' THEN 1 ELSE 0 END) as has_initiate,
                       MAX(CASE WHEN UPPER(status) = 'CREATED' THEN 1 ELSE 0 END) as has_created,
                       MAX(CASE WHEN UPPER(status) LIKE '%COMPLETE%CONFIRM%' THEN 1 ELSE 0 END) as is_complete
                FROM workflow_transition
                WHERE requestId LIKE '%ER%'
                GROUP BY requestId
            ) t1
            UNION ALL
            SELECT 'Process' as category,
                   COUNT(DISTINCT CASE WHEN has_initiate = 1 AND is_complete = 0 THEN requestId END) as under,
                   COUNT(DISTINCT CASE WHEN has_created = 1 AND has_initiate = 0 AND is_complete = 0 THEN requestId END) as pending
            FROM (
                SELECT requestId,
                       MAX(CASE WHEN UPPER(status) LIKE '%INITIATE%INSPECTION%' THEN 1 ELSE 0 END) as has_initiate,
                       MAX(CASE WHEN UPPER(status) = 'CREATED' THEN 1 ELSE 0 END) as has_created,
                       MAX(CASE WHEN UPPER(status) LIKE '%COMPLETE%CONFIRM%' THEN 1 ELSE 0 END) as is_complete
                FROM workflow_transition
                WHERE requestId LIKE '%EP%'
                GROUP BY requestId
            ) t2
            UNION ALL
            SELECT 'Final' as category,
                   COUNT(DISTINCT CASE WHEN has_initiate = 1 AND is_complete = 0 THEN requestId END) as under,
                   COUNT(DISTINCT CASE WHEN has_created = 1 AND has_initiate = 0 AND is_complete = 0 THEN requestId END) as pending
            FROM (
                SELECT requestId,
                       MAX(CASE WHEN UPPER(status) LIKE '%INITIATE%INSPECTION%' THEN 1 ELSE 0 END) as has_initiate,
                       MAX(CASE WHEN UPPER(status) = 'CREATED' THEN 1 ELSE 0 END) as has_created,
                       MAX(CASE WHEN UPPER(status) LIKE '%COMPLETE%CONFIRM%' THEN 1 ELSE 0 END) as is_complete
                FROM workflow_transition
                WHERE requestId LIKE '%EF%'
                GROUP BY requestId
            ) t3
            """, nativeQuery = true)
    List<Object[]> getInspectionCallStatusBreakdown();

    /*
     * @Query(value = """
     * SELECT 'RM' as category,
     * COUNT(DISTINCT CASE WHEN has_initiate = 1 AND is_complete = 0 THEN requestId
     * END) as under,
     * COUNT(DISTINCT CASE WHEN has_created = 1 AND has_initiate = 0 AND is_complete
     * = 0 THEN requestId END) as pending
     * FROM (
     * SELECT requestId,
     * MAX(CASE WHEN UPPER(status) LIKE '%INITIATE%INSPECTION%' THEN 1 ELSE 0 END)
     * as has_initiate,
     * MAX(CASE WHEN UPPER(status) = 'CREATED' THEN 1 ELSE 0 END) as has_created,
     * MAX(CASE WHEN UPPER(status) LIKE '%COMPLETE%CONFIRM%' THEN 1 ELSE 0 END) as
     * is_complete
     * FROM workflow_transition
     * WHERE requestId LIKE '%ER%'
     * AND requestId NOT IN (SELECT ic_number FROM inspection_calls WHERE po_no =
     * :excludePo)
     * GROUP BY requestId
     * ) t1
     * UNION ALL
     * SELECT 'Process' as category,
     * COUNT(DISTINCT CASE WHEN has_initiate = 1 AND is_complete = 0 THEN requestId
     * END) as under,
     * COUNT(DISTINCT CASE WHEN has_created = 1 AND has_initiate = 0 AND is_complete
     * = 0 THEN requestId END) as pending
     * FROM (
     * SELECT requestId,
     * MAX(CASE WHEN UPPER(status) LIKE '%INITIATE%INSPECTION%' THEN 1 ELSE 0 END)
     * as has_initiate,
     * MAX(CASE WHEN UPPER(status) = 'CREATED' THEN 1 ELSE 0 END) as has_created,
     * MAX(CASE WHEN UPPER(status) LIKE '%COMPLETE%CONFIRM%' THEN 1 ELSE 0 END) as
     * is_complete
     * FROM workflow_transition
     * WHERE requestId LIKE '%EP%'
     * AND requestId NOT IN (SELECT ic_number FROM inspection_calls WHERE po_no =
     * :excludePo)
     * GROUP BY requestId
     * ) t2
     * UNION ALL
     * SELECT 'Final' as category,
     * COUNT(DISTINCT CASE WHEN has_initiate = 1 AND is_complete = 0 THEN requestId
     * END) as under,
     * COUNT(DISTINCT CASE WHEN has_created = 1 AND has_initiate = 0 AND is_complete
     * = 0 THEN requestId END) as pending
     * FROM (
     * SELECT requestId,
     * MAX(CASE WHEN UPPER(status) LIKE '%INITIATE%INSPECTION%' THEN 1 ELSE 0 END)
     * as has_initiate,
     * MAX(CASE WHEN UPPER(status) = 'CREATED' THEN 1 ELSE 0 END) as has_created,
     * MAX(CASE WHEN UPPER(status) LIKE '%COMPLETE%CONFIRM%' THEN 1 ELSE 0 END) as
     * is_complete
     * FROM workflow_transition
     * WHERE requestId LIKE '%EF%'
     * AND requestId NOT IN (SELECT ic_number FROM inspection_calls WHERE po_no =
     * :excludePo)
     * GROUP BY requestId
     * ) t3
     * """, nativeQuery = true)
     * List<Object[]> getInspectionCallStatusBreakdownExcludingDummyPo(
     * 
     * @Param("excludePo") String excludePo,
     * 
     * @Param("poiCode") String poiCode,
     * 
     * @Param("rlyShortName") String rlyShortName,
     * 
     * @Param("startDate") String startDate,
     * 
     * @Param("endDate") String endDate);
     */
    @Query(value = """

            SELECT
                stage.category,

                COUNT(
                                     CASE
                                         WHEN (
                                             stage.category = 'Process'
                                             AND stage.latest_status IN (
                                                 'PAUSED',
                                                 'PAUSE_INSPECTION_RESUME_NEXT_DAY',
                                                 'ENTER_SHIFT_DETAILS_AND_START_INSPECTION'
                                             )
                                         )
                                         OR (
                                             stage.category <> 'Process'
                                             AND stage.latest_status IN (
                                                 'VERIFY_PO_DETAILS',
                                                 'PAUSED',
                                                 'PAUSE_INSPECTION_RESUME_NEXT_DAY',
                                                 'ENTER_SHIFT_DETAILS_AND_START_INSPECTION'
                                             )
                                         )
                                         THEN 1
                                     END
                                 ) AS under_count,

                COUNT(
                    CASE
                        WHEN stage.latest_status IN (
                            'CREATED',
                            'Created',
                            'VERIFIED',
                            'RETURNED',
                            'CALL_REGISTERED',
                            'IE_SCHEDULED',
                            'INITIATE_INSPECTION'
                        )
                        THEN 1
                    END
                ) AS pending_count

            FROM (

                SELECT
                    ic.ic_number,

                    CASE
                        WHEN ic.ic_number LIKE '%ER%' THEN 'RM'
                        WHEN ic.ic_number LIKE '%EP%' THEN 'Process'
                        WHEN ic.ic_number LIKE '%EF%' THEN 'Final'
                    END AS category,

                    UPPER(wt.STATUS) AS latest_status

                FROM inspection_calls ic

                INNER JOIN (

                    SELECT
                        REQUESTID,
                        MAX(WORKFLOWTRANSITIONID) AS latest_transition_id

                    FROM workflow_transition

                    GROUP BY REQUESTID

                ) latest
                    ON latest.REQUESTID = ic.ic_number
                INNER JOIN workflow_transition wt
                    ON wt.WORKFLOWTRANSITIONID = latest.latest_transition_id
                LEFT JOIN po_header ph ON ic.po_no = ph.po_no
                WHERE ic.po_no <> :excludePo
                  AND (:poiCode IS NULL OR :poiCode = '' OR ic.place_of_inspection = :poiCode)
                  AND (:rlyShortName IS NULL OR :rlyShortName = '' OR ph.rly_short_name = :rlyShortName)
                  AND (:startDate IS NULL OR :startDate = '' OR wt.CREATEDDATE >= :startDate)
                  AND (:endDate IS NULL OR :endDate = '' OR wt.CREATEDDATE <= :endDate)
                  AND UPPER(wt.STATUS) NOT IN (
                        'INSPECTION_COMPLETE_CONFIRM',
                        'WITHDRAW',
                        'CANCELLED'
                  )
                  AND (
                        ic.ic_number LIKE '%ER%'
                     OR ic.ic_number LIKE '%EP%'
                     OR ic.ic_number LIKE '%EF%'
                  )

            ) stage

            GROUP BY stage.category

            ORDER BY
                CASE stage.category
                    WHEN 'RM' THEN 1
                    WHEN 'Process' THEN 2
                    WHEN 'Final' THEN 3
                END

            """, nativeQuery = true)
    List<Object[]> getInspectionCallStatusBreakdownExcludingDummyPo(
            @Param("excludePo") String excludePo,
            @Param("poiCode") String poiCode,
            @Param("rlyShortName") String rlyShortName,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate);

    /*
     * @Query(value = """
     * 
     * SELECT
     * ic.ic_number AS inspectionCallNumber,
     * 
     * ic.company_name AS vendor,
     * 
     * DATE_FORMAT(
     * ic.created_at,
     * '%d/%m/%Y %H:%i:%s'
     * ) AS callSubmissionDateTime,
     * 
     * CASE
     * WHEN ic.ic_number LIKE '%ER%' THEN 'RM Stage'
     * WHEN ic.ic_number LIKE '%EP%' THEN 'Process Stage'
     * WHEN ic.ic_number LIKE '%EF%' THEN 'Final Stage'
     * ELSE 'Other'
     * END AS stageOfInspection,
     * 
     * CONCAT(
     * COALESCE(ph.rly_short_name, ph.rly_cd, 'N/A'),
     * '/',
     * ic.po_no,
     * '/',
     * COALESCE(ic.po_serial_no, 'N/A')
     * ) AS poSrNo,
     * 
     * DATE_FORMAT(
     * pi.delivery_date,
     * '%d/%m/%Y'
     * ) AS dpDate,
     * 
     * CASE
     * WHEN UPPER(wt.STATUS) IN (
     * 'ENTER_SHIFT_DETAILS_AND_START_INSPECTION',
     * 'PAUSED'
     * )
     * THEN 'Under Inspection'
     * 
     * WHEN UPPER(wt.STATUS) IN (
     * 'CREATED',
     * 'VERIFIED',
     * 'CALL_REGISTERED',
     * 'IE_SCHEDULED',
     * 'INITIATE_INSPECTION',
     * 'VERIFY_PO_DETAILS',
     * 'WITHHELD'
     * )
     * THEN 'Pending'
     * 
     * ELSE 'Pending'
     * END AS status
     * 
     * FROM inspection_calls ic
     * 
     * INNER JOIN (
     * SELECT
     * REQUESTID,
     * MAX(WORKFLOWTRANSITIONID) AS latest_transition_id
     * FROM workflow_transition
     * GROUP BY REQUESTID
     * ) latest
     * ON latest.REQUESTID = ic.ic_number
     * 
     * INNER JOIN workflow_transition wt
     * ON wt.WORKFLOWTRANSITIONID =
     * latest.latest_transition_id
     * 
     * LEFT JOIN po_header ph
     * ON ph.po_no = ic.po_no
     * 
     * LEFT JOIN po_item pi
     * ON pi.po_header_id = ph.id
     * AND pi.item_sr_no = ic.po_serial_no
     * 
     * WHERE
     * 
     * ic.po_no <> 'DummyPo_001'
     * 
     * AND UPPER(wt.STATUS) NOT IN (
     * 'INSPECTION_COMPLETE_CONFIRM',
     * 'WITHDRAW',
     * 'CANCELLED'
     * )
     * 
     * AND (
     * (:stage = 'RM'
     * AND ic.ic_number LIKE '%ER%')
     * OR
     * (:stage = 'Process'
     * AND ic.ic_number LIKE '%EP%')
     * OR
     * (:stage = 'Final'
     * AND ic.ic_number LIKE '%EF%')
     * )
     * 
     * AND (
     * :status = 'ALL'
     * 
     * OR
     * 
     * (
     * :status = 'Under Inspection'
     * AND UPPER(wt.STATUS) IN (
     * 'ENTER_SHIFT_DETAILS_AND_START_INSPECTION',
     * 'PAUSED'
     * )
     * )
     * 
     * OR
     * 
     * (
     * :status = 'Pending'
     * AND UPPER(wt.STATUS) IN (
     * 'CREATED',
     * 'VERIFIED',
     * 'CALL_REGISTERED',
     * 'IE_SCHEDULED',
     * 'INITIATE_INSPECTION',
     * 'VERIFY_PO_DETAILS',
     * 'WITHHELD'
     * )
     * )
     * )
     * 
     * ORDER BY ic.created_at DESC
     * 
     * """, nativeQuery = true)
     * List<Object[]> getInspectionCallStatusDetailsRaw(
     * 
     * @Param("stage") String stage,
     * 
     * @Param("status") String status);
     */
    @Query(value = """

            SELECT
                ic.ic_number AS inspectionCallNumber,

                COALESCE(
                    CASE 
                        WHEN ic.company_name NOT LIKE ':%' AND ic.company_name NOT REGEXP '^[0-9]+$' THEN ic.company_name 
                        ELSE NULL 
                    END,
                    SUBSTRING_INDEX(ph.vendor_details, '~', 1),
                    ic.company_name
                ) AS vendor,

                DATE_FORMAT(
                    ic.created_at,
                    '%d/%m/%Y %H:%i:%s'
                ) AS callSubmissionDateTime,

                CASE
                    WHEN ic.ic_number LIKE '%ER%' THEN 'RM Stage'
                    WHEN ic.ic_number LIKE '%EP%' THEN 'Process Stage'
                    WHEN ic.ic_number LIKE '%EF%' THEN 'Final Stage'
                    ELSE 'Other'
                END AS stageOfInspection,

                CASE 
                    WHEN ph.rly_short_name IS NOT NULL AND ph.rly_short_name <> '' AND ph.rly_short_name <> 'N/A' AND ph.rly_short_name <> ic.po_no 
                        THEN CONCAT(ph.rly_short_name, '/', ic.po_no, '/', COALESCE(ic.po_serial_no, 'N/A'))
                    WHEN ph.rly_cd IS NOT NULL AND ph.rly_cd <> '' AND ph.rly_cd <> 'N/A' AND ph.rly_cd <> ic.po_no 
                        THEN CONCAT(ph.rly_cd, '/', ic.po_no, '/', COALESCE(ic.po_serial_no, 'N/A'))
                    ELSE CONCAT(ic.po_no, '/', COALESCE(ic.po_serial_no, 'N/A'))
                END AS poSrNo,

                DATE_FORMAT(
                    pi.delivery_date,
                    '%d/%m/%Y'
                ) AS dpDate,

                CASE
                    WHEN UPPER(wt.STATUS) IN (
                        'CREATED',
                        'VERIFIED',
                        'RETURNED',
                        'CALL_REGISTERED',
                        'IE_SCHEDULED',
                        'INITIATE_INSPECTION'
                    )
                    THEN 'Pending'

                  WHEN (
                                               ic.ic_number LIKE '%EP%'
                                               AND UPPER(wt.STATUS) IN (
                                                   'PAUSED',
                                                   'PAUSE_INSPECTION_RESUME_NEXT_DAY',
                                                   'ENTER_SHIFT_DETAILS_AND_START_INSPECTION'
                                               
                                               )
                                           )
                                           OR (
                                               ic.ic_number NOT LIKE '%EP%'
                                               AND UPPER(wt.STATUS) IN (
                                                   'VERIFY_PO_DETAILS',
                                                   'PAUSED',
                                                   'PAUSE_INSPECTION_RESUME_NEXT_DAY',
                                                   'ENTER_SHIFT_DETAILS_AND_START_INSPECTION',
                                                   'WITHHELD'
                                               )
                                           )
                                           THEN 'Under Inspection'

                    ELSE 'Pending'
                END AS mainStatus,

                CASE
                    WHEN UPPER(wt.STATUS) = 'CREATED'
                        THEN 'Call Raised'

                    WHEN UPPER(wt.STATUS) = 'VERIFIED'
                        THEN 'Call Registered'

                    WHEN UPPER(wt.STATUS) = 'RETURNED'
                        THEN 'Returned to Vendor'

                    WHEN UPPER(wt.STATUS) = 'CALL_REGISTERED'
                        THEN 'Call Registered'

                    WHEN UPPER(wt.STATUS) = 'IE_SCHEDULED'
                        THEN 'Call Scheduled'

                    WHEN UPPER(wt.STATUS) IN (
                        'INITIATE_INSPECTION',
                        'VERIFY_PO_DETAILS'
                    )
                        THEN 'Inspection Started'

                    WHEN UPPER(wt.STATUS) = 'PAUSED'
                        THEN 'Paused for Next Schedule'

                    WHEN UPPER(wt.STATUS) = 'ENTER_SHIFT_DETAILS_AND_START_INSPECTION'
                        THEN 'Under Inspection'

                    WHEN UPPER(wt.STATUS) = 'WITHHELD'
                        THEN 'Withheld'

                    ELSE wt.STATUS
                END AS subStatus,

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
                ) AS callQty,

                ic.created_at,

                COALESCE(um_ie.FULL_NAME, um_ie.USERNAME, um_poi.FULL_NAME, um_poi.USERNAME, 'Not Assigned') AS ieName,
                COALESCE(um_ie.MOBILENUMBER, um_poi.MOBILENUMBER, '') AS ieContactNo,
                DATE_FORMAT(ic.desired_inspection_date, '%d/%m/%Y') AS desiredInspectionDate

            FROM inspection_calls ic

            INNER JOIN (
                SELECT
                    REQUESTID,
                    MAX(WORKFLOWTRANSITIONID) AS latest_transition_id
                FROM workflow_transition
                GROUP BY REQUESTID
            ) latest
                ON latest.REQUESTID = ic.ic_number

            INNER JOIN workflow_transition wt
                ON wt.WORKFLOWTRANSITIONID =
                   latest.latest_transition_id

            LEFT JOIN (
                SELECT 
                    wt_sub.REQUESTID,
                    COALESCE(wt_sub.assigned_to_user, wt_sub.process_ie_user_id) AS ie_user_id
                FROM workflow_transition wt_sub
                INNER JOIN (
                    SELECT 
                        REQUESTID,
                        MAX(WORKFLOWTRANSITIONID) AS max_wt_id
                    FROM workflow_transition
                    WHERE assigned_to_user IS NOT NULL OR process_ie_user_id IS NOT NULL
                    GROUP BY REQUESTID
                ) wt_max ON wt_sub.WORKFLOWTRANSITIONID = wt_max.max_wt_id
            ) wt_assigned ON wt_assigned.REQUESTID = ic.ic_number
            LEFT JOIN USER_MASTER um_ie ON um_ie.USERID = wt_assigned.ie_user_id
            LEFT JOIN (
                SELECT 
                    cleaned_poi_code,
                    MAX(user_id) AS ie_user_id
                FROM (
                    SELECT 
                        CONVERT(REPLACE(ppim.poi_code, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS cleaned_poi_code,
                        um_sub.USERID AS user_id
                    FROM poi_process_ie_mapping ppim
                    JOIN USER_MASTER um_sub 
                        ON CONVERT(um_sub.EMPLOYEE_CODE USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ppim.employee_code USING utf8mb4) COLLATE utf8mb4_unicode_ci
                    
                    UNION ALL
                    
                    SELECT 
                        CONVERT(REPLACE(ipm.POI_CODE, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS cleaned_poi_code,
                        ipm.IE_USER_ID AS user_id
                    FROM ie_poi_mapping ipm
                ) poi_ies
                WHERE cleaned_poi_code IS NOT NULL AND cleaned_poi_code <> ''
                GROUP BY cleaned_poi_code
            ) poi_ie_map ON poi_ie_map.cleaned_poi_code = CONVERT(REPLACE(ic.place_of_inspection, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN USER_MASTER um_poi ON um_poi.USERID = poi_ie_map.ie_user_id

            LEFT JOIN po_header ph
                ON ph.po_no = ic.po_no

            LEFT JOIN po_item pi
                ON pi.po_header_id = ph.id
               AND pi.item_sr_no = ic.po_serial_no

            WHERE

                ic.po_no <> 'DummyPo_001'

                AND (:poiCode IS NULL OR :poiCode = '' OR ic.place_of_inspection = :poiCode)
                AND (:rlyShortName IS NULL OR :rlyShortName = '' OR ph.rly_short_name = :rlyShortName)
                AND (:startDate IS NULL OR :startDate = '' OR wt.CREATEDDATE >= :startDate)
                AND (:endDate IS NULL OR :endDate = '' OR wt.CREATEDDATE <= :endDate)

                AND UPPER(wt.STATUS) NOT IN (
                    'INSPECTION_COMPLETE_CONFIRM',
                    'WITHDRAW',
                    'CANCELLED'
                )

                AND (
                    :stage = 'ALL' OR :stage IS NULL OR :stage = ''
                    OR (:stage = 'RM' AND ic.ic_number LIKE '%ER%')
                    OR (:stage = 'Process' AND ic.ic_number LIKE '%EP%')
                    OR (:stage = 'Final' AND ic.ic_number LIKE '%EF%')
                )

                AND (
                    :status = 'ALL'

                    OR

                   (
                         :status = 'Under Inspection'
                         AND (
                             (
                                 ic.ic_number LIKE '%EP%'
                                 AND UPPER(wt.STATUS) IN (
                                     'PAUSED',
                                     'PAUSE_INSPECTION_RESUME_NEXT_DAY',
                                     'ENTER_SHIFT_DETAILS_AND_START_INSPECTION'
                                 )
                             )
                             OR
                             (
                                 ic.ic_number NOT LIKE '%EP%'
                                  AND UPPER(wt.STATUS) IN (
                                      'VERIFY_PO_DETAILS',
                                     'PAUSED',
                                     'PAUSE_INSPECTION_RESUME_NEXT_DAY',
                                     'ENTER_SHIFT_DETAILS_AND_START_INSPECTION',
                                     'WITHHELD'
                                 )
                             )
                         )
                     )

                    OR

                    (
                        :status = 'Pending'
                        AND UPPER(wt.STATUS) IN (
                            'CREATED',
                            'VERIFIED',
                            'RETURNED',
                            'CALL_REGISTERED',
                            'IE_SCHEDULED',
                            'INITIATE_INSPECTION'
                        )
                    )
                )

            ORDER BY ic.created_at DESC

            """, nativeQuery = true)
    List<Object[]> getInspectionCallStatusDetailsRaw(
            @Param("stage") String stage,
            @Param("status") String status,
            @Param("poiCode") String poiCode,
            @Param("rlyShortName") String rlyShortName,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate);

    /*
     * @Query(value = """
     * SELECT
     * ic.ic_number AS inspectionCallNumber,
     * ic.company_name AS vendor,
     * DATE_FORMAT(ic.created_at, '%d/%m/%Y %H:%i:%s') AS callSubmissionDateTime,
     * CASE
     * WHEN ic.ic_number LIKE '%ER%' THEN 'RM Stage'
     * WHEN ic.ic_number LIKE '%EP%' THEN 'Process Stage'
     * WHEN ic.ic_number LIKE '%EF%' THEN 'Final Stage'
     * ELSE 'Other'
     * END AS stageOfInspection,
     * CONCAT(COALESCE(ph.rly_short_name, ph.rly_cd, 'N/A'), '/', ic.po_no, '/',
     * COALESCE(ic.po_serial_no, 'N/A')) AS poSrNo,
     * DATE_FORMAT(pi.delivery_date, '%d/%m/%Y') AS dpDate,
     * CASE
     * WHEN t.has_initiate = 1 THEN 'Under Inspection'
     * ELSE 'Pending'
     * END AS status
     * FROM (
     * SELECT
     * requestId,
     * MAX(CASE WHEN UPPER(status) LIKE '%INITIATE%INSPECTION%' THEN 1 ELSE 0 END)
     * AS has_initiate,
     * MAX(CASE WHEN UPPER(status) = 'CREATED' THEN 1 ELSE 0 END) AS has_created,
     * MAX(CASE WHEN UPPER(status) LIKE '%COMPLETE%CONFIRM%' THEN 1 ELSE 0 END) AS
     * is_complete
     * FROM workflow_transition
     * GROUP BY requestId
     * ) t
     * INNER JOIN inspection_calls ic ON t.requestId = ic.ic_number
     * LEFT JOIN po_header ph ON ph.po_no = ic.po_no
     * LEFT JOIN po_item pi ON pi.po_header_id = ph.id AND pi.item_sr_no =
     * ic.po_serial_no
     * WHERE
     * t.is_complete = 0
     * AND ic.po_no <> 'DummyPo_001'
     * AND (
     * (:stage = 'RM' AND ic.ic_number LIKE '%ER%') OR
     * (:stage = 'Process' AND ic.ic_number LIKE '%EP%') OR
     * (:stage = 'Final' AND ic.ic_number LIKE '%EF%')
     * )
     * AND (
     * :status = 'ALL' OR
     * (:status = 'Under Inspection' AND t.has_initiate = 1) OR
     * (:status = 'Pending' AND t.has_initiate = 0 AND t.has_created = 1)
     * )
     * ORDER BY ic.created_at DESC
     * """, nativeQuery = true)
     * List<Object[]> getInspectionCallStatusDetailsRaw(@Param("stage") String
     * stage, @Param("status") String status);
     */
    @Query(value = """
            SELECT DISTINCT
                vm.vendor_name AS vendorName,
                ph.rly_short_name AS railwayShortName,
                ic.po_no AS poNumberOnly,
                ic.po_serial_no AS poSerialNumber,
                ic.ic_number AS callNumber,
                COALESCE(NULLIF(icd.certificate_no, ''),
                    CASE
                        WHEN ic.ic_number LIKE '%ER%' THEN (SELECT riex.ic_number FROM rm_ic_edit riex WHERE icd.certificate_no IS NULL AND riex.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%/', ic.ic_number, '/%') COLLATE utf8mb4_unicode_ci ORDER BY riex.id DESC LIMIT 1)
                        WHEN ic.ic_number LIKE '%EP%' THEN (SELECT piex.ic_number FROM PROCESS_IC_EDIT piex WHERE icd.certificate_no IS NULL AND piex.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%/', ic.ic_number, '/%') COLLATE utf8mb4_unicode_ci ORDER BY piex.id DESC LIMIT 1)
                        WHEN ic.ic_number LIKE '%EF%' THEN (SELECT fiex.ic_number FROM FINAL_IC_EDIT fiex WHERE icd.certificate_no IS NULL AND fiex.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%/', ic.ic_number, '/%') COLLATE utf8mb4_unicode_ci ORDER BY fiex.id DESC LIMIT 1)
                    END,
                    '') AS icNumber,
                ic.type_of_call AS stage,
                DATE_FORMAT(COALESCE(
                    CASE
                        WHEN ic.ic_number LIKE '%ER%' THEN COALESCE((
                            SELECT rie.created_at FROM rm_ic_edit rie WHERE rie.ic_number COLLATE utf8mb4_unicode_ci = COALESCE(icd.certificate_no, ic.ic_number) COLLATE utf8mb4_unicode_ci ORDER BY rie.id DESC LIMIT 1
                        ), (
                            SELECT ried.created_at FROM rm_ic_edit ried WHERE icd.certificate_no IS NULL AND ried.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%/', ic.ic_number, '/%') COLLATE utf8mb4_unicode_ci ORDER BY ried.id DESC LIMIT 1
                        ))
                        WHEN ic.ic_number LIKE '%EP%' THEN COALESCE((
                            SELECT pie.created_at FROM PROCESS_IC_EDIT pie WHERE pie.ic_number COLLATE utf8mb4_unicode_ci = COALESCE(icd.certificate_no, ic.ic_number) COLLATE utf8mb4_unicode_ci ORDER BY pie.id DESC LIMIT 1
                        ), (
                            SELECT pied.created_at FROM PROCESS_IC_EDIT pied WHERE icd.certificate_no IS NULL AND pied.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%/', ic.ic_number, '/%') COLLATE utf8mb4_unicode_ci ORDER BY pied.id DESC LIMIT 1
                        ))
                        WHEN ic.ic_number LIKE '%EF%' THEN COALESCE((
                            SELECT fie.created_at FROM FINAL_IC_EDIT fie WHERE fie.ic_number COLLATE utf8mb4_unicode_ci = COALESCE(icd.certificate_no, ic.ic_number) COLLATE utf8mb4_unicode_ci ORDER BY fie.id DESC LIMIT 1
                        ), (
                            SELECT fied.created_at FROM FINAL_IC_EDIT fied WHERE icd.certificate_no IS NULL AND fied.ic_number COLLATE utf8mb4_unicode_ci LIKE CONCAT('%/', ic.ic_number, '/%') COLLATE utf8mb4_unicode_ci ORDER BY fied.id DESC LIMIT 1
                        ))
                    END,
                    wt.CREATEDDATE
                ), '%Y-%m-%d') AS icIssuedDate,
                ph.item_cat_descr AS itemCatDescr,
                wt.CREATEDDATE AS rawCreatedDate,
                DATE_FORMAT(ic.created_at, '%d/%m/%Y %H:%i:%s') AS callSubmissionDateTime,
                COALESCE(
                    -- Diverted call: no own results; accepted = quantity moved by its diversion request
                    -- (COMPLETE = full source accepted, PARTIAL = diverted share), same as the IC certificate
                    CASE
                        WHEN COALESCE(ic.is_diverted_material, 0) = 1 AND ic.diversion_request_no IS NOT NULL THEN (
                            SELECT NULLIF(COALESCE(NULLIF(SUM(di.diversion_qty), 0), MAX(dr.total_diversion_qty)), 0)
                            FROM erc_material_diversion_request dr
                            LEFT JOIN erc_material_diversion_item di ON di.diversion_request_id = dr.id
                            WHERE dr.request_no COLLATE utf8mb4_unicode_ci = ic.diversion_request_no COLLATE utf8mb4_unicode_ci
                        )
                    END,
                    CASE
                        WHEN ic.ic_number LIKE '%ER%' THEN (
                            SELECT NULLIF(SUM(COALESCE(r.weight_accepted_mt, 0)), 0)
                            FROM rm_heat_final_result r
                            WHERE r.inspection_call_no = ic.ic_number OR r.inspection_call_no = icd.certificate_no
                        )
                        WHEN ic.ic_number LIKE '%EP%' THEN (
                            SELECT NULLIF(SUM(GREATEST(0, COALESCE(p.shearing_manufactured, 0) - COALESCE(p.total_rejected, 0))), 0)
                            FROM process_line_final_result p
                            WHERE p.inspection_call_no = ic.ic_number OR p.inspection_call_no = icd.certificate_no
                        )
                        WHEN ic.ic_number LIKE '%EF%' THEN (
                            SELECT NULLIF(SUM(COALESCE(fcr.qty_now_passed, 0)), 0)
                            FROM final_cumulative_results fcr
                            WHERE fcr.inspection_call_no = ic.ic_number OR fcr.inspection_call_no = icd.certificate_no OR fcr.inspection_call_no LIKE CONCAT('%', ic.ic_number, '%')
                        )
                    END,
                    0
                ) AS callQty,
                COALESCE(
                    (SELECT pi2.uom FROM po_item pi2 WHERE (pi2.po_header_id = ph.id OR pi2.case_no = ph.case_no) ORDER BY (pi2.item_sr_no = SUBSTRING_INDEX(ic.po_serial_no, '/', -1) OR pi2.item_sr_no = ic.po_serial_no) DESC, pi2.id ASC LIMIT 1),
                    ''
                ) AS poUom,
                DATE_FORMAT(ic.desired_inspection_date, '%d/%m/%Y') AS desiredInspectionDate
            FROM workflow_transition wt
            INNER JOIN (
                SELECT requestid, MAX(workflowtransitionid) latest_id
                FROM workflow_transition
                GROUP BY requestid
            ) x ON wt.workflowtransitionid = x.latest_id
            INNER JOIN inspection_calls ic ON wt.REQUESTID = ic.ic_number
            INNER JOIN po_header ph ON (ph.po_no = ic.po_no OR ic.po_no LIKE CONCAT('%', ph.po_no, '%') OR ph.po_no LIKE CONCAT('%', ic.po_no, '%'))
            LEFT JOIN vendor_master vm ON ic.vendor_id = vm.vendor_code
            LEFT JOIN inspection_complete_details icd ON ic.ic_number = icd.call_no
            WHERE wt.STATUS = 'SEND_CALL_TO_IBS'
            AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR ic.place_of_inspection = :vendorPlantCode)
            AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
            AND (:startDate IS NULL OR DATE(wt.CREATEDDATE) >= :startDate)
            AND (:endDate IS NULL OR DATE(wt.CREATEDDATE) <= :endDate)
            AND (:limitCalls = 0 OR ic.ic_number IN (:callNos))
            ORDER BY rawCreatedDate DESC
            """, nativeQuery = true)
    List<Object[]> findDownloadIcAnnexuresReportRaw(
            @org.springframework.data.repository.query.Param("vendorPlantCode") String vendorPlantCode,
            @org.springframework.data.repository.query.Param("zonalRailway") String zonalRailway,
            @org.springframework.data.repository.query.Param("startDate") java.time.LocalDate startDate,
            @org.springframework.data.repository.query.Param("endDate") java.time.LocalDate endDate,
            @org.springframework.data.repository.query.Param("limitCalls") int limitCalls,
            @org.springframework.data.repository.query.Param("callNos") java.util.Collection<String> callNos);

    @Query("""
            SELECT wt
            FROM WorkflowTransition wt
            WHERE wt.workflowTransitionId IN (
                SELECT MAX(wt2.workflowTransitionId)
                FROM WorkflowTransition wt2
                WHERE wt2.transitionId NOT IN (42,44,45)
                  AND wt2.requestId IN (
                      SELECT ic.icNumber
                      FROM InspectionCall ic
                      WHERE ic.placeOfInspection = :poi
                  )
                GROUP BY wt2.requestId
            )
            AND wt.nextRoleName IN :roleNames
            AND wt.jobStatus IN (
                'IN_PROGRESS',
                'VERIFIED',
                'APPROVED',
                'REGISTERED',
                'Created',
                'ASSIGNED',
                'REJECTED',
                'PAUSED'
            )
            """)
    List<WorkflowTransition> findPendingByRolesAndPoi(
            @Param("poi") String poi,
            @Param("roleNames") List<String> roleNames);

    @Query("""
            SELECT wt
            FROM WorkflowTransition wt
            WHERE wt.workflowTransitionId IN (
                SELECT MAX(wt2.workflowTransitionId)
                FROM WorkflowTransition wt2
                WHERE wt2.transitionId NOT IN (42,44,45)
                  AND wt2.requestId IN (
                      SELECT ic.icNumber
                      FROM InspectionCall ic
                      WHERE ic.placeOfInspection = :poi
                  )
                GROUP BY wt2.requestId
            )
            AND wt.nextRoleName = :roleName
            AND wt.jobStatus IN (
                'IN_PROGRESS',
                'VERIFIED',
                'APPROVED',
                'REGISTERED',
                'Created',
                'ASSIGNED',
                'REJECTED',
                'PAUSED'
            )
            """)
    List<WorkflowTransition> findPendingByRoleAndPoi(
            @Param("poi") String poi,
            @Param("roleName") String roleName);

    @Query(value = """
            SELECT COUNT(*)
            FROM workflow_transition wt
            INNER JOIN inspection_calls ic ON ic.ic_number = wt.requestid
            INNER JOIN (
                SELECT requestid,
                       MAX(workflowtransitionid) latest_id
                FROM workflow_transition
                GROUP BY requestid
            ) x
            ON wt.workflowtransitionid = x.latest_id
            WHERE UPPER(wt.status) IN (
                'VERIFY_PO_DETAILS',
                'PAUSED',
                'PAUSE_INSPECTION_RESUME_NEXT_DAY',
                'ENTER_SHIFT_DETAILS_AND_START_INSPECTION',
                'CREATED',
                'VERIFIED',
                'RETURNED',
                'CALL_REGISTERED',
                'IE_SCHEDULED',
                'INITIATE_INSPECTION'
            )
            AND ic.po_no <> 'DummyPo_001'
            """, nativeQuery = true)
    Long getTotalOpenCalls();

    @Query(value = """
            SELECT COUNT(*)
            FROM workflow_transition wt
            INNER JOIN inspection_calls ic ON ic.ic_number = wt.requestid
            INNER JOIN (
                SELECT requestid,
                       MAX(workflowtransitionid) latest_id
                FROM workflow_transition
                GROUP BY requestid
            ) x
            ON wt.workflowtransitionid = x.latest_id
            LEFT JOIN po_header ph ON ic.po_no = ph.po_no
            WHERE UPPER(wt.status) IN (
                'VERIFY_PO_DETAILS',
                'PAUSED',
                'PAUSE_INSPECTION_RESUME_NEXT_DAY',
                'ENTER_SHIFT_DETAILS_AND_START_INSPECTION',
                'CREATED',
                'VERIFIED',
                'RETURNED',
                'CALL_REGISTERED',
                'IE_SCHEDULED',
                'INITIATE_INSPECTION'
            )
            AND ic.po_no <> 'DummyPo_001'
            AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR ic.place_of_inspection = :vendorPlantCode)
            AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
            AND (:startDate IS NULL OR wt.createddate >= :startDate)
            AND (:endDate IS NULL OR wt.createddate <= :endDate)
            AND (ic.ic_number LIKE '%ER%' OR ic.ic_number LIKE '%EP%' OR ic.ic_number LIKE '%EF%')
            """, nativeQuery = true)
    Long getTotalOpenCallsWithFilters(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway);

    @Query(value = """
            SELECT COUNT(*)
            FROM workflow_transition wt
            INNER JOIN inspection_calls ic ON ic.ic_number = wt.requestid
            INNER JOIN (
                SELECT requestid,
                       MAX(workflowtransitionid) latest_id
                FROM workflow_transition
                GROUP BY requestid
            ) x
              ON wt.workflowtransitionid = x.latest_id
            WHERE UPPER(wt.status) IN (
                'VERIFY_PO_DETAILS',
                'PAUSED',
                'PAUSE_INSPECTION_RESUME_NEXT_DAY',
                'ENTER_SHIFT_DETAILS_AND_START_INSPECTION'
            )
            AND ic.po_no <> 'DummyPo_001'
            """, nativeQuery = true)
    Long getTotalUnderInspectionCalls();

    @Query(value = """
            SELECT COUNT(*)
            FROM workflow_transition wt
            INNER JOIN inspection_calls ic ON ic.ic_number = wt.requestid
            INNER JOIN (
                SELECT requestid,
                       MAX(workflowtransitionid) latest_id
                FROM workflow_transition
                GROUP BY requestid
            ) x
              ON wt.workflowtransitionid = x.latest_id
            LEFT JOIN po_header ph ON ic.po_no = ph.po_no
            WHERE UPPER(wt.status) IN (
                'VERIFY_PO_DETAILS',
                'PAUSED',
                'PAUSE_INSPECTION_RESUME_NEXT_DAY',
                'ENTER_SHIFT_DETAILS_AND_START_INSPECTION'
            )
            AND ic.po_no <> 'DummyPo_001'
            AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR ic.place_of_inspection = :vendorPlantCode)
            AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
            AND (:startDate IS NULL OR wt.createddate >= :startDate)
            AND (:endDate IS NULL OR wt.createddate <= :endDate)
            AND (ic.ic_number LIKE '%ER%' OR ic.ic_number LIKE '%EP%' OR ic.ic_number LIKE '%EF%')
            """, nativeQuery = true)
    Long getTotalUnderInspectionCallsWithFilters(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway);

    @Query(value = """
            SELECT COUNT(*)
            FROM workflow_transition wt
            INNER JOIN inspection_calls ic ON ic.ic_number = wt.requestid
            INNER JOIN (
                SELECT requestid,
                       MAX(workflowtransitionid) latest_id
                FROM workflow_transition
                GROUP BY requestid
            ) x
            ON wt.workflowtransitionid = x.latest_id
            WHERE UPPER(wt.status) IN (
                'CREATED',
                'VERIFIED',
                'RETURNED',
                'CALL_REGISTERED',
                'IE_SCHEDULED',
                'INITIATE_INSPECTION'
            )
            AND ic.po_no <> 'DummyPo_001'
            """, nativeQuery = true)
    Long getTotalPendingCalls();

    @Query(value = """
            SELECT COUNT(*)
            FROM workflow_transition wt
            INNER JOIN inspection_calls ic ON ic.ic_number = wt.requestid
            INNER JOIN (
                SELECT requestid,
                       MAX(workflowtransitionid) latest_id
                FROM workflow_transition
                GROUP BY requestid
            ) x
            ON wt.workflowtransitionid = x.latest_id
            LEFT JOIN po_header ph ON ic.po_no = ph.po_no
            WHERE UPPER(wt.status) IN (
                'CREATED',
                'VERIFIED',
                'RETURNED',
                'CALL_REGISTERED',
                'IE_SCHEDULED',
                'INITIATE_INSPECTION'
            )
            AND ic.po_no <> 'DummyPo_001'
            AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR ic.place_of_inspection = :vendorPlantCode)
            AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
            AND (:startDate IS NULL OR wt.createddate >= :startDate)
            AND (:endDate IS NULL OR wt.createddate <= :endDate)
            AND (ic.ic_number LIKE '%ER%' OR ic.ic_number LIKE '%EP%' OR ic.ic_number LIKE '%EF%')
            """, nativeQuery = true)
    Long getTotalPendingCallsWithFilters(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway);

    @Query(value = """
            SELECT
                ic.ic_number AS inspectionCallNumber,
                COALESCE(vm.vendor_name, ic.vendor_id) AS vendor,
                DATE_FORMAT(ic.created_at,'%d/%m/%Y %H:%i:%s') AS callSubmissionDateTime,
                '' AS stageOfInspection,
                CONCAT(ic.po_no,'/',ic.po_serial_no) AS poSrNo,
                (SELECT DATE_FORMAT(COALESCE(dp_pi.extended_delivery_date, dp_pi.delivery_date), '%d/%m/%Y')
                   FROM po_header dp_ph
                   JOIN po_item dp_pi ON dp_pi.po_header_id = dp_ph.id
                  WHERE dp_ph.po_no = ic.po_no
                    AND (dp_pi.item_sr_no = SUBSTRING_INDEX(ic.po_serial_no, '/', -1) OR dp_pi.item_sr_no = ic.po_serial_no)
                  ORDER BY dp_pi.id LIMIT 1) AS dpDate,
                wt.status AS status,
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
                ) AS callQty,
                COALESCE(um_ie.FULL_NAME, um_ie.USERNAME, um_poi.FULL_NAME, um_poi.USERNAME, 'Not Assigned') AS ieName,
                COALESCE(um_ie.MOBILENUMBER, um_poi.MOBILENUMBER, '') AS ieContactNo,
                DATE_FORMAT(ic.desired_inspection_date, '%d/%m/%Y') AS desiredInspectionDate
            FROM inspection_calls ic
            JOIN (
                SELECT t.*
                FROM workflow_transition t
                INNER JOIN (
                    SELECT requestid,
                           MAX(workflowtransitionid) latest_id
                    FROM workflow_transition
                    GROUP BY requestid
                ) x
                ON t.workflowtransitionid = x.latest_id
            ) wt
              ON wt.requestid = ic.ic_number
            LEFT JOIN (
                SELECT 
                    wt_sub.REQUESTID,
                    COALESCE(wt_sub.assigned_to_user, wt_sub.process_ie_user_id) AS ie_user_id
                FROM workflow_transition wt_sub
                INNER JOIN (
                    SELECT 
                        REQUESTID,
                        MAX(WORKFLOWTRANSITIONID) AS max_wt_id
                    FROM workflow_transition
                    WHERE assigned_to_user IS NOT NULL OR process_ie_user_id IS NOT NULL
                    GROUP BY REQUESTID
                ) wt_max ON wt_sub.WORKFLOWTRANSITIONID = wt_max.max_wt_id
            ) wt_assigned ON wt_assigned.REQUESTID = ic.ic_number
            LEFT JOIN USER_MASTER um_ie ON um_ie.USERID = wt_assigned.ie_user_id
            LEFT JOIN (
                SELECT 
                    cleaned_poi_code,
                    MAX(user_id) AS ie_user_id
                FROM (
                    SELECT 
                        CONVERT(REPLACE(ppim.poi_code, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS cleaned_poi_code,
                        um_sub.USERID AS user_id
                    FROM poi_process_ie_mapping ppim
                    JOIN USER_MASTER um_sub 
                        ON CONVERT(um_sub.EMPLOYEE_CODE USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ppim.employee_code USING utf8mb4) COLLATE utf8mb4_unicode_ci
                    
                    UNION ALL
                    
                    SELECT 
                        CONVERT(REPLACE(ipm.POI_CODE, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS cleaned_poi_code,
                        ipm.IE_USER_ID AS user_id
                    FROM ie_poi_mapping ipm
                ) poi_ies
                WHERE cleaned_poi_code IS NOT NULL AND cleaned_poi_code <> ''
                GROUP BY cleaned_poi_code
            ) poi_ie_map ON poi_ie_map.cleaned_poi_code = CONVERT(REPLACE(ic.place_of_inspection, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN USER_MASTER um_poi ON um_poi.USERID = poi_ie_map.ie_user_id
            JOIN po_header ph ON ic.po_no = ph.po_no
            LEFT JOIN vendor_master vm ON ic.vendor_id = vm.vendor_code
            WHERE UPPER(wt.status) IN (
                'VERIFY_PO_DETAILS',
                'PAUSED',
                'PAUSE_INSPECTION_RESUME_NEXT_DAY',
                'ENTER_SHIFT_DETAILS_AND_START_INSPECTION',
                'CREATED',
                'VERIFIED',
                'RETURNED',
                'CALL_REGISTERED',
                'IE_SCHEDULED',
                'INITIATE_INSPECTION'
            )
            AND ic.po_no <> 'DummyPo_001'
            AND (:poiCode IS NULL OR :poiCode = '' OR ic.place_of_inspection = :poiCode)
            AND (:rlyShortName IS NULL OR :rlyShortName = '' OR ph.rly_short_name = :rlyShortName)
            AND (:startDate IS NULL OR wt.CREATEDDATE >= :startDate)
            AND (:endDate IS NULL OR wt.CREATEDDATE <= :endDate)
            ORDER BY ic.created_at DESC
            """, nativeQuery = true)
    List<Object[]> getOpenCalls(@Param("poiCode") String poiCode, @Param("rlyShortName") String rlyShortName,
            @Param("startDate") String startDate, @Param("endDate") String endDate);

    @Query(value = """
            SELECT
                ic.ic_number AS inspectionCallNumber,
                COALESCE(
                    CASE 
                        WHEN ic.company_name NOT LIKE ':%' AND ic.company_name NOT REGEXP '^[0-9]+$' THEN ic.company_name 
                        ELSE NULL 
                    END,
                    SUBSTRING_INDEX(ph.vendor_details, '~', 1),
                    ic.company_name,
                    ic.vendor_id
                ) AS vendor,
                DATE_FORMAT(ic.created_at,'%d/%m/%Y %H:%i:%s') AS callSubmissionDateTime,
                '' AS stageOfInspection,
                CONCAT(ic.po_no,'/',ic.po_serial_no) AS poSrNo,
                (SELECT DATE_FORMAT(COALESCE(dp_pi.extended_delivery_date, dp_pi.delivery_date), '%d/%m/%Y')
                   FROM po_header dp_ph
                   JOIN po_item dp_pi ON dp_pi.po_header_id = dp_ph.id
                  WHERE dp_ph.po_no = ic.po_no
                    AND (dp_pi.item_sr_no = SUBSTRING_INDEX(ic.po_serial_no, '/', -1) OR dp_pi.item_sr_no = ic.po_serial_no)
                  ORDER BY dp_pi.id LIMIT 1) AS dpDate,
                wt.status AS status,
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
                ) AS callQty,
                COALESCE(um_ie.FULL_NAME, um_ie.USERNAME, um_poi.FULL_NAME, um_poi.USERNAME, 'Not Assigned') AS ieName,
                COALESCE(um_ie.MOBILENUMBER, um_poi.MOBILENUMBER, '') AS ieContactNo,
                DATE_FORMAT(ic.desired_inspection_date, '%d/%m/%Y') AS desiredInspectionDate
            FROM inspection_calls ic
            JOIN (
                SELECT t.*
                FROM workflow_transition t
                INNER JOIN (
                    SELECT requestid,
                           MAX(workflowtransitionid) latest_id
                    FROM workflow_transition
                    GROUP BY requestid
                ) x
                ON t.workflowtransitionid = x.latest_id
            ) wt
              ON wt.requestid = ic.ic_number
            LEFT JOIN (
                SELECT 
                    wt_sub.REQUESTID,
                    COALESCE(wt_sub.assigned_to_user, wt_sub.process_ie_user_id) AS ie_user_id
                FROM workflow_transition wt_sub
                INNER JOIN (
                    SELECT 
                        REQUESTID,
                        MAX(WORKFLOWTRANSITIONID) AS max_wt_id
                    FROM workflow_transition
                    WHERE assigned_to_user IS NOT NULL OR process_ie_user_id IS NOT NULL
                    GROUP BY REQUESTID
                ) wt_max ON wt_sub.WORKFLOWTRANSITIONID = wt_max.max_wt_id
            ) wt_assigned ON wt_assigned.REQUESTID = ic.ic_number
            LEFT JOIN USER_MASTER um_ie ON um_ie.USERID = wt_assigned.ie_user_id
            LEFT JOIN (
                SELECT 
                    cleaned_poi_code,
                    MAX(user_id) AS ie_user_id
                FROM (
                    SELECT 
                        CONVERT(REPLACE(ppim.poi_code, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS cleaned_poi_code,
                        um_sub.USERID AS user_id
                    FROM poi_process_ie_mapping ppim
                    JOIN USER_MASTER um_sub 
                        ON CONVERT(um_sub.EMPLOYEE_CODE USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ppim.employee_code USING utf8mb4) COLLATE utf8mb4_unicode_ci
                    
                    UNION ALL
                    
                    SELECT 
                        CONVERT(REPLACE(ipm.POI_CODE, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS cleaned_poi_code,
                        ipm.IE_USER_ID AS user_id
                    FROM ie_poi_mapping ipm
                ) poi_ies
                WHERE cleaned_poi_code IS NOT NULL AND cleaned_poi_code <> ''
                GROUP BY cleaned_poi_code
            ) poi_ie_map ON poi_ie_map.cleaned_poi_code = CONVERT(REPLACE(ic.place_of_inspection, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN USER_MASTER um_poi ON um_poi.USERID = poi_ie_map.ie_user_id
            JOIN po_header ph ON ic.po_no = ph.po_no
            LEFT JOIN vendor_master vm ON ic.vendor_id = vm.vendor_code
            WHERE UPPER(wt.status) IN (
                'VERIFY_PO_DETAILS',
                'PAUSED',
                'PAUSE_INSPECTION_RESUME_NEXT_DAY',
                'ENTER_SHIFT_DETAILS_AND_START_INSPECTION'
            )
            AND ic.po_no <> 'DummyPo_001'
            AND (:poiCode IS NULL OR :poiCode = '' OR ic.place_of_inspection = :poiCode)
            AND (:rlyShortName IS NULL OR :rlyShortName = '' OR ph.rly_short_name = :rlyShortName)
            AND (:startDate IS NULL OR wt.CREATEDDATE >= :startDate)
            AND (:endDate IS NULL OR wt.CREATEDDATE <= :endDate)
            ORDER BY ic.created_at DESC
            """, nativeQuery = true)
    List<Object[]> getUnderInspectionCalls(@Param("poiCode") String poiCode, @Param("rlyShortName") String rlyShortName,
            @Param("startDate") String startDate, @Param("endDate") String endDate);

    @Query(value = """
            SELECT
                ic.ic_number AS inspectionCallNumber,
                COALESCE(
                    CASE 
                        WHEN ic.company_name NOT LIKE ':%' AND ic.company_name NOT REGEXP '^[0-9]+$' THEN ic.company_name 
                        ELSE NULL 
                    END,
                    SUBSTRING_INDEX(ph.vendor_details, '~', 1),
                    ic.company_name,
                    ic.vendor_id
                ) AS vendor,
                DATE_FORMAT(ic.created_at,'%d/%m/%Y %H:%i:%s') AS callSubmissionDateTime,
                '' AS stageOfInspection,
                CONCAT(ic.po_no,'/',ic.po_serial_no) AS poSrNo,
                (SELECT DATE_FORMAT(COALESCE(dp_pi.extended_delivery_date, dp_pi.delivery_date), '%d/%m/%Y')
                   FROM po_header dp_ph
                   JOIN po_item dp_pi ON dp_pi.po_header_id = dp_ph.id
                  WHERE dp_ph.po_no = ic.po_no
                    AND (dp_pi.item_sr_no = SUBSTRING_INDEX(ic.po_serial_no, '/', -1) OR dp_pi.item_sr_no = ic.po_serial_no)
                  ORDER BY dp_pi.id LIMIT 1) AS dpDate,
                wt.status AS status,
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
                ) AS callQty,
                COALESCE(um_ie.FULL_NAME, um_ie.USERNAME, um_poi.FULL_NAME, um_poi.USERNAME, 'Not Assigned') AS ieName,
                COALESCE(um_ie.MOBILENUMBER, um_poi.MOBILENUMBER, '') AS ieContactNo,
                DATE_FORMAT(ic.desired_inspection_date, '%d/%m/%Y') AS desiredInspectionDate
            FROM inspection_calls ic
            JOIN (
                SELECT t.*
                FROM workflow_transition t
                INNER JOIN (
                    SELECT requestid,
                           MAX(workflowtransitionid) latest_id
                    FROM workflow_transition
                    GROUP BY requestid
                ) x
                ON t.workflowtransitionid = x.latest_id
            ) wt
              ON wt.requestid = ic.ic_number
            LEFT JOIN (
                SELECT 
                    wt_sub.REQUESTID,
                    COALESCE(wt_sub.assigned_to_user, wt_sub.process_ie_user_id) AS ie_user_id
                FROM workflow_transition wt_sub
                INNER JOIN (
                    SELECT 
                        REQUESTID,
                        MAX(WORKFLOWTRANSITIONID) AS max_wt_id
                    FROM workflow_transition
                    WHERE assigned_to_user IS NOT NULL OR process_ie_user_id IS NOT NULL
                    GROUP BY REQUESTID
                ) wt_max ON wt_sub.WORKFLOWTRANSITIONID = wt_max.max_wt_id
            ) wt_assigned ON wt_assigned.REQUESTID = ic.ic_number
            LEFT JOIN USER_MASTER um_ie ON um_ie.USERID = wt_assigned.ie_user_id
            LEFT JOIN (
                SELECT 
                    cleaned_poi_code,
                    MAX(user_id) AS ie_user_id
                FROM (
                    SELECT 
                        CONVERT(REPLACE(ppim.poi_code, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS cleaned_poi_code,
                        um_sub.USERID AS user_id
                    FROM poi_process_ie_mapping ppim
                    JOIN USER_MASTER um_sub 
                        ON CONVERT(um_sub.EMPLOYEE_CODE USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ppim.employee_code USING utf8mb4) COLLATE utf8mb4_unicode_ci
                    
                    UNION ALL
                    
                    SELECT 
                        CONVERT(REPLACE(ipm.POI_CODE, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS cleaned_poi_code,
                        ipm.IE_USER_ID AS user_id
                    FROM ie_poi_mapping ipm
                ) poi_ies
                WHERE cleaned_poi_code IS NOT NULL AND cleaned_poi_code <> ''
                GROUP BY cleaned_poi_code
            ) poi_ie_map ON poi_ie_map.cleaned_poi_code = CONVERT(REPLACE(ic.place_of_inspection, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN USER_MASTER um_poi ON um_poi.USERID = poi_ie_map.ie_user_id
            JOIN po_header ph ON ic.po_no = ph.po_no
            WHERE UPPER(wt.status) IN (
                'CREATED',
                'VERIFIED',
                'RETURNED',
                'CALL_REGISTERED',
                'IE_SCHEDULED',
                'INITIATE_INSPECTION'
            )
            AND ic.po_no <> 'DummyPo_001'
            AND (:poiCode IS NULL OR :poiCode = '' OR ic.place_of_inspection = :poiCode)
            AND (:rlyShortName IS NULL OR :rlyShortName = '' OR ph.rly_short_name = :rlyShortName)
            AND (:startDate IS NULL OR wt.CREATEDDATE >= :startDate)
            AND (:endDate IS NULL OR wt.CREATEDDATE <= :endDate)
            ORDER BY ic.created_at DESC
            """, nativeQuery = true)
    List<Object[]> getPendingCalls(@Param("poiCode") String poiCode, @Param("rlyShortName") String rlyShortName,
            @Param("startDate") String startDate, @Param("endDate") String endDate);


    List<WorkflowTransition> findTop2ByRequestIdOrderByWorkflowTransitionIdDesc(String normalizedRequestId);

    List<WorkflowTransition> findByRequestIdIn(java.util.Collection<String> requestIds);

    @Query(value = """
            SELECT t.*
            FROM workflow_transition t
            WHERE t.workflowtransitionid IN (
                SELECT MAX(t2.workflowtransitionid)
                FROM workflow_transition t2
                WHERE (UPPER(t2.status) LIKE '%CANCEL%' OR UPPER(COALESCE(t2.job_status, '')) LIKE '%CANCEL%' OR UPPER(COALESCE(t2.action, '')) LIKE '%CANCEL%')
                GROUP BY t2.requestid
            )
            AND (:vendorCode IS NULL OR :vendorCode = '' 
                 OR REPLACE(t.requestid, ':', '') LIKE CONCAT(:vendorCode, '%')
                 OR t.requestid IN (SELECT ic.ic_number FROM inspection_calls ic WHERE (:plantId IS NULL OR :plantId = '' OR ic.place_of_inspection = :plantId) AND (:vendorCode IS NULL OR :vendorCode = '' OR ic.vendor_id = :vendorCode)))
            ORDER BY t.createddate DESC
            """, nativeQuery = true)
    List<WorkflowTransition> findLatestCancelledTransactions(@Param("plantId") String plantId, @Param("vendorCode") String vendorCode);

    /** IC already generated / signed / sent to IBS for this call? (IC number must not change after that) */
    @org.springframework.data.jpa.repository.Query("SELECT COUNT(w) FROM WorkflowTransition w WHERE w.requestId = :requestId AND UPPER(w.action) IN "
            + "('GENERATE_IC', 'IC_GENERATION', 'DSC_SIGN_IC', 'DSC_SIGN', 'IC_ISSUE', 'ISSUE_IC', 'SEND_CALL_TO_IBS')")
    long countIcIssuedActions(@org.springframework.data.repository.query.Param("requestId") String requestId);

    /** Users the call was assigned to, latest first (first entry = IE handling the call now). */
    @org.springframework.data.jpa.repository.Query("SELECT w.assignedToUser FROM WorkflowTransition w WHERE w.requestId = :requestId "
            + "AND w.assignedToUser IS NOT NULL ORDER BY w.workflowTransitionId DESC")
    java.util.List<Number> findAssignedUsersLatestFirst(@org.springframework.data.repository.query.Param("requestId") String requestId);


    /**
     * Download IC & Annexures (ERC) - light list for paging: same issued-IC rule and filters as
     * findDownloadIcAnnexuresReportRaw, but only cheap columns. Row:
     * [callNo, certificateNo, vendorName, poNo, poSerialNo, stage, itemCatDescr, callCreatedAt, sortDate, icDate]
     */
    @Query(value = """
            SELECT DISTINCT
                ic.ic_number,
                COALESCE(NULLIF(icd.certificate_no, ''), ''),
                COALESCE(vm.vendor_name, ''),
                ic.po_no,
                ic.po_serial_no,
                ic.type_of_call,
                ph.item_cat_descr,
                DATE_FORMAT(ic.created_at, '%Y-%m-%d %H:%i:%s'),
                wt.CREATEDDATE,
                DATE_FORMAT(COALESCE(
                    CASE
                        WHEN ic.ic_number LIKE '%ER%' THEN (SELECT rie.created_at FROM rm_ic_edit rie WHERE rie.ic_number COLLATE utf8mb4_unicode_ci = COALESCE(icd.certificate_no, ic.ic_number) COLLATE utf8mb4_unicode_ci ORDER BY rie.id DESC LIMIT 1)
                        WHEN ic.ic_number LIKE '%EP%' THEN (SELECT pie.created_at FROM PROCESS_IC_EDIT pie WHERE pie.ic_number COLLATE utf8mb4_unicode_ci = COALESCE(icd.certificate_no, ic.ic_number) COLLATE utf8mb4_unicode_ci ORDER BY pie.id DESC LIMIT 1)
                        WHEN ic.ic_number LIKE '%EF%' THEN (SELECT fie.created_at FROM FINAL_IC_EDIT fie WHERE fie.ic_number COLLATE utf8mb4_unicode_ci = COALESCE(icd.certificate_no, ic.ic_number) COLLATE utf8mb4_unicode_ci ORDER BY fie.id DESC LIMIT 1)
                    END,
                    wt.CREATEDDATE
                ), '%Y-%m-%d')
            FROM workflow_transition wt
            INNER JOIN (
                SELECT requestid, MAX(workflowtransitionid) latest_id
                FROM workflow_transition
                GROUP BY requestid
            ) x ON wt.workflowtransitionid = x.latest_id
            INNER JOIN inspection_calls ic ON wt.REQUESTID = ic.ic_number
            -- one PO header per call: exact PO first, then the part before "/", and only if neither matches the old LIKE match
            -- (the OR/LIKE join compared every call with every PO header and made this list slow)
            INNER JOIN po_header ph ON ph.id = COALESCE(
                (SELECT p1.id FROM po_header p1 WHERE p1.po_no = ic.po_no ORDER BY p1.id LIMIT 1),
                (SELECT p2.id FROM po_header p2 WHERE p2.po_no = SUBSTRING_INDEX(ic.po_no, '/', 1) ORDER BY p2.id LIMIT 1),
                (SELECT p3.id FROM po_header p3 WHERE ic.po_no LIKE CONCAT('%', p3.po_no, '%') OR p3.po_no LIKE CONCAT('%', ic.po_no, '%') ORDER BY p3.id LIMIT 1))
            LEFT JOIN vendor_master vm ON ic.vendor_id = vm.vendor_code
            LEFT JOIN inspection_complete_details icd ON ic.ic_number = icd.call_no
            WHERE wt.STATUS = 'SEND_CALL_TO_IBS'
            AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR ic.place_of_inspection = :vendorPlantCode)
            AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
            """, nativeQuery = true)
    List<Object[]> findDownloadIcAnnexuresKeys(
            @org.springframework.data.repository.query.Param("vendorPlantCode") String vendorPlantCode,
            @org.springframework.data.repository.query.Param("zonalRailway") String zonalRailway);
}
