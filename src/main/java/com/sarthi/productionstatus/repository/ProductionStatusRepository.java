package com.sarthi.productionstatus.repository;

import static com.sarthi.productionstatus.ProductionStatusConstants.ERC;
import static com.sarthi.productionstatus.ProductionStatusConstants.RAILPAD;
import static com.sarthi.productionstatus.ProductionStatusConstants.SLEEPER;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.concurrent.CompletableFuture;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;

/**
 * Read-only queries for the Production Status report. Every product query returns the same columns, aggregated in
 * SQL (one query per product and entry type, no per-row lookups):
 * d, entry, plant_key, po_no, product_type, drawing_no, shift, produced, accepted, ic_no, rly (shift: production only).
 * Zone / type / drawing / search filters are applied in the service so one cached load serves every filter.
 * Rows are loaded up to the To date (history included); the service keeps only the selected range
 * (pending is now per period – the queries could later be limited to From..To for speed).
 * Plant keys drop the leading ':' so declarations (":3229/Sonipat") and results ("3229/Sonipat") match.
 * IC dates are converted to IST (DB in UTC); the call no. is read from the IC no. by pattern, never by position.
 * Older Rail Pad po_no is "PO/serial" - the serial is stripped before joining po_header.
 */
@Repository
@RequiredArgsConstructor
@lombok.extern.slf4j.Slf4j
public class ProductionStatusRepository {

    private final NamedParameterJdbcTemplate jdbc;

    /** Raw row before plant names / filters are applied. */
    public record Row(LocalDate date, String entry, String plantKey, String poNo, String productType, String drawingNo, String shift,
                      long produced, long accepted, String icNo, String railway) {
    }

    private static final String COLL = " COLLATE utf8mb4_unicode_ci";

    /**
     * Rail Pad drawing no. normalised to "T-<number>" so production ("RDSO/T-8747") and Final IC ("RT-8747") match;
     * falls back to the trimmed text when it has no drawing number. $col = the source column / expression.
     */
    private static final String DRAWING = "COALESCE(CONCAT('T-', REGEXP_SUBSTR($col, '[0-9]{3,5}(/[0-9]+)?')), NULLIF(TRIM($col), ''))";

    /** Sleeper production: IE-verified declarations (latest workflow step = module 11 Completed), per category x sleeper type (drawing). */
    private static final String SLEEPER_PRODUCTION = """
            SELECT pd.casting_date AS d, 'Production' AS entry,
                   CONVERT(TRIM(LEADING ':' FROM pd.plant_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS plant_key, CONVERT(pd.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci AS po_no,
                   CONVERT(COALESCE(NULLIF(TRIM(t.sleeper_category), ''), '-') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS product_type,
                   CONVERT(NULLIF(TRIM(t.sleeper_type), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS drawing_no,
                   CONVERT(NULLIF(TRIM(pd.shift), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS shift,
                   SUM(COALESCE(t.qty, pd.total_casted_sleepers, 0)) AS produced, 0 AS accepted, NULL AS ic_no
            FROM production_declaration pd
            JOIN (SELECT s.request_id
                  FROM sleeper_workflow_transaction s
                  JOIN (SELECT request_id, MAX(workflow_transition_id) AS m FROM sleeper_workflow_transaction GROUP BY request_id) x
                    ON x.m = s.workflow_transition_id
                  WHERE s.module_id = 11 AND s.status = 'Completed') v
              ON v.request_id = CAST(pd.id AS CHAR)
            LEFT JOIN (SELECT g.declaration_id, g.sleeper_category, g.sleeper_type, SUM(COALESCE(g.total_sleepers, 0)) AS qty
                       FROM production_longline_gang g GROUP BY g.declaration_id, g.sleeper_category, g.sleeper_type
                       UNION ALL
                       -- bench groups summed per chamber first (one ordered pass over idx_pbg_chamber_cat_type_qty,
                       -- no temp table); the outer GROUP BY sums the chambers of a declaration, so no regrouping here
                       SELECT sc.declaration_id, bc.sleeper_category, bc.sleeper_type, bc.qty
                       FROM production_stress_chamber sc
                       JOIN (SELECT chamber_id, sleeper_category, sleeper_type, SUM(COALESCE(total_sleepers, 0)) AS qty
                             FROM production_bench_group GROUP BY chamber_id, sleeper_category, sleeper_type) bc
                         ON bc.chamber_id = sc.id) t
              ON t.declaration_id = pd.id
            WHERE pd.casting_date <= :to
            GROUP BY pd.casting_date, plant_key, po_no, product_type, drawing_no, shift
            """;

