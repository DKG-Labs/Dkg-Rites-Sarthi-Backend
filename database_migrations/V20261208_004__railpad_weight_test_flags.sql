-- V20261208_004 : Rail Pad drawing masters – weight test flags as the IE final inspection uses them today
-- IE FinalInspectionDashboard hides the weight test for 10.00mm CGRSP RT-8694 / RT-8998 and 6.00mm GRSP T-4159.
-- V20261208_002 seeded RT-8694 / RT-8998 with weight_test = 1; the screen now reads this flag, so set it to 0.
-- Run after V20261208_002 (UAT, then prod). Re-runnable.

UPDATE railpad_cgrsp_drawing d
JOIN railpad_pad_type t ON t.id = d.pad_type_id
SET d.weight_test = 0, d.updated_by = 'V20261208_004'
WHERE t.name = '10.00mm CGRSP' AND d.drawing_no IN ('RT-8694', 'RT-8998');

-- Check: RT-8694, RT-8998 (CGRSP) and RDSO/T-4159 (GRSP) show weight_test = 0
SELECT 'CGRSP' fam, drawing_no, max_weight_g, weight_test FROM railpad_cgrsp_drawing
UNION ALL SELECT 'GRSP', drawing_no, max_weight_g, weight_test FROM railpad_grsp_drawing;
