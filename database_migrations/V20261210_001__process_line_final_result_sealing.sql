-- ERC Process inspection: sealing captured by the IE (like Raw Material / Final) and printed on the Process IC.
--   sealing_type      : NA / IE_PLIERS / RITES_HOLOGRAM
--   pliers_impression : IE number impression through pliers, e.g. R↑D 120
--   hologram_details  : JSON [{"type":"range","from":"..","to":".."},{"type":"single","value":".."}]
-- Run once on UAT, then prod, BEFORE deploying the backend that uses these columns.

SET @db := DATABASE();

SET @sql := IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = @db AND table_name = 'process_line_final_result' AND column_name = 'sealing_type') = 0,
               'ALTER TABLE process_line_final_result ADD COLUMN sealing_type VARCHAR(30) NULL', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @sql := IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = @db AND table_name = 'process_line_final_result' AND column_name = 'pliers_impression') = 0,
               'ALTER TABLE process_line_final_result ADD COLUMN pliers_impression VARCHAR(100) NULL', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @sql := IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = @db AND table_name = 'process_line_final_result' AND column_name = 'hologram_details') = 0,
               'ALTER TABLE process_line_final_result ADD COLUMN hologram_details TEXT NULL', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- Check: should list the 3 columns
SELECT column_name, column_type FROM information_schema.columns
WHERE table_schema = @db AND table_name = 'process_line_final_result'
  AND column_name IN ('sealing_type', 'pliers_impression', 'hologram_details');