    /**
     * Sleeper acceptance = Final IC issued: call sent to IBS (any workflow row SEND_CALL_TO_IBS); qty = sleeper_final_result
     * accepted (Nos); dated by first Final IC generation (IST), else the send-to-IBS date. Category from production by sleeper type.
     */
    private static final String SLEEPER_ACCEPTANCE = """
            SELECT DATE(COALESCE(ie.ic_dt, ibs.ibs_dt)) AS d, 'Acceptance' AS entry,
                   CONVERT(TRIM(LEADING ':' FROM COALESCE(r.plant_id, sc.plant_id)) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS plant_key, CONVERT(r.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci AS po_no,
                   CONVERT(COALESCE(NULLIF(TRIM(cm.cat), ''), '-') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS product_type,
                   CONVERT(NULLIF(TRIM(r.sleeper_type), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS drawing_no, NULL AS shift,
                   0 AS produced, SUM(COALESCE(r.total_accepted, 0)) AS accepted,
                   CONVERT(COALESCE(ie.ic_number, r.call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no
            FROM sleeper_final_result r
            JOIN (SELECT request_id, MIN(CONVERT_TZ(created_date, '+00:00', '+05:30')) AS ibs_dt
                  FROM sleeper_workflow_transaction
                  WHERE UPPER(COALESCE(status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(action, '')) = 'SEND_CALL_TO_IBS'
                  GROUP BY request_id) ibs
              ON ibs.request_id""" + COLL + " = r.call_number" + COLL + """

            LEFT JOIN (SELECT REGEXP_SUBSTR(IC_NUMBER, 'SF-[0-9]+') AS call_no, MAX(IC_NUMBER) AS ic_number,
                              MIN(CONVERT_TZ(CREATED_AT, '+00:00', '+05:30')) AS ic_dt
                       FROM sleeper_final_ic_edit GROUP BY call_no) ie
              ON ie.call_no""" + COLL + " = r.call_number" + COLL + """

            LEFT JOIN sleeper_inspection_call sc ON sc.call_no""" + COLL + " = r.call_number" + COLL + """

            LEFT JOIN (SELECT CONVERT(TRIM(x.sleeper_type) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS st, MIN(x.sleeper_category) AS cat
                       FROM (SELECT sleeper_type, sleeper_category FROM production_bench_group
                             UNION
                             SELECT sleeper_type, sleeper_category FROM production_longline_gang) x
                       GROUP BY st) cm
              ON cm.st = CONVERT(TRIM(r.sleeper_type) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            WHERE COALESCE(ie.ic_dt, ibs.ibs_dt) < :toNext
            GROUP BY d, plant_key, po_no, product_type, drawing_no, ic_no
            """;

