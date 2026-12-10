package com.sarthi.SRailPad.repository;

import com.sarthi.SRailPad.entity.RailWorkflowTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

import java.util.List;

@Repository
public interface RailWorkflowTransactionRepository extends JpaRepository<RailWorkflowTransaction, Integer> {

    List<RailWorkflowTransaction> findByRequestIdOrderByWorkflowTransitionIdDesc(String requestId);
    List<RailWorkflowTransaction> findByRequestIdAndStatus(String requestId, String status);

    boolean existsByRequestId(String requestId);

    @org.springframework.data.jpa.repository.Modifying
    @Query("DELETE FROM RailWorkflowTransaction t WHERE t.requestId = :requestId AND t.moduleId = :moduleId")
    void deleteByRequestIdAndModuleId(@Param("requestId") String requestId, @Param("moduleId") Long moduleId);

    @Query(value = """
            SELECT t.* FROM rail_workflow_transaction t
            JOIN (
                SELECT MAX(wt.workflow_transition_id) AS max_id
                FROM rail_workflow_transaction wt
                GROUP BY wt.request_id, COALESCE(wt.module_id, 0)
            ) latest ON t.workflow_transition_id = latest.max_id
            WHERE t.next_role = :roleName
              AND (:assignedTo IS NULL OR t.assigned_to_user IS NULL OR t.assigned_to_user = :assignedTo)
              AND UPPER(COALESCE(t.action, '')) NOT IN ('COMPLETED', 'FINISH', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS', 'DSC_SIGN_IC')
              AND UPPER(t.status) NOT IN ('COMPLETED', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS')
              AND UPPER(COALESCE(t.job_status, '')) NOT IN ('COMPLETED', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS')
            ORDER BY t.workflow_transition_id DESC
            """, nativeQuery = true)
    List<RailWorkflowTransaction> findLatestByRole(@Param("roleName") String roleName, @Param("assignedTo") Long assignedTo);

    @Query(value = """
            SELECT t.* FROM rail_workflow_transaction t
            JOIN (
                SELECT MAX(wt.workflow_transition_id) AS max_id
                FROM rail_workflow_transaction wt
                WHERE (:workflowId IS NULL OR wt.workflow_id = :workflowId)
                  AND (:moduleId IS NULL OR wt.module_id = :moduleId)
                  AND (:plantId IS NULL OR :plantId = '' OR wt.plant_id = :plantId OR wt.plant_id = CONCAT(':', REPLACE(:plantId, ':', '')) OR wt.plant_id = REPLACE(:plantId, ':', '') OR LOWER(wt.plant_id) = LOWER(:plantId))
                GROUP BY wt.request_id, COALESCE(wt.module_id, 0)
            ) latest ON t.workflow_transition_id = latest.max_id
            WHERE t.next_role = :roleName
              AND (:assignedTo IS NULL OR t.assigned_to_user IS NULL OR t.assigned_to_user = :assignedTo)
              AND UPPER(COALESCE(t.action, '')) NOT IN ('COMPLETED', 'FINISH', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS', 'DSC_SIGN_IC')
              AND UPPER(t.status) NOT IN ('COMPLETED', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS')
              AND UPPER(COALESCE(t.job_status, '')) NOT IN ('COMPLETED', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS')
            ORDER BY t.workflow_transition_id DESC
            """, nativeQuery = true)
    List<RailWorkflowTransaction> findLatestByRoleAndPlantIdAndWorkflowId(@Param("roleName") String roleName,
            @Param("plantId") String plantId, @Param("workflowId") Long workflowId, @Param("moduleId") Long moduleId,
            @Param("assignedTo") Long assignedTo);

    @Query(value = """
            SELECT t.* FROM rail_workflow_transaction t
            JOIN (
                SELECT MAX(wt.workflow_transition_id) AS max_id
                FROM rail_workflow_transaction wt
                WHERE (:plantId IS NULL OR :plantId = '' OR wt.plant_id = :plantId OR wt.plant_id = CONCAT(':', REPLACE(:plantId, ':', '')) OR wt.plant_id = REPLACE(:plantId, ':', '') OR LOWER(wt.plant_id) = LOWER(:plantId))
                GROUP BY wt.request_id, COALESCE(wt.module_id, 0)
            ) latest ON t.workflow_transition_id = latest.max_id
            WHERE t.next_role = :roleName
              AND (:assignedTo IS NULL OR t.assigned_to_user IS NULL OR t.assigned_to_user = :assignedTo)
              AND UPPER(COALESCE(t.action, '')) NOT IN ('COMPLETED', 'FINISH', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS', 'DSC_SIGN_IC')
              AND UPPER(t.status) NOT IN ('COMPLETED', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS')
              AND UPPER(COALESCE(t.job_status, '')) NOT IN ('COMPLETED', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS')
            ORDER BY t.workflow_transition_id DESC
            """, nativeQuery = true)
    List<RailWorkflowTransaction> findLatestByRoleAndPlantId(@Param("roleName") String roleName,
            @Param("plantId") String plantId, @Param("assignedTo") Long assignedTo);

    @Query(value = """
            SELECT t.* FROM rail_workflow_transaction t
            JOIN (
                SELECT MAX(wt.workflow_transition_id) AS max_id
                FROM rail_workflow_transaction wt
                GROUP BY wt.request_id, COALESCE(wt.module_id, 0)
            ) latest ON t.workflow_transition_id = latest.max_id
            WHERE t.next_role = :roleName
              AND (:assignedTo IS NULL OR t.assigned_to_user IS NULL OR t.assigned_to_user = :assignedTo)
              AND UPPER(COALESCE(t.action, '')) NOT IN ('COMPLETED', 'FINISH', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS', 'DSC_SIGN_IC')
              AND UPPER(t.status) NOT IN ('COMPLETED', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS')
              AND UPPER(COALESCE(t.job_status, '')) NOT IN ('COMPLETED', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS')
            ORDER BY t.workflow_transition_id DESC
            """, nativeQuery = true)
    List<RailWorkflowTransaction> findLastPendingRequestsByRole(@Param("roleName") String roleName, @Param("assignedTo") Long assignedTo);

    @Query(value = """
            SELECT t.* FROM rail_workflow_transaction t
            JOIN (
                SELECT MAX(wt.workflow_transition_id) AS max_id
                FROM rail_workflow_transaction wt
                WHERE (:workflowId IS NULL OR wt.workflow_id = :workflowId)
                  AND (:moduleId IS NULL OR wt.module_id = :moduleId)
                  AND (:plantId IS NULL OR :plantId = '' OR wt.plant_id = :plantId OR wt.plant_id = CONCAT(':', REPLACE(:plantId, ':', '')) OR wt.plant_id = REPLACE(:plantId, ':', '') OR LOWER(wt.plant_id) = LOWER(:plantId))
                GROUP BY wt.request_id, COALESCE(wt.module_id, 0)
            ) latest ON t.workflow_transition_id = latest.max_id
            WHERE t.next_role = :roleName
              AND (:assignedTo IS NULL OR t.assigned_to_user IS NULL OR t.assigned_to_user = :assignedTo)
              AND UPPER(COALESCE(t.action, '')) NOT IN ('COMPLETED', 'FINISH', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS', 'DSC_SIGN_IC')
              AND UPPER(t.status) NOT IN ('COMPLETED', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS')
              AND UPPER(COALESCE(t.job_status, '')) NOT IN ('COMPLETED', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS')
            ORDER BY t.workflow_transition_id DESC
            """, nativeQuery = true)
    List<RailWorkflowTransaction> findLastPendingRequestsByRoleAndPlantIdAndWorkflowId(
            @Param("roleName") String roleName, @Param("plantId") String plantId, @Param("workflowId") Long workflowId, @Param("moduleId") Long moduleId,
            @Param("assignedTo") Long assignedTo);

    @Query(value = """
            SELECT t.* FROM rail_workflow_transaction t
            JOIN (
                SELECT MAX(wt.workflow_transition_id) AS max_id
                FROM rail_workflow_transaction wt
                WHERE (:plantId IS NULL OR :plantId = '' OR wt.plant_id = :plantId OR wt.plant_id = CONCAT(':', REPLACE(:plantId, ':', '')) OR wt.plant_id = REPLACE(:plantId, ':', '') OR LOWER(wt.plant_id) = LOWER(:plantId))
                GROUP BY wt.request_id, COALESCE(wt.module_id, 0)
            ) latest ON t.workflow_transition_id = latest.max_id
            WHERE t.next_role = :roleName
              AND (:assignedTo IS NULL OR t.assigned_to_user IS NULL OR t.assigned_to_user = :assignedTo)
              AND UPPER(COALESCE(t.action, '')) NOT IN ('COMPLETED', 'FINISH', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS', 'DSC_SIGN_IC')
              AND UPPER(t.status) NOT IN ('COMPLETED', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS')
              AND UPPER(COALESCE(t.job_status, '')) NOT IN ('COMPLETED', 'CANCEL', 'CANCELLED', 'CLOSED', 'SENT_TO_IBS')
            ORDER BY t.workflow_transition_id DESC
            """, nativeQuery = true)
    List<RailWorkflowTransaction> findLastPendingRequestsByRoleAndPlantId(@Param("roleName") String roleName,
            @Param("plantId") String plantId, @Param("assignedTo") Long assignedTo);

    List<RailWorkflowTransaction> findByRequestIdOrderByCreatedDateAsc(String requestId);

