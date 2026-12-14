package com.sarthi.controller;

import com.sarthi.constant.AppConstant;
import com.sarthi.dto.InventoryEntryRequestDto;
import com.sarthi.dto.InventoryBulkEntryRequestDto;
import com.sarthi.dto.InventoryEntryResponseDto;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.repository.InventoryEntryRepository;
import com.sarthi.service.AzureBlobStorageService;
import com.sarthi.service.InventoryEntryService;
import com.sarthi.util.ResponseBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for inventory entry operations
 */
@RestController
@RequestMapping("/api/vendor/inventory")
@CrossOrigin(origins = "*")
public class InventoryEntryController {

    private static final Logger logger = LoggerFactory.getLogger(InventoryEntryController.class);

    @Autowired
    private InventoryEntryService inventoryEntryService;

    @Autowired
    private AzureBlobStorageService azureBlobStorageService;

    @Autowired
    private InventoryEntryRepository inventoryEntryRepository;

    /**
     * View the TC file (PDF) for a given TC number — streams from Azure Blob
     * GET /api/vendor/inventory/tc-file?tcNumber=xxx&vendorCode=xxx
     */
    @GetMapping("/tc-file")
    public ResponseEntity<?> viewTcFile(
            @RequestParam String tcNumber,
            @RequestParam String vendorCode) {
        logger.info("Request to view TC file for tcNumber={}, vendor={}", tcNumber, vendorCode);
        try {
            String trimmedTc = tcNumber != null ? tcNumber.trim() : "";
            String trimmedVendor = vendorCode != null ? vendorCode.trim() : "";

            // Find inventory entries for this TC + vendor, tolerating with/without ':' vendor prefix
            var entries = inventoryEntryRepository.findByTcNumberAndVendorCode(trimmedTc, trimmedVendor);
            if ((entries == null || entries.isEmpty()) && !trimmedVendor.isEmpty()) {
                String altVendor = trimmedVendor.startsWith(":")
                        ? trimmedVendor.substring(1)
                        : ":" + trimmedVendor;
                entries = inventoryEntryRepository.findByTcNumberAndVendorCode(trimmedTc, altVendor);
            }
            if (entries == null || entries.isEmpty()) {
                return ResponseEntity.status(404).body("No inventory entry found for TC: " + tcNumber);
            }

            java.util.List<String> tcFilePaths = entries.stream()
                    .map(com.sarthi.entity.InventoryEntry::getTcFilePath)
                    .filter(path -> path != null && !path.isBlank())
                    .distinct()
                    .toList();
            if (tcFilePaths.isEmpty()) {
                return ResponseEntity.status(404).body("No TC file uploaded for TC: " + tcNumber);
            }

            String blobName = extractDecodedBlobName(tcFilePaths.get(0));
            byte[] pdfBytes = null;
            RuntimeException lastError = null;
            for (String candidatePath : tcFilePaths) {
                try {
                    pdfBytes = azureBlobStorageService.downloadFileByPath(candidatePath);
                    if (pdfBytes != null && pdfBytes.length > 0) {
                        blobName = extractDecodedBlobName(candidatePath);
                        break;
                    }
                } catch (RuntimeException ex) {
                    lastError = ex;
                }
            }
            if (pdfBytes == null || pdfBytes.length == 0) {
                throw lastError != null ? lastError : new RuntimeException("File not found in storage: " + blobName);
            }

            String safeHeaderFileName = blobName.replaceAll("[^a-zA-Z0-9._-]", "_");

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + safeHeaderFileName + "\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .contentLength(pdfBytes.length)
                    .body(pdfBytes);

        } catch (Exception e) {
            logger.error("Error fetching TC file: {}", e.getMessage(), e);
            HttpStatus status = (e.getMessage() != null && e.getMessage().contains("File not found in storage"))
                    ? HttpStatus.NOT_FOUND
                    : HttpStatus.INTERNAL_SERVER_ERROR;
            return ResponseEntity.status(status).body("Failed to fetch TC file: " + e.getMessage());
        }
    }

    private String extractDecodedBlobName(String path) {
        String withoutQuery = path.contains("?") ? path.substring(0, path.indexOf('?')) : path;
        String raw = withoutQuery.substring(withoutQuery.lastIndexOf('/') + 1);
        return java.net.URLDecoder.decode(raw.replace("+", "%2B"), java.nio.charset.StandardCharsets.UTF_8);
    }

