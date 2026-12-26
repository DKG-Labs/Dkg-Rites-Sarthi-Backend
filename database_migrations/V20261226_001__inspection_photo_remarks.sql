-- IE remark per inspection image (mandatory in the capture screens, max 200 characters), printed under each
-- photo in the case-letter photo PDF. ERC images live in inspection_images; Rail Pad / Sleeper images in
-- sleeper_photo_inspection_records. Idempotent. Run on UAT, then prod, before deploying the backend.

SET @db := DATABASE();

SET @sql := IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inspection_images' AND COLUMN_NAME = 'remarks') = 0,
  'ALTER TABLE inspection_images ADD COLUMN remarks VARCHAR(500) NULL',
  'SELECT ''inspection_images.remarks already exists''');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql := IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'sleeper_photo_inspection_records' AND COLUMN_NAME = 'remarks') = 0,
  'ALTER TABLE sleeper_photo_inspection_records ADD COLUMN remarks VARCHAR(500) NULL',
  'SELECT ''sleeper_photo_inspection_records.remarks already exists''');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Check: expect 2 rows
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = @db AND COLUMN_NAME = 'remarks'
   AND TABLE_NAME IN ('inspection_images', 'sleeper_photo_inspection_records');
