-- EP-26120318 was raised with the railway-prefixed PO no "13-63265039205226" (before the vendor fix went live),
-- so it does not join po_header: PO / vendor / place of inspection come back empty in the pending list and
-- no Process IE sees the call. Set it to the plain PO no, as V20261203_002 did for the older calls.
-- Run manually.

-- 1) PREVIEW (expect 1 row, plain_po_exists = 1)
SELECT ic.id, ic.ic_number, ic.po_no, ic.po_serial_no,
       (SELECT COUNT(*) FROM po_header ph WHERE ph.po_no = '63265039205226') AS plain_po_exists
FROM inspection_calls ic
WHERE ic.ic_number = 'EP-26120318';

-- 2) FIX
START TRANSACTION;
UPDATE inspection_calls
SET po_no = '63265039205226'
WHERE ic_number = 'EP-26120318'
  AND po_no = '13-63265039205226';
-- expect 1 row affected, then:
COMMIT;

-- 3) VERIFY (expect po_no = 63265039205226 and po_header_found = 1)
SELECT ic.ic_number, ic.po_no,
       (SELECT COUNT(*) FROM po_header ph WHERE ph.po_no = ic.po_no) AS po_header_found
FROM inspection_calls ic
WHERE ic.ic_number = 'EP-26120318';

-- 4) Any other call still carrying a railway prefix that does not match po_header (expect 0 rows)
SELECT ic.ic_number, ic.po_no, ic.created_at
FROM inspection_calls ic
WHERE ic.po_no REGEXP '^[0-9]{2}-'
  AND NOT EXISTS (SELECT 1 FROM po_header ph WHERE ph.po_no = ic.po_no);
