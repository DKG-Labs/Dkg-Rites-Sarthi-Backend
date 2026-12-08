-- Indexes for the Sleeper monthly reports (Monthly Analysis of Units - Process / Final Inspection).
-- Safe to run any number of times: each index is created only if it does not exist yet.
-- Select the Sarthi database first, then run the whole file with "Execute All".

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_demoulding_insp_date ON demoulding_inspection (inspection_date)', 'SELECT 1')
          FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'demoulding_inspection' AND index_name = 'idx_demoulding_insp_date');
PREPARE q FROM @s; EXECUTE q; DEALLOCATE PREPARE q;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_demoulding_created_date ON demoulding_inspection (created_date)', 'SELECT 1')
          FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'demoulding_inspection' AND index_name = 'idx_demoulding_created_date');
PREPARE q FROM @s; EXECUTE q; DEALLOCATE PREPARE q;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_demoulding_def_insp ON demoulding_defective_sleepers (inspection_id)', 'SELECT 1')
          FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'demoulding_defective_sleepers' AND index_name = 'idx_demoulding_def_insp');
PREPARE q FROM @s; EXECUTE q; DEALLOCATE PREPARE q;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_pd_batch_number ON production_declaration (batch_number)', 'SELECT 1')
          FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'production_declaration' AND index_name = 'idx_pd_batch_number');
PREPARE q FROM @s; EXECUTE q; DEALLOCATE PREPARE q;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_psc_declaration ON production_stress_chamber (declaration_id)', 'SELECT 1')
          FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'production_stress_chamber' AND index_name = 'idx_psc_declaration');
PREPARE q FROM @s; EXECUTE q; DEALLOCATE PREPARE q;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_pbg_chamber ON production_bench_group (chamber_id)', 'SELECT 1')
          FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'production_bench_group' AND index_name = 'idx_pbg_chamber');
PREPARE q FROM @s; EXECUTE q; DEALLOCATE PREPARE q;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_pllg_declaration ON production_longline_gang (declaration_id)', 'SELECT 1')
          FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'production_longline_gang' AND index_name = 'idx_pllg_declaration');
PREPARE q FROM @s; EXECUTE q; DEALLOCATE PREPARE q;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_pd_created_date ON production_declaration (created_date)', 'SELECT 1')
          FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'production_declaration' AND index_name = 'idx_pd_created_date');
PREPARE q FROM @s; EXECUTE q; DEALLOCATE PREPARE q;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_ith_created_batch ON inspection_test_header (created_date, batch_id)', 'SELECT 1')
          FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'inspection_test_header' AND index_name = 'idx_ith_created_batch');
PREPARE q FROM @s; EXECUTE q; DEALLOCATE PREPARE q;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_itr_header_result ON inspection_test_result (test_header_id, result, active)', 'SELECT 1')
          FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'inspection_test_result' AND index_name = 'idx_itr_header_result');
PREPARE q FROM @s; EXECUTE q; DEALLOCATE PREPARE q;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_swt_wf_request ON sleeper_workflow_transaction (workflow_id, request_id, workflow_transition_id)', 'SELECT 1')
          FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'sleeper_workflow_transaction' AND index_name = 'idx_swt_wf_request');
PREPARE q FROM @s; EXECUTE q; DEALLOCATE PREPARE q;

SET @s = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX idx_pd_casting_date ON production_declaration (casting_date)', 'SELECT 1')
          FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'production_declaration' AND index_name = 'idx_pd_casting_date');
PREPARE q FROM @s; EXECUTE q; DEALLOCATE PREPARE q;
