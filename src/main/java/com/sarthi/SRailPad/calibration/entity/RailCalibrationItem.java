package com.sarthi.SRailPad.calibration.entity;

import com.sarthi.entity.BaseAuditEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDate;

/**
 * One document / instrument / gauge of a Rail Pad plant's calibration register. For documents and the gauge the
 * serial no. is the document no., the lab is the approving authority and the dates are issue / validity dates.
 */
@Entity
@Table(name = "rail_calibration_item")
@Data
@EqualsAndHashCode(callSuper = true, exclude = "register")
@ToString(exclude = "register")
public class RailCalibrationItem extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "register_id", nullable = false)
    private RailCalibrationRegister register;

    @Column(name = "sr_no", nullable = false)
    private Integer srNo;

    @Column(name = "category", nullable = false, length = 20)
    private String category;

    @Column(name = "item_name", nullable = false, length = 255)
    private String itemName;

    @Column(name = "additional_item", nullable = false)
    private boolean additionalItem;

    @Column(name = "used_for_process", nullable = false)
    private boolean usedForProcess = true;

    @Column(name = "used_for_final", nullable = false)
    private boolean usedForFinal = true;

    @Column(name = "make_model", length = 150)
    private String makeModel;

    @Column(name = "capacity_range", length = 100)
    private String capacityRange;

    @Column(name = "serial_number", length = 100)
    private String serialNumber;

    @Column(name = "certifying_lab_name", length = 150)
    private String certifyingLabName;

    @Column(name = "calibration_certificate_no", length = 100)
    private String calibrationCertificateNo;

    @Column(name = "calibration_date")
    private LocalDate calibrationDate;

    @Column(name = "calibration_due_date")
    private LocalDate calibrationDueDate;

    @Column(name = "master_equip_details", length = 255)
    private String masterEquipDetails;

    @Column(name = "master_equip_nabl_details", length = 255)
    private String masterEquipNablDetails;

    @Column(name = "notification_days", nullable = false)
    private Integer notificationDays = 30;

    /** Blob name of the item's optional PDF in the sarthi-calibration-docs container (railpad/ folder). */
    @Column(name = "item_certificate_file_path", length = 500)
    private String itemCertificateFilePath;

    @Column(name = "item_certificate_file_name", length = 255)
    private String itemCertificateFileName;
}