    @Query(value = """
            SELECT t.* FROM rail_workflow_transaction t
            WHERE t.workflow_transition_id IN (
                SELECT MAX(wt.workflow_transition_id)
                FROM rail_workflow_transaction wt
                GROUP BY wt.request_id
            )
            AND (
                t.action IN :pendingActions
                OR UPPER(t.status) = 'PENDING'
                OR UPPER(t.status) = 'RIO_VERIFIED'
                OR UPPER(COALESCE(t.job_status, '')) IN ('RIO_VERIFIED', 'SCHEDULED', 'ASSIGNED', 'IN_PROGRESS', 'INITIATED', 'PAUSED', 'RESUMED')
            )
            AND UPPER(t.status) NOT IN ('CREATED', 'RESUBMITTED')
            AND UPPER(t.status) NOT LIKE '%CANCEL%'
            AND UPPER(COALESCE(t.job_status, '')) NOT LIKE '%CANCEL%'
            AND t.action NOT IN ('DSC_SIGN_IC', 'SIGN_IC')
            """, nativeQuery = true)
    List<RailWorkflowTransaction> findPendingVerifiedCalls(@Param("pendingActions") List<String> pendingActions);

    @Query(value = """
            SELECT wt.request_id, wt.rio 
            FROM rail_workflow_transaction wt
            WHERE wt.workflow_transition_id IN (
                SELECT MIN(wt2.workflow_transition_id)
                FROM rail_workflow_transaction wt2
                WHERE wt2.request_id IN (:requestIds)
                  AND wt2.rio IS NOT NULL AND wt2.rio != ''
                GROUP BY wt2.request_id
            )
            """, nativeQuery = true)
    List<Object[]> findInitialRiosByRequestIds(@Param("requestIds") List<String> requestIds);

    @Query(value = """
            SELECT t.* FROM rail_workflow_transaction t
            JOIN (
                SELECT MAX(wt.workflow_transition_id) AS max_id
                FROM rail_workflow_transaction wt
                WHERE (:workflowId IS NULL OR wt.workflow_id = :workflowId)
                  AND (:moduleId IS NULL OR wt.module_id = :moduleId)
                  AND (:plantId IS NULL OR :plantId = '' OR wt.plant_id = :plantId OR wt.plant_id = CONCAT(':', REPLACE(:plantId, ':', '')) OR wt.plant_id = REPLACE(:plantId, ':', '') OR LOWER(wt.plant_id) = LOWER(:plantId))
                GROUP BY wt.request_id, COALESCE(wt.module_id, 0)
            ) latest ON t.workflow_transition_id = latest.max_id
            WHERE UPPER(t.status) = 'COMPLETED' 
              AND UPPER(t.status) NOT LIKE '%CANCEL%' 
              AND UPPER(COALESCE(t.job_status, '')) NOT LIKE '%CANCEL%' 
              AND UPPER(COALESCE(t.action, '')) NOT LIKE '%CANCEL%'
              AND UPPER(t.status) <> 'BLOCKED'
              AND UPPER(COALESCE(t.job_status, '')) <> 'BLOCKED'
              AND UPPER(COALESCE(t.action, '')) <> 'BLOCKED'
            ORDER BY t.workflow_transition_id DESC
            """, nativeQuery = true)
    List<RailWorkflowTransaction> findCompletedRequestsByPlantIdAndWorkflowIdAndModuleId(
            @Param("plantId") String plantId,
            @Param("workflowId") Long workflowId,
            @Param("moduleId") Long moduleId);

    default List<RailWorkflowTransaction> findCompletedRequests() {
        return findCompletedRequestsByPlantIdAndWorkflowIdAndModuleId(null, null, null);
    }

    default List<RailWorkflowTransaction> findCompletedRequestsByPlantIdAndWorkflowId(String plantId, Long workflowId) {
        return findCompletedRequestsByPlantIdAndWorkflowIdAndModuleId(plantId, workflowId, null);
    }

    default List<RailWorkflowTransaction> findCompletedRequestsByPlantId(String plantId) {
        return findCompletedRequestsByPlantIdAndWorkflowIdAndModuleId(plantId, null, null);
    }

    @Query(value = """
            SELECT t.* FROM rail_workflow_transaction t
            JOIN (
                SELECT MAX(wt.workflow_transition_id) AS max_id
                FROM rail_workflow_transaction wt
                WHERE wt.workflow_id = 2
                GROUP BY wt.request_id, COALESCE(wt.module_id, 0)
            ) latest ON t.workflow_transition_id = latest.max_id
            WHERE t.workflow_id = 2
              AND UPPER(t.status) = 'COMPLETED' 
              AND UPPER(t.status) NOT LIKE '%CANCEL%' 
              AND UPPER(COALESCE(t.job_status, '')) NOT LIKE '%CANCEL%' 
              AND UPPER(COALESCE(t.action, '')) NOT LIKE '%CANCEL%'
              AND UPPER(t.status) <> 'BLOCKED'
              AND UPPER(COALESCE(t.job_status, '')) <> 'BLOCKED'
              AND UPPER(COALESCE(t.action, '')) <> 'BLOCKED'
            ORDER BY t.workflow_transition_id DESC
            """, nativeQuery = true)
    List<RailWorkflowTransaction> findFinalCompletedRequests();

    @Query(value = """
            SELECT t.* FROM rail_workflow_transaction t
            JOIN (
                SELECT MAX(wt.workflow_transition_id) AS max_id
                FROM rail_workflow_transaction wt
                WHERE wt.workflow_id = 2
                GROUP BY wt.request_id, COALESCE(wt.module_id, 0)
            ) latest ON t.workflow_transition_id = latest.max_id
            WHERE t.workflow_id = 2
              AND (UPPER(t.status) LIKE '%SENT_TO_IBS%'
                OR UPPER(t.status) LIKE '%SEND_CALL_TO_IBS%'
                OR UPPER(t.status) LIKE '%CLOSED%'
                OR UPPER(t.status) LIKE '%CANCEL%'
                OR UPPER(t.status) = 'BLOCKED'
                OR UPPER(COALESCE(t.job_status, '')) LIKE '%SENT_TO_IBS%'
                OR UPPER(COALESCE(t.job_status, '')) LIKE '%SEND_CALL_TO_IBS%'
                OR UPPER(COALESCE(t.job_status, '')) LIKE '%CLOSED%'
                OR UPPER(COALESCE(t.job_status, '')) LIKE '%CANCEL%'
                OR UPPER(COALESCE(t.job_status, '')) = 'BLOCKED'
                OR UPPER(COALESCE(t.action, '')) LIKE '%SENT_TO_IBS%'
                OR UPPER(COALESCE(t.action, '')) LIKE '%SEND_CALL_TO_IBS%'
                OR UPPER(COALESCE(t.action, '')) LIKE '%CLOSED%'
                OR UPPER(COALESCE(t.action, '')) LIKE '%CANCEL%'
                OR UPPER(COALESCE(t.action, '')) = 'BLOCKED')
            ORDER BY t.workflow_transition_id DESC
            """, nativeQuery = true)
    List<RailWorkflowTransaction> findFinalClosedRequests();

    @Query(value = """
            SELECT t.* FROM rail_workflow_transaction t
            JOIN (
                SELECT MAX(wt.workflow_transition_id) AS max_id
                FROM rail_workflow_transaction wt
                WHERE wt.workflow_id = 2
                  AND (wt.plant_id = :plantId OR wt.plant_id = CONCAT(':', REPLACE(:plantId, ':', '')) OR wt.plant_id = REPLACE(:plantId, ':', '') OR LOWER(wt.plant_id) = LOWER(:plantId))
                GROUP BY wt.request_id, COALESCE(wt.module_id, 0)
            ) latest ON t.workflow_transition_id = latest.max_id
            WHERE t.workflow_id = 2
              AND (t.plant_id = :plantId OR t.plant_id = CONCAT(':', REPLACE(:plantId, ':', '')) OR t.plant_id = REPLACE(:plantId, ':', '') OR LOWER(t.plant_id) = LOWER(:plantId))
              AND (UPPER(t.status) LIKE '%SENT_TO_IBS%'
                OR UPPER(t.status) LIKE '%SEND_CALL_TO_IBS%'
                OR UPPER(t.status) LIKE '%CLOSED%'
                OR UPPER(t.status) LIKE '%CANCEL%'
                OR UPPER(t.status) = 'BLOCKED'
                OR UPPER(COALESCE(t.job_status, '')) LIKE '%SENT_TO_IBS%'
                OR UPPER(COALESCE(t.job_status, '')) LIKE '%SEND_CALL_TO_IBS%'
                OR UPPER(COALESCE(t.job_status, '')) LIKE '%CLOSED%'
                OR UPPER(COALESCE(t.job_status, '')) LIKE '%CANCEL%'
                OR UPPER(COALESCE(t.job_status, '')) = 'BLOCKED'
                OR UPPER(COALESCE(t.action, '')) LIKE '%SENT_TO_IBS%'
                OR UPPER(COALESCE(t.action, '')) LIKE '%SEND_CALL_TO_IBS%'
                OR UPPER(COALESCE(t.action, '')) LIKE '%CLOSED%'
                OR UPPER(COALESCE(t.action, '')) LIKE '%CANCEL%'
                OR UPPER(COALESCE(t.action, '')) = 'BLOCKED')
            ORDER BY t.workflow_transition_id DESC
            """, nativeQuery = true)
    List<RailWorkflowTransaction> findFinalClosedRequests(@Param("plantId") String plantId);

    @Query(value = """
                SELECT status
                FROM rail_workflow_transaction
                WHERE request_id = :requestId
                  AND module_id = :moduleId
                ORDER BY workflow_transition_id DESC
                LIMIT 1
            """, nativeQuery = true)
    Optional<String> findLatestStatusByRequestIdAndModuleId(
            @Param("requestId") String requestId,
            @Param("moduleId") Long moduleId);

    @Query(value = """
                SELECT status
                FROM rail_workflow_transaction
                WHERE request_id = :requestId
                  AND module_id = :moduleId
                  AND plant_id = :plantId
                ORDER BY workflow_transition_id DESC
                LIMIT 1
            """, nativeQuery = true)
    Optional<String> findLatestStatusByRequestIdAndModuleIdAndPlantId(
            @Param("requestId") String requestId,
            @Param("moduleId") Long moduleId,
            @Param("plantId") String plantId);

