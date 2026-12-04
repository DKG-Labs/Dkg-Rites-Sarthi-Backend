-- RM Inventory / IE verification performance indexes (MySQL 8).
-- Run once per environment (spring.jpa.hibernate.ddl-auto=none, so Hibernate will not create these).
-- Check first:  SHOW INDEX FROM sleeper_workflow_transaction;

-- "Latest row per request" (MAX(workflow_transition_id) GROUP BY module_id, request_id)
-- becomes an index-only scan for one module or a module list.
CREATE INDEX idx_swt_module_request_id
    ON sleeper_workflow_transaction (module_id, request_id, workflow_transition_id);
