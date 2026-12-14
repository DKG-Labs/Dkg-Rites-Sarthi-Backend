package com.sarthi.repository;

import com.sarthi.entity.InventoryEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repository interface for InventoryEntry entity.
 * Provides CRUD operations and custom query methods.
 */
@Repository
public interface InventoryEntryRepository extends JpaRepository<InventoryEntry, Long> {

    /**
     * Find all inventory entries by vendor code
     *
     * @param vendorCode The vendor code to search for
     * @return List of inventory entries for the vendor
     */
    List<InventoryEntry> findByVendorCodeOrderByCreatedDateDesc(String vendorCode);

    /**
     * Find inventory entries by vendor code and status
     *
     * @param vendorCode The vendor code
     * @param status     The inventory status
     * @return List of inventory entries matching the criteria
     */
    List<InventoryEntry> findByVendorCodeAndStatus(String vendorCode, InventoryEntry.InventoryStatus status);

    /**
     * Find inventory entries by heat number
     *
     * @param heatNumber The heat/batch/lot number
     * @return List of inventory entries with the heat number
     */
    List<InventoryEntry> findByHeatNumber(String heatNumber);

    /**
     * Find inventory entries by sub PO number
     *
     * @param subPoNumber The sub PO number
     * @return List of inventory entries with the sub PO number
     */
    List<InventoryEntry> findBySubPoNumber(String subPoNumber);

    /**
     * Check if an entry exists with the given heat number and vendor code
     *
     * @param heatNumber The heat number
     * @param vendorCode The vendor code
     * @return true if exists, false otherwise
     */
    boolean existsByHeatNumberAndVendorCode(String heatNumber, String vendorCode);

    /**
     * Find inventory entry by heat number and TC number combination
     *
     * @param heatNumber The heat number
     * @param tcNumber   The TC number
     * @return Optional inventory entry matching both criteria
     */
    Optional<InventoryEntry> findByHeatNumberAndTcNumber(String heatNumber, String tcNumber);

    List<InventoryEntry> findAllByHeatNumberAndTcNumber(String heatNumber, String tcNumber);

    Optional<InventoryEntry> findByHeatNumberAndTcNumberAndSubPoNumber(String heatNumber, String tcNumber, String subPoNumber);

    List<InventoryEntry> findAllByHeatNumberAndTcNumberAndSubPoNumber(String heatNumber, String tcNumber, String subPoNumber);

    /**
     * Check if an entry exists with the given TC number and vendor code
     *
     * @param tcNumber   The TC number
     * @param vendorCode The vendor code
     * @return true if exists, false otherwise
     */
    boolean existsByTcNumberAndVendorCode(String tcNumber, String vendorCode);

    /**
     * Check if an entry exists with the given TC number and supplier name across all vendors
     * (case-insensitive and whitespace-trimmed)
     *
     * @param tcNumber     The TC number
     * @param supplierName The supplier name
     * @param excludeId    Optional ID to exclude (for update scenarios)
     * @return true if exists, false otherwise
     */
    @Query("""
       SELECT COUNT(e) > 0
       FROM InventoryEntry e
       WHERE LOWER(TRIM(e.tcNumber)) = LOWER(TRIM(:tcNumber))
         AND LOWER(TRIM(e.supplierName)) = LOWER(TRIM(:supplierName))
         AND (:excludeId IS NULL OR e.id <> :excludeId)
       """)
    boolean existsByTcNumberAndSupplierName(
            @Param("tcNumber") String tcNumber,
            @Param("supplierName") String supplierName,
            @Param("excludeId") Long excludeId
    );

    default boolean existsByTcNumberAndSupplierName(String tcNumber, String supplierName) {
        return existsByTcNumberAndSupplierName(tcNumber, supplierName, null);
    }

    /** TC Number exists anywhere in inventory (case/space-insensitive), regardless of supplier/vendor. */
    @Query("""
       SELECT COUNT(e) > 0
       FROM InventoryEntry e
       WHERE LOWER(TRIM(e.tcNumber)) = LOWER(TRIM(:tcNumber))
       """)
    boolean existsByNormalizedTcNumber(@Param("tcNumber") String tcNumber);

    /**
     * Find all inventory entries for a vendor with FRESH_PO status (available
     * inventory)
     *
     * @param vendorCode The vendor code
     * @param status     The inventory status (FRESH_PO for available)
     * @return List of available inventory entries
     */
    List<InventoryEntry> findByVendorCodeAndStatusOrderByCreatedDateDesc(String vendorCode,
                                                                         InventoryEntry.InventoryStatus status);

    /**
     * Find all inventory entries for a set of heat numbers (batch fetch to avoid N+1)
     *
     * @param heatNumbers list of heat numbers
     * @return List of inventory entries matching any of the heat numbers
     */
    List<InventoryEntry> findByHeatNumberIn(List<String> heatNumbers);

    List<InventoryEntry> findByTcNumberIn(List<String> tcNumbers);

