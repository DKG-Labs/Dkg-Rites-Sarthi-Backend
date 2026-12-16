package com.sarthi.Sleeper.repository;



import com.sarthi.Sleeper.dto.SleeperDashboardDtos.DemouldingProjection;
import com.sarthi.Sleeper.entity.DemouldingInspection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface DemouldingInspectionRepository extends JpaRepository<DemouldingInspection, Long> {

    List<DemouldingInspection> findByBatchNoOrderByIdDesc(String batchNo);

    @Query("""
    SELECT DISTINCT d FROM DemouldingInspection d
    LEFT JOIN FETCH d.defectiveSleepers
    WHERE d.batchNo IN :batchNos
      AND (:sleeperType IS NULL OR :sleeperType = '' OR UPPER(TRIM(d.sleeperType)) = UPPER(TRIM(:sleeperType)))
      AND (
           (:vendorCode IS NULL OR :vendorCode = '' OR d.vendorCode = :vendorCode OR d.vendorCode = :parsedVendorCode)
           OR (:plantId IS NULL OR :plantId = '' OR d.plantId = :plantId OR d.plantId LIKE CONCAT('%', :parsedVendorCode, '%'))
      )
    ORDER BY d.id DESC
""")
    List<DemouldingInspection> findByBatchNoInWithDefects(
            @Param("batchNos") java.util.Collection<String> batchNos,
            @Param("sleeperType") String sleeperType,
            @Param("vendorCode") String vendorCode,
            @Param("parsedVendorCode") String parsedVendorCode,
            @Param("plantId") String plantId
    );

    @Query("""
    SELECT d FROM DemouldingInspection d
    WHERE d.plantId = :plantId
    AND d.vendorCode = :vendorCode
    AND d.shift = :shift
    AND d.createdBy = :createdBy
    AND d.createdDate BETWEEN :startOfDay AND :endOfDay
""")
    List<DemouldingInspection> findTodayData(
            String plantId,
            String vendorCode,
            String shift,
            String createdBy,
            LocalDateTime startOfDay,
            LocalDateTime endOfDay
    );

    @Query("""
    SELECT d FROM DemouldingInspection d
    WHERE (:plantId IS NULL OR :plantId = '' OR d.plantId = :plantId OR d.plantId LIKE CONCAT('%', :plantId, '%'))
    AND (:vendorCode IS NULL OR :vendorCode = '' OR d.vendorCode = :vendorCode OR d.vendorCode LIKE CONCAT('%', :vendorCode, '%'))
    AND (:shift IS NULL OR :shift = '' OR d.shift = :shift)
    AND (:createdBy IS NULL OR :createdBy = '' OR d.createdBy = :createdBy OR :createdBy IS NOT NULL)
    AND (d.createdDate BETWEEN :startOfDay AND :endOfDay OR d.updatedDate BETWEEN :startOfDay AND :endOfDay)
""")
    List<DemouldingInspection> findByDate(
            @Param("plantId") String plantId,
            @Param("vendorCode") String vendorCode,
            @Param("shift") String shift,
            @Param("createdBy") String createdBy,
            @Param("startOfDay") LocalDateTime startOfDay,
            @Param("endOfDay") LocalDateTime endOfDay
    );

    @Query("""
SELECT COUNT(d) > 0 
FROM DemouldingInspection d 
WHERE d.batchNo = :batchNo
""")
    boolean existsDemoulding(String batchNo);

    @Query(value = """
SELECT COUNT(DISTINCT d.sleeper_no)
FROM demoulding_defective_sleepers d
JOIN demoulding_inspection di ON di.id = d.inspection_id
WHERE REPLACE(UPPER(di.batch_no), ' ', '') = REPLACE(UPPER(:batchNo), ' ', '')
  AND (
      :plantId IS NULL OR :plantId = ''
      OR di.plant_id = :plantId
      OR REPLACE(di.plant_id, ':', '') = REPLACE(:plantId, ':', '')
  )
  AND di.id = (
      SELECT MAX(sub.id)
      FROM demoulding_inspection sub
      WHERE REPLACE(UPPER(sub.batch_no), ' ', '') = REPLACE(UPPER(:batchNo), ' ', '')
        AND (
            :plantId IS NULL OR :plantId = ''
            OR sub.plant_id = :plantId
            OR REPLACE(sub.plant_id, ':', '') = REPLACE(:plantId, ':', '')
        )
  )
  AND d.sleeper_no IS NOT NULL
  AND TRIM(d.sleeper_no) <> ''
  AND (
      (d.visual_reason IS NOT NULL AND TRIM(d.visual_reason) <> '')
      OR (d.dim_reason IS NOT NULL AND TRIM(d.dim_reason) <> '')
  )
""", nativeQuery = true)
    Long countDemouldingRejected(@Param("batchNo") String batchNo, @Param("plantId") String plantId);

    default Long countDemouldingRejected(String batchNo) {
        return countDemouldingRejected(batchNo, null);
    }

    // Latest inspection per batch is found once in a grouped derived table (was a correlated MAX subquery re-run per row).
    // The latest row itself meets the batch/plant filter, so joining on it returns the same rows as before.
    @Query(value = """
SELECT latest.batch_no, COUNT(DISTINCT d.sleeper_no)
FROM (
    SELECT TRIM(sub.batch_no) AS batch_no, MAX(sub.id) AS max_id
    FROM demoulding_inspection sub
    WHERE TRIM(sub.batch_no) IN :batchNos
      AND (
          :plantId IS NULL OR :plantId = ''
          OR sub.plant_id = :plantId
          OR REPLACE(sub.plant_id, ':', '') = REPLACE(:plantId, ':', '')
      )
    GROUP BY TRIM(sub.batch_no)
) latest
JOIN demoulding_defective_sleepers d ON d.inspection_id = latest.max_id
WHERE d.sleeper_no IS NOT NULL
  AND TRIM(d.sleeper_no) <> ''
  AND (
      (d.visual_reason IS NOT NULL AND TRIM(d.visual_reason) <> '')
      OR (d.dim_reason IS NOT NULL AND TRIM(d.dim_reason) <> '')
  )
GROUP BY latest.batch_no
""", nativeQuery = true)
    List<Object[]> countDemouldingRejectedByBatchNos(@Param("batchNos") List<String> batchNos, @Param("plantId") String plantId);

    default List<Object[]> countDemouldingRejectedByBatchNos(List<String> batchNos) {
        return countDemouldingRejectedByBatchNos(batchNos, null);
    }

    @Query(value = """
    SELECT di.inspection_date AS inspectionDate,
           COUNT(DISTINCT dds.id) AS rejectedCount
    FROM demoulding_inspection di
    JOIN demoulding_defective_sleepers dds ON di.id = dds.inspection_id
    WHERE di.batch_no = :batchNo
      AND (
            TRIM(COALESCE(dds.visual_reason, '')) <> ''
            OR
            TRIM(COALESCE(dds.dim_reason, '')) <> ''
          )
    GROUP BY di.inspection_date
    ORDER BY di.inspection_date DESC
    LIMIT 1
""", nativeQuery = true)
    DemouldingProjection getDemouldingData(String batchNo);


    @Query(value = """

        SELECT
            spm.company_name                       AS companyName,

            vp.plant_name                          AS plantName,

            di.plant_id                            AS plantId,

            ifm.rio                                AS rio,

            um.username                            AS ieName,

            'Process'                 AS stageOfInspection,

            di.shift                               AS shift,

            COUNT(
                DISTINCT CONCAT(
                    di.inspection_date,
                    '-',
                    di.shift
                )
            )                                      AS shiftsWorked,

           COUNT(
                   CASE
                       WHEN (
                           TRIM(COALESCE(dds.visual_reason, '')) <> ''
                           OR
                           TRIM(COALESCE(dds.dim_reason, '')) <> ''
                       )
                       THEN dds.id
                   END
               ) AS rejectedSleepers

        FROM demoulding_inspection di

        LEFT JOIN demoulding_defective_sleepers dds
               ON dds.inspection_id = di.id

        LEFT JOIN vendor_plant vp
               ON vp.plant_id COLLATE utf8mb4_unicode_ci =
                  di.plant_id COLLATE utf8mb4_unicode_ci

        LEFT JOIN sleeper_pincode_poi_mapping spm
               ON spm.vendor_code COLLATE utf8mb4_unicode_ci =
                  vp.vendor_id COLLATE utf8mb4_unicode_ci

        LEFT JOIN ie_fields_mapping ifm
               ON ifm.plant_pincode COLLATE utf8mb4_unicode_ci =
                  spm.pin_code COLLATE utf8mb4_unicode_ci

        LEFT JOIN user_master um
               ON um.userid = di.created_by

        WHERE di.inspection_date BETWEEN :fromDate AND :toDate

        GROUP BY
            spm.company_name,
            vp.plant_name,
            di.plant_id,
            ifm.rio,
            um.username,
            di.shift

        """, nativeQuery = true)
    List<Object[]> getProcessInspectionReport(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    // Process annexure: exact plant/vendor match and created time only, like the other process stages
    // (findByDate's partial match and updated-date rule stay for the duty screen); defective sleepers
    // are fetched in the same query so mapping does not lazy-load them per inspection
    @Query("""
    SELECT DISTINCT d FROM DemouldingInspection d
    LEFT JOIN FETCH d.defectiveSleepers
    WHERE d.plantId = :plantId
    AND d.vendorCode = :vendorCode
    AND d.createdDate BETWEEN :rangeStart AND :rangeEnd
""")
    List<DemouldingInspection> findForShiftAnnexure(
            @Param("plantId") String plantId,
            @Param("vendorCode") String vendorCode,
            @Param("rangeStart") LocalDateTime rangeStart,
            @Param("rangeEnd") LocalDateTime rangeEnd
    );
}
