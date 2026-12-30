package com.sarthi.Sleeper.service.Impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Data for the Sleeper call annexures (ITP observations, General Shift RM Annexures A-H,
 * Final Inspection Annexures 1-4), read for one inspection call.
 *
 * Final tests are read for the call's own batches. Raw-material tests carry only the IE who
 * did them, so they are read for the IEs mapped to the call's plant, done from
 * RM_LOOKBACK_DAYS before the first casting date up to the last casting date.
 */
@Service
public class SleeperCallAnnexureService {

    private static final int RM_LOOKBACK_DAYS = 30;

    // The annexure queries are independent; running them side by side saves one DB round trip each
    private static final ExecutorService POOL = Executors.newFixedThreadPool(8, r -> {
        Thread t = new Thread(r, "sleeper-annexure");
        t.setDaemon(true);
        return t;
    });

    private final NamedParameterJdbcTemplate jdbc;

    public SleeperCallAnnexureService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> getCallAnnexures(String callNo) {
        if (callNo == null || callNo.isBlank()) {
            throw invalid("Call No. is required");
        }
        List<Map<String, Object>> calls = jdbc.queryForList(
                "SELECT id, call_no, po_no, sr_no, sleeper_type, total_offered, total_rejected, plant_id, desired_inspection_date, created_at "
                        + "FROM sleeper_inspection_call WHERE call_no = :callNo ORDER BY id DESC LIMIT 1",
                Map.of("callNo", callNo.trim()));
        if (calls.isEmpty()) {
            throw invalid("Call " + callNo + " not found");
        }
        Map<String, Object> call = calls.get(0);
        Long callId = ((Number) call.get("id")).longValue();
        String plantId = (String) call.get("plant_id");

        List<Map<String, Object>> batches = jdbc.queryForList(
                "SELECT batch_no, cast_date, total_casted, previously_offered FROM sleeper_inspection_call_batch "
                        + "WHERE inspection_call_id = :id ORDER BY cast_date, batch_no",
                Map.of("id", callId));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("call", call);
        out.put("batches", batches);
        if (batches.isEmpty() || plantId == null) {
            return out;
        }

        List<String> batchNos = batches.stream().map(b -> String.valueOf(b.get("batch_no")).trim())
                .distinct().collect(Collectors.toList());
        List<LocalDate> castDates = batches.stream().map(b -> toLocalDate(b.get("cast_date")))
                .filter(Objects::nonNull).sorted().collect(Collectors.toList());
        LocalDate firstCast = castDates.isEmpty() ? null : castDates.get(0);
        LocalDate lastCast = castDates.isEmpty() ? null : castDates.get(castDates.size() - 1);

        // Declarations of the call's batches: same plant, batch no. and casting date
        Set<String> batchKeys = batches.stream()
                .map(b -> key(String.valueOf(b.get("batch_no")), toLocalDate(b.get("cast_date"))))
                .collect(Collectors.toSet());
        List<Long> pdIds = new ArrayList<>();
        for (Map<String, Object> pd : jdbc.queryForList(
                "SELECT id, batch_number, casting_date FROM production_declaration WHERE plant_id = :plant AND batch_number IN (:nos)",
                new MapSqlParameterSource("plant", plantId).addValue("nos", batchNos))) {
            if (batchKeys.contains(key(String.valueOf(pd.get("batch_number")), toLocalDate(pd.get("casting_date"))))) {
                pdIds.add(((Number) pd.get("id")).longValue());
            }
        }

        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("plantId", plantId);
        ctx.put("vendorCode", plantId.contains("/") ? plantId.substring(0, plantId.indexOf('/')) : plantId);
        ctx.put("firstCastDate", firstCast == null ? null : firstCast.toString());
        ctx.put("lastCastDate", lastCast == null ? null : lastCast.toString());
        ctx.put("rmFromDate", firstCast == null ? null : firstCast.minusDays(RM_LOOKBACK_DAYS).toString());
        ctx.put("declarationIds", pdIds);
        out.put("context", ctx);

        Set<LocalDate> castDays = new HashSet<>(castDates);
        out.put("rm", rawMaterial(plantId, firstCast, lastCast, batchKeys));
        out.put("fi", finalInspection(plantId, batchNos, pdIds, batchKeys, castDays, (String) call.get("sleeper_type")));
        return out;
    }

    // ---------------------------------------------------------------- General shift RM (Annexures A-H)

