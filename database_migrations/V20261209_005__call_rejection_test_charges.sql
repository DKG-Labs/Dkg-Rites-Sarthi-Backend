-- Rejection charges (fully rejected calls, all products): IE enters the actual test charges on the rejected IC.
-- Rejection charge sent to IBS = (material value x slab rate % + test charges) x 1.18 (GST).
-- One row per call number (ERC / SLEEPER / RAILPAD). Run once before deploying the backend.

CREATE TABLE IF NOT EXISTS call_rejection_test_charges (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  call_number   VARCHAR(100)  NOT NULL,
  product_type  VARCHAR(20)   NOT NULL,              -- ERC / SLEEPER / RAILPAD
  test_charges  DECIMAL(15,2) NOT NULL DEFAULT 0,    -- Rs, before GST
  remarks       VARCHAR(500)  NULL,
  created_by    VARCHAR(50)   NULL,
  created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by    VARCHAR(50)   NULL,
  updated_at    DATETIME      NULL,
  UNIQUE KEY uk_rejection_test_charges_call (call_number)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Check
SELECT COUNT(*) AS rows_now FROM call_rejection_test_charges;
