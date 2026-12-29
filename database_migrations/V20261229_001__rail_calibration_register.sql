-- Rail Pad plant calibration register (Mandatory Documents / Instruments / Gauges), kept per plant,
-- separate from the ERC / Sleeper vendor_calibration_* tables.
-- Run on UAT, then prod, BEFORE deploying the backend that uses /api/railpad/calibration.

CREATE TABLE IF NOT EXISTS rail_calibration_register (
    id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
    plant_id               VARCHAR(100) NOT NULL,
    vendor_code            VARCHAR(100) NOT NULL,
    certificate_file_path  VARCHAR(500) NULL COMMENT 'Blob name of the combined certificates (PDF / ZIP) in container sarthi-railpad-calibration',
    certificate_file_name  VARCHAR(255) NULL,
    created_by             VARCHAR(50)  NULL,
    created_date           DATETIME     NOT NULL,
    updated_by             VARCHAR(50)  NULL,
    updated_date           DATETIME     NULL,
    CONSTRAINT uk_rail_calibration_register_plant UNIQUE (plant_id),
    INDEX idx_rail_calibration_register_vendor (vendor_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS rail_calibration_item (
    id                          BIGINT AUTO_INCREMENT PRIMARY KEY,
    register_id                 BIGINT       NOT NULL,
    sr_no                       INT          NOT NULL,
    category                    VARCHAR(20)  NOT NULL COMMENT 'Document / Instrument / Gauge',
    item_name                   VARCHAR(255) NOT NULL,
    additional_item             TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '1 = added by the vendor beyond the mandatory list',
    used_for_process            TINYINT(1)   NOT NULL DEFAULT 1,
    used_for_final              TINYINT(1)   NOT NULL DEFAULT 1,
    make_model                  VARCHAR(150) NULL,
    capacity_range              VARCHAR(100) NULL,
    serial_number               VARCHAR(100) NULL COMMENT 'Serial / ID no.; document no. for documents and gauge',
    certifying_lab_name         VARCHAR(150) NULL COMMENT 'Calibrating laboratory; approving authority for documents and gauge',
    calibration_certificate_no  VARCHAR(100) NULL,
    calibration_date            DATE         NULL COMMENT 'Calibration date; approval issue date for documents and gauge',
    calibration_due_date        DATE         NULL COMMENT 'Calibration due date; approval validity date for documents and gauge',
    master_equip_details        VARCHAR(255) NULL COMMENT 'Master equipment: description, lab ID no., certificate no., validity',
    master_equip_nabl_details   VARCHAR(255) NULL,
    notification_days           INT          NOT NULL DEFAULT 30,
    item_certificate_file_path  VARCHAR(500) NULL COMMENT 'Blob name of the optional item PDF in container sarthi-railpad-calibration',
    item_certificate_file_name  VARCHAR(255) NULL,
    created_by                  VARCHAR(50)  NULL,
    created_date                DATETIME     NOT NULL,
    updated_by                  VARCHAR(50)  NULL,
    updated_date                DATETIME     NULL,
    CONSTRAINT fk_rail_calibration_item_register FOREIGN KEY (register_id) REFERENCES rail_calibration_register (id),
    CONSTRAINT uk_rail_calibration_item_name UNIQUE (register_id, item_name),
    INDEX idx_rail_calibration_item_due (calibration_due_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Audit trail: one row per save / item change of a plant's register
CREATE TABLE IF NOT EXISTS rail_calibration_history (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    register_id   BIGINT       NOT NULL,
    plant_id      VARCHAR(100) NOT NULL,
    action        VARCHAR(20)  NOT NULL COMMENT 'CREATE / UPDATE / ITEM_ADDED / ITEM_UPDATED / ITEM_REMOVED',
    item_name     VARCHAR(255) NULL,
    details       VARCHAR(1000) NULL,
    changed_by    VARCHAR(50)  NULL,
    changed_date  DATETIME     NOT NULL,
    INDEX idx_rail_calibration_history_register (register_id, changed_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Check
SELECT table_name FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN ('rail_calibration_register', 'rail_calibration_item', 'rail_calibration_history');