    /**
     * Rail Pad production: IE verification (accepted pieces = rejected pieces excluded), split over the verified
     * products in proportion to quantity produced.
     */
    private static final String RAILPAD_PRODUCTION = """
            SELECT x.d, 'Production' AS entry, x.plant_key, x.po_no, x.product_type, x.drawing_no, x.shift,
                   ROUND(SUM(x.q)) AS produced, 0 AS accepted, NULL AS ic_no
            FROM (SELECT v.casting_date AS d,
                         TRIM(LEADING ':' FROM v.production_unit) AS plant_key,
                         rd.po_no AS po_no,
                         COALESCE(NULLIF(TRIM(i.product_type), ''), '-') AS product_type,
                         CONVERT(""" + DRAWING.replace("$col", "i.drawing_no") + """
                         USING utf8mb4) COLLATE utf8mb4_unicode_ci AS drawing_no,
                         CONVERT(NULLIF(TRIM(v.shift), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS shift,
                         COALESCE(v.total_accepted_pieces * i.quantity_produced
                                  / NULLIF(SUM(i.quantity_produced) OVER (PARTITION BY v.id), 0),
                                  v.total_accepted_pieces, 0) AS q
                  FROM rail_ie_production_verification v
                  LEFT JOIN rail_ie_production_info i ON i.verification_id = v.id
                  LEFT JOIN rail_production_declaration rd ON rd.id = v.request_id
                  WHERE v.casting_date <= :to) x
            GROUP BY x.d, x.plant_key, x.po_no, x.product_type, x.drawing_no, x.shift
            """;

    /**
     * Rail Pad acceptance = Final IC issued: call sent to IBS (any workflow row SEND_CALL_TO_IBS); dated by first Final IC
     * generation (IST), else the send-to-IBS date. Always in Nos: a Sets call (no_of_sets > 0) stores the call's accepted
     * sets on each lot, so accepted Nos = sets x (call total_qty / no_of_sets); a Nos call = sum of its lots.
     */
    private static final String RAILPAD_ACCEPTANCE = """
            SELECT DATE(COALESCE(ie.ic_dt, ibs.ibs_dt)) AS d, 'Acceptance' AS entry,
                   l.plant_key, rc.po_no AS po_no,
                   COALESCE(NULLIF(TRIM(l.rtype), ''), '-') AS product_type,
                   CONVERT(""" + DRAWING.replace("$col", "rc.drawing_no") + """
                         USING utf8mb4) COLLATE utf8mb4_unicode_ci AS drawing_no, NULL AS shift,
                   0 AS produced,
                   CASE WHEN COALESCE(rc.no_of_sets, 0) > 0 AND COALESCE(rc.total_qty, 0) > 0
                        THEN ROUND(l.acc_max * rc.total_qty / rc.no_of_sets)
                        ELSE l.acc_sum END AS accepted,
                   COALESCE(ie.ic_number, l.call_no) AS ic_no
            FROM (SELECT call_no, MAX(TRIM(LEADING ':' FROM plant_id)) AS plant_key, MAX(railpad_type) AS rtype,
                         SUM(COALESCE(accepted_qty, 0)) AS acc_sum, MAX(COALESCE(accepted_qty, 0)) AS acc_max
                  FROM rail_final_inspection_lot_results GROUP BY call_no) l
            JOIN (SELECT request_id, MIN(CONVERT_TZ(created_date, '+00:00', '+05:30')) AS ibs_dt
                  FROM rail_workflow_transaction
                  WHERE UPPER(COALESCE(status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(action, '')) = 'SEND_CALL_TO_IBS'
                  GROUP BY request_id) ibs
              ON ibs.request_id""" + COLL + " = l.call_no" + COLL + """

            LEFT JOIN (SELECT REGEXP_SUBSTR(ic_number, 'RPF-[0-9]+') AS call_no, MAX(ic_number) AS ic_number,
                              MIN(CONVERT_TZ(created_at, '+00:00', '+05:30')) AS ic_dt
                       FROM railpad_final_ic_edit GROUP BY call_no) ie
              ON ie.call_no""" + COLL + " = l.call_no" + COLL + """

            LEFT JOIN rail_inspection_call rc ON rc.call_no""" + COLL + " = l.call_no" + COLL + """

            WHERE COALESCE(ie.ic_dt, ibs.ibs_dt) < :toNext
            """;

