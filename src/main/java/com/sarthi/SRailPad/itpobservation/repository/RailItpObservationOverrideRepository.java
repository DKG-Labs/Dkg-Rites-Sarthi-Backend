package com.sarthi.SRailPad.itpobservation.repository;

import com.sarthi.SRailPad.itpobservation.entity.RailItpObservationOverride;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RailItpObservationOverrideRepository extends JpaRepository<RailItpObservationOverride, Long> {

    List<RailItpObservationOverride> findByCallNo(String callNo);

    Optional<RailItpObservationOverride> findByCallNoAndRowKey(String callNo, String rowKey);
}
