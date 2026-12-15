package com.sarthi.service.Impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.dto.InventoryEntryRequestDto;
import com.sarthi.dto.InventoryBulkEntryRequestDto;
import com.sarthi.dto.InventoryEntryResponseDto;
import com.sarthi.entity.InventoryEntry;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.repository.InventoryEntryRepository;
import com.sarthi.service.AzureBlobStorageService;
import com.sarthi.service.InventoryEntryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service implementation for inventory entry operations
 */
@Service
@Transactional
public class InventoryEntryServiceImpl implements InventoryEntryService {

    private static final Logger logger = LoggerFactory.getLogger(InventoryEntryServiceImpl.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Autowired
    private InventoryEntryRepository inventoryEntryRepository;

    @Autowired
    private AzureBlobStorageService azureBlobStorageService;

    @Autowired
    private com.sarthi.repository.rawmaterial.RmHeatQuantityRepository rmHeatQuantityRepository;

    @Autowired
    private com.sarthi.repository.certificate.CertificateStorageRepository certificateStorageRepository;

    @Override
    public InventoryEntryResponseDto createInventoryEntry(InventoryEntryRequestDto requestDto) {
        logger.info("Creating inventory entry for vendor: {}", requestDto.getVendorCode());

        try {
            // Validate required fields
            validateInventoryRequest(requestDto);

            // TC Number must be unique system-wide
            if (isTcNumberTaken(requestDto.getTcNumber(), null)) {
                throw tcDuplicateException(requestDto.getTcNumber());
            }

            // Create entity from DTO
            InventoryEntry entry = new InventoryEntry();
            mapRequestToEntity(requestDto, entry);

            // TC document is mandatory: a failed upload stops the save
            if (isBlank(requestDto.getTcFileBase64())) throw tcFileError(TC_FILE_REQUIRED);
            entry.setTcFilePath(uploadTcFile(requestDto.getTcFileBase64(), requestDto.getVendorCode(), requestDto.getTcNumber()));

            // Set default status
            entry.setStatus(InventoryEntry.InventoryStatus.FRESH_PO);

            // Save to database
            InventoryEntry savedEntry = inventoryEntryRepository.save(entry);
            logger.info("Inventory entry created successfully with ID: {}", savedEntry.getId());

            // Convert to response DTO
            return mapEntityToResponse(savedEntry);

        } catch (Exception e) {
            logger.error("Error creating inventory entry: {}", e.getMessage(), e);
            throw new BusinessException(
                    new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_INTERNAL,
                            AppConstant.ERROR_TYPE_ERROR,
                            "Failed to create inventory entry: " + e.getMessage()));
        }
    }

