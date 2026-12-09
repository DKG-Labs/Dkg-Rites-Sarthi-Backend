-- V20261209_002 : SMS 3 heats saved as 'Complete' with all-zero bloom weights -> back to 'Bloom Cutting'
-- Rule from 09/12/2026: Stage 5 (Bloom Details) is complete only when the bloom weight is > 0
-- (total cast weight > 0, or prime + CO + rejected weight > 0). All zeros = bloom details still pending.
-- On prod (checked 09/12/2026): 133386, 133394, 133396, 134555, 134558, 134562, 134622, 134626, 134636, 135260.
-- Run on prod (and UAT if the same data exists). Diverted heats are not touched.

-- 1. Check (expect the heats above)
SELECT heat_number, heat_stage, weight_of_prime_blooms, weight_of_co_blooms, weight_of_rejected_blooms, total_cast_wt
FROM heat_detail_sms3
WHERE heat_stage = 'Complete'
  AND COALESCE(total_cast_wt, 0) <= 0
  AND COALESCE(weight_of_prime_blooms, 0) + COALESCE(weight_of_co_blooms, 0) + COALESCE(weight_of_rejected_blooms, 0) <= 0;

-- 2. Update (the 10 heats from step 1; Workbench safe update mode is switched off for this session only)
SET SQL_SAFE_UPDATES = 0;
START TRANSACTION;

UPDATE heat_detail_sms3
SET heat_stage = 'Bloom Cutting'
WHERE heat_number IN ('133386', '133394', '133396', '134555', '134558', '134562', '134622', '134626', '134636', '135260')
  AND heat_stage = 'Complete'
  AND COALESCE(total_cast_wt, 0) <= 0
  AND COALESCE(weight_of_prime_blooms, 0) + COALESCE(weight_of_co_blooms, 0) + COALESCE(weight_of_rejected_blooms, 0) <= 0;
-- expect: 10 rows affected; if not, ROLLBACK;

COMMIT;
SET SQL_SAFE_UPDATES = 1;

-- 3. Verify (expect no row)
SELECT heat_number FROM heat_detail_sms3
WHERE heat_stage = 'Complete'
  AND COALESCE(total_cast_wt, 0) <= 0
  AND COALESCE(weight_of_prime_blooms, 0) + COALESCE(weight_of_co_blooms, 0) + COALESCE(weight_of_rejected_blooms, 0) <= 0;
