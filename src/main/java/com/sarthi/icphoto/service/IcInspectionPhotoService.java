package com.sarthi.icphoto.service;

import com.sarthi.icphoto.dto.IcInspectionPhotoDto;

/** One inspection photo per IC (ERC / Rail Pad / Sleeper), required before E-SIGN IC. */
public interface IcInspectionPhotoService {

    /** The IC's photo, or null when none is saved yet. */
    IcInspectionPhotoDto getByIcNumber(String icNumber);

    /** Saves / replaces the IC's photo (new image when base64Data is given) with remark and location. IE roles only. */
    IcInspectionPhotoDto save(IcInspectionPhotoDto request);
}