    @Query(value = "SELECT poi_code FROM rail_workflow_transaction WHERE request_id = :requestId ORDER BY workflow_transition_id DESC LIMIT 1", nativeQuery = true)
    String findLatestPoiByRequestId(@Param("requestId") String requestId);

    RailWorkflowTransaction findFirstByRequestIdOrderByWorkflowTransitionIdDesc(String requestId);

    @Query(value = "SELECT rio FROM rail_workflow_transaction WHERE request_id = :requestId AND rio IS NOT NULL ORDER BY workflow_transition_id ASC LIMIT 1", nativeQuery = true)
    String findRioByRequestId(@Param("requestId") String requestId);

    @Query(value = "SELECT status FROM rail_workflow_transaction WHERE request_id = :requestId ORDER BY workflow_transition_id DESC LIMIT 1", nativeQuery = true)
    Optional<String> findLatestStatusByRequestId(@Param("requestId") String requestId);

    @Query(value = "SELECT status FROM rail_workflow_transaction WHERE request_id = :requestId AND (UPPER(status) LIKE '%CANCEL%' OR UPPER(COALESCE(job_status, '')) LIKE '%CANCEL%' OR UPPER(COALESCE(action, '')) LIKE '%CANCEL%') ORDER BY workflow_transition_id DESC LIMIT 1", nativeQuery = true)
    Optional<String> findLatestCancelledStatusByRequestId(@Param("requestId") String requestId);

    @Query(value = """
                SELECT
                    COALESCE(SUM(CASE WHEN t.has_initiate = 1 THEN 1 ELSE 0 END), 0) as under_inspection,
                    COALESCE(SUM(CASE WHEN t.has_initiate = 0 THEN 1 ELSE 0 END), 0) as pending
                FROM (
                    SELECT
                        rwt1.request_id,
                        CASE WHEN EXISTS (
                            SELECT 1
                            FROM rail_workflow_transaction rwt2
                            WHERE rwt2.request_id = rwt1.request_id
                              AND rwt2.workflow_id = 2
                              AND (UPPER(rwt2.action) = 'INITIATE_CALL' OR UPPER(rwt2.job_status) = 'INITIATED')
                        ) THEN 1 ELSE 0 END as has_initiate
                    FROM rail_workflow_transaction rwt1
                    WHERE rwt1.workflow_id = 2
                      AND rwt1.workflow_transition_id IN (
                          SELECT MAX(rwt3.workflow_transition_id)
                          FROM rail_workflow_transaction rwt3
                          WHERE rwt3.workflow_id = 2
                          GROUP BY rwt3.request_id
                      )
                      AND NOT EXISTS (
                          SELECT 1
                          FROM rail_workflow_transaction rwt4
                          WHERE rwt4.request_id = rwt1.request_id
                            AND rwt4.workflow_id = 2
                            AND (UPPER(rwt4.status) = 'COMPLETED' OR UPPER(rwt4.job_status) = 'COMPLETED')
                      )
                ) t
            """, nativeQuery = true)
    List<Object[]> getRailPadInspectionCallCounts();

    @Query(value = """
                SELECT
                    COALESCE(SUM(CASE WHEN t.has_initiate = 1 THEN 1 ELSE 0 END), 0) as under_inspection,
                    COALESCE(SUM(CASE WHEN t.has_initiate = 0 THEN 1 ELSE 0 END), 0) as pending
                FROM (
                    SELECT
                        rwt1.request_id,
                        CASE WHEN EXISTS (
                            SELECT 1
                            FROM rail_workflow_transaction rwt2
                            WHERE rwt2.request_id = rwt1.request_id
                              AND (UPPER(rwt2.action) = 'INITIATE_CALL' OR UPPER(rwt2.job_status) = 'INITIATED')
                        ) THEN 1 ELSE 0 END as has_initiate
                    FROM rail_workflow_transaction rwt1
                    LEFT JOIN rail_inspection_call ic ON CONVERT(rwt1.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
                    LEFT JOIN po_header p ON CONVERT(
                        CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END 
                        USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(p.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
                    WHERE rwt1.workflow_transition_id IN (
                          SELECT MAX(rwt3.workflow_transition_id)
                          FROM rail_workflow_transaction rwt3
                          GROUP BY rwt3.request_id
                      )
                      AND NOT EXISTS (
                          SELECT 1
                          FROM rail_workflow_transaction rwt4
                          WHERE rwt4.request_id = rwt1.request_id
                            AND (UPPER(rwt4.status) = 'COMPLETED' OR UPPER(rwt4.job_status) = 'COMPLETED')
                      )
                      AND (:vCode IS NULL OR :vCode = '' OR 
                           CONVERT(ic.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR 
                           CONVERT(ic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
                           CONVERT(ic.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci IN (
                               SELECT CONVERT(rvp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci 
                               FROM rail_vendor_plant rvp 
                               WHERE CONVERT(rvp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vCode USING utf8mb4) COLLATE utf8mb4_unicode_ci 
                                  OR CONVERT(rvp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vCode USING utf8mb4) COLLATE utf8mb4_unicode_ci 
                                  OR CONVERT(rvp.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%')
                           ) OR
                           CONVERT(ic.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci IN (
                               SELECT CONVERT(ppm.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci 
                               FROM railpad_pincode_poi_mapping ppm 
                               WHERE CONVERT(ppm.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vCode USING utf8mb4) COLLATE utf8mb4_unicode_ci 
                                  OR CONVERT(ppm.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%')
                           ) OR
                           CONVERT(ic.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci IN (
                               SELECT CONVERT(ppm.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci 
                               FROM pincode_poi_mapping ppm 
                               WHERE CONVERT(ppm.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vCode USING utf8mb4) COLLATE utf8mb4_unicode_ci 
                                  OR CONVERT(ppm.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%')
                           )
                          )
                      AND (:zCode IS NULL OR :zCode = '' OR 
                           CONVERT(p.rly_short_name USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:zCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR 
                           CONVERT(p.rly_cd USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:zCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
                           (p.id IS NULL AND (:vCode IS NOT NULL AND :vCode <> ''))
                          )
                      AND (:startDate IS NULL OR DATE(ic.created_at) >= :startDate)
                      AND (:endDate IS NULL OR DATE(ic.created_at) <= :endDate)
                ) t
            """, nativeQuery = true)
    List<Object[]> getFilteredRailPadInspectionCallCounts(
            @org.springframework.data.repository.query.Param("vCode") String vCode,
            @org.springframework.data.repository.query.Param("zCode") String zCode,
            @org.springframework.data.repository.query.Param("startDate") java.time.LocalDate startDate,
            @org.springframework.data.repository.query.Param("endDate") java.time.LocalDate endDate
    );

