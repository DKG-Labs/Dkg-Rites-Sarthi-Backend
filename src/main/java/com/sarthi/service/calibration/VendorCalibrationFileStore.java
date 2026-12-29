package com.sarthi.service.calibration;

import com.sarthi.Sleeper.repository.VendorPlantRepository;
import com.sarthi.service.AzureBlobStorageService;
import com.sarthi.util.CalibrationStorage;
import com.sarthi.util.CalibrationStorage.Product;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;

/**
 * ERC / Sleeper calibration files (vendor_calibration_header / _details) in Azure Blob: container
 * sarthi-calibration-docs, folders "erc/vendor/{vendorCode}/" and "sleeper/plant/{plantId}/". The DB columns keep the
 * blob name. The API contract is unchanged: screens still send and receive base64 data URLs — this class converts.
 * Values that are not data URLs / blob names (older rows, external URLs) are passed through untouched.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VendorCalibrationFileStore {

    private static final String DATA_PREFIX = "data:";

    private final AzureBlobStorageService storage;
    private final VendorPlantRepository sleeperPlantRepository;

    /** Sleeper records are keyed by a sleeper plant id (vendor_plant); everything else is an ERC vendor code. */
    public Product productOf(String vendorCode) {
        String code = vendorCode == null ? "" : vendorCode.trim();
        return !code.isEmpty() && sleeperPlantRepository.findByPlantId(code).isPresent() ? Product.SLEEPER : Product.ERC;
    }

    /**
     * Stores a base64 data URL in Blob and returns its blob name; any other value is returned as is.
     * {@code kind} is the sub-folder ("combined" / "items"). The blob is named by the content's SHA-256, so the
     * screens re-sending an unchanged file (they get files back as data URLs) never creates a duplicate blob.
     */
    public String store(String vendorCode, String value, String kind) {
        if (value == null || !value.startsWith(DATA_PREFIX)) return value;
        int comma = value.indexOf(',');
        if (comma < 0) return value;
        String mime = value.substring(DATA_PREFIX.length(), value.indexOf(';') > 0 ? value.indexOf(';') : comma);
        byte[] bytes = Base64.getDecoder().decode(value.substring(comma + 1).trim());
        String blobName = folder(vendorCode) + kind + "/" + sha256(bytes) + extension(mime);
        storage.uploadRawBytes(bytes, blobName, CalibrationStorage.CONTAINER, mime.isBlank() ? "application/octet-stream" : mime);
        return blobName;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    /** True when the stored value is a blob of this store (erc/… or sleeper/…). */
    public boolean isBlobName(String value) {
        return value != null && (value.startsWith(Product.ERC.folder() + "/") || value.startsWith(Product.SLEEPER.folder() + "/"));
    }

    /**
     * Stored value → what the screens expect: blob names become base64 data URLs (downloaded once per {@code cache}),
     * other values are returned unchanged. A missing blob gives null rather than failing the whole list.
     */
    public String resolve(String stored, Map<String, String> cache) {
        if (!isBlobName(stored)) return stored;
        return cache.computeIfAbsent(stored, this::toDataUrl);
    }

    private String toDataUrl(String blobName) {
        try {
            byte[] bytes = storage.downloadFileFromContainer(blobName, CalibrationStorage.CONTAINER);
            if (bytes == null || bytes.length == 0) return null;
            return DATA_PREFIX + mimeOf(blobName) + ";base64," + Base64.getEncoder().encodeToString(bytes);
        } catch (RuntimeException e) {
            log.warn("Calibration file {} could not be read from Blob: {}", blobName, e.getMessage());
            return null;
        }
    }

    private String folder(String vendorCode) {
        Product product = productOf(vendorCode);
        return product == Product.SLEEPER ? product.plantFolder(vendorCode) : product.vendorFolder(vendorCode);
    }

    private static String extension(String mime) {
        if (mime.contains("pdf")) return ".pdf";
        if (mime.contains("zip")) return ".zip";
        if (mime.contains("png")) return ".png";
        if (mime.contains("jpeg") || mime.contains("jpg")) return ".jpg";
        return ".bin";
    }

    private static String mimeOf(String blobName) {
        String name = blobName.toLowerCase();
        if (name.endsWith(".pdf")) return "application/pdf";
        if (name.endsWith(".zip")) return "application/zip";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".jpg")) return "image/jpeg";
        return "application/octet-stream";
    }
}
