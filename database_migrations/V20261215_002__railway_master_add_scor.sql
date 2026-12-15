-- =====================================================================
-- V20261215_002 : Add South Coast Railway (SCoR), IMMS railway code 18
-- railway_master feeds the Railway dropdown of "Fetch PO / IBS Case No" in the ERC, Sleeper and
-- Rail Pad vendor apps (GET /vendor-plant/Rlylist). Safe to re-run.
-- =====================================================================

-- A. Preview: existing codes (check the format, e.g. '18' vs '018') and that 18 is not taken
SELECT rly_code, rly_short_name FROM railway_master ORDER BY CAST(rly_code AS UNSIGNED);

-- B. Insert (skipped if code 18 or SCoR already exists)
INSERT INTO railway_master (rly_code, rly_short_name, created_at, updated_at)
SELECT '18', 'SCoR', NOW(), NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM railway_master WHERE TRIM(rly_code) IN ('18', '018') OR UPPER(TRIM(rly_short_name)) = 'SCOR');

-- C. Check
SELECT rly_code, rly_short_name FROM railway_master WHERE TRIM(rly_code) IN ('18', '018') OR UPPER(TRIM(rly_short_name)) = 'SCOR';
