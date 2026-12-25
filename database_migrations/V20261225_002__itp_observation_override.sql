-- IE-edited ITP observations, separate tables per product:
--   ERC      → erc_itp_observation_override / erc_itp_observation_history  (stage ER = raw material, EF = final)
--   Rail Pad → rail_itp_observation_override / rail_itp_observation_history (RPF final calls)
-- History keeps every edit and reset. Idempotent. Run on UAT, then prod, before deploying the backend.

CREATE TABLE IF NOT EXISTS erc_itp_observation_override (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  call_no      VARCHAR(50)  NOT NULL,
  stage        VARCHAR(10)  NOT NULL COMMENT 'ER = raw material, EF = final (saved separately)',
  row_key      VARCHAR(60)  NOT NULL COMMENT 'ITP row, e.g. partA.chemical, partB.hardness, rmIcStatement',
  observation  TEXT         NULL,
  updated_by   VARCHAR(100) NULL,
  updated_at   DATETIME     NULL,
  UNIQUE KEY uk_erc_itp_obs_call_stage_row (call_no, stage, row_key),
  KEY idx_erc_itp_obs_call (call_no)
);

CREATE TABLE IF NOT EXISTS erc_itp_observation_history (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  call_no     VARCHAR(50)  NOT NULL,
  stage       VARCHAR(10)  NOT NULL,
  row_key     VARCHAR(60)  NOT NULL,
  action      VARCHAR(10)  NOT NULL COMMENT 'EDIT or RESET',
  old_text    TEXT         NULL,
  new_text    TEXT         NULL,
  changed_by  VARCHAR(100) NULL,
  changed_at  DATETIME     NOT NULL,
  KEY idx_erc_itp_obs_hist_call (call_no, stage)
);

CREATE TABLE IF NOT EXISTS rail_itp_observation_override (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  call_no      VARCHAR(50)  NOT NULL COMMENT 'RPF call number',
  row_key      VARCHAR(60)  NOT NULL COMMENT 'ITP row S.No., e.g. (a), d.5, f.2',
  observation  TEXT         NULL,
  updated_by   VARCHAR(100) NULL,
  updated_at   DATETIME     NULL,
  UNIQUE KEY uk_rail_itp_obs_call_row (call_no, row_key),
  KEY idx_rail_itp_obs_call (call_no)
);

CREATE TABLE IF NOT EXISTS rail_itp_observation_history (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  call_no     VARCHAR(50)  NOT NULL,
  row_key     VARCHAR(60)  NOT NULL,
  action      VARCHAR(10)  NOT NULL COMMENT 'EDIT or RESET',
  old_text    TEXT         NULL,
  new_text    TEXT         NULL,
  changed_by  VARCHAR(100) NULL,
  changed_at  DATETIME     NOT NULL,
  KEY idx_rail_itp_obs_hist_call (call_no)
);

-- Check
SELECT TABLE_NAME FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = DATABASE()
   AND TABLE_NAME IN ('erc_itp_observation_override', 'erc_itp_observation_history',
                      'rail_itp_observation_override', 'rail_itp_observation_history');
