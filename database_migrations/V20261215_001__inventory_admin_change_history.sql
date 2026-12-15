-- =====================================================================
-- V20261215_001 : History of Super Admin "Edit Vendor Inventory" (ERC inventory_entries)
-- One row per changed field / removed heat / deleted TC. Safe to re-run.
-- =====================================================================

CREATE TABLE IF NOT EXISTS inventory_admin_change_history (
  id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
  vendor_code         VARCHAR(50)   NOT NULL,
  tc_number           VARCHAR(100)  NOT NULL,          -- TC number before the change
  inventory_entry_id  BIGINT        NULL,              -- heat row (NULL for TC-level changes)
  heat_number         VARCHAR(100)  NULL,
  action              VARCHAR(20)   NOT NULL,          -- TC_UPDATE / TC_FILE / HEAT_UPDATE / HEAT_DELETE / TC_DELETE
  field_name          VARCHAR(100)  NULL,
  old_value           TEXT          NULL,              -- for deletes: JSON of the removed row(s)
  new_value           TEXT          NULL,
  remarks             VARCHAR(1000) NOT NULL,
  changed_by          INT           NOT NULL,
  changed_by_emp_code VARCHAR(50)   NULL,
  changed_by_name     VARCHAR(150)  NULL,
  changed_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_iach_vendor_tc (vendor_code, tc_number),
  KEY idx_iach_changed_at (changed_at)
);
