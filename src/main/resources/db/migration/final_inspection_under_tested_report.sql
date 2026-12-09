-- READ-ONLY report: batches whose final-inspection module is saved as 'Completed' but whose actual
-- tested sleepers are below the rule (Visual 100%, Critical 10%, Non-Critical 1% of the batch).
-- Turnout batches need 20% / 5%: check those rows by hand (sleeper_category shown).
--
-- Light version: only batches cast from @from_date, batch size from the declared bench / gang totals
-- (no scan of production_sleeper), and test results read only for those batches.
-- Change @from_date to look further back (e.g. '2026-04-01' for the whole FY).

SET @from_date = '2026-09-01';

WITH b AS (                                   -- completed modules of batches cast from @from_date
    SELECT DISTINCT h.batch_id, h.module_id
    FROM inspection_test_header h
    JOIN production_declaration pd ON pd.id = h.batch_id
    WHERE h.module_id IN (1, 2, 3)
      AND UPPER(h.status) = 'COMPLETED'
      AND pd.casting_date >= @from_date
),
ids AS (SELECT DISTINCT batch_id FROM b),
tot AS (                                      -- declared sleepers and category per batch
    SELECT x.pd_id, SUM(x.n) AS sleepers, MIN(x.cat) AS sleeper_category
    FROM (
        SELECT ch.declaration_id AS pd_id, COALESCE(bg.total_sleepers, 0) AS n, bg.sleeper_category AS cat
        FROM production_bench_group bg
        JOIN production_stress_chamber ch ON ch.id = bg.chamber_id
        WHERE ch.declaration_id IN (SELECT batch_id FROM ids)
        UNION ALL
        SELECT g.declaration_id, COALESCE(g.total_sleepers, 0), g.sleeper_category
        FROM production_longline_gang g
        WHERE g.declaration_id IN (SELECT batch_id FROM ids)
    ) x
    GROUP BY x.pd_id
),
t AS (                                        -- distinct active tested sleepers per batch + module
    SELECT h.batch_id, COALESCE(r.module_id, h.module_id) AS module_id,
           COUNT(DISTINCT COALESCE(CAST(r.sleeper_id AS CHAR), NULLIF(TRIM(r.sleeper_no), ''))) AS tested
    FROM inspection_test_header h
    JOIN inspection_test_result r ON r.test_header_id = h.id
    WHERE h.batch_id IN (SELECT batch_id FROM ids)
      AND r.active = 1
      AND UPPER(TRIM(COALESCE(r.result, ''))) NOT IN ('PENDING', '')
    GROUP BY h.batch_id, COALESCE(r.module_id, h.module_id)
)
SELECT pd.id AS batch_id, TRIM(pd.batch_number) AS batch_no, pd.plant_id, pd.casting_date,
       b.module_id, tot.sleeper_category, tot.sleepers,
       COALESCE(t.tested, 0) AS tested,
       ROUND(COALESCE(t.tested, 0) * 100.0 / tot.sleepers, 2) AS tested_pct
FROM b
JOIN production_declaration pd ON pd.id = b.batch_id
JOIN tot ON tot.pd_id = b.batch_id AND tot.sleepers > 0
LEFT JOIN t ON t.batch_id = b.batch_id AND t.module_id = b.module_id
WHERE COALESCE(t.tested, 0) * 100.0 / tot.sleepers
      < CASE b.module_id WHEN 1 THEN 100 WHEN 2 THEN 10 ELSE 1 END
ORDER BY pd.plant_id, pd.casting_date, pd.batch_number, b.module_id;
