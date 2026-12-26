-- One inspection photo per IC (ERC RM/Process/Final, Rail Pad Process/Final, Sleeper Final), shown on page 2 of the IC
-- with its remark and geo-location; E-SIGN IC is enabled only after it is saved. Idempotent.
-- Run on UAT, then prod, before deploying the backend.

CREATE TABLE IF NOT EXISTS ic_inspection_photo (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  ic_number    VARCHAR(100) NOT NULL COMMENT 'IC / certificate number',
  product      VARCHAR(20)  NOT NULL COMMENT 'ERC / RAILPAD / SLEEPER',
  call_no      VARCHAR(50)  NULL,
  image_name   VARCHAR(255) NOT NULL COMMENT 'blob name, served via /api/images/{image_name}',
  image_url    VARCHAR(1000) NULL,
  remarks      VARCHAR(500) NOT NULL,
  latitude     DOUBLE       NULL,
  longitude    DOUBLE       NULL,
  captured_at  VARCHAR(40)  NULL COMMENT 'device time the photo was taken / chosen (IST)',
  uploaded_by  VARCHAR(100) NULL,
  created_at   DATETIME     NOT NULL,
  updated_at   DATETIME     NULL,
  UNIQUE KEY uk_ic_photo_ic (ic_number),
  KEY idx_ic_photo_call (call_no)
);

-- Check
SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ic_inspection_photo';
