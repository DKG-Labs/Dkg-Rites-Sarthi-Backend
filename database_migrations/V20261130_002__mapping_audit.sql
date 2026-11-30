-- Mapping Management: audit trail of every mapping change made from Admin -> Mapping.
-- Existing mapping tables are NOT changed. A removed mapping row is deleted as before, but its
-- previous value is kept here, so history is never lost.
-- Run on UAT, then prod, BEFORE deploying the backend that contains com.sarthi.mapping.

CREATE TABLE IF NOT EXISTS mapping_audit (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    category     VARCHAR(20)  NOT NULL COMMENT 'emprio | plantrio | cmie | main | proc',
    product      VARCHAR(20)  NULL     COMMENT 'ERC | SLEEPER | RAILPAD (plant mappings only)',
    entity_a     VARCHAR(100) NOT NULL COMMENT 'RIO / CM user id / plant key',
    entity_b     VARCHAR(100) NOT NULL COMMENT 'user id / plant key',
    action       VARCHAR(20)  NOT NULL COMMENT 'CREATE | REPLACE | DEACTIVATE',
    prev_value   VARCHAR(255) NULL,
    new_value    VARCHAR(255) NULL,
    remarks      VARCHAR(500) NULL,
    changed_by   VARCHAR(50)  NOT NULL,
    changed_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_mapping_audit_cat (category, changed_at),
    KEY idx_mapping_audit_a (entity_a),
    KEY idx_mapping_audit_b (entity_b)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Check
SELECT COUNT(*) AS mapping_audit_rows FROM mapping_audit;
