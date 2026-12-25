package com.sarthi.itpobservation.repository;

import com.sarthi.itpobservation.entity.ItpObservationHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItpObservationHistoryRepository extends JpaRepository<ItpObservationHistory, Long> {
}
