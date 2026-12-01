-- UAT ONLY: unblock ERC vendor 7082 from "pending cancellation charges" call-raising block.
-- Block logic: WorkflowServiceImpl.isPlantBlockedForCallRaising -> a chargeable cancelled call whose
-- vendor_financial_liabilities.payment_status is not Approved/Paid/Completed blocks the vendor.
-- Fix: mark every cancelled call of 7082 as 'Approved by RITES Finance' (same as IBS verification does).

-- 1) Preview (run first)
SELECT ccd.call_number, ccd.vendor_code, ccd.cancellation_basis,
       ccd.final_cancellation_charges, ccd.calculated_charges,
       vfl.id AS liability_id, vfl.payment_status
FROM call_cancellation_details ccd
LEFT JOIN vendor_financial_liabilities vfl ON vfl.call_number = ccd.call_number
WHERE REPLACE(TRIM(ccd.vendor_code), ':', '') = '7082';

SELECT * FROM vendor_financial_liabilities
WHERE REPLACE(TRIM(vendor_code), ':', '') = '7082';

SET SQL_SAFE_UPDATES = 0;  -- Workbench safe mode blocks UPDATE on non-key WHERE (Error 1175)
START TRANSACTION;

-- 2) Approve existing liability rows
UPDATE vendor_financial_liabilities
SET payment_status = 'Approved by RITES Finance',
    updated_by = 'UAT_TEST',
    updated_date = NOW()
WHERE REPLACE(TRIM(vendor_code), ':', '') = '7082'
  AND (payment_status IS NULL
       OR UPPER(payment_status) NOT IN ('APPROVED BY RITES FINANCE','APPROVED','PAID','COMPLETED','PAYMENT COMPLETED'));

-- 3) Create approved liability rows for cancelled calls that have none
INSERT INTO vendor_financial_liabilities
    (call_number, vendor_code, liability_type, amount, payment_status, created_by, created_date)
SELECT TRIM(ccd.call_number), REPLACE(TRIM(ccd.vendor_code), ':', ''), 'CANCELLATION_CHARGES',
       COALESCE(ccd.final_cancellation_charges, ccd.calculated_charges, 0),
       'Approved by RITES Finance', 'UAT_TEST', NOW()
FROM call_cancellation_details ccd
LEFT JOIN vendor_financial_liabilities vfl ON vfl.call_number = TRIM(ccd.call_number)
WHERE REPLACE(TRIM(ccd.vendor_code), ':', '') = '7082'
  AND vfl.id IS NULL;

-- 4) Verify: every row should now show 'Approved by RITES Finance'
SELECT ccd.call_number, vfl.payment_status
FROM call_cancellation_details ccd
LEFT JOIN vendor_financial_liabilities vfl ON vfl.call_number = TRIM(ccd.call_number)
WHERE REPLACE(TRIM(ccd.vendor_code), ':', '') = '7082';

COMMIT;  -- or ROLLBACK if step 4 looks wrong
SET SQL_SAFE_UPDATES = 1;
