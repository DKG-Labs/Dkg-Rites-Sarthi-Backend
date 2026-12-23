-- Follow-up to V20261223_001: 404 old Sleeper rows were stored with only the call no (SF-...), so region stayed ''.
-- Take the region from the Sleeper certificate number (e.g. C/SF-09090001/AKK2 -> C).
-- Run in MySQL Workbench as is (WHERE uses the key column id, so safe update mode allows it).

UPDATE ic_book_set_usage u
JOIN (SELECT CALL_NO, MAX(CERTIFICATE_NO) AS cert
        FROM sleeper_inspection_complete_details
       WHERE CERTIFICATE_NO LIKE '_/%'
       GROUP BY CALL_NO) s ON s.CALL_NO = u.ic_key
   SET u.region = UPPER(SUBSTRING_INDEX(s.cert, '/', 1))
 WHERE u.id > 0
   AND u.region = ''
   AND u.product_stage = 'SLEEPER_FINAL';

-- Check: only the 16 old Rail Pad rows (Aug-2026, RPP-/RPF-) should remain blank
SELECT product_stage, region, COUNT(*) AS rows_now
  FROM ic_book_set_usage
 GROUP BY product_stage, region
 ORDER BY product_stage, region;
