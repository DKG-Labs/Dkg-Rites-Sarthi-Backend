package com.sarthi.Sleeper.repository;

import com.sarthi.Sleeper.entity.SleeperWorkflowTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SleeperWorkflowRepository
        extends JpaRepository<SleeperWorkflowTransaction, Long> {

    List<SleeperWorkflowTransaction> findByAssignedToUserAndStatusIn(Long userId, List<String> status);
    List<SleeperWorkflowTransaction> findByRequestIdAndStatus(String requestId, String status);

    List<SleeperWorkflowTransaction> findByRequestIdOrderByCreatedDateAsc(String requestId);

    List<SleeperWorkflowTransaction> findByRequestIdOrderByWorkflowTransitionIdDesc(String requestId);

    SleeperWorkflowTransaction findFirstByRequestIdOrderByWorkflowTransitionIdDesc(String requestId);

    @Modifying
    @Query("DELETE FROM SleeperWorkflowTransaction t WHERE t.requestId = :requestId")
    void deleteByRequestId(@Param("requestId") String requestId);

   /* @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId = (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        WHERE t2.requestId = t.requestId
        AND t2.status IN ('Created','PENDING')
    )
    AND t.nextRole = :roleName
""")
    List<SleeperWorkflowTransaction> findLastPendingRequestsByRole(String roleName); */
  @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        GROUP BY t2.requestId, COALESCE(t2.moduleId, 0)
    )
    AND (t.moduleId = t.moduleId OR (t.moduleId IS NULL AND t.moduleId IS NULL))
    AND UPPER(t.status) IN ('CREATED','PENDING')
    AND UPPER(COALESCE(t.action, '')) NOT IN ('FINISH', 'COMPLETED', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'DSC_SIGN_IC', 'CANCEL', 'WITHDRAW', 'REJECT')
    AND UPPER(COALESCE(t.jobStatus, '')) NOT IN ('COMPLETED', 'FINISH', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'GENERATED', 'DSC_SIGN_IC', 'IC_SIGNED', 'CANCEL', 'CANCELLED', 'WITHDRAW', 'WITHDRAWN', 'REJECT', 'REJECTED')
    AND t.nextRole = :roleName
    ORDER BY t.workflowTransitionId DESC
""" )
   List<SleeperWorkflowTransaction> findLastPendingRequestsByRole(String roleName);


    boolean existsByModuleIdAndRequestId(Long moduleId, String requestId);

    List<SleeperWorkflowTransaction> findByModuleId(Long moduleId);

    @Query("SELECT DISTINCT t.requestId FROM SleeperWorkflowTransaction t WHERE t.moduleId = :moduleId")
    List<String> findRequestIdsByModuleId(@Param("moduleId") Long moduleId);

    @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        WHERE t2.moduleId = :moduleId
        GROUP BY t2.requestId
    )
      AND t.moduleId = :moduleId
      AND UPPER(t.status) IN ('CREATED', 'PENDING', 'IN-PROGRESS', 'RESUBMITTED')
      AND (t.nextRole IS NULL OR UPPER(t.nextRole) = UPPER(:roleName))
      AND (
          :plantId IS NULL OR :plantId = '' 
          OR t.plantId IS NULL OR t.plantId = '' 
          OR LOWER(t.plantId) LIKE LOWER(CONCAT('%', :plantId, '%')) 
          OR LOWER(:plantId) LIKE LOWER(CONCAT('%', t.plantId, '%'))
          OR REPLACE(LOWER(t.plantId), ':', '') = REPLACE(LOWER(:plantId), ':', '')
      )
    ORDER BY t.workflowTransitionId DESC
""")
    Page<SleeperWorkflowTransaction> findLastPendingRequestsByRole(
            @Param("roleName") String roleName,
            @Param("moduleId") Integer moduleId,
            @Param("plantId") String plantId,
            Pageable pageable);


    @Query("""
SELECT t FROM SleeperWorkflowTransaction t
WHERE t.workflowTransitionId IN (
    SELECT MAX(t2.workflowTransitionId)
    FROM SleeperWorkflowTransaction t2
    GROUP BY t2.requestId
)
AND UPPER(t.status) IN ('CREATED','PENDING')
AND UPPER(COALESCE(t.action, '')) NOT IN ('FINISH', 'COMPLETED', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'DSC_SIGN_IC', 'CANCEL', 'WITHDRAW', 'REJECT')
AND UPPER(COALESCE(t.jobStatus, '')) NOT IN ('COMPLETED', 'FINISH', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'GENERATED', 'DSC_SIGN_IC', 'IC_SIGNED', 'CANCEL', 'CANCELLED', 'WITHDRAW', 'WITHDRAWN', 'REJECT', 'REJECTED')
AND t.nextRole = :roleName
ORDER BY t.workflowTransitionId DESC
""")
    List<SleeperWorkflowTransaction> findLatestByRole(String roleName);

    @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        GROUP BY t2.requestId
    )
    AND UPPER(t.status) IN ('CREATED','PENDING')
    AND UPPER(COALESCE(t.action, '')) NOT IN ('FINISH', 'COMPLETED', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'DSC_SIGN_IC', 'CANCEL', 'WITHDRAW', 'REJECT')
    AND UPPER(COALESCE(t.jobStatus, '')) NOT IN ('COMPLETED', 'FINISH', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'GENERATED', 'DSC_SIGN_IC', 'IC_SIGNED', 'CANCEL', 'CANCELLED', 'WITHDRAW', 'WITHDRAWN', 'REJECT', 'REJECTED')
    AND t.nextRole = :roleName
    AND (:assignedTo IS NULL OR t.assignedToUser = :assignedTo)
    AND (
        :plantId IS NULL OR :plantId = '' 
        OR t.plantId IS NULL OR t.plantId = '' 
        OR LOWER(t.plantId) LIKE LOWER(CONCAT('%', :plantId, '%')) 
        OR LOWER(:plantId) LIKE LOWER(CONCAT('%', t.plantId, '%'))
        OR REPLACE(LOWER(COALESCE(t.plantId, '')), ':', '') = REPLACE(LOWER(:plantId), ':', '')
    )
    ORDER BY t.workflowTransitionId DESC
    """)
    List<SleeperWorkflowTransaction> findLatestByRoleAndAssignedTo(
            @Param("roleName") String roleName,
            @Param("assignedTo") Long assignedTo,
            @Param("plantId") String plantId);

    @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        GROUP BY t2.requestId
    )
    AND UPPER(t.status) IN ('CREATED','PENDING')
    AND UPPER(COALESCE(t.action, '')) NOT IN ('FINISH', 'COMPLETED', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'DSC_SIGN_IC', 'CANCEL', 'WITHDRAW', 'REJECT')
    AND UPPER(COALESCE(t.jobStatus, '')) NOT IN ('COMPLETED', 'FINISH', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'GENERATED', 'DSC_SIGN_IC', 'IC_SIGNED', 'CANCEL', 'CANCELLED', 'WITHDRAW', 'WITHDRAWN', 'REJECT', 'REJECTED')
    AND t.nextRole = :roleName
    AND (
        :rio IS NULL OR :rio = '' 
        OR t.rio = :rio 
        OR LOWER(t.rio) = LOWER(:rio)
    )
    AND (
        :plantId IS NULL OR :plantId = '' 
        OR t.plantId IS NULL OR t.plantId = '' 
        OR LOWER(t.plantId) LIKE LOWER(CONCAT('%', :plantId, '%')) 
        OR LOWER(:plantId) LIKE LOWER(CONCAT('%', t.plantId, '%'))
        OR REPLACE(LOWER(COALESCE(t.plantId, '')), ':', '') = REPLACE(LOWER(:plantId), ':', '')
    )
    ORDER BY t.workflowTransitionId DESC
    """)
    List<SleeperWorkflowTransaction> findLatestByRoleAndRio(
            @Param("roleName") String roleName,
            @Param("rio") String rio,
            @Param("plantId") String plantId);

    @Query("""
                SELECT t FROM SleeperWorkflowTransaction t
                WHERE t.workflowTransitionId IN (
                    SELECT MAX(t2.workflowTransitionId)
                    FROM SleeperWorkflowTransaction t2
                    GROUP BY t2.requestId
                )
                AND t.status = 'COMPLETED'
                ORDER BY t.workflowTransitionId DESC
            """)
    List<SleeperWorkflowTransaction> findLastCompletedRequests();

    @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        GROUP BY t2.requestId, COALESCE(t2.moduleId, 0)
    )
    AND t.status = 'Completed'
    ORDER BY t.workflowTransitionId DESC
