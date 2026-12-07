-- V20261207_008 : covering index for Production Status – Sleeper production (~11 s, 8.3 s of it here)
-- EXPLAIN ANALYZE: production_stress_chamber (125k) x production_bench_group lookup by chamber_id = 834k row reads (2.7 s),
-- then GROUP BY declaration_id, sleeper_category, sleeper_type through a temporary table (5.6 s).
-- With all needed columns in the index the join is index-only and the rows fed to the grouping are much smaller.
-- Run on UAT first, re-load Sleeper Production Status and check the log line
--   "Production status SLEEPER production: ... rows in ... ms", then prod (off-peak).

-- 1. Check existing indexes
SHOW INDEX FROM production_bench_group;

-- 2. Create (skip if an index on (chamber_id, sleeper_category, sleeper_type, total_sleepers) already exists)
CREATE INDEX idx_pbg_chamber_cat_type_qty
    ON production_bench_group (chamber_id, sleeper_category, sleeper_type, total_sleepers);

-- Rollback (only if needed)
-- DROP INDEX idx_pbg_chamber_cat_type_qty ON production_bench_group;
