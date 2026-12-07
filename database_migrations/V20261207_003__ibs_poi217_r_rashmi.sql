-- V20261207_003 : IBS vendor code for POI217 (R RASHMI INDUSTRIES-JAIPUR, unit RRI), ERC
-- Fixes "Call raising is blocked: IBS Vendor Code is not configured for Place of Inspection (POI217)".
-- Applied on UAT 2026-12-07 (row id 28). Run on prod only if the same POI needs it.

INSERT INTO sarthi_ibs_poi_mapping (poi_code, ibs_vendor_code, product_type, created_at, updated_at)
SELECT 'POI217', '104392', 'erc', NOW(), NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM sarthi_ibs_poi_mapping
    WHERE REPLACE(poi_code, ':', '') = 'POI217' AND product_type = 'erc'
);

-- Verify
SELECT * FROM sarthi_ibs_poi_mapping WHERE REPLACE(poi_code, ':', '') = 'POI217';

-- Rollback (only if needed)
-- DELETE FROM sarthi_ibs_poi_mapping WHERE poi_code = 'POI217' AND product_type = 'erc' AND ibs_vendor_code = '104392';
