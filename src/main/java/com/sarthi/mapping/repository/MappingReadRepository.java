package com.sarthi.mapping.repository;

import com.sarthi.mapping.entity.MappingAudit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Lean, read-only bulk queries for Mapping Management: one query per table, only the columns the screen uses
 * (user_master carries LONGTEXT photos and plant tables carry addresses / coordinates, which are never loaded here).
 */
public interface MappingReadRepository extends Repository<MappingAudit, Long> {

    /** [0] USERID, [1] EMPLOYEE_CODE, [2] FULL_NAME, [3] USERNAME, [4] role_name, [5] Region, [6] controlling_manager_id */
    @Query(value = """
        SELECT u.USERID, u.EMPLOYEE_CODE, u.FULL_NAME, u.USERNAME, u.role_name, u.Region, u.controlling_manager_id
        FROM user_master u
    """, nativeQuery = true)
    List<Object[]> users();

    /** [0] USERID, [1] ROLENAME */
    @Query(value = """
        SELECT ur.USERID, r.ROLENAME
        FROM USER_ROLE_MASTER ur
        JOIN ROLE_MASTER r ON r.ROLEID = ur.ROLEID
    """, nativeQuery = true)
    List<Object[]> userRoles();

    /** Role names of one user (admin check). */
    @Query(value = """
        SELECT r.ROLENAME
        FROM USER_ROLE_MASTER ur
        JOIN ROLE_MASTER r ON r.ROLEID = ur.ROLEID
        WHERE ur.USERID = :userId
    """, nativeQuery = true)
    List<String> roleNamesOf(@Param("userId") Integer userId);

    /** ERC plant RIO by pincode: [0] pin_code, [1] rio. */
    @Query(value = """
        SELECT f.pin_code, f.rio
        FROM ie_fields_mapping f
        WHERE f.product = 'ERC' AND f.rio IS NOT NULL AND TRIM(f.rio) <> ''
    """, nativeQuery = true)
    List<Object[]> ercRioByPincode();

    /** ERC plants: [0] poi_code, [1] unit_name, [2] company_name, [3] pin_code, [4] vendor_code */
    @Query(value = """
        SELECT p.poi_code, p.unit_name, p.company_name, p.pin_code, p.vendor_code
        FROM pincode_poi_mapping p
        WHERE p.poi_code IS NOT NULL AND TRIM(p.poi_code) <> ''
    """, nativeQuery = true)
    List<Object[]> ercPlants();

    /**
     * Sleeper company POI by vendor: [0] vendor key, [1] poi_code.
     * Plants (vendor_plant.vendor_code, e.g. ":29984") match vendor_username; vendor_code (e.g. "148") is kept too.
     */
    @Query(value = """
        SELECT s.vendor_code, s.poi_code
        FROM sleeper_pincode_poi_mapping s
        WHERE s.vendor_code IS NOT NULL AND s.poi_code IS NOT NULL
        UNION ALL
        SELECT s.vendor_username, s.poi_code
        FROM sleeper_pincode_poi_mapping s
        WHERE s.vendor_username IS NOT NULL AND s.poi_code IS NOT NULL
    """, nativeQuery = true)
    List<Object[]> sleeperPoiByVendor();

    /** Sleeper plants: [0] plant_id, [1] plant_name, [2] company_name, [3] plant_pincode, [4] vendor_code, [5] rio */
    @Query(value = """
        SELECT v.plant_id, v.plant_name, v.company_name, v.plant_pincode, v.vendor_code, v.rio
        FROM vendor_plant v
        WHERE v.plant_id IS NOT NULL AND TRIM(v.plant_id) <> ''
    """, nativeQuery = true)
    List<Object[]> sleeperPlants();

    /** Rail Pad plants: [0] plant_id, [1] plant_name, [2] company_name, [3] plant_pincode, [4] vendor_code, [5] rio */
    @Query(value = """
        SELECT v.plant_id, v.plant_name, v.company_name, v.plant_pincode, v.vendor_code, v.rio
        FROM rail_vendor_plant v
        WHERE v.plant_id IS NOT NULL AND TRIM(v.plant_id) <> ''
    """, nativeQuery = true)
    List<Object[]> railPlants();

    /** ERC Main IE rows: [0] id, [1] employee_code, [2] poi_code, [3] ie_type */
    @Query(value = "SELECT m.id, m.employee_code, m.poi_code, m.ie_type FROM ie_pincode_poi_mapping m", nativeQuery = true)
    List<Object[]> ercMainLinks();

    /** ERC Process IE rows: [0] id, [1] employee_code, [2] poi_code */
    @Query(value = "SELECT m.id, m.employee_code, m.poi_code FROM poi_process_ie_mapping m", nativeQuery = true)
    List<Object[]> ercProcessLinks();

    /** Sleeper IE rows: [0] id, [1] plant_id, [2] ie_user_id, [3] ie_type */
    @Query(value = "SELECT m.id, m.plant_id, m.ie_user_id, m.ie_type FROM sleeper_poi_ie_mapping m", nativeQuery = true)
    List<Object[]> sleeperLinks();

    /** Rail Pad IE rows: [0] id, [1] plant_id, [2] ie_user_id, [3] ie_type */
    @Query(value = "SELECT m.id, m.plant_id, m.ie_user_id, m.ie_type FROM rail_poi_ie_mapping m", nativeQuery = true)
    List<Object[]> railLinks();
}
