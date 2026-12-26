package com.sarthi.icphoto.repository;

import com.sarthi.icphoto.entity.IcInspectionPhoto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IcInspectionPhotoRepository extends JpaRepository<IcInspectionPhoto, Long> {

    Optional<IcInspectionPhoto> findByIcNumber(String icNumber);
}
