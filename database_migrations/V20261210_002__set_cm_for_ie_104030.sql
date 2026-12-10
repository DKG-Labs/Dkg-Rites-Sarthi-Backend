-- IE 104030 (AJAY VEER SINGH) had no controlling manager, so his assigned calls (e.g. ER-26120101, ER-26120102)
-- never appeared on CM 12260's dashboard: the CM call lists keep only calls whose assigned IE's
-- controlling_manager_id = the logged-in CM's user id.
-- Sets his CM to 12260 (DHARM SINGH FARTYAL). Run on the server where the issue is seen (UAT / prod).

-- 1. Before
SELECT userid, employee_code, full_name, controlling_manager_id
FROM user_master WHERE employee_code IN ('104030', '12260');

-- 2. Fix: only if his CM is still empty
UPDATE user_master ie
JOIN user_master cm ON cm.employee_code = '12260'
SET ie.controlling_manager_id = cm.userid
WHERE ie.employee_code = '104030'
  AND ie.controlling_manager_id IS NULL;

-- 3. After: controlling_manager_id should equal 12260's userid
SELECT ie.employee_code, ie.full_name, ie.controlling_manager_id, cm.employee_code AS cm_code, cm.full_name AS cm_name
FROM user_master ie
LEFT JOIN user_master cm ON cm.userid = ie.controlling_manager_id
WHERE ie.employee_code = '104030';

-- 4. Other IEs with assigned open calls but no controlling manager (same problem; review and map them)
SELECT DISTINCT ieu.employee_code, ieu.full_name, ieu.role_name
FROM workflow_transition wt
JOIN user_master ieu ON ieu.userid = wt.assigned_to_user
WHERE ieu.controlling_manager_id IS NULL
  AND ieu.role_name LIKE '%IE%'
  AND wt.createddate >= CURDATE() - INTERVAL 90 DAY
ORDER BY ieu.full_name;