    /** ERC production: shearing manufactured - rejected per lot date (IE tempering entry), cancelled calls excluded. */
    private static final String ERC_PRODUCTION = """
            SELECT COALESCE(p.date_of_inspection, DATE(CONVERT_TZ(p.created_at, '+00:00', '+05:30'))) AS d, 'Production' AS entry,
                   ic.place_of_inspection AS plant_key, ic.po_no AS po_no,
                   COALESCE(NULLIF(TRIM(ic.erc_type), ''), '-') AS product_type, NULL AS drawing_no,
                   CONVERT(NULLIF(TRIM(p.shift), '') USING utf8mb4) COLLATE utf8mb4_unicode_ci AS shift,
                   SUM(GREATEST(0, COALESCE(p.shearing_manufactured, 0) - COALESCE(p.total_rejected, 0))) AS produced, 0 AS accepted, NULL AS ic_no
            FROM process_line_final_result p
            JOIN inspection_calls ic ON ic.ic_number = p.inspection_call_no
            WHERE COALESCE(p.date_of_inspection, DATE(CONVERT_TZ(p.created_at, '+00:00', '+05:30'))) <= :to
              AND UPPER(COALESCE(ic.status, '')) NOT LIKE '%CANCEL%'
            GROUP BY d, ic.place_of_inspection, ic.po_no, product_type, shift
            """;

    /**
     * ERC acceptance = Final IC issued: only calls sent to IBS (latest workflow status SEND_CALL_TO_IBS);
     * qty = final inspection result (final_cumulative_results.qty_now_passed, same as Download IC & Annexures), always Nos;
     * dated by IC issue = first Final IC generation (IST), else the send-to-IBS date.
     */
    private static final String ERC_ACCEPTANCE = """
            SELECT DATE(COALESCE(ied.ic_dt, CONVERT_TZ(wf.CREATEDDATE, '+00:00', '+05:30'))) AS d, 'Acceptance' AS entry,
                   ic.place_of_inspection AS plant_key, ic.po_no AS po_no,
                   COALESCE(NULLIF(TRIM(ic.erc_type), ''), '-') AS product_type, NULL AS drawing_no, NULL AS shift,
                   0 AS produced,
                   SUM(CASE WHEN LOWER(COALESCE(pi.uom, 'nos')) IN ('mt', 'mts', 'mts.', 'metric ton')
                                 AND COALESCE(f.qty_now_passed, 0) <= 500
                            -- MT PO item with qty stored in MT: convert to Nos with the accepted clip weight
                            THEN ROUND(COALESCE(f.qty_now_passed, 0) * 1000 /
                                 CASE WHEN UPPER(COALESCE(ic.erc_type, '')) LIKE '%III%' THEN 0.91
                                      WHEN UPPER(COALESCE(ic.erc_type, '')) LIKE '%J%' THEN 0.915
                                      ELSE 1.088 END)
                            ELSE COALESCE(f.qty_now_passed, 0) END) AS accepted,
                   COALESCE(MAX(icd.cert_no), ic.ic_number) AS ic_no
            FROM inspection_calls ic
            JOIN final_cumulative_results f ON f.inspection_call_no = ic.ic_number
            LEFT JOIN po_header ph ON ph.po_no""" + COLL + " = ic.po_no" + COLL + """

            LEFT JOIN po_item pi ON pi.po_header_id = ph.id
                 AND pi.item_sr_no""" + COLL + " = SUBSTRING_INDEX(ic.po_serial_no, '/', -1)" + COLL + """

            JOIN workflow_transition wf ON wf.WORKFLOWTRANSITIONID = (
                SELECT MAX(w2.WORKFLOWTRANSITIONID) FROM workflow_transition w2 WHERE w2.REQUESTID = ic.ic_number)
            LEFT JOIN (SELECT call_no, MAX(certificate_no) AS cert_no FROM inspection_complete_details GROUP BY call_no) icd
                   ON icd.call_no = ic.ic_number
            LEFT JOIN (SELECT REGEXP_SUBSTR(IC_NUMBER, 'EF-[0-9]+') AS call_no,
                              MIN(CONVERT_TZ(CREATED_AT, '+00:00', '+05:30')) AS ic_dt
                       FROM final_ic_edit WHERE deleted_by IS NULL GROUP BY call_no) ied
                   ON ied.call_no""" + COLL + " = ic.ic_number" + COLL + """

            WHERE ic.ic_number LIKE 'EF-%'
              AND wf.STATUS = 'SEND_CALL_TO_IBS'
              AND DATE(COALESCE(ied.ic_dt, CONVERT_TZ(wf.CREATEDDATE, '+00:00', '+05:30'))) <= :to
            GROUP BY d, ic.place_of_inspection, ic.po_no, product_type, ic.ic_number
            """;

