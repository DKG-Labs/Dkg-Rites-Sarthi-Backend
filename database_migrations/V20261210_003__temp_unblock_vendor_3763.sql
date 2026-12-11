-- TEMPORARY UNBLOCK: let ERC vendor 3763 (KALIMATA VYAPAAR PVT LTD-KOLKATA) raise calls, then put the
-- pending cancellation / rejection charges back to PENDING.
--
-- Why it is blocked: a vendor cannot raise calls while any chargeable cancellation or rejection liability
-- (vendor_financial_liabilities) is not paid, i.e. payment_status not in PAID / APPROVED / COMPLETED /
-- 'Approved by RITES Finance'. Calls today: ER-26102901 (cancellation), EF-26111601 (rejection).
--
-- RUN IN THIS ORDER:
--   PART A (preview)  -> check the rows
--   PART B (unblock)  -> vendor raises the call(s) in SARTHI
--   PART C (restore)  -> charges are PENDING again, vendor blocked again until paid
-- Nothing here deletes the charges; PART C restores the exact earlier status from the backup table.
--
-- The tables use different collations, so every text comparison is forced to utf8mb4_unicode_ci.

SET @v1 := CONVERT('3763' USING utf8mb4) COLLATE utf8mb4_unicode_ci;
SET @v2 := CONVERT(':3763' USING utf8mb4) COLLATE utf8mb4_unicode_ci;
SET SQL_SAFE_UPDATES = 0;

