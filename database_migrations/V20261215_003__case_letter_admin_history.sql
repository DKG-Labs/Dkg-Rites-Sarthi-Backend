-- =====================================================================
-- V20261215_003 : History of Super Admin "Update Case Letter" (all products)
-- One row per replaced case letter. Old versions stay in case_letter_document as SUPERSEDED. Safe to re-run.
-- =====================================================================

CREATE TABLE IF NOT EXISTS case_letter_admin_history (
  id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
  call_no             VARCHAR(100)  NOT NULL,
  action              VARCHAR(20)   NOT NULL,          -- REPLACE
  old_doc_id          BIGINT        NULL,              -- case_letter_document.ID before (NULL if the call had none)
  new_doc_id          BIGINT        NULL,              -- case_letter_document.ID uploaded
  file_count          INT           NULL,              -- PDFs uploaded (merged into one)
  remarks             VARCHAR(1000) NOT NULL,
  changed_by          INT           NOT NULL,
  changed_by_emp_code VARCHAR(50)   NULL,
  changed_by_name     VARCHAR(150)  NULL,
  changed_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_clah_call (call_no),
  KEY idx_clah_changed_at (changed_at)
);
