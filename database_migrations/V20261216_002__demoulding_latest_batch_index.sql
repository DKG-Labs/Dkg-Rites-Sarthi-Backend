-- V20261216_002 : prod CPU 100% on 16-Dec — countDemouldingRejectedByBatchNos (Sleeper final inspection).
-- Covering index so "latest demoulding inspection per batch (+ plant)" is read from the index, no row reads.
-- Online build (table stays usable). Run on UAT first, then prod. No data is changed.

-- 1. Index: NOT needed — prod already has idx_di_batch_no / idx_di_batch_date on batch_no and the table is ~17.5k rows.
--    The fix is the query rewrite (one scan per call instead of one scan per row). Kept here for reference only:
-- CREATE INDEX idx_di_batch_plant_id ON demoulding_inspection (batch_no, plant_id, id) ALGORITHM=INPLACE LOCK=NONE;

-- (demoulding_defective_sleepers already has idx_dds_insp_visual_dim on inspection_id — V20261207_007)

-- ---------------------------------------------------------------------------
-- 3. Same-data check (read-only): old vs new must return identical rows.
--    Put a real plant + batch list from the processlist in both queries.
-- ---------------------------------------------------------------------------
SET @plant = '';   -- e.g. ':29984' or '' for all plants

-- OLD
SELECT TRIM(di.batch_no) b, COUNT(DISTINCT d.sleeper_no) c
FROM demoulding_defective_sleepers d
JOIN demoulding_inspection di ON di.id = d.inspection_id
WHERE TRIM(di.batch_no) IN ('117','247','68','248','157')
  AND (@plant = '' OR di.plant_id = @plant OR REPLACE(di.plant_id, ':', '') = REPLACE(@plant, ':', ''))
  AND di.id = (SELECT MAX(sub.id) FROM demoulding_inspection sub
               WHERE TRIM(sub.batch_no) = TRIM(di.batch_no)
                 AND (@plant = '' OR sub.plant_id = @plant OR REPLACE(sub.plant_id, ':', '') = REPLACE(@plant, ':', '')))
  AND d.sleeper_no IS NOT NULL AND TRIM(d.sleeper_no) <> ''
  AND ((d.visual_reason IS NOT NULL AND TRIM(d.visual_reason) <> '') OR (d.dim_reason IS NOT NULL AND TRIM(d.dim_reason) <> ''))
GROUP BY TRIM(di.batch_no) ORDER BY b;

-- NEW
SELECT latest.batch_no b, COUNT(DISTINCT d.sleeper_no) c
FROM (SELECT TRIM(sub.batch_no) AS batch_no, MAX(sub.id) AS max_id
      FROM demoulding_inspection sub
      WHERE TRIM(sub.batch_no) IN ('117','247','68','248','157')
        AND (@plant = '' OR sub.plant_id = @plant OR REPLACE(sub.plant_id, ':', '') = REPLACE(@plant, ':', ''))
      GROUP BY TRIM(sub.batch_no)) latest
JOIN demoulding_defective_sleepers d ON d.inspection_id = latest.max_id
WHERE d.sleeper_no IS NOT NULL AND TRIM(d.sleeper_no) <> ''
  AND ((d.visual_reason IS NOT NULL AND TRIM(d.visual_reason) <> '') OR (d.dim_reason IS NOT NULL AND TRIM(d.dim_reason) <> ''))
GROUP BY latest.batch_no ORDER BY b;

-- Rollback (only if needed)
-- DROP INDEX idx_di_batch_plant_id ON demoulding_inspection;