    private Map<String, Object> rawMaterial(String plantId, LocalDate firstCast, LocalDate lastCast, Set<String> batchKeys) {
        Map<String, Object> rm = new LinkedHashMap<>();
        List<Object[]> tasks = new ArrayList<>();
        if (firstCast == null) {
            return rm;
        }
        List<Integer> ies = jdbc.queryForList(
                "SELECT DISTINCT ie_user_id FROM sleeper_poi_ie_mapping WHERE plant_id = :plant AND ie_user_id IS NOT NULL",
                Map.of("plant", plantId), Integer.class);
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("ies", ies.isEmpty() ? List.of(-1) : ies)
                .addValue("from", Date.valueOf(firstCast.minusDays(RM_LOOKBACK_DAYS)))
                .addValue("to", Date.valueOf(lastCast))
                .addValue("plant", plantId);
        String w = " WHERE created_by IN (:ies) AND test_date BETWEEN :from AND :to ORDER BY test_date, id";

        task(tasks, rm, "normalConsistency", () -> withChildren(jdbc.queryForList("SELECT * FROM cement_normal_consistency" + w, p),
                "cement_normal_consistency_observation", "cement_normal_consistency_id", "observations"));
        task(tasks, rm, "settingTime", () -> withChildren(jdbc.queryForList("SELECT * FROM cement_setting_time" + w, p),
                "cement_setting_time_observation", "cement_setting_time_id", "observations"));
        task(tasks, rm, "sevenDayStrength", () -> withChildren(jdbc.queryForList("SELECT * FROM cement_7_day_strength" + w, p),
                "cement_7_day_strength_cube", "cement_7_day_strength_id", "cubes"));
        task(tasks, rm, "specificSurface", () -> jdbc.queryForList("SELECT * FROM cement_specific_surface" + w, p));
        task(tasks, rm, "fineness", () -> jdbc.queryForList("SELECT * FROM cement_fineness_test" + w, p));
        task(tasks, rm, "aggregate10mm", () -> jdbc.queryForList("SELECT * FROM aggregate_10mm_quality" + w, p));
        task(tasks, rm, "aggregate20mm", () -> jdbc.queryForList("SELECT * FROM aggregate_20mm_quality" + w, p));
        task(tasks, rm, "aggregateSoundness", () -> jdbc.queryForList("SELECT * FROM aggregate_soundness_test" + w, p));
        task(tasks, rm, "flakiness", () -> withChildren(jdbc.queryForList("SELECT * FROM aggregate_flakiness_test" + w, p),
                "aggregate_flakiness_row", "flakiness_test_id", "rows"));
        task(tasks, rm, "granulometric", () -> withChildren(jdbc.queryForList("SELECT * FROM aggregate_granulometric_test" + w, p),
                "aggregate_granulometric_row", "granulometric_test_id", "rows"));
        task(tasks, rm, "sgci", () -> withChildren(jdbc.queryForList("SELECT * FROM sgci_insert_audit" + w, p),
                "sgci_insert_reading", "audit_id", "readings"));
        task(tasks, rm, "water", () -> jdbc.queryForList("SELECT * FROM water_quality_test" + w, p));
        task(tasks, rm, "htsWire", () -> jdbc.queryForList(
                "SELECT t.*, hw.date_of_receipt, hw.grade_spec, hw.manufacturer, hw.invoice_number, hw.invoice_date, "
                        + "hw.rites_ic_number, hw.rites_ic_date, hw.relaxation_test, hw.relaxation_test_date, "
                        + "hw.relaxation_test_validity, hw.total_qty_received "
                        + "FROM hts_wire_daily_test t LEFT JOIN hts_wire hw ON hw.id = t.inventory_id "
                        + "WHERE t.created_by IN (:ies) AND t.test_date BETWEEN :from AND :to ORDER BY t.test_date, t.id", p));
        // RITES ICs of HTS wire and SGCI inserts received at the plant (shown in the ITP)
        task(tasks, rm, "htsWireReceipts", () -> jdbc.queryForList(
                "SELECT date_of_receipt, grade_spec, manufacturer, invoice_number, rites_ic_number, rites_ic_date, total_qty_received "
                        + "FROM hts_wire WHERE plant_id = :plant AND date_of_receipt <= :to ORDER BY date_of_receipt DESC LIMIT 5", p));
        task(tasks, rm, "sgciReceipts", () -> jdbc.queryForList(
                "SELECT date_of_receipt, grade_type, manufacturer, invoice_number, rites_ic_number, rites_ic_date, total_qty_received "
                        + "FROM sgci_insert_inventory WHERE plant_id = :plant AND date_of_receipt <= :to ORDER BY date_of_receipt DESC LIMIT 5", p));
        // Annexure-E: moisture analysis of the call's batches only (batch no. + entry date = casting date)
        task(tasks, rm, "moisture", () -> withChildren(ofBatches(jdbc.queryForList(
                "SELECT * FROM moisture_analysis_entry WHERE plant_id = :plant AND entry_date BETWEEN :cf AND :to ORDER BY entry_date, entry_time, id",
                new MapSqlParameterSource(p.getValues()).addValue("cf", Date.valueOf(firstCast))), "batch_no", "entry_date", batchKeys),
                "moisture_section", "entry_id", "sections"));
        joinAll(tasks);
        return rm;
    }

