package com.sarthi.Sleeper.repository.FinalInspectionRepository;

import com.sarthi.Sleeper.entity.FinalInspection.InspectionTestResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface InspectionTestResultRepository extends JpaRepository<InspectionTestResult, Long> {
   /* @Query("""
        SELECT COUNT(DISTINCT r.sleeperId)
        FROM InspectionTestResult r
        JOIN r.testHeader h
        WHERE h.batchId = :batchId
    """)
    Long countTestedSleepers(@Param("batchId") Long batchId);*/

  @Query("""
          SELECT r
          FROM InspectionTestResult r
          JOIN r.testHeader h
          WHERE h.batchId = :batchId
          """)
  List<InspectionTestResult> findByBatchId(Long batchId);

  /*  @Query("""
SELECT COUNT(DISTINCT r.sleeperId)
FROM InspectionTestResult r
JOIN r.testHeader h
WHERE h.batchId = :batchId
AND h.module.id = :moduleId
""")
    Long countTestedSleepers(Long batchId, Long moduleId);
*/
/*  @Query("""
          SELECT COUNT(DISTINCT r.sleeperId)
          FROM InspectionTestResult r
          JOIN r.testHeader h
          WHERE h.batchId = :batchId
          AND h.module.id = :moduleId
          AND r.active = true            
          AND r.result <> 'PENDING'      
          """)
  Long countTestedSleepers(Long batchId, Long moduleId);*/

    @Query(value = """
       SELECT COUNT(DISTINCT COALESCE(CAST(r.sleeper_id AS CHAR), NULLIF(TRIM(r.sleeper_no), '')))
       FROM inspection_test_result r
       JOIN inspection_test_header h ON r.test_header_id = h.id
       WHERE h.batch_id = :batchId
       AND (COALESCE(r.module_id, h.module_id) = :moduleId OR :moduleId IS NULL)
       AND (r.active = 1 OR r.active IS TRUE OR r.active IS NULL)
       AND (r.active != 0 AND r.active IS NOT FALSE)
       AND UPPER(TRIM(COALESCE(r.result, ''))) NOT IN ('PENDING', '')
       """, nativeQuery = true)
    Long countTestedSleepers(
            @Param("batchId") Long batchId,
            @Param("moduleId") Long moduleId
    );


    @Query(value = """
       SELECT h.batch_id, COUNT(DISTINCT COALESCE(CAST(r.sleeper_id AS CHAR), NULLIF(TRIM(r.sleeper_no), '')))
       FROM inspection_test_result r
       JOIN inspection_test_header h ON r.test_header_id = h.id
       WHERE h.batch_id IN :batchIds
       AND (COALESCE(r.module_id, h.module_id) = :moduleId OR :moduleId IS NULL)
       AND (r.active = 1 OR r.active IS TRUE OR r.active IS NULL)
       AND (r.active != 0 AND r.active IS NOT FALSE)
       AND UPPER(TRIM(COALESCE(r.result, ''))) NOT IN ('PENDING', '')
       GROUP BY h.batch_id
       """, nativeQuery = true)
    List<Object[]> countTestedSleepersByBatchIds(
            @Param("batchIds") List<Long> batchIds,
            @Param("moduleId") Long moduleId
    );

    @Query(value = """
       SELECT h.batch_id,
              COALESCE(CAST(r.sleeper_id AS CHAR), NULLIF(TRIM(r.sleeper_no), ''), CAST(r.id AS CHAR)) AS sleeper_key,
              r.result,
              COALESCE(r.module_id, h.module_id) AS mod_id
       FROM inspection_test_result r
       JOIN inspection_test_header h ON r.test_header_id = h.id
       WHERE h.batch_id IN :batchIds
         AND (COALESCE(r.module_id, h.module_id) = :moduleId OR :moduleId IS NULL)
         AND (r.active = 1 OR r.active IS TRUE OR r.active IS NULL)
         AND (r.active != 0 AND r.active IS NOT FALSE)
         AND UPPER(TRIM(COALESCE(r.result, ''))) NOT IN ('PENDING', '')
       """, nativeQuery = true)
    List<Object[]> findTestedSleepersNative(
            @Param("batchIds") java.util.Collection<Long> batchIds,
            @Param("moduleId") Long moduleId
    );

  @Query("""
          SELECT r
          FROM InspectionTestResult r
          JOIN FETCH r.testHeader h
          LEFT JOIN FETCH h.module
          WHERE h.batchId IN :batchIds
          AND (r.active = true OR r.active IS NULL)
          """)
  List<InspectionTestResult> findAllResultsByBatchIds(@Param("batchIds") java.util.Collection<Long> batchIds);


  @Query("""
          SELECT COUNT(r) > 0
          FROM InspectionTestResult r
          WHERE r.testHeader.batchId = :batchId
          AND (r.moduleId = :moduleId OR r.testHeader.module.id = :moduleId)
          AND r.sleeperId = :sleeperId
          """)
  boolean existsByBatchIdAndModuleIdAndSleeperId(
          @Param("batchId") Long batchId,
          @Param("moduleId") Long moduleId,
          @Param("sleeperId") Long sleeperId);

  List<InspectionTestResult> findByTestHeader_BatchIdAndModuleId(Long batchId, Long moduleId);

  @Query("""
          SELECT r FROM InspectionTestResult r
          JOIN r.testHeader h
          WHERE h.batchId = :batchId
          AND (r.moduleId = :moduleId OR h.module.id = :moduleId)
          AND r.active = true
          """)
  List<InspectionTestResult> findByTestHeader_BatchIdAndModuleIdAndActiveTrue(
          @Param("batchId") Long batchId,
          @Param("moduleId") Long moduleId);

  @Query("""
          SELECT r FROM InspectionTestResult r
          JOIN r.testHeader h
          WHERE h.batchId = :batchId
          AND (r.moduleId IN :moduleIds OR h.module.id IN :moduleIds)
          AND r.active = true
          """)
  List<InspectionTestResult> findByTestHeader_BatchIdAndModuleIdInAndActiveTrue(
          @Param("batchId") Long batchId,
          @Param("moduleIds") List<Long> moduleIds);

  List<InspectionTestResult> findByTestHeader_BatchIdAndResultAndActiveTrue(Long batchId, String rejected);

  @Query("""
          SELECT r FROM InspectionTestResult r
          JOIN r.testHeader h
          WHERE h.batchId = :batchId
          AND r.active = true
          """)
  List<InspectionTestResult> findByTestHeader_BatchIdAndActiveTrue(@Param("batchId") Long batchId);

  // List<InspectionTestResult> findByBatchIdAndModuleIdAndSleeperIdAndActiveTrue(Long batchId, Long moduleId, Long sleeperId);

  List<InspectionTestResult> findByTestHeader_BatchIdAndModuleIdAndSleeperIdAndActiveTrue(
          Long batchId,
          Long moduleId,
          Long sleeperId
  );

  @Query(value = "SELECT COUNT(id) FROM inspection_test_result WHERE result = 'REJECTED' AND active = 1", nativeQuery = true)
  Long getTotalRejectedCount();

  @Query(value = """
SELECT COUNT(r.id)
FROM inspection_test_result r
JOIN inspection_test_header h ON h.id = r.test_header_id
JOIN production_declaration pd ON pd.id = h.batch_id
WHERE r.result = 'REJECTED'
  AND r.active = 1
  AND pd.plant_id = :plantId
""", nativeQuery = true)
  Long getTotalRejectedCountByPlantId(@Param("plantId") String plantId);

  @Query(value = """
SELECT COUNT(r.id)
FROM inspection_test_result r
JOIN inspection_test_header h ON h.id = r.test_header_id
JOIN production_declaration pd ON pd.id = h.batch_id
WHERE r.result = 'REJECTED'
  AND r.active = 1
  AND pd.plant_id IN :plantIds
""", nativeQuery = true)
  Long getTotalRejectedCountByPlantIds(@Param("plantIds") java.util.Collection<String> plantIds);
/*
  @Query(value = """
SELECT vp.plant_id,
       COALESCE(COUNT(d.id), 0)
FROM vendor_plant vp
LEFT JOIN demoulding_inspection di 
    ON di.plant_id COLLATE utf8mb4_unicode_ci = vp.plant_id
    AND di.created_date BETWEEN :startDate AND :endDate
LEFT JOIN demoulding_defective_sleepers d 
    ON d.inspection_id = di.id
GROUP BY vp.plant_id
""", nativeQuery = true)
  List<Object[]> getProcessRejection(
          @Param("startDate") LocalDateTime startDate,
          @Param("endDate") LocalDateTime endDate);
*/

    /**
     * Monthly Analysis of Units: process (demoulding) rejections per plant for two windows in one pass.
     * Row: plant_id, FY count, selected-period count. A defect counts when it has a visual or dimensional reason.
     */
    @Query(value = """
SELECT
    vp.plant_id,
    SUM(CASE WHEN di.created_date BETWEEN :fyStart AND :fyEnd THEN 1 ELSE 0 END) AS fy_process,
    SUM(CASE WHEN di.created_date BETWEEN :periodStart AND :periodEnd THEN 1 ELSE 0 END) AS period_process
FROM (SELECT DISTINCT plant_id FROM vendor_plant) vp
JOIN demoulding_inspection di
    ON di.plant_id COLLATE utf8mb4_unicode_ci = vp.plant_id
    AND di.created_date BETWEEN :fromDate AND :toDate
JOIN demoulding_defective_sleepers d
    ON d.inspection_id = di.id
WHERE TRIM(COALESCE(d.visual_reason, '')) <> ''
   OR TRIM(COALESCE(d.dim_reason, '')) <> ''
GROUP BY vp.plant_id
""", nativeQuery = true)
    List<Object[]> getProcessRejection(
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            @Param("fyStart") LocalDateTime fyStart,
            @Param("fyEnd") LocalDateTime fyEnd,
            @Param("periodStart") LocalDateTime periodStart,
            @Param("periodEnd") LocalDateTime periodEnd);


  /**
   * Monthly Analysis of Units: final-inspection rejected sleepers per plant for two windows in one pass.
   * Row: plant_id, FY count, selected-period count (distinct batch + sleeper).
   */
  @Query(value = """
SELECT
    pd.plant_id,
    COUNT(DISTINCT CASE WHEN h.created_date BETWEEN :fyStart AND :fyEnd
                        THEN CONCAT(h.batch_id, '-', r.sleeper_id) END) AS fy_final,
    COUNT(DISTINCT CASE WHEN h.created_date BETWEEN :periodStart AND :periodEnd
                        THEN CONCAT(h.batch_id, '-', r.sleeper_id) END) AS period_final
FROM production_declaration pd

JOIN inspection_test_header h
    ON h.batch_id = pd.id
    AND h.created_date BETWEEN :fromDate AND :toDate

JOIN inspection_test_result r
    ON r.test_header_id = h.id
    AND r.result = 'REJECTED'
    AND r.active = true

GROUP BY pd.plant_id
""", nativeQuery = true)
  List<Object[]> getFinalRejection(
          @Param("fromDate") LocalDateTime fromDate,
          @Param("toDate") LocalDateTime toDate,
          @Param("fyStart") LocalDateTime fyStart,
          @Param("fyEnd") LocalDateTime fyEnd,
          @Param("periodStart") LocalDateTime periodStart,
          @Param("periodEnd") LocalDateTime periodEnd);

    @Query(value = """
        SELECT pd.batch_number,
               itr.sleeper_no,
               itr.sleeper_id,
               itr.rejection_reason,
               COALESCE(itr.module_id, ith.module_id) AS mod_id,
               pd.casting_date,
               itr.id,
               itr.active
        FROM inspection_test_result itr
        JOIN inspection_test_header ith ON itr.test_header_id = ith.id
        JOIN production_declaration pd ON ith.batch_id = pd.id
        WHERE pd.batch_number IN (:batchNos)
          AND UPPER(TRIM(COALESCE(itr.result, ''))) = 'REJECTED'
        ORDER BY itr.id DESC
        """, nativeQuery = true)
    List<Object[]> findRejectionDetailsByBatchNumbers(@Param("batchNos") java.util.Collection<String> batchNos);
}