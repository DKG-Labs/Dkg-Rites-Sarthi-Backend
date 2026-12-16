-- Patil Rail Sholaka (POI42) has vendor_username ':74265' but the Sleeper plant is ':34035',
-- so IE Mapping cannot find its company POI. Point POI42 at ':34035'.

-- 1) Check first: is ':74265' used by any Sleeper plant? If yes, do NOT run step 2 (tell dev).
SELECT * FROM vendor_plant WHERE vendor_code IN (':74265', ':34035');

-- 2) Fix
UPDATE sleeper_pincode_poi_mapping
SET vendor_username = ':34035'
WHERE id = 43 AND poi_code = 'POI42' AND vendor_username = ':74265';

-- 3) Verify (expect 1 row)
SELECT id, vendor_username, poi_code, vendor_code
FROM sleeper_pincode_poi_mapping WHERE vendor_username = ':34035';