    @Query(value = """
                SELECT DISTINCT
                    ic.call_no AS inspectionCallNumber,
                    COALESCE(
                        vm.vendor_name,
                        vm_ph.vendor_name,
                        rvp_p.company_name,
                        rvp_v.company_name,
                        CASE 
                            WHEN SUBSTRING_INDEX(ph.vendor_details, '~', 1) IS NOT NULL AND TRIM(SUBSTRING_INDEX(ph.vendor_details, '~', 1)) != '' AND SUBSTRING_INDEX(ph.vendor_details, '~', 1) NOT REGEXP '^[0-9]+$'
                            THEN TRIM(SUBSTRING_INDEX(ph.vendor_details, '~', 1))
                            ELSE NULL 
                        END,
                        CASE 
                            WHEN ph.firm_details IS NOT NULL AND TRIM(ph.firm_details) != '' AND ph.firm_details NOT REGEXP '^[0-9]+$'
                            THEN TRIM(ph.firm_details)
                            ELSE NULL 
                        END,
                        ic.vendor_code,
                        ''
                    ) AS vendor,
                    DATE_FORMAT(ic.created_at, '%d/%m/%Y %H:%i:%s') AS callSubmissionDateTime,
                    'Railpad' AS stageOfInspection,
                    CONCAT(COALESCE(ph.rly_cd, 'N/A'), ' / ', ic.po_no) AS poSrNo,
                    DATE_FORMAT(pi.delivery_date, '%d/%m/%Y') AS dpDate,
                    CASE
                        WHEN t.has_initiate = 1 THEN 'Under Inspection'
                        ELSE 'Pending'
                    END AS status,
                    CASE
                        WHEN (t.request_id LIKE 'RPF%' OR ic.call_no LIKE 'RPF%') AND UPPER(COALESCE(ic.rail_pad_type, '')) LIKE '%NCRGRSP%' 
                            THEN CONCAT(COALESCE(ic.no_of_sets, 0), ' Set')
                        ELSE CONCAT(COALESCE(ic.total_qty, 0), ' Nos')
                    END AS callQty,
                    '' AS subStatus,
                    ic.rail_pad_type AS railpadType,
                    ic.created_at AS rawCreatedAt
                FROM (
                    SELECT
                        rwt1.request_id,
                        CASE WHEN EXISTS (
                            SELECT 1
                            FROM rail_workflow_transaction rwt2
                            WHERE rwt2.request_id = rwt1.request_id
                              AND rwt2.workflow_id = 2
                              AND (UPPER(rwt2.action) = 'INITIATE_CALL' OR UPPER(rwt2.job_status) = 'INITIATED')
                        ) THEN 1 ELSE 0 END as has_initiate
                    FROM rail_workflow_transaction rwt1
                    WHERE rwt1.workflow_id = 2
                      AND rwt1.workflow_transition_id IN (
                          SELECT MAX(rwt3.workflow_transition_id)
                          FROM rail_workflow_transaction rwt3
                          WHERE rwt3.workflow_id = 2
                          GROUP BY rwt3.request_id
                      )
                      AND NOT EXISTS (
                          SELECT 1
                          FROM rail_workflow_transaction rwt4
                          WHERE rwt4.request_id = rwt1.request_id
                            AND rwt4.workflow_id = 2
                            AND (UPPER(rwt4.status) = 'COMPLETED' OR UPPER(rwt4.job_status) = 'COMPLETED')
                      )
                ) t
                INNER JOIN rail_inspection_call ic ON t.request_id COLLATE utf8mb4_unicode_ci = ic.call_no COLLATE utf8mb4_unicode_ci
                LEFT JOIN po_header ph ON ph.po_no COLLATE utf8mb4_unicode_ci = SUBSTRING_INDEX(ic.po_no, '/', 1) COLLATE utf8mb4_unicode_ci
                LEFT JOIN (
                    SELECT vendor_code, MAX(vendor_name) AS vendor_name
                    FROM vendor_master
                    WHERE vendor_name IS NOT NULL AND TRIM(vendor_name) != '' AND vendor_name NOT REGEXP '^[0-9]+$'
                    GROUP BY vendor_code
                ) vm ON (
                    vm.vendor_code COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                    OR vm.vendor_code COLLATE utf8mb4_unicode_ci = REPLACE(ic.vendor_code, ':', '') COLLATE utf8mb4_unicode_ci
                    OR CONCAT(':', vm.vendor_code) COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                )
                LEFT JOIN (
                    SELECT vendor_code, MAX(vendor_name) AS vendor_name
                    FROM vendor_master
                    WHERE vendor_name IS NOT NULL AND TRIM(vendor_name) != '' AND vendor_name NOT REGEXP '^[0-9]+$'
                    GROUP BY vendor_code
                ) vm_ph ON (
                    ph.vendor_code IS NOT NULL
                    AND vm_ph.vendor_code COLLATE utf8mb4_unicode_ci = ph.vendor_code COLLATE utf8mb4_unicode_ci
                )
                LEFT JOIN (
                    SELECT vendor_code, MAX(company_name) AS company_name
                    FROM rail_vendor_plant
                    WHERE company_name IS NOT NULL AND company_name != '' AND company_name NOT REGEXP '^[0-9]+$'
                    GROUP BY vendor_code
                ) rvp_v ON (
                    rvp_v.vendor_code COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                    OR rvp_v.vendor_code COLLATE utf8mb4_unicode_ci = REPLACE(ic.vendor_code, ':', '') COLLATE utf8mb4_unicode_ci
                    OR CONCAT(':', rvp_v.vendor_code) COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                )
                LEFT JOIN (
                    SELECT plant_id, MAX(company_name) AS company_name
                    FROM rail_vendor_plant
                    WHERE company_name IS NOT NULL AND company_name != '' AND company_name NOT REGEXP '^[0-9]+$'
                    GROUP BY plant_id
                ) rvp_p ON (
                    rvp_p.plant_id COLLATE utf8mb4_unicode_ci = ic.plant_id COLLATE utf8mb4_unicode_ci
                    OR rvp_p.plant_id COLLATE utf8mb4_unicode_ci = REPLACE(ic.plant_id, ':', '') COLLATE utf8mb4_unicode_ci
                    OR CONCAT(':', rvp_p.plant_id) COLLATE utf8mb4_unicode_ci = ic.plant_id COLLATE utf8mb4_unicode_ci
                )
                LEFT JOIN (
                    SELECT po_header_id, item_sr_no, MAX(delivery_date) AS delivery_date
                    FROM po_item
                    GROUP BY po_header_id, item_sr_no
                ) pi ON pi.po_header_id = ph.id AND (
                    pi.item_sr_no COLLATE utf8mb4_unicode_ci = (CASE WHEN ic.po_no LIKE '%/%' THEN TRIM(SUBSTRING_INDEX(ic.po_no, '/', -1)) ELSE TRIM(COALESCE(ic.po_sr, '')) END) COLLATE utf8mb4_unicode_ci
                    OR (
                        (CASE WHEN ic.po_no LIKE '%/%' THEN TRIM(SUBSTRING_INDEX(ic.po_no, '/', -1)) ELSE TRIM(COALESCE(ic.po_sr, '')) END) REGEXP '^[0-9]+$'
                        AND pi.item_sr_no REGEXP '^[0-9]+$'
                        AND CAST(pi.item_sr_no AS UNSIGNED) = CAST((CASE WHEN ic.po_no LIKE '%/%' THEN TRIM(SUBSTRING_INDEX(ic.po_no, '/', -1)) ELSE TRIM(COALESCE(ic.po_sr, '')) END) AS UNSIGNED)
                    )
                )
                WHERE
                    (:status = 'ALL' OR
                     (:status = 'Under Inspection' AND t.has_initiate = 1) OR
                     (:status = 'Pending' AND t.has_initiate = 0))
                ORDER BY rawCreatedAt DESC
            """, nativeQuery = true)
    List<Object[]> getRailPadInspectionCallStatusDetailsRaw(@Param("status") String status);

    @Query(value = """
                SELECT
                    stage,
                    SUM(CASE WHEN action IN ('CREATED', 'CREATE', 'VERIFY', 'MAIN_IE_SCHEDULE_CALL', 'INITIATE_CALL') THEN 1 ELSE 0 END) AS pending_calls,
                    SUM(CASE WHEN action IN ('PO_VERIFICATION', 'PAUSE', 'RESUME') THEN 1 ELSE 0 END) AS under_inspection_calls,
                    SUM(CASE WHEN (UPPER(COALESCE(status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(action, '')) = 'SEND_CALL_TO_IBS' OR action IN ('FINISH', 'COMPLETED', 'IC_GENERATION', 'GENERATE_IC', 'DSC_SIGN_IC')) THEN 1 ELSE 0 END) AS completed_calls,
                    SUM(CASE WHEN (UPPER(COALESCE(status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(action, '')) = 'SEND_CALL_TO_IBS') THEN 1 ELSE 0 END) AS ic_issued_calls
                FROM (
                    SELECT
                        rwt.request_id,
                        rwt.action,
                        rwt.status,
                        rwt.vendor_code,
                        rwt.plant_id,
                        rwt.poi_code,
                        rwt.created_date,
                        CASE
                            WHEN rwt.request_id LIKE 'RPP%' THEN 'Process'
                            WHEN rwt.request_id LIKE 'RPF%' THEN 'Final'
                            ELSE 'Other'
                        END AS stage
                    FROM rail_workflow_transaction rwt
                    INNER JOIN (
                        SELECT request_id, MAX(workflow_transition_id) AS max_id
                        FROM rail_workflow_transaction
                        WHERE workflow_id = 2
                        GROUP BY request_id
                    ) latest ON rwt.request_id = latest.request_id AND rwt.workflow_transition_id = latest.max_id
                    INNER JOIN rail_inspection_call ic ON rwt.request_id COLLATE utf8mb4_unicode_ci = ic.call_no COLLATE utf8mb4_unicode_ci
                    LEFT JOIN po_header ph ON ph.po_no COLLATE utf8mb4_unicode_ci = SUBSTRING_INDEX(ic.po_no, '/', 1) COLLATE utf8mb4_unicode_ci
                    WHERE (rwt.request_id LIKE 'RPP%' OR rwt.request_id LIKE 'RPF%')
                    AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR
                           rwt.plant_id = :vendorPlantCode OR
                           CONCAT(':', rwt.plant_id) = :vendorPlantCode OR
                           rwt.plant_id = REPLACE(:vendorPlantCode, ':', '') OR
                           rwt.vendor_code = :vendorPlantCode OR
                           CONCAT(':', rwt.vendor_code) = :vendorPlantCode OR
                           rwt.vendor_code = SUBSTRING_INDEX(:vendorPlantCode, '/', 1) OR
                           CONCAT(':', rwt.vendor_code) = SUBSTRING_INDEX(:vendorPlantCode, '/', 1) OR
                           rwt.vendor_code = REPLACE(SUBSTRING_INDEX(:vendorPlantCode, '/', 1), ':', '') OR
                           rwt.poi_code = :vendorPlantCode
                    )
                    AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
                    AND (:startDate IS NULL OR :endDate IS NULL OR ic.created_at BETWEEN :startDate AND :endDate)
                ) t
                GROUP BY stage
            """, nativeQuery = true)
    List<Object[]> getRailPadStagewiseCallCountsRaw(
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);

