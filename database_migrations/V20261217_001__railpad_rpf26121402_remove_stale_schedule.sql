-- V20261217_001 : RPF-26121402 — schedule/initiate workflow rows were deleted (call is back at VERIFY / Rail Main IE),
-- but its row in rail_inspection_schedule was left, so the vendor still sees "Pending - Call Scheduled (16/12/26)".
-- Remove the stale schedule row so the status follows the workflow again. Run on prod; check step 1 first.

-- 1. Check (expect 1 row for RPF-26121402; latest workflow row should be VERIFY)
SELECT * FROM rail_inspection_schedule WHERE call_no = 'RPF-26121402';
SELECT workflow_transition_id, action, status, current_role, created_date
FROM rail_workflow_transaction WHERE request_id = 'RPF-26121402' ORDER BY workflow_transition_id;

-- 2. Remove the stale schedule
DELETE FROM rail_inspection_schedule WHERE call_no = 'RPF-26121402';

-- 3. Verify (expect 0 rows)
SELECT COUNT(*) FROM rail_inspection_schedule WHERE call_no = 'RPF-26121402';
