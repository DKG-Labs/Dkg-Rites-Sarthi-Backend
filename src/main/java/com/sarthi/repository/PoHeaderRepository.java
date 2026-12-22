package com.sarthi.repository;

import com.sarthi.Sleeper.dto.RlyProjection;
import com.sarthi.dto.reports.PoInspection1stLevelStatusDto;
import com.sarthi.entity.PoHeader;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PoHeaderRepository extends JpaRepository<PoHeader, Long> {



	/**
	 * Find PO Header by PO Number.
	 */
	Optional<PoHeader> findByPoNo(String poNo);

	Optional<PoHeader> findFirstByPoNo(String poNo);

	@Query("SELECT h FROM PoHeader h WHERE h.poNo = :poNo OR h.l5PoNo = :poNo OR REPLACE(h.l5PoNo, ' ', '') = REPLACE(:poNo, ' ', '') OR h.poKey = :poNo")
	Optional<PoHeader> findFirstByPoNoOrL5PoNo(@Param("poNo") String poNo);

	List<PoHeader> findByPoNoIn(List<String> poNos);

	@Query(value = """
		SELECT DISTINCT ph.rly_short_name 
		FROM po_header ph 
		WHERE ph.rly_short_name IS NOT NULL 
		AND (
			ph.vendor_code = :poiCode OR 
			ph.vendor_code = CONCAT(':', :poiCode) OR 
			ph.vendor_code = SUBSTRING_INDEX(:poiCode, '/', 1) OR 
			ph.vendor_code = CONCAT(':', SUBSTRING_INDEX(:poiCode, '/', 1)) OR 
			ph.vendor_code IN (SELECT rvp.vendor_code FROM rail_vendor_plant rvp WHERE rvp.plant_id = :poiCode OR rvp.vendor_code = :poiCode) OR 
			ph.vendor_code IN (SELECT ppm.vendor_code FROM railpad_pincode_poi_mapping ppm WHERE ppm.poi_code = :poiCode) OR 
			ph.vendor_code IN (SELECT ppm.vendor_code FROM pincode_poi_mapping ppm WHERE ppm.poi_code = :poiCode)
		)
		ORDER BY ph.rly_short_name ASC
	""", nativeQuery = true)
	List<String> findZonalRailwaysByPoiCode(@Param("poiCode") String poiCode);

	@Query(value = "SELECT DISTINCT ph.rly_short_name FROM po_header ph WHERE ph.rly_short_name IS NOT NULL ORDER BY ph.rly_short_name ASC", nativeQuery = true)
	List<String> findAllZonalRailways();

	@Query(value = """
		SELECT DISTINCT ph.rly_short_name 
		FROM po_header ph 
		WHERE LOWER(TRIM(ph.item_cat_descr)) LIKE '%rail pad%' 
		  AND ph.rly_short_name IS NOT NULL 
		  AND TRIM(ph.rly_short_name) != '' 
		ORDER BY ph.rly_short_name ASC
	""", nativeQuery = true)
	List<String> findRailPadZonalRailways();

	@Query(value = """
		SELECT DISTINCT 
			rvp.plant_id AS poiCode,
			rvp.company_name AS companyName,
			rvp.plant_name AS unitName,
			rvp.plant_name AS address
		FROM po_header ph
		JOIN rail_vendor_plant rvp ON (
			rvp.vendor_code = ph.vendor_code OR 
			rvp.vendor_code = CONCAT(':', ph.vendor_code) OR 
			REPLACE(rvp.vendor_code, ':', '') = REPLACE(ph.vendor_code, ':', '')
		)
		WHERE LOWER(TRIM(ph.item_cat_descr)) LIKE '%rail pad%'
		  AND (:zone IS NULL OR :zone = '' OR ph.rly_short_name = :zone)
		ORDER BY rvp.plant_name ASC
	""", nativeQuery = true)
	List<Object[]> findRailPadVendorPlantsByZone(@Param("zone") String zone);

	/**
	 * Find PO Header by PO Number with items eagerly loaded (JOIN FETCH).
	 * Use this when item data is needed to avoid LazyInitializationException.
	 */
	@Query("SELECT DISTINCT h FROM PoHeader h LEFT JOIN FETCH h.items WHERE h.poNo = :poNo")
	Optional<PoHeader> findByPoNoWithItems(@Param("poNo") String poNo);



    boolean existsByPoKey(String poKey);

    List<PoHeader> findByVendorCode(String vendorCode);

    // @Query("""
    // select distinct h
    // from PoHeader h
    // left join fetch h.items i
    // where h.vendorCode = :vendorCode
    // """)
    // List<PoHeader> findAllByVendorCodeWithItems(String vendorCode);
    @Query("""
                select distinct h
                from PoHeader h
                left join fetch h.items i
                where LOWER(TRIM(REPLACE(h.vendorCode, ':', ''))) = LOWER(TRIM(REPLACE(:vendorCode, ':', '')))
                   OR LOWER(TRIM(h.vendorCode)) = LOWER(TRIM(:vendorCode))
            """)
    List<PoHeader> findAllByVendorCodeWithItems(@Param("vendorCode") String vendorCode);

	@Query("""
       select distinct h
       from PoHeader h
       left join fetch h.items i
       where (LOWER(TRIM(REPLACE(h.vendorCode, ':', ''))) = LOWER(TRIM(REPLACE(:vendorCode, ':', '')))
              OR LOWER(TRIM(h.vendorCode)) = LOWER(TRIM(:vendorCode)))
       and (:itemCatDescr IS NULL OR :itemCatDescr = '' OR LOWER(TRIM(h.itemCatDescr)) = LOWER(TRIM(:itemCatDescr)))
       """)
	List<PoHeader> findAllByVendorCodeAndItemCatDescrWithItems(@Param("vendorCode") String vendorCode, @Param("itemCatDescr") String itemCatDescr);

    /*
     * @Query("""
     * SELECT new com.sarthi.dto.reports.PoInspection1stLevelStatusDto(
     * 0,
     * ph.rlyShortName,
     * ph.poNo,
     * ph.poDate,
     * ph.vendorDetails,
     * ph.inspectingAgency,
     * SUM(pi.qty),
     * null,
     * null,
     * null,
     * null,
     * null,
     * ph.poStatus
     * )
     * FROM PoHeader ph
     * JOIN ph.items pi
     * GROUP BY
     * ph.rlyShortName,
     * ph.poNo,
     * ph.poDate,
     * ph.vendorDetails,
     * ph.inspectingAgency,
     * ph.poStatus
     * """)
     * List<PoInspection1stLevelStatusDto> fetchPoInspectionStatus();
     */
    /*
     * @Query("""
     * SELECT new com.sarthi.dto.reports.PoInspection1stLevelStatusDto(
     * 0,
     * ph.rlyShortName,
     * ph.poNo,
     * ph.poDate,
     * ph.vendorDetails,
     * ph.inspectingAgency,
     * SUM(pi.qty),
     * null,
     * null,
     * null,
     * null,
     * null,
     * ph.poStatus
     * )
     * FROM PoHeader ph
     * JOIN ph.items pi
     * GROUP BY
     * ph.rlyShortName,
     * ph.poNo,
     * ph.poDate,
     * ph.vendorDetails,
     * ph.inspectingAgency,
     * ph.poStatus
     * """)
     * List<PoInspection1stLevelStatusDto> fetchPoInspectionStatus();
     */
    @Query("""
            SELECT new com.sarthi.dto.reports.PoInspection1stLevelStatusDto(
                0,
                ph.rlyShortName,
                ph.poNo,
                ph.poDate,
                ph.vendorDetails,

                COALESCE(ie.rio, ph.inspectingAgency),

                SUM(pi.qty),
                null,
                null,
                null,
                null,
                null,
                ph.poStatus,
                ph.itemCatDescr
            )
            FROM PoHeader ph
            JOIN ph.items pi

            LEFT JOIN PincodePoIMapping ppm
                ON ppm.vendorCode = ph.vendorCode

            LEFT JOIN IEFieldsMapping ie
                ON ie.pinCode = ppm.pinCode

            GROUP BY
                ph.rlyShortName,
                ph.poNo,
                ph.poDate,
                ph.vendorDetails,
                COALESCE(ie.rio, ph.inspectingAgency),
                ph.poStatus,
                ph.itemCatDescr
            """)
    List<PoInspection1stLevelStatusDto> fetchPoInspectionStatus();

    @Query("SELECT COUNT(ph.poNo) FROM PoHeader ph")
    long countTotalPo();

    @Query("SELECT COUNT(ph.poNo) FROM PoHeader ph WHERE ph.itemCatDescr = :itemCatDescr AND LOWER(ph.poNo) NOT LIKE '%dummy%'")
    long countPoByItemCatDescr(@Param("itemCatDescr") String itemCatDescr);

    @Query(value = """
        SELECT COUNT(*) FROM (
            SELECT ph.id
            FROM po_item pi
            JOIN po_header ph ON pi.po_header_id = ph.id
            WHERE (LOWER(ph.item_cat_descr) = LOWER(:itemCatDescr) OR LOWER(ph.item_cat_descr) LIKE CONCAT('%', LOWER(:itemCatDescr), '%') OR (LOWER(:itemCatDescr) LIKE '%rail%pad%' AND (LOWER(ph.item_cat_descr) LIKE '%rail%pad%' OR LOWER(ph.item_cat_descr) LIKE '%railpad%')))
            AND LOWER(ph.po_no) NOT LIKE '%dummy%'
            AND (:startDate IS NULL OR :startDate = '' OR :endDate IS NULL OR :endDate = '' OR DATE(ph.po_date) BETWEEN :startDate AND :endDate)
            AND (:zonalRailway IS NULL OR :zonalRailway = '' OR CONVERT(ph.rly_short_name USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:zonalRailway USING utf8mb4) COLLATE utf8mb4_unicode_ci OR CONVERT(ph.rly_cd USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:zonalRailway USING utf8mb4) COLLATE utf8mb4_unicode_ci)
            AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR :vendorPlantCode = 'all' OR 
                 CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR 
                 CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(CONCAT(':', :vendorPlantCode) USING utf8mb4) COLLATE utf8mb4_unicode_ci OR 
                 CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(SUBSTRING_INDEX(:vendorPlantCode, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci OR 
                 CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(CONCAT(':', SUBSTRING_INDEX(:vendorPlantCode, '/', 1)) USING utf8mb4) COLLATE utf8mb4_unicode_ci OR 
                 CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci IN (SELECT CONVERT(rvp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci FROM rail_vendor_plant rvp WHERE CONVERT(rvp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR CONVERT(rvp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR CONVERT(rvp.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR CONVERT(rvp.plant_name USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%')) OR 
                 CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci IN (SELECT CONVERT(ppm.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci FROM railpad_pincode_poi_mapping ppm WHERE CONVERT(ppm.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR CONVERT(ppm.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%')) OR 
                 CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci IN (SELECT CONVERT(ppm.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci FROM pincode_poi_mapping ppm WHERE CONVERT(ppm.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR CONVERT(ppm.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%')) OR
                 CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci IN (SELECT CONVERT(vp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci FROM vendor_plant vp WHERE CONVERT(vp.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR CONVERT(vp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR CONVERT(vp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci) OR
                 CONVERT(ph.vendor_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
                 CONVERT(ph.firm_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
                 REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.vendor_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
                 REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(ph.vendor_details), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
                 REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.firm_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
                 REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(NULLIF(TRIM(ph.firm_details), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%')
            )
            GROUP BY ph.id, ph.po_no, ph.rly_short_name, ph.po_date, ph.vendor_details, pi.uom
            HAVING SUM(pi.qty) > 0
        ) AS t
    """, nativeQuery = true)
    long countFilteredPoByItemCatDescr(
            @Param("itemCatDescr") String itemCatDescr,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway);

    @Query("""
    SELECT DISTINCT p.rlyCd AS rlyCd, p.rlyShortName AS rlyShortName
    FROM PoHeader p
    WHERE p.rlyCd IS NOT NULL
""")
    List<RlyProjection> getUniqueRlyList();

    @Query("""
SELECT p
FROM PoHeader p
WHERE p.poDate BETWEEN :startDate AND :endDate
AND UPPER(p.itemCatDescr) = 'ELASTIC RAIL CLIPS'
""")
    List<PoHeader> findElasticRailClipsPoHeaders(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

	@Query("SELECT DISTINCT h FROM PoHeader h LEFT JOIN FETCH h.items WHERE h.itemCatDescr IS NOT NULL AND LOWER(h.itemCatDescr) LIKE '%rail pad%'")
	List<PoHeader> findRailPadPoHeadersWithItems();

	@Query(value = """
        SELECT 
            ph.rly_short_name AS rly,
            ph.po_no AS poNo,
            COALESCE(ph.firm_details, SUBSTRING_INDEX(ph.vendor_details, '~', 1)) AS manufacturer,
            (SELECT SUM(pi.qty) FROM po_item pi WHERE pi.po_header_id = ph.id) AS poQty,
            (SELECT MIN(pi.uom) FROM po_item pi WHERE pi.po_header_id = ph.id) AS uom,
            COALESCE((
                SELECT SUM(r.accepted_qty)
                FROM rail_final_inspection_lot_results r
                JOIN rail_inspection_call ic ON CONVERT(r.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
                WHERE CONVERT((CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
                  AND r.date_of_inspection BETWEEN :startDate AND :endDate
            ), 0) AS dispatchedMonthly,
            COALESCE((
                SELECT SUM(r.accepted_qty)
                FROM rail_final_inspection_lot_results r
                JOIN rail_inspection_call ic ON CONVERT(r.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ic.call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
                WHERE CONVERT((CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            ), 0) AS totalDispatched
        FROM po_header ph
        LEFT JOIN pincode_poi_mapping p ON CONVERT(p.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci OR CONVERT(p.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ph.firm_details USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN ie_pincode_poi_mapping ipm ON CONVERT(ipm.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(p.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci AND ipm.ie_type = 'PRIMARY'
        LEFT JOIN ie_profile ip ON CONVERT(ip.employee_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ipm.employee_code USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE LOWER(ph.item_cat_descr) LIKE '%rail pad%'

          AND (:zone IS NULL OR :zone = '' OR CONVERT(ph.rly_short_name USING utf8mb4) COLLATE utf8mb4_unicode_ci = :zone)
          AND (:vendor IS NULL OR :vendor = '' OR CONVERT(ph.firm_details USING utf8mb4) COLLATE utf8mb4_unicode_ci = :vendor OR CONVERT(SUBSTRING_INDEX(ph.vendor_details, '~', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci = :vendor)
          AND (:rio IS NULL OR :rio = '' OR CONVERT(UPPER(ip.rio) USING utf8mb4) COLLATE utf8mb4_unicode_ci = UPPER(:rio))
        GROUP BY ph.id, ph.po_no, ph.rly_short_name, ph.firm_details, ph.vendor_details
        ORDER BY ph.po_date DESC, ph.id DESC
    """, nativeQuery = true)
    List<Object[]> fetchRailPadMonthlyProgress(
        @Param("startDate") java.time.LocalDate startDate,
        @Param("endDate") java.time.LocalDate endDate,
        @Param("rio") String rio,
        @Param("zone") String zone,
        @Param("vendor") String vendor);

	@Query("SELECT DISTINCT h.firmDetails, h.vendorCode FROM PoHeader h WHERE h.itemCatDescr IS NOT NULL AND LOWER(h.itemCatDescr) LIKE '%rail pad%' ORDER BY h.firmDetails ASC")
	List<Object[]> findDistinctRailPadVendors();

    List<PoHeader> findByCaseNoIsNull();

    Optional<PoHeader> findByPoKey(String poKey);

    Optional<PoHeader> findFirstByPoKey(String poKey);

	@Query(value = """
    SELECT rly_short_name
    FROM po_header
    WHERE vendor_code = :vendorCode
      AND item_cat_descr = 'Elastic Rail Clips'
    ORDER BY id DESC
    LIMIT 1
    """, nativeQuery = true)
	String findRlyShortNameByVendorCode(@Param("vendorCode") String vendorCode);

    /** PO item rates for many cases in one query: [case_no, item_sr_no, rate, value, basic_value, qty]. */
    @Query(value = """
    SELECT h.case_no, i.item_sr_no, i.rate, i.value, i.basic_value, i.qty
    FROM po_item i
    JOIN po_header h ON h.id = i.po_header_id
    WHERE h.case_no IN (:caseNos)
    ORDER BY h.id DESC, i.id
    """, nativeQuery = true)
    List<Object[]> findItemRatesByCaseNos(@Param("caseNos") java.util.Collection<String> caseNos);

    /** Total PO value per case (sum of po_item.value of the latest PO header of the case): [case_no, total_value]. */
    @Query(value = """
    SELECT h.case_no, SUM(COALESCE(i.value, 0))
    FROM po_item i
    JOIN po_header h ON h.id = i.po_header_id
    WHERE h.id IN (SELECT MAX(h2.id) FROM po_header h2 WHERE h2.case_no IN (:caseNos) GROUP BY h2.case_no)
    GROUP BY h.case_no
    """, nativeQuery = true)
    List<Object[]> findPoTotalValueByCaseNos(@Param("caseNos") java.util.Collection<String> caseNos);

    /** PO item unit and description for many cases in one query: [case_no, item_sr_no, uom, uom_cd, item_desc]. */
    @Query(value = """
    SELECT h.case_no, i.item_sr_no, i.uom, i.uom_cd, i.item_desc
    FROM po_item i
    JOIN po_header h ON h.id = i.po_header_id
    WHERE h.case_no IN (:caseNos)
    ORDER BY h.id DESC, i.id
    """, nativeQuery = true)
    List<Object[]> findItemUomByCaseNos(@Param("caseNos") java.util.Collection<String> caseNos);

}
