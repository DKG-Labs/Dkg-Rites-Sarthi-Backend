package com.sarthi.util;

import com.sarthi.dto.ImageCaptureDto;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** IE remark per inspection image: cleaning and matching of already-uploaded images (shared by all products). */
public final class ImageRemarks {

    public static final int MAX_LENGTH = 200;
    private static final String PROXY_PREFIX = "/api/images/";

    private ImageRemarks() {
    }

    /** Trimmed remark, at most 200 characters; null when blank. */
    public static String clean(String remark) {
        if (remark == null || remark.isBlank()) return null;
        String text = remark.trim();
        return text.length() > MAX_LENGTH ? text.substring(0, MAX_LENGTH) : text;
    }

    /** Remarks sent for images already uploaded (proxy URL /api/images/{name}), keyed by image name. */
    public static Map<String, String> byExistingName(List<ImageCaptureDto> images) {
        Map<String, String> remarks = new HashMap<>();
        if (images == null) return remarks;
        for (ImageCaptureDto dto : images) {
            String data = dto == null ? null : dto.getBase64Data();
            if (data != null && data.startsWith(PROXY_PREFIX)) {
                remarks.put(data.substring(PROXY_PREFIX.length()), clean(dto.getRemarks()));
            }
        }
        return remarks;
    }
}
