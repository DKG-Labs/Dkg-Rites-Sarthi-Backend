package com.sarthi.mapping.model;

import com.sarthi.util.RioUtil;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * All mapping data in memory: IE / CM users, plants of every product and the IE-plant links.
 * Built in one pass of bulk queries (no per-row lookups) by MappingSnapshotBuilder.
 */
public record MappingSnapshot(Map<Integer, Emp> emps, Map<String, Plant> plants, List<PlantLink> links) {

    /** RIOs as stored in SARTHI (vendor plants use NRIO / SRIO / ...). */
    public static final List<String> RIOS = List.of("NRIO", "SRIO", "ERIO", "WRIO", "CRIO");
    /** "Control Manager" is the role name used by getControllingManagers(); the others are older spellings. */
    public static final Set<String> CM_ROLES = Set.of("Control Manager", "Controlling Manager", "CM");

    /** Stored RIO text -> canonical code ("Southern", "SR", "srio" -> "SRIO"); "" when blank. */
    public static String rioCode(String raw) {
        String norm = RioUtil.normalizeRio(raw);
        if (norm == null || norm.isBlank()) return "";
        String code = norm.toUpperCase(Locale.ROOT);
        return code.endsWith("RIO") ? code : code + "IO";
    }

    /** Plant ids are stored with or without a leading ':' and in mixed case. */
    public static String plantMatchKey(String plantKey) {
        String k = plantKey == null ? "" : plantKey.trim();
        return (k.startsWith(":") ? k.substring(1) : k).toLowerCase(Locale.ROOT);
    }

    public static String plantRef(MappingProduct product, String plantKey) {
        return product.name() + "|" + plantMatchKey(plantKey);
    }

    public Plant plant(MappingProduct product, String plantKey) {
        return plants.get(plantRef(product, plantKey));
    }

    public Collection<Emp> users() {
        return emps.values();
    }

    public record Emp(Integer userId, String empCode, String name, Set<String> roles, String rio, Integer cmUserId) {
        public boolean hasRole(String role) {
            return roles.stream().anyMatch(r -> r.equalsIgnoreCase(role));
        }
        public boolean hasAnyRole(Collection<String> wanted) {
            return wanted.stream().anyMatch(this::hasRole);
        }
        /** Same test as getControllingManagers() (role name containing "Control Manager"), plus older spellings. */
        public boolean isCm() {
            return roles.stream().anyMatch(r -> r.toLowerCase(Locale.ROOT).contains("control manager")
                    || CM_ROLES.stream().anyMatch(r::equalsIgnoreCase));
        }
        public boolean isIe() {
            for (MappingProduct p : MappingProduct.values()) {
                if (hasAnyRole(p.ieRoles(MappingCategory.MAIN_IE)) || hasAnyRole(p.ieRoles(MappingCategory.PROCESS_IE))) return true;
            }
            return false;
        }
        public String label() {
            return (empCode == null ? "" : empCode + " ") + (name == null ? "" : name);
        }
    }

    /**
     * A plant of one product. {@code key} as stored (ERC: POI code; Sleeper / Rail Pad: plant_id).
     * {@code inMaster} is false for a plant that only appears in a mapping row (not in the plant master).
     */
    public record Plant(MappingProduct product, String key, String name, String company, String pinCode,
                        String vendorCode, String poiCode, String rio, boolean inMaster) {
        public String ref() { return plantRef(product, key); }
        public String label() { return key + (name == null || name.isBlank() ? "" : " " + name); }
        /** Second line in lists: vendor (company) and vendor code. */
        public String detail() {
            String c = company == null ? "" : company.trim();
            String v = vendorCode == null ? "" : vendorCode.trim();
            if (v.isEmpty()) return c;
            return c.isEmpty() ? "Vendor " + v : c + " · Vendor " + v;
        }
    }

    /** One IE-plant mapping row. {@code rowId} is the id in the product's mapping table. */
    public record PlantLink(MappingProduct product, MappingCategory category, long rowId, String plantKey, Integer ieUserId) {
        public String plantRef() { return MappingSnapshot.plantRef(product, plantKey); }
    }
}
