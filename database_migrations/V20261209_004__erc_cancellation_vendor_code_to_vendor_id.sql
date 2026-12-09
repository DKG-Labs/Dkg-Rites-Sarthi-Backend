-- ERC call cancellations: vendor_code was saved as the company name (e.g. 'KALIMATA VYAPAAR PVT LTD-KOLKATA')
-- instead of the vendor id. New cancellations now save the call's vendor id without ':' (e.g. '3763').
-- This backfills old rows from inspection_calls.vendor_id. Run once; safe to re-run.
-- The tables use different collations (0900_ai_ci / unicode_ci), so every comparison is forced to utf8mb4_unicode_ci.

-- 1. Preview: rows that will change
SELECT 'cancel' AS src, cd.call_number, cd.vendor_code AS old_code, REPLACE(TRIM(ic.vendor_id), ':', '') AS new_code
FROM call_cancellation_details cd
JOIN inspection_calls ic ON ic.ic_number COLLATE utf8mb4_unicode_ci = cd.call_number COLLATE utf8mb4_unicode_ci
WHERE ic.vendor_id IS NOT NULL AND TRIM(ic.vendor_id) <> ''
  AND cd.vendor_code COLLATE utf8mb4_unicode_ci <> REPLACE(TRIM(ic.vendor_id), ':', '') COLLATE utf8mb4_unicode_ci
UNION ALL
SELECT 'liability', l.call_number, l.vendor_code, REPLACE(TRIM(ic.vendor_id), ':', '')
FROM vendor_financial_liabilities l
JOIN inspection_calls ic ON ic.ic_number COLLATE utf8mb4_unicode_ci = l.call_number COLLATE utf8mb4_unicode_ci
WHERE ic.vendor_id IS NOT NULL AND TRIM(ic.vendor_id) <> ''
  AND l.vendor_code COLLATE utf8mb4_unicode_ci <> REPLACE(TRIM(ic.vendor_id), ':', '') COLLATE utf8mb4_unicode_ci;

-- 2. Backup
CREATE TABLE IF NOT EXISTS bkp_20261209_call_cancellation_details AS SELECT * FROM call_cancellation_details;
CREATE TABLE IF NOT EXISTS bkp_20261209_vendor_financial_liabilities AS SELECT * FROM vendor_financial_liabilities;

-- 3. Update (Workbench safe-update mode blocks these because COLLATE prevents index use; off for this session only)
SET SQL_SAFE_UPDATES = 0;

UPDATE call_cancellation_details cd
JOIN inspection_calls ic ON ic.ic_number COLLATE utf8mb4_unicode_ci = cd.call_number COLLATE utf8mb4_unicode_ci
SET cd.vendor_code = REPLACE(TRIM(ic.vendor_id), ':', '')
WHERE ic.vendor_id IS NOT NULL AND TRIM(ic.vendor_id) <> ''
  AND cd.vendor_code COLLATE utf8mb4_unicode_ci <> REPLACE(TRIM(ic.vendor_id), ':', '') COLLATE utf8mb4_unicode_ci;

UPDATE vendor_financial_liabilities l
JOIN inspection_calls ic ON ic.ic_number COLLATE utf8mb4_unicode_ci = l.call_number COLLATE utf8mb4_unicode_ci
SET l.vendor_code = REPLACE(TRIM(ic.vendor_id), ':', '')
WHERE ic.vendor_id IS NOT NULL AND TRIM(ic.vendor_id) <> ''
  AND l.vendor_code COLLATE utf8mb4_unicode_ci <> REPLACE(TRIM(ic.vendor_id), ':', '') COLLATE utf8mb4_unicode_ci;

SET SQL_SAFE_UPDATES = 1;

-- 4. Check: should return 0 rows
SELECT cd.call_number, cd.vendor_code, ic.vendor_id
FROM call_cancellation_details cd
JOIN inspection_calls ic ON ic.ic_number COLLATE utf8mb4_unicode_ci = cd.call_number COLLATE utf8mb4_unicode_ci
WHERE ic.vendor_id IS NOT NULL AND TRIM(ic.vendor_id) <> ''
  AND cd.vendor_code COLLATE utf8mb4_unicode_ci <> REPLACE(TRIM(ic.vendor_id), ':', '') COLLATE utf8mb4_unicode_ci;
