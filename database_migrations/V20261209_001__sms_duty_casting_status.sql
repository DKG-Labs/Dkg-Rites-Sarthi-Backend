-- V20261209_001 : SMS duty – casting status saved at End Duty
-- SMS Home → End Duty has a "No Casting" checkbox: ticked = NO, not ticked = YES. Older duties stay NULL.
-- Run on UAT, then prod, BEFORE deploying the backend (the entity maps this column).

-- 1. Check (expect no row)
SHOW COLUMNS FROM sms_duty LIKE 'casting_status';

-- 2. Add
ALTER TABLE sms_duty ADD COLUMN casting_status VARCHAR(3) NULL AFTER shift_remarks;

-- 3. Verify
SELECT duty_id, date, shift, sms, end_time, casting_status FROM sms_duty ORDER BY start_time DESC LIMIT 10;

-- Rollback (only if needed)
-- ALTER TABLE sms_duty DROP COLUMN casting_status;
