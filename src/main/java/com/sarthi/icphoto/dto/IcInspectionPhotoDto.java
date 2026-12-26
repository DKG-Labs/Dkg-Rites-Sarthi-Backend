package com.sarthi.icphoto.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * IC inspection photo. On save, base64Data carries a new image (data URL); when it is blank the stored image is
 * kept and only remark / location are updated. imageUrl in responses is the proxy path /api/images/{name}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IcInspectionPhotoDto {
    private String icNumber;
    private String product;
    private String callNo;
    private String base64Data;
    private String imageUrl;
    private String remarks;
    private Double latitude;
    private Double longitude;
    private String capturedAt;
    private String uploadedBy;
    private String updatedAt;
}
