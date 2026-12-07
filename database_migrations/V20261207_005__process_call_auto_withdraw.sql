-- V20261207_005 : Process calls (ERC EP / Rail Pad RPP) – daily auto-withdraw after 3 days not under inspection
-- Plan: docs/Process_Call_Limit_AutoWithdraw_Plan.md. Run on UAT, then prod, BEFORE deploying the backend.

-- One row per daily run (run_date unique = the job runs once per day even with 2 app instances)
CREATE TABLE IF NOT EXISTS process_call_auto_withdraw_run (
    run_date     DATE        NOT NULL PRIMARY KEY,
    started_at   DATETIME    NOT NULL,
    finished_at  DATETIME    NULL,
    withdrawn    INT         NOT NULL DEFAULT 0,
    failed       INT         NOT NULL DEFAULT 0,
    status       VARCHAR(20) NOT NULL DEFAULT 'RUNNING'   -- RUNNING / DONE
);

-- One row per call the job acted on (audit trail)
CREATE TABLE IF NOT EXISTS process_call_auto_withdraw_log (
    id               BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    run_date         DATE         NOT NULL,
    product          VARCHAR(20)  NOT NULL,              -- ERC / RAIL_PAD
    call_no          VARCHAR(50)  NOT NULL,
    po_no            VARCHAR(100) NULL,
    po_sr            VARCHAR(50)  NULL,
    vendor_code      VARCHAR(100) NULL,
    unit_or_plant    VARCHAR(255) NULL,
    call_date        DATETIME     NULL,
    age_days         INT          NULL,
    status_at_check  VARCHAR(100) NULL,
    result           VARCHAR(20)  NOT NULL,              -- WITHDRAWN / FAILED
    message          VARCHAR(1000) NULL,
    created_at       DATETIME     NOT NULL,
    KEY idx_pcaw_run_date (run_date),
    KEY idx_pcaw_call_no (call_no)
);

-- Verify
SHOW TABLES LIKE 'process_call_auto_withdraw%';

-- Rollback (only if needed)
-- DROP TABLE process_call_auto_withdraw_log;
-- DROP TABLE process_call_auto_withdraw_run;
