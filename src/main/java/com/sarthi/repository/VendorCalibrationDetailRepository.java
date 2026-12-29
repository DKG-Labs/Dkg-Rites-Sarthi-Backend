package com.sarthi.repository;

import com.sarthi.entity.VendorCalibrationDetail;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VendorCalibrationDetailRepository extends JpaRepository<VendorCalibrationDetail, Long> {

    List<VendorCalibrationDetail> findByVendorCalibrationHeaderId(Long headerId);

    /** Items whose PDF is still stored inline (base64 data URL) — for the one-time move to Azure Blob. */
    @Query("select d.id from VendorCalibrationDetail d where d.itemCertificateFile like 'data:%'")
    List<Long> findIdsWithInlineFile(Pageable page);
}
