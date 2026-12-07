package com.sarthi.repository.mfa;

import com.sarthi.entity.mfa.AuthenticatorVerification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface AuthenticatorVerificationRepository extends JpaRepository<AuthenticatorVerification, Long> {
    Optional<AuthenticatorVerification> findBySessionId(String sessionId);
    Optional<AuthenticatorVerification> findTopByUserIdOrderByCreatedAtDesc(String userId);
    Optional<AuthenticatorVerification> findTopByUserIdAndStatusOrderByCreatedAtDesc(String userId, String status);
    boolean existsByUserIdAndStatusAndExpiresAtAfter(String userId, String status, LocalDateTime now);

    /** Row for the Active Login list. Leaves out the selfie (LONGTEXT) so the list stays fast. */
    interface ActiveLoginRow {
        Long getId();
        String getSessionId();
        String getUserId();
        String getUserName();
        String getLoginTransactionId();
        Double getLatitude();
        Double getLongitude();
        Double getAccuracyMeters();
        String getLocationAddress();
        Boolean getHasSelfie();
        String getDeviceInfo();
        String getIpAddress();
        String getStatus();
        LocalDateTime getCreatedAt();
        LocalDateTime getVerifiedAt();
        LocalDateTime getExpiresAt();
    }

    /**
     * Every currently valid login (authenticated, not expired, not logged out), newest first.
     * One simple filter, no sub-queries: the caller keeps the latest row per user and pages in memory.
     * This is a small set (people logged in right now), and the selfie column is left out.
     */
    @Query(value = "select v.id as id, v.sessionId as sessionId, v.userId as userId, v.userName as userName, "
            + "v.loginTransactionId as loginTransactionId, v.latitude as latitude, v.longitude as longitude, "
            + "v.accuracyMeters as accuracyMeters, v.locationAddress as locationAddress, "
            + "(case when v.selfieImageUrl is null then false else true end) as hasSelfie, "
            + "v.deviceInfo as deviceInfo, v.ipAddress as ipAddress, v.status as status, "
            + "v.createdAt as createdAt, v.verifiedAt as verifiedAt, v.expiresAt as expiresAt "
            + "from AuthenticatorVerification v "
            + "where v.status = :status and v.expiresAt > :now "
            + "order by v.id desc")
    List<ActiveLoginRow> findAllActive(@Param("status") String status,
                                       @Param("now") LocalDateTime now);

    /** Ends every still-active session of a user (called on logout). */
    @Modifying
    @Transactional
    @Query("update AuthenticatorVerification v set v.status = :newStatus "
            + "where v.userId in :userIds and v.status = :status and v.expiresAt > :now")
    int endActiveSessions(@Param("userIds") Collection<String> userIds,
                          @Param("status") String status,
                          @Param("newStatus") String newStatus,
                          @Param("now") LocalDateTime now);

    /** Sessions past their expiry that never got a logout (tab closed, session timed out) → EXPIRED. */
    @Modifying
    @Transactional
    @Query("update AuthenticatorVerification v set v.status = 'EXPIRED' "
            + "where v.status in ('AUTHENTICATED', 'PENDING', 'SCANNED') and v.expiresAt <= :now")
    int expireOldSessions(@Param("now") LocalDateTime now);

    /** A user's mapped plant (sleeper_poi_ie_mapping -> vendor_plant) with the plant's fixed coordinates. */
    interface MappedPlantRow {
        Integer getUserId();
        String getProductType();
        String getPlantId();
        String getPlantName();
        String getCompanyName();
        Double getLatitude();
        Double getLongitude();
    }

    @Query(value = "SELECT DISTINCT m.ie_user_id AS userId, 'SLEEPER' AS productType, vp.plant_id AS plantId, vp.plant_name AS plantName, "
            + "vp.company_name AS companyName, vp.latitude AS latitude, vp.longitude AS longitude "
            + "FROM sleeper_poi_ie_mapping m "
            + "JOIN vendor_plant vp ON REPLACE(CONVERT(vp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci, ':', '') "
            + "                      = REPLACE(CONVERT(m.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci, ':', '') "
            + "WHERE m.ie_user_id IN (:userIds)", nativeQuery = true)
    List<MappedPlantRow> findMappedPlants(@Param("userIds") Collection<Integer> userIds);

    /** Rail pad: rail_poi_ie_mapping -> rail_vendor_plant (latitude/longitude). */
    @Query(value = "SELECT DISTINCT m.ie_user_id AS userId, 'RAIL_PAD' AS productType, vp.plant_id AS plantId, vp.plant_name AS plantName, "
            + "vp.company_name AS companyName, vp.latitude AS latitude, vp.longitude AS longitude "
            + "FROM rail_poi_ie_mapping m "
            + "JOIN rail_vendor_plant vp ON REPLACE(CONVERT(vp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci, ':', '') "
            + "                           = REPLACE(CONVERT(m.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci, ':', '') "
            + "WHERE m.ie_user_id IN (:userIds)", nativeQuery = true)
    List<MappedPlantRow> findMappedRailPadPlants(@Param("userIds") Collection<Integer> userIds);

    /** ERC: ie_poi_mapping (ie_user_id -> poi_code) -> pincode_poi_mapping (latitude/longitude). */
    @Query(value = "SELECT DISTINCT m.ie_user_id AS userId, 'ERC' AS productType, p.poi_code AS plantId, p.unit_name AS plantName, "
            + "p.company_name AS companyName, p.latitude AS latitude, p.longitude AS longitude "
            + "FROM ie_poi_mapping m "
            + "JOIN pincode_poi_mapping p ON CONVERT(p.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci "
            + "                            = CONVERT(m.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci "
            + "WHERE m.ie_user_id IN (:userIds) "
            // Process IEs are mapped to ERC units by employee code (poi_process_ie_mapping) —
            // the same mapping the Nearest Plant column uses, so both agree on the user's units.
            + "UNION "
            + "SELECT DISTINCT u.USERID AS userId, 'ERC' AS productType, p.poi_code AS plantId, p.unit_name AS plantName, "
            + "p.company_name AS companyName, p.latitude AS latitude, p.longitude AS longitude "
            + "FROM USER_MASTER u "
            + "JOIN poi_process_ie_mapping pm ON CONVERT(pm.employee_code USING utf8mb4) COLLATE utf8mb4_unicode_ci "
            + "                              = CONVERT(u.EMPLOYEE_CODE USING utf8mb4) COLLATE utf8mb4_unicode_ci "
            + "JOIN pincode_poi_mapping p ON CONVERT(p.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci "
            + "                            = CONVERT(pm.poi_code USING utf8mb4) COLLATE utf8mb4_unicode_ci "
            + "WHERE u.USERID IN (:userIds)", nativeQuery = true)
    List<MappedPlantRow> findMappedErcPlants(@Param("userIds") Collection<Integer> userIds);
}
