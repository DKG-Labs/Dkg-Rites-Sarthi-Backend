package com.sarthi.Sleeper.repository.FInalCallRepo;

import com.sarthi.Sleeper.entity.FInalCall.SleeperFinalResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

@Repository
public interface SleeperFinalResultRepository extends JpaRepository<SleeperFinalResult, Long> {

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"batchResults"})
    Optional<SleeperFinalResult> findByCallNumber(String callNumber);

    @Query("""
        SELECT COALESCE(SUM(s.totalOfferedQuantity), 0)
        FROM SleeperFinalResult s
        WHERE s.poNo = :poNo 
          AND s.srNo = :srNo
          AND (:callNumber IS NULL OR s.callNumber <> :callNumber)
    """)
    BigDecimal getCumulativeOfferedQty(
        @Param("poNo") String poNo,
        @Param("srNo") String srNo,
        @Param("callNumber") String callNumber
    );

    /** IE-accepted qty (Nos.) for one call; null when the IE has not saved a final result yet. */
    @Query("""
        SELECT SUM(s.totalAccepted)
        FROM SleeperFinalResult s
        WHERE TRIM(s.callNumber) = TRIM(:callNumber)
    """)
    BigDecimal sumAcceptedByCallNumber(@Param("callNumber") String callNumber);

    /** IE-accepted qty in sets for one call (falls back to total_accepted); null when no final result exists. */
    @Query("""
        SELECT SUM(COALESCE(s.acceptedSetsQuantity, s.totalAccepted))
        FROM SleeperFinalResult s
        WHERE TRIM(s.callNumber) = TRIM(:callNumber)
    """)
    BigDecimal sumAcceptedSetsByCallNumber(@Param("callNumber") String callNumber);

    @Query("""
        SELECT COALESCE(SUM(s.totalAccepted), 0)
        FROM SleeperFinalResult s
        WHERE s.poNo = :poNo
          AND s.srNo = :srNo
          AND (:callNumber IS NULL OR s.callNumber <> :callNumber)
    """)
    BigDecimal getCumulativePassedQty(
        @Param("poNo") String poNo,
        @Param("srNo") String srNo,
        @Param("callNumber") String callNumber
    );

    @Query("""
        SELECT COALESCE(SUM(s.totalRejected), 0)
        FROM SleeperFinalResult s
        WHERE s.poNo = :poNo 
          AND s.srNo = :srNo
          AND (:callNumber IS NULL OR s.callNumber <> :callNumber)
    """)
    BigDecimal getCumulativeRejectedQty(
        @Param("poNo") String poNo,
        @Param("srNo") String srNo,
        @Param("callNumber") String callNumber
    );

    @Query(value = """
        SELECT 
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) != 'set' 
                AND LOWER(COALESCE(sfr.sleeper_type, '')) NOT LIKE '%turnout%' 
                AND LOWER(COALESCE(sfr.sleeper_type, '')) NOT LIKE '%set%' 
                AND LOWER(COALESCE(sfr.sleeper_type, '')) NOT LIKE '%pnc%' 
                AND LOWER(COALESCE(sfr.sleeper_type, '')) NOT LIKE '%rt-9790%' 
                AND LOWER(COALESCE(sfr.sleeper_type, '')) NOT LIKE '%rt-4218%' 
                AND LOWER(COALESCE(sfr.sleeper_type, '')) NOT LIKE '%rt-4865%' 
                THEN sfr.total_accepted ELSE 0 END), 0) AS final_accepted_nos,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) = 'set' 
                OR LOWER(COALESCE(sfr.sleeper_type, '')) LIKE '%turnout%' 
                OR LOWER(COALESCE(sfr.sleeper_type, '')) LIKE '%set%' 
                OR LOWER(COALESCE(sfr.sleeper_type, '')) LIKE '%pnc%' 
                OR LOWER(COALESCE(sfr.sleeper_type, '')) LIKE '%rt-9790%' 
                OR LOWER(COALESCE(sfr.sleeper_type, '')) LIKE '%rt-4218%' 
                OR LOWER(COALESCE(sfr.sleeper_type, '')) LIKE '%rt-4865%' 
                THEN sfr.total_accepted ELSE 0 END), 0) AS final_accepted_set,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) != 'set' 
                AND LOWER(COALESCE(sfr.sleeper_type, '')) NOT LIKE '%turnout%' 
                AND LOWER(COALESCE(sfr.sleeper_type, '')) NOT LIKE '%set%' 
                AND LOWER(COALESCE(sfr.sleeper_type, '')) NOT LIKE '%pnc%' 
                AND LOWER(COALESCE(sfr.sleeper_type, '')) NOT LIKE '%rt-9790%' 
                AND LOWER(COALESCE(sfr.sleeper_type, '')) NOT LIKE '%rt-4218%' 
                AND LOWER(COALESCE(sfr.sleeper_type, '')) NOT LIKE '%rt-4865%' 
                THEN sfr.total_rejected ELSE 0 END), 0) AS final_rejected_nos,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) = 'set' 
                OR LOWER(COALESCE(sfr.sleeper_type, '')) LIKE '%turnout%' 
                OR LOWER(COALESCE(sfr.sleeper_type, '')) LIKE '%set%' 
                OR LOWER(COALESCE(sfr.sleeper_type, '')) LIKE '%pnc%' 
                OR LOWER(COALESCE(sfr.sleeper_type, '')) LIKE '%rt-9790%' 
                OR LOWER(COALESCE(sfr.sleeper_type, '')) LIKE '%rt-4218%' 
                OR LOWER(COALESCE(sfr.sleeper_type, '')) LIKE '%rt-4865%' 
                THEN sfr.total_rejected ELSE 0 END), 0) AS final_rejected_set
        FROM sleeper_final_result sfr
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON CONVERT(TRIM(sfr.call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(TRIM(latest.request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        INNER JOIN sleeper_workflow_transaction swt ON latest.request_id = swt.request_id AND latest.max_id = swt.workflow_transition_id
        LEFT JOIN sleeper_inspection_call sic ON CONVERT(TRIM(sfr.call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(TRIM(sic.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN po_header ph ON (CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(SUBSTRING_INDEX(sic.po_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_item pi ON pi.po_header_id = ph.id AND (
            CONVERT(pi.item_sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci 
            OR CONVERT(pi.item_sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(SUBSTRING_INDEX(sic.sr_no, '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        )
        WHERE swt.workflow_id = 2
          AND UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS'
        AND (
            sic.plant_id IN (:plantIds) 
            OR REPLACE(COALESCE(sic.plant_id, ''), ':', '') IN (:plantIds) 
            OR sfr.plant_id IN (:plantIds) 
            OR REPLACE(COALESCE(sfr.plant_id, ''), ':', '') IN (:plantIds) 
            OR swt.plant_id IN (:plantIds)
            OR REPLACE(COALESCE(swt.plant_id, ''), ':', '') IN (:plantIds)
        )
    """, nativeQuery = true)
    java.util.List<Object[]> getSleeperFinalSummaryByPlantIds(@Param("plantIds") java.util.Collection<String> plantIds);

    @Query(value = """
        SELECT 
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) NOT IN ('set', 'sets')
                THEN sfr.total_accepted ELSE 0 END), 0) AS final_accepted_nos,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) IN ('set', 'sets')
                THEN COALESCE(sfr.accepted_sets_quantity, sfr.total_accepted) ELSE 0 END), 0) AS final_accepted_set,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) NOT IN ('set', 'sets')
                THEN sfr.total_rejected ELSE 0 END), 0) AS final_rejected_nos,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) IN ('set', 'sets')
                THEN COALESCE(sfr.rejected_sets_quantity, sfr.total_rejected) ELSE 0 END), 0) AS final_rejected_set,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) NOT IN ('set', 'sets')
                THEN sfr.total_offered_quantity ELSE 0 END), 0) AS total_offered_nos,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) IN ('set', 'sets')
                THEN COALESCE(sfr.offered_sets_quantity, sfr.total_offered_quantity) ELSE 0 END), 0) AS total_offered_set
        FROM sleeper_final_result sfr
        INNER JOIN (
            SELECT request_id, MAX(workflow_transition_id) AS max_id
            FROM sleeper_workflow_transaction
            WHERE workflow_id = 2
            GROUP BY request_id
        ) latest ON CONVERT(TRIM(sfr.call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(TRIM(latest.request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        INNER JOIN sleeper_workflow_transaction swt ON latest.request_id = swt.request_id AND latest.max_id = swt.workflow_transition_id
        LEFT JOIN sleeper_inspection_call sic ON CONVERT(TRIM(sfr.call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(TRIM(sic.call_no) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN po_header ph ON (CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR CONVERT(ph.po_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(SUBSTRING_INDEX(sic.po_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN vendor_plant vp ON (CONVERT(vp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR CONVERT(vp.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(sic.plant_id, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_item pi ON pi.po_header_id = ph.id AND (
            CONVERT(pi.item_sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(sic.sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci 
            OR CONVERT(pi.item_sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(SUBSTRING_INDEX(sic.sr_no, '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        )
        WHERE swt.workflow_id = 2
          AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
    """, nativeQuery = true)
    java.util.List<Object[]> getAllSleeperFinalSummary();

        /**
     * Final accepted quantity per PO for Sleeper ICs issued between the dates: same calls, same quantities and
     * same IC date as getSleeperFinalSummaryFiltered (the Final Accepted card), grouped by PO and unit
     * ('set' or 'nos'), so the PO Issued list adds up to the card.
     */
    @Query(value = """
        SELECT SUBSTRING_INDEX(TRIM(sic.po_no), '/', 1) AS po_no,
               CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) IN ('set', 'sets') THEN 'set' ELSE 'nos' END AS uom,
               COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) IN ('set', 'sets')
                   THEN COALESCE(sfr.accepted_sets_quantity, sfr.total_accepted) ELSE sfr.total_accepted END), 0) AS accepted
        FROM (
            SELECT sf.call_key AS call_key,
                   sf.plant_id AS plant_id,
                   sf.created_at AS created_at,
                   sf.total_accepted AS total_accepted,
                   sf.accepted_sets_quantity AS accepted_sets_quantity,
                   sf.total_rejected AS total_rejected,
                   sf.rejected_sets_quantity AS rejected_sets_quantity,
                   sf.total_offered_quantity AS total_offered_quantity,
                   sf.offered_sets_quantity AS offered_sets_quantity,
                   swt.created_date AS swt_created,
                   swt.plant_id AS swt_plant_id
            FROM (
                SELECT CONVERT(TRIM(call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_key,
                       MIN(plant_id) AS plant_id,
                       MIN(created_at) AS created_at,
                       SUM(total_accepted) AS total_accepted,
                       SUM(accepted_sets_quantity) AS accepted_sets_quantity,
                       SUM(total_rejected) AS total_rejected,
                       SUM(rejected_sets_quantity) AS rejected_sets_quantity,
                       SUM(total_offered_quantity) AS total_offered_quantity,
                       SUM(offered_sets_quantity) AS offered_sets_quantity
                FROM sleeper_final_result
                GROUP BY CONVERT(TRIM(call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            ) sf
            INNER JOIN (
                SELECT CONVERT(TRIM(request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_key, MAX(workflow_transition_id) AS max_id
                FROM sleeper_workflow_transaction
                WHERE workflow_id = 2
                GROUP BY CONVERT(TRIM(request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            ) latest ON latest.call_key = sf.call_key
            INNER JOIN sleeper_workflow_transaction swt ON swt.workflow_transition_id = latest.max_id
            WHERE swt.workflow_id = 2
              AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
        ) sfr
        -- Base tables are joined directly with their indexed column left bare; the collation conversion
        -- is applied only on the already-computed (sfr/sic) side so the indexes can be used.
        LEFT JOIN sleeper_inspection_call sic ON sic.call_no = sfr.call_key
        LEFT JOIN po_header ph ON ph.po_no = CONVERT(SUBSTRING_INDEX(sic.po_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN vendor_plant vp ON (vp.plant_id = CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR vp.plant_id = CONVERT(REPLACE(sic.plant_id, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_item pi ON pi.po_header_id = ph.id AND (
            pi.item_sr_no = CONVERT(sic.sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR pi.item_sr_no = CONVERT(SUBSTRING_INDEX(sic.sr_no, '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        )
        LEFT JOIN (
            SELECT CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_no, MIN(certificate_no) AS cert_no, MIN(created_on) AS created_on
            FROM sleeper_inspection_complete_details
            GROUP BY CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        ) sicd ON sicd.call_no = sfr.call_key
        LEFT JOIN (
            SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt
            FROM sleeper_final_ic_edit
            GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        ) sfied ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.cert_no, sfr.call_key)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE sic.po_no IS NOT NULL AND TRIM(sic.po_no) <> ''
          AND (:startDate IS NULL OR :startDate = '' OR :endDate IS NULL OR :endDate = '' OR
               DATE(COALESCE(sfied.ic_dt, sicd.created_on, sfr.swt_created, sfr.created_at)) BETWEEN :startDate AND :endDate)
        GROUP BY SUBSTRING_INDEX(TRIM(sic.po_no), '/', 1),
                 CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) IN ('set', 'sets') THEN 'set' ELSE 'nos' END
    """, nativeQuery = true)
    java.util.List<Object[]> sumFinalAcceptedByPoIssuedBetween(@Param("startDate") String startDate,
                                                               @Param("endDate") String endDate);

    @Query(value = """
        SELECT 
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) NOT IN ('set', 'sets')
                THEN sfr.total_accepted ELSE 0 END), 0) AS final_accepted_nos,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) IN ('set', 'sets')
                THEN COALESCE(sfr.accepted_sets_quantity, sfr.total_accepted) ELSE 0 END), 0) AS final_accepted_set,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) NOT IN ('set', 'sets')
                THEN sfr.total_rejected ELSE 0 END), 0) AS final_rejected_nos,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) IN ('set', 'sets')
                THEN COALESCE(sfr.rejected_sets_quantity, sfr.total_rejected) ELSE 0 END), 0) AS final_rejected_set,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) NOT IN ('set', 'sets')
                THEN sfr.total_offered_quantity ELSE 0 END), 0) AS total_offered_nos,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) IN ('set', 'sets')
                THEN COALESCE(sfr.offered_sets_quantity, sfr.total_offered_quantity) ELSE 0 END), 0) AS total_offered_set,
            COUNT(DISTINCT DATE(COALESCE(sfied.ic_dt, sicd.created_on, sfr.swt_created, sfr.created_at))) AS ic_days
        FROM (
            SELECT sf.call_key AS call_key,
                   sf.plant_id AS plant_id,
                   sf.created_at AS created_at,
                   sf.total_accepted AS total_accepted,
                   sf.accepted_sets_quantity AS accepted_sets_quantity,
                   sf.total_rejected AS total_rejected,
                   sf.rejected_sets_quantity AS rejected_sets_quantity,
                   sf.total_offered_quantity AS total_offered_quantity,
                   sf.offered_sets_quantity AS offered_sets_quantity,
                   swt.created_date AS swt_created,
                   swt.plant_id AS swt_plant_id
            FROM (
                SELECT CONVERT(TRIM(call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_key,
                       MIN(plant_id) AS plant_id,
                       MIN(created_at) AS created_at,
                       SUM(total_accepted) AS total_accepted,
                       SUM(accepted_sets_quantity) AS accepted_sets_quantity,
                       SUM(total_rejected) AS total_rejected,
                       SUM(rejected_sets_quantity) AS rejected_sets_quantity,
                       SUM(total_offered_quantity) AS total_offered_quantity,
                       SUM(offered_sets_quantity) AS offered_sets_quantity
                FROM sleeper_final_result
                GROUP BY CONVERT(TRIM(call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            ) sf
            INNER JOIN (
                SELECT CONVERT(TRIM(request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_key, MAX(workflow_transition_id) AS max_id
                FROM sleeper_workflow_transaction
                WHERE workflow_id = 2
                GROUP BY CONVERT(TRIM(request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            ) latest ON latest.call_key = sf.call_key
            INNER JOIN sleeper_workflow_transaction swt ON swt.workflow_transition_id = latest.max_id
            WHERE swt.workflow_id = 2
              AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
        ) sfr
        -- Base tables are joined directly with their indexed column left bare; the collation conversion
        -- is applied only on the already-computed (sfr/sic) side so the indexes can be used.
        LEFT JOIN sleeper_inspection_call sic ON sic.call_no = sfr.call_key
        LEFT JOIN po_header ph ON ph.po_no = CONVERT(SUBSTRING_INDEX(sic.po_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN vendor_plant vp ON (vp.plant_id = CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR vp.plant_id = CONVERT(REPLACE(sic.plant_id, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_item pi ON pi.po_header_id = ph.id AND (
            pi.item_sr_no = CONVERT(sic.sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR pi.item_sr_no = CONVERT(SUBSTRING_INDEX(sic.sr_no, '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        )
        LEFT JOIN (
            SELECT CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_no, MIN(certificate_no) AS cert_no, MIN(created_on) AS created_on
            FROM sleeper_inspection_complete_details
            GROUP BY CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        ) sicd ON sicd.call_no = sfr.call_key
        LEFT JOIN (
            SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt
            FROM sleeper_final_ic_edit
            GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        ) sfied ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.cert_no, sfr.call_key)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE 1 = 1
          AND (:vendorPlantCode IS NULL OR :vendorPlantCode = '' OR :vendorPlantCode = 'all' OR
               CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(sic.plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(sfr.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(sfr.plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(sfr.swt_plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(REPLACE(COALESCE(sfr.swt_plant_id, ''), ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(REPLACE(:vendorPlantCode, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(vp.company_name USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(vp.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               CONVERT(ph.vendor_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
               CONVERT(ph.firm_details USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE CONCAT('%', CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, '%') OR
               CONVERT(ph.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.vendor_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.vendor_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.firm_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(ph.firm_details, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(vp.company_name, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%') OR
               REPLACE(REPLACE(REPLACE(CONVERT(:vendorPlantCode USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', '') LIKE CONCAT('%', REPLACE(REPLACE(REPLACE(CONVERT(COALESCE(vp.company_name, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci, ' ', ''), '.', ''), '+', ''), '%'))
          AND (:zonalRailway IS NULL OR :zonalRailway = '' OR :zonalRailway = 'all' OR 
               UPPER(TRIM(CONVERT(COALESCE(ph.rly_short_name, ph.rly_cd, vp.zonal_railway, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)) = UPPER(TRIM(CONVERT(:zonalRailway USING utf8mb4) COLLATE utf8mb4_unicode_ci)))
          AND (:startDate IS NULL OR :startDate = '' OR :endDate IS NULL OR :endDate = '' OR 
               DATE(COALESCE(sfied.ic_dt, sicd.created_on, sfr.swt_created, sfr.created_at)) BETWEEN :startDate AND :endDate)
    """, nativeQuery = true)
    java.util.List<Object[]> getSleeperFinalSummaryFiltered(
            @Param("vendorPlantCode") String vendorPlantCode,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate
    );

    /** Same as getSleeperFinalSummaryFiltered, filtered by the vendor's plant ids (indexed) instead of the slow name matching. */
    @Query(value = """
        SELECT 
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) NOT IN ('set', 'sets')
                THEN sfr.total_accepted ELSE 0 END), 0) AS final_accepted_nos,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) IN ('set', 'sets')
                THEN COALESCE(sfr.accepted_sets_quantity, sfr.total_accepted) ELSE 0 END), 0) AS final_accepted_set,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) NOT IN ('set', 'sets')
                THEN sfr.total_rejected ELSE 0 END), 0) AS final_rejected_nos,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) IN ('set', 'sets')
                THEN COALESCE(sfr.rejected_sets_quantity, sfr.total_rejected) ELSE 0 END), 0) AS final_rejected_set,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) NOT IN ('set', 'sets')
                THEN sfr.total_offered_quantity ELSE 0 END), 0) AS total_offered_nos,
            COALESCE(SUM(CASE WHEN LOWER(TRIM(COALESCE(pi.uom, ''))) IN ('set', 'sets')
                THEN COALESCE(sfr.offered_sets_quantity, sfr.total_offered_quantity) ELSE 0 END), 0) AS total_offered_set,
            COUNT(DISTINCT DATE(COALESCE(sfied.ic_dt, sicd.created_on, sfr.swt_created, sfr.created_at))) AS ic_days
        FROM (
            SELECT sf.call_key AS call_key,
                   sf.plant_id AS plant_id,
                   sf.created_at AS created_at,
                   sf.total_accepted AS total_accepted,
                   sf.accepted_sets_quantity AS accepted_sets_quantity,
                   sf.total_rejected AS total_rejected,
                   sf.rejected_sets_quantity AS rejected_sets_quantity,
                   sf.total_offered_quantity AS total_offered_quantity,
                   sf.offered_sets_quantity AS offered_sets_quantity,
                   swt.created_date AS swt_created,
                   swt.plant_id AS swt_plant_id
            FROM (
                SELECT CONVERT(TRIM(call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_key,
                       MIN(plant_id) AS plant_id,
                       MIN(created_at) AS created_at,
                       SUM(total_accepted) AS total_accepted,
                       SUM(accepted_sets_quantity) AS accepted_sets_quantity,
                       SUM(total_rejected) AS total_rejected,
                       SUM(rejected_sets_quantity) AS rejected_sets_quantity,
                       SUM(total_offered_quantity) AS total_offered_quantity,
                       SUM(offered_sets_quantity) AS offered_sets_quantity
                FROM sleeper_final_result
                GROUP BY CONVERT(TRIM(call_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            ) sf
            INNER JOIN (
                SELECT CONVERT(TRIM(request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_key, MAX(workflow_transition_id) AS max_id
                FROM sleeper_workflow_transaction
                WHERE workflow_id = 2
                GROUP BY CONVERT(TRIM(request_id) USING utf8mb4) COLLATE utf8mb4_unicode_ci
            ) latest ON latest.call_key = sf.call_key
            INNER JOIN sleeper_workflow_transaction swt ON swt.workflow_transition_id = latest.max_id
            WHERE swt.workflow_id = 2
              AND (UPPER(COALESCE(swt.status, '')) = 'SEND_CALL_TO_IBS' OR UPPER(COALESCE(swt.action, '')) = 'SEND_CALL_TO_IBS')
        ) sfr
        -- Base tables are joined directly with their indexed column left bare; the collation conversion
        -- is applied only on the already-computed (sfr/sic) side so the indexes can be used.
        LEFT JOIN sleeper_inspection_call sic ON sic.call_no = sfr.call_key
        LEFT JOIN po_header ph ON ph.po_no = CONVERT(SUBSTRING_INDEX(sic.po_no, '/', 1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        LEFT JOIN vendor_plant vp ON (vp.plant_id = CONVERT(sic.plant_id USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR vp.plant_id = CONVERT(REPLACE(sic.plant_id, ':', '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)
        LEFT JOIN po_item pi ON pi.po_header_id = ph.id AND (
            pi.item_sr_no = CONVERT(sic.sr_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
            OR pi.item_sr_no = CONVERT(SUBSTRING_INDEX(sic.sr_no, '/', -1) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        )
        LEFT JOIN (
            SELECT CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci AS call_no, MIN(certificate_no) AS cert_no, MIN(created_on) AS created_on
            FROM sleeper_inspection_complete_details
            GROUP BY CONVERT(call_no USING utf8mb4) COLLATE utf8mb4_unicode_ci
        ) sicd ON sicd.call_no = sfr.call_key
        LEFT JOIN (
            SELECT CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS ic_no, MAX(created_at) AS ic_dt
            FROM sleeper_final_ic_edit
            GROUP BY CONVERT(TRIM(ic_number) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        ) sfied ON sfied.ic_no = CONVERT(TRIM(COALESCE(sicd.cert_no, sfr.call_key)) USING utf8mb4) COLLATE utf8mb4_unicode_ci
        WHERE 1 = 1
          AND sic.plant_id IN (:plantIds)
          AND (:zonalRailway IS NULL OR :zonalRailway = '' OR :zonalRailway = 'all' OR 
               UPPER(TRIM(CONVERT(COALESCE(ph.rly_short_name, ph.rly_cd, vp.zonal_railway, '') USING utf8mb4) COLLATE utf8mb4_unicode_ci)) = UPPER(TRIM(CONVERT(:zonalRailway USING utf8mb4) COLLATE utf8mb4_unicode_ci)))
          AND (:startDate IS NULL OR :startDate = '' OR :endDate IS NULL OR :endDate = '' OR 
               DATE(COALESCE(sfied.ic_dt, sicd.created_on, sfr.swt_created, sfr.created_at)) BETWEEN :startDate AND :endDate)
    """, nativeQuery = true)
    java.util.List<Object[]> getSleeperFinalSummaryByPlants(
            @Param("plantIds") java.util.Collection<String> plantIds,
            @Param("zonalRailway") String zonalRailway,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate
    );

    @Query(value = """
        SELECT 
            DATE_FORMAT(IFNULL(sfr.date_of_inspection, sfr.created_at), '%b-%y') AS Month_Year,
            YEAR(IFNULL(sfr.date_of_inspection, sfr.created_at)) AS Y,
            MONTH(IFNULL(sfr.date_of_inspection, sfr.created_at)) AS M,
            SUM(COALESCE(sfr.total_rejected, 0)) AS Total_Rejected,
            SUM(COALESCE(sfr.total_accepted, 0)) AS Total_Accepted,
            SUM(COALESCE(sfr.total_offered_quantity, 0)) AS Total_Offered
        FROM sleeper_final_result sfr
        WHERE IFNULL(sfr.date_of_inspection, sfr.created_at) BETWEEN :startDate AND :endDate
        GROUP BY Y, M, Month_Year
        ORDER BY Y ASC, M ASC
    """, nativeQuery = true)
    java.util.List<Object[]> findMonthlyFinalRejections(
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate);
}
