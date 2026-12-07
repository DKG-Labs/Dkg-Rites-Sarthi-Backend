-- V20261207_004 : map IE 104392 to POI217 (R RASHMI INDUSTRIES-JAIPUR, unit RRI) for ERC (UAT testing)
-- Without an IE mapping, ERC calls on POI217 stay at Call Desk and are never auto-assigned.

-- 1. Check the IE exists (expect 1 row) and note EMPLOYMENT_TYPE (REGULAR = calls >= 50 lakh still assigned)
SELECT userid, employee_code, full_name, EMPLOYMENT_TYPE, role_name
FROM user_master WHERE employee_code = '104392';

-- 2. Check the value format used by existing rows (match product / ie_type below if different)
SELECT DISTINCT product, ie_type FROM ie_pincode_poi_mapping;

-- 3. Map (pin code from the POI master; skipped if already mapped)
INSERT INTO ie_pincode_poi_mapping (employee_code, product, pin_code, poi_code, ie_type)
SELECT '104392', 'ERC', p.pin_code, p.poi_code, 'PRIMARY'
FROM pincode_poi_mapping p
WHERE REPLACE(p.poi_code, ':', '') = 'POI217'
  AND NOT EXISTS (SELECT 1 FROM ie_pincode_poi_mapping m
                  WHERE REPLACE(m.poi_code, ':', '') = 'POI217' AND m.employee_code = '104392')
LIMIT 1;

-- 4. Verify
SELECT m.poi_code, m.pin_code, m.product, m.ie_type, u.full_name, u.EMPLOYMENT_TYPE
FROM ie_pincode_poi_mapping m
LEFT JOIN user_master u ON u.employee_code = m.employee_code
WHERE REPLACE(m.poi_code, ':', '') = 'POI217';

-- Rollback (only if needed)
-- DELETE FROM ie_pincode_poi_mapping WHERE REPLACE(poi_code, ':', '') = 'POI217' AND employee_code = '104392';