    @Override
    public List<InventoryEntryResponseDto> createMultipleInventoryEntries(InventoryBulkEntryRequestDto bulkRequestDto,
            String tcFilePath) {
        logger.info("Creating multiple inventory entries (bulk) for vendor: {}", bulkRequestDto.getVendorCode());

        // TC Number must be unique system-wide
        if (isTcNumberTaken(bulkRequestDto.getTcNumber(), null)) {
            throw tcDuplicateException(bulkRequestDto.getTcNumber());
        }

        // One TC can hold many heats, but the same heat number must not repeat within the TC
        if (bulkRequestDto.getHeatEntries() != null) {
            java.util.Set<String> seenHeats = new java.util.HashSet<>();
            for (InventoryBulkEntryRequestDto.HeatDetailsDto heat : bulkRequestDto.getHeatEntries()) {
                String heatNo = heat.getHeatNumber() == null ? "" : heat.getHeatNumber().trim();
                if (!heatNo.isEmpty() && !seenHeats.add(heatNo.toLowerCase())) {
                    throw new BusinessException(
                            new ErrorDetails(AppConstant.ERROR_CODE_INVALID,
                                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "Heat Number '" + heatNo + "' is entered more than once for TC Number '"
                                            + bulkRequestDto.getTcNumber().trim() + "'."));
                }
            }
        }

        // TC document is mandatory: a failed upload stops the save (no entries without their TC)
        String tcFileBase64 = bulkRequestDto.getTcFileBase64();
        if (isBlank(tcFileBase64) && isBlank(tcFilePath)) throw tcFileError(TC_FILE_REQUIRED);
        final String effectivelyFinalTcFilePath = isBlank(tcFileBase64)
                ? tcFilePath
                : uploadTcFile(tcFileBase64, bulkRequestDto.getVendorCode(), bulkRequestDto.getTcNumber());

        List<InventoryEntry> entriesToSave = bulkRequestDto.getHeatEntries().stream().map(heatDto -> {
            InventoryEntry entry = new InventoryEntry();

            // Common fields
            entry.setVendorCode(bulkRequestDto.getVendorCode());
            entry.setVendorName(bulkRequestDto.getVendorName());
            entry.setCompanyId(bulkRequestDto.getCompanyId());
            entry.setCompanyName(bulkRequestDto.getCompanyName());
            entry.setSupplierName(bulkRequestDto.getSupplierName());
            entry.setUnitName(bulkRequestDto.getUnitName());
            entry.setSupplierAddress(bulkRequestDto.getSupplierAddress());
            entry.setRawMaterial(bulkRequestDto.getRawMaterial());
            entry.setGradeSpecification(bulkRequestDto.getGradeSpecification());
            entry.setLengthOfBars(bulkRequestDto.getLengthOfBars());
            entry.setTcNumber(bulkRequestDto.getTcNumber());
            entry.setTcDate(parseDate(bulkRequestDto.getTcDate()));
            entry.setUnitOfMeasurement(bulkRequestDto.getUnitOfMeasurement());
            entry.setTcFilePath(effectivelyFinalTcFilePath);

            // Heat-specific fields
            entry.setHeatNumber(heatDto.getHeatNumber());
            entry.setTcQuantity(heatDto.getTcQuantity());
            entry.setQtyLeftForInspection(heatDto.getTcQuantity()); // Initially equal to quantity
            entry.setOfferedQuantity(BigDecimal.ZERO);
            entry.setNumberOfBundles(heatDto.getNumberOfBundles());
            entry.setSubPoNumber(heatDto.getSubPoNumber());
            entry.setSubPoDate(parseDate(heatDto.getSubPoDate()));
            entry.setSubPoQty(heatDto.getSubPoQty());
            entry.setInvoiceNumber(heatDto.getInvoiceNumber());
            entry.setInvoiceDate(parseDate(heatDto.getInvoiceDate()));

            entry.setStatus(InventoryEntry.InventoryStatus.FRESH_PO);

            return entry;
        }).collect(Collectors.toList());

        try {
            List<InventoryEntry> savedEntries = inventoryEntryRepository.saveAll(entriesToSave);
            logger.info("Saved {} inventory entries for TC: {}", savedEntries.size(), bulkRequestDto.getTcNumber());

            return savedEntries.stream()
                    .map(this::mapEntityToResponse)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            logger.error("Database error while saving bulk entries: {}", e.getMessage(), e);
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_RESOURCE,
                    AppConstant.ERROR_TYPE_CODE_INTERNAL,
                    AppConstant.ERROR_TYPE_ERROR,
                    "Database error: " + e.getMessage()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<InventoryEntryResponseDto> getInventoryEntriesByVendor(String vendorCode) {
        logger.info("Fetching inventory entries for vendor: {}", vendorCode);

        try {
            List<InventoryEntry> entries = inventoryEntryRepository.findByVendorCodeOrderByCreatedDateDesc(vendorCode);
            logger.info("Found {} inventory entries for vendor: {}", entries.size(), vendorCode);

            return entries.stream()
                    .map(this::mapEntityToResponse)
                    .collect(Collectors.toList());

        } catch (Exception e) {
            logger.error("Error fetching inventory entries: {}", e.getMessage(), e);
            throw new BusinessException(
                    new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_INTERNAL,
                            AppConstant.ERROR_TYPE_ERROR,
                            "Failed to fetch inventory entries: " + e.getMessage()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryEntryResponseDto getInventoryEntryById(Long id) {
        logger.info("Fetching inventory entry by ID: {}", id);

        InventoryEntry entry = inventoryEntryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "Inventory entry not found with ID: " + id)));

        return mapEntityToResponse(entry);
    }

    @Override
    public InventoryEntryResponseDto updateInventoryStatus(Long id, String status) {
        logger.info("Updating inventory entry {} status to: {}", id, status);

        InventoryEntry entry = inventoryEntryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "Inventory entry not found with ID: " + id)));

