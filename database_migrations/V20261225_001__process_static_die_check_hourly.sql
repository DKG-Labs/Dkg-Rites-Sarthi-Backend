-- ERC process: forging die condition recorded hour-wise in the Static Periodic Check (OK / NOT OK / NO PRODUCTION),
-- shown in row 6 "Checking of Die (100%)" of the Process Inspection Register.
-- Idempotent: adds each column only when missing. Run on UAT, then prod, before deploying the backend.

SET @db := DATABASE();

SET @sql := IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'process_static_periodic_check' AND COLUMN_NAME = 'die_check_hourly') = 0,
  'ALTER TABLE process_static_periodic_check ADD COLUMN die_check_hourly VARCHAR(200) NULL AFTER forging_die_check',
  'SELECT ''die_check_hourly already exists''');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql := IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'process_static_periodic_check' AND COLUMN_NAME = 'die_check_remarks') = 0,
  'ALTER TABLE process_static_periodic_check ADD COLUMN die_check_remarks VARCHAR(500) NULL AFTER die_check_hourly',
  'SELECT ''die_check_remarks already exists''');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Check
SELECT COLUMN_NAME, COLUMN_TYPE FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'process_static_periodic_check'
   AND COLUMN_NAME IN ('die_check_hourly', 'die_check_remarks');
