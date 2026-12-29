package com.sarthi.SRailPad.calibration.repository;

import com.sarthi.SRailPad.calibration.entity.RailCalibrationRegister;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface RailCalibrationRegisterRepository extends JpaRepository<RailCalibrationRegister, Long> {

    /** Registers of any of the plant id spellings (calls may carry the id with or without a leading ':'). */
    @EntityGraph(attributePaths = "items")
    List<RailCalibrationRegister> findByPlantIdIn(Collection<String> plantIds);
}