    // ---------------------------------------------------------------- Final inspection (Annexures 1-4)

    private Map<String, Object> finalInspection(String plantId, List<String> batchNos, List<Long> pdIds, Set<String> batchKeys,
                                                Set<LocalDate> castDays, String sleeperType) {
        Map<String, Object> fi = new LinkedHashMap<>();
        List<Object[]> tasks = new ArrayList<>();
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("plant", plantId)
                .addValue("nos", batchNos)
                .addValue("pds", pdIds.isEmpty() ? List.of(-1L) : pdIds);

        // Batch tests: the call's batches by batch no. AND casting date (a batch no. can repeat on other days)
        task(tasks, fi, "steamCube", () -> withChildren(ofBatches(jdbc.queryForList(
                "SELECT * FROM steam_cube_testing WHERE plant_id = :plant AND batch_no IN (:nos) ORDER BY date_of_casting, id", p),
                "batch_no", "date_of_casting", batchKeys),
                "steam_cube_testing_details", "steam_cube_testing_id", "cubes"));
        task(tasks, fi, "waterCube", () -> withChildren(ofBatches(jdbc.queryForList(
                "SELECT * FROM water_cube_strength_test WHERE plant_id = :plant AND batch_number IN (:nos) ORDER BY casting_date, id", p),
                "batch_number", "casting_date", batchKeys),
                "water_cube_strength_detail", "strength_test_id", "cubes"));
        // MF: linked to the call's declarations, or (no link) the call's batch no. + casting date
        task(tasks, fi, "mf", () -> withChildren(jdbc.queryForList(
                "SELECT * FROM modulus_of_failure WHERE plant_id = :plant AND (declaration_id IN (:pds) OR batch_no IN (:nos)) ORDER BY casting_date, id", p)
                .stream().filter(r -> (r.get("declaration_id") != null && pdIds.contains(((Number) r.get("declaration_id")).longValue()))
                        || (isCallBatch(r, "batch_no", "casting_date", batchKeys) && sameSleeperType(r.get("sleeper_type"), sleeperType)))
                .collect(Collectors.toList()),
                "mf_test_details", "modulus_of_failure_id", "tests"));
        task(tasks, fi, "mr", () -> withChildren(ofType(ofBatches(jdbc.queryForList(
                "SELECT * FROM moment_of_resistance_test WHERE plant_id = :plant AND batch_number IN (:nos) ORDER BY date_of_testing, id", p),
                "batch_number", "casting_date", batchKeys), sleeperType),
                "moment_of_resistance_detail", "mr_test_id", "details"));
        // MOR has no batch no.: only the samples taken on the call's casting days
        if (!castDays.isEmpty()) {
            task(tasks, fi, "mor", () -> jdbc.queryForList(
                    "SELECT * FROM mor_test_result WHERE plant_id = :plant AND sampling_date IN (:days) ORDER BY testing_date, id",
                    new MapSqlParameterSource(p.getValues()).addValue("days",
                            castDays.stream().sorted().map(Date::valueOf).collect(Collectors.toList()))));
        }

        // Annexure-2 (critical) / Annexure-3 (non-critical) readings and visual rejections, per sleeper
        task(tasks, fi, "dimensions", () -> jdbc.queryForList(
                "SELECT h.batch_id, pd.batch_number, pd.casting_date, h.module_id, h.test_date, h.shift, "
                        + "r.id AS result_id, r.sleeper_no, r.result, r.rejection_reason, p.parameter_name, pr.parameter_result "
                        + "FROM inspection_test_header h "
                        + "JOIN production_declaration pd ON pd.id = h.batch_id "
                        + "JOIN inspection_test_result r ON r.test_header_id = h.id AND r.active = 1 "
                        + "LEFT JOIN inspection_parameter_result pr ON pr.test_result_id = r.id "
                        + "LEFT JOIN inspection_parameter p ON p.id = pr.parameter_id "
                        + "WHERE h.batch_id IN (:pds) AND UPPER(r.result) <> 'PENDING' AND (h.module_id IN (2, 3) OR (h.module_id = 1 AND UPPER(r.result) = 'REJECTED')) "
                        + "ORDER BY h.module_id, pd.batch_number, r.sleeper_no, p.id", p));
        // Demoulding defects of the call's batches (Annexure-1)
        task(tasks, fi, "demouldingDefects", () -> ofType(ofBatches(jdbc.queryForList(
                "SELECT di.batch_no, di.casting_date, di.sleeper_type, di.inspection_date, di.bench_no, di.process_status, di.visual_check, di.dim_check, "
                        + "di.overall_remarks, d.sleeper_no, d.visual_reason, d.dim_reason "
                        + "FROM demoulding_inspection di JOIN demoulding_defective_sleepers d ON d.inspection_id = di.id "
                        + "WHERE di.plant_id = :plant AND di.batch_no IN (:nos) ORDER BY di.casting_date, di.batch_no, d.id", p),
                "batch_no", "casting_date", batchKeys), sleeperType));
        joinAll(tasks);
        return fi;
    }