    @Query(value = """
                SELECT DISTINCT
                    ic.call_no AS inspectionCallNumber,
                    COALESCE(
                        vm.vendor_name,
                        vm_ph.vendor_name,
                        rvp_p.company_name,
                        rvp_v.company_name,
                        CASE 
                            WHEN SUBSTRING_INDEX(ph.vendor_details, '~', 1) IS NOT NULL AND TRIM(SUBSTRING_INDEX(ph.vendor_details, '~', 1)) != '' AND SUBSTRING_INDEX(ph.vendor_details, '~', 1) NOT REGEXP '^[0-9]+$'
                            THEN TRIM(SUBSTRING_INDEX(ph.vendor_details, '~', 1))
                            ELSE NULL 
                        END,
                        CASE 
                            WHEN ph.firm_details IS NOT NULL AND TRIM(ph.firm_details) != '' AND ph.firm_details NOT REGEXP '^[0-9]+$'
                            THEN TRIM(ph.firm_details)
                            ELSE NULL 
                        END,
                        ic.vendor_code,
                        ''
                    ) AS vendor,
                    DATE_FORMAT(ic.created_at, '%d/%m/%Y %H:%i:%s') AS callSubmissionDateTime,
                    CASE
                        WHEN t.request_id LIKE 'RPP%' THEN 'Process'
                        WHEN t.request_id LIKE 'RPF%' THEN 'Final Product'
                        ELSE 'Railpad'
                    END AS stageOfInspection,
                    CASE
                        WHEN ph.rly_short_name IS NOT NULL AND ph.rly_short_name <> '' AND ph.rly_short_name <> 'N/A'
                            THEN CONCAT(
                                ph.rly_short_name,
                                '/',
                                SUBSTRING_INDEX(ic.po_no, '/', 1),
                                '/',
                                CASE
                                    WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', -1)
                                    WHEN ic.po_sr IS NOT NULL AND ic.po_sr <> '' THEN ic.po_sr
                                    WHEN pi.item_sr_no IS NOT NULL AND pi.item_sr_no <> '' THEN pi.item_sr_no
                                    ELSE 'N/A'
                                END
                            )
                        WHEN ph.rly_cd IS NOT NULL AND ph.rly_cd <> '' AND ph.rly_cd <> 'N/A'
                            THEN CONCAT(
                                ph.rly_cd,
                                '/',
                                SUBSTRING_INDEX(ic.po_no, '/', 1),
                                '/',
                                CASE
                                    WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', -1)
                                    WHEN ic.po_sr IS NOT NULL AND ic.po_sr <> '' THEN ic.po_sr
                                    WHEN pi.item_sr_no IS NOT NULL AND pi.item_sr_no <> '' THEN pi.item_sr_no
                                    ELSE 'N/A'
                                END
                            )
                        ELSE CONCAT(
                            SUBSTRING_INDEX(ic.po_no, '/', 1),
                            '/',
                            CASE
                                WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', -1)
                                WHEN ic.po_sr IS NOT NULL AND ic.po_sr <> '' THEN ic.po_sr
                                WHEN pi.item_sr_no IS NOT NULL AND pi.item_sr_no <> '' THEN pi.item_sr_no
                                ELSE 'N/A'
                            END
                        )
                    END AS poSrNo,
                    DATE_FORMAT(pi.delivery_date, '%d/%m/%Y') AS dpDate,
                    CASE
                        WHEN t.action IN ('PO_VERIFICATION', 'PAUSE', 'RESUME') THEN 'Under Inspection'
                        WHEN t.action IN ('FINISH', 'COMPLETED', 'IC_ISSUE', 'IC_GENERATION') THEN 'Completed'
                        ELSE 'Pending'
                    END AS status,
                    CASE
                        WHEN (t.request_id LIKE 'RPF%' OR ic.call_no LIKE 'RPF%') AND UPPER(COALESCE(ic.rail_pad_type, '')) LIKE '%NCRGRSP%' 
                            THEN CONCAT(COALESCE(ic.no_of_sets, 0), ' Set')
                        ELSE CONCAT(COALESCE(ic.total_qty, 0), ' Nos')
                    END AS callQty,
                    t.action AS subStatus,
                    ic.rail_pad_type AS railpadType,
                    ic.created_at AS rawCreatedAt,
                    COALESCE(um_ie.FULL_NAME, um_ie.USERNAME, 'Not Assigned') AS ieName,
                    COALESCE(um_ie.MOBILENUMBER, '') AS ieContactNo,
                    DATE_FORMAT(ic.inspection_date, '%d/%m/%Y') AS desiredInspectionDate
                FROM (
                    SELECT
                        rwt1.request_id,
                        rwt1.action,
                        rwt1.plant_id,
                        rwt1.vendor_code,
                        rwt1.poi_code
                    FROM rail_workflow_transaction rwt1
                    INNER JOIN (
                        SELECT request_id, MAX(workflow_transition_id) AS max_id
                        FROM rail_workflow_transaction
                        WHERE workflow_id = 2
                        GROUP BY request_id
                    ) latest ON rwt1.request_id = latest.request_id AND rwt1.workflow_transition_id = latest.max_id
                    WHERE (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR
                           rwt1.plant_id = :vendorPlantCode OR
                           CONCAT(':', rwt1.plant_id) = :vendorPlantCode OR
                           rwt1.plant_id = REPLACE(:vendorPlantCode, ':', '') OR
                           rwt1.vendor_code = :vendorPlantCode OR
                           CONCAT(':', rwt1.vendor_code) = :vendorPlantCode OR
                           rwt1.vendor_code = SUBSTRING_INDEX(:vendorPlantCode, '/', 1) OR
                           CONCAT(':', rwt1.vendor_code) = SUBSTRING_INDEX(:vendorPlantCode, '/', 1) OR
                           rwt1.vendor_code = REPLACE(SUBSTRING_INDEX(:vendorPlantCode, '/', 1), ':', '') OR
                           rwt1.poi_code = :vendorPlantCode
                    )
                ) t
                INNER JOIN rail_inspection_call ic ON t.request_id COLLATE utf8mb4_unicode_ci = ic.call_no COLLATE utf8mb4_unicode_ci
                LEFT JOIN (
                    SELECT 
                        rwt_sub.request_id,
                        rwt_sub.assigned_to_user AS ie_user_id
                    FROM rail_workflow_transaction rwt_sub
                    INNER JOIN (
                        SELECT 
                            request_id,
                            MAX(workflow_transition_id) AS max_rwt_id
                        FROM rail_workflow_transaction
                        WHERE assigned_to_user IS NOT NULL
                        GROUP BY request_id
                    ) rwt_max ON rwt_sub.workflow_transition_id = rwt_max.max_rwt_id
                ) rwt_assigned ON rwt_assigned.request_id COLLATE utf8mb4_unicode_ci = ic.call_no COLLATE utf8mb4_unicode_ci
                LEFT JOIN USER_MASTER um_ie ON um_ie.USERID = rwt_assigned.ie_user_id
                LEFT JOIN po_header ph ON ph.po_no COLLATE utf8mb4_unicode_ci = SUBSTRING_INDEX(ic.po_no, '/', 1) COLLATE utf8mb4_unicode_ci
                LEFT JOIN (
                    SELECT vendor_code, MAX(vendor_name) AS vendor_name
                    FROM vendor_master
                    WHERE vendor_name IS NOT NULL AND TRIM(vendor_name) != '' AND vendor_name NOT REGEXP '^[0-9]+$'
                    GROUP BY vendor_code
                ) vm ON (
                    vm.vendor_code COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                    OR vm.vendor_code COLLATE utf8mb4_unicode_ci = REPLACE(ic.vendor_code, ':', '') COLLATE utf8mb4_unicode_ci
                    OR CONCAT(':', vm.vendor_code) COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                )
                LEFT JOIN (
                    SELECT vendor_code, MAX(vendor_name) AS vendor_name
                    FROM vendor_master
                    WHERE vendor_name IS NOT NULL AND TRIM(vendor_name) != '' AND vendor_name NOT REGEXP '^[0-9]+$'
                    GROUP BY vendor_code
                ) vm_ph ON (
                    ph.vendor_code IS NOT NULL
                    AND vm_ph.vendor_code COLLATE utf8mb4_unicode_ci = ph.vendor_code COLLATE utf8mb4_unicode_ci
                )
                LEFT JOIN (
                    SELECT vendor_code, MAX(company_name) AS company_name
                    FROM rail_vendor_plant
                    WHERE company_name IS NOT NULL AND company_name != '' AND company_name NOT REGEXP '^[0-9]+$'
                    GROUP BY vendor_code
                ) rvp_v ON (
                    rvp_v.vendor_code COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                    OR rvp_v.vendor_code COLLATE utf8mb4_unicode_ci = REPLACE(ic.vendor_code, ':', '') COLLATE utf8mb4_unicode_ci
                    OR CONCAT(':', rvp_v.vendor_code) COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                )
                LEFT JOIN (
                    SELECT plant_id, MAX(company_name) AS company_name
                    FROM rail_vendor_plant
                    WHERE company_name IS NOT NULL AND company_name != '' AND company_name NOT REGEXP '^[0-9]+$'
                    GROUP BY plant_id
                ) rvp_p ON (
                    rvp_p.plant_id COLLATE utf8mb4_unicode_ci = ic.plant_id COLLATE utf8mb4_unicode_ci
                    OR rvp_p.plant_id COLLATE utf8mb4_unicode_ci = REPLACE(ic.plant_id, ':', '') COLLATE utf8mb4_unicode_ci
                    OR CONCAT(':', rvp_p.plant_id) COLLATE utf8mb4_unicode_ci = ic.plant_id COLLATE utf8mb4_unicode_ci
                )
                LEFT JOIN (
                    SELECT po_header_id, item_sr_no, MAX(delivery_date) AS delivery_date
                    FROM po_item
                    GROUP BY po_header_id, item_sr_no
                ) pi ON pi.po_header_id = ph.id AND (
                    pi.item_sr_no COLLATE utf8mb4_unicode_ci = (CASE WHEN ic.po_no LIKE '%/%' THEN TRIM(SUBSTRING_INDEX(ic.po_no, '/', -1)) ELSE TRIM(COALESCE(ic.po_sr, '')) END) COLLATE utf8mb4_unicode_ci
                    OR (
                        (CASE WHEN ic.po_no LIKE '%/%' THEN TRIM(SUBSTRING_INDEX(ic.po_no, '/', -1)) ELSE TRIM(COALESCE(ic.po_sr, '')) END) REGEXP '^[0-9]+$'
                        AND pi.item_sr_no REGEXP '^[0-9]+$'
                        AND CAST(pi.item_sr_no AS UNSIGNED) = CAST((CASE WHEN ic.po_no LIKE '%/%' THEN TRIM(SUBSTRING_INDEX(ic.po_no, '/', -1)) ELSE TRIM(COALESCE(ic.po_sr, '')) END) AS UNSIGNED)
                    )
                )
                WHERE (:stage = 'ALL' OR
                       (:stage = 'Process' AND t.request_id LIKE 'RPP%') OR
                       (:stage = 'Final' AND t.request_id LIKE 'RPF%') OR
                       (:stage = 'RM' AND t.request_id LIKE 'RPRM%'))
                  AND (:status = 'ALL' OR
                       (:status = 'Open' AND t.action IN ('CREATED', 'CREATE', 'VERIFY', 'MAIN_IE_SCHEDULE_CALL', 'INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'RESUME')) OR
                       (:status = 'Under Inspection' AND t.action IN ('PO_VERIFICATION', 'PAUSE', 'RESUME')) OR
                       (:status = 'Pending' AND t.action IN ('CREATED', 'CREATE', 'VERIFY', 'MAIN_IE_SCHEDULE_CALL', 'INITIATE_CALL')) OR
                       (:status = 'IC Issued' AND t.action IN ('FINISH', 'COMPLETED', 'IC_ISSUE', 'IC_GENERATION')))
                  AND (:zonalRailway IS NULL OR :zonalRailway = '' OR :zonalRailway = 'all' OR ph.rly_short_name = :zonalRailway OR ph.rly_cd = :zonalRailway)
                  AND (:startDate IS NULL OR :endDate IS NULL OR ic.created_at BETWEEN :startDate AND :endDate)
                ORDER BY rawCreatedAt DESC
            """, nativeQuery = true)
    List<Object[]> getRailPadInspectionCallStatusDetailsFiltered(
            @Param("stage") String stage,
            @Param("status") String status,
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);

