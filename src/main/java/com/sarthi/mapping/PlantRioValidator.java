package com.sarthi.mapping;

import com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants;
import com.sarthi.SRailPad.repository.RailVendorPlantsRepository;
import com.sarthi.Sleeper.entity.VendorPlant;
import com.sarthi.Sleeper.repository.VendorPlantRepository;
import com.sarthi.entity.IEFieldsMapping;
import com.sarthi.entity.PincodePoIMapping;
import com.sarthi.repository.IeFieldsMappingRepository;
import com.sarthi.repository.PincodePoIMappingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Blocks a new IE-to-plant mapping when the plant has no RIO.
 * Plant RIO source: ERC = ie_fields_mapping (by plant pincode, product ERC),
 * Sleeper = vendor_plant.rio, Rail Pad = rail_vendor_plant.rio.
 * Existing mappings are not checked; callers run this only for a new plant link.
 */
@Component
@RequiredArgsConstructor
public class PlantRioValidator {

    private static final String ERC = "ERC";

    private final PincodePoIMappingRepository pincodePoIMappingRepository;
    private final IeFieldsMappingRepository ieFieldsMappingRepository;
    private final VendorPlantRepository vendorPlantRepository;
    private final RailVendorPlantsRepository railVendorPlantsRepository;

    /** ERC plant = POI in pincode_poi_mapping; RIO from ie_fields_mapping by its pincode. */
    public void requireErcPlantRio(String poiCode) {
        String poi = trim(poiCode);
        if (poi.isEmpty()) return;
        PincodePoIMapping plant = pincodePoIMappingRepository.findFirstByPoiCode(poi)
                .orElseThrow(() -> notFound("POI " + poi));
        String pin = trim(plant.getPinCode());
        boolean hasRio = !pin.isEmpty() && ieFieldsMappingRepository.findFirstByPinCodeAndProduct(pin, ERC)
                .map(IEFieldsMapping::getRio).map(PlantRioValidator::trim).filter(r -> !r.isEmpty()).isPresent();
        if (!hasRio) {
            throw new MappingValidationException("Cannot map " + name(plant.getUnitName(), plant.getCompanyName()) + " (" + poi
                    + "): no RIO is set for this plant. Please add pincode " + (pin.isEmpty() ? "-" : pin)
                    + " with its RIO in IE Fields Mapping, then try again.");
        }
    }

    public void requireSleeperPlantRio(String plantId) {
        String id = trim(plantId);
        if (id.isEmpty()) return;
        VendorPlant plant = findByIdVariants(id, vendorPlantRepository::findByPlantId)
                .orElseThrow(() -> notFound("plant " + id));
        requireVendorPlantRio(plant.getRio(), plant.getPlantName(), plant.getCompanyName(), id);
    }

    public void requireRailPlantRio(String plantId) {
        String id = trim(plantId);
        if (id.isEmpty()) return;
        RailVendorPlants plant = findByIdVariants(id, railVendorPlantsRepository::findByPlantId)
                .orElseThrow(() -> notFound("plant " + id));
        requireVendorPlantRio(plant.getRio(), plant.getPlantName(), plant.getCompanyName(), id);
    }

    private void requireVendorPlantRio(String rio, String plantName, String companyName, String plantId) {
        if (trim(rio).isEmpty()) {
            throw new MappingValidationException("Cannot map " + name(plantName, companyName) + " (" + plantId
                    + "): no RIO is set for this plant. Please set the plant's RIO in Vendor Plant, then try again.");
        }
    }

    /** Plant IDs are stored with or without a leading ':' (e.g. ":41647/Kargi"). */
    private static <T> Optional<T> findByIdVariants(String id, java.util.function.Function<String, Optional<T>> finder) {
        String clean = id.startsWith(":") ? id.substring(1) : id;
        return finder.apply(id).or(() -> finder.apply(clean)).or(() -> finder.apply(":" + clean));
    }

    private static MappingValidationException notFound(String what) {
        return new MappingValidationException("Cannot map " + what + ": it was not found in the plant master. Please check the plant and try again.");
    }

    private static String name(String primary, String fallback) {
        String p = trim(primary);
        return p.isEmpty() ? (trim(fallback).isEmpty() ? "this plant" : trim(fallback)) : p;
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
