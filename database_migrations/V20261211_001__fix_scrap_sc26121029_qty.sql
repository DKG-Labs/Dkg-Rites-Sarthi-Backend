-- ERC disposal SC-26121029 (PURAN METAL INDUSTRIES, POI40, 10.12.2026 shift B, Jitendra Kumar):
-- 41 Nos disposed by mistake. Disposed qty 82 -> 41. Audit row kept, same as an edit from the screen.
-- Run A, check it shows 82, then B, then C.

-- A. Preview
SELECT id, poi_code, scrapping_date, shift, no_of_pieces_scrapped, pending_qty_at_submit, status
FROM ie_scrap_entry
WHERE scrap_verification_id = 'SC-26121029';

-- B. Fix (only if the qty is still 82)
INSERT INTO ie_scrap_entry_audit (scrap_entry_id, action, field_changed, old_value, new_value, reason, action_by, action_at)
SELECT id, 'EDIT', 'no_of_pieces_scrapped', '82', '41',
       'Correction on IE request: 41 Nos extra disposed by mistake on 10.12.2026 shift B', 'ADMIN_SQL', NOW()
FROM ie_scrap_entry
WHERE scrap_verification_id = 'SC-26121029' AND no_of_pieces_scrapped = 82;

UPDATE ie_scrap_entry
SET no_of_pieces_scrapped = 41
WHERE scrap_verification_id = 'SC-26121029' AND no_of_pieces_scrapped = 82;

-- C. Check: qty 41, one new audit row
SELECT e.scrap_verification_id, e.no_of_pieces_scrapped, a.old_value, a.new_value, a.action_at
FROM ie_scrap_entry e
LEFT JOIN ie_scrap_entry_audit a ON a.scrap_entry_id = e.id AND a.field_changed = 'no_of_pieces_scrapped'
WHERE e.scrap_verification_id = 'SC-26121029';
