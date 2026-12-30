-- Sleeper final inspection: index for "test results of these batches".
-- InspectionTestResultRepository.findTestedSleepersNative / countTestedSleepersByBatchIds filter
-- inspection_test_header by batch_id (h.batch_id IN :batchIds). The only header index with batch_id is
-- (created_date, batch_id), which cannot serve that filter, so every call read the whole header and result tables
-- (~90,000 rows, 40 s average on prod, 30-Dec-2026). An index only changes how rows are found, never which rows.
-- inspection_test_result already has an index on test_header_id (foreign key).
-- Online index build (no table lock). Safe to run more than once.

SET @idx_exists := (
    SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'inspection_test_header' AND index_name = 'idx_ith_batch_module'
);
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE inspection_test_header ADD INDEX idx_ith_batch_module (batch_id, module_id), ALGORITHM = INPLACE, LOCK = NONE',
    'SELECT ''idx_ith_batch_module already exists''');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Check: expect idx_ith_batch_module (batch_id,module_id)
SELECT index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'inspection_test_header'
GROUP BY index_name;
