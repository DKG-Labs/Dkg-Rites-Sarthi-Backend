package com.sarthi.repository;

import com.sarthi.entity.CallCancellationDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

@Repository
public interface CallCancellationDetailRepository extends JpaRepository<CallCancellationDetail, Long> {
    Optional<CallCancellationDetail> findByCallNumber(String callNumber);
    List<CallCancellationDetail> findByVendorCode(String vendorCode);

    /**
     * Cancellations of a vendor: vendor_code may hold the vendor id or the company name,
     * so also take every cancellation of a call raised by that vendor (inspection_calls.vendor_id).
     */
    // Native: the two tables use different collations, so the comparisons are forced to utf8mb4_unicode_ci
    @Query(value = "SELECT c.* FROM call_cancellation_details c WHERE c.vendor_code IN (:vendorIds) "
            + "OR c.call_number COLLATE utf8mb4_unicode_ci IN (SELECT i.ic_number COLLATE utf8mb4_unicode_ci "
            + "FROM inspection_calls i WHERE i.vendor_id IN (:vendorIds))", nativeQuery = true)
    List<CallCancellationDetail> findForVendor(@Param("vendorIds") Collection<String> vendorIds);

    @Query("SELECT c FROM CallCancellationDetail c WHERE c.callNumber IN :callNumbers")
    List<CallCancellationDetail> findByCallNumberIn(@Param("callNumbers") Collection<String> callNumbers);
}