    @Query(value = """
        SELECT 
            COALESCE(SUM(pir.total_accepted_qty), 0) AS process_accepted_nos,
            COALESCE(SUM(pir.total_rejected_qty), 0) AS process_rejected_nos,
            COALESCE(SUM(COALESCE(pir.total_manufactured_qty,
                     COALESCE(pir.total_accepted_qty, 0) + COALESCE(pir.total_rejected_qty, 0))), 0) AS process_manufactured_nos
        FROM rail_process_inspection_result pir
        JOIN rail_inspection_call ic ON pir.inspection_call_id = ic.id
        INNER JOIN (
            SELECT rwt.request_id, rwt.status, rwt.action
            FROM rail_workflow_transaction rwt
            INNER JOIN (
                SELECT request_id, MAX(workflow_transition_id) AS max_id
                FROM rail_workflow_transaction
                WHERE workflow_id = 2
                GROUP BY request_id
            ) latest ON rwt.request_id = latest.request_id AND rwt.workflow_transition_id = latest.max_id
        ) wf ON ic.call_no COLLATE utf8mb4_unicode_ci = wf.request_id COLLATE utf8mb4_unicode_ci
        LEFT JOIN po_header ph ON ph.po_no COLLATE utf8mb4_unicode_ci = SUBSTRING_INDEX(ic.po_no, '/', 1) COLLATE utf8mb4_unicode_ci
        WHERE (
            UPPER(COALESCE(wf.status, '')) = 'SEND_CALL_TO_IBS'
            OR UPPER(COALESCE(wf.action, '')) = 'SEND_CALL_TO_IBS'
        )
        AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR 
               ic.vendor_code = :vendorPlantCode OR 
               ic.vendor_code = SUBSTRING_INDEX(:vendorPlantCode, '/', 1) OR 
               ic.vendor_code = REPLACE(SUBSTRING_INDEX(:vendorPlantCode, '/', 1), ':', '')
        )
        AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
        AND (:startDate IS NULL OR :endDate IS NULL OR ic.created_at BETWEEN :startDate AND :endDate)
    """, nativeQuery = true)
    List<Object[]> getRailPadProcessInspectionSummary(
        @Param("vendorPlantCode") String vendorPlantCode,
        @Param("zonalRailway") String zonalRailway,
        @Param("startDate") java.time.LocalDateTime startDate,
        @Param("endDate") java.time.LocalDateTime endDate
    );

    @Query(value = """
        SELECT 
            COALESCE(SUM(CASE 
                WHEN (flr.railpad_type IS NULL OR UPPER(flr.railpad_type) NOT LIKE '%NCRGRSP%') 
                     AND (ic.rail_pad_type IS NULL OR UPPER(ic.rail_pad_type) NOT LIKE '%NCRGRSP%')
                     AND LOWER(TRIM(COALESCE(pi.uom, ''))) != 'set' 
                THEN flr.accepted_qty 
                ELSE 0 
            END), 0) AS final_accepted_nos,
            COALESCE(SUM(CASE 
                WHEN UPPER(COALESCE(flr.railpad_type, '')) LIKE '%NCRGRSP%' 
                     OR UPPER(COALESCE(ic.rail_pad_type, '')) LIKE '%NCRGRSP%'
                     OR LOWER(TRIM(COALESCE(pi.uom, ''))) = 'set' THEN
                    CASE 
                        WHEN flr.id = first_flr.first_lot_id THEN flr.accepted_qty 
                        ELSE 0 
                    END
                ELSE 0 
            END), 0) AS final_accepted_set,
            COALESCE(SUM(CASE 
                WHEN (flr.railpad_type IS NULL OR UPPER(flr.railpad_type) NOT LIKE '%NCRGRSP%') 
                     AND (ic.rail_pad_type IS NULL OR UPPER(ic.rail_pad_type) NOT LIKE '%NCRGRSP%')
                     AND LOWER(TRIM(COALESCE(pi.uom, ''))) != 'set' 
                THEN flr.rejected_qty 
                ELSE 0 
            END), 0) AS final_rejected_nos,
            COALESCE(SUM(CASE 
                WHEN UPPER(COALESCE(flr.railpad_type, '')) LIKE '%NCRGRSP%' 
                     OR UPPER(COALESCE(ic.rail_pad_type, '')) LIKE '%NCRGRSP%'
                     OR LOWER(TRIM(COALESCE(pi.uom, ''))) = 'set' THEN
                    CASE 
                        WHEN flr.id = first_flr.first_lot_id THEN flr.rejected_qty 
                        ELSE 0 
                    END
                ELSE 0 
            END), 0) AS final_rejected_set
        FROM rail_final_inspection_lot_results flr
        INNER JOIN (
            SELECT rwt.request_id, rwt.status, rwt.action
            FROM rail_workflow_transaction rwt
            INNER JOIN (
                SELECT request_id, MAX(workflow_transition_id) AS max_id
                FROM rail_workflow_transaction
                WHERE workflow_id = 2
                GROUP BY request_id
            ) latest ON rwt.request_id = latest.request_id AND rwt.workflow_transition_id = latest.max_id
        ) wf ON flr.call_no COLLATE utf8mb4_unicode_ci = wf.request_id COLLATE utf8mb4_unicode_ci
        LEFT JOIN (
            SELECT call_no, 
                   CAST(SUBSTRING_INDEX(GROUP_CONCAT(id ORDER BY 
                       CASE 
                           WHEN lot_no REGEXP '[0-9]+' THEN CAST(REGEXP_SUBSTR(lot_no, '[0-9]+') AS UNSIGNED)
                           ELSE 999999 
                       END ASC, 
                       id ASC
                   ), ',', 1) AS UNSIGNED) AS first_lot_id
            FROM rail_final_inspection_lot_results
            GROUP BY call_no
        ) first_flr ON flr.call_no COLLATE utf8mb4_unicode_ci = first_flr.call_no COLLATE utf8mb4_unicode_ci
        LEFT JOIN rail_inspection_call ic ON flr.call_no COLLATE utf8mb4_unicode_ci = ic.call_no COLLATE utf8mb4_unicode_ci
        LEFT JOIN po_header ph ON ph.po_no COLLATE utf8mb4_unicode_ci = (CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(TRIM(SUBSTRING_INDEX(ic.po_no, '/', 1)), ' ', -1) ELSE ic.po_no END) COLLATE utf8mb4_unicode_ci
        LEFT JOIN po_item pi ON pi.po_header_id = ph.id AND (
            pi.item_sr_no COLLATE utf8mb4_unicode_ci = (CASE WHEN ic.po_no LIKE '%/%' THEN TRIM(SUBSTRING_INDEX(ic.po_no, '/', -1)) ELSE TRIM(COALESCE(ic.po_sr, '')) END) COLLATE utf8mb4_unicode_ci 
            OR (
                (CASE WHEN ic.po_no LIKE '%/%' THEN TRIM(SUBSTRING_INDEX(ic.po_no, '/', -1)) ELSE TRIM(COALESCE(ic.po_sr, '')) END) REGEXP '^[0-9]+$'
                AND pi.item_sr_no REGEXP '^[0-9]+$'
                AND CAST(pi.item_sr_no AS UNSIGNED) = CAST((CASE WHEN ic.po_no LIKE '%/%' THEN TRIM(SUBSTRING_INDEX(ic.po_no, '/', -1)) ELSE TRIM(COALESCE(ic.po_sr, '')) END) AS UNSIGNED)
            )
        )
        WHERE (
            UPPER(COALESCE(wf.status, '')) = 'SEND_CALL_TO_IBS'
            OR UPPER(COALESCE(wf.action, '')) = 'SEND_CALL_TO_IBS'
        )
        AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR 
               flr.plant_id = :vendorPlantCode OR 
               flr.vendor_code = :vendorPlantCode OR 
               flr.vendor_code = SUBSTRING_INDEX(:vendorPlantCode, '/', 1) OR 
               flr.vendor_code = REPLACE(SUBSTRING_INDEX(:vendorPlantCode, '/', 1), ':', '')
        )
        AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
        AND (:startDate IS NULL OR :endDate IS NULL OR flr.created_date BETWEEN :startDate AND :endDate)
    """, nativeQuery = true)
    List<Object[]> getRailPadFinalInspectionSummary(
        @Param("vendorPlantCode") String vendorPlantCode,
        @Param("zonalRailway") String zonalRailway,
        @Param("startDate") java.time.LocalDateTime startDate,
        @Param("endDate") java.time.LocalDateTime endDate
    );

