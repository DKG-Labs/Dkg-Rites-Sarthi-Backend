package com.sarthi.controller.certificate;

import com.sarthi.entity.certificate.CertificateStorage;
import com.sarthi.repository.certificate.CertificateStorageRepository;
import com.sarthi.service.AzureBlobStorageService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/certificate-storage")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class CertificateStorageController {

    private final AzureBlobStorageService azureBlobStorageService;
    private final CertificateStorageRepository certificateStorageRepository;
    private final org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    private java.time.LocalDate parseLocalDate(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return null;
        }
        String clean = dateStr.trim();
        if (clean.contains("T")) {
            clean = clean.split("T")[0];
        } else if (clean.contains(" ")) {
            clean = clean.split(" ")[0];
        }

        try {
            return java.time.LocalDate.parse(clean, java.time.format.DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (Exception ignored) {}

        try {
            return java.time.LocalDate.parse(clean, java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy"));
        } catch (Exception ignored) {}

        try {
            return java.time.LocalDate.parse(clean, java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        } catch (Exception ignored) {}

        try {
            return java.time.LocalDate.parse(clean, java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        } catch (Exception ignored) {}

        log.warn("Could not parse date string: {}", dateStr);
        return null;
    }

    private void syncIcDateToInspectionTables(String icNumber, java.time.LocalDate icDate) {
        if (icNumber == null || icNumber.trim().isEmpty() || icDate == null) {
            return;
        }

        String raw = icNumber.trim();
        String clean = raw.endsWith(".pdf") ? raw.substring(0, raw.length() - 4) : raw;

        String innerToken = clean;
        if (clean.contains("/")) {
            String[] parts = clean.split("/");
            if (parts.length >= 2 && !parts[1].trim().isEmpty()) {
                innerToken = parts[1].trim();
            }
        }

        java.sql.Timestamp timestamp = java.sql.Timestamp.valueOf(icDate.atStartOfDay());
        java.sql.Date sqlDate = java.sql.Date.valueOf(icDate);

        log.info("Syncing icDate {} to inspection tables for IC/Call: {} (clean: {}, token: {})",
                icDate, raw, clean, innerToken);

        updateSafely("UPDATE sleeper_final_ic_edit SET created_at = ? WHERE ic_number = ? OR ic_number = ? OR ic_number LIKE ? OR ic_number LIKE ?",
                timestamp, clean, innerToken, "%" + clean + "%", "%" + innerToken + "%");

        updateSafely("UPDATE railpad_final_ic_edit SET created_at = ? WHERE ic_number = ? OR ic_number = ? OR ic_number LIKE ? OR ic_number LIKE ?",
                timestamp, clean, innerToken, "%" + clean + "%", "%" + innerToken + "%");

        updateSafely("UPDATE railpad_process_ic_edit SET created_at = ? WHERE ic_number = ? OR ic_number = ? OR ic_number LIKE ? OR ic_number LIKE ?",
                timestamp, clean, innerToken, "%" + clean + "%", "%" + innerToken + "%");

        updateSafely("UPDATE final_ic_edit SET created_at = ? WHERE ic_number = ? OR ic_number = ? OR ic_number LIKE ? OR ic_number LIKE ?",
                timestamp, clean, innerToken, "%" + clean + "%", "%" + innerToken + "%");

        updateSafely("UPDATE process_ic_edit SET created_at = ? WHERE ic_number = ? OR ic_number = ? OR ic_number LIKE ? OR ic_number LIKE ?",
                timestamp, clean, innerToken, "%" + clean + "%", "%" + innerToken + "%");

        updateSafely("UPDATE rm_ic_edit SET created_at = ? WHERE ic_number = ? OR ic_number = ? OR ic_number LIKE ? OR ic_number LIKE ?",
                timestamp, clean, innerToken, "%" + clean + "%", "%" + innerToken + "%");

        updateSafely("UPDATE final_cumulative_results SET created_at = ?, date_of_inspection = ? WHERE inspection_call_no = ? OR inspection_call_no = ? OR inspection_call_no LIKE ? OR inspection_call_no LIKE ?",
                timestamp, sqlDate, clean, innerToken, "%" + clean + "%", "%" + innerToken + "%");

        updateSafely("UPDATE process_line_final_result SET created_at = ?, date_of_inspection = ? WHERE inspection_call_no = ? OR inspection_call_no = ? OR inspection_call_no LIKE ? OR inspection_call_no LIKE ?",
                timestamp, sqlDate, clean, innerToken, "%" + clean + "%", "%" + innerToken + "%");

        updateSafely("UPDATE rm_heat_final_result SET created_at = ?, date_of_inspection = ? WHERE inspection_call_no = ? OR inspection_call_no = ? OR inspection_call_no LIKE ? OR inspection_call_no LIKE ?",
                timestamp, sqlDate, clean, innerToken, "%" + clean + "%", "%" + innerToken + "%");

        updateSafely("UPDATE sleeper_inspection_complete_details SET created_on = ? WHERE call_no = ? OR call_no = ? OR certificate_no LIKE ? OR certificate_no LIKE ?",
                timestamp, clean, innerToken, "%" + clean + "%", "%" + innerToken + "%");

        updateSafely("UPDATE rail_inspection_complete_details SET created_on = ? WHERE call_no = ? OR call_no = ? OR certificate_no LIKE ? OR certificate_no LIKE ?",
                timestamp, clean, innerToken, "%" + clean + "%", "%" + innerToken + "%");

        updateSafely("UPDATE inspection_complete_details SET created_on = ? WHERE call_no = ? OR call_no = ? OR certificate_no LIKE ? OR certificate_no LIKE ?",
                timestamp, clean, innerToken, "%" + clean + "%", "%" + innerToken + "%");
    }

    private void updateSafely(String sql, Object... params) {
        try {
            int rows = jdbcTemplate.update(sql, params);
            if (rows > 0) {
                log.info("Successfully updated {} row(s) with SQL: {}", rows, sql.split("WHERE")[0]);
            }
        } catch (Exception e) {
            log.debug("Table/column update skipped or failed for SQL: {} - {}", sql, e.getMessage());
        }
    }

    /**
     * Upload an e-signed certificate PDF (Base64) to Azure Blob Storage and save metadata in DB.
     */
    @PostMapping("/upload")
    public ResponseEntity<?> uploadCertificate(@RequestBody Map<String, String> payload) {
        String icNumber = payload.get("icNumber");
        String base64Data = payload.get("signedData");
        String fileName = payload.get("fileName");
        String uploadedBy = payload.get("uploadedBy");
        String icDateStr = payload.get("icDate");

        if (icNumber == null || icNumber.trim().isEmpty() || base64Data == null || base64Data.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Missing required parameters: icNumber and signedData"
            ));
        }

        try {
            String targetFileName = fileName;
            if (targetFileName == null || targetFileName.trim().isEmpty()) {
                targetFileName = icNumber.replaceAll("[/\\\\?%*:|\"<>]", "_") + ".pdf";
            }

            // 1. Upload to Azure
            String blobUrl = azureBlobStorageService.uploadBase64File(base64Data, targetFileName);

            // 2. Save/Update mapping in Database
            CertificateStorage storage = certificateStorageRepository.findByIcNumber(icNumber.trim())
                    .orElse(new CertificateStorage());

            java.time.LocalDate parsedDate = parseLocalDate(icDateStr);

            storage.setIcNumber(icNumber.trim());
            storage.setBlobUrl(blobUrl);
            storage.setFileName(targetFileName);
            storage.setUploadedBy(uploadedBy != null ? uploadedBy : "Inspecting Engineer");
            storage.setUploadedAt(LocalDateTime.now());
            if (parsedDate != null) {
                storage.setIcDate(parsedDate);
            }

            certificateStorageRepository.save(storage);

            if (parsedDate != null) {
                syncIcDateToInspectionTables(icNumber, parsedDate);
            }

            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Certificate uploaded successfully to Azure and database",
                "icNumber", icNumber,
                "fileName", targetFileName,
                "url", blobUrl,
                "icDate", storage.getIcDate() != null ? storage.getIcDate().toString() : ""
            ));

        } catch (Exception e) {
            log.error("Failed to upload certificate for {}: {}", icNumber, e.getMessage(), e);
            return ResponseEntity.internalServerError().body(Map.of(
                "success", false,
                "message", "Upload failed: " + e.getMessage()
            ));
        }
    }

    /**
     * Upload an e-signed certificate PDF (Multipart File) to Azure Blob Storage and save metadata in DB.
     */
    @PostMapping(value = "/upload-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadCertificateFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("icNumber") String icNumber,
            @RequestParam(value = "uploadedBy", required = false) String uploadedBy,
            @RequestParam(value = "icDate", required = false) String icDate) {

        if (icNumber == null || icNumber.trim().isEmpty() || file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Missing required parameters: icNumber and non-empty file"
            ));
        }

        try {
            String originalFileName = file.getOriginalFilename();
            String targetFileName = (originalFileName != null && !originalFileName.trim().isEmpty())
                    ? originalFileName
                    : icNumber.replaceAll("[/\\\\?%*:|\"<>]", "_") + ".pdf";

            String blobUrl = azureBlobStorageService.uploadFileBytes(file.getBytes(), targetFileName);

            CertificateStorage storage = certificateStorageRepository.findByIcNumber(icNumber.trim())
                    .orElse(new CertificateStorage());

            java.time.LocalDate parsedDate = parseLocalDate(icDate);

            storage.setIcNumber(icNumber.trim());
            storage.setBlobUrl(blobUrl);
            storage.setFileName(targetFileName);
            storage.setUploadedBy(uploadedBy != null ? uploadedBy : "Inspecting Engineer");
            storage.setUploadedAt(LocalDateTime.now());
            if (parsedDate != null) {
                storage.setIcDate(parsedDate);
            }

            certificateStorageRepository.save(storage);

            if (parsedDate != null) {
                syncIcDateToInspectionTables(icNumber, parsedDate);
            }

            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Certificate file uploaded successfully to Azure and database",
                "icNumber", icNumber,
                "fileName", targetFileName,
                "url", blobUrl,
                "icDate", storage.getIcDate() != null ? storage.getIcDate().toString() : ""
            ));

        } catch (Exception e) {
            log.error("Failed to upload certificate file for {}: {}", icNumber, e.getMessage(), e);
            return ResponseEntity.internalServerError().body(Map.of(
                "success", false,
                "message", "File upload failed: " + e.getMessage()
            ));
        }
    }

    /**
     * Update an existing e-signed certificate PDF (Base64) in Azure Blob Storage and DB.
     */
    @PutMapping("/update")
    public ResponseEntity<?> updateCertificatePut(@RequestBody Map<String, String> payload) {
        return performUpdate(payload);
    }

    @PostMapping("/update")
    public ResponseEntity<?> updateCertificatePost(@RequestBody Map<String, String> payload) {
        return performUpdate(payload);
    }

    private ResponseEntity<?> performUpdate(Map<String, String> payload) {
        String icNumber = payload != null ? payload.get("icNumber") : null;
        String base64Data = payload != null ? payload.get("signedData") : null;
        String newFileName = payload != null ? payload.get("fileName") : null;
        String updatedBy = payload != null ? (payload.get("uploadedBy") != null ? payload.get("uploadedBy") : payload.get("updatedBy")) : null;
        String icDateStr = payload != null ? payload.get("icDate") : null;

        if (icNumber == null || icNumber.trim().isEmpty() || base64Data == null || base64Data.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Missing required parameters: icNumber and signedData"
            ));
        }

        try {
            Optional<CertificateStorage> storageOpt = certificateStorageRepository.findByIcNumber(icNumber.trim());
            if (storageOpt.isEmpty()) {
                storageOpt = certificateStorageRepository.findByCallNumber(icNumber.trim());
            }

            CertificateStorage storage;
            String oldFileName = null;
            if (storageOpt.isPresent()) {
                storage = storageOpt.get();
                oldFileName = storage.getFileName();
            } else {
                storage = new CertificateStorage();
                storage.setIcNumber(icNumber.trim());
            }

            String targetFileName = newFileName;
            if (targetFileName == null || targetFileName.trim().isEmpty()) {
                targetFileName = (oldFileName != null && !oldFileName.trim().isEmpty())
                        ? oldFileName
                        : icNumber.replaceAll("[/\\\\?%*:|\"<>]", "_") + ".pdf";
            }

            // If file name changed and old file exists, remove old blob from Azure
            if (oldFileName != null && !oldFileName.equals(targetFileName)) {
                try {
                    azureBlobStorageService.deleteFile(oldFileName);
                } catch (Exception e) {
                    log.warn("Could not delete old blob '{}' during update: {}", oldFileName, e.getMessage());
                }
            }

            // Upload / Overwrite in Azure
            String blobUrl = azureBlobStorageService.uploadBase64File(base64Data, targetFileName);

            java.time.LocalDate parsedDate = parseLocalDate(icDateStr);

            storage.setBlobUrl(blobUrl);
            storage.setFileName(targetFileName);
            if (updatedBy != null && !updatedBy.trim().isEmpty()) {
                storage.setUploadedBy(updatedBy);
            }
            storage.setUploadedAt(LocalDateTime.now());
            if (parsedDate != null) {
                storage.setIcDate(parsedDate);
            }

            certificateStorageRepository.save(storage);

            if (parsedDate != null) {
                syncIcDateToInspectionTables(icNumber, parsedDate);
            }

            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Certificate updated successfully in Azure and database",
                "icNumber", icNumber,
                "fileName", targetFileName,
                "url", blobUrl,
                "icDate", storage.getIcDate() != null ? storage.getIcDate().toString() : ""
            ));
        } catch (Exception e) {
            log.error("Failed to update certificate for {}: {}", icNumber, e.getMessage(), e);
            return ResponseEntity.internalServerError().body(Map.of(
                "success", false,
                "message", "Update failed: " + e.getMessage()
            ));
        }
    }

    /**
     * Update an existing e-signed certificate PDF (Multipart File) in Azure Blob Storage and DB.
     */
    @PutMapping(value = "/update-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> updateCertificateFilePut(
            @RequestParam("file") MultipartFile file,
            @RequestParam("icNumber") String icNumber,
            @RequestParam(value = "uploadedBy", required = false) String uploadedBy,
            @RequestParam(value = "icDate", required = false) String icDate) {
        return performUpdateFile(file, icNumber, uploadedBy, icDate);
    }

    @PostMapping(value = "/update-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> updateCertificateFilePost(
            @RequestParam("file") MultipartFile file,
            @RequestParam("icNumber") String icNumber,
            @RequestParam(value = "uploadedBy", required = false) String uploadedBy,
            @RequestParam(value = "icDate", required = false) String icDate) {
        return performUpdateFile(file, icNumber, uploadedBy, icDate);
    }

    private ResponseEntity<?> performUpdateFile(MultipartFile file, String icNumber, String uploadedBy, String icDateStr) {
        if (icNumber == null || icNumber.trim().isEmpty() || file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Missing required parameters: icNumber and non-empty file"
            ));
        }

        try {
            Optional<CertificateStorage> storageOpt = certificateStorageRepository.findByIcNumber(icNumber.trim());
            if (storageOpt.isEmpty()) {
                storageOpt = certificateStorageRepository.findByCallNumber(icNumber.trim());
            }

            CertificateStorage storage;
            String oldFileName = null;
            if (storageOpt.isPresent()) {
                storage = storageOpt.get();
                oldFileName = storage.getFileName();
            } else {
                storage = new CertificateStorage();
                storage.setIcNumber(icNumber.trim());
            }

            String originalFileName = file.getOriginalFilename();
            String targetFileName = (originalFileName != null && !originalFileName.trim().isEmpty())
                    ? originalFileName
                    : ((oldFileName != null && !oldFileName.trim().isEmpty())
                            ? oldFileName
                            : icNumber.replaceAll("[/\\\\?%*:|\"<>]", "_") + ".pdf");

            if (oldFileName != null && !oldFileName.equals(targetFileName)) {
                try {
                    azureBlobStorageService.deleteFile(oldFileName);
                } catch (Exception e) {
                    log.warn("Could not delete old blob '{}' during update-file: {}", oldFileName, e.getMessage());
                }
            }

            String blobUrl = azureBlobStorageService.uploadFileBytes(file.getBytes(), targetFileName);

            java.time.LocalDate parsedDate = parseLocalDate(icDateStr);

            storage.setBlobUrl(blobUrl);
            storage.setFileName(targetFileName);
            if (uploadedBy != null && !uploadedBy.trim().isEmpty()) {
                storage.setUploadedBy(uploadedBy);
            }
            storage.setUploadedAt(LocalDateTime.now());
            if (parsedDate != null) {
                storage.setIcDate(parsedDate);
            }

            certificateStorageRepository.save(storage);

            if (parsedDate != null) {
                syncIcDateToInspectionTables(icNumber, parsedDate);
            }

            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Certificate file updated successfully in Azure and database",
                "icNumber", icNumber,
                "fileName", targetFileName,
                "url", blobUrl,
                "icDate", storage.getIcDate() != null ? storage.getIcDate().toString() : ""
            ));
        } catch (Exception e) {
            log.error("Failed to update certificate file for {}: {}", icNumber, e.getMessage(), e);
            return ResponseEntity.internalServerError().body(Map.of(
                "success", false,
                "message", "Update file failed: " + e.getMessage()
            ));
        }
    }

    /**
     * Dedicated endpoint to update IC Date directly for an IC number
     */
    @PostMapping("/update-ic-date")
    public ResponseEntity<?> updateIcDateOnly(@RequestBody Map<String, String> payload) {
        String icNumber = payload != null ? payload.get("icNumber") : null;
        String icDateStr = payload != null ? payload.get("icDate") : null;

        if (icNumber == null || icNumber.trim().isEmpty() || icDateStr == null || icDateStr.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Missing required parameters: icNumber and icDate"
            ));
        }

        try {
            java.time.LocalDate parsedDate = parseLocalDate(icDateStr);
            if (parsedDate == null) {
                return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Invalid icDate format: " + icDateStr
                ));
            }

            Optional<CertificateStorage> storageOpt = certificateStorageRepository.findByIcNumber(icNumber.trim());
            if (storageOpt.isEmpty()) {
                storageOpt = certificateStorageRepository.findByCallNumber(icNumber.trim());
            }

            CertificateStorage storage;
            if (storageOpt.isPresent()) {
                storage = storageOpt.get();
            } else {
                storage = new CertificateStorage();
                storage.setIcNumber(icNumber.trim());
            }

            storage.setIcDate(parsedDate);
            certificateStorageRepository.save(storage);

            syncIcDateToInspectionTables(icNumber, parsedDate);

            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "IC Date updated successfully",
                "icNumber", icNumber,
                "icDate", parsedDate.toString()
            ));
        } catch (Exception e) {
            log.error("Failed to update IC date for {}: {}", icNumber, e.getMessage(), e);
            return ResponseEntity.internalServerError().body(Map.of(
                "success", false,
                "message", "Failed to update IC date: " + e.getMessage()
            ));
        }
    }

    @GetMapping("/view")
    public ResponseEntity<?> viewCertificateByParam(@RequestParam("icNumber") String icNumber) {
        return getCertificateResponse(icNumber);
    }

    @GetMapping("/view/{*icNumber}")
    public ResponseEntity<?> viewCertificate(@PathVariable String icNumber) {
        if (icNumber != null && icNumber.startsWith("/")) {
            icNumber = icNumber.substring(1);
        }
        return getCertificateResponse(icNumber);
    }

    private Optional<CertificateStorage> findStorageFlexible(String icNumber) {
        if (icNumber == null || icNumber.trim().isEmpty()) {
            return Optional.empty();
        }
        String clean = icNumber.trim();
        if (clean.endsWith(".pdf")) {
            clean = clean.substring(0, clean.length() - 4);
        }

        // 1. Direct exact match
        Optional<CertificateStorage> opt = certificateStorageRepository.findByIcNumber(clean);
        if (opt.isPresent()) return opt;

        // 2. Direct Call number (LIKE match)
        opt = certificateStorageRepository.findByCallNumber(clean);
        if (opt.isPresent()) return opt;

        // 3. Try underscore-to-slash match directly (e.g. SWR_RPP-082126003_Suryaprakash -> SWR/RPP-082126003/Suryaprakash)
        String underToSlash = clean.replace("_", "/");
        opt = certificateStorageRepository.findByIcNumber(underToSlash);
        if (opt.isPresent()) return opt;
        opt = certificateStorageRepository.findByCallNumber(underToSlash);
        if (opt.isPresent()) return opt;

        // 4. Try hyphen-to-slash and slash-to-hyphen / underscore variations
        String slashVer = clean.replace("-", "/").replace("_", "/");
        opt = certificateStorageRepository.findByIcNumber(slashVer);
        if (opt.isPresent()) return opt;
        opt = certificateStorageRepository.findByCallNumber(slashVer);
        if (opt.isPresent()) return opt;

        String dashVer = clean.replace("/", "-").replace("_", "-");
        opt = certificateStorageRepository.findByIcNumber(dashVer);
        if (opt.isPresent()) return opt;
        opt = certificateStorageRepository.findByCallNumber(dashVer);
        if (opt.isPresent()) return opt;

        String underVer = clean.replace("/", "_").replace("-", "_");
        opt = certificateStorageRepository.findByIcNumber(underVer);
        if (opt.isPresent()) return opt;
        opt = certificateStorageRepository.findByCallNumber(underVer);
        if (opt.isPresent()) return opt;

        // 4. Split on '/' or '_' to extract substantial call sub-tokens (e.g. SF-07090001 or SF-100326001)
        // Must contain at least one digit and be at least 6 characters long to prevent matching generic
        // prefixes/suffixes like "SNMT", "RAMM", "C", "SF", etc.
        String[] slashTokens = clean.split("[/_]");
        for (String token : slashTokens) {
            String trimmedToken = token.trim();
            if (trimmedToken.length() >= 6 && trimmedToken.matches(".*\\d+.*")) {
                opt = certificateStorageRepository.findByIcNumber(trimmedToken);
                if (opt.isPresent()) return opt;
                opt = certificateStorageRepository.findByCallNumber(trimmedToken);
                if (opt.isPresent()) return opt;
            }
        }

        return Optional.empty();
    }

    @GetMapping("/get-ic-number")
    public ResponseEntity<?> getIcNumber(
            @RequestParam("callNo") String callNo,
            @RequestParam(value = "stage", required = false) String stage) {
        if (callNo == null || callNo.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "callNo is required"));
        }
        String cleanCall = callNo.trim();
        if (cleanCall.contains("/") && cleanCall.length() > cleanCall.indexOf('/') + 1) {
            return ResponseEntity.ok(Map.of("callNo", cleanCall, "icNumber", cleanCall));
        }

        String resolvedIc = resolveIcFromEditTables(cleanCall, stage);
        return ResponseEntity.ok(Map.of(
                "callNo", cleanCall,
                "icNumber", resolvedIc != null ? resolvedIc : cleanCall
        ));
    }

    private String resolveIcFromEditTables(String callNo, String stage) {
        java.util.List<String> tables = new java.util.ArrayList<>();
        if ("PROCESS".equalsIgnoreCase(stage) || "STAGE_II_MANUFACTURING".equalsIgnoreCase(stage)) {
            tables.add("process_ic_edit");
            tables.add("rm_ic_edit");
            tables.add("final_ic_edit");
        } else if ("RAW_MATERIAL".equalsIgnoreCase(stage) || "STAGE_I_RAW_MATERIAL".equalsIgnoreCase(stage)) {
            tables.add("rm_ic_edit");
            tables.add("process_ic_edit");
            tables.add("final_ic_edit");
        } else if ("FINAL".equalsIgnoreCase(stage) || "STAGE_III_FINISHED".equalsIgnoreCase(stage)) {
            tables.add("final_ic_edit");
            tables.add("sleeper_final_ic_edit");
            tables.add("process_ic_edit");
            tables.add("rm_ic_edit");
        } else {
            tables.add("process_ic_edit");
            tables.add("rm_ic_edit");
            tables.add("final_ic_edit");
            tables.add("sleeper_final_ic_edit");
        }
        tables.add("railpad_process_ic_edit");
        tables.add("railpad_final_ic_edit");

        for (String table : tables) {
            try {
                String sql = "SELECT ic_number FROM " + table + " " +
                             "WHERE ic_number LIKE CONCAT('%/', ?, '/%') " +
                             "   OR ic_number LIKE CONCAT('%', ?, '%') " +
                             "ORDER BY id DESC LIMIT 1";
                java.util.List<String> list = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getString("ic_number"), callNo, callNo);
                if (list != null && !list.isEmpty() && list.get(0) != null && !list.get(0).isBlank()) {
                    log.info("Resolved IC Number '{}' for call '{}' from table '{}'", list.get(0), callNo, table);
                    return list.get(0).trim();
                }
            } catch (Exception ex) {
                log.debug("Error querying table {} for call {}: {}", table, callNo, ex.getMessage());
            }
        }

        try {
            String csSql = "SELECT ic_number FROM certificate_storage " +
                           "WHERE ic_number LIKE CONCAT('%/', ?, '/%') " +
                           "   OR ic_number LIKE CONCAT('%', ?, '%') " +
                           "   OR file_name LIKE CONCAT('%', ?, '%') " +
                           "ORDER BY id DESC LIMIT 1";
            java.util.List<String> list = jdbcTemplate.query(csSql, (rs, rowNum) -> rs.getString("ic_number"), callNo, callNo, callNo);
            if (list != null && !list.isEmpty() && list.get(0) != null && !list.get(0).isBlank()) {
                log.info("Resolved IC Number '{}' for call '{}' from certificate_storage", list.get(0), callNo);
                return list.get(0).trim();
            }
        } catch (Exception ignored) {}

        return null;
    }

    private ResponseEntity<?> getCertificateResponse(String icNumber) {
        log.info("Fetching certificate from Azure for IC: {}", icNumber);
        if (icNumber == null || icNumber.trim().isEmpty()) {
            return ResponseEntity.badRequest().body("Certificate Number is empty.");
        }

        Optional<CertificateStorage> storageOpt = findStorageFlexible(icNumber);
        if (storageOpt.isEmpty()) {
            String resolved = resolveIcFromEditTables(icNumber, null);
            if (resolved != null && !resolved.equalsIgnoreCase(icNumber)) {
                storageOpt = findStorageFlexible(resolved);
            }
        }
        if (storageOpt.isEmpty()) {
            return ResponseEntity.status(404).body("No signed certificate found for this IC.");
        }

        try {
            CertificateStorage storage = storageOpt.get();
            String requestedFileName = storage.getFileName();
            String base64Data = null;
            try {
                base64Data = azureBlobStorageService.downloadAsBase64(requestedFileName);
            } catch (Exception ex) {
                if (requestedFileName != null) {
                    String noSpaceVariant = requestedFileName.replaceAll("([/_\\-])\\s+", "$1").replaceAll("\\s+([/_\\-])", "$1").trim();
                    if (!noSpaceVariant.equals(requestedFileName)) {
                        try {
                            base64Data = azureBlobStorageService.downloadAsBase64(noSpaceVariant);
                            storage.setFileName(noSpaceVariant);
                            certificateStorageRepository.save(storage);
                        } catch (Exception ignored) {}
                    }
                    if (base64Data == null) {
                        String strippedSpaces = requestedFileName.replaceAll("\\s+", "");
                        if (!strippedSpaces.equals(requestedFileName)) {
                            try {
                                base64Data = azureBlobStorageService.downloadAsBase64(strippedSpaces);
                                storage.setFileName(strippedSpaces);
                                certificateStorageRepository.save(storage);
                            } catch (Exception ignored) {}
                        }
                    }
                }
                // Read through the stored blob URL with the server's Azure key: the raw URL cannot be opened
                // by the browser since public access on the storage account is off.
                if (base64Data == null && storage.getBlobUrl() != null && !storage.getBlobUrl().trim().isEmpty()) {
                    try {
                        base64Data = azureBlobStorageService.downloadAsBase64(storage.getBlobUrl().trim());
                    } catch (Exception urlEx) {
                        log.warn("Download by blobUrl also failed for {}: {}", icNumber, urlEx.getMessage());
                    }
                }
                if (base64Data == null) {
                    if (storage.getBlobUrl() != null && !storage.getBlobUrl().trim().isEmpty()) {
                        log.warn("Could not download base64 for {} ({}), but blobUrl exists: {}",
                                icNumber, ex.getMessage(), storage.getBlobUrl());
                    } else {
                        throw ex;
                    }
                }
            }

            return ResponseEntity.ok(Map.of(
                "icNumber", storage.getIcNumber() != null ? storage.getIcNumber() : icNumber.trim(),
                "fileName", storage.getFileName() != null ? storage.getFileName() : "",
                "signedData", base64Data != null ? base64Data : "",
                "url", storage.getBlobUrl() != null ? storage.getBlobUrl() : "",
                "uploadedBy", storage.getUploadedBy() != null ? storage.getUploadedBy() : "Inspecting Engineer",
                "uploadedAt", storage.getUploadedAt() != null ? storage.getUploadedAt().toString() : "",
                "icDate", storage.getIcDate() != null ? storage.getIcDate().toString() : ""
            ));
        } catch (Exception e) {
            log.error("Failed to fetch certificate for {}: {}", icNumber, e.getMessage());
            return ResponseEntity.internalServerError().body("Fetch failed: " + e.getMessage());
        }
    }

    @GetMapping("/check")
    public ResponseEntity<?> checkIfExistsByParam(@RequestParam("icNumber") String icNumber) {
        return getCheckResponse(icNumber);
    }

    @GetMapping("/check/{*icNumber}")
    public ResponseEntity<?> checkIfExists(@PathVariable String icNumber) {
        if (icNumber != null && icNumber.startsWith("/")) {
            icNumber = icNumber.substring(1);
        }
        return getCheckResponse(icNumber);
    }

    private ResponseEntity<?> getCheckResponse(String icNumber) {
        Optional<CertificateStorage> storageOpt = findStorageFlexible(icNumber);
        return ResponseEntity.ok(Map.of("exists", storageOpt.isPresent()));
    }


    @GetMapping("/path/{callNumber}")
    public ResponseEntity<String> getCertificatePath(
            @PathVariable String callNumber,
            HttpServletRequest request) {

        String baseUrl =
                request.getScheme() +
                        "://" +
                        request.getServerName() +
                        ":" +
                        request.getServerPort()
                        + "/" + "sarthi-backend";


        String certificatePath =
                baseUrl +
                        "/api/certificate-storage/view/" +
                        callNumber +
                        ".pdf";

        return ResponseEntity.ok(certificatePath);
    }


    @DeleteMapping("/delete")
    public ResponseEntity<?> deleteCertificateByParam(
            @RequestParam(value = "icNumber", required = false) String icNumber,
            @RequestParam(value = "fileName", required = false) String fileName) {
        return performDelete(icNumber, fileName);
    }

    @DeleteMapping("/delete/{*icNumber}")
    public ResponseEntity<?> deleteCertificate(@PathVariable String icNumber) {
        if (icNumber != null && icNumber.startsWith("/")) {
            icNumber = icNumber.substring(1);
        }
        return performDelete(icNumber, null);
    }

    @DeleteMapping
    public ResponseEntity<?> deleteCertificateByBody(@RequestBody(required = false) Map<String, String> payload) {
        String icNumber = payload != null ? payload.get("icNumber") : null;
        String fileName = payload != null ? payload.get("fileName") : null;
        return performDelete(icNumber, fileName);
    }

    private ResponseEntity<?> performDelete(String icNumber, String fileName) {
        log.info("Request to delete certificate from Azure. icNumber: {}, fileName: {}", icNumber, fileName);

        if ((icNumber == null || icNumber.trim().isEmpty()) && (fileName == null || fileName.trim().isEmpty())) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Either 'icNumber' or 'fileName' parameter must be provided"
            ));
        }

        Optional<CertificateStorage> storageOpt = Optional.empty();
        if (icNumber != null && !icNumber.trim().isEmpty()) {
            storageOpt = certificateStorageRepository.findByIcNumber(icNumber.trim());
            if (storageOpt.isEmpty()) {
                storageOpt = certificateStorageRepository.findByCallNumber(icNumber.trim());
            }
        }

        String fileToDelete = fileName;
        boolean dbRecordDeleted = false;

        if (storageOpt.isPresent()) {
            CertificateStorage storage = storageOpt.get();
            if (fileToDelete == null || fileToDelete.trim().isEmpty()) {
                fileToDelete = storage.getFileName();
            }
            certificateStorageRepository.delete(storage);
            dbRecordDeleted = true;
            log.info("Deleted CertificateStorage record for IC: {}", storage.getIcNumber());
        }

        // If fileToDelete is still not resolved, try standard sanitized name
        if ((fileToDelete == null || fileToDelete.trim().isEmpty()) && icNumber != null) {
            fileToDelete = icNumber.replaceAll("[/\\\\?%*:|\"<>]", "_") + ".pdf";
        }

        boolean blobDeleted = false;
        if (fileToDelete != null && !fileToDelete.trim().isEmpty()) {
            try {
                blobDeleted = azureBlobStorageService.deleteFile(fileToDelete);
            } catch (Exception e) {
                log.warn("Could not delete blob '{}' from Azure: {}", fileToDelete, e.getMessage());
            }
        }

        if (!dbRecordDeleted && !blobDeleted) {
            return ResponseEntity.status(404).body(Map.of(
                "success", false,
                "message", "No certificate found in database or Azure storage for the provided identifier",
                "icNumber", icNumber != null ? icNumber : "",
                "fileName", fileToDelete != null ? fileToDelete : ""
            ));
        }

        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "Certificate deleted successfully from Azure and database",
            "icNumber", icNumber != null ? icNumber : "",
            "fileName", fileToDelete != null ? fileToDelete : "",
            "dbRecordDeleted", dbRecordDeleted,
            "blobDeleted", blobDeleted
        ));
    }

    @GetMapping(
            value = "/view/{callNumber}.pdf",
            produces = MediaType.APPLICATION_PDF_VALUE
    )
    public ResponseEntity<byte[]> openCertificate(
            @PathVariable String callNumber) {

        return azureBlobStorageService.openCertificate(
                callNumber
        );
    }
}
