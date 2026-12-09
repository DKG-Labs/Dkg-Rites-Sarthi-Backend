-- QCT: every declared sample belongs to a manufacturing plant (BSP / JSPL), chosen when the QCT tab is opened.
-- Test results (fatigue, residual, FCGR, fracture toughness, centre line) link to the sample by qct_id, so they inherit it.
-- Existing rows stay NULL (plant unknown) and are not shown once a plant is chosen; set them with an UPDATE if the plant is known.
ALTER TABLE qct_master ADD COLUMN organisation VARCHAR(20) NULL;
CREATE INDEX idx_qct_master_organisation ON qct_master (organisation);

-- IE (user_master.userid) who declared the sample; shown as IE in the QCT Record report.
-- QCT samples all sit under one shared duty, so the duty cannot tell who filled them. Existing rows stay NULL.
ALTER TABLE qct_master ADD COLUMN created_by VARCHAR(50) NULL;