""")
   List<SleeperWorkflowTransaction> findCompletedRequests();

    @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        WHERE t2.moduleId = :moduleId
        GROUP BY t2.requestId
    )
      AND t.moduleId = :moduleId
      AND t.status = 'Completed'
      AND (:plantId IS NULL OR :plantId = '' OR t.plantId = :plantId OR REPLACE(COALESCE(t.plantId, ''), ':', '') = REPLACE(:plantId, ':', ''))
    ORDER BY t.workflowTransitionId DESC
""")
    Page<SleeperWorkflowTransaction> findCompletedRequests(
            @Param("moduleId") Integer moduleId,
            @Param("plantId") String plantId,
            Pageable pageable);

    @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        WHERE t2.workflowId = 2
        GROUP BY t2.requestId
    )
    AND (
        (
            (
                UPPER(COALESCE(t.status, '')) IN ('COMPLETED', 'IC_ISSUE', 'IC_GENERATION', 'GENERATED', 'DSC_SIGN_IC', 'IC_SIGNED', 'REJECT', 'REJECTED')
                OR UPPER(COALESCE(t.action, '')) IN ('FINISH', 'COMPLETED', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'DSC_SIGN_IC', 'REJECT')
                OR UPPER(COALESCE(t.jobStatus, '')) IN ('COMPLETED', 'FINISH', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'GENERATED', 'DSC_SIGN_IC', 'IC_SIGNED', 'REJECT', 'REJECTED')
            )
            AND UPPER(COALESCE(t.status, '')) NOT IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED')
            AND UPPER(COALESCE(t.action, '')) NOT IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'SEND CALL TO IBS')
            AND UPPER(COALESCE(t.status, '')) NOT LIKE '%CANCEL%' AND UPPER(COALESCE(t.status, '')) NOT LIKE '%WITHDRAW%' AND UPPER(COALESCE(t.status, '')) <> 'BLOCKED'
            AND UPPER(COALESCE(t.action, '')) NOT LIKE '%CANCEL%' AND UPPER(COALESCE(t.action, '')) NOT LIKE '%WITHDRAW%' AND UPPER(COALESCE(t.action, '')) <> 'BLOCKED'
            AND UPPER(COALESCE(t.jobStatus, '')) NOT LIKE '%CANCEL%' AND UPPER(COALESCE(t.jobStatus, '')) NOT LIKE '%WITHDRAW%' AND UPPER(COALESCE(t.jobStatus, '')) <> 'BLOCKED'
        )
        OR UPPER(COALESCE(t.status, '')) IN :withdrawStatuses
        OR UPPER(COALESCE(t.jobStatus, '')) IN :withdrawStatuses
    )
    AND t.workflowId = 2
    AND (:plantId IS NULL OR :plantId = '' OR t.plantId = :plantId OR REPLACE(COALESCE(t.plantId, ''), ':', '') = REPLACE(:plantId, ':', '') OR t.plantId LIKE CONCAT('%', :plantId, '%'))
    AND (:assignedTo IS NULL OR :assignedTo = (
            SELECT a.assignedToUser FROM SleeperWorkflowTransaction a
            WHERE a.workflowTransitionId = (
                SELECT MAX(a2.workflowTransitionId) FROM SleeperWorkflowTransaction a2
                WHERE a2.requestId = t.requestId AND a2.workflowId = 2 AND a2.assignedToUser IS NOT NULL)))
    ORDER BY t.workflowTransitionId DESC
""")
    List<SleeperWorkflowTransaction> findFinalCompletedRequests(@Param("plantId") String plantId, @Param("assignedTo") Long assignedTo,
                                                                @Param("withdrawStatuses") Collection<String> withdrawStatuses);

    @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        WHERE t2.workflowId = 2
        GROUP BY t2.requestId
    )
    AND (
        UPPER(COALESCE(t.status, '')) IN ('COMPLETED', 'IC_ISSUE', 'IC_GENERATION', 'GENERATED', 'DSC_SIGN_IC', 'IC_SIGNED', 'REJECT', 'REJECTED')
        OR UPPER(COALESCE(t.action, '')) IN ('FINISH', 'COMPLETED', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'DSC_SIGN_IC', 'REJECT')
        OR UPPER(COALESCE(t.jobStatus, '')) IN ('COMPLETED', 'FINISH', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'GENERATED', 'DSC_SIGN_IC', 'IC_SIGNED', 'REJECT', 'REJECTED')
    )
    AND UPPER(COALESCE(t.status, '')) NOT IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED')
    AND UPPER(COALESCE(t.action, '')) NOT IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'SEND CALL TO IBS')
    AND UPPER(COALESCE(t.status, '')) NOT LIKE '%CANCEL%' AND UPPER(COALESCE(t.status, '')) NOT LIKE '%WITHDRAW%' AND UPPER(COALESCE(t.status, '')) <> 'BLOCKED'
    AND UPPER(COALESCE(t.action, '')) NOT LIKE '%CANCEL%' AND UPPER(COALESCE(t.action, '')) NOT LIKE '%WITHDRAW%' AND UPPER(COALESCE(t.action, '')) <> 'BLOCKED'
    AND UPPER(COALESCE(t.jobStatus, '')) NOT LIKE '%CANCEL%' AND UPPER(COALESCE(t.jobStatus, '')) NOT LIKE '%WITHDRAW%' AND UPPER(COALESCE(t.jobStatus, '')) <> 'BLOCKED'
    AND t.workflowId = 2
    AND (:plantId IS NULL OR :plantId = '' OR t.plantId = :plantId OR REPLACE(COALESCE(t.plantId, ''), ':', '') = REPLACE(:plantId, ':', '') OR t.plantId LIKE CONCAT('%', :plantId, '%'))
    ORDER BY t.workflowTransitionId DESC
""")
    List<SleeperWorkflowTransaction> findFinalCompletedRequests(@Param("plantId") String plantId);

    @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        WHERE t2.workflowId = 2
        GROUP BY t2.requestId
    )
    AND (
        UPPER(COALESCE(t.status, '')) IN ('COMPLETED', 'IC_ISSUE', 'IC_GENERATION', 'GENERATED', 'DSC_SIGN_IC', 'IC_SIGNED', 'REJECT', 'REJECTED')
        OR UPPER(COALESCE(t.action, '')) IN ('FINISH', 'COMPLETED', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'DSC_SIGN_IC', 'REJECT')
        OR UPPER(COALESCE(t.jobStatus, '')) IN ('COMPLETED', 'FINISH', 'IC_ISSUE', 'ISSUE IC', 'GENERATE_IC', 'IC_GENERATION', 'GENERATED', 'DSC_SIGN_IC', 'IC_SIGNED', 'REJECT', 'REJECTED')
    )
    AND UPPER(COALESCE(t.status, '')) NOT IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED')
    AND UPPER(COALESCE(t.action, '')) NOT IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'SEND CALL TO IBS')
    AND UPPER(COALESCE(t.status, '')) NOT LIKE '%CANCEL%' AND UPPER(COALESCE(t.status, '')) NOT LIKE '%WITHDRAW%' AND UPPER(COALESCE(t.status, '')) <> 'BLOCKED'
    AND UPPER(COALESCE(t.action, '')) NOT LIKE '%CANCEL%' AND UPPER(COALESCE(t.action, '')) NOT LIKE '%WITHDRAW%' AND UPPER(COALESCE(t.action, '')) <> 'BLOCKED'
    AND UPPER(COALESCE(t.jobStatus, '')) NOT LIKE '%CANCEL%' AND UPPER(COALESCE(t.jobStatus, '')) NOT LIKE '%WITHDRAW%' AND UPPER(COALESCE(t.jobStatus, '')) <> 'BLOCKED'
    AND t.workflowId = 2
    ORDER BY t.workflowTransitionId DESC
