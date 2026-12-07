-- V20261207_002 : give user 851980 the Super Admin role (UAT, for local testing)
-- Same pattern as V20261123_001 (role row created there). Run on UAT only unless asked for prod.
-- 851980 is matched as employee code OR user id – check step 1 returns exactly one user first.

-- 1. Check the user (expect 1 row)
SELECT userid, username, employee_code, full_name, role_name
FROM user_master
WHERE employee_code = '851980' OR userid = 851980;

-- 2. Check the role exists (from V20261123_001)
SELECT roleid, rolename FROM role_master WHERE rolename = 'Super Admin';

-- 3. Add Super Admin (keeps the user's existing roles; skipped if already present)
INSERT INTO user_role_master (userid, roleid, createdby, createddate, readpermission, writepermission)
SELECT um.userid, r.roleid, 'Admin', NOW(), b'1', b'1'
FROM user_master um
JOIN role_master r ON r.rolename = 'Super Admin'
WHERE (um.employee_code = '851980' OR um.userid = 851980)
  AND NOT EXISTS (SELECT 1 FROM user_role_master ur WHERE ur.userid = um.userid AND ur.roleid = r.roleid);

-- 4. Verify
SELECT um.userid, um.employee_code, um.full_name, r.rolename
FROM user_master um
JOIN user_role_master ur ON ur.userid = um.userid
JOIN role_master r ON r.roleid = ur.roleid
WHERE um.employee_code = '851980' OR um.userid = 851980;

-- Rollback (only if needed)
-- DELETE ur FROM user_role_master ur
-- JOIN role_master r ON r.roleid = ur.roleid AND r.rolename = 'Super Admin'
-- JOIN user_master um ON um.userid = ur.userid
-- WHERE um.employee_code = '851980' OR um.userid = 851980;
