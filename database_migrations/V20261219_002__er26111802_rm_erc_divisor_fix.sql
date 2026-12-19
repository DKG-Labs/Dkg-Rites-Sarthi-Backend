-- ER-26111802 (RM, PO 06260091103231, Type of ERC MK-V): RM inspection saved divisor 0.91 (MK-III) instead of 1.14.
-- Cause: RM screen started with the MK-III factor before PO data loaded; the inspection was paused with it and
-- resume kept the stale 0.91. Accepted ERC per heat = FLOOR(weight_accepted_mt * 1000 / 1.14).
-- Checked on prod 19-12-2026 (read only): only this call has an MK-V summary with divisor < 1.1;
-- rm_inspection_details.offered_qty_erc (101571) already used 1.14 and is not changed.
-- Run on prod (and UAT only if the call exists there). Single transaction.

-- 1. Preview: current vs corrected values
SELECT id, heat_no, weight_accepted_mt, accepted_qty_mt AS current_erc,
       FLOOR(weight_accepted_mt * 1000 / 1.14) AS corrected_erc, no_of_erc_finished
FROM rm_heat_final_result
WHERE inspection_call_no = 'ER-26111802'
ORDER BY heat_no;

SELECT id, product_model, divisor, number_of_erc
FROM rm_inspection_summary
WHERE inspection_call_no = 'ER-26111802';

START TRANSACTION;

-- 2. Per-heat accepted ERC with the MK-V factor
UPDATE rm_heat_final_result
SET accepted_qty_mt = FLOOR(weight_accepted_mt * 1000 / 1.14)
WHERE inspection_call_no = 'ER-26111802';

-- 3. Call total of ERCs (sum of the corrected heats = 101569) on each heat row and the summary
UPDATE rm_heat_final_result r
JOIN (SELECT SUM(FLOOR(weight_accepted_mt * 1000 / 1.14)) AS total
      FROM rm_heat_final_result WHERE inspection_call_no = 'ER-26111802') t
SET r.no_of_erc_finished = t.total
WHERE r.inspection_call_no = 'ER-26111802';

UPDATE rm_inspection_summary s
JOIN (SELECT SUM(FLOOR(weight_accepted_mt * 1000 / 1.14)) AS total
      FROM rm_heat_final_result WHERE inspection_call_no = 'ER-26111802') t
SET s.divisor = 1.1400,
    s.number_of_erc = t.total
WHERE s.inspection_call_no = 'ER-26111802';

-- 4. Check before committing: expect 7141 / 20705 / 37894 / 2321 / 33508, total 101569, divisor 1.1400
SELECT heat_no, accepted_qty_mt, no_of_erc_finished FROM rm_heat_final_result
WHERE inspection_call_no = 'ER-26111802' ORDER BY heat_no;
SELECT divisor, number_of_erc FROM rm_inspection_summary WHERE inspection_call_no = 'ER-26111802';

COMMIT;
-- If the check in step 4 is not as expected, run ROLLBACK instead of COMMIT.
