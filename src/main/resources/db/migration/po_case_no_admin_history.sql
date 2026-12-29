-- Audit table for Admin / Super Admin manual Add/Edit of PO Case Numbers
CREATE TABLE IF NOT EXISTS po_case_no_admin_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    po_header_id BIGINT NOT NULL,
    po_no VARCHAR(255),
    action VARCHAR(20) NOT NULL,
    old_case_no TEXT,
    new_case_no TEXT NOT NULL,
    remarks VARCHAR(1000),
    changed_by INT,
    changed_by_emp_code VARCHAR(100),
    changed_by_name VARCHAR(255),
    changed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_po_case_hist_header (po_header_id),
    INDEX idx_po_case_hist_po_no (po_no)
);
