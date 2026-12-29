package com.sarthi.SRailPad.calibration.service;

import com.sarthi.SRailPad.calibration.dto.RailCalibrationDtos.FileContentDto;
import com.sarthi.SRailPad.calibration.dto.RailCalibrationDtos.RegisterDto;
import com.sarthi.SRailPad.calibration.dto.RailCalibrationDtos.UploadedFileDto;
import org.springframework.web.multipart.MultipartFile;

public interface RailCalibrationService {

    /**
     * Stores a calibration file in Azure Blob under the plant's folder (vendor of that plant only) and returns its
     * blob name, which the vendor then sends in the register. Combined certificates: PDF / ZIP up to 10 MB;
     * item file: PDF up to 2 MB.
     */
    UploadedFileDto upload(String plantId, MultipartFile file, boolean combined);

    /**
     * A file of the plant's saved register (combined certificates or an item PDF), for anyone who may read the
     * register. Only paths stored in that register are served.
     */
    FileContentDto getFile(String plantId, String path);

    /**
     * Calibration register of a Rail Pad plant, or null when nothing is registered yet. Any logged-in user may read;
     * a Rail Pad vendor only their own plants. The plant id is matched with and without a leading ':'.
     */
    RegisterDto getByPlant(String plantId);

    /**
     * Creates / updates the plant's register (vendor of that plant only). Items are matched by name: new ones are
     * added, changed ones updated, missing ones removed; every change is written to the history table. File paths
     * must be blobs uploaded for this plant.
     */
    RegisterDto save(RegisterDto request);
}