    @Query(value = """
            SELECT DISTINCT
                COALESCE(
                    (SELECT TRIM(vm.vendor_name) FROM vendor_master vm
                     WHERE vm.vendor_name IS NOT NULL AND TRIM(vm.vendor_name) != '' AND vm.vendor_name NOT REGEXP '^[0-9]+$'
                       AND (vm.vendor_code COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                            OR vm.vendor_code COLLATE utf8mb4_unicode_ci = REPLACE(ic.vendor_code, ':', '') COLLATE utf8mb4_unicode_ci
                            OR CONCAT(':', vm.vendor_code) COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                            OR vm.vendor_code COLLATE utf8mb4_unicode_ci = ph.vendor_code COLLATE utf8mb4_unicode_ci)
                     ORDER BY CASE WHEN REPLACE(vm.vendor_code, ':', '') COLLATE utf8mb4_unicode_ci = REPLACE(ic.vendor_code, ':', '') COLLATE utf8mb4_unicode_ci THEN 0 ELSE 1 END
                     LIMIT 1),
                    rvp_p.company_name,
                    rvp_v.company_name,
                    CASE 
                        WHEN SUBSTRING_INDEX(ph.vendor_details, '~', 1) IS NOT NULL AND TRIM(SUBSTRING_INDEX(ph.vendor_details, '~', 1)) != '' AND SUBSTRING_INDEX(ph.vendor_details, '~', 1) NOT REGEXP '^[0-9]+$'
                        THEN TRIM(SUBSTRING_INDEX(ph.vendor_details, '~', 1))
                        ELSE NULL 
                    END,
                    CASE 
                        WHEN ph.firm_details IS NOT NULL AND TRIM(ph.firm_details) != '' AND ph.firm_details NOT REGEXP '^[0-9]+$'
                        THEN TRIM(ph.firm_details)
                        ELSE NULL 
                    END,
                    ic.vendor_code,
                    ''
                ) AS vendorName,
                COALESCE(ph.rly_short_name, '') AS railwayShortName,
                SUBSTRING_INDEX(ic.po_no, '/', 1) AS poNumberOnly,
                CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', -1) ELSE COALESCE(ic.po_sr, '') END AS poSerialNumber,
                ic.call_no AS callNumber,
                COALESCE(ricd.certificate_no, ic.call_no) AS icNumber,
                CASE
                    WHEN rwt.request_id LIKE 'RPP%' THEN 'Process'
                    WHEN rwt.request_id LIKE 'RPF%' THEN 'Final'
                    WHEN rwt.request_id LIKE 'RPRM%' THEN 'RM'
                    ELSE 'Process'
                END AS stage,
                DATE_FORMAT(COALESCE(
                    CASE
                        WHEN rwt.request_id LIKE 'RPP%' THEN (
                            SELECT rpe.created_at FROM railpad_process_ic_edit rpe
                            WHERE rpe.ic_number COLLATE utf8mb4_unicode_ci = COALESCE(ricd.certificate_no, ic.call_no) COLLATE utf8mb4_unicode_ci
                            ORDER BY rpe.id DESC LIMIT 1
                        )
                        WHEN rwt.request_id LIKE 'RPF%' THEN (
                            SELECT rfe.created_at FROM railpad_final_ic_edit rfe
                            WHERE rfe.ic_number COLLATE utf8mb4_unicode_ci = COALESCE(ricd.certificate_no, ic.call_no) COLLATE utf8mb4_unicode_ci
                            ORDER BY rfe.id DESC LIMIT 1
                        )
                    END,
                    rwt.created_date
                ), '%Y-%m-%d') AS icIssuedDate,
                COALESCE(ph.item_cat_descr, 'Rail Pad') AS itemCatDescr,
                rwt.created_date AS rawCreatedDate,
                DATE_FORMAT(ic.created_at, '%d/%m/%Y %H:%i:%s') AS callSubmissionDateTime,
                CASE
                    WHEN (rwt.request_id LIKE 'RPF%' OR ic.call_no LIKE 'RPF%') AND UPPER(COALESCE(ic.rail_pad_type, '')) LIKE '%NCRGRSP%'
                        THEN CONCAT(COALESCE(
                            (SELECT NULLIF(MAX(rfl.accepted_qty), 0) FROM rail_final_inspection_lot_results rfl WHERE rfl.call_no = ic.call_no),
                            ic.no_of_sets, 0), ' Set')
                    WHEN (rwt.request_id LIKE 'RPF%' OR ic.call_no LIKE 'RPF%')
                        THEN CONCAT(COALESCE(
                            (SELECT NULLIF(SUM(rfl.accepted_qty), 0) FROM rail_final_inspection_lot_results rfl WHERE rfl.call_no = ic.call_no),
                            ic.total_qty, 0), ' Nos')
                    WHEN (rwt.request_id LIKE 'RPP%' OR ic.call_no LIKE 'RPP%')
                         AND EXISTS (
                            SELECT 1 FROM po_item pi_u
                            WHERE pi_u.po_header_id = ph.id
                              AND pi_u.item_sr_no COLLATE utf8mb4_unicode_ci = (CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', -1) ELSE ic.po_sr END) COLLATE utf8mb4_unicode_ci
                              AND LOWER(TRIM(COALESCE(pi_u.uom, ''))) LIKE 'set%'
                         )
                        THEN CONCAT(COALESCE(
                            (SELECT NULLIF(MAX(rpir_s.accepted_sets), 0) FROM rail_process_inspection_result rpir_s WHERE rpir_s.inspection_call_id = ic.id),
                            (SELECT NULLIF(MAX(rpir_s.total_accepted_qty), 0) FROM rail_process_inspection_result rpir_s WHERE rpir_s.inspection_call_id = ic.id),
                            ic.total_qty, 0), ' Set')
                    WHEN (rwt.request_id LIKE 'RPP%' OR ic.call_no LIKE 'RPP%')
                        THEN CONCAT(COALESCE(
                            (SELECT NULLIF(SUM(rpir_n.total_accepted_qty), 0) FROM rail_process_inspection_result rpir_n WHERE rpir_n.inspection_call_id = ic.id),
                            ic.total_qty, 0), ' Nos')
                    ELSE CONCAT(COALESCE(ic.total_qty, 0), ' Nos')
                END AS callQty,
                ic.rail_pad_type AS railpadType,
                DATE_FORMAT(ic.inspection_date, '%d/%m/%Y') AS desiredInspectionDate
            FROM rail_workflow_transaction rwt
            INNER JOIN (
                SELECT request_id, MAX(workflow_transition_id) AS max_id
                FROM rail_workflow_transaction
                WHERE workflow_id = 2
                GROUP BY request_id
            ) latest ON rwt.request_id = latest.request_id AND rwt.workflow_transition_id = latest.max_id
            INNER JOIN rail_inspection_call ic ON rwt.request_id COLLATE utf8mb4_unicode_ci = ic.call_no COLLATE utf8mb4_unicode_ci
            LEFT JOIN po_header ph ON ph.po_no COLLATE utf8mb4_unicode_ci = SUBSTRING_INDEX(ic.po_no, '/', 1) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (
                SELECT vendor_code, MAX(company_name) AS company_name
                FROM rail_vendor_plant
                WHERE company_name IS NOT NULL AND company_name != '' AND company_name NOT REGEXP '^[0-9]+$'
                GROUP BY vendor_code
            ) rvp_v ON (
                rvp_v.vendor_code COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                OR rvp_v.vendor_code COLLATE utf8mb4_unicode_ci = REPLACE(ic.vendor_code, ':', '') COLLATE utf8mb4_unicode_ci
                OR CONCAT(':', rvp_v.vendor_code) COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
            )
            LEFT JOIN (
                SELECT plant_id, MAX(company_name) AS company_name
                FROM rail_vendor_plant
                WHERE company_name IS NOT NULL AND company_name != '' AND company_name NOT REGEXP '^[0-9]+$'
                GROUP BY plant_id
            ) rvp_p ON (
                rvp_p.plant_id COLLATE utf8mb4_unicode_ci = ic.plant_id COLLATE utf8mb4_unicode_ci
                OR rvp_p.plant_id COLLATE utf8mb4_unicode_ci = REPLACE(ic.plant_id, ':', '') COLLATE utf8mb4_unicode_ci
                OR CONCAT(':', rvp_p.plant_id) COLLATE utf8mb4_unicode_ci = ic.plant_id COLLATE utf8mb4_unicode_ci
            )
            LEFT JOIN (
                SELECT call_no, MAX(certificate_no) AS certificate_no
                FROM rail_inspection_complete_details
                GROUP BY call_no
            ) ricd ON ic.call_no COLLATE utf8mb4_unicode_ci = ricd.call_no COLLATE utf8mb4_unicode_ci
            WHERE (rwt.request_id LIKE 'RPP%' OR rwt.request_id LIKE 'RPF%')
            AND (UPPER(COALESCE(rwt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(rwt.action, '')) = 'SEND_CALL_TO_IBS')
            AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR
                   rwt.plant_id = :vendorPlantCode OR
                   CONCAT(':', rwt.plant_id) = :vendorPlantCode OR
                   rwt.plant_id = REPLACE(:vendorPlantCode, ':', '') OR
                   rwt.vendor_code = :vendorPlantCode OR
                   CONCAT(':', rwt.vendor_code) = :vendorPlantCode OR
                   rwt.vendor_code = SUBSTRING_INDEX(:vendorPlantCode, '/', 1) OR
                   CONCAT(':', rwt.vendor_code) = SUBSTRING_INDEX(:vendorPlantCode, '/', 1) OR
                   rwt.vendor_code = REPLACE(SUBSTRING_INDEX(:vendorPlantCode, '/', 1), ':', '') OR
                   rwt.poi_code = :vendorPlantCode
            )
            AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
            AND (:startDate IS NULL OR :endDate IS NULL OR DATE(ic.created_at) BETWEEN :startDate AND :endDate)
            AND (:limitCalls = 0 OR ic.call_no IN (:callNos))
            ORDER BY rawCreatedDate DESC
            """, nativeQuery = true)
    List<Object[]> findRailPadDownloadIcAnnexuresReportRaw(
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") java.time.LocalDate startDate,
            @Param("endDate") java.time.LocalDate endDate,
            @Param("limitCalls") int limitCalls,
            @Param("callNos") java.util.Collection<String> callNos);

    @Query(value = "SELECT rio FROM rail_workflow_transaction WHERE (request_id = :callNo OR request_id LIKE CONCAT('%', :callNo, '%')) AND rio IS NOT NULL AND rio != '' ORDER BY workflow_transition_id ASC LIMIT 1", nativeQuery = true)
    String findRioByCallNo(@Param("callNo") String callNo);

