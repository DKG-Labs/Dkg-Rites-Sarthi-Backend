package com.sarthi.icphoto.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** The single inspection photo of an IC (all products), printed on page 2 of the IC above the IE signature. */
@Entity
@Table(name = "ic_inspection_photo", uniqueConstraints = @UniqueConstraint(name = "uk_ic_photo_ic", columnNames = "ic_number"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IcInspectionPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ic_number", nullable = false, length = 100)
    private String icNumber;

    /** ERC / RAILPAD / SLEEPER. */
    @Column(name = "product", nullable = false, length = 20)
    private String product;

    @Column(name = "call_no", length = 50)
    private String callNo;

    @Column(name = "image_name", nullable = false)
    private String imageName;

    @Column(name = "image_url", length = 1000)
    private String imageUrl;

    @Column(name = "remarks", nullable = false, length = 500)
    private String remarks;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "captured_at", length = 40)
    private String capturedAt;

    @Column(name = "uploaded_by", length = 100)
    private String uploadedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
