package com.sarthi.admin.callmonitor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Admin – All Calls: lifecycle status + workflow transaction history + IBS billing/payment.
 * Read-only. Each source table is read on its own and merged in memory (no cross-table joins,
 * so no collation issues and no change to existing tables). Rows are cached for a short time.
 *
 * Sources: ERC inspection_calls + WORKFLOW_TRANSITION + inspection_schedule;
 * Sleeper sleeper_inspection_call + sleeper_workflow_transaction + sleeper_schedule;
 * Rail Pad rail_inspection_call + rail_workflow_transaction + rail_inspection_schedule;
 * Finance ibs_call_registration + ibs_bill_details + ibs_payment_details.
 * Rail (rail mill) has no inspection-call table yet, so it shows no calls.
 * IBS sends no bill amount and SARTHI stores no inspection fee, so those ₹ figures are null ("not available").
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallMonitorService {

    public static final List<String> LIFECYCLE = List.of(
            "Raised by Vendor", "Assigned to IE", "Scheduled for Inspection", "Under Inspection",
            "Pending for IC Issuance", "Pending for Closing", "Pending for Billing", "Payment Pending", "Payment Done");
    public static final String CANCELLED = "Cancelled";
    public static final List<String> PRODUCTS = List.of("ERC", "Rail", "Rail Pad", "Sleeper");

    private static final long CACHE_MS = 120_000;

    private final JdbcTemplate jdbc;
    private final com.sarthi.service.IbsService ibsService;                              // reused for IC details
    private final com.sarthi.service.CallIeStatusSnapshotService snapshotService;        // reused for inspection records
    private final com.sarthi.repository.IbsCallRegistrationRepository ibsCallRegistrationRepository;

    private volatile List<Map<String, Object>> cache;
    private volatile long cacheAt;

    // ------------------------------------------------------------------ user access (SRS §6)

    /**
     * What a user may see. Railway Board / RITES Admin / Admin: everything. RIO Head (RIO roles): own RIO.
     * SBU Head: assigned products (USER_MASTER.productType), own RIO when none set.
     * Controlling Manager: calls of the engineers mapped to them, own RIO when none mapped.
     */
    public record Scope(boolean all, Set<String> rios, Set<String> products, Set<Long> ieIds, String label) {
        boolean allows(Map<String, Object> r) {
            if (all) return true;
            if (rios.contains(str(r.get("rio")).toUpperCase(Locale.ROOT))) return true;
            if (products.contains(str(r.get("product")))) return true;
            return r.get("ieUserId") instanceof Long id && ieIds.contains(id);
        }

        boolean none() {
            return !all && rios.isEmpty() && products.isEmpty() && ieIds.isEmpty();
        }
    }

    public Scope scopeFor(com.sarthi.entity.UserMaster u) {
        if (u == null) throw new SecurityException("Please log in again.");
        Set<String> roles = new HashSet<>();
        if (u.getRoleName() != null) roles.add(u.getRoleName().trim().toLowerCase(Locale.ROOT));
        for (Map<String, Object> r : safeList("SELECT r.rolename FROM user_role_master u JOIN role_master r ON r.roleid = u.roleid "
                + "WHERE u.userid = ?", u.getUserId())) {
            roles.add(str(r.get("rolename")).toLowerCase(Locale.ROOT));
        }
        if (roles.stream().anyMatch(x -> Set.of("admin", "rites admin", "super admin", "railway board", "railwayboard").contains(x))) {
            return new Scope(true, Set.of(), Set.of(), Set.of(), "All India · All products");
        }
        String rio = u.getRio() == null ? "" : u.getRio().trim().toUpperCase(Locale.ROOT);
        Set<String> rios = new HashSet<>(), products = new HashSet<>();
        Set<Long> ies = new HashSet<>();
        List<String> label = new ArrayList<>();
        if (roles.stream().anyMatch(x -> x.contains("rio")) && !rio.isEmpty()) {
            rios.add(rio);
            label.add("RIO " + rio);
        }
        if (roles.stream().anyMatch(x -> x.contains("sbu head"))) {
            for (String p : str(u.getProductType()).split("[,;/|]")) {
                String n = normalizeProduct(p);
                if (n != null) products.add(n);
            }
            if (products.isEmpty() && !rio.isEmpty()) rios.add(rio);
            label.add(products.isEmpty() ? "RIO " + rio : "Products " + String.join(", ", products));
        }
        if (roles.stream().anyMatch(x -> x.equals("cm") || x.contains("controlling manager") || x.contains("control manager"))) {
            for (Map<String, Object> r : safeList("SELECT USERID FROM USER_MASTER WHERE controlling_manager_id = ?", u.getUserId())) {
                Long id = toLong(r.get("USERID"));
                if (id != null) ies.add(id);
            }
            if (u.getEmployeeCode() != null) {
                for (Map<String, Object> r : safeList("SELECT um.USERID FROM user_product_cm_mapping m JOIN USER_MASTER um "
                        + "ON um.EMPLOYEE_CODE = m.user_employee_code WHERE m.cm_employee_code = ?", u.getEmployeeCode())) {
                    Long id = toLong(r.get("USERID"));
                    if (id != null) ies.add(id);
                }
            }
            if (ies.isEmpty() && !rio.isEmpty()) rios.add(rio);
            label.add(ies.isEmpty() ? "RIO " + rio : ies.size() + " assigned engineer(s)");
        }
        return new Scope(false, rios, products, ies, String.join(" · ", label));
    }

    private static String normalizeProduct(String p) {
        String s = p == null ? "" : p.trim().toUpperCase(Locale.ROOT);
        if (s.isEmpty()) return null;
        if (s.contains("PAD")) return "Rail Pad";
        if (s.contains("SLEEPER")) return "Sleeper";
        if (s.contains("ERC")) return "ERC";
        if (s.contains("RAIL")) return "Rail";
        return null;
    }

    private List<Map<String, Object>> visible(Scope scope) {
        if (scope == null || scope.all()) return allCalls();
        if (scope.none()) throw new SecurityException("You do not have access to this dashboard.");
        return allCalls().stream().filter(scope::allows).toList();
    }

    // ------------------------------------------------------------------ public API

    public Map<String, Object> list(Scope scope, Map<String, String> f, int page, int size, String sortBy, String sortDir) {
        List<Map<String, Object>> rows = filter(visible(scope), f);
        Comparator<Map<String, Object>> cmp = comparator(sortBy == null || sortBy.isBlank() ? "raisedDate" : sortBy);
        if (!"asc".equalsIgnoreCase(sortDir)) cmp = cmp.reversed();
        rows.sort(cmp);
        int total = rows.size();
        int sz = Math.max(1, Math.min(size, 5000));
        int from = Math.min(Math.max(page, 0) * sz, total);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("page", page);
        out.put("size", sz);
        out.put("rows", rows.subList(from, Math.min(from + sz, total)));
        return out;
    }

    public Map<String, Object> filterOptions(Scope scope) {
        List<Map<String, Object>> all = visible(scope);
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("scope", scope == null ? "All" : scope.label());
        o.put("products", PRODUCTS);
        o.put("callTypes", List.of("Raw Material", "Process", "Final"));
        o.put("statuses", concat(LIFECYCLE, List.of(CANCELLED)));
        o.put("outcomes", List.of("Accepted", "Partially Accepted", "Rejected", "Cancelled"));
        o.put("rios", distinct(all, "rio"));
        o.put("vendors", distinct(all, "vendorName"));
        o.put("ies", distinct(all, "ieName"));
        return o;
    }

    public Map<String, Object> summary(Scope scope, Map<String, String> f) {
        List<Map<String, Object>> rows = filter(visible(scope), f);
        List<Map<String, Object>> live = rows.stream().filter(r -> !CANCELLED.equals(r.get("currentStatus"))).toList();
        LocalDate today = LocalDate.now();

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (String s : concat(LIFECYCLE, List.of(CANCELLED))) byStatus.put(s, 0L);
        rows.forEach(r -> byStatus.merge(str(r.get("currentStatus")), 1L, Long::sum));

        Map<String, Object> k = new LinkedHashMap<>();
        k.put("totalCalls", rows.size());
        // Calls Pending = not operationally completed (inspection, IC issuance or closing still due)
        k.put("callsPending", live.stream().filter(r -> stageIdx(r) < 6).count());
        k.put("inspectionPending", live.stream().filter(r -> stageIdx(r) < 4).count());
        k.put("pendingForIc", byStatus.get("Pending for IC Issuance"));
        k.put("pendingForClosing", byStatus.get("Pending for Closing"));
        k.put("pendingForBilling", byStatus.get("Pending for Billing"));
        k.put("billingCompleted", live.stream().filter(r -> num(r.get("billCount")) > 0).count());
        k.put("paymentPending", byStatus.get("Payment Pending"));
        k.put("paymentCompleted", byStatus.get("Payment Done"));
        k.put("cancelled", byStatus.get(CANCELLED));
        k.put("rejected", rows.stream().filter(r -> "Rejected".equals(r.get("callOutcome"))).count());

        Map<String, Object> fin = new LinkedHashMap<>();
        fin.put("totalInspectionFee", sumOrNull(live, "inspectionFee"));
        fin.put("billingDone", sumOrNull(live, "billingDone"));
        fin.put("billingPending", null);
        fin.put("paymentDone", sumOrNull(live, "paymentDone"));
        fin.put("paymentPending", sumOrNull(live, "paymentPending"));
        fin.put("invoiceCount", live.stream().mapToLong(r -> num(r.get("billCount"))).sum());
        fin.put("paymentCount", live.stream().mapToLong(r -> num(r.get("paymentCount"))).sum());

        // 4.3 performance
        long overdue = live.stream().filter(r -> stageIdx(r) < 4 && r.get("desiredDate") != null
                && ((LocalDate) r.get("desiredDate")).isBefore(today)).count();
        List<Map<String, Object>> done = live.stream().filter(r -> r.get("completionDate") != null).toList();
        long onTime = done.stream().filter(r -> r.get("desiredDate") != null
                && !((LocalDate) r.get("completionDate")).isAfter((LocalDate) r.get("desiredDate"))).count();
        long late = done.stream().filter(r -> r.get("desiredDate") != null
                && ((LocalDate) r.get("completionDate")).isAfter((LocalDate) r.get("desiredDate"))).count();
        OptionalDouble avg = done.stream().filter(r -> r.get("raisedDate") != null)
                .mapToLong(r -> ChronoUnit.DAYS.between((LocalDate) r.get("raisedDate"), (LocalDate) r.get("completionDate")))
                .filter(d -> d >= 0).average();
        Map<String, Object> perf = new LinkedHashMap<>();
        perf.put("overdueDesiredDate", overdue);
        perf.put("completedOnTime", onTime);
        perf.put("completedLate", late);
        perf.put("avgCompletionDays", avg.isPresent() ? Math.round(avg.getAsDouble() * 10) / 10.0 : null);
        perf.put("ieWise", group(live, "ieName", false));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("kpis", k);
        out.put("financial", fin);
        out.put("performance", perf);
        out.put("byStatus", byStatus);
        out.put("productWise", productWise(live));
        out.put("rioWise", group(live, "rio", true));
        // SRS 7: which vendor has the highest pending workload (top 10 by pending calls)
        List<Map<String, Object>> vendorWise = group(live, "vendorName", true);
        out.put("vendorWise", vendorWise.subList(0, Math.min(10, vendorWise.size())));
        return out;
    }

    /** Full details of one call: call info, workflow history, schedules, IBS bills and payments. */
    public Map<String, Object> details(Scope scope, String callNo) {
        if (callNo == null || callNo.isBlank()) throw new IllegalArgumentException("Call ID is required.");
        String c = callNo.trim();
        Map<String, Object> call = visible(scope).stream().filter(r -> c.equalsIgnoreCase(str(r.get("callId"))))
                .findFirst().orElseThrow(() -> new NoSuchElementException("Call " + c + " not found."));
        String product = str(call.get("product"));
        List<Map<String, Object>> history;
        List<Map<String, Object>> schedules;
        if ("ERC".equals(product)) {
            history = jdbc.queryForList("SELECT WORKFLOWTRANSITIONID AS id, ACTION AS action, STATUS AS status, "
                    + "current_role_name AS fromRole, next_role_name AS toRole, REMARKS AS remarks, rio, "
                    + "COALESCE(assigned_to_user, process_ie_user_id) AS userId, CREATEDBY AS createdBy, CREATEDDATE AS at "
                    + "FROM WORKFLOW_TRANSITION WHERE REQUESTID = ? ORDER BY WORKFLOWTRANSITIONID", c);
            schedules = jdbc.queryForList("SELECT schedule_date AS date, status, reason, created_at AS at "
                    + "FROM inspection_schedule WHERE call_no = ? ORDER BY id", c);
        } else {
            String wt = "Sleeper".equals(product) ? "sleeper_workflow_transaction" : "rail_workflow_transaction";
            String st = "Sleeper".equals(product) ? "sleeper_schedule" : "rail_inspection_schedule";
            history = jdbc.queryForList("SELECT workflow_transition_id AS id, action, status, current_role AS fromRole, "
                    + "next_role AS toRole, remarks, rio, assigned_to_user AS userId, created_by AS createdBy, created_date AS at "
                    + "FROM " + wt + " WHERE request_id = ? ORDER BY workflow_transition_id", c);
            schedules = safeList("SELECT schedule_date AS date, reason, created_at AS at FROM " + st
                    + " WHERE call_no = ? ORDER BY id", c);
        }
        Map<Long, String> users = userNames();
        for (Map<String, Object> h : history) {
            h.put("userName", users.get(toLong(h.get("userId"))));
            h.put("createdByName", users.get(toLong(h.get("createdBy"))));
        }
        List<Map<String, Object>> bills = safeList("SELECT b.bill_no AS billNo, b.invoice_no AS invoiceNo, b.invoice_date AS invoiceDate, "
                + "b.bk_no AS bkNo, b.set_no AS setNo, b.invoice_pdf AS invoicePdf FROM ibs_bill_details b "
                + "WHERE b.ibs_call_registration_id IN (SELECT id FROM ibs_call_registration WHERE call_number = ?)", c);
        List<Map<String, Object>> payments = safeList("SELECT p.mer_txn_id AS txnId, p.amount, p.description, "
                + "p.txn_complete_date AS txnDate FROM ibs_payment_details p "
                + "WHERE p.ibs_call_registration_id IN (SELECT id FROM ibs_call_registration WHERE call_number = ?)", c);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("call", call);
        out.put("history", history);
        out.put("schedules", schedules);
        out.put("bills", bills);
        out.put("payments", payments);
        out.put("ics", icDetails(c));
        // SRS 3.3 inspection records: IE inspection events (started/paused/finished) captured by the existing snapshot service
        try {
            out.put("inspectionRecords", snapshotService.getSnapshotsByCallNo(c));
        } catch (Exception e) {
            log.warn("Call monitor: inspection records skipped for {}: {}", c, e.getMessage());
            out.put("inspectionRecords", List.of());
        }
        return out;
    }

    /** IC details (IC no., BK/Set, date, offered/passed/rejected, IC file) from the existing IBS builder. */
    private List<Map<String, Object>> icDetails(String callNo) {
        List<Map<String, Object>> out = new ArrayList<>();
        try {
            var regs = ibsCallRegistrationRepository.findByCallNumberOrderByIdDesc(callNo);
            if (regs == null || regs.isEmpty()) return out;
            for (var d : ibsService.getCompletedIbsCallsFor(regs)) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("icNumber", d.getIcNumber());
                m.put("bkNo", d.getBkNumber());
                m.put("setNo", d.getSetNumber());
                m.put("icDate", d.getIcDate());
                m.put("qtyOffered", d.getQuantityOffered());
                m.put("qtyPassed", d.getQuantityPassed());
                m.put("qtyRejected", d.getQuantityRejected());
                m.put("icFile", d.getIcFileLink());
                m.put("ibsStatus", d.getIbsStatus());
                out.add(m);
            }
        } catch (Exception e) {
            log.warn("Call monitor: IC details skipped for {}: {}", callNo, e.getMessage());
        }
        return out;
    }

    public void refresh() {
        cache = null;
    }

    // ------------------------------------------------------------------ loading

    /**
     * Rows served from memory. The full load runs ~25 table scans (all workflow history), so it is kept warm in the
     * background (warmCache) and a stale copy is served while it rebuilds; only the very first call after a start
     * (or after Refresh) waits for a load.
     */
    private List<Map<String, Object>> allCalls() {
        List<Map<String, Object>> c = cache;
        if (c != null) {
            if (System.currentTimeMillis() - cacheAt >= CACHE_MS) rebuildAsync();
            return c;
        }
        synchronized (this) {
            if (cache == null) rebuild();
            return cache;
        }
    }

    private final java.util.concurrent.atomic.AtomicBoolean rebuilding = new java.util.concurrent.atomic.AtomicBoolean(false);

    /** Rebuilds the rows; concurrent callers wait on the lock instead of loading twice. */
    private synchronized void rebuild() {
        long t0 = System.currentTimeMillis();
        List<Map<String, Object>> fresh = load();
        cache = Collections.unmodifiableList(fresh);
        cacheAt = System.currentTimeMillis();
        log.info("Call monitor rows rebuilt: {} calls in {} ms", fresh.size(), cacheAt - t0);
    }

    private void rebuildAsync() {
        if (!rebuilding.compareAndSet(false, true)) return;
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try { rebuild(); } catch (Exception e) { log.warn("Call monitor background rebuild failed: {}", e.getMessage()); }
            finally { rebuilding.set(false); }
        });
    }

    /** Keeps the rows warm so users never wait for the full load (first run shortly after start-up). */
    @org.springframework.scheduling.annotation.Scheduled(initialDelay = 30_000, fixedDelay = CACHE_MS)
    public void warmCache() {
        if (!rebuilding.compareAndSet(false, true)) return;
        try { rebuild(); } catch (Exception e) { log.warn("Call monitor warm-up failed: {}", e.getMessage()); }
        finally { rebuilding.set(false); }
    }

    private List<Map<String, Object>> load() {
        Map<Long, String> users = userNames();
        Map<String, Long> userByCode = userIdsByCode();
        Map<String, String> vendors = vendorNames();
        Map<String, Fin> fin = finance();
        List<Map<String, Object>> rows = new ArrayList<>();

        // IC result quantities per call: [accepted, rejected]
        Map<Long, BigDecimal[]> ercQa = new HashMap<>();
        mergeQa(ercQa, "SELECT ic_id AS k, SUM(total_accepted_qty) AS a, SUM(total_rejected_qty) AS r FROM final_inspection_details GROUP BY ic_id");
        mergeQa(ercQa, "SELECT ic_id AS k, SUM(qty_accepted) AS a, SUM(qty_rejected) AS r FROM process_inspection_details GROUP BY ic_id");
        Map<String, BigDecimal[]> slQa = qaByCall("SELECT call_number AS k, SUM(total_accepted) AS a, SUM(total_rejected) AS r "
                + "FROM sleeper_final_result GROUP BY call_number");
        Map<String, BigDecimal[]> rpQa = qaByCall("SELECT call_no AS k, SUM(accepted_qty) AS a, SUM(rejected_qty) AS r "
                + "FROM rail_final_inspection_lot_results GROUP BY call_no");

        // IE fallback when the workflow has no assigned user: primary IE mapped to the POI (ERC), else who scheduled the call
        Map<String, Long> poiIe = new HashMap<>();
        for (Map<String, Object> r : safeList("SELECT poi_code, employee_code FROM ie_pincode_poi_mapping "
                + "WHERE UPPER(product) = 'ERC' ORDER BY CASE WHEN UPPER(ie_type) = 'PRIMARY' THEN 0 ELSE 1 END, id DESC")) {
            Long id = userByCode.get(str(r.get("employee_code")).toUpperCase(Locale.ROOT));
            if (id != null) poiIe.putIfAbsent(cleanCode(str(r.get("poi_code"))), id);
        }
        Map<String, Long> ercSchBy = scheduledBy("inspection_schedule", userByCode);
        Map<String, Long> slSchBy = scheduledBy("sleeper_schedule", userByCode);
        Map<String, Long> rpSchBy = scheduledBy("rail_inspection_schedule", userByCode);

        // ---- ERC
        Map<String, Wf> ercWf = workflow("SELECT REQUESTID AS rid, ACTION AS action, STATUS AS status, rio, "
                + "COALESCE(assigned_to_user, process_ie_user_id) AS ie, CREATEDDATE AS at, WORKFLOWTRANSITIONID AS id "
                + "FROM WORKFLOW_TRANSITION ORDER BY WORKFLOWTRANSITIONID");
        Map<String, LocalDate> ercSch = schedules("inspection_schedule");
        Map<Long, BigDecimal> qty = new HashMap<>();
        mergeQty(qty, "SELECT ic_id AS k, SUM(total_offered_qty_mt) AS q FROM rm_inspection_details GROUP BY ic_id");
        mergeQty(qty, "SELECT ic_id AS k, SUM(offered_qty) AS q FROM process_inspection_details GROUP BY ic_id");
        mergeQty(qty, "SELECT ic_id AS k, SUM(total_offered_qty) AS q FROM final_inspection_details GROUP BY ic_id");
        for (Map<String, Object> r : safeList("SELECT id, ic_number, type_of_call, vendor_id, company_name, po_no, po_serial_no, "
                + "desired_inspection_date, actual_inspection_date, status, created_at, place_of_inspection FROM inspection_calls")) {
            String callNo = str(r.get("ic_number"));
            if (callNo.isEmpty()) continue;
            String vCode = str(r.get("vendor_id"));
            String vName = firstNonBlank(vendors.get(cleanCode(vCode)), str(r.get("company_name")), vCode);
            Long ieFb = ercSchBy.getOrDefault(callNo, poiIe.get(cleanCode(str(r.get("place_of_inspection")))));
            rows.add(build("ERC", callNo, callType(str(r.get("type_of_call")), callNo), vCode, vName,
                    join(str(r.get("po_no")), str(r.get("po_serial_no"))), qty.get(toLong(r.get("id"))),
                    toDate(r.get("desired_inspection_date")), toDate(r.get("created_at")), str(r.get("status")),
                    toDate(r.get("actual_inspection_date")), ercWf.get(callNo), ercSch.get(callNo), fin.get(callNo), users,
                    ercQa.get(toLong(r.get("id"))), ieFb));
        }

        // ---- Sleeper
        Map<String, Wf> slWf = workflow("SELECT request_id AS rid, action, status, rio, assigned_to_user AS ie, "
                + "created_date AS at, workflow_transition_id AS id FROM sleeper_workflow_transaction ORDER BY workflow_transition_id");
        Map<String, LocalDate> slSch = schedules("sleeper_schedule");
        Map<String, String[]> plants = new HashMap<>();
        for (Map<String, Object> p : safeList("SELECT plant_id, vendor_code, company_name, rio FROM vendor_plant")) {
            plants.put(str(p.get("plant_id")), new String[]{str(p.get("vendor_code")), str(p.get("company_name")), str(p.get("rio"))});
        }
        for (Map<String, Object> r : safeList("SELECT call_no, po_no, sr_no, total_offered, desired_inspection_date, status, "
                + "created_at, plant_id FROM sleeper_inspection_call")) {
            String callNo = str(r.get("call_no"));
            if (callNo.isEmpty()) continue;
            String[] p = plants.getOrDefault(str(r.get("plant_id")), new String[]{"", "", ""});
            String vName = firstNonBlank(vendors.get(cleanCode(p[0])), p[1], p[0]);
            Map<String, Object> row = build("Sleeper", callNo, "Final", p[0], vName, join(str(r.get("po_no")), str(r.get("sr_no"))),
                    toBig(r.get("total_offered")), toDate(r.get("desired_inspection_date")), toDate(r.get("created_at")),
                    str(r.get("status")), null, slWf.get(callNo), slSch.get(callNo), fin.get(callNo), users,
                    slQa.get(callNo), slSchBy.get(callNo));
            if (str(row.get("rio")).isEmpty()) row.put("rio", p[2]);
            rows.add(row);
        }

        // ---- Rail Pad
        Map<String, Wf> rpWf = workflow("SELECT request_id AS rid, action, status, rio, assigned_to_user AS ie, "
                + "created_date AS at, workflow_transition_id AS id FROM rail_workflow_transaction ORDER BY workflow_transition_id");
        Map<String, LocalDate> rpSch = schedules("rail_inspection_schedule");
        for (Map<String, Object> r : safeList("SELECT call_no, call_type, vendor_code, po_no, po_sr, total_qty, "
                + "inspection_date, status, created_at FROM rail_inspection_call")) {
            String callNo = str(r.get("call_no"));
            if (callNo.isEmpty()) continue;
            String vCode = str(r.get("vendor_code"));
            String vName = firstNonBlank(vendors.get(cleanCode(vCode)), vCode);   // vendor_name is @Transient, not a column
            rows.add(build("Rail Pad", callNo, callType(str(r.get("call_type")), callNo), vCode, vName,
                    join(str(r.get("po_no")), str(r.get("po_sr"))), toBig(r.get("total_qty")),
                    toDate(r.get("inspection_date")), toDate(r.get("created_at")), str(r.get("status")), null,
                    rpWf.get(callNo), rpSch.get(callNo), fin.get(callNo), users, rpQa.get(callNo), rpSchBy.get(callNo)));
        }
        return rows;
    }

    private Map<String, Object> build(String product, String callNo, String type, String vCode, String vName, String po,
                                      BigDecimal qty, LocalDate desired, LocalDate raised, String callStatus,
                                      LocalDate actualDate, Wf wf, LocalDate scheduled, Fin fin, Map<Long, String> users,
                                      BigDecimal[] qa, Long ieFallback) {
        String text = (callStatus + " " + (wf == null ? "" : wf.latestText)).toUpperCase(Locale.ROOT);
        boolean cancelled = has(text, "CANCEL", "WITHDRAW", "DELETED");
        boolean rejected = has(text, "REJECT");
        boolean partial = has(text, "PARTIAL");
        // Sent to IBS = the workflow reached Send Call to IBS (or IBS already has bills / payments for it).
        // A row in ibs_call_registration alone is not enough: IBS registers the call when it is raised (Call Registered).
        boolean ibs = (wf != null && wf.sentToIbs) || (fin != null && (fin.billCount > 0 || fin.paymentCount > 0 || fin.paid.signum() > 0));
        boolean icDone = wf != null && wf.icIssued;
        boolean completed = wf != null && wf.completedAt != null || actualDate != null && icDone;
        boolean inInspection = wf != null && wf.started;
        boolean ieAssigned = wf != null && wf.ieUser != null;

        String status;
        if (cancelled) status = CANCELLED;
        else if (fin != null && fin.billCount > 0 && fin.paid.signum() > 0 && "COMPLETED".equalsIgnoreCase(fin.billingStatus)) status = "Payment Done";
        else if (fin != null && fin.billCount > 0) status = "Payment Pending";
        else if (fin != null && fin.paid.signum() > 0) status = "Payment Done";
        else if (ibs) status = "Pending for Billing";
        else if (icDone) status = "Pending for Closing";
        else if (completed) status = "Pending for IC Issuance";
        else if (inInspection) status = "Under Inspection";
        else if (scheduled != null) status = "Scheduled for Inspection";
        else if (ieAssigned) status = "Assigned to IE";
        else status = "Raised by Vendor";

        // Outcome: IC result quantities first (accepted vs rejected), status words only when no IC result exists
        String outcome = null;
        BigDecimal acc = qa == null ? BigDecimal.ZERO : qa[0], rej = qa == null ? BigDecimal.ZERO : qa[1];
        if (cancelled) outcome = "Cancelled";
        else if (acc.signum() > 0 || rej.signum() > 0) {
            outcome = rej.signum() == 0 ? "Accepted" : acc.signum() == 0 ? "Rejected" : "Partially Accepted";
        }
        else if (rejected) outcome = "Rejected";
        else if (partial) outcome = "Partially Accepted";
        else if (LIFECYCLE.indexOf(status) >= 4) outcome = "Accepted";

        LocalDate completion = wf != null && wf.completedAt != null ? wf.completedAt : (completed ? actualDate : null);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("callId", callNo);
        m.put("product", product);
        m.put("callType", type);
        m.put("rio", wf == null ? "" : str(wf.rio));
        m.put("vendorCode", vCode);
        m.put("vendorName", vName);
        m.put("poSrNo", po);
        m.put("callQty", qty);
        Long ie = wf != null && wf.ieUser != null ? wf.ieUser : ieFallback;
        m.put("ieName", ie == null ? "" : users.getOrDefault(ie, "User " + ie));
        m.put("ieUserId", ie);
        m.put("acceptedQty", qa == null ? null : acc);
        m.put("rejectedQty", qa == null ? null : rej);
        m.put("raisedDate", raised);
        m.put("desiredDate", desired);
        m.put("scheduledDate", scheduled);
        m.put("completionDate", completion);
        m.put("callOutcome", outcome);
        m.put("currentStatus", status);
        m.put("lastAction", wf == null ? null : wf.latestAction);
        m.put("lastActionAt", wf == null ? null : wf.latestAt);
        m.put("inspectionFee", null);                       // no fee source in SARTHI / IBS
        m.put("billingDone", null);                         // IBS bill details carry no amount
        m.put("paymentDone", fin == null ? BigDecimal.ZERO : fin.paid);
        m.put("paymentPending", null);                      // needs billed amount
        m.put("billCount", fin == null ? 0 : fin.billCount);
        m.put("paymentCount", fin == null ? 0 : fin.paymentCount);
        m.put("billingStatus", fin == null ? null : fin.billingStatus);
        return m;
    }

    /** Latest workflow state per call, plus milestone flags scanned over the whole history. */
    private Map<String, Wf> workflow(String sql) {
        Map<String, Wf> map = new HashMap<>();
        for (Map<String, Object> r : safeList(sql)) {
            String rid = str(r.get("rid"));
            if (rid.isEmpty()) continue;
            Wf w = map.computeIfAbsent(rid, x -> new Wf());
            String act = str(r.get("action")).toUpperCase(Locale.ROOT);
            String st = str(r.get("status")).toUpperCase(Locale.ROOT);
            String t = act + " " + st;
            LocalDate at = toDate(r.get("at"));
            w.latestText = t;
            w.latestAction = firstNonBlank(str(r.get("action")), str(r.get("status")));
            w.latestAt = r.get("at");
            if (!str(r.get("rio")).isEmpty()) w.rio = str(r.get("rio"));
            Long ie = toLong(r.get("ie"));
            if (ie != null) w.ieUser = ie;
            if (has(t, "INITIATE_INSPECTION", "START_INSPECTION", "VERIFY_MATERIAL", "PAUSE", "RESUME", "ENTRY_INSPECTION", "INSPECTION_STARTED"))
                w.started = true;
            // IC_ISSUE (Sleeper / Rail Pad): inspection done, IC sent for issue
            if (has(t, "INSPECTION_COMPLETE", "COMPLETE_INSPECTION", "SUBMIT_INSPECTION_RESULTS", "INSPECTION_COMPLETED", "IC_ISSUE")
                    || act.equals("FINISH")) {
                w.started = true;
                if (w.completedAt == null) w.completedAt = at;
            }
            // ERC: GENERATE_IC / DSC_SIGN_IC; Sleeper / Rail Pad: IC_GENERATION / DSC_SIGN_IC
            if (has(t, "GENERATE_IC", "DSC_SIGN", "IC_ISSUED", "IC_GENERATED", "IC_GENERATION", "UPLOAD_SIGNED_IC")) {
                w.icIssued = true;
                if (w.completedAt == null) w.completedAt = at;
            }
            // Sleeper treats a CLOSED / CLOSE_CALL action as the same step as Send Call to IBS (exact action only)
            if (has(t, "SEND_CALL_TO_IBS", "SENT_TO_IBS", "SEND CALL TO IBS") || act.equals("CLOSED") || act.equals("CLOSE_CALL"))
                w.sentToIbs = true;
        }
        return map;
    }

    private Map<String, LocalDate> schedules(String table) {
        Map<String, LocalDate> m = new HashMap<>();
        for (Map<String, Object> r : safeList("SELECT call_no, schedule_date FROM " + table + " ORDER BY id")) {
            LocalDate d = toDate(r.get("schedule_date"));
            if (d != null) m.put(str(r.get("call_no")), d);   // latest wins
        }
        return m;
    }

    private Map<String, Fin> finance() {
        Map<Long, Fin> byReg = new HashMap<>();
        Map<String, Fin> byCall = new HashMap<>();
        for (Map<String, Object> r : safeList("SELECT id, call_number, billing_status FROM ibs_call_registration")) {
            String call = str(r.get("call_number"));
            if (call.isEmpty()) continue;
            Fin f = byCall.computeIfAbsent(call, x -> new Fin());
            if (f.billingStatus == null || "COMPLETED".equalsIgnoreCase(str(r.get("billing_status"))))
                f.billingStatus = (String) r.get("billing_status");
            byReg.put(toLong(r.get("id")), f);
        }
        for (Map<String, Object> r : safeList("SELECT ibs_call_registration_id AS rid, COUNT(*) AS n FROM ibs_bill_details GROUP BY ibs_call_registration_id")) {
            Fin f = byReg.get(toLong(r.get("rid")));
            if (f != null) f.billCount += num(r.get("n"));
        }
        for (Map<String, Object> r : safeList("SELECT ibs_call_registration_id AS rid, COUNT(*) AS n, COALESCE(SUM(amount),0) AS amt "
                + "FROM ibs_payment_details GROUP BY ibs_call_registration_id")) {
            Fin f = byReg.get(toLong(r.get("rid")));
            if (f != null) {
                f.paymentCount += num(r.get("n"));
                f.paid = f.paid.add(toBig(r.get("amt")));
            }
        }
        return byCall;
    }

    private Map<Long, String> userNames() {
        Map<Long, String> m = new HashMap<>();
        for (Map<String, Object> r : safeList("SELECT USERID, FULL_NAME, USERNAME FROM USER_MASTER")) {
            m.put(toLong(r.get("USERID")), firstNonBlank(str(r.get("FULL_NAME")), str(r.get("USERNAME"))));
        }
        return m;
    }

    private Map<String, String> vendorNames() {
        Map<String, String> m = new HashMap<>();
        for (Map<String, Object> r : safeList("SELECT vendor_code, vendor_name FROM vendor_master")) {
            m.put(cleanCode(str(r.get("vendor_code"))), str(r.get("vendor_name")));
        }
        return m;
    }

    private void mergeQa(Map<Long, BigDecimal[]> qa, String sql) {
        for (Map<String, Object> r : safeList(sql)) {
            Long k = toLong(r.get("k"));
            if (k == null) continue;
            BigDecimal[] v = qa.computeIfAbsent(k, x -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            v[0] = v[0].add(toBig(r.get("a")));
            v[1] = v[1].add(toBig(r.get("r")));
        }
    }

    private Map<String, BigDecimal[]> qaByCall(String sql) {
        Map<String, BigDecimal[]> m = new HashMap<>();
        for (Map<String, Object> r : safeList(sql)) {
            String k = str(r.get("k"));
            if (!k.isEmpty()) m.put(k, new BigDecimal[]{toBig(r.get("a")), toBig(r.get("r"))});
        }
        return m;
    }

    /** Who scheduled each call (latest schedule row), when created_by holds a user id or employee code. */
    private Map<String, Long> scheduledBy(String table, Map<String, Long> userByCode) {
        Map<String, Long> m = new HashMap<>();
        for (Map<String, Object> r : safeList("SELECT call_no, created_by FROM " + table + " ORDER BY id")) {
            String by = str(r.get("created_by"));
            Long id = userByCode.get(by.toUpperCase(Locale.ROOT));
            if (id == null && by.matches("\\d{1,9}")) id = Long.parseLong(by);
            if (id != null) m.put(str(r.get("call_no")), id);
        }
        return m;
    }

    private Map<String, Long> userIdsByCode() {
        Map<String, Long> m = new HashMap<>();
        for (Map<String, Object> r : safeList("SELECT USERID, EMPLOYEE_CODE FROM USER_MASTER WHERE EMPLOYEE_CODE IS NOT NULL")) {
            Long id = toLong(r.get("USERID"));
            String code = str(r.get("EMPLOYEE_CODE")).toUpperCase(Locale.ROOT);
            if (id != null && !code.isEmpty()) m.put(code, id);
        }
        return m;
    }

    private void mergeQty(Map<Long, BigDecimal> qty, String sql) {
        for (Map<String, Object> r : safeList(sql)) {
            BigDecimal q = toBig(r.get("q"));
            if (q.signum() > 0) qty.merge(toLong(r.get("k")), q, BigDecimal::add);
        }
    }

    /** A missing table/column in one source must not break the whole dashboard. */
    private List<Map<String, Object>> safeList(String sql, Object... args) {
        try {
            return jdbc.queryForList(sql, args);
        } catch (Exception e) {
            log.warn("Call monitor: query skipped ({}): {}", sql.length() > 80 ? sql.substring(0, 80) : sql, e.getMessage());
            return new ArrayList<>();
        }
    }

    // ------------------------------------------------------------------ filtering & grouping

    private List<Map<String, Object>> filter(List<Map<String, Object>> all, Map<String, String> f) {
        LocalDate from = parse(f.get("fromDate"));
        LocalDate to = parse(f.get("toDate"));
        String q = lower(f.get("q"));
        return all.stream().filter(r -> {
            LocalDate d = (LocalDate) r.get("raisedDate");
            if (from != null && (d == null || d.isBefore(from))) return false;
            if (to != null && (d == null || d.isAfter(to))) return false;
            if (!matches(f.get("product"), r.get("product"))) return false;
            if (!matches(f.get("callType"), r.get("callType"))) return false;
            if (!matches(f.get("rio"), r.get("rio"))) return false;
            if (!matches(f.get("vendor"), r.get("vendorName"))) return false;
            if (!matches(f.get("ie"), r.get("ieName"))) return false;
            if (!matches(f.get("status"), r.get("currentStatus"))) return false;
            if (!matches(f.get("outcome"), r.get("callOutcome"))) return false;
            if ("true".equalsIgnoreCase(f.get("overdue"))
                    && !(stageIdx(r) < 4 && d != null && r.get("desiredDate") != null
                    && ((LocalDate) r.get("desiredDate")).isBefore(LocalDate.now()))) return false;
            if ("true".equalsIgnoreCase(f.get("billed")) && num(r.get("billCount")) == 0) return false;
            if ("true".equalsIgnoreCase(f.get("paid")) && toBig(r.get("paymentDone")).signum() <= 0) return false;
            if (!q.isEmpty()) {
                return lower(str(r.get("callId"))).contains(q) || lower(str(r.get("vendorName"))).contains(q)
                        || lower(str(r.get("poSrNo"))).contains(q);
            }
            return true;
        }).collect(Collectors.toCollection(ArrayList::new));
    }

    /** Multi-select filters arrive comma-separated. */
    private static boolean matches(String filter, Object value) {
        if (filter == null || filter.isBlank()) return true;
        String v = str(value);
        for (String part : filter.split(",")) if (part.trim().equalsIgnoreCase(v)) return true;
        return false;
    }

    private List<Map<String, Object>> productWise(List<Map<String, Object>> rows) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (String p : PRODUCTS) {
            List<Map<String, Object>> g = rows.stream().filter(r -> p.equals(r.get("product"))).toList();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("product", p);
            m.put("calls", g.size());
            m.put("pending", g.stream().filter(r -> stageIdx(r) < 6).count());
            m.put("completed", g.stream().filter(r -> stageIdx(r) >= 4).count());
            m.put("billedCalls", g.stream().filter(r -> num(r.get("billCount")) > 0).count());
            m.put("paymentDone", sum(g, "paymentDone"));
            out.add(m);
        }
        return out;
    }

    private List<Map<String, Object>> group(List<Map<String, Object>> rows, String key, boolean withMoney) {
        Map<String, List<Map<String, Object>>> g = rows.stream()
                .collect(Collectors.groupingBy(r -> firstNonBlank(str(r.get(key)), "Not assigned"), TreeMap::new, Collectors.toList()));
        List<Map<String, Object>> out = new ArrayList<>();
        g.forEach((name, list) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", name);
            m.put("pending", list.stream().filter(r -> stageIdx(r) < 4).count());
            m.put("completed", list.stream().filter(r -> stageIdx(r) >= 4).count());
            if (withMoney) {
                m.put("billedCalls", list.stream().filter(r -> num(r.get("billCount")) > 0).count());
                m.put("paymentDone", sum(list, "paymentDone"));
            }
            out.add(m);
        });
        out.sort((a, b) -> Long.compare(num(b.get("pending")), num(a.get("pending"))));
        return out;
    }

    private static Comparator<Map<String, Object>> comparator(String key) {
        Function<Map<String, Object>, Comparable> get = r -> {
            Object v = r.get(key);
            return v instanceof Comparable c ? c : (v == null ? null : v.toString());
        };
        return (a, b) -> {
            Comparable x = get.apply(a), y = get.apply(b);
            if (x == null && y == null) return 0;
            if (x == null) return -1;
            if (y == null) return 1;
            try {
                return x.compareTo(y);
            } catch (ClassCastException e) {
                return x.toString().compareTo(y.toString());
            }
        };
    }

    // ------------------------------------------------------------------ helpers

    private static int stageIdx(Map<String, Object> r) {
        return LIFECYCLE.indexOf(str(r.get("currentStatus")));
    }

    private static String callType(String raw, String callNo) {
        String t = raw.toUpperCase(Locale.ROOT);
        if (t.contains("RAW") || t.equals("RM")) return "Raw Material";
        if (t.contains("PROCESS")) return "Process";
        if (t.contains("FINAL")) return "Final";
        String c = callNo.toUpperCase(Locale.ROOT);
        if (c.startsWith("ER")) return "Raw Material";
        if (c.startsWith("EP") || c.startsWith("RPP")) return "Process";
        return "Final";
    }

    private static boolean has(String text, String... keys) {
        for (String k : keys) if (text.contains(k)) return true;
        return false;
    }

    private static List<String> distinct(List<Map<String, Object>> rows, String key) {
        return rows.stream().map(r -> str(r.get(key))).filter(s -> !s.isEmpty()).distinct().sorted().toList();
    }

    private static <T> List<T> concat(List<T> a, List<T> b) {
        List<T> l = new ArrayList<>(a);
        l.addAll(b);
        return l;
    }

    private static BigDecimal sum(List<Map<String, Object>> rows, String key) {
        return rows.stream().map(r -> toBig(r.get(key))).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Null when no row has a value (figure not available), otherwise the sum. */
    private static BigDecimal sumOrNull(List<Map<String, Object>> rows, String key) {
        return rows.stream().anyMatch(r -> r.get(key) != null) ? sum(rows, key) : null;
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString().trim();
    }

    private static String lower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    private static String cleanCode(String s) {
        return s == null ? "" : s.trim().replaceFirst("^:", "");
    }

    private static String join(String a, String b) {
        return b.isEmpty() ? a : a.isEmpty() ? b : a + " / " + b;
    }

    private static String firstNonBlank(String... v) {
        for (String s : v) if (s != null && !s.isBlank()) return s.trim();
        return "";
    }

    private static long num(Object o) {
        if (o instanceof Number n) return n.longValue();
        try {
            return o == null ? 0 : Long.parseLong(o.toString().trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static Long toLong(Object o) {
        if (o instanceof Number n) return n.longValue();
        try {
            return o == null || o.toString().isBlank() ? null : Long.parseLong(o.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static BigDecimal toBig(Object o) {
        if (o instanceof BigDecimal b) return b;
        if (o instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        try {
            return o == null ? BigDecimal.ZERO : new BigDecimal(o.toString().trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private static LocalDate toDate(Object o) {
        if (o == null) return null;
        if (o instanceof LocalDate d) return d;
        if (o instanceof java.sql.Date d) return d.toLocalDate();
        if (o instanceof Timestamp t) return t.toLocalDateTime().toLocalDate();
        if (o instanceof java.time.LocalDateTime t) return t.toLocalDate();
        if (o instanceof java.util.Date d) return new java.sql.Date(d.getTime()).toLocalDate();
        return parse(o.toString());
    }

    private static LocalDate parse(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return LocalDate.parse(s.trim().length() > 10 ? s.trim().substring(0, 10) : s.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static final class Wf {
        String latestText = "";
        String latestAction;
        Object latestAt;
        String rio;
        Long ieUser;
        boolean started, icIssued, sentToIbs;
        LocalDate completedAt;
    }

    private static final class Fin {
        String billingStatus;
        long billCount, paymentCount;
        BigDecimal paid = BigDecimal.ZERO;
    }
}