""")
    List<SleeperWorkflowTransaction> findFinalCompletedRequests();

    @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        WHERE t2.workflowId = 2
        GROUP BY t2.requestId
    )
    AND (
        UPPER(COALESCE(t.status, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'CANCEL', 'CANCELLED', 'BLOCKED')
        OR UPPER(COALESCE(t.action, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'SEND CALL TO IBS', 'CANCEL', 'BLOCKED')
        OR UPPER(COALESCE(t.jobStatus, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'CANCEL', 'CANCELLED', 'BLOCKED')
        OR UPPER(COALESCE(t.status, '')) LIKE '%CANCEL%'
        OR UPPER(COALESCE(t.jobStatus, '')) LIKE '%CANCEL%'
    )
    AND t.workflowId = 2
    AND (:plantId IS NULL OR :plantId = '' OR t.plantId = :plantId OR REPLACE(COALESCE(t.plantId, ''), ':', '') = REPLACE(:plantId, ':', '') OR t.plantId LIKE CONCAT('%', :plantId, '%'))
    ORDER BY t.workflowTransitionId DESC
""")
    List<SleeperWorkflowTransaction> findFinalClosedRequests(@Param("plantId") String plantId);

    /** Closed calls of one IE: the call's last assigned user (closing transactions carry no assignee). */
    @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        WHERE t2.workflowId = 2
        GROUP BY t2.requestId
    )
    AND (
        UPPER(COALESCE(t.status, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'CANCEL', 'CANCELLED', 'BLOCKED')
        OR UPPER(COALESCE(t.action, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'SEND CALL TO IBS', 'CANCEL', 'BLOCKED')
        OR UPPER(COALESCE(t.jobStatus, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'CANCEL', 'CANCELLED', 'BLOCKED')
        OR UPPER(COALESCE(t.status, '')) LIKE '%CANCEL%'
        OR UPPER(COALESCE(t.jobStatus, '')) LIKE '%CANCEL%'
    )
    AND t.workflowId = 2
    AND (:plantId IS NULL OR :plantId = '' OR t.plantId = :plantId OR REPLACE(COALESCE(t.plantId, ''), ':', '') = REPLACE(:plantId, ':', '') OR t.plantId LIKE CONCAT('%', :plantId, '%'))
    AND :assignedTo = (
            SELECT a.assignedToUser FROM SleeperWorkflowTransaction a
            WHERE a.workflowTransitionId = (
                SELECT MAX(a2.workflowTransitionId) FROM SleeperWorkflowTransaction a2
                WHERE a2.requestId = t.requestId AND a2.workflowId = 2 AND a2.assignedToUser IS NOT NULL))
    ORDER BY t.workflowTransitionId DESC
""")
    List<SleeperWorkflowTransaction> findFinalClosedRequestsByAssignedUser(@Param("plantId") String plantId,
                                                                           @Param("assignedTo") Long assignedTo);

    @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        WHERE t2.workflowId = 2
        GROUP BY t2.requestId
    )
    AND (
        UPPER(COALESCE(t.status, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'CANCEL', 'CANCELLED', 'BLOCKED')
        OR UPPER(COALESCE(t.action, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'SEND CALL TO IBS', 'CANCEL', 'BLOCKED')
        OR UPPER(COALESCE(t.jobStatus, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'CANCEL', 'CANCELLED', 'BLOCKED')
        OR UPPER(COALESCE(t.status, '')) LIKE '%CANCEL%'
        OR UPPER(COALESCE(t.jobStatus, '')) LIKE '%CANCEL%'
    )
    AND t.workflowId = 2
    ORDER BY t.workflowTransitionId DESC
""")
    List<SleeperWorkflowTransaction> findFinalClosedRequests();

    @Query("""
SELECT t.requestId FROM SleeperWorkflowTransaction t
WHERE t.workflowTransitionId IN (
    SELECT MAX(t2.workflowTransitionId)
    FROM SleeperWorkflowTransaction t2
    GROUP BY t2.requestId
)
AND t.moduleId = :moduleId
AND t.status = 'Completed'
""")
    List<String> findCompletedRequestIdsByModuleId(@Param("moduleId") Long moduleId);

    @Query("""
        SELECT t FROM SleeperWorkflowTransaction t
        WHERE t.workflowTransitionId = (
            SELECT MAX(t2.workflowTransitionId)
            FROM SleeperWorkflowTransaction t2
            WHERE t2.requestId = t.requestId
              AND t2.workflowId = 2
        )
        AND t.workflowId = 2
    """)
    List<SleeperWorkflowTransaction> findLatestTransactionsForWorkflow2();

    @Query("""
        SELECT t FROM SleeperWorkflowTransaction t
        WHERE t.workflowTransitionId = (
            SELECT MAX(t2.workflowTransitionId)
            FROM SleeperWorkflowTransaction t2
            WHERE t2.requestId = t.requestId
              AND t2.workflowId = 2
        )
        AND t.workflowId = 2
        AND t.plantId = :plantId
    """)
    List<SleeperWorkflowTransaction> findLatestTransactionsForWorkflow2ByPlantId(@Param("plantId") String plantId);

    @Query(value = """
        SELECT swt.*
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        LEFT JOIN sleeper_inspection_call sic ON swt.request_id COLLATE utf8mb4_unicode_ci = sic.call_no COLLATE utf8mb4_unicode_ci
        WHERE swt.workflow_id = 2
          AND (
              swt.plant_id IN (:plantIds)
              OR REPLACE(COALESCE(swt.plant_id, ''), ':', '') IN (:plantIds)
              OR sic.plant_id IN (:plantIds)
              OR REPLACE(COALESCE(sic.plant_id, ''), ':', '') IN (:plantIds)
          )
    """, nativeQuery = true)
    List<SleeperWorkflowTransaction> findLatestTransactionsForWorkflow2ByPlantIds(@Param("plantIds") java.util.Collection<String> plantIds);

    @Query("""
        SELECT t FROM SleeperWorkflowTransaction t
        WHERE t.workflowTransitionId IN (
            SELECT MAX(t2.workflowTransitionId)
            FROM SleeperWorkflowTransaction t2
            WHERE t2.workflowId = 2
            GROUP BY t2.requestId
        )
        AND t.workflowId = 2
        AND t.action IN :actions
    """)
    List<SleeperWorkflowTransaction> findPendingVerifiedCalls(@Param("actions") java.util.List<String> actions);

    @Query(value = """
                SELECT status 
                FROM sleeper_workflow_transaction 
                WHERE workflow_transition_id = (
                    SELECT MAX(workflow_transition_id)
                    FROM sleeper_workflow_transaction
                    WHERE request_id = :requestId 
                      AND module_id = :moduleId
                )
            """, nativeQuery = true)
    Optional<String> findLatestStatusByRequestIdAndModuleId(
            @Param("requestId") String requestId,
            @Param("moduleId") Long moduleId
    );

    @Query(value = """
                SELECT EXISTS (
                    SELECT 1
                    FROM sleeper_workflow_transaction swt
                    WHERE swt.request_id = :requestId
                      AND swt.module_id = 11
                      AND swt.status = 'COMPLETED'
                    ORDER BY swt.workflow_transition_id DESC
                    LIMIT 1
                )
            """, nativeQuery = true)
    Long isWorkflowCompleted(@Param("requestId") Long requestId);

  /*  @Query("SELECT s.requestId FROM SleeperWorkflowTransaction s WHERE s.moduleId = 11 AND s.status = 'COMPLETED' AND s.requestId IN :requestIds")
    List<String> findCompletedWorkflowsByRequestIds(@Param("requestIds") List<String> requestIds);
*/
  @Query("""
SELECT s.requestId
FROM SleeperWorkflowTransaction s
WHERE s.moduleId = 11
AND s.requestId IN :requestIds
AND s.workflowTransitionId = (
    SELECT MAX(sw.workflowTransitionId)
    FROM SleeperWorkflowTransaction sw
    WHERE sw.requestId = s.requestId
    AND sw.moduleId = s.moduleId
)
AND s.status = 'COMPLETED'
""")
  List<String> findCompletedWorkflowsByRequestIds(@Param("requestIds") List<String> requestIds);
   
    @Query("SELECT s FROM SleeperWorkflowTransaction s " +
            "WHERE s.moduleId = :moduleId AND s.requestId = :requestId " +
            "ORDER BY s.workflowTransitionId DESC LIMIT 1")
    SleeperWorkflowTransaction findTopByModuleIdAndRequestIdOrderByWorkflowTransitionIdDesc(
            @Param("moduleId") Long moduleId,
            @Param("requestId") String requestId);

    @Query("""
SELECT s.requestId, s.status
FROM SleeperWorkflowTransaction s
WHERE s.moduleId = :moduleId
AND s.workflowTransitionId IN (
    SELECT MAX(s2.workflowTransitionId)
    FROM SleeperWorkflowTransaction s2
    WHERE s2.moduleId = :moduleId
    GROUP BY s2.requestId
)
""")
    List<Object[]> findAllStatusesByModuleId(@Param("moduleId") Long moduleId);

    @Query("""
SELECT s.requestId, s.status
FROM SleeperWorkflowTransaction s
WHERE s.moduleId = :moduleId
AND s.workflowTransitionId IN (
    SELECT MAX(s2.workflowTransitionId)
    FROM SleeperWorkflowTransaction s2
    WHERE s2.moduleId = :moduleId
    GROUP BY s2.requestId
)
""")
    List<Object[]> findAllLatestStatuses(@Param("moduleId") Long moduleId);

    /** Same as findAllLatestStatuses, only for the given request ids (index module_id, request_id, transition id). */
    @Query("""
SELECT s.requestId, s.status
FROM SleeperWorkflowTransaction s
WHERE s.moduleId = :moduleId
AND s.requestId IN :requestIds
AND s.workflowTransitionId IN (
    SELECT MAX(s2.workflowTransitionId)
    FROM SleeperWorkflowTransaction s2
    WHERE s2.moduleId = :moduleId
    AND s2.requestId IN :requestIds
    GROUP BY s2.requestId
)
""")
    List<Object[]> findLatestStatusesFor(@Param("moduleId") Long moduleId,
                                         @Param("requestIds") java.util.Collection<String> requestIds);

    @Query("""
SELECT t FROM SleeperWorkflowTransaction t
WHERE t.requestId = :plantId
AND t.moduleId = 1
AND t.workflowTransitionId = (
    SELECT MAX(t2.workflowTransitionId)
    FROM SleeperWorkflowTransaction t2
    WHERE t2.requestId = :plantId
    AND t2.moduleId = 1
)
""")
    Optional<SleeperWorkflowTransaction> findLastRecordByPlantId(String plantId);

    @Query(value = """
        SELECT
            swt.request_id AS inspectionCallNumber,
            COALESCE(vp.company_name, vp.plant_name, ph.vendor_details, ph.firm_details, swt.vendor_code, 'N/A') AS vendor,
            DATE_FORMAT(COALESCE(sic.created_at, swt.created_date), '%d/%m/%Y %H:%i:%s') AS callSubmissionDateTime,
            'Final Stage' AS stageOfInspection,
            CASE 
                WHEN sic.po_no IS NOT NULL THEN 
                    CASE
                        WHEN ph.rly_short_name IS NOT NULL AND ph.rly_short_name <> '' AND ph.rly_short_name <> 'N/A' AND ph.rly_short_name <> sic.po_no
                            THEN CONCAT(ph.rly_short_name, '/', sic.po_no, '/', COALESCE(sic.sr_no, 'N/A'))
                        WHEN ph.rly_cd IS NOT NULL AND ph.rly_cd <> '' AND ph.rly_cd <> 'N/A' AND ph.rly_cd <> sic.po_no
                            THEN CONCAT(ph.rly_cd, '/', sic.po_no, '/', COALESCE(sic.sr_no, 'N/A'))
                        ELSE CONCAT(sic.po_no, '/', COALESCE(sic.sr_no, 'N/A'))
                    END
                ELSE 'N/A'
            END AS poSrNo,
            DATE_FORMAT(pi.delivery_date, '%d/%m/%Y') AS dpDate,
            CASE
                WHEN swt.action IN ('INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'WITHHELD') OR UPPER(COALESCE(swt.job_status, '')) IN ('INITIATED', 'PO_VERIFICATION', 'PAUSED', 'WITHHELD') THEN 'Under Inspection'
                WHEN UPPER(COALESCE(swt.status, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED') OR UPPER(COALESCE(swt.action, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED') OR UPPER(COALESCE(swt.job_status, '')) = 'IC_GENERATION' THEN 'Completed'
                WHEN UPPER(COALESCE(swt.job_status, '')) LIKE '%CANCEL%' OR UPPER(COALESCE(swt.action, '')) LIKE '%CANCEL%' OR UPPER(COALESCE(swt.status, '')) LIKE '%CANCEL%' THEN 'Cancelled'
                ELSE 'Pending'
            END AS status,
            CASE
                WHEN swt.action IN ('INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'WITHHELD') OR UPPER(COALESCE(swt.job_status, '')) IN ('INITIATED', 'PO_VERIFICATION', 'PAUSED', 'WITHHELD') THEN 'Under Inspection'
                WHEN UPPER(COALESCE(swt.status, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED') OR UPPER(COALESCE(swt.action, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED') OR UPPER(COALESCE(swt.job_status, '')) = 'IC_GENERATION' THEN 'Completed'
                WHEN UPPER(COALESCE(swt.job_status, '')) LIKE '%CANCEL%' OR UPPER(COALESCE(swt.action, '')) LIKE '%CANCEL%' OR UPPER(COALESCE(swt.status, '')) LIKE '%CANCEL%' THEN 'Cancelled'
                ELSE 'Pending'
            END AS mainStatus,
            CASE
                WHEN swt.action = 'PO_VERIFICATION' OR UPPER(COALESCE(swt.job_status, '')) = 'PO_VERIFICATION' THEN 'PO Verification'
                WHEN swt.action = 'PAUSE' OR UPPER(COALESCE(swt.job_status, '')) = 'PAUSED' THEN 'Paused'
                WHEN swt.action = 'INITIATE_CALL' OR UPPER(COALESCE(swt.job_status, '')) = 'INITIATED' THEN 'Initiated'
                WHEN swt.action = 'WITHHELD' OR UPPER(COALESCE(swt.job_status, '')) = 'WITHHELD' THEN 'Withheld'
                WHEN swt.action = 'MAIN_IE_SCHEDULE_CALL' OR UPPER(COALESCE(swt.job_status, '')) = 'SCHEDULED' THEN 'Scheduled'
                WHEN swt.action = 'VERIFY' OR UPPER(COALESCE(swt.job_status, '')) = 'RIO_VERIFIED' THEN 'Assigned to IE'
                WHEN swt.action IN ('CREATE', 'CREATED', 'CALL_CREATED') OR UPPER(COALESCE(swt.job_status, '')) = 'CREATED' THEN 'Call Created'
                WHEN UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS' THEN 'IC Issued'
                ELSE COALESCE(swt.action, swt.job_status, 'Pending')
            END AS subStatus,
            (COALESCE(sic.total_offered, 0) + COALESCE(sic.total_rejected, 0)) AS callQty,
            COALESCE(um_ie.FULL_NAME, um_ie.USERNAME, 'Not Assigned') AS ieName,
            COALESCE(um_ie.MOBILENUMBER, '') AS ieContactNo,
            DATE_FORMAT(sic.desired_inspection_date, '%d/%m/%Y') AS desiredInspectionDate
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        LEFT JOIN (
            SELECT
                swt_sub.request_id,
                swt_sub.assigned_to_user AS ie_user_id
            FROM sleeper_workflow_transaction swt_sub
            INNER JOIN (
                SELECT
                    request_id,
                    MAX(workflow_transition_id) AS max_swt_id
                FROM sleeper_workflow_transaction
                WHERE assigned_to_user IS NOT NULL
                GROUP BY request_id
            ) swt_max ON swt_sub.workflow_transition_id = swt_max.max_swt_id
        ) swt_assigned ON swt_assigned.request_id = swt.request_id
        LEFT JOIN USER_MASTER um_ie ON um_ie.USERID = swt_assigned.ie_user_id
        -- Collation conversion is applied only to the already-read (swt/sic) side so the indexed
        -- column on the joined table stays bare and can use its index.
        INNER JOIN sleeper_inspection_call sic ON sic.call_no = CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN vendor_plant vp ON (vp.plant_id = CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR vp.plant_id = CONVERT(REPLACE(sic.plant_id, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_header ph ON (ph.po_no = CONVERT(sic.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR ph.po_no = CONVERT(SUBSTRING_INDEX(sic.po_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_item pi ON pi.po_header_id = ph.id AND (
            pi.item_sr_no = CONVERT(sic.sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR pi.item_sr_no = CONVERT(SUBSTRING_INDEX(sic.sr_no, '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        )
        WHERE swt.workflow_id = 2
          AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR :vendorPlantCode = 'all' OR
               CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(sic.plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(swt.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(swt.plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(vp.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(vp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(ph.vendor_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
               CONVERT(ph.firm_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
               CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.vendor_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(ph.vendor_details), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.firm_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(ph.firm_details), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(vp.company_name, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(vp.company_name), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%'))
          AND (:zonalRailway IS NULL OR :zonalRailway = '' OR :zonalRailway = 'all' OR 
               UPPER(TRIM(CONVERT(COALESCE(ph.rly_short_name, ph.rly_cd, vp.zonal_railway, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)) = UPPER(TRIM(CONVERT(:zonalRailway USING utf8mb4) COLLATE utf8mb4_unicode_ci)))
          AND (:startDate IS NULL OR :endDate IS NULL OR COALESCE(sic.created_at, swt.created_date) BETWEEN :startDate AND :endDate OR :status IN ('Open', 'Pending', 'Under Inspection'))
          AND (
               :stage = 'ALL' OR :stage IS NULL OR :stage = '' OR :stage = 'Final' OR :stage = 'Final Stage'
          )
          AND (
                :status = 'ALL' OR
                (:status = 'Open' AND (
                    UPPER(COALESCE(swt.status, '')) NOT IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED')
                    AND UPPER(COALESCE(swt.action, '')) NOT IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED')
                    AND UPPER(COALESCE(swt.job_status, '')) != 'IC_GENERATION'
                    AND UPPER(COALESCE(swt.job_status, '')) NOT LIKE '%CANCEL%'
                    AND UPPER(COALESCE(swt.action, '')) NOT LIKE '%CANCEL%'
                    AND UPPER(COALESCE(swt.status, '')) NOT LIKE '%CANCEL%'
                )) OR
                (:status = 'Under Inspection' AND (
                    swt.action IN ('INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'WITHHELD')
                    OR UPPER(COALESCE(swt.job_status, '')) IN ('INITIATED', 'PO_VERIFICATION', 'PAUSED', 'WITHHELD')
                )) OR
                (:status = 'Pending' AND (
                    UPPER(COALESCE(swt.status, '')) NOT IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED')
                    AND UPPER(COALESCE(swt.action, '')) NOT IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED')
                    AND UPPER(COALESCE(swt.job_status, '')) != 'IC_GENERATION'
                    AND UPPER(COALESCE(swt.job_status, '')) NOT LIKE '%CANCEL%'
                    AND UPPER(COALESCE(swt.action, '')) NOT LIKE '%CANCEL%'
                    AND UPPER(COALESCE(swt.status, '')) NOT LIKE '%CANCEL%'
                    AND UPPER(COALESCE(swt.job_status, '')) NOT IN ('INITIATED', 'PO_VERIFICATION', 'PAUSED', 'WITHHELD')
                    AND UPPER(COALESCE(swt.action, '')) NOT IN ('INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'WITHHELD')
                )) OR
                ((:status = 'Completed' OR :status = 'IC Issued') AND (
                    UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS'
                    OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS'
                ))
           )
        ORDER BY COALESCE(sic.created_at, swt.created_date) DESC, swt.workflow_transition_id DESC
    """, nativeQuery = true)
    List<Object[]> getSleeperInspectionCallStatusDetailsFiltered(
            @Param("stage") String stage,
            @Param("status") String status,
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);

    /**
     * Counts only (no vendor/zone filter): returns one row [underInspection, pending].
     * Same classification as getSleeperInspectionCallStatusDetailsFiltered for stage/status = ALL, but without the
     * vendor_plant / po_header / po_item / user_master joins, which are not needed for counts. Counts distinct calls.
     */
    @Query(value = """
        SELECT
            COUNT(DISTINCT CASE WHEN swt.action IN ('INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'WITHHELD')
                      OR UPPER(COALESCE(swt.job_status, '')) IN ('INITIATED', 'PO_VERIFICATION', 'PAUSED', 'WITHHELD')
                 THEN swt.request_id END) AS under_inspection,
            COUNT(DISTINCT CASE WHEN NOT (swt.action IN ('INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'WITHHELD')
                      OR UPPER(COALESCE(swt.job_status, '')) IN ('INITIATED', 'PO_VERIFICATION', 'PAUSED', 'WITHHELD'))
                 AND NOT (UPPER(COALESCE(swt.status, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED')
                      OR UPPER(COALESCE(swt.action, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED')
                      OR UPPER(COALESCE(swt.job_status, '')) = 'IC_GENERATION')
                 AND NOT (UPPER(COALESCE(swt.job_status, '')) LIKE '%CANCEL%'
                      OR UPPER(COALESCE(swt.action, '')) LIKE '%CANCEL%'
                      OR UPPER(COALESCE(swt.status, '')) LIKE '%CANCEL%'
                      OR UPPER(COALESCE(swt.job_status, '')) LIKE '%WITHDRAW%'
                      OR UPPER(COALESCE(swt.action, '')) LIKE '%WITHDRAW%'
                      OR UPPER(COALESCE(swt.status, '')) LIKE '%WITHDRAW%')
                 THEN swt.request_id END) AS pending
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        INNER JOIN sleeper_inspection_call sic ON sic.call_no = CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE swt.workflow_id = 2
          AND (:startDate IS NULL OR :endDate IS NULL OR COALESCE(sic.created_at, swt.created_date) BETWEEN :startDate AND :endDate)
    """, nativeQuery = true)
    List<Object[]> countSleeperInspectionCallStatus(
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);

    /** countSleeperInspectionCallStatus limited to one vendor's plants (plant ids from vendor_plant): exact and index-friendly,
     *  replacing the slow OR/LIKE vendor-name matching of the *Filtered variant when no zone filter is set. */
    @Query(value = """
        SELECT
            COUNT(DISTINCT CASE WHEN swt.action IN ('INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'WITHHELD')
                      OR UPPER(COALESCE(swt.job_status, '')) IN ('INITIATED', 'PO_VERIFICATION', 'PAUSED', 'WITHHELD')
                 THEN swt.request_id END) AS under_inspection,
            COUNT(DISTINCT CASE WHEN NOT (swt.action IN ('INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'WITHHELD')
                      OR UPPER(COALESCE(swt.job_status, '')) IN ('INITIATED', 'PO_VERIFICATION', 'PAUSED', 'WITHHELD'))
                 AND NOT (UPPER(COALESCE(swt.status, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED')
                      OR UPPER(COALESCE(swt.action, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED')
                      OR UPPER(COALESCE(swt.job_status, '')) = 'IC_GENERATION')
                 AND NOT (UPPER(COALESCE(swt.job_status, '')) LIKE '%CANCEL%'
                      OR UPPER(COALESCE(swt.action, '')) LIKE '%CANCEL%'
                      OR UPPER(COALESCE(swt.status, '')) LIKE '%CANCEL%'
                      OR UPPER(COALESCE(swt.job_status, '')) LIKE '%WITHDRAW%'
                      OR UPPER(COALESCE(swt.action, '')) LIKE '%WITHDRAW%'
                      OR UPPER(COALESCE(swt.status, '')) LIKE '%WITHDRAW%')
                 THEN swt.request_id END) AS pending
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        INNER JOIN sleeper_inspection_call sic ON sic.call_no = CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE swt.workflow_id = 2
          AND (:startDate IS NULL OR :endDate IS NULL OR COALESCE(sic.created_at, swt.created_date) BETWEEN :startDate AND :endDate)
          AND sic.plant_id IN (:plantIds)
    """, nativeQuery = true)
    List<Object[]> countSleeperInspectionCallStatusByPlants(
            @Param("plantIds") java.util.Collection<String> plantIds,
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);

    /**
     * Same [underInspection, pending] counts as countSleeperInspectionCallStatus, but with the vendor / zone filters
     * of getSleeperInspectionCallStatusDetailsFiltered. Only the joins the filters need (sic, vp, ph) are used, and
     * calls are counted once (DISTINCT) instead of loading every detail row just to count it in Java.
     * Pass null dates to ignore the date range.
     */
    @Query(value = """
        SELECT
            COUNT(DISTINCT CASE WHEN swt.action IN ('INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'WITHHELD')
                      OR UPPER(COALESCE(swt.job_status, '')) IN ('INITIATED', 'PO_VERIFICATION', 'PAUSED', 'WITHHELD')
                 THEN swt.request_id END) AS under_inspection,
            COUNT(DISTINCT CASE WHEN NOT (swt.action IN ('INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'WITHHELD')
                      OR UPPER(COALESCE(swt.job_status, '')) IN ('INITIATED', 'PO_VERIFICATION', 'PAUSED', 'WITHHELD'))
                 AND NOT (UPPER(COALESCE(swt.status, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED')
                      OR UPPER(COALESCE(swt.action, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED')
                      OR UPPER(COALESCE(swt.job_status, '')) = 'IC_GENERATION')
                 AND NOT (UPPER(COALESCE(swt.job_status, '')) LIKE '%CANCEL%'
                      OR UPPER(COALESCE(swt.action, '')) LIKE '%CANCEL%'
                      OR UPPER(COALESCE(swt.status, '')) LIKE '%CANCEL%'
                      OR UPPER(COALESCE(swt.job_status, '')) LIKE '%WITHDRAW%'
                      OR UPPER(COALESCE(swt.action, '')) LIKE '%WITHDRAW%'
                      OR UPPER(COALESCE(swt.status, '')) LIKE '%WITHDRAW%')
                 THEN swt.request_id END) AS pending
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        INNER JOIN sleeper_inspection_call sic ON sic.call_no = CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN vendor_plant vp ON (vp.plant_id = CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR vp.plant_id = CONVERT(REPLACE(sic.plant_id, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_header ph ON (ph.po_no = CONVERT(sic.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR ph.po_no = CONVERT(SUBSTRING_INDEX(sic.po_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        WHERE swt.workflow_id = 2
          AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR :vendorPlantCode = 'all' OR
               CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(sic.plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(swt.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(swt.plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(vp.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(vp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(ph.vendor_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
               CONVERT(ph.firm_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
               CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.vendor_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(ph.vendor_details), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.firm_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(ph.firm_details), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(vp.company_name, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(vp.company_name), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%'))
          AND (:zonalRailway IS NULL OR :zonalRailway = '' OR :zonalRailway = 'all' OR
               UPPER(TRIM(CONVERT(COALESCE(ph.rly_short_name, ph.rly_cd, vp.zonal_railway, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)) = UPPER(TRIM(CONVERT(:zonalRailway USING utf8mb4) COLLATE utf8mb4_unicode_ci)))
          AND (:startDate IS NULL OR :endDate IS NULL OR COALESCE(sic.created_at, swt.created_date) BETWEEN :startDate AND :endDate)
    """, nativeQuery = true)
    List<Object[]> countSleeperInspectionCallStatusFiltered(
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);

    /** Same as countSleeperInspectionCallStatusFiltered, filtered by the vendor's plant ids (indexed) instead of the slow name matching. */
    @Query(value = """
        SELECT
            COUNT(DISTINCT CASE WHEN swt.action IN ('INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'WITHHELD')
                      OR UPPER(COALESCE(swt.job_status, '')) IN ('INITIATED', 'PO_VERIFICATION', 'PAUSED', 'WITHHELD')
                 THEN swt.request_id END) AS under_inspection,
            COUNT(DISTINCT CASE WHEN NOT (swt.action IN ('INITIATE_CALL', 'PO_VERIFICATION', 'PAUSE', 'WITHHELD')
                      OR UPPER(COALESCE(swt.job_status, '')) IN ('INITIATED', 'PO_VERIFICATION', 'PAUSED', 'WITHHELD'))
                 AND NOT (UPPER(COALESCE(swt.status, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED')
                      OR UPPER(COALESCE(swt.action, '')) IN ('SEND_CALL_TO_IBS', 'SENT_TO_IBS', 'CLOSED', 'COMPLETED')
                      OR UPPER(COALESCE(swt.job_status, '')) = 'IC_GENERATION')
                 AND NOT (UPPER(COALESCE(swt.job_status, '')) LIKE '%CANCEL%'
                      OR UPPER(COALESCE(swt.action, '')) LIKE '%CANCEL%'
                      OR UPPER(COALESCE(swt.status, '')) LIKE '%CANCEL%'
                      OR UPPER(COALESCE(swt.job_status, '')) LIKE '%WITHDRAW%'
                      OR UPPER(COALESCE(swt.action, '')) LIKE '%WITHDRAW%'
                      OR UPPER(COALESCE(swt.status, '')) LIKE '%WITHDRAW%')
                 THEN swt.request_id END) AS pending
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        INNER JOIN sleeper_inspection_call sic ON sic.call_no = CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN vendor_plant vp ON (vp.plant_id = CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR vp.plant_id = CONVERT(REPLACE(sic.plant_id, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_header ph ON (ph.po_no = CONVERT(sic.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR ph.po_no = CONVERT(SUBSTRING_INDEX(sic.po_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        WHERE swt.workflow_id = 2
          AND sic.plant_id IN (:plantIds)
          AND (:zonalRailway IS NULL OR :zonalRailway = '' OR :zonalRailway = 'all' OR
               UPPER(TRIM(CONVERT(COALESCE(ph.rly_short_name, ph.rly_cd, vp.zonal_railway, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)) = UPPER(TRIM(CONVERT(:zonalRailway USING utf8mb4) COLLATE utf8mb4_unicode_ci)))
          AND (:startDate IS NULL OR :endDate IS NULL OR COALESCE(sic.created_at, swt.created_date) BETWEEN :startDate AND :endDate)
    """, nativeQuery = true)
    List<Object[]> countSleeperInspectionCallStatusByPlants(
            @Param("plantIds") java.util.Collection<String> plantIds,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);

    @Query(value = """
        SELECT
            COALESCE(vp.company_name, vp.plant_name, ph.vendor_details, ph.firm_details, 'N/A') AS vendorName,
            COALESCE(ph.rly_short_name, ph.rly_cd, 'N/A') AS railwayShortName,
            SUBSTRING_INDEX(sic.po_no, '/', 1) AS poNumberOnly,
            COALESCE(sic.sr_no, 'N/A') AS poSerialNumber,
            sic.call_no AS callNumber,
            COALESCE(sicd.certificate_no, CONCAT('C/', sic.call_no, '/NV')) AS icNumber,
            'Final' AS stage,
            DATE_FORMAT(COALESCE(
                (SELECT sfie2.created_at FROM sleeper_final_ic_edit sfie2
                 WHERE CONVERT(TRIM(sfie2.ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(TRIM(COALESCE(sicd.certificate_no, sic.call_no)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                 ORDER BY sfie2.id DESC LIMIT 1),
                sicd.created_on,
                swt.created_date
            ), '%Y-%m-%d') AS icIssuedDate,
            COALESCE(ph.item_cat_descr, 'PSC Mainline Sleeper') AS itemCatDescr,
            COALESCE(sicd.created_on, swt.created_date) AS rawCreatedDate,
            DATE_FORMAT(sic.created_at, '%d/%m/%Y %H:%i:%s') AS callSubmissionDateTime,
            COALESCE(
                CASE 
                    WHEN UPPER(TRIM(COALESCE(pi.uom, sfr.sleeper_type, ''))) IN ('SET', 'SETS') OR UPPER(TRIM(COALESCE(sfr.sleeper_type, ''))) LIKE '%TURNOUT%' OR UPPER(TRIM(COALESCE(sfr.sleeper_type, ''))) LIKE '%SET%' THEN 
                        COALESCE(sfr.accepted_sets_quantity, sfr.total_accepted)
                    ELSE COALESCE(sfr.total_accepted, sfr.accepted_sets_quantity)
                END,
                (SELECT fci.accepted_qty FROM final_call_inspection_header fci WHERE CONVERT(TRIM(fci.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(TRIM(sic.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci ORDER BY fci.id DESC LIMIT 1),
                (SELECT CAST(sfie.passed_installment_no AS SIGNED) FROM sleeper_final_ic_edit sfie WHERE CONVERT(TRIM(sfie.ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(TRIM(sic.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci OR CONVERT(TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(sfie.ic_number, '/', 2), '/', -1)) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(TRIM(sic.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci ORDER BY sfie.id DESC LIMIT 1),
                GREATEST(0, COALESCE(sic.total_offered, 0) - COALESCE(sic.total_rejected, 0)),
                0
            ) AS callQty,
            COALESCE(pi.uom, sfr.sleeper_type, '') AS poUom,
            DATE_FORMAT(sic.desired_inspection_date, '%d/%m/%Y') AS desiredInspectionDate
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(latest.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci AND swt.workflow_transition_id = latest.max_id
        INNER JOIN sleeper_inspection_call sic ON CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN vendor_plant vp ON (CONVERT(vp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR CONVERT(vp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(sic.plant_id, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_header ph ON (CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(SUBSTRING_INDEX(sic.po_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_item pi ON pi.po_header_id = ph.id AND (
            CONVERT(pi.item_sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR CONVERT(pi.item_sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(SUBSTRING_INDEX(sic.sr_no, '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR CONVERT(pi.item_sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(SUBSTRING_INDEX(sic.sr_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        )
        LEFT JOIN sleeper_final_result sfr ON CONVERT(TRIM(sfr.call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(TRIM(sic.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN sleeper_inspection_complete_details sicd ON CONVERT(sic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sicd.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN (SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM sleeper_final_ic_edit GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci) sfied ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.certificate_no, sic.call_no)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE swt.workflow_id = 2
          AND UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS'
          AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR :vendorPlantCode = 'all' OR
               CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(sic.plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(swt.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(swt.plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(vp.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(vp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(ph.vendor_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
               CONVERT(ph.firm_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
               CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.vendor_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(ph.vendor_details), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.firm_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(ph.firm_details), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(vp.company_name, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(vp.company_name), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%'))
          AND (:zonalRailway IS NULL OR :zonalRailway = '' OR :zonalRailway = 'all' OR 
               UPPER(TRIM(CONVERT(COALESCE(ph.rly_short_name, ph.rly_cd, vp.zonal_railway, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)) = UPPER(TRIM(CONVERT(:zonalRailway USING utf8mb4) COLLATE utf8mb4_unicode_ci)))
          AND (:startDate IS NULL OR DATE(COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date)) >= :startDate)
          AND (:endDate IS NULL OR DATE(COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date)) <= :endDate)
          AND (:limitCalls = 0 OR sic.call_no IN (:callNos))
        ORDER BY rawCreatedDate DESC
    """, nativeQuery = true)
    List<Object[]> findSleeperDownloadIcAnnexuresReportRaw(
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") java.time.LocalDate startDate,
            @Param("endDate") java.time.LocalDate endDate,
            @Param("limitCalls") int limitCalls,
            @Param("callNos") java.util.Collection<String> callNos);

    /**
     * Monthly Analysis of Units: plants (vendor_plant.plant_id) with at least one final IC issued in the range.
     * "Issued" and the IC date are defined exactly as in findSleeperDownloadIcAnnexuresReportRaw, so the plants
     * listed match the Download IC &amp; Annexures report for the same dates.
     */
    @Query(value = """
        SELECT DISTINCT vp.plant_id
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.workflow_transition_id = latest.max_id
        INNER JOIN sleeper_inspection_call sic ON CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        INNER JOIN vendor_plant vp ON (CONVERT(vp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR CONVERT(vp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(sic.plant_id, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN sleeper_inspection_complete_details sicd ON CONVERT(sic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sicd.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN (SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM sleeper_final_ic_edit GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci) sfied ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.certificate_no, sic.call_no)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE swt.workflow_id = 2
          AND UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS'
          AND DATE(COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date)) BETWEEN :startDate AND :endDate
    """, nativeQuery = true)
    List<String> findPlantIdsWithFinalIcIssued(
            @Param("startDate") java.time.LocalDate startDate,
            @Param("endDate") java.time.LocalDate endDate);

        /** Lean variant of countSleeperIcIssuedFiltered for when no vendor/zone filter is set: skips the slow vendor_plant/po_header OR-joins, which cannot change a COUNT DISTINCT. */
    @Query(value = """
        SELECT COUNT(DISTINCT swt.request_id)
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        LEFT JOIN sleeper_inspection_call sic ON sic.call_no = CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN sleeper_inspection_complete_details sicd ON sicd.call_no = CONVERT(sic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN (SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM sleeper_final_ic_edit GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci) sfied ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.certificate_no, sic.call_no)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE swt.workflow_id = 2
          AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
          AND (:startDate IS NULL OR :endDate IS NULL OR COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date, sic.created_at) BETWEEN :startDate AND :endDate)
    """, nativeQuery = true)
    Long countSleeperIcIssuedByDate(
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);

    /** countSleeperIcIssuedByDate limited to one vendor's plants (plant ids from vendor_plant): exact and index-friendly,
     *  replacing the slow OR/LIKE vendor-name matching of the *Filtered variant when no zone filter is set. */
    @Query(value = """
        SELECT COUNT(DISTINCT swt.request_id)
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        LEFT JOIN sleeper_inspection_call sic ON sic.call_no = CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN sleeper_inspection_complete_details sicd ON sicd.call_no = CONVERT(sic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN (SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM sleeper_final_ic_edit GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci) sfied ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.certificate_no, sic.call_no)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE swt.workflow_id = 2
          AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
          AND (:startDate IS NULL OR :endDate IS NULL OR COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date, sic.created_at) BETWEEN :startDate AND :endDate)
          AND sic.plant_id IN (:plantIds)
    """, nativeQuery = true)
    Long countSleeperIcIssuedByPlants(
            @Param("plantIds") java.util.Collection<String> plantIds,
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);

    /** Final ICs issued (latest workflow step SEND_CALL_TO_IBS) per PO, for the Sleeper PO Issued list. */
    @Query(value = """
        SELECT SUBSTRING_INDEX(TRIM(sic.po_no), '/', 1) AS po_no, COUNT(DISTINCT swt.request_id) AS ics
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        INNER JOIN sleeper_inspection_call sic ON sic.call_no = CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE swt.workflow_id = 2
          AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
          AND SUBSTRING_INDEX(TRIM(sic.po_no), '/', 1) IN (:poNos)
        GROUP BY SUBSTRING_INDEX(TRIM(sic.po_no), '/', 1)
    """, nativeQuery = true)
    List<Object[]> countFinalIcIssuedBySleeperPoNos(@Param("poNos") java.util.Collection<String> poNos);

    /** Picks the cheap query when neither vendor nor zone filter is set (null, blank or "all"). */
    default Long countSleeperIcIssuedSmart(String vendorPlantCode, String zonalRailway,
                                           java.time.LocalDateTime startDate, java.time.LocalDateTime endDate) {
        boolean noVendor = vendorPlantCode == null || vendorPlantCode.isBlank() || "all".equalsIgnoreCase(vendorPlantCode.trim());
        boolean noZone = zonalRailway == null || zonalRailway.isBlank() || "all".equalsIgnoreCase(zonalRailway.trim());
        return (noVendor && noZone)
                ? countSleeperIcIssuedByDate(startDate, endDate)
                : countSleeperIcIssuedFiltered(vendorPlantCode, zonalRailway, startDate, endDate);
    }

    @Query(value = """
        SELECT COUNT(DISTINCT swt.request_id)
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        LEFT JOIN sleeper_inspection_call sic ON sic.call_no = CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN vendor_plant vp ON (vp.plant_id = CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR vp.plant_id = CONVERT(REPLACE(sic.plant_id, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_header ph ON (ph.po_no = CONVERT(sic.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR ph.po_no = CONVERT(SUBSTRING_INDEX(sic.po_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN sleeper_inspection_complete_details sicd ON sicd.call_no = CONVERT(sic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN (SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM sleeper_final_ic_edit GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci) sfied ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.certificate_no, sic.call_no)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE swt.workflow_id = 2
          AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
          AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR :vendorPlantCode = 'all' OR
               CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(sic.plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(swt.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(swt.plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(vp.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(vp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(ph.vendor_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
               CONVERT(ph.firm_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
               CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.vendor_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(ph.vendor_details), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.firm_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(ph.firm_details), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(vp.company_name, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(vp.company_name), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%'))
          AND (:zonalRailway IS NULL OR :zonalRailway = '' OR :zonalRailway = 'all' OR 
               UPPER(TRIM(CONVERT(COALESCE(ph.rly_short_name, ph.rly_cd, vp.zonal_railway, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)) = UPPER(TRIM(CONVERT(:zonalRailway USING utf8mb4) COLLATE utf8mb4_unicode_ci)))
          AND (:startDate IS NULL OR :endDate IS NULL OR COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date, sic.created_at) BETWEEN :startDate AND :endDate)
    """, nativeQuery = true)
    Long countSleeperIcIssuedFiltered(
            // NOTE: when vendor and zone are both null, prefer countSleeperIcIssuedByDate (much cheaper)
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);

    /** Same as countSleeperIcIssuedFiltered, filtered by the vendor's plant ids (indexed) instead of the slow name matching. */
    @Query(value = """
        SELECT COUNT(DISTINCT swt.request_id)
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        LEFT JOIN sleeper_inspection_call sic ON sic.call_no = CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN vendor_plant vp ON (vp.plant_id = CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR vp.plant_id = CONVERT(REPLACE(sic.plant_id, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_header ph ON (ph.po_no = CONVERT(sic.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR ph.po_no = CONVERT(SUBSTRING_INDEX(sic.po_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN sleeper_inspection_complete_details sicd ON sicd.call_no = CONVERT(sic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN (SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM sleeper_final_ic_edit GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci) sfied ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.certificate_no, sic.call_no)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE swt.workflow_id = 2
          AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
          AND sic.plant_id IN (:plantIds)
          AND (:zonalRailway IS NULL OR :zonalRailway = '' OR :zonalRailway = 'all' OR 
               UPPER(TRIM(CONVERT(COALESCE(ph.rly_short_name, ph.rly_cd, vp.zonal_railway, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)) = UPPER(TRIM(CONVERT(:zonalRailway USING utf8mb4) COLLATE utf8mb4_unicode_ci)))
          AND (:startDate IS NULL OR :endDate IS NULL OR COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date, sic.created_at) BETWEEN :startDate AND :endDate)
    """, nativeQuery = true)
    Long countSleeperIcIssuedByPlants(
            // NOTE: when vendor and zone are both null, prefer countSleeperIcIssuedByDate (much cheaper)
            @Param("plantIds") java.util.Collection<String> plantIds,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);

    @Query(value = """
        SELECT COUNT(DISTINCT swt.request_id)
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        LEFT JOIN sleeper_inspection_call sic ON swt.request_id COLLATE utf8mb4_unicode_ci = sic.call_no COLLATE utf8mb4_unicode_ci
        LEFT JOIN sleeper_inspection_complete_details sicd ON sic.call_no COLLATE utf8mb4_unicode_ci = sicd.call_no COLLATE utf8mb4_unicode_ci
        WHERE swt.workflow_id = 2
          AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
          AND (sic.plant_id IN (:plantIds) OR REPLACE(COALESCE(sic.plant_id, ''), ':', '') IN (:plantIds)
               OR swt.plant_id IN (:plantIds) OR REPLACE(COALESCE(swt.plant_id, ''), ':', '') IN (:plantIds))
    """, nativeQuery = true)
    Long countSleeperIcIssuedByPlantIds(@Param("plantIds") java.util.Collection<String> plantIds);

    @Query(value = """
        SELECT COUNT(DISTINCT swt.request_id)
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON swt.request_id = latest.request_id AND swt.workflow_transition_id = latest.max_id
        WHERE swt.workflow_id = 2
          AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
    """, nativeQuery = true)
    Long countAllSleeperIcIssued();

    List<SleeperWorkflowTransaction> findByRequestIdIn(java.util.Collection<String> requestIds);

    @Query("""
    SELECT t FROM SleeperWorkflowTransaction t
    WHERE t.workflowTransitionId IN (
        SELECT MAX(t2.workflowTransitionId)
        FROM SleeperWorkflowTransaction t2
        GROUP BY t2.requestId
    )
    AND (UPPER(t.status) = 'CANCELLED' OR UPPER(COALESCE(t.jobStatus, '')) = 'CANCELLED' OR UPPER(COALESCE(t.action, '')) = 'CANCEL')
    AND (:plantId IS NULL OR :plantId = '' OR t.plantId = :plantId OR REPLACE(COALESCE(t.plantId, ''), ':', '') = REPLACE(:plantId, ':', ''))
    AND (:vendorCode IS NULL OR :vendorCode = '' OR t.vendorCode = :vendorCode OR REPLACE(COALESCE(t.vendorCode, ''), ':', '') = REPLACE(:vendorCode, ':', ''))
    ORDER BY t.workflowTransitionId DESC
    """)
    List<SleeperWorkflowTransaction> findLatestCancelledTransactions(
            @Param("plantId") String plantId,
            @Param("vendorCode") String vendorCode);

    /** IC already generated / signed / sent to IBS for this call? (IC number must not change after that) */
    @org.springframework.data.jpa.repository.Query("SELECT COUNT(w) FROM SleeperWorkflowTransaction w WHERE w.requestId = :requestId AND UPPER(w.action) IN "
            + "('GENERATE_IC', 'IC_GENERATION', 'DSC_SIGN_IC', 'DSC_SIGN', 'IC_ISSUE', 'ISSUE_IC', 'SEND_CALL_TO_IBS')")
    long countIcIssuedActions(@org.springframework.data.repository.query.Param("requestId") String requestId);

    /** Number of workflow rows of this request whose action (case-insensitive) is one of the given upper-case actions. */
    @org.springframework.data.jpa.repository.Query("SELECT COUNT(w) FROM SleeperWorkflowTransaction w WHERE w.requestId = :requestId "
            + "AND UPPER(w.action) IN :actions")
    long countByRequestIdAndActionIn(@org.springframework.data.repository.query.Param("requestId") String requestId,
                                     @org.springframework.data.repository.query.Param("actions") java.util.Collection<String> actions);

    /** Users the call was assigned to, latest first (first entry = IE handling the call now). */
    @org.springframework.data.jpa.repository.Query("SELECT w.assignedToUser FROM SleeperWorkflowTransaction w WHERE w.requestId = :requestId "
            + "AND w.assignedToUser IS NOT NULL ORDER BY w.workflowTransitionId DESC")
    java.util.List<Number> findAssignedUsersLatestFirst(@org.springframework.data.repository.query.Param("requestId") String requestId);

    /**
     * Download IC & Annexures (Sleeper) - light list for paging: same issued-IC rule and filters as
     * findSleeperDownloadIcAnnexuresReportRaw, but only cheap columns. Row:
     * [callNo, certificateNo, vendorName, poNo, poSerialNo, stage, itemCatDescr, callCreatedAt, sortDate, icDate]
     */
    @Query(value = """
        SELECT DISTINCT
            sic.call_no,
            COALESCE(sicd.certificate_no, CONCAT('C/', sic.call_no, '/NV')),
            COALESCE(vp.company_name, vp.plant_name, ph.vendor_details, ph.firm_details, 'N/A'),
            SUBSTRING_INDEX(sic.po_no, '/', 1),
            COALESCE(sic.sr_no, 'N/A'),
            'Final',
            COALESCE(ph.item_cat_descr, 'PSC Mainline Sleeper'),
            DATE_FORMAT(sic.created_at, '%Y-%m-%d %H:%i:%s'),
            COALESCE(sicd.created_on, swt.created_date),
            DATE_FORMAT(COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date), '%Y-%m-%d')
        FROM sleeper_workflow_transaction swt
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(latest.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci AND swt.workflow_transition_id = latest.max_id
        INNER JOIN sleeper_inspection_call sic ON CONVERT(swt.request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN vendor_plant vp ON (CONVERT(vp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR CONVERT(vp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(sic.plant_id, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_header ph ON (CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(SUBSTRING_INDEX(sic.po_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_item pi ON pi.po_header_id = ph.id AND (
            CONVERT(pi.item_sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR CONVERT(pi.item_sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(SUBSTRING_INDEX(sic.sr_no, '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR CONVERT(pi.item_sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(SUBSTRING_INDEX(sic.sr_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        )
        LEFT JOIN sleeper_final_result sfr ON CONVERT(TRIM(sfr.call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(TRIM(sic.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN sleeper_inspection_complete_details sicd ON CONVERT(sic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sicd.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN (SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt FROM sleeper_final_ic_edit GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci) sfied ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.certificate_no, sic.call_no)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE swt.workflow_id = 2
          AND UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS'
          AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR :vendorPlantCode = 'all' OR
               CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(sic.plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(swt.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(swt.plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(vp.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(vp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(ph.vendor_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
               CONVERT(ph.firm_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
               CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.vendor_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(ph.vendor_details), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.firm_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(ph.firm_details), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(vp.company_name, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(vp.company_name), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%'))
          AND (:zonalRailway IS NULL OR :zonalRailway = '' OR :zonalRailway = 'all' OR 
               UPPER(TRIM(CONVERT(COALESCE(ph.rly_short_name, ph.rly_cd, vp.zonal_railway, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)) = UPPER(TRIM(CONVERT(:zonalRailway USING utf8mb4) COLLATE utf8mb4_unicode_ci)))
          AND (:startDate IS NULL OR DATE(COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date)) >= :startDate)
          AND (:endDate IS NULL OR DATE(COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date)) <= :endDate)
        """, nativeQuery = true)
    List<Object[]> findSleeperDownloadIcAnnexuresKeys(
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") java.time.LocalDate startDate,
            @Param("endDate") java.time.LocalDate endDate);

    // ─────────────────────────────────────────────────────────────────────────
    //  Fast module-wise queries (RM inventory / IE verification).
    //  "Latest row per request" is computed once in a derived table joined back,
    //  instead of a correlated IN (SELECT MAX ...) that MySQL re-evaluates.
    //  Backed by index idx_swt_module_request_id (module_id, request_id, workflow_transition_id).
    // ─────────────────────────────────────────────────────────────────────────

    String PENDING_PLANT_FILTER = """
          AND (
              :plantId IS NULL OR :plantId = ''
              OR t.plant_id IS NULL OR t.plant_id = ''
              OR LOWER(t.plant_id) LIKE LOWER(CONCAT('%', :plantId, '%'))
              OR LOWER(:plantId) LIKE LOWER(CONCAT('%', t.plant_id, '%'))
              OR REPLACE(LOWER(t.plant_id), ':', '') = REPLACE(LOWER(:plantId), ':', '')
          )
    """;

    String PENDING_FROM = """
        FROM sleeper_workflow_transaction t
        JOIN (
            SELECT MAX(x.workflow_transition_id) AS id
            FROM sleeper_workflow_transaction x
            WHERE x.module_id = :moduleId
            GROUP BY x.request_id
        ) latest ON latest.id = t.workflow_transition_id
        WHERE UPPER(t.status) IN ('CREATED', 'PENDING', 'IN-PROGRESS', 'RESUBMITTED')
          AND (t.next_role IS NULL OR UPPER(t.next_role) = UPPER(:roleName))
    """;

    @Query(value = "SELECT t.* " + PENDING_FROM + PENDING_PLANT_FILTER + " ORDER BY t.workflow_transition_id DESC",
           countQuery = "SELECT COUNT(*) " + PENDING_FROM + PENDING_PLANT_FILTER,
           nativeQuery = true)
    Page<SleeperWorkflowTransaction> findLatestPendingByModulePaged(
            @Param("roleName") String roleName,
            @Param("moduleId") Integer moduleId,
            @Param("plantId") String plantId,
            Pageable pageable);

    String COMPLETED_FROM = """
        FROM sleeper_workflow_transaction t
        JOIN (
            SELECT MAX(x.workflow_transition_id) AS id
            FROM sleeper_workflow_transaction x
            WHERE x.module_id = :moduleId
            GROUP BY x.request_id
        ) latest ON latest.id = t.workflow_transition_id
        WHERE t.status = 'Completed'
          AND (:plantId IS NULL OR :plantId = '' OR t.plant_id = :plantId
               OR REPLACE(COALESCE(t.plant_id, ''), ':', '') = REPLACE(:plantId, ':', ''))
    """;

    @Query(value = "SELECT t.* " + COMPLETED_FROM + " ORDER BY t.workflow_transition_id DESC",
           countQuery = "SELECT COUNT(*) " + COMPLETED_FROM,
           nativeQuery = true)
    Page<SleeperWorkflowTransaction> findLatestCompletedByModulePaged(
            @Param("moduleId") Integer moduleId,
            @Param("plantId") String plantId,
            Pageable pageable);

    /** Pending IE count for many modules in ONE query. Rows: [module_id, count]. */
    @Query(value = """
        SELECT t.module_id, COUNT(*)
        FROM sleeper_workflow_transaction t
        JOIN (
            SELECT MAX(x.workflow_transition_id) AS id
            FROM sleeper_workflow_transaction x
            WHERE x.module_id IN (:moduleIds)
            GROUP BY x.module_id, x.request_id
        ) latest ON latest.id = t.workflow_transition_id
        WHERE UPPER(t.status) IN ('CREATED', 'PENDING', 'IN-PROGRESS', 'RESUBMITTED')
          AND (t.next_role IS NULL OR UPPER(t.next_role) = 'IE')
    """ + PENDING_PLANT_FILTER + " GROUP BY t.module_id", nativeQuery = true)
    List<Object[]> countLatestPendingForIeByModules(
            @Param("moduleIds") Collection<Long> moduleIds,
            @Param("plantId") String plantId);

    String RM_STOCK_PLANT_FILTER = """
         (:plantId IS NULL OR (plant_id <> '' AND (
              LOWER(plant_id) LIKE LOWER(CONCAT('%', :plantId, '%'))
              OR LOWER(:plantId) LIKE LOWER(CONCAT('%', REPLACE(plant_id, ':', ''), '%')))))
    """;

    /** Received stock for all 6 RM materials in ONE query. Rows: [material_key, sum]. */
    @Query(value =
        "SELECT 'cement' AS k, COALESCE(SUM(total_qty_received), 0) FROM cement_receipt WHERE " + RM_STOCK_PLANT_FILTER +
        " UNION ALL SELECT 'hts', COALESCE(SUM(total_qty_received), 0) FROM hts_wire WHERE " + RM_STOCK_PLANT_FILTER +
        " UNION ALL SELECT 'aggregate', COALESCE(SUM(total_qty_received), 0) FROM aggregates_inventory WHERE " + RM_STOCK_PLANT_FILTER +
        " UNION ALL SELECT 'sgci', COALESCE(SUM(total_qty_received), 0) FROM sgci_insert_inventory WHERE " + RM_STOCK_PLANT_FILTER +
        " UNION ALL SELECT 'dowel', COALESCE(SUM(total_qty_received), 0) FROM dowel_inventory WHERE " + RM_STOCK_PLANT_FILTER +
        " UNION ALL SELECT 'admixture', COALESCE(SUM(total_quantity), 0) FROM admixture_inventory WHERE " + RM_STOCK_PLANT_FILTER,
        nativeQuery = true)
    List<Object[]> sumRmReceivedStock(@Param("plantId") String plantId);
}