    List<InventoryEntry> findByHeatNumberInAndVendorCodeIn(List<String> heatNumbers, List<String> vendorCodes);

    List<InventoryEntry> findByTcNumberInAndVendorCodeIn(List<String> tcNumbers, List<String> vendorCodes);

    /**
     * Find all inventory entries by TC number and vendor code
     * Used to retrieve the tc_file_path (Azure blob URL) for viewing
     *
     * @param tcNumber   The TC number
     * @param vendorCode The vendor code
     * @return List of inventory entries for this TC
     */
    List<InventoryEntry> findByTcNumberAndVendorCode(String tcNumber, String vendorCode);

    @Query(value = "SELECT DISTINCT ie.tc_file_path " +
            "FROM inventory_entries ie " +
            "WHERE ie.tc_file_path IS NOT NULL AND TRIM(ie.tc_file_path) != '' AND (" +
            "    ie.heat_number IN (" +
            "        SELECT rhq.heat_number " +
            "        FROM inspection_calls ic " +
            "        JOIN rm_inspection_details rid ON rid.ic_id = ic.id " +
            "        JOIN rm_heat_quantities rhq ON rhq.rm_detail_id = rid.id " +
            "        WHERE ic.ic_number = :callNo OR ic.ic_number LIKE CONCAT('%', :callNo, '%') " +
            "        UNION " +
            "        SELECT pid.heat_number " +
            "        FROM inspection_calls ic " +
            "        JOIN process_inspection_details pid ON pid.ic_id = ic.id " +
            "        WHERE (ic.ic_number = :callNo OR ic.ic_number LIKE CONCAT('%', :callNo, '%')) " +
            "          AND pid.heat_number IS NOT NULL AND TRIM(pid.heat_number) != '' " +
            "        UNION " +
            "        SELECT prim.heat_number " +
            "        FROM inspection_calls ic " +
            "        JOIN process_rm_ic_mapping prim ON prim.process_ic_id = ic.id " +
            "        WHERE ic.ic_number = :callNo OR ic.ic_number LIKE CONCAT('%', :callNo, '%') " +
            "        UNION " +
            "        SELECT fild.heat_number " +
            "        FROM inspection_calls ic " +
            "        JOIN final_inspection_details fid ON fid.ic_id = ic.id " +
            "        JOIN final_inspection_lot_details fild ON fild.final_detail_id = fid.id " +
            "        WHERE (ic.ic_number = :callNo OR ic.ic_number LIKE CONCAT('%', :callNo, '%')) " +
            "          AND fild.heat_number IS NOT NULL AND TRIM(fild.heat_number) != '' " +
            "        UNION " +
            "        SELECT fpim.heat_number " +
            "        FROM inspection_calls ic " +
            "        JOIN final_process_ic_mapping fpim ON fpim.final_ic_id = ic.id " +
            "        WHERE ic.ic_number = :callNo OR ic.ic_number LIKE CONCAT('%', :callNo, '%') " +
            "    ) " +
            "    OR (ie.tc_number IS NOT NULL AND ie.tc_number IN (" +
            "        SELECT rhq.tc_number " +
            "        FROM inspection_calls ic " +
            "        JOIN rm_inspection_details rid ON rid.ic_id = ic.id " +
            "        JOIN rm_heat_quantities rhq ON rhq.rm_detail_id = rid.id " +
            "        WHERE (ic.ic_number = :callNo OR ic.ic_number LIKE CONCAT('%', :callNo, '%')) " +
            "          AND rhq.tc_number IS NOT NULL AND TRIM(rhq.tc_number) != '' " +
            "        UNION " +
            "        SELECT rid.tc_number " +
            "        FROM inspection_calls ic " +
            "        JOIN rm_inspection_details rid ON rid.ic_id = ic.id " +
            "        WHERE (ic.ic_number = :callNo OR ic.ic_number LIKE CONCAT('%', :callNo, '%')) " +
            "          AND rid.tc_number IS NOT NULL AND TRIM(rid.tc_number) != '' " +
            "    ))" +
            ")", nativeQuery = true)
    List<String> findTcFilePathsByCallNo(@Param("callNo") String callNo);

    /**
     * ERC Raw Material Status: Sum of inventory tc_quantity added by vendor
     */
    @Query(value = """
        SELECT ie.vendor_code,
               MAX(COALESCE(NULLIF(ie.company_name, ''), ie.vendor_name)),
               COALESCE(SUM(ie.tc_quantity), 0)
        FROM inventory_entries ie
        WHERE ie.vendor_code IS NOT NULL AND ie.vendor_code <> ''
          AND (:fromDate IS NULL OR DATE(COALESCE(ie.created_at, ie.tc_date)) >= :fromDate)
          AND (:toDate IS NULL OR DATE(COALESCE(ie.created_at, ie.tc_date)) <= :toDate)
        GROUP BY ie.vendor_code
    """, nativeQuery = true)
    List<Object[]> sumInventoryByVendor(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);
}

