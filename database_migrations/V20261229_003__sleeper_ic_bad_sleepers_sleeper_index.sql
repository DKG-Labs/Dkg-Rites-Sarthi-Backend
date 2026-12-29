-- Sleeper: index for looking up IC bad sleepers by sleeper id.
-- The "issued IC sleepers" lock query (ProductionDeclarationRepository.findIssuedIcSleepersByDeclarationIds) joins
-- sleeper_ic_bad_sleepers on sleeper_id; the existing (batch_id, sleeper_id) index cannot serve that, so every call
-- scanned the whole table (prod DB CPU 100% on 29-Dec-2026). sleeper_ic_good_sleepers already has idx_good_sleeper.
-- Online index build (no table lock). Safe to run more than once.

SET @idx_exists := (
    SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'sleeper_ic_bad_sleepers' AND index_name = 'idx_bad_sleeper'
);
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE sleeper_ic_bad_sleepers ADD INDEX idx_bad_sleeper (sleeper_id), ALGORITHM = INPLACE, LOCK = NONE',
    'SELECT ''idx_bad_sleeper already exists''');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Check: expect idx_bad_sleeper (sleeper_id)
SELECT index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'sleeper_ic_bad_sleepers'
GROUP BY index_name;