    /**
     * Create a new inventory entry
     * POST /api/vendor/inventory/entries
     */
    @PostMapping("/entries")
    public ResponseEntity<Object> createInventoryEntry(@RequestBody InventoryEntryRequestDto requestDto) {
        logger.info("Received request to create inventory entry for vendor: {}", requestDto.getVendorCode());

        try {
            InventoryEntryResponseDto response = inventoryEntryService.createInventoryEntry(requestDto);
            logger.info("Inventory entry created successfully with ID: {}", response.getId());
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(response), HttpStatus.CREATED);

        } catch (Exception e) {
            logger.error("Error creating inventory entry: {}", e.getMessage(), e);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(null),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Create multiple inventory entries with multiple heats against one TC
     * POST /api/vendor/inventory/bulk-entries
     */
    @PostMapping("/bulk-entries")
    public ResponseEntity<Object> createMultipleInventoryEntries(@RequestBody InventoryBulkEntryRequestDto requestDto) {
        logger.info("Received request to create bulk inventory entries for vendor: {} and TC: {}",
                requestDto.getVendorCode(), requestDto.getTcNumber());

        try {
            // TC Number must be unique system-wide (any supplier, any vendor)
            if (inventoryEntryService.isTcNumberTaken(requestDto.getTcNumber(), null)) {
                ErrorDetails errorDetails = new ErrorDetails(
                        AppConstant.ERROR_CODE_INVALID,
                        AppConstant.ERROR_TYPE_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_VALIDATION,
                        "TC Number '" + requestDto.getTcNumber().trim() + "' already exists in the system.");
                return new ResponseEntity<>(ResponseBuilder.getErrorResponse(errorDetails), HttpStatus.BAD_REQUEST);
            }

            List<InventoryEntryResponseDto> response = inventoryEntryService.createMultipleInventoryEntries(requestDto,
                    null);
            logger.info("Created {} inventory entries successfully", response.size());
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(response), HttpStatus.CREATED);

        } catch (Exception e) {
            logger.error("Error creating bulk inventory entries: {}", e.getMessage(), e);
            ErrorDetails errorDetails = new ErrorDetails(
                    AppConstant.ERROR_CODE_RESOURCE,
                    AppConstant.ERROR_TYPE_CODE_INTERNAL,
                    AppConstant.ERROR_TYPE_ERROR,
                    "Internal Server Error: " + e.getMessage());
            return new ResponseEntity<>(ResponseBuilder.getErrorResponse(errorDetails),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Get all inventory entries for a vendor
     * GET /api/vendor/inventory/entries/{vendorCode}
     */
    @GetMapping("/entries/{vendorCode}")
    public ResponseEntity<Object> getInventoryEntries(@PathVariable String vendorCode) {
        logger.info("Received request to fetch inventory entries for vendor: {}", vendorCode);

        try {
            List<InventoryEntryResponseDto> entries = inventoryEntryService.getInventoryEntriesByVendor(vendorCode);
            logger.info("Found {} inventory entries for vendor: {}", entries.size(), vendorCode);
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(entries), HttpStatus.OK);

        } catch (Exception e) {
            logger.error("Error fetching inventory entries: {}", e.getMessage(), e);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(null),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Get inventory entry by ID
     * GET /api/vendor/inventory/entries/detail/{id}
     */
    @GetMapping("/entries/detail/{id}")
    public ResponseEntity<Object> getInventoryEntryById(@PathVariable Long id) {
        logger.info("Received request to fetch inventory entry by ID: {}", id);

        try {
            InventoryEntryResponseDto entry = inventoryEntryService.getInventoryEntryById(id);
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(entry), HttpStatus.OK);

        } catch (Exception e) {
            logger.error("Error fetching inventory entry: {}", e.getMessage(), e);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(null),
                    HttpStatus.NOT_FOUND);
        }
    }

    /**
     * Get inventory consumption history by ID
     * GET /api/vendor/inventory/entries/{id}/history
     */
    @GetMapping("/entries/{id}/history")
    public ResponseEntity<Object> getInventoryHistory(@PathVariable Long id) {
        logger.info("Received request to fetch inventory history for entry ID: {}", id);

        try {
            List<com.sarthi.dto.InventoryHistoryDto> history = inventoryEntryService.getInventoryHistory(id);
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(history), HttpStatus.OK);

        } catch (Exception e) {
            logger.error("Error fetching inventory history: {}", e.getMessage(), e);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(null),
                    HttpStatus.NOT_FOUND);
        }
    }

