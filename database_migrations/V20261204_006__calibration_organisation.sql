-- Calibration: manufacturing plant (BSP / JSPL) on the duty and on every calibration record; list is filtered by plant.
-- Run manually once per environment before deploying the backend. (Prod had no calibration rows on 04/12/2026.)
ALTER TABLE calibration_duty ADD COLUMN organisation VARCHAR(20) NULL AFTER shift;
ALTER TABLE calibration_detail ADD COLUMN organisation VARCHAR(20) NULL;
CREATE INDEX idx_calibration_detail_org_serial ON calibration_detail (organisation, serial_number);
