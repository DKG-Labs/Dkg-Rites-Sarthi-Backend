package com.sarthi.repository;

import com.sarthi.entity.VendorFinancialLiability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface VendorFinancialLiabilityRepository extends JpaRepository<VendorFinancialLiability, Long> {
    List<VendorFinancialLiability> findByVendorCode(String vendorCode);

    /** Liabilities of a vendor, matched on vendor_code or on the vendor of the call (vendor_code may be the company name). */
    // Native: the two tables use different collations, so the comparisons are forced to utf8mb4_unicode_ci
    @Query(value = "SELECT l.* FROM vendor_financial_liabilities l WHERE l.vendor_code IN (:vendorIds) "
            + "OR l.call_number COLLATE utf8mb4_unicode_ci IN (SELECT i.ic_number COLLATE utf8mb4_unicode_ci "
            + "FROM inspection_calls i WHERE i.vendor_id IN (:vendorIds))", nativeQuery = true)
    List<VendorFinancialLiability> findForVendor(@Param("vendorIds") Collection<String> vendorIds);
    List<VendorFinancialLiability> findByVendorCodeAndPaymentStatus(String vendorCode, String paymentStatus);
    Optional<VendorFinancialLiability> findByCallNumber(String callNumber);
    boolean existsByVendorCodeAndPaymentStatus(String vendorCode, String paymentStatus);
}
