package com.sarthi.repository;

import com.sarthi.entity.UserMaster;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserMasterRepository extends JpaRepository<UserMaster, Integer> {

    /** Highest number already used after a generated code prefix (e.g. IRRB01 → 1); null when none. */
    @Query(value = "SELECT MAX(CAST(SUBSTRING(employee_code, LENGTH(:prefix) + 1) AS UNSIGNED)) FROM user_master "
            + "WHERE employee_code REGEXP CONCAT('^', :prefix, '[0-9]+$')", nativeQuery = true)
    Integer findMaxGeneratedCodeNumber(@org.springframework.data.repository.query.Param("prefix") String prefix);

    Optional<UserMaster> findFirstByUserName(String username);

    Optional<UserMaster> findByUserId(Integer userId);

    java.util.List<UserMaster> findByUserIdIn(java.util.List<Integer> userIds);

    boolean existsByUserName(String vendorCode);

    Optional<UserMaster> findFirstByEmployeeCode(String employeeCode);

    Optional<UserMaster> findFirstByRitesEmployeeCode(Integer ritesEmployeeCode);

    java.util.List<UserMaster> findByEmployeeCodeIn(java.util.List<String> employeeCodes);

    java.util.List<UserMaster> findAllByEmployeeCode(String employeeCode);

    Optional<UserMaster> findFirstByEmail(String email);

    UserMaster findByEmployeeCode(String employeeCode); // Keep for compatibility if needed elsewhere, but use findFirstBy in service

    java.util.List<UserMaster> findByRoleNameContaining(String roleName);

    java.util.List<UserMaster> findByControllingManagerId(Integer controllingManagerId);

    java.util.List<UserMaster> findByRioAndRoleNameIn(String rio, java.util.List<String> roleNames);

    /** All users of a RIO (roles are filtered in the service because role_name can hold several comma-separated roles). */
    java.util.List<UserMaster> findByRio(String rio);

    @Query(value = """
        SELECT 
            um.USERID,
            um.USERNAME,
            um.role_name,
            um.employee_id,
            um.PASSWORD,
            um.EMAIL,
            um.MOBILENUMBER,
            um.EMPLOYEE_CODE,
            um.RITES_EMPLOYEE_CODE,
            um.EMPLOYMENT_TYPE,
            um.FULL_NAME,
            um.SHORT_NAME,
            um.DATE_OF_BIRTH,
            um.DESIGNATION,
            um.DISCIPLINE,
            um.CREATEDBY,
            um.product_type,
            um.ZONAL_RLY,
            um.Region,
            um.CREATEDDATE,
            um.ALTERNATE_MOBILE_NUMBER,
            CASE WHEN LENGTH(um.PROFILE_PHOTO_PATH) > 1000 THEN NULL ELSE um.PROFILE_PHOTO_PATH END AS PROFILE_PHOTO_PATH,
            um.status,
            um.NOTIFICATION_PREFERENCES,
            um.LOGIN_SECURITY_ENABLED,
            um.UPDATEDBY,
            um.UPDATEDDATE,
            um.LAST_LOGIN_DATE,
            um.controlling_manager_id,
            um.COMPANY_CODE
        FROM USER_MASTER um
    """, nativeQuery = true)
    java.util.List<UserMaster> findAllUsersOptimized();

    @Query(value = """
        SELECT DISTINCT um.* 
        FROM user_master um 
        JOIN user_role_master urm ON um.userid = urm.userid 
        JOIN role_master rm ON urm.roleid = rm.roleid 
        WHERE rm.rolename = :roleName 
           OR LOWER(TRIM(rm.rolename)) = LOWER(TRIM(:roleName))
           OR LOWER(rm.rolename) LIKE LOWER(CONCAT('% ', :roleName, '%'))
           OR LOWER(rm.rolename) LIKE LOWER(CONCAT('%', :roleName, ' %'))
           OR LOWER(rm.rolename) LIKE LOWER(CONCAT('%', :roleName))
           OR LOWER(rm.rolename) LIKE LOWER(CONCAT(:roleName, '%'))
           OR (LOWER(:roleName) = 'ie' AND (
               LOWER(rm.rolename) LIKE '%inspection engineer%'
               OR LOWER(rm.rolename) LIKE '%process ie%'
               OR LOWER(rm.rolename) LIKE '%main ie%'
               OR LOWER(rm.rolename) LIKE '%rail main ie%'
           ))
    """, nativeQuery = true)
    java.util.List<UserMaster> findUsersByRoleNameViaJoin(@org.springframework.data.repository.query.Param("roleName") String roleName);

    @Query("""
                SELECT r.roleName
                FROM UserRoleMaster ur
                JOIN RoleMaster r ON ur.roleId = r.roleId
                WHERE ur.userId = :userId
            """)
    String findRoleNameByUserId(Integer userId);


    @Query("SELECT u.employeeCode FROM UserMaster u WHERE u.userId = :userId")
    String findEmployeeCodeByUserId(Integer userId);

    /** Highest serial already used by MPA codes M + mmyy + serial (null when none). */
    @Query(value = "SELECT MAX(CAST(SUBSTRING(EMPLOYEE_CODE, 6) AS UNSIGNED)) FROM user_master " +
            "WHERE EMPLOYEE_CODE REGEXP CONCAT('^M', :mmyy, '[0-9]{2}$')", nativeQuery = true)
    Long findMaxMpaSerial(@org.springframework.data.repository.query.Param("mmyy") String mmyy);

    @Query("""
            select rm.roleName
            from UserRoleMaster urm
            join RoleMaster rm
            on urm.roleId = rm.roleId
            where urm.userId = :userId
            """)
    List<String> findRoleNamesByUserId(Integer userId);

//    @Query("""
//            SELECT COUNT(u) > 0
//            FROM UserMaster u
//            WHERE u.userid = :userId
//            """)
//    boolean existsUser(Integer userId);

    @Query("""
SELECT u.employeeCode
FROM UserMaster u
WHERE u.userId = :userId
""")
    String findEmployeeCode(Integer userId);

    @Query("""
SELECT u
FROM UserMaster u
JOIN UserRoleMaster ur
ON u.userId = ur.userId
WHERE ur.roleId = :roleId
ORDER BY u.employeeCode
""")
    List<UserMaster> findUsersByRoleId(Integer roleId);

    @Query("""
SELECT u.userId, u.employeeCode, u.fullName
FROM UserMaster u
JOIN UserRoleMaster ur
ON u.userId = ur.userId
WHERE ur.roleId = :roleId
ORDER BY u.employeeCode
""")
    List<Object[]> findUserDetailsByRoleId(@org.springframework.data.repository.query.Param("roleId") Integer roleId);

    Optional<UserMaster> findByUserName(String vendorCode);

    /**
     * Light user list for mapping screens (no LONGTEXT photo / password columns):
     * [0] USERID, [1] EMPLOYEE_CODE, [2] FULL_NAME, [3] USERNAME, [4] role_name, [5] product_type,
     * [6] Region, [7] controlling_manager_id.
     */
    @Query(value = """
        SELECT u.USERID, u.EMPLOYEE_CODE, u.FULL_NAME, u.USERNAME, u.role_name, u.product_type,
               u.Region, u.controlling_manager_id
        FROM user_master u
    """, nativeQuery = true)
    List<Object[]> findAllForMappingList();

    /** Active rail-mill IEs (R Main IE / R Process IE): [userid, employee_code, name, roles]. For the RITES IE dropdowns. */
    @Query(value = """
        SELECT um.USERID, um.EMPLOYEE_CODE, COALESCE(NULLIF(um.FULL_NAME, ''), um.USERNAME) AS name,
               GROUP_CONCAT(DISTINCT rm.rolename ORDER BY rm.rolename SEPARATOR ', ') AS roles
        FROM user_master um
        JOIN user_role_master urm ON um.userid = urm.userid
        JOIN role_master rm ON urm.roleid = rm.roleid
        WHERE rm.rolename IN ('R Main IE', 'R Process IE')
          AND (um.status IS NULL OR UPPER(um.status) NOT IN ('INACTIVE', 'DISABLED', 'DELETED'))
        GROUP BY um.USERID, um.EMPLOYEE_CODE, name
        ORDER BY name
    """, nativeQuery = true)
    java.util.List<Object[]> findActiveRailIeUsers();

}