        try {
            InventoryEntry.InventoryStatus newStatus = InventoryEntry.InventoryStatus.valueOf(status.toUpperCase());
            entry.setStatus(newStatus);
            InventoryEntry updatedEntry = inventoryEntryRepository.save(entry);

            logger.info("Inventory entry status updated successfully");
            return mapEntityToResponse(updatedEntry);

        } catch (IllegalArgumentException e) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Invalid status value: " + status));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryEntryResponseDto getInventoryEntryByHeatAndTc(String heatNumber, String tcNumber) {
        return getInventoryEntryByHeatAndTcAndSubPo(heatNumber, tcNumber, null);
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryEntryResponseDto getInventoryEntryByHeatAndTcAndSubPo(String heatNumber, String tcNumber, String subPoNumber) {
        logger.info("Fetching inventory entry by heat number: {}, TC number: {}, Sub PO: {}", heatNumber, tcNumber, subPoNumber);

        List<InventoryEntry> entries = (subPoNumber != null && !subPoNumber.isEmpty())
                ? inventoryEntryRepository.findAllByHeatNumberAndTcNumberAndSubPoNumber(heatNumber, tcNumber, subPoNumber)
                : inventoryEntryRepository.findAllByHeatNumberAndTcNumber(heatNumber, tcNumber);

        if (entries == null || entries.isEmpty()) {
            // Fallback without subPoNumber if specific sub PO row was not found
            if (subPoNumber != null && !subPoNumber.isEmpty()) {
                entries = inventoryEntryRepository.findAllByHeatNumberAndTcNumber(heatNumber, tcNumber);
            }
        }

        if (entries == null || entries.isEmpty()) {
            return null;
        }

        InventoryEntry entry = entries.stream()
                .filter(e -> e.getQtyLeftForInspection() != null && e.getQtyLeftForInspection().compareTo(BigDecimal.ZERO) > 0)
                .findFirst()
                .orElse(entries.get(entries.size() - 1));

        return mapEntityToResponse(entry);
    }

