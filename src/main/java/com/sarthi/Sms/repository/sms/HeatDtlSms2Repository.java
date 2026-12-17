package com.sarthi.Sms.repository.sms;


import com.sarthi.Sms.entity.sms.HeatDtlSms2Entity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface HeatDtlSms2Repository extends JpaRepository<HeatDtlSms2Entity, String> {
        // @Query("SELECT h FROM HeatDtlSms2Entity h LEFT JOIN BloomDtlSms2Entity b ON h.heatNo = b.castNo WHERE b.castNo IS NULL ORDER BY h.createdAt DESC")
        // List<HeatDtlSms2Entity> findHeatDetailsNotInBloomDetails();
        @Query("""
    SELECT h
    FROM HeatDtlSms2Entity h
    JOIN DutyHeatSms2Entity d ON h.heatNo = d.dutyHeatRelationId.heatNo
    WHERE (h.heatStage <> 'Bloom Cutting'
       OR (h.heatStage = 'Bloom Cutting' AND d.dutyHeatRelationId.dutyId = :dutyId))
       AND (h.isDiverted = false OR d.dutyHeatRelationId.dutyId = :dutyId)
    ORDER BY h.createdAt DESC
""")
List<HeatDtlSms2Entity> findHeatDetailsNotInBloomDetails(
    @Param("dutyId") String dutyId
);

        /**
         * Shift Summary heats at this duty's SMS + organisation (s0 = this duty, s = duty the heat was worked in):
         * every heat of the same date + shift from any IE's duty, plus unfinished heats (not Complete / Diverted)
         * from any earlier duty. Shift dated before :recentFrom (2+ days old) → only this IE's own heats.
         */
        @Query("""
            SELECT h FROM HeatDtlSms2Entity h
            WHERE EXISTS (SELECT 1 FROM DutyHeatSms2Entity d, SmsDutyEntity s, SmsDutyEntity s0
                          WHERE s0.dutyId = :dutyId
                            AND d.dutyHeatRelationId.heatNo = h.heatNo
                            AND s.dutyId = d.dutyHeatRelationId.dutyId
                            AND s.sms = :sms
                            AND s.organisation = :organisation
                            AND (s0.date >= :recentFrom OR s.userId = s0.userId)
                            AND ((s.date = s0.date AND s.shift = s0.shift)
                                 OR ((h.heatStage IS NULL OR h.heatStage NOT IN ('Complete', 'Diverted'))
                                     AND h.isDiverted = false)))
            ORDER BY h.createdAt DESC
            """)
        List<HeatDtlSms2Entity> findShiftSummaryHeats(@Param("dutyId") String dutyId,
                                                     @Param("sms") String sms,
                                                     @Param("organisation") String organisation,
                                                     @Param("recentFrom") LocalDate recentFrom);

        Optional<HeatDtlSms2Entity> findByHeatNo(String heatNo);
}
