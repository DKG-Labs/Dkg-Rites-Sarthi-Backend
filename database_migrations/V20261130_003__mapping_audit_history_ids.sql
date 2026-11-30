-- Mapping audit: keep old / new partner ids and the source screen, so a user's history
-- (e.g. CM of user 123 changed from 845 to 867) can be listed by id, whichever screen made the change.
-- Run after V20261130_002__mapping_audit.sql (already applied), BEFORE deploying the backend.

ALTER TABLE mapping_audit
    ADD COLUMN prev_id VARCHAR(100) NULL COMMENT 'id of the old partner (e.g. old CM user id)' AFTER action,
    ADD COLUMN new_id  VARCHAR(100) NULL COMMENT 'id of the new partner (e.g. new CM user id)' AFTER prev_id,
    ADD COLUMN source  VARCHAR(30)  NOT NULL DEFAULT 'MAPPING_MGMT' COMMENT 'MAPPING_MGMT | ADMIN_MAPPING | USER_FORM' AFTER remarks,
    ADD KEY idx_mapping_audit_b_cat (entity_b, category, changed_at);

-- Check: the 3 new columns are listed
SHOW COLUMNS FROM mapping_audit WHERE Field IN ('prev_id', 'new_id', 'source');
