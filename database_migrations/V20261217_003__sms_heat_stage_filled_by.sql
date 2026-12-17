-- SMS Heat Details: who (user_master.user_id of the duty's IE) first filled each stage.
-- Another IE can see these stages but only fill stages that are still empty.
-- Stage 1 Converter, 2 Degassing, 3 Casting, 4 Chemical Analysis, 5 Bloom Details.
-- Existing heats stay NULL (owner unknown): they keep the old rule (locked if another IE worked the heat).

ALTER TABLE heat_detail_sms2
    ADD COLUMN stage1_filled_by INT NULL,
    ADD COLUMN stage2_filled_by INT NULL,
    ADD COLUMN stage3_filled_by INT NULL,
    ADD COLUMN stage4_filled_by INT NULL,
    ADD COLUMN stage5_filled_by INT NULL;

ALTER TABLE heat_detail_sms3
    ADD COLUMN stage1_filled_by INT NULL,
    ADD COLUMN stage2_filled_by INT NULL,
    ADD COLUMN stage3_filled_by INT NULL,
    ADD COLUMN stage4_filled_by INT NULL,
    ADD COLUMN stage5_filled_by INT NULL;
