package com.sarthi.superadmin.inventory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sarthi.entity.UserMaster;
import com.sarthi.service.InventoryEntryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Super Admin – edit any vendor's ERC inventory (inventory_entries), one TC at a time.
 *
 * A TC is all rows of one vendor_code + tc_number (one row per heat). TC-level fields and the TC document
 * are written to every heat of the TC; heat fields per heat. A heat that is already used in a call
 * (status not FRESH_PO or offered qty > 0) cannot be renamed or removed, and its TC qty cannot go below
 * what is already offered. Every change is written to inventory_admin_change_history with who / when / remarks.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryAdminService {

    private final JdbcTemplate jdbc;
    private final InventoryEntryService inventoryEntryService;
    private final ObjectMapper objectMapper;

    private static final String FRESH = "FRESH_PO";

    /** TC-level fields: request key → column, numeric / date / text. Same on every heat of a TC. */
    private static final List<String[]> TC_FIELDS = List.of(
            new String[]{"tcNumber", "tc_number", "text"},
            new String[]{"tcDate", "tc_date", "date"},
            new String[]{"supplierName", "supplier_name", "text"},
            new String[]{"unitName", "unit_name", "text"},
            new String[]{"supplierAddress", "supplier_address", "text"},
            new String[]{"rawMaterial", "raw_material", "text"},
            new String[]{"gradeSpecification", "grade_specification", "text"},
            new String[]{"lengthOfBars", "length_of_bars", "num"},
            new String[]{"unitOfMeasurement", "unit_of_measurement", "text"});

    /** Heat-level fields (tc_quantity handled separately because it moves qty_left_for_inspection). */
    private static final List<String[]> HEAT_FIELDS = List.of(
            new String[]{"heatNumber", "heat_number", "text"},
            new String[]{"numberOfBundles", "number_of_bundles", "int"},
            new String[]{"subPoNumber", "sub_po_number", "text"},
            new String[]{"subPoDate", "sub_po_date", "date"},
            new String[]{"subPoQty", "sub_po_qty", "num"},
            new String[]{"invoiceNumber", "invoice_number", "text"},
            new String[]{"invoiceDate", "invoice_date", "date"});

    private static final String ROW_COLS = "id, vendor_code, vendor_name, heat_number, tc_number, tc_date, tc_quantity, "
            + "offered_quantity, qty_left_for_inspection, supplier_name, unit_name, supplier_address, raw_material, "
            + "grade_specification, length_of_bars, unit_of_measurement, number_of_bundles, sub_po_number, sub_po_date, "
            + "sub_po_qty, invoice_number, invoice_date, status, tc_file_path, created_at, updated_at";

    // ───────────────────────────── reads ─────────────────────────────

    /**
     * Vendors that have inventory. The name comes from vendor_master (inventory rows often hold the
     * vendor app's fallback "Default Vendor"); the inventory name is used only when the master has none.
     */
    public List<Map<String, Object>> vendors(String q) {
        Map<String, String> master = vendorMasterNames();
        String needle = q == null ? "" : q.trim().toLowerCase();
        return jdbc.queryForList("SELECT vendor_code AS vendorCode, MAX(vendor_name) AS vendorName, "
                        + "COUNT(DISTINCT tc_number) AS tcCount FROM inventory_entries GROUP BY vendor_code").stream()
                .map(r -> {
                    Map<String, Object> v = new LinkedHashMap<>(r);
                    v.put("vendorName", displayVendorName(master, str(r.get("vendorCode")), str(r.get("vendorName"))));
                    return v;
                })
                .filter(v -> needle.isEmpty() || str(v.get("vendorCode")).toLowerCase().contains(needle)
                        || str(v.get("vendorName")).toLowerCase().contains(needle))
                .sorted(Comparator.comparing((Map<String, Object> v) -> str(v.get("vendorName")).toLowerCase())
                        .thenComparing(v -> str(v.get("vendorCode"))))
                .limit(100)
                .collect(Collectors.toList());
    }

    /**
     * Vendor names by code without the ':' prefix: company name from the pincode / POI mapping (ERC plants) first,
     * vendor_master only for vendors that have no mapping row.
     */
    private Map<String, String> vendorMasterNames() {
        Map<String, String> m = new HashMap<>();
        for (Map<String, Object> r : jdbc.queryForList("SELECT vendor_code, company_name FROM pincode_poi_mapping "
                + "WHERE vendor_code IS NOT NULL AND company_name IS NOT NULL AND TRIM(company_name) <> '' ORDER BY id")) {
            m.putIfAbsent(str(r.get("vendor_code")).replace(":", ""), str(r.get("company_name")));
        }
        for (Map<String, Object> r : jdbc.queryForList("SELECT vendor_code, vendor_name FROM vendor_master "
                + "WHERE vendor_name IS NOT NULL AND TRIM(vendor_name) <> ''")) {
            m.putIfAbsent(str(r.get("vendor_code")).replace(":", ""), str(r.get("vendor_name")));
        }
        return m;
    }

    private static String displayVendorName(Map<String, String> master, String code, String inventoryName) {
        String fromMaster = master.get(code.replace(":", ""));
        if (fromMaster != null && !fromMaster.isBlank() && !fromMaster.matches("\\d+")) return fromMaster;
        return inventoryName.isBlank() || "Default Vendor".equalsIgnoreCase(inventoryName) ? code : inventoryName;
    }

    public Map<String, Object> tcs(String vendorCode, String q, int page, int size) {
        requireText(vendorCode, "Select a vendor.");
        int s = Math.min(Math.max(size, 10), 100);
        int pg = Math.max(page, 0);
        List<Object> args = new ArrayList<>(List.of(vendorCode.trim()));
        String where = " WHERE vendor_code = ?";
        if (q != null && !q.isBlank()) {
            where += " AND (tc_number LIKE ? OR heat_number LIKE ?)";
            String like = "%" + q.trim() + "%";
            args.add(like); args.add(like);
        }
        Integer total = jdbc.queryForObject("SELECT COUNT(DISTINCT tc_number) FROM inventory_entries" + where, Integer.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(s); pageArgs.add(pg * s);
        List<Map<String, Object>> items = jdbc.queryForList("SELECT tc_number AS tcNumber, MAX(tc_date) AS tcDate, "
                + "COUNT(*) AS heatCount, MAX(created_at) AS createdAt FROM inventory_entries" + where
                + " GROUP BY tc_number ORDER BY MAX(created_at) DESC, tc_number LIMIT ? OFFSET ?", pageArgs.toArray());
        return Map.of("items", items, "total", total == null ? 0 : total, "page", pg, "size", s);
    }

    public Map<String, Object> tc(String vendorCode, String tcNumber) {
        List<Map<String, Object>> rows = load(vendorCode, tcNumber, false);
        Map<String, Object> first = rows.get(0);
        Map<String, Object> tc = new LinkedHashMap<>();
        tc.put("vendorCode", first.get("vendor_code"));
        tc.put("vendorName", displayVendorName(vendorMasterNames(), str(first.get("vendor_code")), str(first.get("vendor_name"))));
        TC_FIELDS.forEach(f -> tc.put(f[0], plain(first.get(f[1]))));
        tc.put("tcFilePath", first.get("tc_file_path"));
        List<Map<String, Object>> heats = rows.stream().map(r -> {
            Map<String, Object> h = new LinkedHashMap<>();
            h.put("id", r.get("id"));
            HEAT_FIELDS.forEach(f -> h.put(f[0], plain(r.get(f[1]))));
            h.put("tcQuantity", plain(r.get("tc_quantity")));
            h.put("offeredQuantity", plain(r.get("offered_quantity")));
            h.put("qtyLeftForInspection", plain(r.get("qty_left_for_inspection")));
            h.put("status", r.get("status"));
            h.put("used", isUsed(r));
            h.put("updatedAt", r.get("updated_at"));
            return h;
        }).collect(Collectors.toList());
        boolean anyUsed = rows.stream().anyMatch(this::isUsed);
        return Map.of("tc", tc, "heats", heats, "canChangeTcNumber", !anyUsed, "canDeleteTc", !anyUsed);
    }

    public List<Map<String, Object>> history(String vendorCode, String tcNumber) {
        requireText(vendorCode, "Select a vendor.");
        requireText(tcNumber, "Select a TC.");
        // history is stored under the TC number at the time of the change: include earlier names of a renamed TC
        Set<String> names = new LinkedHashSet<>(List.of(tcNumber.trim()));
        Deque<String> todo = new ArrayDeque<>(names);
        while (!todo.isEmpty() && names.size() < 20) {
            for (String old : jdbc.queryForList("SELECT DISTINCT tc_number FROM inventory_admin_change_history "
                    + "WHERE vendor_code = ? AND field_name = 'tcNumber' AND new_value = ?", String.class, vendorCode.trim(), todo.pop())) {
                if (names.add(old)) todo.add(old);
            }
        }
        List<Object> args = new ArrayList<>(List.of(vendorCode.trim()));
        args.addAll(names);
        return jdbc.queryForList("SELECT id, tc_number AS tcNumber, heat_number AS heatNumber, action, field_name AS fieldName, "
                + "old_value AS oldValue, new_value AS newValue, remarks, changed_by AS changedBy, changed_by_emp_code AS changedByEmpCode, "
                + "changed_by_name AS changedByName, changed_at AS changedAt FROM inventory_admin_change_history "
                + "WHERE vendor_code = ? AND tc_number IN (" + String.join(",", Collections.nCopies(names.size(), "?")) + ") "
                + "ORDER BY changed_at DESC, id DESC LIMIT 500", args.toArray());
    }

    // ───────────────────────────── update ─────────────────────────────

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> update(Map<String, Object> body, UserMaster user) {
        String vendorCode = str(body.get("vendorCode"));
        String tcNumber = str(body.get("tcNumber"));
        String remarks = requireRemarks(body.get("remarks"));
        List<Map<String, Object>> rows = load(vendorCode, tcNumber, true);
        Map<Long, Map<String, Object>> byId = rows.stream().collect(Collectors.toMap(r -> toLong(r.get("id")), r -> r));
        boolean anyUsed = rows.stream().anyMatch(this::isUsed);
        List<Object[]> audit = new ArrayList<>();

        // 1. Remove heats
        Set<Long> removeIds = new LinkedHashSet<>();
        for (Object o : (List<Object>) body.getOrDefault("removeHeatIds", List.of())) removeIds.add(toLong(o));
        for (Long id : removeIds) {
            Map<String, Object> r = byId.get(id);
            if (r == null) throw new IllegalArgumentException("Heat id " + id + " is not part of this TC.");
            if (isUsed(r)) throw new IllegalStateException("Heat " + r.get("heat_number") + " is already used in a call and cannot be removed.");
        }
        if (!removeIds.isEmpty() && removeIds.size() >= rows.size()) {
            throw new IllegalArgumentException("A TC needs at least one heat. Use Delete TC to remove the whole TC.");
        }

        // 2. TC-level fields → every remaining heat
        Map<String, Object> tcIn = (Map<String, Object>) body.getOrDefault("tc", Map.of());
        Map<String, Object> first = rows.get(0);
        Map<String, Object> tcSet = new LinkedHashMap<>();
        for (String[] f : TC_FIELDS) {
            if (!tcIn.containsKey(f[0])) continue;
            Object newVal = convert(tcIn.get(f[0]), f[2], f[0]);
            if (!same(first.get(f[1]), newVal)) {
                tcSet.put(f[1], newVal);
                audit.add(row("TC_UPDATE", null, null, f[0], plain(first.get(f[1])), plain(newVal)));
            }
        }
        if (tcSet.containsKey("tc_number")) {
            String newTc = str(tcSet.get("tc_number"));
            if (newTc.isEmpty()) throw new IllegalArgumentException("TC Number is required.");
            if (anyUsed) throw new IllegalStateException("TC Number cannot be changed: a heat of this TC is already used in a call.");
            if (inventoryEntryService.isTcNumberTaken(newTc, toLong(first.get("id")))) {
                throw new IllegalStateException("TC Number '" + newTc + "' already exists in the system.");
            }
        }

        // 3. New TC document → every heat
        String fileBase64 = str(body.get("tcFileBase64"));
        if (!fileBase64.isEmpty()) {
            String tcForName = tcSet.containsKey("tc_number") ? str(tcSet.get("tc_number")) : tcNumber;
            String path = inventoryEntryService.uploadTcDocument(fileBase64, vendorCode, tcForName);
            tcSet.put("tc_file_path", path);
            audit.add(row("TC_FILE", null, null, "tcFile", str(first.get("tc_file_path")), path));
        }

        // 4. Heat-level fields
        List<Map<String, Object>> heatsIn = (List<Map<String, Object>>) body.getOrDefault("heats", List.of());
        Map<Long, Map<String, Object>> heatSets = new LinkedHashMap<>();
        for (Map<String, Object> h : heatsIn) {
            Long id = toLong(h.get("id"));
            Map<String, Object> r = byId.get(id);
            if (r == null) throw new IllegalArgumentException("Heat id " + id + " is not part of this TC.");
            if (removeIds.contains(id)) continue;
            String heatLabel = str(r.get("heat_number"));
            Map<String, Object> set = new LinkedHashMap<>();
            for (String[] f : HEAT_FIELDS) {
                if (!h.containsKey(f[0])) continue;
                Object newVal = convert(h.get(f[0]), f[2], f[0]);
                if (same(r.get(f[1]), newVal)) continue;
                if ("heat_number".equals(f[1])) {
                    if (str(newVal).isEmpty()) throw new IllegalArgumentException("Heat Number is required.");
                    if (isUsed(r)) throw new IllegalStateException("Heat " + heatLabel + " is already used in a call and cannot be renamed.");
                }
                set.put(f[1], newVal);
                audit.add(row("HEAT_UPDATE", id, heatLabel, f[0], plain(r.get(f[1])), plain(newVal)));
            }
            if (h.containsKey("tcQuantity")) {
                BigDecimal newQty = (BigDecimal) convert(h.get("tcQuantity"), "num", "tcQuantity");
                BigDecimal oldQty = dec(r.get("tc_quantity"));
                if (newQty == null || newQty.signum() <= 0) throw new IllegalArgumentException("TC quantity of heat " + heatLabel + " must be more than 0.");
                if (newQty.compareTo(oldQty) != 0) {
                    BigDecimal newLeft = dec(r.get("qty_left_for_inspection")).add(newQty.subtract(oldQty));
                    if (newLeft.signum() < 0) {
                        throw new IllegalStateException("TC quantity of heat " + heatLabel + " cannot be less than the "
                                + dec(r.get("offered_quantity")).stripTrailingZeros().toPlainString() + " already offered.");
                    }
                    set.put("tc_quantity", newQty);
                    set.put("qty_left_for_inspection", newLeft);
                    audit.add(row("HEAT_UPDATE", id, heatLabel, "tcQuantity", plain(oldQty), plain(newQty)));
                }
            }
            if (!set.isEmpty()) heatSets.put(id, set);
        }

        // heat numbers must stay unique within the TC
        Map<Long, String> finalHeat = new HashMap<>();
        rows.forEach(r -> finalHeat.put(toLong(r.get("id")), str(r.get("heat_number"))));
        heatSets.forEach((id, set) -> { if (set.containsKey("heat_number")) finalHeat.put(id, str(set.get("heat_number"))); });
        removeIds.forEach(finalHeat::remove);
        Set<String> seen = new HashSet<>();
        for (String hn : finalHeat.values()) {
            if (!seen.add(hn.trim().toLowerCase())) throw new IllegalArgumentException("Heat Number '" + hn + "' is entered more than once for this TC.");
        }

        if (audit.isEmpty() && removeIds.isEmpty()) throw new IllegalArgumentException("Nothing was changed.");

        // 5. Write: removals, TC-level (all remaining heats), heat-level
        for (Long id : removeIds) {
            audit.add(row("HEAT_DELETE", id, str(byId.get(id).get("heat_number")), null, toJson(byId.get(id)), null));
            jdbc.update("DELETE FROM inventory_entries WHERE id = ?", id);
        }
        if (!tcSet.isEmpty()) {
            List<Object> args = new ArrayList<>(tcSet.values());
            args.add(vendorCode); args.add(tcNumber);
            jdbc.update("UPDATE inventory_entries SET " + assignments(tcSet.keySet()) + ", updated_at = NOW() "
                    + "WHERE vendor_code = ? AND tc_number = ?", args.toArray());
        }
        heatSets.forEach((id, set) -> {
            List<Object> args = new ArrayList<>(set.values());
            args.add(id);
            jdbc.update("UPDATE inventory_entries SET " + assignments(set.keySet()) + ", updated_at = NOW() WHERE id = ?", args.toArray());
        });

        writeAudit(vendorCode, tcNumber, audit, remarks, user);
        log.info("Super Admin {} edited inventory TC {} of vendor {}: {} change(s), {} heat(s) removed",
                user.getUserId(), tcNumber, vendorCode, audit.size() - removeIds.size(), removeIds.size());
        String tcNow = tcSet.containsKey("tc_number") ? str(tcSet.get("tc_number")) : tcNumber;
        return tc(vendorCode, tcNow);
    }

    // ───────────────────────────── delete TC ─────────────────────────────

    @Transactional
    public Map<String, Object> deleteTc(String vendorCode, String tcNumber, String remarksRaw, UserMaster user) {
        String remarks = requireRemarks(remarksRaw);
        List<Map<String, Object>> rows = load(vendorCode, tcNumber, true);
        Optional<Map<String, Object>> used = rows.stream().filter(this::isUsed).findFirst();
        if (used.isPresent()) {
            throw new IllegalStateException("TC cannot be deleted: heat " + used.get().get("heat_number") + " is already used in a call.");
        }
        int deleted = jdbc.update("DELETE FROM inventory_entries WHERE vendor_code = ? AND tc_number = ?", vendorCode.trim(), tcNumber.trim());
        writeAudit(vendorCode, tcNumber, List.<Object[]>of(row("TC_DELETE", null, null, null, toJson(rows), null)), remarks, user);
        log.info("Super Admin {} deleted inventory TC {} of vendor {} ({} heats)", user.getUserId(), tcNumber, vendorCode, deleted);
        return Map.of("deletedHeats", deleted);
    }

    // ───────────────────────────── helpers ─────────────────────────────

    private List<Map<String, Object>> load(String vendorCode, String tcNumber, boolean lock) {
        requireText(vendorCode, "Select a vendor.");
        requireText(tcNumber, "Select a TC.");
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT " + ROW_COLS + " FROM inventory_entries "
                + "WHERE vendor_code = ? AND tc_number = ? ORDER BY id" + (lock ? " FOR UPDATE" : ""),
                vendorCode.trim(), tcNumber.trim());
        if (rows.isEmpty()) throw new NoSuchElementException("TC " + tcNumber + " not found for this vendor.");
        return rows;
    }

    private boolean isUsed(Map<String, Object> r) {
        return !FRESH.equals(str(r.get("status"))) || dec(r.get("offered_quantity")).signum() > 0;
    }

    private void writeAudit(String vendorCode, String tcNumber, List<Object[]> audit, String remarks, UserMaster user) {
        String name = user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getUsername();
        for (Object[] a : audit) {
            jdbc.update("INSERT INTO inventory_admin_change_history (vendor_code, tc_number, inventory_entry_id, heat_number, action, "
                            + "field_name, old_value, new_value, remarks, changed_by, changed_by_emp_code, changed_by_name, changed_at) "
                            + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,NOW())",
                    vendorCode.trim(), tcNumber.trim(), a[1], a[2], a[0], a[3], a[4], a[5], remarks,
                    user.getUserId(), user.getEmployeeCode(), name);
        }
    }

    /** action, entryId, heatNo, field, old, new */
    private static Object[] row(String action, Long entryId, String heatNo, String field, String oldV, String newV) {
        return new Object[]{action, entryId, heatNo, field, oldV, newV};
    }

    private static String assignments(Set<String> cols) {
        return cols.stream().map(c -> c + " = ?").collect(Collectors.joining(", "));
    }

    private static Object convert(Object v, String kind, String field) {
        String s = v == null ? "" : String.valueOf(v).trim();
        if (s.isEmpty()) return null;
        try {
            return switch (kind) {
                case "num" -> new BigDecimal(s);
                case "int" -> Integer.valueOf(new BigDecimal(s).intValueExact());
                case "date" -> LocalDate.parse(s.length() > 10 ? s.substring(0, 10) : s);
                default -> s;
            };
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid value for " + field + ": " + s);
        }
    }

    private static boolean same(Object dbVal, Object newVal) {
        if (newVal == null) return plain(dbVal).isEmpty();
        if (dbVal == null) return plain(newVal).isEmpty();
        if (newVal instanceof BigDecimal n) return dec(dbVal).compareTo(n) == 0;
        if (newVal instanceof Integer n) return dec(dbVal).compareTo(BigDecimal.valueOf(n)) == 0;
        return plain(dbVal).equals(plain(newVal));
    }

    /** Plain text for display / audit: dates as yyyy-MM-dd, numbers without trailing zeros. */
    private static String plain(Object v) {
        if (v == null) return "";
        if (v instanceof java.sql.Date d) return d.toLocalDate().toString();
        if (v instanceof BigDecimal b) return b.stripTrailingZeros().toPlainString();
        return String.valueOf(v).trim();
    }

    private static BigDecimal dec(Object v) {
        if (v == null) return BigDecimal.ZERO;
        if (v instanceof BigDecimal b) return b;
        try { return new BigDecimal(String.valueOf(v).trim()); } catch (Exception e) { return BigDecimal.ZERO; }
    }

    private static Long toLong(Object v) {
        if (v == null) throw new IllegalArgumentException("Heat id is required.");
        try { return Long.valueOf(String.valueOf(v).trim()); } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid heat id: " + v);
        }
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }

    private static void requireText(String v, String msg) {
        if (v == null || v.isBlank()) throw new IllegalArgumentException(msg);
    }

    private static String requireRemarks(Object v) {
        String r = str(v);
        if (r.length() < 5) throw new IllegalArgumentException("Enter the reason for this change (at least 5 characters).");
        return r.length() > 1000 ? r.substring(0, 1000) : r;
    }

    private String toJson(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }
}
