package com.sarthi.itpobservation.repository;

import com.sarthi.itpobservation.entity.ItpObservationOverride;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ItpObservationOverrideRepository extends JpaRepository<ItpObservationOverride, Long> {

    List<ItpObservationOverride> findByCallNoAndStage(String callNo, String stage);

    Optional<ItpObservationOverride> findByCallNoAndStageAndRowKey(String callNo, String stage, String rowKey);
}
