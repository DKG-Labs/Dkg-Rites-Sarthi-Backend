package com.sarthi.Sms.repository.sms;


import com.sarthi.Sms.entity.sms.DutyHeatRelationIdSms2;
import com.sarthi.Sms.entity.sms.DutyHeatSms2Entity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface DutyHeatSms2Repository extends JpaRepository<DutyHeatSms2Entity, DutyHeatRelationIdSms2> {
    @Modifying
    @Query("DELETE FROM DutyHeatSms2Entity d WHERE d.dutyHeatRelationId.heatNo = :heatNo")
    void deleteByHeatNo(@Param("heatNo") String heatNo);

    /** Heats worked in a duty (No Casting is not allowed once there is one). */
    long countByDutyHeatRelationIdDutyId(String dutyId);

    /** Heats (of the given list) worked in a duty of an IE other than :userId – their filled fields are locked. */
    @Query("""
        SELECT DISTINCT d.dutyHeatRelationId.heatNo FROM DutyHeatSms2Entity d, SmsDutyEntity s
        WHERE s.dutyId = d.dutyHeatRelationId.dutyId
          AND d.dutyHeatRelationId.heatNo IN :heatNos
          AND s.userId <> :userId
        """)
    List<String> findHeatsWorkedByOtherIe(@Param("heatNos") Collection<String> heatNos, @Param("userId") Integer userId);
}
