package com.sarthi.service;

import com.sarthi.entity.UserMaster;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Admin / Super Admin service to search POs and manually Add or Edit Case Number(s)
 * on po_header, po_item, and ibs_case_integration with full audit history.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminPoCaseService {

    private final JdbcTemplate jdbc;

    @PostConstruct
    public void ensureHistoryTable() {
        try {
            jdbc.execute("""
                CREATE TABLE IF NOT EXISTS po_case_no_admin_history (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    po_header_id BIGINT NOT NULL,
                    po_no VARCHAR(255),
                    action VARCHAR(20) NOT NULL,
                    old_case_no TEXT,
                    new_case_no TEXT NOT NULL,
                    remarks VARCHAR(1000),
                    changed_by INT,
                    changed_by_emp_code VARCHAR(100),
                    changed_by_name VARCHAR(255),
                    changed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    INDEX idx_po_case_hist_header (po_header_id),
                    INDEX idx_po_case_hist_po_no (po_no)
                )
                """);
        } catch (Exception e) {
            log.warn("Could not auto-create po_case_no_admin_history table: {}", e.getMessage());
        }
    }

    /** Returns true only if user has Super Admin role in user_role_master. */
    public boolean isSuperAdmin(UserMaster user) {
        if (user == null || user.getUserId() == null) return false;
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_role_master u JOIN role_master r ON r.roleid = u.roleid "
                        + "WHERE u.userid = ? AND LOWER(TRIM(r.rolename)) IN ('super admin', 'superadmin', 'super_admin')",
                Integer.class, user.getUserId());
        if (count != null && count > 0) return true;

        String roleName = user.getRoleName();
        if (roleName != null) {
            for (String part : roleName.split(",")) {
                String lower = part.trim().toLowerCase();
                if (lower.equals("super admin") || lower.equals("superadmin") || lower.equals("super_admin")) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Paginated PO search with summary counts. */
    public Map<String, Object> listPos(String q, String filter, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        int offset = safePage * safeSize;

        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        String normFilter = filter == null ? "all" : filter.trim().toLowerCase();
        if ("missing".equals(normFilter)) {
            where.append(" AND (p.case_no IS NULL OR TRIM(p.case_no) = '' OR UPPER(TRIM(p.case_no)) IN ('N/A', 'NULL')) ");
        } else if ("assigned".equals(normFilter)) {
            where.append(" AND p.case_no IS NOT NULL AND TRIM(p.case_no) <> '' AND UPPER(TRIM(p.case_no)) NOT IN ('N/A', 'NULL') ");
        }

        String search = q == null ? "" : q.trim();
        if (!search.isEmpty()) {
            String like = "%" + search + "%";
            where.append(" AND (p.po_no LIKE ? OR p.l5_po_no LIKE ? OR p.po_key LIKE ? OR p.case_no LIKE ? "
                    + "OR p.vendor_code LIKE ? OR p.vendor_details LIKE ? OR p.firm_details LIKE ? OR p.rly_short_name LIKE ?) ");
            for (int i = 0; i < 8; i++) params.add(like);
        }

        String countSql = "SELECT COUNT(*) FROM po_header p " + where;
        Long total = jdbc.queryForObject(countSql, Long.class, params.toArray());

        List<Object> dataParams = new ArrayList<>(params);
        dataParams.add(safeSize);
        dataParams.add(offset);

        String dataSql = "SELECT p.id, p.po_key AS poKey, p.po_no AS poNo, p.l5_po_no AS l5PoNo, "
                + "p.rly_cd AS rlyCd, p.rly_short_name AS rlyShortName, p.region_code AS regionCode, "
                + "p.vendor_code AS vendorCode, p.vendor_details AS vendorDetails, p.firm_details AS firmDetails, "
                + "p.item_cat_descr AS itemCatDescr, p.po_date AS poDate, p.po_status AS poStatus, "
                + "p.case_no AS caseNo, p.case_status AS caseStatus, "
                + "(SELECT COUNT(*) FROM po_item i WHERE i.po_header_id = p.id) AS itemCount "
                + "FROM po_header p " + where
                + " ORDER BY p.id DESC LIMIT ? OFFSET ?";

        List<Map<String, Object>> items = jdbc.queryForList(dataSql, dataParams.toArray());

        Map<String, Object> summary = jdbc.queryForMap(
                "SELECT COUNT(*) AS totalPos, "
                        + "SUM(CASE WHEN case_no IS NULL OR TRIM(case_no) = '' OR UPPER(TRIM(case_no)) IN ('N/A', 'NULL') THEN 1 ELSE 0 END) AS missingCount, "
                        + "SUM(CASE WHEN case_no IS NOT NULL AND TRIM(case_no) <> '' AND UPPER(TRIM(case_no)) NOT IN ('N/A', 'NULL') THEN 1 ELSE 0 END) AS assignedCount "
                        + "FROM po_header");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", items);
        result.put("total", total == null ? 0L : total);
        result.put("page", safePage);
        result.put("size", safeSize);
        result.put("summary", summary);
        return result;
    }

    /** Single PO details plus edit history. */
    public Map<String, Object> getPoDetails(Long poHeaderId) {
        if (poHeaderId == null || poHeaderId <= 0) {
            throw new IllegalArgumentException("Invalid PO ID.");
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT p.id, p.po_key AS poKey, p.po_no AS poNo, p.l5_po_no AS l5PoNo, "
                        + "p.rly_cd AS rlyCd, p.rly_short_name AS rlyShortName, p.region_code AS regionCode, "
                        + "p.vendor_code AS vendorCode, p.vendor_details AS vendorDetails, p.firm_details AS firmDetails, "
                        + "p.item_cat_descr AS itemCatDescr, p.po_date AS poDate, p.po_status AS poStatus, "
                        + "p.case_no AS caseNo, p.case_status AS caseStatus, "
                        + "(SELECT COUNT(*) FROM po_item i WHERE i.po_header_id = p.id) AS itemCount "
                        + "FROM po_header p WHERE p.id = ?",
                poHeaderId);
        if (rows.isEmpty()) {
            throw new NoSuchElementException("PO not found.");
        }

        List<Map<String, Object>> history = Collections.emptyList();
        try {
            history = jdbc.queryForList(
                    "SELECT id, action, old_case_no AS oldCaseNo, new_case_no AS newCaseNo, remarks, "
                            + "changed_by_name AS changedByName, changed_by_emp_code AS changedByEmpCode, changed_at AS changedAt "
                            + "FROM po_case_no_admin_history WHERE po_header_id = ? ORDER BY id DESC LIMIT 100",
                    poHeaderId);
        } catch (Exception e) {
            log.warn("Could not read po_case_no_admin_history for PO {}: {}", poHeaderId, e.getMessage());
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("po", rows.get(0));
        out.put("history", history);
        return out;
    }

    /** Add or Edit the Case Number(s) for a PO across po_header, po_item, and ibs_case_integration. */
    @Transactional
    public Map<String, Object> updateCaseNo(Long poHeaderId, String rawCaseNo, String rawRemarks, UserMaster user) {
        if (poHeaderId == null || poHeaderId <= 0) {
            throw new IllegalArgumentException("Invalid PO ID.");
        }

        String cleanCaseNo = formatCaseNumbers(rawCaseNo);
        if (cleanCaseNo == null || cleanCaseNo.isBlank()) {
            throw new IllegalArgumentException("Please enter a valid Case Number.");
        }
        if (cleanCaseNo.length() > 1000) {
            throw new IllegalArgumentException("Case Number is too long (maximum 1000 characters).");
        }

        // Lock row for concurrent safety
        List<Map<String, Object>> existingRows = jdbc.queryForList(
                "SELECT id, po_key, po_no, case_no FROM po_header WHERE id = ? FOR UPDATE",
                poHeaderId);
        if (existingRows.isEmpty()) {
            throw new NoSuchElementException("PO not found.");
        }

        Map<String, Object> existing = existingRows.get(0);
        String poKey = existing.get("po_key") == null ? null : String.valueOf(existing.get("po_key"));
        String poNo = existing.get("po_no") == null ? null : String.valueOf(existing.get("po_no"));
        String oldCaseNo = existing.get("case_no") == null ? null : String.valueOf(existing.get("case_no")).trim();
        if (oldCaseNo != null && (oldCaseNo.isEmpty() || "N/A".equalsIgnoreCase(oldCaseNo) || "null".equalsIgnoreCase(oldCaseNo))) {
            oldCaseNo = null;
        }

        String action = (oldCaseNo == null) ? "ADD" : "EDIT";
        String remarks = rawRemarks == null ? null : rawRemarks.trim();
        if (remarks != null && remarks.isEmpty()) {
            remarks = null;
        } else if (remarks != null && remarks.length() > 1000) {
            remarks = remarks.substring(0, 1000);
        }

        // 1. Update po_header
        jdbc.update("UPDATE po_header SET case_no = ?, case_status = 'AVAILABLE' WHERE id = ?",
                cleanCaseNo, poHeaderId);

        // 2. Update po_item rows linked to this PO header
        int itemsUpdated = jdbc.update("UPDATE po_item SET case_no = ? WHERE po_header_id = ?",
                cleanCaseNo, poHeaderId);

        // 3. Update ibs_case_integration so background sync marks it completed
        int ibsUpdated = jdbc.update(
                "UPDATE ibs_case_integration SET case_no = ?, status = 'AVAILABLE', completed = 1, updated_at = NOW() "
                        + "WHERE po_header_id = ?" + (poKey != null && !poKey.isBlank() ? " OR po_key = ?" : ""),
                poKey != null && !poKey.isBlank()
                        ? new Object[]{cleanCaseNo, poHeaderId, poKey}
                        : new Object[]{cleanCaseNo, poHeaderId});

        // 4. Write audit trail
        String userName = (user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName() : user.getUsername();
        try {
            jdbc.update(
                    "INSERT INTO po_case_no_admin_history "
                            + "(po_header_id, po_no, action, old_case_no, new_case_no, remarks, "
                            + "changed_by, changed_by_emp_code, changed_by_name, changed_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())",
                    poHeaderId, poNo, action, oldCaseNo, cleanCaseNo, remarks,
                    user.getUserId(), user.getEmployeeCode(), userName);
        } catch (Exception e) {
            log.warn("Failed to write po_case_no_admin_history for PO {}: {}", poHeaderId, e.getMessage());
        }

        log.info("Admin {} ({}) {} case_no on PO {} (id={}): '{}' -> '{}' (itemsUpdated={}, ibsUpdated={})",
                userName, user.getEmployeeCode(), action, poNo, poHeaderId, oldCaseNo, cleanCaseNo, itemsUpdated, ibsUpdated);

        Map<String, Object> result = getPoDetails(poHeaderId);
        result.put("action", action);
        result.put("itemsUpdated", itemsUpdated);
        result.put("ibsUpdated", ibsUpdated);
        return result;
    }

    /** Matches IbsServiceImpl.formatCaseNumbers: split on comma, trim, drop blanks/N/A/null, deduplicate. */
    private static String formatCaseNumbers(String rawCaseNo) {
        if (rawCaseNo == null || rawCaseNo.trim().isEmpty()) {
            return null;
        }
        String trimmed = rawCaseNo.trim();
        if ("N/A".equalsIgnoreCase(trimmed) || "null".equalsIgnoreCase(trimmed)) {
            return null;
        }
        List<String> list = Arrays.stream(trimmed.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty() && !"N/A".equalsIgnoreCase(s) && !"null".equalsIgnoreCase(s))
                .distinct()
                .collect(Collectors.toList());
        return list.isEmpty() ? null : String.join(",", list);
    }
}
