-- Historical snapshot of Call Region, assigned IE details (Region & Role),
-- and Controlling Manager (CM) assigned to that IE whenever an inspection call
-- is FINISHED or PAUSED across ERC, Sleeper, and Rail Pad modules.

CREATE TABLE IF NOT EXISTS call_ie_status_snapshot (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product VARCHAR(32) NOT NULL COMMENT 'ERC, SLEEPER, or RAILPAD',
    stage VARCHAR(64) NULL COMMENT 'Inspection stage (Raw Material, Process, Final, etc.)',
    call_no VARCHAR(100) NOT NULL,
    call_record_id BIGINT NULL COMMENT 'PK in inspection_calls / sleeper_inspection_call / rail_inspection_call',
    po_no VARCHAR(100) NULL,
    workflow_transition_id INT NULL COMMENT 'Transition ID in workflow_transition / sleeper_workflow_transaction / rail_workflow_transaction',
    event_type VARCHAR(32) NOT NULL COMMENT 'FINISHED or PAUSED',
    event_action VARCHAR(100) NULL,
    event_status VARCHAR(100) NULL,
    event_date DATE NOT NULL COMMENT 'Completion or pause calendar date',
    captured_at DATETIME NOT NULL,
    source VARCHAR(64) NOT NULL COMMENT 'Originating service/transition hook',

    -- Call Region on completion/pause day
    call_rio VARCHAR(64) NULL COMMENT 'Display-normalized Call Region (NRIO, ERIO, WRIO, SRIO, CRIO)',
    call_rio_raw VARCHAR(64) NULL COMMENT 'Raw Call Region prior to normalization',

    -- Assigned IE details, Region, and Role on completion/pause day
    ie_user_id INT NULL,
    ie_employee_code VARCHAR(64) NULL,
    ie_username VARCHAR(100) NULL,
    ie_name VARCHAR(255) NULL,
    ie_display_name VARCHAR(255) NULL,
    ie_designation VARCHAR(150) NULL,
    ie_rio VARCHAR(64) NULL COMMENT 'Display-normalized IE Region (NRIO, ERIO, WRIO, SRIO, CRIO)',
    ie_rio_raw VARCHAR(64) NULL COMMENT 'Raw IE Region prior to normalization',
    ie_role VARCHAR(500) NULL COMMENT 'Effective IE roles at capture time',
    ie_product_type VARCHAR(100) NULL,

    -- CM assigned to that IE on completion/pause day
    cm_user_id INT NULL,
    cm_employee_code VARCHAR(64) NULL,
    cm_name VARCHAR(255) NULL,
    cm_display_name VARCHAR(255) NULL,
    cm_rio VARCHAR(64) NULL COMMENT 'Display-normalized CM Region',

    action_by_user_id INT NULL,
    remarks VARCHAR(1000) NULL,

    INDEX idx_call_ie_snap_call_captured (call_no, captured_at, id),
    INDEX idx_call_ie_snap_prod_wf (product, workflow_transition_id),
    INDEX idx_call_ie_snap_event_date (event_date, event_type),
    INDEX idx_call_ie_snap_ie_user (ie_user_id, event_date),
    INDEX idx_call_ie_snap_cm_user (cm_user_id, event_date),
    INDEX idx_call_ie_snap_call_rio (call_rio, event_date),
    INDEX idx_call_ie_snap_ie_rio (ie_rio, event_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