-- =====================================================================================
-- PART A. PREVIEW: what is blocking the vendor
-- =====================================================================================
-- A1. Liabilities of the vendor (by vendor code, or by the call's vendor)
SELECT l.id, l.call_number, l.vendor_code, l.liability_type, l.amount, l.payment_status
FROM vendor_financial_liabilities l
WHERE l.vendor_code COLLATE utf8mb4_unicode_ci IN (@v1, @v2)
   OR l.call_number COLLATE utf8mb4_unicode_ci IN (
        SELECT ic.ic_number COLLATE utf8mb4_unicode_ci FROM inspection_calls ic
        WHERE ic.vendor_id COLLATE utf8mb4_unicode_ci IN (@v1, @v2));

-- A2. Chargeable cancellations WITHOUT a liability row (these also block: treated as "Payment Pending")
SELECT cd.call_number, cd.cancellation_basis, cd.final_cancellation_charges
FROM call_cancellation_details cd
LEFT JOIN vendor_financial_liabilities l
       ON l.call_number COLLATE utf8mb4_unicode_ci = cd.call_number COLLATE utf8mb4_unicode_ci
WHERE cd.cancellation_basis COLLATE utf8mb4_unicode_ci = 'CHARGEABLE'
  AND COALESCE(cd.final_cancellation_charges, cd.calculated_charges, 0) > 0
  AND l.id IS NULL
  AND (cd.vendor_code COLLATE utf8mb4_unicode_ci IN (@v1, @v2)
       OR cd.call_number COLLATE utf8mb4_unicode_ci IN (
            SELECT ic.ic_number COLLATE utf8mb4_unicode_ci FROM inspection_calls ic
            WHERE ic.vendor_id COLLATE utf8mb4_unicode_ci IN (@v1, @v2)));


-- =====================================================================================
-- PART B. UNBLOCK (run once)
-- =====================================================================================
-- B1. Backup of every unpaid liability of the vendor (restored in PART C)
CREATE TABLE IF NOT EXISTS bkp_vendor_unblock_3763 (
  liability_id   BIGINT       NULL,
  call_number    VARCHAR(100) NOT NULL,
  old_status     VARCHAR(50)  NULL,
  inserted_by_us TINYINT(1)   NOT NULL DEFAULT 0,
  saved_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO bkp_vendor_unblock_3763 (liability_id, call_number, old_status, inserted_by_us)
SELECT l.id, l.call_number, l.payment_status, 0
FROM vendor_financial_liabilities l
WHERE (l.vendor_code COLLATE utf8mb4_unicode_ci IN (@v1, @v2)
       OR l.call_number COLLATE utf8mb4_unicode_ci IN (
            SELECT ic.ic_number COLLATE utf8mb4_unicode_ci FROM inspection_calls ic
            WHERE ic.vendor_id COLLATE utf8mb4_unicode_ci IN (@v1, @v2)))
  AND UPPER(COALESCE(l.payment_status, '')) COLLATE utf8mb4_unicode_ci
      NOT IN ('PAID', 'APPROVED', 'COMPLETED', 'PAYMENT COMPLETED', 'APPROVED BY RITES FINANCE');

-- B2. Mark them PAID (temporarily)
UPDATE vendor_financial_liabilities l
JOIN bkp_vendor_unblock_3763 b ON b.liability_id = l.id AND b.inserted_by_us = 0
SET l.payment_status = 'PAID';

-- B3. Chargeable cancellations that had no liability row: add a temporary PAID row (removed in PART C)
INSERT INTO vendor_financial_liabilities (call_number, vendor_code, liability_type, amount, payment_status, created_by, created_date)
SELECT cd.call_number, '3763', 'CANCELLATION_CHARGES',
       COALESCE(cd.final_cancellation_charges, cd.calculated_charges, 0), 'PAID', 'TEMP_UNBLOCK', NOW()
FROM call_cancellation_details cd
LEFT JOIN vendor_financial_liabilities l
       ON l.call_number COLLATE utf8mb4_unicode_ci = cd.call_number COLLATE utf8mb4_unicode_ci
WHERE cd.cancellation_basis COLLATE utf8mb4_unicode_ci = 'CHARGEABLE'
  AND COALESCE(cd.final_cancellation_charges, cd.calculated_charges, 0) > 0
  AND l.id IS NULL
  AND (cd.vendor_code COLLATE utf8mb4_unicode_ci IN (@v1, @v2)
       OR cd.call_number COLLATE utf8mb4_unicode_ci IN (
            SELECT ic.ic_number COLLATE utf8mb4_unicode_ci FROM inspection_calls ic
            WHERE ic.vendor_id COLLATE utf8mb4_unicode_ci IN (@v1, @v2)));

INSERT INTO bkp_vendor_unblock_3763 (liability_id, call_number, old_status, inserted_by_us)
SELECT l.id, l.call_number, NULL, 1
FROM vendor_financial_liabilities l
LEFT JOIN bkp_vendor_unblock_3763 b ON b.liability_id = l.id
WHERE l.created_by COLLATE utf8mb4_unicode_ci = 'TEMP_UNBLOCK'
  AND l.vendor_code COLLATE utf8mb4_unicode_ci = @v1
  AND b.liability_id IS NULL;

-- B4. Check: every row should now be PAID -> vendor can raise calls now
SELECT b.*, l.payment_status AS now_status
FROM bkp_vendor_unblock_3763 b
LEFT JOIN vendor_financial_liabilities l ON l.id = b.liability_id;

-- >>> Vendor raises the call(s) in SARTHI now. Then run PART C. <<<


-- =====================================================================================
-- PART C. RESTORE: charges back to PENDING (run after the vendor has raised the call)
-- =====================================================================================
-- C1. Put the earlier status back (PENDING etc.)
UPDATE vendor_financial_liabilities l
JOIN bkp_vendor_unblock_3763 b ON b.liability_id = l.id AND b.inserted_by_us = 0
SET l.payment_status = COALESCE(b.old_status, 'PENDING');

-- C2. Remove the temporary rows added in B3
DELETE l FROM vendor_financial_liabilities l
JOIN bkp_vendor_unblock_3763 b ON b.liability_id = l.id AND b.inserted_by_us = 1;

-- C3. Check: charges are pending again (vendor is blocked again until payment)
SELECT l.id, l.call_number, l.liability_type, l.amount, l.payment_status
FROM vendor_financial_liabilities l
WHERE l.vendor_code COLLATE utf8mb4_unicode_ci IN (@v1, @v2)
   OR l.call_number COLLATE utf8mb4_unicode_ci IN (
        SELECT ic.ic_number COLLATE utf8mb4_unicode_ci FROM inspection_calls ic
        WHERE ic.vendor_id COLLATE utf8mb4_unicode_ci IN (@v1, @v2));

-- C4. Clean up the backup table once C3 looks right
-- DROP TABLE bkp_vendor_unblock_3763;

SET SQL_SAFE_UPDATES = 1;
