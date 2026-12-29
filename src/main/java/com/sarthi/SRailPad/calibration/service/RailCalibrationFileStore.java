package com.sarthi.SRailPad.calibration.service;

import com.sarthi.SRailPad.calibration.dto.RailCalibrationDtos.FileContentDto;
import com.sarthi.SRailPad.calibration.dto.RailCalibrationDtos.UploadedFileDto;
import com.sarthi.constant.AppConstant;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import com.sarthi.service.AzureBlobStorageService;
import com.sarthi.util.CalibrationStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Locale;
import java.util.UUID;

/**
 * Rail Pad calibration files in the shared calibration container (CalibrationStorage), folder
 * "railpad/plant/{plant}/{combined|items}/{uuid}_{name}", so a register can only point at files uploaded for its own plant.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class RailCalibrationFileStore {

    private static final String CONTAINER = CalibrationStorage.CONTAINER;
    private static final long MAX_COMBINED_BYTES = 10L * 1024 * 1024;
    private static final long MAX_ITEM_BYTES = 2L * 1024 * 1024;

    private final AzureBlobStorageService storage;

    /** Checks type (by extension and content) and size, then uploads; returns the blob name. */
    UploadedFileDto upload(String plantId, MultipartFile file, boolean combined) {
        if (file == null || file.isEmpty()) throw invalid("Choose a file to upload");
        String name = safeName(file.getOriginalFilename());
        boolean isZip = name.toLowerCase(Locale.ROOT).endsWith(".zip");
        if (!name.toLowerCase(Locale.ROOT).endsWith(".pdf") && !(combined && isZip)) {
            throw invalid(combined ? "Combined certificates must be a PDF or ZIP file" : "Item file must be a PDF");
        }
        long max = combined ? MAX_COMBINED_BYTES : MAX_ITEM_BYTES;
        if (file.getSize() > max) throw invalid("File must be " + (max / (1024 * 1024)) + " MB or smaller");

        byte[] bytes = bytesOf(file);
        if (!hasSignature(bytes, isZip)) throw invalid("The file is not a valid " + (isZip ? "ZIP" : "PDF"));
        String blobName = folder(plantId) + (combined ? "combined/" : "items/") + UUID.randomUUID() + "_" + name;
        storage.uploadRawBytes(bytes, blobName, CONTAINER, isZip ? "application/zip" : "application/pdf");
        log.info("Rail Pad calibration file uploaded for plant {}: {}", plantId, blobName);
        return new UploadedFileDto(blobName, name);
    }

    FileContentDto download(String path, String fileName) {
        byte[] bytes = storage.downloadFileFromContainer(path, CONTAINER);
        if (bytes == null || bytes.length == 0) throw invalid("The file could not be found in storage");
        boolean isZip = path.toLowerCase(Locale.ROOT).endsWith(".zip");
        return new FileContentDto(bytes, isZip ? "application/zip" : "application/pdf",
                fileName != null ? fileName : path.substring(path.lastIndexOf('/') + 1));
    }

    /** True when the path is a blob of this plant's folder (blank paths are allowed: no file). */
    boolean belongsTo(String plantId, String path) {
        return path == null || path.isBlank() || path.startsWith(folder(plantId));
    }

    private static String folder(String plantId) {
        return CalibrationStorage.Product.RAILPAD.plantFolder(plantId);
    }

    private static String safeName(String original) {
        String name = original == null || original.isBlank() ? "file" : original.trim();
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        return name.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    // %PDF for PDF, PK for ZIP
    private static boolean hasSignature(byte[] b, boolean isZip) {
        if (isZip) return b.length > 3 && b[0] == 'P' && b[1] == 'K';
        return b.length > 4 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F';
    }

    private static byte[] bytesOf(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw invalid("The file could not be read. Please try again");
        }
    }

    private static InvalidInputException invalid(String msg) {
        return new InvalidInputException(new ErrorDetails(AppConstant.INVALID_INPUT,
                AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION, msg));
    }
}
