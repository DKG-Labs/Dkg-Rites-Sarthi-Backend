-- V20261207_006 : indexes for /api/reports/inspectionDetails (RB inspection summary, ~21 s for ERC)
-- Step 1: check what already exists. Step 2: create ONLY the missing ones (MySQL has no CREATE INDEX IF NOT EXISTS).
-- Index creation on large tables can take a while; run off-peak. Run on UAT first, time the API, then prod.

-- 1. Existing indexes
SHOW INDEX FROM workflow_transition;
SHOW INDEX FROM inspection_calls;
SHOW INDEX FROM process_line_final_result;
SHOW INDEX FROM final_cumulative_results;
SHOW INDEX FROM rm_heat_final_result;
SHOW INDEX FROM process_ic_edit;
SHOW INDEX FROM final_ic_edit;
SHOW INDEX FROM rm_ic_edit;
SHOW INDEX FROM inspection_complete_details;

-- 2. NOT NEEDED – checked on UAT 2026-12-07: every index below already exists (several twice). Kept commented for reference.
-- CREATE INDEX idx_wt_request_latest     ON workflow_transition (REQUESTID, WORKFLOWTRANSITIONID);
-- CREATE INDEX idx_ic_ic_number          ON inspection_calls (ic_number);
-- CREATE INDEX idx_plfr_call_no          ON process_line_final_result (inspection_call_no);
-- CREATE INDEX idx_fcr_call_no           ON final_cumulative_results (inspection_call_no);
-- CREATE INDEX idx_rmhfr_call_no         ON rm_heat_final_result (inspection_call_no);
-- CREATE INDEX idx_final_ic_edit_ic      ON final_ic_edit (ic_number);
-- CREATE INDEX idx_rm_ic_edit_ic         ON rm_ic_edit (ic_number);
-- CREATE INDEX idx_icd_call_no           ON inspection_complete_details (call_no);

-- Rollback (only if needed)
-- DROP INDEX idx_wt_request_latest ON workflow_transition;  (same pattern for the others)
