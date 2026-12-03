-- Monthly Report upload (Railway Dashboard → Monthly Report → Year → Month → Upload).
-- RITES Admin uploads a modified report (PDF / PPT / PPTX, max 5 MB) per product + month; file in Azure Blob,
-- metadata + full version history here. product = ERC now; SLEEPER / RAILPAD later (no schema change).
-- Run manually. Idempotent (CREATE TABLE IF NOT EXISTS).

CREATE TABLE IF NOT EXISTS monthly_report_upload (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  product       VARCHAR(20)   NOT NULL DEFAULT 'ERC'  COMMENT 'ERC | SLEEPER | RAILPAD',
  report_year   SMALLINT      NOT NULL                COMMENT 'calendar year, e.g. 2026',
  report_month  TINYINT       NOT NULL                COMMENT '1-12',
  version_no    INT           NOT NULL                COMMENT '1,2,3… per product + year + month',
  file_name     VARCHAR(255)  NOT NULL                COMMENT 'original file name',
  file_type     VARCHAR(10)   NOT NULL                COMMENT 'PDF | PPT | PPTX',
  content_type  VARCHAR(150)  NOT NULL,
  file_size     BIGINT        NOT NULL                COMMENT 'bytes, max 5 MB',
  container     VARCHAR(100)  NOT NULL,
  blob_name     VARCHAR(500)  NOT NULL,
  remarks       VARCHAR(500)  NULL,
  is_active     TINYINT(1)    NOT NULL DEFAULT 1      COMMENT '1 = version shown for the month',
  is_deleted    TINYINT(1)    NOT NULL DEFAULT 0,
  uploaded_by   VARCHAR(100)  NOT NULL                COMMENT 'user from JWT',
  uploaded_at   DATETIME      NOT NULL                COMMENT 'IST',
  deleted_by    VARCHAR(100)  NULL,
  deleted_at    DATETIME      NULL                    COMMENT 'IST',
  PRIMARY KEY (id),
  UNIQUE KEY uk_mru_version (product, report_year, report_month, version_no),
  KEY idx_mru_active (product, report_year, report_month, is_active, is_deleted),
  CONSTRAINT chk_mru_month CHECK (report_month BETWEEN 1 AND 12),
  CONSTRAINT chk_mru_type  CHECK (file_type IN ('PDF', 'PPT', 'PPTX'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
