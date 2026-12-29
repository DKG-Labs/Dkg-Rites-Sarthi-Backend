package com.sarthi.SRailPad.calibration.repository;

import com.sarthi.SRailPad.calibration.entity.RailCalibrationHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RailCalibrationHistoryRepository extends JpaRepository<RailCalibrationHistory, Long> {
}