    private static final String WRAP = """
            SELECT q.d, q.entry, q.plant_key, q.po_no, q.product_type, q.drawing_no, q.shift, q.produced, q.accepted, q.ic_no,
                   ph.rly_short_name AS rly
            FROM (:inner) q
            LEFT JOIN po_header ph ON ph.po_no""" + COLL + " = SUBSTRING_INDEX(q.po_no, '/', 1)" + COLL + """

            """;

    /** Production + acceptance rows of one product up to the To date. */
    public List<Row> load(String product, LocalDate to) {
        String[] parts = switch (product) {
            case SLEEPER -> new String[] { SLEEPER_PRODUCTION, SLEEPER_ACCEPTANCE };
            case RAILPAD -> new String[] { RAILPAD_PRODUCTION, RAILPAD_ACCEPTANCE };
            case ERC -> new String[] { ERC_PRODUCTION, ERC_ACCEPTANCE };
            default -> throw new IllegalArgumentException("Unknown product " + product);
        };
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("to", Date.valueOf(to))
                .addValue("toNext", Date.valueOf(to.plusDays(1)));
        // production and acceptance run in parallel (same rows as the former UNION ALL), each timed in the log
        CompletableFuture<List<Row>> production = CompletableFuture.supplyAsync(() -> part(product, "production", parts[0], p));
        CompletableFuture<List<Row>> acceptance = CompletableFuture.supplyAsync(() -> part(product, "acceptance", parts[1], p));
        List<Row> rows = new ArrayList<>(production.join());
        rows.addAll(acceptance.join());
        return rows;
    }

    private List<Row> part(String product, String name, String sql, MapSqlParameterSource p) {
        long t0 = System.currentTimeMillis();
        // plain replace, not String.format: the inner SQL contains LIKE '%...%'
        List<Row> rows = jdbc.query(WRAP.replace("(:inner)", "(" + sql + ")"), p, (rs, i) -> new Row(
                rs.getDate("d") == null ? null : rs.getDate("d").toLocalDate(),
                rs.getString("entry"),
                rs.getString("plant_key"),
                rs.getString("po_no"),
                rs.getString("product_type"),
                rs.getString("drawing_no"),
                rs.getString("shift"),
                rs.getLong("produced"),
                rs.getLong("accepted"),
                rs.getString("ic_no"),
                rs.getString("rly")));
        log.info("Production status {} {}: {} rows in {} ms", product, name, rows.size(), System.currentTimeMillis() - t0);
        return rows;
    }

    /** Plant key -> display name for a product. */
    public Map<String, String> plantNames(String product) {
        String sql = switch (product) {
            case SLEEPER -> "SELECT TRIM(LEADING ':' FROM plant_id) AS k, MAX(plant_name) AS n FROM vendor_plant GROUP BY k";
            case RAILPAD -> "SELECT TRIM(LEADING ':' FROM plant_id) AS k, MAX(plant_name) AS n FROM rail_vendor_plant GROUP BY k";
            case ERC -> "SELECT poi_code AS k, MAX(CONCAT_WS(' - ', NULLIF(TRIM(company_name), ''), NULLIF(TRIM(unit_name), ''))) AS n "
                    + "FROM pincode_poi_mapping GROUP BY poi_code";
            default -> throw new IllegalArgumentException("Unknown product " + product);
        };
        Map<String, String> names = new HashMap<>();
        jdbc.query(sql, rs -> {
            names.put(rs.getString("k"), rs.getString("n"));
        });
        return names;
    }
}
