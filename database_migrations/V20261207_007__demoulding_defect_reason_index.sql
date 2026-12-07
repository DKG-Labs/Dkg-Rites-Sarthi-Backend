-- V20261207_007 : covering index for the Sleeper dashboard "process rejected" count (~3 s of the 5.4 s)
-- EXPLAIN ANALYZE showed ~25k lookups on demoulding_defective_sleepers by inspection_id reading ~1M rows only to check
-- visual_reason / dim_reason. With these columns in the index the check is answered from the index (id is included
-- automatically as the primary key), no row reads.
-- Run on UAT first, re-time /api/sleeper-dashboard/summary?refresh=true, then prod (off-peak).

-- 1. Check existing indexes (skip step 2 if an index on (inspection_id, visual_reason, dim_reason) already exists)
SHOW INDEX FROM demoulding_defective_sleepers;

-- 2. Create (name differs: an older idx_dds_inspection_reasons already exists on (inspection_id, sleeper_no))
CREATE INDEX idx_dds_insp_visual_dim
    ON demoulding_defective_sleepers (inspection_id, visual_reason, dim_reason);

-- Rollback (only if needed)
-- DROP INDEX idx_dds_insp_visual_dim ON demoulding_defective_sleepers;
