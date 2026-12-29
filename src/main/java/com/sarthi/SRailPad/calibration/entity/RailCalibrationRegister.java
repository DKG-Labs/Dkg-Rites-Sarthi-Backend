package com.sarthi.SRailPad.calibration.entity;

import com.sarthi.entity.BaseAuditEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

/** One Rail Pad plant's calibration register (combined certificate file + its items). */
@Entity
@Table(name = "rail_calibration_register")
@Data
@EqualsAndHashCode(callSuper = true, exclude = "items")
@ToString(exclude = "items")
public class RailCalibrationRegister extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "plant_id", nullable = false, length = 100, unique = true)
    private String plantId;

    @Column(name = "vendor_code", nullable = false, length = 100)
    private String vendorCode;

    /** Blob name of the combined certificates file in the sarthi-calibration-docs container (railpad/ folder). */
    @Column(name = "certificate_file_path", length = 500)
    private String certificateFilePath;

    @Column(name = "certificate_file_name", length = 255)
    private String certificateFileName;

    @OneToMany(mappedBy = "register", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("srNo ASC")
    private List<RailCalibrationItem> items = new ArrayList<>();
}
