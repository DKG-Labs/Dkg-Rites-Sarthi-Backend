package com.sarthi.SRailPad.repository.dashboard;

import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * Railway Board → Rail Pad → Process Inspection Quality (plant-wise).
 * One row per plant; every quantity in Nos (pieces). Inspected Sets (offered sets of calls on a "Set" PO item)
 * is returned as extra info only. Bulk GROUP BY queries — no N+1.
 * Plant ids are stored with and without a leading ':' — every query groups / filters on the cleaned value.
 */
public interface RailPadProcessQualityRepository extends Repository<RailInspectionCall, Long> {

    String PLANT_KEY = "TRIM(LEADING ':' FROM TRIM(ic.plant_id))";
    String PO_NO = "(CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', 1) ELSE ic.po_no END)";
    String PO_SR = "(CASE WHEN ic.po_no LIKE '%/%' THEN SUBSTRING_INDEX(ic.po_no, '/', -1) ELSE ic.po_sr END)";
    String CALL_PO_ITEM_JOIN =
            " LEFT JOIN po_header ph ON ph.po_no COLLATE utf8mb4_unicode_ci = " + PO_NO + " COLLATE utf8mb4_unicode_ci"
            + " LEFT JOIN po_item pi ON pi.po_header_id = ph.id"
            + " AND pi.item_sr_no COLLATE utf8mb4_unicode_ci = " + PO_SR + " COLLATE utf8mb4_unicode_ci ";
    String PROCESS_IC_DATE = " COALESCE(r.inspection_date, r.inspection_end_date, DATE(r.created_at)) ";
    String OPEN_CALL = """
         UPPER(COALESCE(ic.status, '')) NOT LIKE '%CANCEL%'
         AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%COMPLETE%'
         AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%IC_ISSUED%'
         AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%WITHDRAW%'
         AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%REJECT%'
         AND UPPER(COALESCE(ic.status, '')) <> 'BLOCKED'
        """;

    /** [0] vendorCode, [1] plantId, [2] plantName, [3] companyName */
    @Query(value = """
        SELECT vp.vendor_code, vp.plant_id, MAX(vp.plant_name), MAX(vp.company_name)
        FROM rail_vendor_plant vp
        GROUP BY vp.vendor_code, vp.plant_id
        """, nativeQuery = true)
    List<Object[]> findPlantNames();

    /** Vendor (company) names. [0] vendorCode (':' removed), [1] poiCode (':' removed), [2] companyName */
    @Query(value = """
        SELECT REPLACE(TRIM(m.vendor_code), ':', ''), REPLACE(TRIM(m.poi_code), ':', ''), m.company_name
        FROM railpad_pincode_poi_mapping m
        WHERE m.company_name IS NOT NULL AND TRIM(m.company_name) <> ''
        """, nativeQuery = true)
    List<Object[]> findCompanyNames();