    // ---------------------------------------------------------------- helpers

    private static void task(List<Object[]> tasks, Map<String, Object> target, String name, Supplier<Object> query) {
        tasks.add(new Object[]{target, name, CompletableFuture.supplyAsync(query, POOL)});
    }

    @SuppressWarnings("unchecked")
    private static void joinAll(List<Object[]> tasks) {
        for (Object[] t : tasks) {
            ((Map<String, Object>) t[0]).put((String) t[1], ((CompletableFuture<Object>) t[2]).join());
        }
    }

    /** Attaches the child rows of each parent (child.fk = parent.id) under {@code name}. */
    private List<Map<String, Object>> withChildren(List<Map<String, Object>> parents, String table, String fk, String name) {
        if (parents.isEmpty()) {
            return parents;
        }
        List<Object> ids = parents.stream().map(r -> r.get("id")).collect(Collectors.toList());
        Map<Object, List<Map<String, Object>>> byParent = jdbc.queryForList(
                        "SELECT * FROM " + table + " WHERE " + fk + " IN (:ids) ORDER BY id", Map.of("ids", ids))
                .stream().collect(Collectors.groupingBy(r -> String.valueOf(r.get(fk)), LinkedHashMap::new, Collectors.toList()));
        for (Map<String, Object> r : parents) {
            r.put(name, byParent.getOrDefault(String.valueOf(r.get("id")), List.of()));
        }
        return parents;
    }

    private static InvalidInputException invalid(String message) {
        return new InvalidInputException(new ErrorDetails(400, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION, message));
    }

    /** Rows of the call's batches: batch no. + casting date both match. A row whose date can't be read is kept. */
    private static List<Map<String, Object>> ofBatches(List<Map<String, Object>> rows, String batchCol, String dateCol, Set<String> batchKeys) {
        return rows.stream().filter(r -> isCallBatch(r, batchCol, dateCol, batchKeys)).collect(Collectors.toList());
    }

    private static boolean isCallBatch(Map<String, Object> r, String batchCol, String dateCol, Set<String> batchKeys) {
        LocalDate d = lenientDate(r.get(dateCol));
        if (d == null) return true; // date missing / unreadable: the batch no. already matched in SQL
        return batchKeys.contains(key(String.valueOf(r.get(batchCol)), d));
    }

    /** Rows of the call's sleeper type (rows without a type are kept). */
    private static List<Map<String, Object>> ofType(List<Map<String, Object>> rows, String sleeperType) {
        return rows.stream().filter(r -> sameSleeperType(r.get("sleeper_type"), sleeperType)).collect(Collectors.toList());
    }

    /** Same sleeper type / drawing, ignoring case, spaces and punctuation ("RT 8527" = "RT-8527"); blank on either side matches. */
    static boolean sameSleeperType(Object rowType, String callType) {
        String a = rowType == null ? "" : rowType.toString().toUpperCase().replaceAll("[^A-Z0-9]", "");
        String b = callType == null ? "" : callType.toUpperCase().replaceAll("[^A-Z0-9]", "");
        return a.isEmpty() || b.isEmpty() || a.equals(b) || a.contains(b) || b.contains(a);
    }

    /** Date from a DATE / DATETIME column or text in yyyy-MM-dd, dd-MM-yyyy or dd/MM/yyyy; null if unreadable. */
    private static LocalDate lenientDate(Object o) {
        try {
            return toLocalDate(o);
        } catch (RuntimeException e) {
            String s = String.valueOf(o).trim();
            for (String f : new String[]{"dd-MM-yyyy", "dd/MM/yyyy", "d-M-yyyy", "d/M/yyyy"}) {
                try {
                    return LocalDate.parse(s.length() > 10 ? s.substring(0, 10) : s, java.time.format.DateTimeFormatter.ofPattern(f));
                } catch (RuntimeException ignored) {
                    // try the next format
                }
            }
            return null;
        }
    }

    private static String key(String batchNo, LocalDate d) {
        return (batchNo == null ? "" : batchNo.trim().toUpperCase()) + "|" + d;
    }

    private static LocalDate toLocalDate(Object o) {
        if (o == null) return null;
        if (o instanceof Date d) return d.toLocalDate();
        if (o instanceof java.sql.Timestamp t) return t.toLocalDateTime().toLocalDate();
        if (o instanceof LocalDate l) return l;
        if (o instanceof java.time.LocalDateTime l) return l.toLocalDate();
        String s = o.toString().trim();
        return s.length() >= 10 ? LocalDate.parse(s.substring(0, 10)) : null;
    }
}
