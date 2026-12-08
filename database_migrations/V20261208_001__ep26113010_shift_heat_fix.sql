-- V20261208_001 : EP-26113010 – move the inspected shifts of lot VF6/7 to heat J853597/J853601
-- The call has lot VF6/7 twice: heat J853601 (4,259) and heat J853597/J853601 (23,236).
-- All 6 shifts (30-11 to 02-12, 19,294 manufactured) were saved under J853601 / offered 4,259.
-- Confirmed by user 2026-12-08: these shifts belong to heat J853597/J853601 (offered 23,236).
-- Rows: 13893, 13894, 13897, 13899, 13902, 13907. Run on prod (check first), one transaction.

-- 1. Check (expect 6 rows, heat J853601, offered 4259)
SELECT id, date_of_inspection, shift, lot_number, heat_number, offered_qty, shearing_manufactured, total_rejected
FROM process_line_final_result
WHERE inspection_call_no = 'EP-26113010'
  AND id IN (13893, 13894, 13897, 13899, 13902, 13907)
ORDER BY id;

-- 2. Update
START TRANSACTION;

UPDATE process_line_final_result
SET heat_number = 'J853597/J853601',
    offered_qty = 23236,
    updated_at  = NOW()
WHERE inspection_call_no = 'EP-26113010'
  AND lot_number = 'VF6/7'
  AND heat_number = 'J853601'
  AND id IN (13893, 13894, 13897, 13899, 13902, 13907);
-- expect: 6 rows affected; if not, ROLLBACK;

COMMIT;

-- 3. Verify (6 rows, heat J853597/J853601, offered 23236; total manufactured 19294)
SELECT heat_number, offered_qty, COUNT(*) AS shifts, SUM(shearing_manufactured) AS manufactured,
       SUM(GREATEST(0, shearing_manufactured - total_rejected)) AS accepted
FROM process_line_final_result
WHERE inspection_call_no = 'EP-26113010'
GROUP BY heat_number, offered_qty;

-- Rollback (only if needed)
-- UPDATE process_line_final_result SET heat_number = 'J853601', offered_qty = 4259
-- WHERE inspection_call_no = 'EP-26113010' AND id IN (13893, 13894, 13897, 13899, 13902, 13907);
