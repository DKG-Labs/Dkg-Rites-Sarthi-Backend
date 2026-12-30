-- Sleeper: stress bench master (StressBenchMaster entity, StressBenchMasterController).
-- The table was only in src/main/resources/sleeperdb.sql, so prod never got it:
--   "Table 'sarthidb.stress_bench_master' doesn't exist" on GET of the stress bench master list.
-- Same columns as the entity. Safe to run more than once. Run on UAT if missing, then prod.

CREATE TABLE IF NOT EXISTS stress_bench_master (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    bench_no         INT          NULL,
    bench_from       INT          NULL,
    bench_to         INT          NULL,
    no_of_benches    INT          NULL,
    sleeper_category VARCHAR(50)  NULL,
    moulds_per_bench INT          NULL,
    entry_type       VARCHAR(20)  NULL COMMENT 'RANGE or SINGLE',
    created_by       BIGINT       NULL,
    created_date     TIMESTAMP    NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by       BIGINT       NULL,
    updated_date     TIMESTAMP    NULL ON UPDATE CURRENT_TIMESTAMP
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Check
SELECT COUNT(*) AS stress_bench_master_exists
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'stress_bench_master';
