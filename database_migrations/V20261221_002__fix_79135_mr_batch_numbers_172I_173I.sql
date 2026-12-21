-- V20261221_002 : Fix stale MR batch numbers for vendor :79135 (:79135/New Jalpaiguri), IE Emp No. 105021
-- Root cause (verified read-only on prod 2026-12-21):
--   - Vendor originally created production_declaration 27249 (2026-11-26, sleeper 99C) as '172/II'
--     and 27484 (2026-11-27, sleeper 09B) as '173/'.
--   - IE Sanmoy Dey (userid=615, emp=105021) declared & tested MR on 2026-12-12, copying those stale
--     batch numbers into moment_of_resistance (20288, 20289) and moment_of_resistance_test (20164, 20165).
--   - On 2026-12-19, vendor corrected production_declaration 27249 -> '172/I' and 27484 -> '173/I'.
--     water_cube_sample_declaration (28607, 28614) and water_cube_strength_test (27503, 27504)
--     were created on 2026-12-19 and already carry '172/I' and '173/I'.
--   - The older 172/II (pd 24214, 2026-11-04, 177A, MR 14152/14048) and 173/II (pd 24217, 2026-11-04,
--     126B, MR 14470/14365) are real batches (SF-26112108 sent to IBS) and are NOT modified.
--   - Updating batch_number on 20164 also fixes its displayed Date of Casting in MR Historical Records
--     from 04/11/2026 (wrong fallback match to pd 24214) back to 26/11/2026 (pd 27249).
-- Run on prod (UAT only if these IDs match there). Single transaction, guarded & idempotent.

-- 1. Preview (expect 4 rows in each table; only 20288/20289 and 20164/20165 will be updated)
SELECT id, batch_number, sleeper_no, production_declaration_id, plant_id, created_date
FROM moment_of_resistance
WHERE id IN (14152, 14470, 20288, 20289)
ORDER BY id;

SELECT id, batch_number, casting_date, date_of_testing, sleeper_no, moment_of_resistance_id, plant_id
FROM moment_of_resistance_test
WHERE id IN (14048, 14365, 20164, 20165)
ORDER BY id;

START TRANSACTION;

-- 2. Update moment_of_resistance (expect 1 row each)
UPDATE moment_of_resistance
SET batch_number = '172/I',
    updated_date = NOW()
WHERE id = 20288
  AND production_declaration_id = 27249
  AND plant_id = ':79135/New Jalpaiguri'
  AND sleeper_no = '99C'
  AND batch_number = '172/II';

UPDATE moment_of_resistance
SET batch_number = '173/I',
    updated_date = NOW()
WHERE id = 20289
  AND production_declaration_id = 27484
  AND plant_id = ':79135/New Jalpaiguri'
  AND sleeper_no = '09B'
  AND batch_number = '173/';

-- 3. Update moment_of_resistance_test (expect 1 row each)
UPDATE moment_of_resistance_test
SET batch_number = '172/I',
    updated_date = NOW()
WHERE id = 20164
  AND moment_of_resistance_id = 20288
  AND plant_id = ':79135/New Jalpaiguri'
  AND sleeper_no = '99C'
  AND casting_date = '26/11/2026'
  AND batch_number = '172/II';

UPDATE moment_of_resistance_test
SET batch_number = '173/I',
    updated_date = NOW()
WHERE id = 20165
  AND moment_of_resistance_id = 20289
  AND plant_id = ':79135/New Jalpaiguri'
  AND sleeper_no = '09B'
  AND casting_date = '27/11/2026'
  AND batch_number = '173/';

-- 4. Verify before committing:
--    moment_of_resistance: 14152='172/II', 14470='173/II', 20288='172/I', 20289='173/I'
--    moment_of_resistance_test: 14048='172/II', 14365='173/II', 20164='172/I', 20165='173/I'
SELECT id, batch_number, sleeper_no, production_declaration_id, plant_id
FROM moment_of_resistance
WHERE id IN (14152, 14470, 20288, 20289)
ORDER BY id;

SELECT id, batch_number, casting_date, date_of_testing, sleeper_no, moment_of_resistance_id, plant_id
FROM moment_of_resistance_test
WHERE id IN (14048, 14365, 20164, 20165)
ORDER BY id;

COMMIT;
-- If step 4 is not as expected, run ROLLBACK instead of COMMIT.

-- Rollback (only if needed)
-- UPDATE moment_of_resistance SET batch_number = '172/II' WHERE id = 20288 AND production_declaration_id = 27249;
-- UPDATE moment_of_resistance SET batch_number = '173/'   WHERE id = 20289 AND production_declaration_id = 27484;
-- UPDATE moment_of_resistance_test SET batch_number = '172/II' WHERE id = 20164 AND moment_of_resistance_id = 20288;
-- UPDATE moment_of_resistance_test SET batch_number = '173/'   WHERE id = 20165 AND moment_of_resistance_id = 20289;
