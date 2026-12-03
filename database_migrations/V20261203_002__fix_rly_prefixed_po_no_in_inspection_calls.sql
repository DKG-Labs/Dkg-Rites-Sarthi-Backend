-- Fix calls raised from the vendor PO Assigned tab since 30-11-2026 with a railway-prefixed PO no
-- (e.g. '04-26265061103460' instead of '26265061103460'). The prefix = po_header.rly_cd + '-'.
-- Such calls do not join po_header, so IE lists show PO / IBS case / product / desired date as '-'.
-- Run manually: 1) preview, 2) update, 3) verify.

-- 1) PREVIEW – rows that will change
SELECT ic.id, ic.ic_number, ic.po_no AS wrong_po_no, ph.po_no AS correct_po_no, ic.po_serial_no, ic.created_at
FROM inspection_calls ic
JOIN po_header ph
  ON ph.rly_cd IS NOT NULL AND ph.rly_cd <> ''
 AND ic.po_no = CONCAT(TRIM(ph.rly_cd), '-', ph.po_no)
WHERE NOT EXISTS (SELECT 1 FROM po_header x WHERE x.po_no = ic.po_no)   -- only PO nos that do not exist as-is
ORDER BY ic.id;

-- 2) UPDATE
START TRANSACTION;

UPDATE inspection_calls ic
JOIN po_header ph
  ON ph.rly_cd IS NOT NULL AND ph.rly_cd <> ''
 AND ic.po_no = CONCAT(TRIM(ph.rly_cd), '-', ph.po_no)
SET ic.po_no = ph.po_no,
    ic.updated_at = NOW()
WHERE NOT EXISTS (SELECT 1 FROM po_header x WHERE x.po_no = ic.po_no);

-- check the affected row count matches the preview, then:
COMMIT;

-- 3) VERIFY – should return 0 rows
SELECT ic.id, ic.ic_number, ic.po_no
FROM inspection_calls ic
WHERE ic.created_at >= '2026-11-30'
  AND NOT EXISTS (SELECT 1 FROM po_header ph WHERE ph.po_no = ic.po_no)
  AND ic.po_no <> 'DummyPo_001';
