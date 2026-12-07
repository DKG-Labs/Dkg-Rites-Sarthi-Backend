-- Call value IE assignment: a call with value (incl. GST) >= Rs 50,00,000 whose mapped IE is not REGULAR
-- is not auto-assigned; it stays at Call Desk (Pending calls) with the reason below.
-- Adds park_reason + call_value to the workflow transition rows of ERC, Sleeper and Rail Pad.
-- Plan: docs/Call_Value_IE_Assignment_Plan.md
-- Run once per database (UAT, prod). Nullable columns: existing rows and code are unaffected.

ALTER TABLE workflow_transition
    ADD COLUMN park_reason VARCHAR(500)  NULL COMMENT 'Why the call was parked at Call Desk instead of auto-assigned',
    ADD COLUMN call_value  DECIMAL(15,2) NULL COMMENT 'Call value incl. GST (Rs) at registration';

ALTER TABLE sleeper_workflow_transaction
    ADD COLUMN park_reason VARCHAR(500)  NULL COMMENT 'Why the call was parked at Call Desk instead of auto-assigned',
    ADD COLUMN call_value  DECIMAL(15,2) NULL COMMENT 'Call value incl. GST (Rs) at registration';

ALTER TABLE rail_workflow_transaction
    ADD COLUMN park_reason VARCHAR(500)  NULL COMMENT 'Why the call was parked at Call Desk instead of auto-assigned',
    ADD COLUMN call_value  DECIMAL(15,2) NULL COMMENT 'Call value incl. GST (Rs) at registration';

-- Verify
SELECT table_name, column_name, column_type
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND table_name IN ('workflow_transition', 'sleeper_workflow_transaction', 'rail_workflow_transaction')
  AND column_name IN ('park_reason', 'call_value')
ORDER BY table_name, column_name;

-- Rollback (only if needed)
-- ALTER TABLE workflow_transition          DROP COLUMN park_reason, DROP COLUMN call_value;
-- ALTER TABLE sleeper_workflow_transaction DROP COLUMN park_reason, DROP COLUMN call_value;
-- ALTER TABLE rail_workflow_transaction    DROP COLUMN park_reason, DROP COLUMN call_value;
