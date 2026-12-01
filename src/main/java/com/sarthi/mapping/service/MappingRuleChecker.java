package com.sarthi.mapping.service;

import com.sarthi.mapping.model.MappingCategory;
import com.sarthi.mapping.model.MappingProduct;
import com.sarthi.mapping.model.MappingSnapshot;
import com.sarthi.mapping.model.MappingSnapshot.Emp;
import com.sarthi.mapping.model.MappingSnapshot.Plant;
import com.sarthi.mapping.service.MappingPairs.Pair;
import org.springframework.stereotype.Component;

import java.util.Collection;

/**
 * Business rules for a NEW link (existing links are never re-checked):
 * both ends exist and have the right role, both have a RIO and it is the same RIO,
 * ERC plant RIO is read-only (it comes from IE Fields Mapping by pincode),
 * a Rail Pad Process IE works at one plant only (existing Rail Pad rule).
 * Returns a user message, or "" when the link is allowed.
 */
@Component
public class MappingRuleChecker {

    public String checkAdd(MappingSnapshot snap, MappingCategory category, MappingProduct product, Pair pair,
                           Collection<Pair> removed) {
        return switch (category) {
            case EMP_RIO -> checkEmpRio(snap, pair);
            case PLANT_RIO -> checkPlantRio(snap, product, pair);
            case CM_IE -> checkCmIe(snap, pair);
            case MAIN_IE, PROCESS_IE -> checkPlantIe(snap, category, product, pair, removed);
        };
    }

    private String checkEmpRio(MappingSnapshot snap, Pair pair) {
        if (!MappingSnapshot.RIOS.contains(pair.a())) return "Unknown RIO " + pair.a() + ".";
        Emp e = MappingPairs.emp(snap, pair.b());
        if (e == null || (!e.isIe() && !e.isCm())) return "User " + pair.b() + " is not an IE or Controlling Manager.";
        return "";
    }

    private String checkPlantRio(MappingSnapshot snap, MappingProduct product, Pair pair) {
        if (product == MappingProduct.ERC) {
            return "ERC plant RIO comes from IE Fields Mapping (by the plant's pincode) and cannot be changed here.";
        }
        if (!MappingSnapshot.RIOS.contains(pair.a())) return "Unknown RIO " + pair.a() + ".";
        Plant p = MappingPairs.plant(snap, product, pair.b());
        return p == null || !p.inMaster() ? "Plant " + pair.b() + " was not found in the plant master." : "";
    }

    private String checkCmIe(MappingSnapshot snap, Pair pair) {
        Emp cm = MappingPairs.emp(snap, pair.a());
        Emp ie = MappingPairs.emp(snap, pair.b());
        if (cm == null || !cm.isCm()) return "User " + pair.a() + " is not a Controlling Manager.";
        if (ie == null || !ie.isIe()) return "User " + pair.b() + " is not an IE.";
        return sameRio(cm.label(), cm.rio(), ie.label(), ie.rio());
    }

    private String checkPlantIe(MappingSnapshot snap, MappingCategory category, MappingProduct product, Pair pair,
                                Collection<Pair> removed) {
        Plant p = MappingPairs.plant(snap, product, pair.a());
        Emp ie = MappingPairs.emp(snap, pair.b());
        if (p == null || !p.inMaster()) return "Cannot map plant " + pair.a() + ": it was not found in the plant master.";
        if (p.rio().isEmpty()) return noPlantRio(p);
        java.util.List<String> roles = product.ieRoles(category);
        String role = roles.get(0);
        if (ie == null || !ie.hasAnyRole(roles)) {
            return (ie == null ? "User " + pair.b() : ie.label()) + " does not have the role '" + role + "' needed for "
                    + product.label() + " " + category.label() + ".";
        }
        String rio = sameRio(p.label(), p.rio(), ie.label(), ie.rio());
        if (!rio.isEmpty()) return rio;
        return railProcessOnePlant(snap, category, product, pair, removed, ie);
    }

    /** Existing Rail Pad rule: a Process IE is mapped to one plant only. */
    private String railProcessOnePlant(MappingSnapshot snap, MappingCategory category, MappingProduct product, Pair pair,
                                       Collection<Pair> removed, Emp ie) {
        if (product != MappingProduct.RAILPAD || category != MappingCategory.PROCESS_IE) return "";
        for (Pair other : MappingPairs.of(snap, category, product)) {
            boolean otherPlant = other.b().equals(pair.b()) && !other.a().equals(pair.a());
            if (otherPlant && !removed.contains(other)) {
                return ie.label() + " is already the Rail Pad Process IE of plant " + other.a()
                        + ". A Rail Pad Process IE can be mapped to only one plant.";
            }
        }
        return "";
    }

    static String noPlantRio(Plant p) {
        String where = p.product() == MappingProduct.ERC
                ? "add pincode " + (p.pinCode() == null || p.pinCode().isBlank() ? "-" : p.pinCode()) + " with its RIO in IE Fields Mapping"
                : "set the plant's RIO in Vendor Plant";
        return "Cannot map " + p.label() + ": no RIO is set for this plant. Please " + where + ", then try again.";
    }

    private static String sameRio(String aLabel, String aRio, String bLabel, String bRio) {
        if (aRio.isEmpty()) return aLabel + " has no RIO assigned. Assign one in IE / CM – RIO or Plant – RIO first.";
        if (bRio.isEmpty()) return bLabel + " has no RIO assigned. Assign one in IE / CM – RIO first.";
        if (!aRio.equals(bRio)) return aLabel + " (" + aRio + ") and " + bLabel + " (" + bRio + ") belong to different RIOs.";
        return "";
    }
}
