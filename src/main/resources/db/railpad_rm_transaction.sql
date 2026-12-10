-- Rail Pad Raw Material Module (Task #15): Incoming / Consumption by Vendor, verification by Process IE.
-- Run once on the target DB (ddl-auto=none).
CREATE TABLE IF NOT EXISTS rail_rm_transaction (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    txn_type          VARCHAR(20)    NOT NULL,          -- INCOMING / CONSUMPTION
    vendor_code       VARCHAR(50),
    plant_id          VARCHAR(50),
    material_category VARCHAR(30)    NOT NULL,          -- virgin / carbon / silica / nylon / chemical
    material_sub_type VARCHAR(100),
    spec_value        VARCHAR(100),
    source_of_supply  VARCHAR(200),
    txn_date          DATE           NOT NULL,
    invoice_number    VARCHAR(100),
    invoice_date      DATE,
    eway_bill_number  VARCHAR(100),
    eway_bill_date    DATE,
    tc_number         VARCHAR(100),
    tc_date           DATE,
    used_for          VARCHAR(100),
    batch_ref         VARCHAR(100),
    quantity          DECIMAL(14,3)  NOT NULL,
    remarks           VARCHAR(500),
    document_url      VARCHAR(1000),
    status            VARCHAR(20)    NOT NULL,          -- PENDING / RETURNED / VERIFIED
    ie_remarks        VARCHAR(500),
    verified_by       VARCHAR(100),
    verified_at       DATETIME,
    is_deleted        TINYINT(1)     NOT NULL DEFAULT 0,
    created_by        VARCHAR(50),
    created_date      DATETIME       NOT NULL,
    updated_by        VARCHAR(50),
    updated_date      DATETIME,
    INDEX idx_rail_rm_cat (material_category, txn_type, status),
    INDEX idx_rail_rm_vendor (vendor_code, plant_id)
);
