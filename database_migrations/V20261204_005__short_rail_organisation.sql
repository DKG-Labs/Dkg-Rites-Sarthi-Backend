-- Short Rail Inspection: manufacturer (BSP / JSPL) on the duty and on each inspection record.
-- Run manually once per environment before deploying the backend. Existing rows stay NULL.
ALTER TABLE short_rail_duty ADD COLUMN organisation VARCHAR(20) NULL AFTER shift;
ALTER TABLE short_rail_master ADD COLUMN organisation VARCHAR(20) NULL;
