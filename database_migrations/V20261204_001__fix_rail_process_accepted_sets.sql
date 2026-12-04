-- Rail Pad process calls: set rail_process_inspection_result.accepted_sets to the actual accepted sets
-- (sheet "Actual Accepted Qty to be"). Matched by rail_inspection_call.call_no -> id = inspection_call_id.
-- Run manually: 1) load list, 2) preview, 3) update, 4) verify.

-- 1) LIST
DROP TEMPORARY TABLE IF EXISTS tmp_rpp_accepted;
CREATE TEMPORARY TABLE tmp_rpp_accepted (call_no VARCHAR(30) COLLATE utf8mb4_unicode_ci PRIMARY KEY, accepted_sets INT NOT NULL) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
INSERT INTO tmp_rpp_accepted (call_no, accepted_sets) VALUES
('RPP-082626001', 68), ('RPP-082626002', 200), ('RPP-081426002', 95), ('RPP-081426003', 83),
('RPP-100526010', 88), ('RPP-100526011', 84), ('RPP-081926008', 219), ('RPP-081926009', 131),
('RPP-082226003', 140), ('RPP-080426006', 5), ('RPP-080426007', 12), ('RPP-080426008', 25),
('RPP-080426009', 15), ('RPP-080426010', 10), ('RPP-080426011', 20), ('RPP-080426012', 8),
('RPP-080426013', 5), ('RPP-080426014', 20), ('RPP-080426015', 15), ('RPP-082826001', 29),
('RPP-082826002', 5), ('RPP-082826004', 5), ('RPP-082826005', 7), ('RPP-082826006', 54),
('RPP-082826007', 21), ('RPP-082826008', 2), ('RPP-082826010', 6), ('RPP-082826011', 5),
('RPP-081626001', 35), ('RPP-081626002', 35), ('RPP-081126001', 11), ('RPP-081126002', 7),
('RPP-080726012', 34), ('RPP-090126001', 1), ('RPP-090326002', 10), ('RPP-081626003', 5),
('RPP-081026001', 15), ('RPP-081626005', 50), ('RPP-081626006', 30), ('RPP-083126003', 130),
('RPP-090426001', 65), ('RPP-092426001', 70), ('RPP-090326003', 373), ('RPP-090226001', 35);
-- 44 calls

-- 2) PREVIEW – one row per result row; result_rows must be 1 for every call (else stop and tell)
SELECT t.call_no, ic.id AS inspection_call_id, r.id AS result_id,
       r.accepted_sets AS current_sets, t.accepted_sets AS new_sets,
       COUNT(*) OVER (PARTITION BY t.call_no) AS result_rows
FROM tmp_rpp_accepted t
LEFT JOIN rail_inspection_call ic ON ic.call_no COLLATE utf8mb4_unicode_ci = t.call_no
LEFT JOIN rail_process_inspection_result r ON r.inspection_call_id = ic.id
ORDER BY t.call_no;
-- calls with no call / no result row (should be empty)
SELECT t.call_no FROM tmp_rpp_accepted t
LEFT JOIN rail_inspection_call ic ON ic.call_no COLLATE utf8mb4_unicode_ci = t.call_no
LEFT JOIN rail_process_inspection_result r ON r.inspection_call_id = ic.id
WHERE r.id IS NULL;

-- 3) UPDATE (only rows that differ)
START TRANSACTION;

UPDATE rail_process_inspection_result r
JOIN rail_inspection_call ic ON ic.id = r.inspection_call_id
JOIN tmp_rpp_accepted t ON t.call_no = ic.call_no COLLATE utf8mb4_unicode_ci
SET r.accepted_sets = t.accepted_sets
WHERE COALESCE(r.accepted_sets, -1) <> t.accepted_sets;

-- check affected rows = rows in the preview where current_sets <> new_sets, then:
COMMIT;

-- 4) VERIFY – should return 0 rows
SELECT t.call_no, r.accepted_sets, t.accepted_sets AS expected
FROM tmp_rpp_accepted t
JOIN rail_inspection_call ic ON ic.call_no COLLATE utf8mb4_unicode_ci = t.call_no
JOIN rail_process_inspection_result r ON r.inspection_call_id = ic.id
WHERE r.accepted_sets <> t.accepted_sets;

DROP TEMPORARY TABLE IF EXISTS tmp_rpp_accepted;