    @Override
    @Transactional
    public InventoryEntryResponseDto updateInventoryEntry(Long id, InventoryEntryRequestDto requestDto) {
        logger.info("Updating inventory entry with ID: {}", id);

        // Validate request
        validateInventoryRequest(requestDto);

        // TC Number must be unique system-wide (entry's own TC / sibling heats are allowed)
        if (isTcNumberTaken(requestDto.getTcNumber(), id)) {
            throw tcDuplicateException(requestDto.getTcNumber());
        }

        // Find existing entry
        InventoryEntry existingEntry = inventoryEntryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "Inventory entry not found with ID: " + id)));

        // Only allow updates for FRESH_PO status
        if (existingEntry.getStatus() != InventoryEntry.InventoryStatus.FRESH_PO) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Cannot update inventory entry with status: " + existingEntry.getStatus() +
                                    ". Only FRESH_PO entries can be modified."));
        }

        // Other heats of the same TC (same vendor), found by the TC number before this edit
        String oldTcNumber = existingEntry.getTcNumber();
        List<InventoryEntry> siblingHeats = inventoryEntryRepository
                .findByTcNumberAndVendorCode(oldTcNumber, existingEntry.getVendorCode()).stream()
                .filter(e -> !e.getId().equals(id))
                .collect(Collectors.toList());
        boolean tcNumberChanged = oldTcNumber != null && requestDto.getTcNumber() != null
                && !oldTcNumber.trim().equalsIgnoreCase(requestDto.getTcNumber().trim());
        if (tcNumberChanged && siblingHeats.stream().anyMatch(e -> e.getStatus() != InventoryEntry.InventoryStatus.FRESH_PO)) {
            throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_INVALID,
                    AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION,
                    "TC Number cannot be changed: another heat of this TC is already used in a call."));
        }

        // Update entity with new data
        mapRequestToEntity(requestDto, existingEntry);

        // New TC document on edit replaces the old one; a failed upload stops the save
        if (!isBlank(requestDto.getTcFileBase64())) {
            existingEntry.setTcFilePath(uploadTcFile(requestDto.getTcFileBase64(), requestDto.getVendorCode(), requestDto.getTcNumber()));
        } else if (isBlank(existingEntry.getTcFilePath())) {
            throw tcFileError(TC_FILE_REQUIRED);
        }

        // TC-level details are shared by every heat of the TC: copy them to the other heats
        siblingHeats.forEach(s -> copyTcDetails(existingEntry, s));

        // Save updated entry (and its sibling heats)
        InventoryEntry updatedEntry = inventoryEntryRepository.save(existingEntry);
        if (!siblingHeats.isEmpty()) inventoryEntryRepository.saveAll(siblingHeats);
        logger.info("Inventory entry updated successfully with ID: {} ({} other heats of the TC updated)",
                updatedEntry.getId(), siblingHeats.size());

        return mapEntityToResponse(updatedEntry);
    }

    @Override
    @Transactional
    public void deleteInventoryEntry(Long id) {
        logger.info("Deleting inventory entry with ID: {}", id);

        // Find existing entry
        InventoryEntry existingEntry = inventoryEntryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "Inventory entry not found with ID: " + id)));

        // Only allow deletion for FRESH_PO status
        if (existingEntry.getStatus() != InventoryEntry.InventoryStatus.FRESH_PO) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Cannot delete inventory entry with status: " + existingEntry.getStatus() +
                                    ". Only FRESH_PO entries can be deleted."));
        }

        // Delete the entry
        inventoryEntryRepository.delete(existingEntry);
        logger.info("Inventory entry deleted successfully with ID: {}", id);
    }

    @Override
    @Transactional
    public InventoryEntryResponseDto updateOfferedQuantity(String heatNumber, String tcNumber, BigDecimal offeredQty) {
        return updateOfferedQuantity(heatNumber, tcNumber, null, offeredQty);
    }

    @Override
    @Transactional
    public InventoryEntryResponseDto updateOfferedQuantity(String heatNumber, String tcNumber, String subPoNumber, BigDecimal offeredQty) {
        logger.info("Updating offered quantity for heat: {}, TC: {}, Sub PO: {}, offered: {}", heatNumber, tcNumber, subPoNumber, offeredQty);

        // Find inventory entries by heat number, TC number, and optional sub PO number
        List<InventoryEntry> entries = (subPoNumber != null && !subPoNumber.isEmpty())
                ? inventoryEntryRepository.findAllByHeatNumberAndTcNumberAndSubPoNumber(heatNumber, tcNumber, subPoNumber)
                : inventoryEntryRepository.findAllByHeatNumberAndTcNumber(heatNumber, tcNumber);

        if (entries == null || entries.isEmpty()) {
            if (subPoNumber != null && !subPoNumber.isEmpty()) {
                entries = inventoryEntryRepository.findAllByHeatNumberAndTcNumber(heatNumber, tcNumber);
            }
        }

        if (entries == null || entries.isEmpty()) {
            logger.warn("Inventory entry not found for heat: {}, TC: {}, Sub PO: {}", heatNumber, tcNumber, subPoNumber);
            return null;
        }
        InventoryEntry entry = entries.stream()
                .filter(e -> e.getQtyLeftForInspection() != null && e.getQtyLeftForInspection().compareTo(BigDecimal.ZERO) > 0)
                .findFirst()
                .orElse(entries.get(entries.size() - 1));

        // Validate that offered quantity deduction doesn't exceed TC Qty Remaining
        if (offeredQty.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal tcQtyRemaining = entry.getQtyLeftForInspection() != null ? entry.getQtyLeftForInspection()
                    : BigDecimal.ZERO;
            if (offeredQty.compareTo(tcQtyRemaining) > 0) {
                logger.warn("⚠️ Offered quantity {} exceeds TC Qty Remaining {} for heat: {}, TC: {}. Adjusting offered deduction to remaining quantity.",
                        offeredQty, tcQtyRemaining, heatNumber, tcNumber);
                offeredQty = tcQtyRemaining;
            }
        }

        // Update offered quantity (add to existing)
        BigDecimal currentOffered = entry.getOfferedQuantity() != null ? entry.getOfferedQuantity() : BigDecimal.ZERO;
        BigDecimal newOfferedQty = currentOffered.add(offeredQty);
        if (newOfferedQty.compareTo(BigDecimal.ZERO) < 0) {
            newOfferedQty = BigDecimal.ZERO;
        }
        entry.setOfferedQuantity(newOfferedQty);

        // Recalculate qty_left_for_inspection
        BigDecimal tcQty = entry.getTcQuantity() != null ? entry.getTcQuantity() : BigDecimal.ZERO;
        BigDecimal qtyLeft = tcQty.subtract(newOfferedQty);
        if (qtyLeft.compareTo(BigDecimal.ZERO) < 0) {
            qtyLeft = BigDecimal.ZERO;
        }
        entry.setQtyLeftForInspection(qtyLeft);

        // Update status based on remaining quantity
        entry.recalculateStatus();

        // Save updated entry
        InventoryEntry updatedEntry = inventoryEntryRepository.save(entry);
        logger.info("Inventory quantities updated: offered={}, left={}, status={}",
                newOfferedQty, qtyLeft, updatedEntry.getStatus());

        return mapEntityToResponse(updatedEntry);
    }

    /**
     * Validate inventory request DTO
     */
    private void validateInventoryRequest(InventoryEntryRequestDto dto) {
        if (dto.getVendorCode() == null || dto.getVendorCode().trim().isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Vendor code is required"));
        }
        if (dto.getSupplierName() == null || dto.getSupplierName().trim().isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Supplier name is required"));
        }
        if (dto.getRawMaterial() == null || dto.getRawMaterial().trim().isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Raw material is required"));
        }
        if (dto.getHeatNumber() == null || dto.getHeatNumber().trim().isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Heat number is required"));
        }
    }

    /**
     * Map request DTO to entity
     */
    private void mapRequestToEntity(InventoryEntryRequestDto dto, InventoryEntry entity) {
        entity.setVendorCode(dto.getVendorCode());
        entity.setVendorName(dto.getVendorName());
        entity.setCompanyId(dto.getCompanyId());
        entity.setCompanyName(dto.getCompanyName());
        entity.setSupplierName(dto.getSupplierName());
        entity.setUnitName(dto.getUnitName());
        entity.setSupplierAddress(dto.getSupplierAddress());
        entity.setRawMaterial(dto.getRawMaterial());
        entity.setGradeSpecification(dto.getGradeSpecification());
        entity.setLengthOfBars(dto.getLengthOfBars());
        entity.setHeatNumber(dto.getHeatNumber());
        entity.setTcNumber(dto.getTcNumber());
        entity.setTcDate(parseDate(dto.getTcDate()));
        entity.setTcQuantity(dto.getTcQuantity());
        
        // If it's a fresh entry, keep qtyLeftForInspection in sync with tcQuantity
        if (entity.getStatus() == InventoryEntry.InventoryStatus.FRESH_PO) {
            entity.setQtyLeftForInspection(dto.getTcQuantity());
        }
        
        entity.setSubPoNumber(dto.getSubPoNumber());
        entity.setSubPoDate(parseDate(dto.getSubPoDate()));
        entity.setSubPoQty(dto.getSubPoQty());
        entity.setInvoiceNumber(dto.getInvoiceNumber());
        entity.setInvoiceDate(parseDate(dto.getInvoiceDate()));
        entity.setUnitOfMeasurement(dto.getUnitOfMeasurement());
        entity.setRateOfMaterial(dto.getRateOfMaterial());
        entity.setRateOfGst(dto.getRateOfGst());
        entity.setBaseValuePo(dto.getBaseValuePo());
        entity.setTotalPo(dto.getTotalPo());
        entity.setNumberOfBundles(dto.getNumberOfBundles());
    }

    /**
     * Map entity to response DTO
     */
    private InventoryEntryResponseDto mapEntityToResponse(InventoryEntry entity) {
        InventoryEntryResponseDto dto = new InventoryEntryResponseDto();
        dto.setId(entity.getId());
        dto.setVendorCode(entity.getVendorCode());
        dto.setVendorName(entity.getVendorName());
        dto.setCompanyId(entity.getCompanyId());
        dto.setCompanyName(entity.getCompanyName());
        dto.setSupplierName(entity.getSupplierName());
        dto.setUnitName(entity.getUnitName());
        dto.setSupplierAddress(entity.getSupplierAddress());
        dto.setRawMaterial(entity.getRawMaterial());
        dto.setGradeSpecification(entity.getGradeSpecification());
        dto.setLengthOfBars(entity.getLengthOfBars());
        dto.setHeatNumber(entity.getHeatNumber());
        dto.setTcNumber(entity.getTcNumber());
        dto.setTcDate(entity.getTcDate());
        dto.setTcQuantity(entity.getTcQuantity());
        dto.setOfferedQuantity(entity.getOfferedQuantity());
        dto.setQtyLeftForInspection(entity.getQtyLeftForInspection());
        dto.setSubPoNumber(entity.getSubPoNumber());
        dto.setSubPoDate(entity.getSubPoDate());
        dto.setSubPoQty(entity.getSubPoQty());
        dto.setInvoiceNumber(entity.getInvoiceNumber());
        dto.setInvoiceDate(entity.getInvoiceDate());
        dto.setUnitOfMeasurement(entity.getUnitOfMeasurement());
        dto.setRateOfMaterial(entity.getRateOfMaterial());
        dto.setRateOfGst(entity.getRateOfGst());
        dto.setBaseValuePo(entity.getBaseValuePo());
        dto.setTotalPo(entity.getTotalPo());
        dto.setStatus(entity.getStatus() != null ? entity.getStatus().name() : null);
        dto.setCreatedAt(entity.getCreatedDate());
        dto.setUpdatedAt(entity.getUpdatedDate());
        dto.setNumberOfBundles(entity.getNumberOfBundles());
        dto.setTcFilePath(entity.getTcFilePath());
        return dto;
    }

    /**
     * Parse date string to LocalDate
     */
    private LocalDate parseDate(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(dateStr, DATE_FORMATTER);
        } catch (Exception e) {
            logger.warn("Failed to parse date: {}", dateStr);
            return null;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByTcNumber(String tcNumber, String vendorCode) {
        logger.info("Checking if TC number {} exists for vendor: {}", tcNumber, vendorCode);
        return inventoryEntryRepository.existsByTcNumberAndVendorCode(tcNumber, vendorCode);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTcNumberTaken(String tcNumber, Long excludeId) {
        if (tcNumber == null || tcNumber.trim().isEmpty()) {
            return false;
        }
        String tc = tcNumber.trim();
        if (excludeId != null) {
            String ownTc = inventoryEntryRepository.findById(excludeId)
                    .map(InventoryEntry::getTcNumber)
                    .orElse(null);
            if (ownTc != null && ownTc.trim().equalsIgnoreCase(tc)) {
                return false; // unchanged TC on edit – shared with its own sibling heat rows
            }
        }
        return inventoryEntryRepository.existsByNormalizedTcNumber(tc);
    }

    private static final long TC_FILE_MAX_BYTES = 5L * 1024 * 1024;
    private static final String TC_FILE_REQUIRED = "TC Document PDF is required.";

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private BusinessException tcFileError(String message) {
        return new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_INVALID,
                AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION, message));
    }

    /**
     * Checks the TC document (real PDF, max 5 MB) and uploads it as tc_{vendor}_{tc}_{time}.pdf.
     * The vendor's own file name / extension is never used. Any failure stops the save.
     */
    @Override
    public String uploadTcDocument(String base64, String vendorCode, String tcNumber) {
        if (isBlank(base64)) throw tcFileError(TC_FILE_REQUIRED);
        return uploadTcFile(base64, vendorCode, tcNumber);
    }

    private String uploadTcFile(String base64, String vendorCode, String tcNumber) {
        byte[] bytes;
        try {
            bytes = azureBlobStorageService.decodeBase64(base64.trim());
        } catch (IllegalArgumentException e) {
            throw tcFileError("TC Document could not be read. Please select the PDF again.");
        }
        if (bytes.length == 0) throw tcFileError(TC_FILE_REQUIRED);
        if (bytes.length > TC_FILE_MAX_BYTES) throw tcFileError("TC Document is larger than 5 MB.");
        if (bytes.length < 5 || bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D' || bytes[3] != 'F' || bytes[4] != '-') {
            throw tcFileError("TC Document must be a PDF file.");
        }
        String blobName = String.format("tc_%s_%s_%d.pdf",
                String.valueOf(vendorCode).replaceAll("[^a-zA-Z0-9_-]", "_"),
                String.valueOf(tcNumber).trim().replaceAll("[^a-zA-Z0-9_-]", "_"),
                System.currentTimeMillis());
        String path;
        try {
            path = azureBlobStorageService.uploadBase64File(base64, blobName);
        } catch (Exception e) {
            logger.error("TC file upload failed for vendor {} TC {}: {}", vendorCode, tcNumber, e.getMessage());
            throw tcFileError("TC Document upload failed. Please try again.");
        }
        if (isBlank(path)) throw tcFileError("TC Document upload failed. Please try again.");
        return path;
    }

    /** TC-level fields (same for every heat of one TC); heat, quantity, sub-PO and invoice stay per heat. */
    private void copyTcDetails(InventoryEntry from, InventoryEntry to) {
        to.setTcNumber(from.getTcNumber());
        to.setTcDate(from.getTcDate());
        to.setTcFilePath(from.getTcFilePath());
        to.setSupplierName(from.getSupplierName());
        to.setUnitName(from.getUnitName());
        to.setSupplierAddress(from.getSupplierAddress());
        to.setRawMaterial(from.getRawMaterial());
        to.setGradeSpecification(from.getGradeSpecification());
        to.setLengthOfBars(from.getLengthOfBars());
        to.setUnitOfMeasurement(from.getUnitOfMeasurement());
    }

    private BusinessException tcDuplicateException(String tcNumber) {
        return new BusinessException(
                new ErrorDetails(AppConstant.ERROR_CODE_INVALID,
                        AppConstant.ERROR_TYPE_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_VALIDATION,
                        "TC Number '" + (tcNumber == null ? "" : tcNumber.trim()) + "' already exists in the system."));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByTcNumberAndSupplierName(String tcNumber, String supplierName) {
        return existsByTcNumberAndSupplierName(tcNumber, supplierName, null);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByTcNumberAndSupplierName(String tcNumber, String supplierName, Long excludeId) {
        if (tcNumber == null || tcNumber.trim().isEmpty() || supplierName == null || supplierName.trim().isEmpty()) {
            return false;
        }
        logger.info("Checking if TC number '{}' exists for supplier '{}' (excludeId={}) across all vendors", tcNumber, supplierName, excludeId);
        return inventoryEntryRepository.existsByTcNumberAndSupplierName(tcNumber.trim(), supplierName.trim(), excludeId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<com.sarthi.dto.InventoryHistoryDto> getInventoryHistory(Long id) {
        logger.info("Fetching inventory history for entry ID: {}", id);
        
        InventoryEntry entry = inventoryEntryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "Inventory entry not found with ID: " + id)));

        String heatNumber = entry.getHeatNumber();
        // Since different inventory items might have same heat number but different TC number,
        // it's better to fetch by heat number and TC number if available, but currently we have findByHeatNumber.
        // Let's filter by TC number if needed, or just by HeatNumber. RmHeatQuantity has both.
        List<com.sarthi.entity.rawmaterial.RmHeatQuantity> heatQuantities = rmHeatQuantityRepository.findByHeatNumber(heatNumber);

        return heatQuantities.stream()
                .filter(hq -> entry.getTcNumber().equals(hq.getTcNumber())) // ensure TC matches
                .map(hq -> {
                    com.sarthi.dto.InventoryHistoryDto dto = new com.sarthi.dto.InventoryHistoryDto();
                    dto.setOfferedQuantity(hq.getOfferedQty());
                    
                    com.sarthi.entity.rawmaterial.RmInspectionDetails details = hq.getRmInspectionDetails();
                    if (details != null && details.getInspectionCall() != null) {
                        com.sarthi.entity.rawmaterial.InspectionCall ic = details.getInspectionCall();
                        dto.setInspectionCallNo(ic.getIcNumber());
                        dto.setInspectionDate(ic.getActualInspectionDate() != null ? ic.getActualInspectionDate() : ic.getDesiredInspectionDate());
                        dto.setStatus(ic.getStatus());
                        
                        // Check for certificate
                        java.util.Optional<com.sarthi.entity.certificate.CertificateStorage> certOpt = certificateStorageRepository.findByIcNumber(ic.getIcNumber());
                        if (certOpt.isPresent()) {
                            dto.setInspectionCertificateNo(ic.getIcNumber());
                            dto.setCertificateUrl("/api/certificate-storage/view/" + ic.getIcNumber() + ".pdf");
                        }
                    }
                    return dto;
                })
                .collect(Collectors.toList());
    }
}
