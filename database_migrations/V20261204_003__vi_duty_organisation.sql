-- Visual Inspection duty: store the manufacturer (BSP / JSPL) chosen at start duty.
-- Run manually once per environment before deploying the backend. Existing duties stay NULL.
ALTER TABLE visual_inspection_duty ADD COLUMN organisation VARCHAR(20) NULL AFTER shift;
