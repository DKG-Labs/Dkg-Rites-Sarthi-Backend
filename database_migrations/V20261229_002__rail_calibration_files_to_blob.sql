-- Rail Pad calibration files move to Azure Blob (container sarthi-calibration-docs, folder railpad/); the tables keep the blob name.
-- Only needed if an earlier copy of V20261229_001 (with LONGTEXT file columns) was already run; otherwise it changes nothing.
-- The tables are new, so no file data exists to migrate. Safe to run more than once.

DROP PROCEDURE IF EXISTS rail_calibration_files_to_blob;
DELIMITER //
CREATE PROCEDURE rail_calibration_files_to_blob()
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
               AND table_name = 'rail_calibration_register' AND column_name = 'certificate_file') THEN
        ALTER TABLE rail_calibration_register
            DROP COLUMN certificate_file,
            ADD COLUMN certificate_file_path VARCHAR(500) NULL
                COMMENT 'Blob name of the combined certificates (PDF / ZIP) in container sarthi-calibration-docs, folder railpad/' AFTER vendor_code;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
               AND table_name = 'rail_calibration_item' AND column_name = 'item_certificate_file') THEN
        ALTER TABLE rail_calibration_item
            DROP COLUMN item_certificate_file,
            ADD COLUMN item_certificate_file_path VARCHAR(500) NULL
                COMMENT 'Blob name of the optional item PDF in container sarthi-calibration-docs, folder railpad/' AFTER notification_days,
            ADD COLUMN item_certificate_file_name VARCHAR(255) NULL AFTER item_certificate_file_path;
    END IF;
END //
DELIMITER ;
CALL rail_calibration_files_to_blob();
DROP PROCEDURE rail_calibration_files_to_blob;

-- Check: expect certificate_file_path, item_certificate_file_path, item_certificate_file_name
SELECT table_name, column_name FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND table_name IN ('rail_calibration_register', 'rail_calibration_item')
  AND column_name LIKE '%certificate_file%';
