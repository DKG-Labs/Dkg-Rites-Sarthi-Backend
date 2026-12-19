-- Rail Pad: lots saved without a lot number (lot_no NULL or blank) leave the IE Final Inspection
-- screen stuck / blank (e.g. RPF-26120607, RPF-26120608, RPF-26120805).
-- Fill them as LOT-1, LOT-2 ... by their order within the call (same rule the backend now applies on save).
-- MySQL 8 (window functions). Run on UAT first, then prod.

-- 1. Preview: lots that will be changed
SELECT c.call_no, l.id AS lot_id, l.lot_no, l.lot_size,
       CONCAT('LOT-', ROW_NUMBER() OVER (PARTITION BY l.call_id ORDER BY l.id)) AS new_lot_no
FROM rail_inspection_lot l
JOIN rail_inspection_call c ON c.id = l.call_id
WHERE l.call_id IN (SELECT DISTINCT call_id FROM rail_inspection_lot WHERE lot_no IS NULL OR TRIM(lot_no) = '')
ORDER BY c.call_no, l.id;

-- 2. Fill only the blank ones (position counted among all lots of the call)
UPDATE rail_inspection_lot l
JOIN (
    SELECT id, CONCAT('LOT-', ROW_NUMBER() OVER (PARTITION BY call_id ORDER BY id)) AS new_lot_no
    FROM rail_inspection_lot
) x ON x.id = l.id
SET l.lot_no = x.new_lot_no
WHERE l.lot_no IS NULL OR TRIM(l.lot_no) = '';

-- 3. Check: should return 0
SELECT COUNT(*) AS still_blank FROM rail_inspection_lot WHERE lot_no IS NULL OR TRIM(lot_no) = '';
