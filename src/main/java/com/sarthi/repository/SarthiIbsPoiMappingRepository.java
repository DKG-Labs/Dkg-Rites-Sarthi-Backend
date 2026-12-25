package com.sarthi.repository;

import com.sarthi.entity.IBS.SarthiIbsPoiMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SarthiIbsPoiMappingRepository extends JpaRepository<SarthiIbsPoiMapping, Long> {

    Optional<SarthiIbsPoiMapping> findByPoiCodeAndProductType(String poiCode, String productType);

    Optional<SarthiIbsPoiMapping> findByPoiCode(String poiCode);

    @Query("SELECT s FROM SarthiIbsPoiMapping s WHERE (LOWER(s.poiCode) = LOWER(:poiCode) OR LOWER(s.poiCode) = LOWER(CONCAT(':', :poiCode)) OR LOWER(REPLACE(s.poiCode, ':', '')) = LOWER(REPLACE(:poiCode, ':', ''))) AND (:productType IS NULL OR LOWER(s.productType) = LOWER(:productType))")
    List<SarthiIbsPoiMapping> findFlexibleMatch(@Param("poiCode") String poiCode, @Param("productType") String productType);

    default Optional<SarthiIbsPoiMapping> findBestMatch(String poiCode, String productType) {
        if (poiCode == null || poiCode.trim().isEmpty()) return Optional.empty();
        List<SarthiIbsPoiMapping> list = findFlexibleMatch(poiCode.trim(), productType);
        return list != null && !list.isEmpty() ? Optional.of(list.get(0)) : Optional.empty();
    }

    /** Legacy rows saved without a product (product_type NULL or blank) for this POI. */
    @Query("SELECT s FROM SarthiIbsPoiMapping s WHERE (LOWER(s.poiCode) = LOWER(:poiCode) OR LOWER(s.poiCode) = LOWER(CONCAT(':', :poiCode)) OR LOWER(REPLACE(s.poiCode, ':', '')) = LOWER(REPLACE(:poiCode, ':', ''))) AND (s.productType IS NULL OR TRIM(s.productType) = '')")
    List<SarthiIbsPoiMapping> findFlexibleMatchWithoutProduct(@Param("poiCode") String poiCode);

    /**
     * The IBS row of this POI for one product (erc / sleeper / railpad), else a legacy row with no product.
     * Never returns another product's row: ERC POI28 and Rail Pad POI28 are different plants.
     */
    default Optional<SarthiIbsPoiMapping> findForProduct(String poiCode, String productType) {
        Optional<SarthiIbsPoiMapping> own = findBestMatch(poiCode, productType);
        if (own.isPresent() || poiCode == null || poiCode.trim().isEmpty()) return own;
        List<SarthiIbsPoiMapping> legacy = findFlexibleMatchWithoutProduct(poiCode.trim());
        return legacy != null && !legacy.isEmpty() ? Optional.of(legacy.get(0)) : Optional.empty();
    }
}

