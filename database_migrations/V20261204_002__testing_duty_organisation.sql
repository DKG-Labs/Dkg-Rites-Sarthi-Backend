-- Testing duty: store the manufacturer (BSP / JSPL) chosen at start duty, like ndt_duty / rolling duty.
-- Run manually once per environment. Existing duties stay NULL.
ALTER TABLE testing_duty ADD COLUMN organisation VARCHAR(20) NULL AFTER shift;