    List<RailWorkflowTransaction> findByRequestIdIn(java.util.Collection<String> requestIds);

    @Query(value = """
            SELECT t.* FROM rail_workflow_transaction t
            WHERE t.workflow_transition_id IN (
                SELECT MAX(t2.workflow_transition_id)
                FROM rail_workflow_transaction t2
                WHERE (UPPER(t2.status) LIKE '%CANCEL%' OR UPPER(COALESCE(t2.job_status, '')) LIKE '%CANCEL%')
                GROUP BY t2.request_id
            )
            AND (:plantId IS NULL OR :plantId = '' 
                 OR REPLACE(t.plant_id, ':', '') = :plantId)
            AND (:vendorCode IS NULL OR :vendorCode = '' 
                 OR REPLACE(t.vendor_code, ':', '') = :vendorCode 
                 OR REPLACE(t.plant_id, ':', '') LIKE CONCAT(:vendorCode, '%'))
            ORDER BY t.created_date DESC
            """, nativeQuery = true)
    List<RailWorkflowTransaction> findLatestCancelledTransactions(@Param("plantId") String plantId, @Param("vendorCode") String vendorCode);

    /** Has this call already reached IC generation / signing / IBS? (IC number must not change after that) */
    @Query(value = "SELECT COUNT(*) FROM rail_workflow_transaction WHERE request_id = :requestId "
            + "AND UPPER(action) IN ('GENERATE_IC', 'IC_GENERATION', 'DSC_SIGN_IC', 'IC_ISSUE', 'SEND_CALL_TO_IBS')",
            nativeQuery = true)
    long countIcIssuedActions(@Param("requestId") String requestId);

    /** IE currently handling the call: latest workflow row that has an assigned user. */
    @Query(value = "SELECT assigned_to_user FROM rail_workflow_transaction WHERE request_id = :requestId "
            + "AND assigned_to_user IS NOT NULL ORDER BY workflow_transition_id DESC LIMIT 1", nativeQuery = true)
    Long findLatestAssignedUser(@Param("requestId") String requestId);

    /**
     * Download IC & Annexures (Rail Pad) - light list for paging: same issued-IC rule and filters as
     * findRailPadDownloadIcAnnexuresReportRaw, but only cheap columns. Row:
     * [callNo, certificateNo, vendorName, poNo, poSerialNo, stage, itemCatDescr, callCreatedAt, sortDate, icDate]
     */
    @Query(value = """
            SELECT DISTINCT
                ic.call_no,
                COALESCE(ricd.certificate_no, ic.call_no),
                COALESCE(
                    (SELECT TRIM(vm.vendor_name) FROM vendor_master vm
                     WHERE vm.vendor_name IS NOT NULL AND TRIM(vm.vendor_name) != '' AND vm.vendor_name NOT REGEXP '^[0-9]+$'
                       AND (vm.vendor_code COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                            OR vm.vendor_code COLLATE utf8mb4_unicode_ci = REPLACE(ic.vendor_code, ':', '') COLLATE utf8mb4_unicode_ci
                            OR CONCAT(':', vm.vendor_code) COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                            OR vm.vendor_code COLLATE utf8mb4_unicode_ci = ph.vendor_code COLLATE utf8mb4_unicode_ci)
                     ORDER BY CASE WHEN REPLACE(vm.vendor_code, ':', '') COLLATE utf8mb4_unicode_ci = REPLACE(ic.vendor_code, ':', '') COLLATE utf8mb4_unicode_ci THEN 0 ELSE 1 END
                     LIMIT 1),
                    rvp_p.company_name,
                    rvp_v.company_name,
                    CASE 
                        WHEN SUBSTRING_INDEX(ph.vendor_details, '~', 1) IS NOT NULL AND TRIM(SUBSTRING_INDEX(ph.vendor_details, '~', 1)) != '' AND SUBSTRING_INDEX(ph.vendor_details, '~', 1) NOT REGEXP '^[0-9]+$'
                        THEN TRIM(SUBSTRING_INDEX(ph.vendor_details, '~', 1))
                        ELSE NULL 
                    END,
                    CASE 
                        WHEN ph.firm_details IS NOT NULL AND TRIM(ph.firm_details) != '' AND ph.firm_details NOT REGEXP '^[0-9]+$'
                        THEN TRIM(ph.firm_details)
                        ELSE NULL 
                    END,
                    ic.vendor_code,
                    ''
                ),
                SUBSTRING_INDEX(ic.po_no, '/', 1),
                CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', -1) ELSE COALESCE(ic.po_sr, '') END,
                CASE
                    WHEN rwt.request_id LIKE 'RPP%' THEN 'Process'
                    WHEN rwt.request_id LIKE 'RPF%' THEN 'Final'
                    WHEN rwt.request_id LIKE 'RPRM%' THEN 'RM'
                    ELSE 'Process'
                END,
                COALESCE(ph.item_cat_descr, 'Rail Pad'),
                DATE_FORMAT(ic.created_at, '%Y-%m-%d %H:%i:%s'),
                rwt.created_date,
                DATE_FORMAT(COALESCE(
                    CASE
                        WHEN rwt.request_id LIKE 'RPP%' THEN (
                            SELECT rpe.created_at FROM railpad_process_ic_edit rpe
                            WHERE rpe.ic_number COLLATE utf8mb4_unicode_ci = COALESCE(ricd.certificate_no, ic.call_no) COLLATE utf8mb4_unicode_ci
                            ORDER BY rpe.id DESC LIMIT 1
                        )
                        WHEN rwt.request_id LIKE 'RPF%' THEN (
                            SELECT rfe.created_at FROM railpad_final_ic_edit rfe
                            WHERE rfe.ic_number COLLATE utf8mb4_unicode_ci = COALESCE(ricd.certificate_no, ic.call_no) COLLATE utf8mb4_unicode_ci
                            ORDER BY rfe.id DESC LIMIT 1
                        )
                    END,
                    rwt.created_date
                ), '%Y-%m-%d')
            FROM rail_workflow_transaction rwt
            INNER JOIN (
                SELECT request_id, MAX(workflow_transition_id) AS max_id
                FROM rail_workflow_transaction
                WHERE workflow_id = 2
                GROUP BY request_id
            ) latest ON rwt.request_id = latest.request_id AND rwt.workflow_transition_id = latest.max_id
            INNER JOIN rail_inspection_call ic ON rwt.request_id COLLATE utf8mb4_unicode_ci = ic.call_no COLLATE utf8mb4_unicode_ci
            LEFT JOIN po_header ph ON ph.po_no COLLATE utf8mb4_unicode_ci = SUBSTRING_INDEX(ic.po_no, '/', 1) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (
                SELECT vendor_code, MAX(company_name) AS company_name
                FROM rail_vendor_plant
                WHERE company_name IS NOT NULL AND company_name != '' AND company_name NOT REGEXP '^[0-9]+$'
                GROUP BY vendor_code
            ) rvp_v ON (
                rvp_v.vendor_code COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
                OR rvp_v.vendor_code COLLATE utf8mb4_unicode_ci = REPLACE(ic.vendor_code, ':', '') COLLATE utf8mb4_unicode_ci
                OR CONCAT(':', rvp_v.vendor_code) COLLATE utf8mb4_unicode_ci = ic.vendor_code COLLATE utf8mb4_unicode_ci
            )
            LEFT JOIN (
                SELECT plant_id, MAX(company_name) AS company_name
                FROM rail_vendor_plant
                WHERE company_name IS NOT NULL AND company_name != '' AND company_name NOT REGEXP '^[0-9]+$'
                GROUP BY plant_id
            ) rvp_p ON (
                rvp_p.plant_id COLLATE utf8mb4_unicode_ci = ic.plant_id COLLATE utf8mb4_unicode_ci
                OR rvp_p.plant_id COLLATE utf8mb4_unicode_ci = REPLACE(ic.plant_id, ':', '') COLLATE utf8mb4_unicode_ci
                OR CONCAT(':', rvp_p.plant_id) COLLATE utf8mb4_unicode_ci = ic.plant_id COLLATE utf8mb4_unicode_ci
            )
            LEFT JOIN (
                SELECT call_no, MAX(certificate_no) AS certificate_no
                FROM rail_inspection_complete_details
                GROUP BY call_no
            ) ricd ON ic.call_no COLLATE utf8mb4_unicode_ci = ricd.call_no COLLATE utf8mb4_unicode_ci
            WHERE (rwt.request_id LIKE 'RPP%' OR rwt.request_id LIKE 'RPF%')
            AND (UPPER(COALESCE(rwt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(rwt.action, '')) = 'SEND_CALL_TO_IBS')
            AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR
                   rwt.plant_id = :vendorPlantCode OR
                   CONCAT(':', rwt.plant_id) = :vendorPlantCode OR
                   rwt.plant_id = REPLACE(:vendorPlantCode, ':', '') OR
                   rwt.vendor_code = :vendorPlantCode OR
                   CONCAT(':', rwt.vendor_code) = :vendorPlantCode OR
                   rwt.vendor_code = SUBSTRING_INDEX(:vendorPlantCode, '/', 1) OR
                   CONCAT(':', rwt.vendor_code) = SUBSTRING_INDEX(:vendorPlantCode, '/', 1) OR
                   rwt.vendor_code = REPLACE(SUBSTRING_INDEX(:vendorPlantCode, '/', 1), ':', '') OR
                   rwt.poi_code = :vendorPlantCode
            )
            AND (:zonalRailway IS NULL OR :zonalRailway = '' OR ph.rly_short_name = :zonalRailway)
            AND (:startDate IS NULL OR :endDate IS NULL OR DATE(ic.created_at) BETWEEN :startDate AND :endDate)
            """, nativeQuery = true)
    List<Object[]> findRailPadDownloadIcAnnexuresKeys(
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") java.time.LocalDate startDate,
            @Param("endDate") java.time.LocalDate endDate);
}