    /** Production declared (all statuses), Nos. [0] vendorCode, [1] plantKey, [2] producedNos */
    @Query(value = """
        SELECT MAX(d.vendor_code), TRIM(LEADING ':' FROM TRIM(d.plant_id)) AS plant_key, COALESCE(SUM(b.quantity), 0)
        FROM rail_production_declaration d
        JOIN rail_production_product p ON p.declaration_id = d.id
        JOIN rail_production_batch b ON b.product_id = p.id
        WHERE COALESCE(d.is_active, 1) = 1
          AND d.production_date BETWEEN :startDate AND :endDate
        GROUP BY plant_key
        """, nativeQuery = true)
    List<Object[]> findProducedByPlant(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /** Process IC qty. [0] vendorCode, [1] plantKey, [2] inspectedNos, [3] inspectedSets (Set PO items only) */
    @Query(value = "SELECT MAX(ic.vendor_code), " + PLANT_KEY + " AS plant_key,"
            + " COALESCE(SUM(r.total_manufactured_qty), 0),"
            + " COALESCE(SUM(CASE WHEN UPPER(COALESCE(pi.uom, '')) LIKE 'SET%' THEN r.offered_sets ELSE 0 END), 0)"
            + " FROM rail_process_inspection_result r"
            + " JOIN rail_inspection_call ic ON r.inspection_call_id = ic.id"
            + CALL_PO_ITEM_JOIN
            + " WHERE" + PROCESS_IC_DATE + "BETWEEN :startDate AND :endDate"
            + " GROUP BY plant_key", nativeQuery = true)
    List<Object[]> findInspectedByPlant(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /** Final IC accepted qty, Nos (all lots). [0] vendorCode, [1] plantKey, [2] acceptedNos */
    @Query(value = "SELECT MAX(ic.vendor_code), " + PLANT_KEY + " AS plant_key, COALESCE(SUM(fr.accepted_qty), 0)"
            + " FROM rail_final_inspection_lot_results fr"
            + " JOIN rail_inspection_call ic ON fr.call_no COLLATE utf8mb4_unicode_ci = ic.call_no COLLATE utf8mb4_unicode_ci"
            + " WHERE fr.date_of_inspection BETWEEN :startDate AND :endDate"
            + " GROUP BY plant_key", nativeQuery = true)
    List<Object[]> findAcceptedByPlant(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /** Process rejections by reason, Nos. [0] vendorCode, [1] plantKey, [2] reason, [3] sumQty, [4] rowCount */
    @Query(value = "SELECT MAX(ic.vendor_code), " + PLANT_KEY + " AS plant_key, b.reason_for_rejection,"
            + " COALESCE(SUM(b.qty_rejected), 0), COUNT(*)"
            + " FROM rail_process_inspection_batch b"
            + " JOIN rail_process_inspection_result r ON b.result_id = r.id"
            + " JOIN rail_inspection_call ic ON r.inspection_call_id = ic.id"
            + " WHERE" + PROCESS_IC_DATE + "BETWEEN :startDate AND :endDate"
            + " AND COALESCE(b.qty_rejected, 0) > 0"
            + " GROUP BY plant_key, b.reason_for_rejection", nativeQuery = true)
    List<Object[]> findRejectionsByPlant(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /**
     * Production verification (process IC) totals, Nos.
     * [0] vendorCode, [1] plantKey, [2] inspectedNos, [3] acceptedNos, [4] rejectedNos
     */
    @Query(value = "SELECT MAX(ic.vendor_code), " + PLANT_KEY + " AS plant_key,"
            + " COALESCE(SUM(r.total_manufactured_qty), 0),"
            + " COALESCE(SUM(COALESCE(r.total_accepted_qty,"
            + "   COALESCE(r.total_manufactured_qty, 0) - COALESCE(r.total_rejected_qty, 0))), 0),"
            + " COALESCE(SUM(r.total_rejected_qty), 0)"
            + " FROM rail_process_inspection_result r"
            + " JOIN rail_inspection_call ic ON r.inspection_call_id = ic.id"
            + " WHERE" + PROCESS_IC_DATE + "BETWEEN :startDate AND :endDate"
            + " GROUP BY plant_key", nativeQuery = true)
    List<Object[]> findProcessTotalsByPlant(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /** Final calls whose IC is made — offered qty in Nos (total_qty). [0] vendorCode, [1] plantKey, [2] offeredNos */
    @Query(value = "SELECT MAX(ic.vendor_code), " + PLANT_KEY + " AS plant_key, COALESCE(SUM(ic.total_qty), 0)"
            + " FROM rail_inspection_call ic"
            + " WHERE UPPER(COALESCE(ic.call_type, 'FINAL')) LIKE 'FINAL%'"
            + " AND (UPPER(COALESCE(ic.status, '')) LIKE '%IC_ISSUED%' OR UPPER(COALESCE(ic.status, '')) LIKE '%COMPLETE%')"
            + " AND DATE(ic.created_at) BETWEEN :startDate AND :endDate"
            + " GROUP BY plant_key", nativeQuery = true)
    List<Object[]> findFinalOfferedByPlant(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    /** Month-wise process IC qty for one plant, Nos. [0] yyyy-MM, [1] inspectedNos */
    @Query(value = "SELECT DATE_FORMAT(" + PROCESS_IC_DATE + ", '%Y-%m') AS ym, COALESCE(SUM(r.total_manufactured_qty), 0)"
            + " FROM rail_process_inspection_result r"
            + " JOIN rail_inspection_call ic ON r.inspection_call_id = ic.id"
            + " WHERE " + PLANT_KEY + " = :plantId"
            + " AND" + PROCESS_IC_DATE + "BETWEEN :startDate AND :endDate"
            + " GROUP BY ym ORDER BY ym", nativeQuery = true)
    List<Object[]> findMonthlyInspected(@Param("plantId") String plantId, @Param("startDate") LocalDate startDate,
                                        @Param("endDate") LocalDate endDate);

    /** Month-wise rejections for one plant, Nos. [0] yyyy-MM, [1] reason, [2] sumQty, [3] rowCount */
    @Query(value = "SELECT DATE_FORMAT(" + PROCESS_IC_DATE + ", '%Y-%m') AS ym, b.reason_for_rejection,"
            + " COALESCE(SUM(b.qty_rejected), 0), COUNT(*)"
            + " FROM rail_process_inspection_batch b"
            + " JOIN rail_process_inspection_result r ON b.result_id = r.id"
            + " JOIN rail_inspection_call ic ON r.inspection_call_id = ic.id"
            + " WHERE " + PLANT_KEY + " = :plantId"
            + " AND" + PROCESS_IC_DATE + "BETWEEN :startDate AND :endDate"
            + " AND COALESCE(b.qty_rejected, 0) > 0"
            + " GROUP BY ym, b.reason_for_rejection ORDER BY ym", nativeQuery = true)
    List<Object[]> findMonthlyRejections(@Param("plantId") String plantId, @Param("startDate") LocalDate startDate,
                                         @Param("endDate") LocalDate endDate);

    /** PO-wise details for one plant. [0] poNo (as on call), [1] poDate, [2] poQty (PO item unit), [3] openCalls */
    @Query(value = "SELECT ic.po_no, MAX(DATE(ph.po_date)), MAX(COALESCE(pi.qty, 0)),"
            + " SUM(CASE WHEN" + OPEN_CALL + "THEN 1 ELSE 0 END)"
            + " FROM rail_inspection_call ic"
            + CALL_PO_ITEM_JOIN
            + " WHERE " + PLANT_KEY + " = :plantId"
            + " GROUP BY ic.po_no ORDER BY ic.po_no", nativeQuery = true)
    List<Object[]> findPlantPoDetails(@Param("plantId") String plantId);

    /**
     * Open calls of one PO at one plant.
     * [0] callNo, [1] callDate, [2] desiredDate, [3] offeredQty, [4] stage, [5] status, [6] place
     */
    @Query(value = "SELECT ic.call_no, DATE(ic.created_at), ic.inspection_date,"
            + " COALESCE(ic.total_qty, ic.no_of_sets, 0), ic.call_type, ic.status,"
            + " (SELECT MAX(vp.plant_name) FROM rail_vendor_plant vp WHERE vp.vendor_code = ic.vendor_code AND vp.plant_id = ic.plant_id)"
            + " FROM rail_inspection_call ic"
            + " WHERE ic.po_no = :poNo AND " + PLANT_KEY + " = :plantId AND" + OPEN_CALL
            + " ORDER BY ic.created_at DESC", nativeQuery = true)
    List<Object[]> findOpenCalls(@Param("poNo") String poNo, @Param("plantId") String plantId);
}
