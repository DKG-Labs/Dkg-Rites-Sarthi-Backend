package com.sarthi.dto;

import lombok.Data;

@Data
public class ImageCaptureDto {
    private String base64Data;
    private Double latitude;
    private Double longitude;
    private String timestamp;
    private String preview;
    private String url;
    private String photoUrl;
    /** IE remark for this image (max 200 characters). */
    private String remarks;
}
