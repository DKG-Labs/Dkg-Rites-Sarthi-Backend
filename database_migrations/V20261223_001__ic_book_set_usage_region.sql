-- Book No + Set No: unique per region instead of across the whole system.
-- Region = first part of the IC number ("C/SF-26122115/SNMT" -> C, "W/ER-26121907/KPSH" -> W).
-- The same pair may now be used once in C and once in W; inside one region it stays one IC only (any IE).
-- Run BEFORE deploying the backend that reads ic_book_set_usage.region.

ALTER TABLE ic_book_set_usage
  ADD COLUMN region VARCHAR(10) NOT NULL DEFAULT '' AFTER id;

-- Fill region for existing rows from the stored IC number (only "R/CALL/USER" style numbers have a region)
UPDATE ic_book_set_usage
   SET region = UPPER(TRIM(SUBSTRING_INDEX(ic_number, '/', 1)))
 WHERE id > 0   -- key column, so MySQL Workbench safe update mode allows it
   AND ic_number IS NOT NULL
   AND (LENGTH(ic_number) - LENGTH(REPLACE(ic_number, '/', ''))) >= 2;

-- Unique key: region + book + set
ALTER TABLE ic_book_set_usage
  DROP INDEX uk_ic_book_set,
  ADD UNIQUE KEY uk_ic_book_set_region (region, book_no, set_no);

-- Check: rows per region
SELECT region, COUNT(*) AS rows_now FROM ic_book_set_usage GROUP BY region;
