-- V20261221_001 : Restore 4 missing production_sleeper rows (84A..84D) for batch W307
-- Vendor :31769 (:31769/Chittorgarh), IE Emp ID 105061 (Hanuman sahay sharma), casting date 2026-11-30.
-- Root cause: production_declaration id=28050 was updated on 2026-12-02 05:37:54 (before IE verification
-- at 2026-12-02 09:23:13). When bench 84 (Chamber 6, bench_group_id=814176) was edited/renamed in
-- ShiftProductionForm.jsx, filteredSleeperList dropped the new sleeperNos while keeping total_sleepers=4
-- and total_casted_sleepers=640, and ProductionDeclarationServiceImpl.update() ignored the sleepers[] list.
-- Verified read-only on prod (2026-12-21):
--   - production_declaration id=28050: total_casted_sleepers=640, 20 chambers, 160 bench groups,
--     SUM(total_sleepers)=640, actual production_sleeper rows=636 (all WB: RT-8746).
--   - Only bench_group_id=814176 (Chamber 6, Bench 84, mould_per_bench=4, total_sleepers=4) has 0 rows.
--   - Previous sleeper ids 4480921..4480924 no longer exist; inspection_test_result has 0 rows for 84% or NULL id.
--   - inspection_test_header 59145 (module 1, 2026-12-09) has 0 active rows (all reset to Pending).
--   - No sleeper_inspection_call exists yet for W307 at :31769.
--   - W307 (id=28050) is the only mismatched batch for vendor :31769.
-- Run on prod (UAT only if id=28050 / bench_group_id=814176 matches W307 there). Single transaction, idempotent.

-- 1. Preview (expect 1 bench group row with actual_rows=0, and batch total=636)
SELECT pd.id AS pd_id, pd.batch_number, pd.casting_date, pd.plant_id, pd.total_casted_sleepers,
       c.id AS chamber_id, c.chamber_no, b.id AS bg_id, b.bench_no, b.sleeper_type,
       b.mould_per_bench, b.total_sleepers, COUNT(s.id) AS actual_rows
FROM production_declaration pd
JOIN production_stress_chamber c ON c.declaration_id = pd.id
JOIN production_bench_group b ON b.chamber_id = c.id
LEFT JOIN production_sleeper s ON s.bench_group_id = b.id
WHERE pd.id = 28050 AND b.id = 814176
GROUP BY pd.id, pd.batch_number, pd.casting_date, pd.plant_id, pd.total_casted_sleepers,
         c.id, c.chamber_no, b.id, b.bench_no, b.sleeper_type, b.mould_per_bench, b.total_sleepers;

SELECT COUNT(*) AS current_batch_sleepers
FROM production_sleeper s
JOIN production_bench_group b ON b.id = s.bench_group_id
JOIN production_stress_chamber c ON c.id = b.chamber_id
WHERE c.declaration_id = 28050;

START TRANSACTION;

-- 2. Insert missing sleepers 84A, 84B, 84C, 84D for Chamber 6 / Bench 84 (guarded & idempotent)
INSERT INTO production_sleeper (bench_group_id, sleeper_no, sleeper_type)
SELECT b.id, v.sleeper_no, b.sleeper_type
FROM production_bench_group b
JOIN production_stress_chamber c ON c.id = b.chamber_id
JOIN production_declaration pd ON pd.id = c.declaration_id
JOIN (
    SELECT '84A' AS sleeper_no
    UNION ALL SELECT '84B'
    UNION ALL SELECT '84C'
    UNION ALL SELECT '84D'
) v
WHERE pd.id = 28050
  AND TRIM(pd.batch_number) = 'W307'
  AND pd.plant_id = ':31769/Chittorgarh'
  AND c.id = 121879
  AND c.chamber_no = 6
  AND b.id = 814176
  AND b.bench_no = '84'
  AND b.sleeper_type = 'WB: RT-8746'
  AND NOT EXISTS (
      SELECT 1
      FROM production_sleeper ps
      WHERE ps.bench_group_id = b.id
        AND ps.sleeper_no = v.sleeper_no
  );

-- 3. Verify before committing: expect 4 rows (84A..84D) on bg_id=814176 and 640 rows total for pd_id=28050
SELECT id, bench_group_id, sleeper_no, sleeper_type
FROM production_sleeper
WHERE bench_group_id = 814176
ORDER BY sleeper_no;

SELECT COUNT(*) AS corrected_batch_sleepers
FROM production_sleeper s
JOIN production_bench_group b ON b.id = s.bench_group_id
JOIN production_stress_chamber c ON c.id = b.chamber_id
WHERE c.declaration_id = 28050;

COMMIT;
-- If step 3 does not show 4 rows on bg_id=814176 and 640 total, run ROLLBACK instead of COMMIT.
