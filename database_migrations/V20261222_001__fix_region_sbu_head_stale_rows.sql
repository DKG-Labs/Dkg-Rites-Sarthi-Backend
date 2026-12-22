-- Fix stale region_sbu_head rows (1 region = 1 SBU Head).
-- Rows still pointed to users who are no longer the SBU Head of that region, so editing the real
-- SBU Head failed with "SBU Head already exists for region: …".
--   WRIO -> 608 (Nitin Rajput, not SBU Head)  => 1214 (D K Rao, SBU Head WRIO)
--   NRIO -> 927 (Makam Jaya kishore, not SBU) => 1540 (KB JAYAN, SBU Head NRIO)
--   id 1  region_name NULL (duplicate of ERIO -> 1212) => removed
-- Each update is guarded on the old value, so re-running changes nothing.

START TRANSACTION;

-- WHERE uses the primary key (id) so it runs with MySQL Workbench safe update mode on
UPDATE region_sbu_head SET sbu_head_user_id = 1214
 WHERE id = 3 AND region_name = 'WRIO' AND sbu_head_user_id = 608;

UPDATE region_sbu_head SET sbu_head_user_id = 1540
 WHERE id = 2 AND region_name = 'NRIO' AND sbu_head_user_id = 927;

DELETE FROM region_sbu_head
 WHERE id = 1 AND region_name IS NULL AND sbu_head_user_id = 1212;

-- Check: each region should show its SBU Head user
SELECT r.id, r.region_name, r.sbu_head_user_id, u.full_name, u.role_name, u.status
  FROM region_sbu_head r LEFT JOIN user_master u ON u.userid = r.sbu_head_user_id
 ORDER BY r.region_name;

COMMIT;