    /**
     * Update inventory entry status
     * PUT /api/vendor/inventory/entries/{id}/status
     */
    @PutMapping("/entries/{id}/status")
    public ResponseEntity<Object> updateInventoryStatus(
            @PathVariable Long id,
            @RequestParam String status) {
        logger.info("Received request to update inventory entry {} status to: {}", id, status);

        try {
            InventoryEntryResponseDto entry = inventoryEntryService.updateInventoryStatus(id, status);
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(entry), HttpStatus.OK);

        } catch (Exception e) {
            logger.error("Error updating inventory status: {}", e.getMessage(), e);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(null),
                    HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * Get inventory entry by heat number and TC number combination
     * GET /api/vendor/inventory/entries/heat/{heatNumber}/tc/{tcNumber}
     */
    @GetMapping("/entries/heat/{heatNumber}/tc/{tcNumber}")
    public ResponseEntity<Object> getInventoryEntryByHeatAndTc(
            @PathVariable String heatNumber,
            @PathVariable String tcNumber) {
        logger.info("Received request to fetch inventory entry by heat: {} and TC: {}", heatNumber, tcNumber);

        try {
            InventoryEntryResponseDto entry = inventoryEntryService.getInventoryEntryByHeatAndTc(heatNumber, tcNumber);
            if (entry == null) {
                logger.warn("No inventory entry found for heat: {} and TC: {}", heatNumber, tcNumber);
                return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(null), HttpStatus.NOT_FOUND);
            }
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(entry), HttpStatus.OK);

        } catch (Exception e) {
            logger.error("Error fetching inventory entry: {}", e.getMessage(), e);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(null),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Update an existing inventory entry
     * PUT /api/vendor/inventory/entries/{id}
     *
     * Note: Only entries with status = FRESH_PO can be updated
     */
    @PutMapping("/entries/{id}")
    public ResponseEntity<Object> updateInventoryEntry(
            @PathVariable Long id,
            @RequestBody InventoryEntryRequestDto requestDto) {
        logger.info("Received request to update inventory entry with ID: {}", id);

        try {
            InventoryEntryResponseDto updatedEntry = inventoryEntryService.updateInventoryEntry(id, requestDto);
            logger.info("Inventory entry updated successfully with ID: {}", id);
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(updatedEntry), HttpStatus.OK);

        } catch (Exception e) {
            logger.error("Error updating inventory entry: {}", e.getMessage(), e);
            ErrorDetails errorDetails = new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID,
                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                    AppConstant.ERROR_TYPE_VALIDATION,
                    e.getMessage());
            return new ResponseEntity<>(
                    ResponseBuilder.getErrorResponse(errorDetails),
                    HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * Delete an inventory entry
     * DELETE /api/vendor/inventory/entries/{id}
     *
     * Note: Only entries with status = FRESH_PO can be deleted
     */
    @DeleteMapping("/entries/{id}")
    public ResponseEntity<Object> deleteInventoryEntry(@PathVariable Long id) {
        logger.info("Received request to delete inventory entry with ID: {}", id);

        try {
            inventoryEntryService.deleteInventoryEntry(id);
            logger.info("Inventory entry deleted successfully with ID: {}", id);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse("Inventory entry deleted successfully"),
                    HttpStatus.OK);

        } catch (Exception e) {
            logger.error("Error deleting inventory entry: {}", e.getMessage(), e);
            ErrorDetails errorDetails = new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID,
                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                    AppConstant.ERROR_TYPE_VALIDATION,
                    e.getMessage());
            return new ResponseEntity<>(
                    ResponseBuilder.getErrorResponse(errorDetails),
                    HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * Check if a TC number already exists for a supplier (across all vendors)
     * GET /api/vendor/inventory/check-tc-uniqueness
     */
    @GetMapping("/check-tc-uniqueness")
    public ResponseEntity<Object> checkTcUniqueness(
            @RequestParam String tcNumber,
            @RequestParam(required = false) String supplierName,
            @RequestParam(required = false) String vendorCode,
            @RequestParam(required = false) Long excludeId) {
        logger.info("Received request to check TC uniqueness: {} for supplier: {}, vendor: {}, excludeId: {}",
                tcNumber, supplierName, vendorCode, excludeId);

        try {
            // TC Number is unique system-wide; supplierName/vendorCode kept as optional params for backward compatibility
            boolean exists = inventoryEntryService.isTcNumberTaken(tcNumber, excludeId);
            return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(exists), HttpStatus.OK);

        } catch (Exception e) {
            logger.error("Error checking TC uniqueness: {}", e.getMessage(), e);
            return new ResponseEntity<>(
                    ResponseBuilder.getSuccessResponse(false),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }
}
