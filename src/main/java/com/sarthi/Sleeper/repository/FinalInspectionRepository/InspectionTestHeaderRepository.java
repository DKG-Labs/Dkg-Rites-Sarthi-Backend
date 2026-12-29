package com.sarthi.Sleeper.repository.FinalInspectionRepository;

import com.sarthi.Sleeper.dto.SleeperDashboardDtos.FinalInspectionProjection;
import com.sarthi.Sleeper.entity.FinalInspection.InspectionTestHeader;
import com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCallBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface InspectionTestHeaderRepository extends JpaRepository<InspectionTestHeader, Long> {
    @Query("""
            SELECT h
            FROM InspectionTestHeader h
            WHERE h.batchId = :batchId
            AND h.module.id = :moduleId
            """)
    InspectionTestHeader findByBatchIdAndModuleId(Long batchId, Long moduleId);

    @Query("""
            SELECT h
            FROM InspectionTestHeader h
            WHERE h.batchId = :batchId
            AND h.module.id = :moduleId
            ORDER BY h.id DESC
            """)
    List<InspectionTestHeader> findHeadersByBatchIdAndModuleIdOrderByIdDesc(@Param("batchId") Long batchId, @Param("moduleId") Long moduleId);

    default InspectionTestHeader findTopByBatchIdAndModuleIdOrderByIdDesc(Long batchId, Long moduleId) {
        List<InspectionTestHeader> list = findHeadersByBatchIdAndModuleIdOrderByIdDesc(batchId, moduleId);
        return (list != null && !list.isEmpty()) ? list.get(0) : null;
    }

    @Query("""
            SELECT h.batchId, MAX(h.testDate)
            FROM InspectionTestHeader h
            LEFT JOIN h.module m
            WHERE h.batchId IN :batchIds
            AND (m.id = :moduleId OR :moduleId IS NULL)
            GROUP BY h.batchId
            """)
    List<Object[]> findLatestTestDatesByBatchIdsAndModuleId(
            @Param("batchIds") List<Long> batchIds,
            @Param("moduleId") Long moduleId
    );

    @Query("""
            SELECT h.batchId, MAX(h.testDate),
                   CASE WHEN SUM(CASE WHEN LOWER(h.status) = 'completed' THEN 1 ELSE 0 END) > 0 THEN 'Completed' ELSE MAX(h.status) END
            FROM InspectionTestHeader h
            LEFT JOIN h.module m
            WHERE h.batchId IN :batchIds
            AND (m.id = :moduleId OR :moduleId IS NULL)
            GROUP BY h.batchId
            """)
    List<Object[]> findLatestTestDatesAndStatusesByBatchIdsAndModuleId(
            @Param("batchIds") List<Long> batchIds,
            @Param("moduleId") Long moduleId
    );

    @Query("""
             SELECT h.batchId
             FROM InspectionTestHeader h
             WHERE h.status='Completed'
             GROUP BY h.batchId
             HAVING COUNT(DISTINCT h.module.id)=3
            """)
    List<Long> findCompletedBatchIds();

    @Query("""
             SELECT h.batchId
             FROM InspectionTestHeader h
             WHERE UPPER(h.status) = 'COMPLETED'
             AND (
                 h.batchId IN (
                     SELECT c.declaration.id
                     FROM ProductionBenchGroup b
                     JOIN b.chamber c
                     WHERE (c.declaration.createdBy = :userId OR :userId = 0)
                       AND (:sleeperType IS NULL OR :sleeperType = '' OR UPPER(TRIM(b.sleeperType)) = UPPER(TRIM(:sleeperType)))
                 )
                 OR h.batchId IN (
                     SELECT g.declaration.id
                     FROM ProductionLongLineGang g
                     WHERE (g.declaration.createdBy = :userId OR :userId = 0)
                       AND (:sleeperType IS NULL OR :sleeperType = '' OR UPPER(TRIM(g.sleeperType)) = UPPER(TRIM(:sleeperType)))
                 )
             )
             GROUP BY h.batchId
             HAVING COUNT(DISTINCT h.module.id) = 3
            """)
    List<Long> findCompletedBatchIdsBySleeperTypeAndUserId(@Param("sleeperType") String sleeperType, @Param("userId") Long userId);

    @Query("""
             SELECT h.batchId
             FROM InspectionTestHeader h
             WHERE UPPER(h.status) = 'COMPLETED'
             AND (
                 h.batchId IN (
                     SELECT c.declaration.id
                     FROM ProductionBenchGroup b
                     JOIN b.chamber c
                     WHERE (c.declaration.createdBy = :userId OR :userId = 0 
                            OR c.declaration.vendorCode = :vendorCode 
                            OR c.declaration.vendorCode = :vendorCodeClean
                            OR c.declaration.vendorCode = CONCAT(':', :vendorCodeClean)
                            OR REPLACE(c.declaration.vendorCode, ':', '') = :vendorCodeClean)
                       AND (:sleeperType IS NULL OR :sleeperType = '' 
                            OR UPPER(TRIM(b.sleeperType)) = UPPER(TRIM(:sleeperType))
                            OR UPPER(TRIM(REPLACE(b.sleeperType, ' ', ''))) = UPPER(TRIM(REPLACE(:sleeperType, ' ', ''))))
                 )
                 OR h.batchId IN (
                     SELECT g.declaration.id
                     FROM ProductionLongLineGang g
                     WHERE (g.declaration.createdBy = :userId OR :userId = 0 
                            OR g.declaration.vendorCode = :vendorCode 
                            OR g.declaration.vendorCode = :vendorCodeClean
                            OR g.declaration.vendorCode = CONCAT(':', :vendorCodeClean)
                            OR REPLACE(g.declaration.vendorCode, ':', '') = :vendorCodeClean)
                       AND (:sleeperType IS NULL OR :sleeperType = '' 
                            OR UPPER(TRIM(g.sleeperType)) = UPPER(TRIM(:sleeperType))
                            OR UPPER(TRIM(REPLACE(g.sleeperType, ' ', ''))) = UPPER(TRIM(REPLACE(:sleeperType, ' ', ''))))
                 )
             )
             GROUP BY h.batchId
             HAVING COUNT(DISTINCT h.module.id) = 3
            """)
    List<Long> findCompletedBatchIdsBySleeperTypeAndVendor(
            @Param("sleeperType") String sleeperType,
            @Param("userId") Long userId,
            @Param("vendorCode") String vendorCode,
            @Param("vendorCodeClean") String vendorCodeClean);

    @Query("""
             SELECT DISTINCT COALESCE(b.sleeperType, g.sleeperType)
             FROM ProductionDeclaration d
             LEFT JOIN d.chambers c
             LEFT JOIN c.benchGroups b
             LEFT JOIN d.gangs g
             WHERE (d.createdBy = :userId OR :userId = 0)
             AND (b.sleeperType IS NOT NULL OR g.sleeperType IS NOT NULL)
             AND (b.sleeperType <> '' OR g.sleeperType <> '')
             AND d.id IN (
                 SELECT h.batchId
                 FROM InspectionTestHeader h
                 WHERE UPPER(h.status) = 'COMPLETED'
                 GROUP BY h.batchId
                 HAVING COUNT(DISTINCT h.module.id) = 3
             )
            """)
    List<String> findDistinctSleeperTypesByUserId(@Param("userId") Long userId);

    @Query("""
             SELECT DISTINCT COALESCE(b.sleeperType, g.sleeperType)
             FROM ProductionDeclaration d
             LEFT JOIN d.chambers c
             LEFT JOIN c.benchGroups b
             LEFT JOIN d.gangs g
             WHERE (d.createdBy = :userId OR :userId = 0 
                    OR d.vendorCode = :vendorCode 
                    OR d.vendorCode = :vendorCodeClean
                    OR d.vendorCode = CONCAT(':', :vendorCodeClean)
                    OR REPLACE(d.vendorCode, ':', '') = :vendorCodeClean)
             AND (b.sleeperType IS NOT NULL OR g.sleeperType IS NOT NULL)
             AND (b.sleeperType <> '' OR g.sleeperType <> '')
             AND d.id IN (
                 SELECT h.batchId
                 FROM InspectionTestHeader h
                 WHERE UPPER(h.status) = 'COMPLETED'
                 GROUP BY h.batchId
                 HAVING COUNT(DISTINCT h.module.id) = 3
             )
            """)
    List<String> findDistinctSleeperTypesByVendor(
            @Param("userId") Long userId,
            @Param("vendorCode") String vendorCode,
            @Param("vendorCodeClean") String vendorCodeClean);

    @Query(value = """
                SELECT
                    MAX(ith.test_date) AS testDate,
                    COUNT(itr.id) AS rejectedCount
                FROM inspection_test_header ith
                JOIN inspection_test_result itr
                     ON ith.id = itr.test_header_id
                WHERE ith.batch_id = :batchId
                  AND itr.result = 'REJECTED'
                  AND itr.active = 1
            """, nativeQuery = true)
    FinalInspectionProjection getFinalInspectionData(Long batchId);

    @Query("""
                SELECT b
                FROM SleeperInspectionCallBatch b
                JOIN b.inspectionCall c
                WHERE c.callNo = :callNo
            """)
    List<SleeperInspectionCallBatch> getBatchesByCallNo(String callNo);
    /*
     * 
     * @Query(value = """
     * 
     * SELECT
     * defects.defect_name,
     * COUNT(*) AS defect_count
     * 
     * FROM (
     * 
     * 
     * 
     * SELECT
     * dds.visual_reason AS defect_name
     * 
     * FROM demoulding_defective_sleepers dds
     * 
     * INNER JOIN demoulding_inspection di
     * ON di.id = dds.inspection_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.batch_number COLLATE utf8mb4_unicode_ci = di.batch_no COLLATE
     * utf8mb4_unicode_ci
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * AND pd.plant_id = :plantId
     * 
     * 
     * 
     * AND EXISTS (
     * 
     * SELECT 1
     * 
     * FROM inspection_test_header ith
     * 
     * WHERE ith.batch_id = pd.id
     * AND ith.module_id IN (1,2,3)
     * 
     * GROUP BY ith.batch_id
     * 
     * HAVING COUNT(DISTINCT ith.module_id) = 3
     * )
     * 
     * AND dds.visual_reason IS NOT NULL
     * AND dds.visual_reason <> ''
     * 
     * UNION ALL
     * 
     * 
     * 
     * SELECT
     * dds.dim_reason AS defect_name
     * 
     * FROM demoulding_defective_sleepers dds
     * 
     * INNER JOIN demoulding_inspection di
     * ON di.id = dds.inspection_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.batch_number COLLATE utf8mb4_unicode_ci = di.batch_no COLLATE
     * utf8mb4_unicode_ci
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * AND pd.plant_id = :plantId
     * 
     * 
     * 
     * AND EXISTS (
     * 
     * SELECT 1
     * 
     * FROM inspection_test_header ith
     * 
     * WHERE ith.batch_id = pd.id
     * AND ith.module_id IN (1,2,3)
     * 
     * GROUP BY ith.batch_id
     * 
     * HAVING COUNT(DISTINCT ith.module_id) = 3
     * )
     * 
     * AND dds.dim_reason IS NOT NULL
     * AND dds.dim_reason <> ''
     * 
     * UNION ALL
     * 
     * 
     * 
     * SELECT
     * itr.rejection_reason AS defect_name
     * 
     * FROM inspection_test_result itr
     * 
     * INNER JOIN inspection_test_header ith
     * ON ith.id = itr.test_header_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.id = ith.batch_id
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * AND pd.plant_id = :plantId
     * 
     * AND itr.module_id = 1
     * AND itr.result = 'REJECTED'
     * 
     * 
     * 
     * AND EXISTS (
     * 
     * SELECT 1
     * 
     * FROM inspection_test_header i2
     * 
     * WHERE i2.batch_id = pd.id
     * AND i2.module_id IN (1,2,3)
     * 
     * GROUP BY i2.batch_id
     * 
     * HAVING COUNT(DISTINCT i2.module_id) = 3
     * )
     * 
     * AND itr.rejection_reason IS NOT NULL
     * AND itr.rejection_reason <> ''
     * 
     * UNION ALL
     * 
     * 
     * 
     * SELECT
     * itr.rejection_reason AS defect_name
     * 
     * FROM inspection_test_result itr
     * 
     * INNER JOIN inspection_test_header ith
     * ON ith.id = itr.test_header_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.id = ith.batch_id
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * AND pd.plant_id = :plantId
     * 
     * AND itr.module_id = 2
     * AND itr.result = 'REJECTED'
     * 
     * 
     * AND EXISTS (
     * 
     * SELECT 1
     * 
     * FROM inspection_test_header i2
     * 
     * WHERE i2.batch_id = pd.id
     * AND i2.module_id IN (1,2,3)
     * 
     * GROUP BY i2.batch_id
     * 
     * HAVING COUNT(DISTINCT i2.module_id) = 3
     * )
     * 
     * AND itr.rejection_reason IS NOT NULL
     * AND itr.rejection_reason <> ''
     * 
     * UNION ALL
     * 
     * 
     * 
     * SELECT
     * itr.rejection_reason AS defect_name
     * 
     * FROM inspection_test_result itr
     * 
     * INNER JOIN inspection_test_header ith
     * ON ith.id = itr.test_header_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.id = ith.batch_id
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * AND pd.plant_id = :plantId
     * 
     * AND itr.module_id = 3
     * AND itr.result = 'REJECTED'
     * 
     * 
     * 
     * AND EXISTS (
     * 
     * SELECT 1
     * 
     * FROM inspection_test_header i2
     * 
     * WHERE i2.batch_id = pd.id
     * AND i2.module_id IN (1,2,3)
     * 
     * GROUP BY i2.batch_id
     * 
     * HAVING COUNT(DISTINCT i2.module_id) = 3
     * )
     * 
     * AND itr.rejection_reason IS NOT NULL
     * AND itr.rejection_reason <> ''
     * 
     * ) defects
     * 
     * GROUP BY defects.defect_name
     * 
     * ORDER BY defect_count DESC
     * 
     * """, nativeQuery = true)
     * List<Object[]> getProcessDefectDistribution(
     * 
     * @Param("plantId") String plantId,
     * 
     * @Param("fromDate") LocalDate fromDate,
     * 
     * @Param("toDate") LocalDate toDate
     * );
     */

    @Query(value = """

            SELECT
                defects.defect_name,
                COUNT(*) AS defect_count

            FROM (

                /* =====================================================
                   DEMOULDING VISUAL DEFECTS
                   ===================================================== */

                SELECT
                    dds.visual_reason AS defect_name

                FROM demoulding_defective_sleepers dds

                INNER JOIN demoulding_inspection di
                    ON di.id = dds.inspection_id

                INNER JOIN production_declaration pd
                    ON pd.batch_number COLLATE utf8mb4_unicode_ci =
                       di.batch_no COLLATE utf8mb4_unicode_ci

                WHERE pd.casting_date BETWEEN :fromDate AND :toDate
                  AND pd.plant_id = :plantId
                  AND dds.visual_reason IS NOT NULL
                  AND dds.visual_reason <> ''

                UNION ALL

                /* =====================================================
                   DEMOULDING DIMENSION DEFECTS
                   ===================================================== */

                SELECT
                    dds.dim_reason AS defect_name

                FROM demoulding_defective_sleepers dds

                INNER JOIN demoulding_inspection di
                    ON di.id = dds.inspection_id

                INNER JOIN production_declaration pd
                    ON pd.batch_number COLLATE utf8mb4_unicode_ci =
                       di.batch_no COLLATE utf8mb4_unicode_ci

                WHERE pd.casting_date BETWEEN :fromDate AND :toDate
                  AND pd.plant_id = :plantId
                  AND dds.dim_reason IS NOT NULL
                  AND dds.dim_reason <> ''

                UNION ALL

                /* =====================================================
                   FINAL VISUAL DEFECTS
                   module_id = 1
                   ===================================================== */

                SELECT
                    itr.rejection_reason AS defect_name

                FROM inspection_test_result itr

                INNER JOIN inspection_test_header ith
                    ON ith.id = itr.test_header_id

                INNER JOIN production_declaration pd
                    ON pd.id = ith.batch_id

                WHERE pd.casting_date BETWEEN :fromDate AND :toDate
                  AND pd.plant_id = :plantId
                  AND itr.module_id = 1
                  AND itr.result = 'REJECTED'

                  AND EXISTS (

                        SELECT 1

                        FROM inspection_test_header i2

                        WHERE i2.batch_id = pd.id
                          AND i2.module_id IN (1,2,3)

                        GROUP BY i2.batch_id

                        HAVING COUNT(DISTINCT i2.module_id) = 3
                  )

                  AND itr.rejection_reason IS NOT NULL
                  AND itr.rejection_reason <> ''

                UNION ALL

                /* =====================================================
                   FINAL CRITICAL DEFECTS
                   module_id = 2
                   ===================================================== */

                SELECT
                    itr.rejection_reason AS defect_name

                FROM inspection_test_result itr

                INNER JOIN inspection_test_header ith
                    ON ith.id = itr.test_header_id

                INNER JOIN production_declaration pd
                    ON pd.id = ith.batch_id

                WHERE pd.casting_date BETWEEN :fromDate AND :toDate
                  AND pd.plant_id = :plantId
                  AND itr.module_id = 2
                  AND itr.result = 'REJECTED'

                  AND EXISTS (

                        SELECT 1

                        FROM inspection_test_header i2

                        WHERE i2.batch_id = pd.id
                          AND i2.module_id IN (1,2,3)

                        GROUP BY i2.batch_id

                        HAVING COUNT(DISTINCT i2.module_id) = 3
                  )

                  AND itr.rejection_reason IS NOT NULL
                  AND itr.rejection_reason <> ''

                UNION ALL

                /* =====================================================
                   FINAL NON CRITICAL DEFECTS
                   module_id = 3
                   ===================================================== */

                SELECT
                    itr.rejection_reason AS defect_name

                FROM inspection_test_result itr

                INNER JOIN inspection_test_header ith
                    ON ith.id = itr.test_header_id

                INNER JOIN production_declaration pd
                    ON pd.id = ith.batch_id

                WHERE pd.casting_date BETWEEN :fromDate AND :toDate
                  AND pd.plant_id = :plantId
                  AND itr.module_id = 3
                  AND itr.result = 'REJECTED'

                  AND EXISTS (

                        SELECT 1

                        FROM inspection_test_header i2

                        WHERE i2.batch_id = pd.id
                          AND i2.module_id IN (1,2,3)

                        GROUP BY i2.batch_id

                        HAVING COUNT(DISTINCT i2.module_id) = 3
                  )

                  AND itr.rejection_reason IS NOT NULL
                  AND itr.rejection_reason <> ''

            ) defects

            GROUP BY defects.defect_name

            ORDER BY defect_count DESC

            """, nativeQuery = true)
    List<Object[]> getProcessDefectDistribution(
            @Param("plantId") String plantId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    /*
     * @Query(value = """
     * 
     * SELECT
     * defects.category,
     * defects.defect_reason,
     * COUNT(*) AS defect_count
     * 
     * FROM (
     * 
     * 
     * 
     * SELECT
     * 'Visual (Demoulding)' AS category,
     * dds.visual_reason AS defect_reason
     * 
     * FROM demoulding_defective_sleepers dds
     * 
     * INNER JOIN demoulding_inspection di
     * ON di.id = dds.inspection_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.batch_number COLLATE utf8mb4_unicode_ci = di.batch_no COLLATE
     * utf8mb4_unicode_ci
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * 
     * AND dds.visual_reason IS NOT NULL
     * AND dds.visual_reason <> ''
     * 
     * 
     * 
     * AND EXISTS (
     * 
     * SELECT 1
     * 
     * FROM inspection_test_header ith
     * 
     * WHERE ith.batch_id = pd.id
     * AND ith.module_id IN (1,2,3)
     * 
     * GROUP BY ith.batch_id
     * 
     * HAVING COUNT(DISTINCT ith.module_id) = 3
     * )
     * 
     * UNION ALL
     * 
     * 
     * 
     * SELECT
     * 'Dimension (Demoulding)' AS category,
     * dds.dim_reason AS defect_reason
     * 
     * FROM demoulding_defective_sleepers dds
     * 
     * INNER JOIN demoulding_inspection di
     * ON di.id = dds.inspection_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.batch_number COLLATE utf8mb4_unicode_ci = di.batch_no COLLATE
     * utf8mb4_unicode_ci
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * 
     * AND dds.dim_reason IS NOT NULL
     * AND dds.dim_reason <> ''
     * 
     * 
     * 
     * AND EXISTS (
     * 
     * SELECT 1
     * 
     * FROM inspection_test_header ith
     * 
     * WHERE ith.batch_id = pd.id
     * AND ith.module_id IN (1,2,3)
     * 
     * GROUP BY ith.batch_id
     * 
     * HAVING COUNT(DISTINCT ith.module_id) = 3
     * )
     * 
     * UNION ALL
     * 
     * 
     * 
     * SELECT
     * 'Final (Visual)' AS category,
     * itr.rejection_reason AS defect_reason
     * 
     * FROM inspection_test_result itr
     * 
     * INNER JOIN inspection_test_header ith
     * ON ith.id = itr.test_header_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.id = ith.batch_id
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * 
     * AND itr.module_id = 1
     * AND itr.result COLLATE utf8mb4_unicode_ci = 'REJECTED'
     * 
     * AND itr.rejection_reason IS NOT NULL
     * AND itr.rejection_reason <> ''
     * 
     * UNION ALL
     * 
     * 
     * 
     * SELECT
     * 'Final (Critical)' AS category,
     * itr.rejection_reason AS defect_reason
     * 
     * FROM inspection_test_result itr
     * 
     * INNER JOIN inspection_test_header ith
     * ON ith.id = itr.test_header_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.id = ith.batch_id
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * 
     * AND itr.module_id = 2
     * AND itr.result COLLATE utf8mb4_unicode_ci = 'REJECTED'
     * 
     * AND itr.rejection_reason IS NOT NULL
     * AND itr.rejection_reason <> ''
     * 
     * UNION ALL
     * 
     * 
     * 
     * SELECT
     * 'Final (Non-Critical)' AS category,
     * itr.rejection_reason AS defect_reason
     * 
     * FROM inspection_test_result itr
     * 
     * INNER JOIN inspection_test_header ith
     * ON ith.id = itr.test_header_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.id = ith.batch_id
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * 
     * AND itr.module_id = 3
     * AND itr.result COLLATE utf8mb4_unicode_ci = 'REJECTED'
     * 
     * AND itr.rejection_reason IS NOT NULL
     * AND itr.rejection_reason <> ''
     * 
     * ) defects
     * 
     * GROUP BY
     * defects.category,
     * defects.defect_reason
     * 
     * ORDER BY defect_count DESC
     * 
     * """, nativeQuery = true)
     * List<Object[]> getDefectReasonDistribution(
     * 
     * @Param("fromDate") LocalDate fromDate,
     * 
     * @Param("toDate") LocalDate toDate
     * );
     */
    @Query(value = """
            SELECT
                defects.category,
                defects.defect_reason,
                COUNT(*) AS defect_count
            FROM (

                SELECT
                    'Visual (Demoulding)' AS category,
                    dds.visual_reason AS defect_reason
                FROM demoulding_defective_sleepers dds
                INNER JOIN demoulding_inspection di
                    ON di.id = dds.inspection_id
                INNER JOIN production_declaration pd
                    ON pd.batch_number COLLATE utf8mb4_unicode_ci
                     = di.batch_no COLLATE utf8mb4_unicode_ci
                WHERE pd.casting_date BETWEEN :fromDate AND :toDate
                  AND dds.visual_reason IS NOT NULL
                  AND dds.visual_reason <> ''
                  AND EXISTS (
                        SELECT 1
                        FROM inspection_test_header ith
                        WHERE ith.batch_id = pd.id
                          AND ith.module_id IN (1,2,3)
                        GROUP BY ith.batch_id
                        HAVING COUNT(DISTINCT ith.module_id) = 3
                  )

                UNION ALL

                SELECT
                    'Dimension (Demoulding)' AS category,
                    dds.dim_reason AS defect_reason
                FROM demoulding_defective_sleepers dds
                INNER JOIN demoulding_inspection di
                    ON di.id = dds.inspection_id
                INNER JOIN production_declaration pd
                    ON pd.batch_number COLLATE utf8mb4_unicode_ci
                     = di.batch_no COLLATE utf8mb4_unicode_ci
                WHERE pd.casting_date BETWEEN :fromDate AND :toDate
                  AND dds.dim_reason IS NOT NULL
                  AND dds.dim_reason <> ''
                  AND EXISTS (
                        SELECT 1
                        FROM inspection_test_header ith
                        WHERE ith.batch_id = pd.id
                          AND ith.module_id IN (1,2,3)
                        GROUP BY ith.batch_id
                        HAVING COUNT(DISTINCT ith.module_id) = 3
                  )

                UNION ALL

                SELECT
                    'Final (Visual)' AS category,
                    itr.rejection_reason AS defect_reason
                FROM inspection_test_result itr
                INNER JOIN inspection_test_header ith
                    ON ith.id = itr.test_header_id
                INNER JOIN production_declaration pd
                    ON pd.id = ith.batch_id
                WHERE pd.casting_date BETWEEN :fromDate AND :toDate
                  AND itr.module_id = 1
                  AND itr.result = 'REJECTED'
                  AND itr.rejection_reason IS NOT NULL
                  AND itr.rejection_reason <> ''

                UNION ALL

                SELECT
                    'Final (Critical)' AS category,
                    itr.rejection_reason AS defect_reason
                FROM inspection_test_result itr
                INNER JOIN inspection_test_header ith
                    ON ith.id = itr.test_header_id
                INNER JOIN production_declaration pd
                    ON pd.id = ith.batch_id
                WHERE pd.casting_date BETWEEN :fromDate AND :toDate
                  AND itr.module_id = 2
                  AND itr.result = 'REJECTED'
                  AND itr.rejection_reason IS NOT NULL
                  AND itr.rejection_reason <> ''

                UNION ALL

                SELECT
                    'Final (Non-Critical)' AS category,
                    itr.rejection_reason AS defect_reason
                FROM inspection_test_result itr
                INNER JOIN inspection_test_header ith
                    ON ith.id = itr.test_header_id
                INNER JOIN production_declaration pd
                    ON pd.id = ith.batch_id
                WHERE pd.casting_date BETWEEN :fromDate AND :toDate
                  AND itr.module_id = 3
                  AND itr.result = 'REJECTED'
                  AND itr.rejection_reason IS NOT NULL
                  AND itr.rejection_reason <> ''

            ) defects

            GROUP BY defects.category, defects.defect_reason
            ORDER BY defect_count DESC
            """, nativeQuery = true)
    List<Object[]> getDefectReasonDistribution(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);



    @Query(value = """
SELECT
    defects.category,
    defects.defect_reason,
    COUNT(*) AS defect_count
FROM (

    /* Demoulding */
    SELECT
        CASE
            WHEN reason_type = 'VISUAL'
                THEN 'Visual (Demoulding)'
            ELSE 'Dimension (Demoulding)'
        END AS category,
        defect_reason
    FROM (
        SELECT
            pd.id AS batch_id,
            dds.visual_reason AS defect_reason,
            'VISUAL' AS reason_type
        FROM demoulding_defective_sleepers dds
        INNER JOIN demoulding_inspection di
            ON di.id = dds.inspection_id
        INNER JOIN production_declaration pd
           ON pd.batch_number COLLATE utf8mb4_unicode_ci =
                          di.batch_no COLLATE utf8mb4_unicode_ci
        WHERE pd.casting_date BETWEEN :fromDate AND :toDate
          AND dds.visual_reason IS NOT NULL
          AND dds.visual_reason <> ''

        UNION ALL

        SELECT
            pd.id AS batch_id,
            dds.dim_reason AS defect_reason,
            'DIMENSION' AS reason_type
        FROM demoulding_defective_sleepers dds
        INNER JOIN demoulding_inspection di
            ON di.id = dds.inspection_id
        INNER JOIN production_declaration pd
           ON pd.batch_number COLLATE utf8mb4_unicode_ci =
                          di.batch_no COLLATE utf8mb4_unicode_ci
        WHERE pd.casting_date BETWEEN :fromDate AND :toDate
          AND dds.dim_reason IS NOT NULL
          AND dds.dim_reason <> ''
    ) dm
    INNER JOIN (
        SELECT batch_id
        FROM inspection_test_header
        WHERE module_id IN (1,2,3)
        GROUP BY batch_id
        HAVING COUNT(DISTINCT module_id) = 3
    ) vb
        ON vb.batch_id = dm.batch_id

    UNION ALL

    /* Final Inspection */
    SELECT
        CASE
            WHEN itr.module_id = 1 THEN 'Final (Visual)'
            WHEN itr.module_id = 2 THEN 'Final (Critical)'
            WHEN itr.module_id = 3 THEN 'Final (Non-Critical)'
        END AS category,
        itr.rejection_reason AS defect_reason
    FROM inspection_test_result itr
    INNER JOIN inspection_test_header ith
        ON ith.id = itr.test_header_id
    INNER JOIN production_declaration pd
        ON pd.id = ith.batch_id
       
    WHERE pd.casting_date BETWEEN :fromDate AND :toDate
      AND itr.module_id IN (1,2,3)
      AND itr.result = 'REJECTED'
      AND itr.rejection_reason IS NOT NULL
      AND itr.rejection_reason <> ''

) defects
GROUP BY defects.category, defects.defect_reason
ORDER BY defect_count DESC
""", nativeQuery = true)
    List<Object[]> getDefectReasonDistributions(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    /** Same as above, but for the production declarations of the closed ICs; repeat rejections are left out. */
    @Query(value = """
            SELECT defects.category, defects.defect_reason, COUNT(*) AS defect_count
            FROM (
                SELECT CASE WHEN dm.reason_type = 'VISUAL' THEN 'Visual (Demoulding)' ELSE 'Dimension (Demoulding)' END AS category,
                       dm.defect_reason
                FROM (
                    SELECT pd.id AS batch_id, dds.visual_reason AS defect_reason, 'VISUAL' AS reason_type
                    FROM demoulding_defective_sleepers dds
                    INNER JOIN demoulding_inspection di ON di.id = dds.inspection_id
                    INNER JOIN production_declaration pd
                       ON TRIM(pd.batch_number) COLLATE utf8mb4_unicode_ci = TRIM(di.batch_no) COLLATE utf8mb4_unicode_ci
                    WHERE pd.id IN (:pdIds)
                      AND dds.visual_reason IS NOT NULL AND dds.visual_reason <> ''
                    UNION ALL
                    SELECT pd.id AS batch_id, dds.dim_reason AS defect_reason, 'DIMENSION' AS reason_type
                    FROM demoulding_defective_sleepers dds
                    INNER JOIN demoulding_inspection di ON di.id = dds.inspection_id
                    INNER JOIN production_declaration pd
                       ON TRIM(pd.batch_number) COLLATE utf8mb4_unicode_ci = TRIM(di.batch_no) COLLATE utf8mb4_unicode_ci
                    WHERE pd.id IN (:pdIds)
                      AND dds.dim_reason IS NOT NULL AND dds.dim_reason <> ''
                ) dm

                UNION ALL

                SELECT CASE WHEN itr.module_id = 1 THEN 'Final (Visual)'
                            WHEN itr.module_id = 2 THEN 'Final (Critical)'
                            WHEN itr.module_id = 3 THEN 'Final (Non-Critical)' END AS category,
                       itr.rejection_reason AS defect_reason
                FROM inspection_test_result itr
                INNER JOIN inspection_test_header ith ON ith.id = itr.test_header_id
                WHERE ith.batch_id IN (:pdIds)
                  AND itr.module_id IN (1,2,3)
                  AND itr.result = 'REJECTED'
                  AND itr.rejection_reason IS NOT NULL AND itr.rejection_reason <> ''
                  AND LOWER(itr.rejection_reason) NOT LIKE 'previously rejected%'
            ) defects
            GROUP BY defects.category, defects.defect_reason
            ORDER BY defect_count DESC
            """, nativeQuery = true)
    List<Object[]> getDefectReasonDistributionsByPdIds(
            @Param("pdIds") java.util.Collection<Long> pdIds);

    /*
     * @Query(value = """
     * 
     * SELECT
     * defect_category,
     * COUNT(*) AS defect_count
     * 
     * FROM (
     * 
     * /* =========================================
     * VISUAL DEMOULDING
     * =========================================
     */

    /*
     * SELECT
     * 'Visual (Dem)' AS defect_category
     * 
     * FROM demoulding_defective_sleepers dds
     * 
     * INNER JOIN demoulding_inspection di
     * ON di.id = dds.inspection_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.batch_number = di.batch_no
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * 
     * AND dds.visual_reason IS NOT NULL
     * AND dds.visual_reason <> ''
     * 
     * AND EXISTS (
     * 
     * SELECT 1
     * 
     * FROM inspection_test_header ith
     * 
     * WHERE ith.batch_id = pd.id
     * AND ith.module_id IN (1,2,3)
     * 
     * GROUP BY ith.batch_id
     * 
     * HAVING COUNT(DISTINCT ith.module_id) = 3
     * )
     * 
     * UNION ALL
     * 
     * /* =========================================
     * DIMENSION DEMOULDING
     * =========================================
     */

    /*
     * SELECT
     * 'Dimension (Dem)' AS defect_category
     * 
     * FROM demoulding_defective_sleepers dds
     * 
     * INNER JOIN demoulding_inspection di
     * ON di.id = dds.inspection_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.batch_number = di.batch_no
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * 
     * AND dds.dim_reason IS NOT NULL
     * AND dds.dim_reason <> ''
     * 
     * AND EXISTS (
     * 
     * SELECT 1
     * 
     * FROM inspection_test_header ith
     * 
     * WHERE ith.batch_id = pd.id
     * AND ith.module_id IN (1,2,3)
     * 
     * GROUP BY ith.batch_id
     * 
     * HAVING COUNT(DISTINCT ith.module_id) = 3
     * )
     * 
     * UNION ALL
     * 
     * /* =========================================
     * FINAL VISUAL
     * =========================================
     */

    /*
     * SELECT
     * 'Final (Visual)' AS defect_category
     * 
     * FROM inspection_test_result itr
     * 
     * INNER JOIN inspection_test_header ith
     * ON ith.id = itr.test_header_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.id = ith.batch_id
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * 
     * AND itr.module_id = 1
     * AND itr.result = 'REJECTED'
     * 
     * AND itr.rejection_reason IS NOT NULL
     * AND itr.rejection_reason <> ''
     * 
     * UNION ALL
     * 
     * /* =========================================
     * FINAL CRITICAL
     * =========================================
     */

    /*
     * SELECT
     * 'Final (Critical)' AS defect_category
     * 
     * FROM inspection_test_result itr
     * 
     * INNER JOIN inspection_test_header ith
     * ON ith.id = itr.test_header_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.id = ith.batch_id
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * 
     * AND itr.module_id = 2
     * AND itr.result = 'REJECTED'
     * 
     * AND itr.rejection_reason IS NOT NULL
     * AND itr.rejection_reason <> ''
     * 
     * UNION ALL
     * 
     * /* =========================================
     * FINAL NON CRITICAL
     * =========================================
     */

    /*
     * SELECT
     * 'Final (Non-Critical)' AS defect_category
     * 
     * FROM inspection_test_result itr
     * 
     * INNER JOIN inspection_test_header ith
     * ON ith.id = itr.test_header_id
     * 
     * INNER JOIN production_declaration pd
     * ON pd.id = ith.batch_id
     * 
     * WHERE pd.casting_date BETWEEN :fromDate AND :toDate
     * 
     * AND itr.module_id = 3
     * AND itr.result = 'REJECTED'
     * 
     * AND itr.rejection_reason IS NOT NULL
     * AND itr.rejection_reason <> ''
     * 
     * ) defects
     * 
     * GROUP BY defect_category
     * 
     * ORDER BY defect_count DESC
     * 
     * """, nativeQuery = true)
     * List<Object[]> getParetoAnalysis(
     * 
     * @Param("fromDate") LocalDate fromDate,
     * 
     * @Param("toDate") LocalDate toDate
     * );
     */

    @Query(value = """

            SELECT
                defects.defect_reason,
                COUNT(*) AS defect_count

            FROM (

                /* DEMOULDING VISUAL */

                SELECT
                    CONVERT(dds.visual_reason USING utf8mb4)
                    COLLATE utf8mb4_unicode_ci AS defect_reason

                FROM demoulding_defective_sleepers dds

                INNER JOIN demoulding_inspection di
                    ON di.id = dds.inspection_id

                INNER JOIN production_declaration pd
                    ON pd.batch_number COLLATE utf8mb4_unicode_ci
                     = di.batch_no COLLATE utf8mb4_unicode_ci
                    AND di.casting_date = pd.casting_date

                WHERE pd.id IN (:pdIds)

                  AND dds.visual_reason IS NOT NULL
                  AND dds.visual_reason <> ''

                  AND EXISTS (
                        SELECT 1
                        FROM inspection_test_header ith
                        WHERE ith.batch_id = pd.id
                          AND ith.module_id IN (1,2,3)
                        GROUP BY ith.batch_id
                        HAVING COUNT(DISTINCT ith.module_id) = 3
                  )

                UNION ALL

                /* DEMOULDING DIMENSION */

                SELECT
                    CONVERT(dds.dim_reason USING utf8mb4)
                    COLLATE utf8mb4_unicode_ci AS defect_reason

                FROM demoulding_defective_sleepers dds

                INNER JOIN demoulding_inspection di
                    ON di.id = dds.inspection_id

                INNER JOIN production_declaration pd
                    ON pd.batch_number COLLATE utf8mb4_unicode_ci
                     = di.batch_no COLLATE utf8mb4_unicode_ci
                    AND di.casting_date = pd.casting_date

                WHERE pd.id IN (:pdIds)

                  AND dds.dim_reason IS NOT NULL
                  AND dds.dim_reason <> ''

                  AND EXISTS (
                        SELECT 1
                        FROM inspection_test_header ith
                        WHERE ith.batch_id = pd.id
                          AND ith.module_id IN (1,2,3)
                        GROUP BY ith.batch_id
                        HAVING COUNT(DISTINCT ith.module_id) = 3
                  )

                UNION ALL

                /* FINAL VISUAL */

                SELECT
                    CONVERT(itr.rejection_reason USING utf8mb4)
                    COLLATE utf8mb4_unicode_ci AS defect_reason

                FROM inspection_test_result itr

                INNER JOIN inspection_test_header ith
                    ON ith.id = itr.test_header_id

                INNER JOIN production_declaration pd
                    ON pd.id = ith.batch_id

                WHERE pd.id IN (:pdIds)

                  AND itr.module_id = 1
                  AND itr.result = 'REJECTED'
                  AND itr.rejection_reason IS NOT NULL
                  AND itr.rejection_reason <> ''
                  AND LOWER(itr.rejection_reason) NOT LIKE 'previously rejected%'

                UNION ALL

                /* FINAL CRITICAL */

                SELECT
                    CONVERT(itr.rejection_reason USING utf8mb4)
                    COLLATE utf8mb4_unicode_ci AS defect_reason

                FROM inspection_test_result itr

                INNER JOIN inspection_test_header ith
                    ON ith.id = itr.test_header_id

                INNER JOIN production_declaration pd
                    ON pd.id = ith.batch_id

                WHERE pd.id IN (:pdIds)

                  AND itr.module_id = 2
                  AND itr.result = 'REJECTED'
                  AND itr.rejection_reason IS NOT NULL
                  AND itr.rejection_reason <> ''
                  AND LOWER(itr.rejection_reason) NOT LIKE 'previously rejected%'

                UNION ALL

                /* FINAL NON CRITICAL */

                SELECT
                    CONVERT(itr.rejection_reason USING utf8mb4)
                    COLLATE utf8mb4_unicode_ci AS defect_reason

                FROM inspection_test_result itr

                INNER JOIN inspection_test_header ith
                    ON ith.id = itr.test_header_id

                INNER JOIN production_declaration pd
                    ON pd.id = ith.batch_id

                WHERE pd.id IN (:pdIds)

                  AND itr.module_id = 3
                  AND itr.result = 'REJECTED'
                  AND itr.rejection_reason IS NOT NULL
                  AND itr.rejection_reason <> ''
                  AND LOWER(itr.rejection_reason) NOT LIKE 'previously rejected%'

            ) defects

            GROUP BY defects.defect_reason

            ORDER BY defect_count DESC

            """, nativeQuery = true)
    List<Object[]> getParetoAnalysis(
            @Param("pdIds") java.util.Collection<Long> pdIds);

    /**
     * Batches (batch number, casting date, plant) of the calls whose latest status is SEND_CALL_TO_IBS and whose
     * IC date is inside the range. The caller maps them to production declarations.
     */
    @Query(value = """
            SELECT DISTINCT ibs.batch_no, ibs.date_casted, ibs.plant_id
            FROM ie_batch_summary ibs
            INNER JOIN (
                SELECT request_id, MAX(workflow_transition_id) AS max_id
                FROM sleeper_workflow_transaction
                WHERE workflow_id = 2
                GROUP BY request_id
            ) latest ON CONVERT(TRIM(ibs.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(TRIM(latest.request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            INNER JOIN sleeper_workflow_transaction swt ON latest.request_id = swt.request_id AND latest.max_id = swt.workflow_transition_id
            LEFT JOIN (SELECT CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_no, MIN(certificate_no) AS cert_no, MIN(created_on) AS created_on
                       FROM sleeper_inspection_complete_details
                       GROUP BY CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci) sicd
                   ON sicd.call_no = CONVERT(TRIM(ibs.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt
                       FROM sleeper_final_ic_edit
                       GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci) sfied
                   ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.cert_no, ibs.call_no)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            WHERE swt.workflow_id = 2
              AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
              AND DATE(COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date)) BETWEEN :fromDate AND :toDate
            """, nativeQuery = true)
    List<Object[]> getClosedIcBatches(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    // ===== Quality of PSC Sleepers Report (closed ICs, by IC date) =====

    /**
     * One row per call and batch of the closed ICs (latest status SEND_CALL_TO_IBS, IC date inside the range).
     * offered_now / passed are this batch's own figures; total_offered / total_accepted hold the whole CALL's totals
     * repeated on every batch row, so summing them over batches multiplies them by the number of batches.
     */
    @Query(value = """
            SELECT ibs.call_no, ibs.batch_no, ibs.date_casted, ibs.plant_id,
                   ibs.offered_now, ibs.passed,
                   DATE(COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date)) AS ic_day
            FROM ie_batch_summary ibs
            INNER JOIN (
                SELECT request_id, MAX(workflow_transition_id) AS max_id
                FROM sleeper_workflow_transaction
                WHERE workflow_id = 2
                GROUP BY request_id
            ) latest ON CONVERT(TRIM(ibs.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(TRIM(latest.request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            INNER JOIN sleeper_workflow_transaction swt ON latest.request_id = swt.request_id AND latest.max_id = swt.workflow_transition_id
            LEFT JOIN (SELECT CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_no, MIN(certificate_no) AS cert_no, MIN(created_on) AS created_on
                       FROM sleeper_inspection_complete_details
                       GROUP BY CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci) sicd
                   ON sicd.call_no = CONVERT(TRIM(ibs.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            LEFT JOIN (SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt
                       FROM sleeper_final_ic_edit
                       GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci) sfied
                   ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.cert_no, ibs.call_no)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            WHERE swt.workflow_id = 2
              AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
              AND DATE(COALESCE(sfied.ic_dt, sicd.created_on, swt.created_date)) BETWEEN :fromDate AND :toDate
            """, nativeQuery = true)
    List<Object[]> getClosedIcBatchRows(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    /** Sleeper category (Mainline / Turnout / ...) of each production declaration, from its bench groups or gangs. */
    @Query(value = """
            SELECT t.pd_id, MIN(t.cat) AS cat
            FROM (
                SELECT ch.declaration_id AS pd_id, bg.sleeper_category AS cat
                FROM production_bench_group bg
                JOIN production_stress_chamber ch ON ch.id = bg.chamber_id
                WHERE ch.declaration_id IN (:pdIds)
                UNION ALL
                SELECT g.declaration_id AS pd_id, g.sleeper_category AS cat
                FROM production_longline_gang g
                WHERE g.declaration_id IN (:pdIds)
            ) t
            GROUP BY t.pd_id
            """, nativeQuery = true)
    List<Object[]> getSleeperCategoryByPdIds(@Param("pdIds") java.util.Collection<Long> pdIds);

    /** Final-inspection rejections per batch by defect group: dimension, end damage, honeycomb/surface/crack, dowel, insert sink/tilt, SBT, NFTC, any other. */
    @Query(value = """
            SELECT t.batch_id AS pd_id,
                   COUNT(DISTINCT CASE WHEN t.grp = 1 THEN t.sleeper_id END) AS dimension_toe_gauge,
                   COUNT(DISTINCT CASE WHEN t.grp = 2 THEN t.sleeper_id END) AS end_damage,
                   COUNT(DISTINCT CASE WHEN t.grp = 3 THEN t.sleeper_id END) AS honeycomb_surface_crack,
                   COUNT(DISTINCT CASE WHEN t.grp = 4 THEN t.sleeper_id END) AS missing_dowel,
                   COUNT(DISTINCT CASE WHEN t.grp = 5 THEN t.sleeper_id END) AS other_defects,
                   COUNT(DISTINCT CASE WHEN t.grp = 6 THEN t.sleeper_id END) AS sbt,
                   COUNT(DISTINCT CASE WHEN t.grp = 7 THEN t.sleeper_id END) AS nftc,
                   COUNT(DISTINCT CASE WHEN t.grp = 8 THEN t.sleeper_id END) AS any_other_defect
            FROM (
                SELECT ith.batch_id, itr.sleeper_id,
                       CASE
                         WHEN LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%sbt%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%static bend%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%moment of%' THEN 6
                         WHEN LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%nftc%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%ftc%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%track circuit%' THEN 7
                         WHEN LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%dowel%' THEN 4
                         WHEN LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%end damage%' THEN 2
                         WHEN LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%honey%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%surface%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%crack%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%void%' THEN 3
                         WHEN LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%dimension%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%rail seat%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%gauge%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%toe%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%length%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%width%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%height%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%depth%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%slope%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%twist%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%camber%' THEN 1
                         WHEN LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%insert%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%sink%'
                           OR LOWER(COALESCE(itr.rejection_reason, '')) LIKE '%tilt%' THEN 5
                         ELSE 8
                       END AS grp
                FROM inspection_test_header ith
                JOIN inspection_test_result itr ON itr.test_header_id = ith.id
                WHERE ith.batch_id IN (:pdIds)
                  AND itr.active = 1
                  AND itr.result = 'REJECTED'
                  AND LOWER(COALESCE(itr.rejection_reason, '')) NOT LIKE 'previously rejected%'
            ) t
            GROUP BY t.batch_id
            """, nativeQuery = true)
    List<Object[]> getFinalDefectCountsByPdIds(@Param("pdIds") java.util.Collection<Long> pdIds);

    /**
     * The IC's own figures per call, as printed on the certificate: accepted, offered and rejected, in numbers and
     * (for turnouts) in sets. Columns: call_no, acc_nos, acc_sets, off_nos, off_sets, rej_nos, rej_sets.
     */
    @Query(value = """
            SELECT TRIM(sfr.call_number) AS call_no,
                   COALESCE(SUM(sfr.total_accepted), 0) AS acc_nos,
                   COALESCE(SUM(sfr.accepted_sets_quantity), 0) AS acc_sets,
                   COALESCE(SUM(sfr.total_offered_quantity), 0) AS off_nos,
                   COALESCE(SUM(sfr.offered_sets_quantity), 0) AS off_sets,
                   COALESCE(SUM(sfr.total_rejected), 0) AS rej_nos,
                   COALESCE(SUM(sfr.rejected_sets_quantity), 0) AS rej_sets
            FROM sleeper_final_result sfr
            WHERE TRIM(sfr.call_number) IN (:callNos)
            GROUP BY TRIM(sfr.call_number)
            """, nativeQuery = true)
    List<Object[]> getFinalAcceptedByCalls(@Param("callNos") java.util.Collection<String> callNos);

    /**
     * Sleepers rejected on the IC itself per call, by defect group (same grouping as getFinalDefectCountsByPdIds):
     * dimension, end damage, honeycomb/surface/crack, dowel, insert sink/tilt, SBT, NFTC, any other.
     */
    @Query(value = """
            SELECT t.call_no,
                   COUNT(DISTINCT CASE WHEN t.grp = 1 THEN t.sk END) AS dimension_toe_gauge,
                   COUNT(DISTINCT CASE WHEN t.grp = 2 THEN t.sk END) AS end_damage,
                   COUNT(DISTINCT CASE WHEN t.grp = 3 THEN t.sk END) AS honeycomb_surface_crack,
                   COUNT(DISTINCT CASE WHEN t.grp = 4 THEN t.sk END) AS missing_dowel,
                   COUNT(DISTINCT CASE WHEN t.grp = 5 THEN t.sk END) AS other_defects,
                   COUNT(DISTINCT CASE WHEN t.grp = 6 THEN t.sk END) AS sbt,
                   COUNT(DISTINCT CASE WHEN t.grp = 7 THEN t.sk END) AS nftc,
                   COUNT(DISTINCT CASE WHEN t.grp = 8 THEN t.sk END) AS any_other_defect
            FROM (
                SELECT TRIM(ibs.call_no) AS call_no,
                       CONCAT(CONVERT(TRIM(ibs.batch_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci, '|',
                              CONVERT(COALESCE(frs.sleeper_code, CAST(frs.sleeper_id AS CHAR)) USING utf8mb4) COLLATE utf8mb4_unicode_ci) AS sk,
                       CASE
                         WHEN LOWER(COALESCE(frs.reason, '')) LIKE '%sbt%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%static bend%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%moment of%' THEN 6
                         WHEN LOWER(COALESCE(frs.reason, '')) LIKE '%nftc%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%ftc%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%track circuit%' THEN 7
                         WHEN LOWER(COALESCE(frs.reason, '')) LIKE '%dowel%' THEN 4
                         WHEN LOWER(COALESCE(frs.reason, '')) LIKE '%end damage%' THEN 2
                         WHEN LOWER(COALESCE(frs.reason, '')) LIKE '%honey%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%surface%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%crack%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%void%' THEN 3
                         WHEN LOWER(COALESCE(frs.reason, '')) LIKE '%dimension%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%rail seat%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%gauge%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%toe%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%length%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%width%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%height%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%depth%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%slope%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%twist%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%camber%' THEN 1
                         WHEN LOWER(COALESCE(frs.reason, '')) LIKE '%insert%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%sink%'
                           OR LOWER(COALESCE(frs.reason, '')) LIKE '%tilt%' THEN 5
                         ELSE 8
                       END AS grp
                FROM final_call_rejected_sleepers frs
                JOIN ie_batch_summary ibs ON ibs.id = frs.batch_id
                WHERE TRIM(ibs.call_no) IN (:callNos)
            ) t
            GROUP BY t.call_no
            """, nativeQuery = true)
    List<Object[]> getFinalRejectionGroupsByCalls(@Param("callNos") java.util.Collection<String> callNos);

    /** Sleepers rejected in process inspection (demoulding) per batch. */
    @Query(value = """
            SELECT di.batch_no, di.casting_date, di.plant_id, COUNT(dds.id) AS rejected
            FROM demoulding_inspection di
            JOIN demoulding_defective_sleepers dds ON dds.inspection_id = di.id
            WHERE TRIM(di.batch_no) IN (:batchNos)
              AND (TRIM(COALESCE(dds.visual_reason, '')) <> '' OR TRIM(COALESCE(dds.dim_reason, '')) <> '')
            GROUP BY di.batch_no, di.casting_date, di.plant_id
            """, nativeQuery = true)
    List<Object[]> getDemouldingRejectionsByBatch(@Param("batchNos") java.util.Collection<String> batchNos);

    /** Sleepers produced per plant and sleeper category: verified (workflow Completed) declarations cast inside the range. */
    @Query(value = """
            SELECT p.plant_id, p.cat, SUM(p.n) AS produced
            FROM (
                SELECT pd.id AS pd_id, pd.plant_id AS plant_id,
                       COALESCE(pd.total_casted_sleepers, 0) AS n,
                       COALESCE(NULLIF(TRIM(COALESCE(MIN(bg.sleeper_category), MIN(g.sleeper_category))), ''), 'Mainline') AS cat
                FROM production_declaration pd
                JOIN (SELECT CONVERT(request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci AS rid, MAX(workflow_transition_id) AS max_id
                      FROM sleeper_workflow_transaction
                      WHERE module_id = 11
                      GROUP BY CONVERT(request_id USING utf8mb4) COLLATE utf8mb4_unicode_ci) lw
                     ON lw.rid = CAST(pd.id AS CHAR CHARACTER SET utf8mb4) COLLATE utf8mb4_unicode_ci
                JOIN sleeper_workflow_transaction w ON w.workflow_transition_id = lw.max_id AND LOWER(w.status) = 'completed'
                LEFT JOIN production_stress_chamber ch ON ch.declaration_id = pd.id
                LEFT JOIN production_bench_group bg ON bg.chamber_id = ch.id
                LEFT JOIN production_longline_gang g ON g.declaration_id = pd.id
                WHERE pd.casting_date BETWEEN :fromDate AND :toDate
                GROUP BY pd.id, pd.plant_id, pd.total_casted_sleepers
            ) p
            GROUP BY p.plant_id, p.cat
            """, nativeQuery = true)
    List<Object[]> getProducedByPlantCategory(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    /** Railway zone and names of every plant. */
    @Query(value = """
            SELECT vp.plant_id, vp.zonal_railway, vp.plant_name, vp.company_name
            FROM vendor_plant vp
            """, nativeQuery = true)
    List<Object[]> getPlantZones();

    @Query(value = """
        -- Totals per plant / IE / shift first; plant, RIO and IE names are looked up on those few rows only
        SELECT spm.company_name AS companyName, vp.plant_name AS plantName, a.plant_id AS plantId,
               ifm.rio AS rio, um.username AS ieName, 'Final' AS stageOfInspection, a.shift AS shift,
               SUM(a.shifts) AS shiftsWorked, SUM(a.rejected) AS rejectedSleepers
        FROM (
            SELECT pd.plant_id, ith.created_by, ith.shift,
                   COUNT(DISTINCT CONCAT(ith.test_date, '-', ith.shift)) AS shifts,
                   COUNT(CASE WHEN itr.active = 1 THEN itr.id END) AS rejected
            FROM inspection_test_header ith
            JOIN inspection_test_result itr ON itr.test_header_id = ith.id
            LEFT JOIN production_declaration pd ON pd.id = ith.batch_id
            WHERE itr.result = 'REJECTED'
              AND ith.test_date BETWEEN :fromDate AND :toDate
            GROUP BY pd.plant_id, ith.created_by, ith.shift
        ) a
        LEFT JOIN vendor_plant vp
               ON vp.plant_id COLLATE utf8mb4_unicode_ci = a.plant_id COLLATE utf8mb4_unicode_ci
        LEFT JOIN sleeper_pincode_poi_mapping spm
               ON spm.vendor_code COLLATE utf8mb4_unicode_ci = vp.vendor_id COLLATE utf8mb4_unicode_ci
        LEFT JOIN (SELECT DISTINCT plant_pincode, rio FROM ie_fields_mapping) ifm
               ON ifm.plant_pincode COLLATE utf8mb4_unicode_ci = spm.pin_code COLLATE utf8mb4_unicode_ci
        LEFT JOIN user_master um
               ON um.userid = a.created_by
        GROUP BY spm.company_name, vp.plant_name, a.plant_id, ifm.rio, um.username, a.shift
        """, nativeQuery = true)
    List<Object[]> getFinalInspectionReport(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    /**
     * Vendor wise monthly defect breakup: sleepers rejected on the IC per call, one defect column each (a sleeper is
     * counted once, in the first matching column). Columns: call_no, dimension/toe gauge, end damage/crack,
     * honeycomb/surface defect, missing/broken dowel, insert sink/tilt, SBT, NFTC, MR, MF, any other.
     */
    @Query(value = """
            SELECT t.call_no,
                   COUNT(DISTINCT CASE WHEN t.grp = 1 THEN t.sk END),
                   COUNT(DISTINCT CASE WHEN t.grp = 2 THEN t.sk END),
                   COUNT(DISTINCT CASE WHEN t.grp = 3 THEN t.sk END),
                   COUNT(DISTINCT CASE WHEN t.grp = 4 THEN t.sk END),
                   COUNT(DISTINCT CASE WHEN t.grp = 5 THEN t.sk END),
                   COUNT(DISTINCT CASE WHEN t.grp = 6 THEN t.sk END),
                   COUNT(DISTINCT CASE WHEN t.grp = 7 THEN t.sk END),
                   COUNT(DISTINCT CASE WHEN t.grp = 9 THEN t.sk END),
                   COUNT(DISTINCT CASE WHEN t.grp = 10 THEN t.sk END),
                   COUNT(DISTINCT CASE WHEN t.grp = 8 THEN t.sk END)
            FROM (
                SELECT TRIM(ibs.call_no) AS call_no,
                       CONCAT(CONVERT(TRIM(ibs.batch_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci, '|',
                              CONVERT(COALESCE(frs.sleeper_code, CAST(frs.sleeper_id AS CHAR)) USING utf8mb4) COLLATE utf8mb4_unicode_ci) AS sk,
                       CASE
                         WHEN LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%moment of resistance%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%resistance%' THEN 9
                         WHEN LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%moment of failure%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%modulus of failure%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%failure%' THEN 10
                         WHEN LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%sbt%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%static bend%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%rupture%' THEN 6
                         WHEN LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%nftc%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%ftc%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%track circuit%' THEN 7
                         WHEN LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%dowel%' THEN 4
                         WHEN LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%end damage%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%crack%' THEN 2
                         WHEN LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%honey%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%surface%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%void%' THEN 3
                         WHEN LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%dimension%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%rail seat%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%gauge%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%toe%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%length%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%width%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%height%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%depth%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%slope%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%twist%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%camber%' THEN 1
                         WHEN LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%insert%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%sink%'
                           OR LOWER(COALESCE(pr.reason_text, frs.reason, '')) LIKE '%tilt%' THEN 5
                         ELSE 8
                       END AS grp
                FROM final_call_rejected_sleepers frs
                JOIN ie_batch_summary ibs ON ibs.id = frs.batch_id
                LEFT JOIN (
                    SELECT REPLACE(pd.plant_id, ':', '') COLLATE utf8mb4_unicode_ci AS plant_id,
                           TRIM(pd.batch_number) COLLATE utf8mb4_unicode_ci AS batch_no,
                           TRIM(itr.sleeper_no) COLLATE utf8mb4_unicode_ci AS sleeper_no,
                           GROUP_CONCAT(DISTINCT TRIM(itr.rejection_reason) SEPARATOR ' / ') AS reason_text
                    FROM inspection_test_result itr
                    JOIN inspection_test_header ith ON ith.id = itr.test_header_id
                    JOIN production_declaration pd ON pd.id = ith.batch_id
                    WHERE itr.result = 'REJECTED'
                      AND itr.sleeper_no IS NOT NULL AND TRIM(itr.sleeper_no) <> ''
                      AND TRIM(COALESCE(itr.rejection_reason, '')) <> ''
                      AND pd.batch_number COLLATE utf8mb4_unicode_ci IN (SELECT TRIM(b2.batch_no) COLLATE utf8mb4_unicode_ci FROM ie_batch_summary b2 WHERE TRIM(b2.call_no) IN (:callNos))
                    GROUP BY plant_id, batch_no, sleeper_no
                ) pr ON TRIM(COALESCE(frs.reason, '')) IN ('', 'Rejected')
                    AND pr.plant_id = REPLACE(ibs.plant_id, ':', '') COLLATE utf8mb4_unicode_ci
                    AND pr.batch_no = TRIM(ibs.batch_no) COLLATE utf8mb4_unicode_ci
                    AND pr.sleeper_no = TRIM(frs.sleeper_code) COLLATE utf8mb4_unicode_ci
                WHERE TRIM(ibs.call_no) IN (:callNos)
            ) t
            GROUP BY t.call_no
            """, nativeQuery = true)
    List<Object[]> getIcDefectBreakupByCalls(@Param("callNos") java.util.Collection<String> callNos);

    /**
     * Splits each IC's rejected sleepers by stage. Row: call_no, rejected sleepers on the IC (distinct batch + sleeper),
     * of which rejected at demoulding by the Process IE (same plant, batch and sleeper number, with a visual or
     * dimensional reason). The rest are Final rejections (Visual / Critical / Non-Critical Dimension cards and the IC).
     */
    @Query(value = """
            SELECT t.call_no, COUNT(*) AS ic_rejected, SUM(CASE WHEN dm.sleeper_no IS NULL THEN 0 ELSE 1 END) AS by_demoulding
            FROM (
                SELECT DISTINCT TRIM(ibs.call_no) AS call_no,
                       SUBSTRING_INDEX(REPLACE(ibs.plant_id, ':', ''), '/', 1) COLLATE utf8mb4_unicode_ci AS plant_id,
                       TRIM(ibs.batch_no) COLLATE utf8mb4_unicode_ci AS batch_no,
                       TRIM(frs.sleeper_code) COLLATE utf8mb4_unicode_ci AS sleeper_no
                FROM final_call_rejected_sleepers frs
                JOIN ie_batch_summary ibs ON ibs.id = frs.batch_id
                WHERE TRIM(ibs.call_no) IN (:callNos)
            ) t
            LEFT JOIN (
                SELECT DISTINCT SUBSTRING_INDEX(REPLACE(di.plant_id, ':', ''), '/', 1) COLLATE utf8mb4_unicode_ci AS plant_id,
                       TRIM(di.batch_no) COLLATE utf8mb4_unicode_ci AS batch_no,
                       TRIM(d.sleeper_no) COLLATE utf8mb4_unicode_ci AS sleeper_no
                FROM demoulding_defective_sleepers d
                JOIN demoulding_inspection di ON di.id = d.inspection_id
                WHERE (TRIM(COALESCE(d.visual_reason, '')) <> '' OR TRIM(COALESCE(d.dim_reason, '')) <> '')
                  AND TRIM(di.batch_no) COLLATE utf8mb4_unicode_ci IN (SELECT TRIM(b2.batch_no) COLLATE utf8mb4_unicode_ci FROM ie_batch_summary b2 WHERE TRIM(b2.call_no) IN (:callNos))
            ) dm ON dm.plant_id = t.plant_id AND dm.batch_no = t.batch_no AND dm.sleeper_no = t.sleeper_no
            GROUP BY t.call_no
            """, nativeQuery = true)
    List<Object[]> getIcRejectionSplitByCalls(@Param("callNos") java.util.Collection<String> callNos);

    /**
     * Process inspection (demoulding) report: every demoulding inspection in the range with its rejected-sleeper count.
     * Columns: id, batch_no, bench_no (ticked benches/gangs, comma separated), plant_id, casting_date, sleeper_type,
     * inspection day, rejected (sleepers with a visual or dimensional reason).
     * The date filter is written so an index on inspection_date / created_date can be used (no function on the column).
     */
    @Query(value = """
            SELECT di.id, TRIM(di.batch_no), di.bench_no, di.plant_id, di.casting_date, di.sleeper_type, di.insp_day,
                   COUNT(d.id) AS rejected
            FROM (
                SELECT id, batch_no, bench_no, plant_id, casting_date, sleeper_type, inspection_date AS insp_day
                FROM demoulding_inspection
                WHERE inspection_date BETWEEN :fromDate AND :toDate
                UNION ALL
                SELECT id, batch_no, bench_no, plant_id, casting_date, sleeper_type, DATE(created_date) AS insp_day
                FROM demoulding_inspection
                WHERE inspection_date IS NULL AND created_date >= :fromTs AND created_date < :toTs
            ) di
            LEFT JOIN demoulding_defective_sleepers d
                   ON d.inspection_id = di.id
                  AND (TRIM(COALESCE(d.visual_reason, '')) <> '' OR TRIM(COALESCE(d.dim_reason, '')) <> '')
            GROUP BY di.id, di.batch_no, di.bench_no, di.plant_id, di.casting_date, di.sleeper_type, di.insp_day
            """, nativeQuery = true)
    List<Object[]> getDemouldingInspectionsInRange(@Param("fromDate") LocalDate fromDate,
                                                   @Param("toDate") LocalDate toDate,
                                                   @Param("fromTs") java.time.LocalDateTime fromTs,
                                                   @Param("toTs") java.time.LocalDateTime toTs);

    /**
     * Declared sleepers per bench group (stress plants) and per gang (long-line plants) of the batches cast in the
     * range (a date range instead of a long batch-number list, so the casting_date index is used),
     * from the declared total on the bench / gang (no per-sleeper rows are read).
     * Columns: declaration id, batch_number, plant_id, casting_date, kind ('B' bench / 'G' gang), unit id,
     * bench_no, gang_from, gang_to, gang_no, sleeper_type, sleepers.
     */
    @Query(value = """
            SELECT pd.id, TRIM(pd.batch_number), pd.plant_id, pd.casting_date, 'B', bg.id,
                   bg.bench_no, NULL, NULL, NULL, bg.sleeper_type, COALESCE(bg.total_sleepers, 0)
            FROM production_declaration pd
            JOIN production_stress_chamber ch ON ch.declaration_id = pd.id
            JOIN production_bench_group bg ON bg.chamber_id = ch.id
            WHERE pd.casting_date BETWEEN :castFrom AND :castTo
            UNION ALL
            SELECT pd.id, TRIM(pd.batch_number), pd.plant_id, pd.casting_date, 'G', g.id,
                   NULL, g.gang_from, g.gang_to, g.gang_no, g.sleeper_type, COALESCE(g.total_sleepers, 0)
            FROM production_declaration pd
            JOIN production_longline_gang g ON g.declaration_id = pd.id
            WHERE pd.casting_date BETWEEN :castFrom AND :castTo
            """, nativeQuery = true)
    List<Object[]> getDeclaredSleepersByBenchForBatches(@Param("castFrom") LocalDate castFrom,
                                                        @Param("castTo") LocalDate castTo);

    /**
     * Process inspection report: production declarations cast in the range that the IE has verified
     * (Production Verification = workflow module 11, action VERIFY, status Completed), rejected lots excluded.
     * Each declaration counts on its own (one batch number can be declared again for another sleeper type).
     * Columns: declaration id, batch_number, plant_id, casting_date, total_casted_sleepers,
     * sleeper types of its bench groups / gangs (comma separated).
     */
    @Query(value = """
            SELECT pd.id, TRIM(pd.batch_number), pd.plant_id, pd.casting_date, COALESCE(pd.total_casted_sleepers, 0),
                   CONCAT_WS(',',
                       (SELECT GROUP_CONCAT(DISTINCT TRIM(bg.sleeper_type))
                          FROM production_stress_chamber ch
                          JOIN production_bench_group bg ON bg.chamber_id = ch.id
                         WHERE ch.declaration_id = pd.id),
                       (SELECT GROUP_CONCAT(DISTINCT TRIM(g.sleeper_type))
                          FROM production_longline_gang g
                         WHERE g.declaration_id = pd.id))
            FROM production_declaration pd
            WHERE pd.casting_date BETWEEN :castFrom AND :castTo
              AND COALESCE(pd.lot_status, 'ACTIVE') <> 'REJECTED'
              AND EXISTS (SELECT 1 FROM sleeper_workflow_transaction wt
                           WHERE wt.module_id = 11
                             AND wt.request_id = CAST(pd.id AS CHAR)
                             AND wt.action = 'VERIFY'
                             AND wt.status = 'Completed')
            """, nativeQuery = true)
    List<Object[]> getVerifiedDeclarationsCastInRange(@Param("castFrom") LocalDate castFrom,
                                                      @Param("castTo") LocalDate castTo);

    /**
     * Production declarations (batch ids) of a plant whose final IC is issued: the batch is on a call whose latest
     * status is SEND_CALL_TO_IBS. The IC's batch (ie_batch_summary: plant_id + batch_no + date_casted) is matched to
     * its declaration by plant + batch number + casting date, so a reused batch number does not match the wrong cast.
     * plantId may be null (all plants).
     */
    @Query(value = """
            SELECT DISTINCT pd.id
            FROM ie_batch_summary ibs
            INNER JOIN (
                SELECT request_id, MAX(workflow_transition_id) AS max_id
                FROM sleeper_workflow_transaction
                WHERE workflow_id = 2
                GROUP BY request_id
            ) latest ON CONVERT(TRIM(ibs.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                      = CONVERT(TRIM(latest.request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            INNER JOIN sleeper_workflow_transaction swt ON swt.workflow_transition_id = latest.max_id
            INNER JOIN production_declaration pd
                    ON CONVERT(TRIM(pd.batch_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                     = CONVERT(TRIM(ibs.batch_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci
                   AND REPLACE(CONVERT(pd.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci, ':', '')
                     = REPLACE(CONVERT(ibs.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci, ':', '')
                   AND (ibs.date_casted IS NULL OR pd.casting_date = ibs.date_casted)
            WHERE (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
              AND (:plantId IS NULL OR :plantId = ''
                   OR REPLACE(CONVERT(ibs.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci, ':', '')
                    = REPLACE(CONVERT(:plantId USING utf8mb4) COLLATE utf8mb4_unicode_ci, ':', ''))
            """, nativeQuery = true)
    List<Long> findIcIssuedBatchIdsByPlant(@Param("plantId") String plantId);
}
