-- V20261216_003 : ERC Process IC — "संदर्भ / Reference" row editable by IE.
-- Stores the edited text; NULL = use the auto-generated reference as before. Run on UAT, then prod, BEFORE deploying the backend.

ALTER TABLE PROCESS_IC_SAVE_CHANGES ADD COLUMN REFERENCE_TEXT VARCHAR(2000) NULL;
ALTER TABLE PROCESS_IC_EDIT         ADD COLUMN REFERENCE_TEXT VARCHAR(2000) NULL;

-- Rollback (only if needed)
-- ALTER TABLE PROCESS_IC_SAVE_CHANGES DROP COLUMN REFERENCE_TEXT;
-- ALTER TABLE PROCESS_IC_EDIT         DROP COLUMN REFERENCE_TEXT;
