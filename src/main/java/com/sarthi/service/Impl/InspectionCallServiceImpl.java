package com.sarthi.service.Impl;

import com.sarthi.dto.IcDtos.*;

import com.sarthi.constant.AppConstant;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.entity.rawmaterial.*;
import com.sarthi.repository.InspectionModificationHistoryRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.repository.ercdiversion.ErcDiversionRequestRepository;
import com.sarthi.service.InspectionCallService;
import com.sarthi.service.InventoryEntryService;
import com.sarthi.util.IcNumberGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.lang.reflect.Field;
import java.util.Objects;

@Service
@Transactional
public class InspectionCallServiceImpl implements InspectionCallService {

    private static final Logger logger = LoggerFactory.getLogger(InspectionCallServiceImpl.class);

    private final InspectionCallRepository inspectionCallRepository;
    private final IcNumberGenerator icNumberGenerator;
    private final InventoryEntryService inventoryEntryService;

    private final InspectionModificationHistoryRepository modificationHistoryRepository;
    private final com.sarthi.repository.rawmaterial.RmHeatQuantityRepository heatQuantityRepository;
    private final com.sarthi.repository.rawmaterial.RmChemicalAnalysisRepository rmChemicalAnalysisRepository;
    private final com.sarthi.service.WorkflowService workflowService;
    private final com.sarthi.repository.SarthiIbsPoiMappingRepository ibsPoiMappingRepository;
    private final ErcDiversionRequestRepository ercDiversionRequestRepository;

    @Autowired(required = false)
    private ErcCallDuplicateValidator ercCallDuplicateValidator;

    @Autowired
    public InspectionCallServiceImpl(
            InspectionCallRepository inspectionCallRepository,
            IcNumberGenerator icNumberGenerator,
            InventoryEntryService inventoryEntryService,
            InspectionModificationHistoryRepository modificationHistoryRepository,
            com.sarthi.repository.rawmaterial.RmHeatQuantityRepository heatQuantityRepository,
            com.sarthi.repository.rawmaterial.RmChemicalAnalysisRepository rmChemicalAnalysisRepository,
            com.sarthi.service.WorkflowService workflowService,
            com.sarthi.repository.SarthiIbsPoiMappingRepository ibsPoiMappingRepository,
            ErcDiversionRequestRepository ercDiversionRequestRepository) {
        this.inspectionCallRepository = inspectionCallRepository;
        this.icNumberGenerator = icNumberGenerator;
        this.inventoryEntryService = inventoryEntryService;
        this.modificationHistoryRepository = modificationHistoryRepository;
        this.heatQuantityRepository = heatQuantityRepository;
        this.rmChemicalAnalysisRepository = rmChemicalAnalysisRepository;
        this.workflowService = workflowService;
        this.ibsPoiMappingRepository = ibsPoiMappingRepository;
        this.ercDiversionRequestRepository = ercDiversionRequestRepository;
    }

    @Override
    public InspectionCall createInspectionCall(
            InspectionCallRequestDto icRequest,
            RmInspectionDetailsRequestDto rmRequest) {
        logger.info("========== CREATE RAW MATERIAL INSPECTION CALL ==========");
        logger.info("IC Request: {}", icRequest);
        logger.info("RM Details: {}", rmRequest);

        // Block vendor if chargeable cancellation payment is pending
        if (icRequest.getVendorId() != null && !icRequest.getVendorId().isBlank()
                && workflowService.isPlantBlockedForCallRaising(
                        icRequest.getPlaceOfInspection(), icRequest.getVendorId())) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.INTER_SERVER_ERROR,
                    AppConstant.ERROR_TYPE_CODE_INTERNAL,
                    AppConstant.ERROR_TYPE_ERROR,
                    "Call raising is blocked for Place of Inspection ("
                    + icRequest.getPlaceOfInspection() + ") due to pending cancellation charges. "
                    + "Please clear outstanding payment in Payment Details module."));
        }

        if (ercCallDuplicateValidator != null) {
            ercCallDuplicateValidator.validateNoDuplicateActiveCall(icRequest);
        }

        // Block if IBS Vendor Code is not configured for this place of inspection
        if (icRequest.getPlaceOfInspection() != null && !icRequest.getPlaceOfInspection().isBlank()) {
            java.util.Optional<com.sarthi.entity.IBS.SarthiIbsPoiMapping> ibsMapping =
                    ibsPoiMappingRepository.findBestMatch(icRequest.getPlaceOfInspection(), "erc");
            if (ibsMapping.isEmpty() || ibsMapping.get().getIbsVendorCode() == null
                    || ibsMapping.get().getIbsVendorCode().isBlank()) {
                throw new BusinessException(new ErrorDetails(
                        AppConstant.INTER_SERVER_ERROR,
                        AppConstant.ERROR_TYPE_CODE_INTERNAL,
                        AppConstant.ERROR_TYPE_ERROR,
                        "Call raising is blocked: IBS Vendor Code is not configured for Place of Inspection ("
                        + icRequest.getPlaceOfInspection() + "). Please contact RITES admin to update the IBS mapping."));
            }
        }

        InspectionCall inspectionCall = new InspectionCall();

        // Generate IC Number with daily sequence reset
        LocalDate today = LocalDate.now();
        long dailySequence = inspectionCallRepository.countByTypeOfCallAndCreatedDate("Raw Material", today) + 1;
        String icNumber = icNumberGenerator.generateIcNumber("Raw Material", dailySequence);
        while (inspectionCallRepository.existsByIcNumber(icNumber)
                || ercDiversionRequestRepository.existsByRequestNo(icNumber)) {
            dailySequence++;
            icNumber = icNumberGenerator.generateIcNumber("Raw Material", dailySequence);
        }
        logger.info("Generated IC Number: {} (Daily Sequence: {})", icNumber, dailySequence);

        inspectionCall.setIcNumber(icNumber);
        inspectionCall.setPoNo(icRequest.getPoNo());
        inspectionCall.setPoSerialNo(icRequest.getPoSerialNo());
        inspectionCall.setTypeOfCall(icRequest.getTypeOfCall());
        inspectionCall.setErcType(icRequest.getErcType());
        inspectionCall.setStatus(icRequest.getStatus());
        inspectionCall.setVendorId(icRequest.getVendorId());
        inspectionCall.setPlaceOfInspection(icRequest.getPlaceOfInspection());

        inspectionCall.setDesiredInspectionDate(
                LocalDate.parse(icRequest.getDesiredInspectionDate()));

        if (icRequest.getActualInspectionDate() != null) {
            inspectionCall.setActualInspectionDate(
                    LocalDate.parse(icRequest.getActualInspectionDate()));
        }

        inspectionCall.setCompanyId(icRequest.getCompanyId());
        inspectionCall.setCompanyName(icRequest.getCompanyName());
        inspectionCall.setUnitId(icRequest.getUnitId());
        inspectionCall.setUnitName(icRequest.getUnitName());
        inspectionCall.setUnitAddress(icRequest.getUnitAddress());
        inspectionCall.setRemarks(icRequest.getRemarks());

        inspectionCall.setCreatedBy(icRequest.getCreatedBy());
        inspectionCall.setUpdatedBy(icRequest.getUpdatedBy());
        inspectionCall.setCreatedAt(LocalDateTime.now());
        inspectionCall.setUpdatedAt(LocalDateTime.now());

        String nature = icRequest.getCallNature() != null ? icRequest.getCallNature()
                : ("DIVERTED".equalsIgnoreCase(icRequest.getCallCategory()) ? "DIVERTED" : "FRESH");
        inspectionCall.setCallNature(nature);
        if (icRequest.getCallCategory() != null) {
            inspectionCall.setCallCategory(icRequest.getCallCategory());
        }
        inspectionCall.setIsDivertedMaterial("DIVERTED".equalsIgnoreCase(nature)
                || "DIVERTED".equalsIgnoreCase(icRequest.getCallCategory())
                || Boolean.TRUE.equals(icRequest.getIsDivertedMaterial()));
        if (icRequest.getDiversionRequestNo() != null) {
            inspectionCall.setDiversionRequestNo(icRequest.getDiversionRequestNo());
        }
        if (icRequest.getSourceIcNo() != null) {
            inspectionCall.setSourceIcNo(icRequest.getSourceIcNo());
        }

        // ================== RM INSPECTION DETAILS ==================
        RmInspectionDetails rmDetails = new RmInspectionDetails();
        rmDetails.setInspectionCall(inspectionCall);
        inspectionCall.setRmInspectionDetails(rmDetails);

        rmDetails.setItemDescription(rmRequest.getItemDescription());
        rmDetails.setItemQuantity(rmRequest.getItemQuantity());
        rmDetails.setConsigneeZonalRailway(rmRequest.getConsigneeZonalRailway());
        if (rmRequest.getHeatQuantities() != null && !rmRequest.getHeatQuantities().isEmpty()) {
            String distinctHeats = rmRequest.getHeatQuantities().stream()
                    .map(RmHeatQuantityRequestDto::getHeatNumber)
                    .filter(h -> h != null && !h.trim().isEmpty())
                    .map(String::trim)
                    .distinct()
                    .collect(java.util.stream.Collectors.joining(","));
            rmDetails.setHeatNumbers(distinctHeats.isEmpty() ? rmRequest.getHeatNumbers() : distinctHeats);
        } else {
            rmDetails.setHeatNumbers(rmRequest.getHeatNumbers());
        }
        rmDetails.setTcNumber(rmRequest.getTcNumber());

        if (rmRequest.getTcDate() != null) {
            rmDetails.setTcDate(LocalDate.parse(rmRequest.getTcDate()));
        }

        rmDetails.setTcQuantity(toBigDecimal(rmRequest.getTcQuantity()));
        rmDetails.setManufacturer(rmRequest.getManufacturer());
        rmDetails.setSupplierName(rmRequest.getSupplierName());
        rmDetails.setSupplierAddress(rmRequest.getSupplierAddress());

        rmDetails.setInvoiceNumber(rmRequest.getInvoiceNumber());
        if (rmRequest.getInvoiceDate() != null) {
            rmDetails.setInvoiceDate(LocalDate.parse(rmRequest.getInvoiceDate()));
        }

        rmDetails.setSubPoNumber(rmRequest.getSubPoNumber());
        if (rmRequest.getSubPoDate() != null) {
            rmDetails.setSubPoDate(LocalDate.parse(rmRequest.getSubPoDate()));
        }

        rmDetails.setSubPoQty(rmRequest.getSubPoQty());
        rmDetails.setTotalOfferedQtyMt(toBigDecimal(rmRequest.getTotalOfferedQtyMt()));
        rmDetails.setOfferedQtyErc(rmRequest.getOfferedQtyErc());
        rmDetails.setUnitOfMeasurement(rmRequest.getUnitOfMeasurement());

        rmDetails.setRateOfMaterial(toBigDecimal(rmRequest.getRateOfMaterial()));
        rmDetails.setRateOfGst(toBigDecimal(rmRequest.getRateOfGst()));
        rmDetails.setBaseValuePo(toBigDecimal(rmRequest.getBaseValuePo()));
        rmDetails.setTotalPo(toBigDecimal(rmRequest.getTotalPo()));

        rmDetails.setCreatedAt(LocalDateTime.now());
        rmDetails.setUpdatedAt(LocalDateTime.now());

        // ================== HEAT QUANTITIES ==================
        List<RmHeatQuantity> heatEntities = new ArrayList<>();

        if (rmRequest.getHeatQuantities() != null) {
            for (RmHeatQuantityRequestDto heatReq : rmRequest.getHeatQuantities()) {

                RmHeatQuantity heat = new RmHeatQuantity();
                heat.setRmInspectionDetails(rmDetails);

                heat.setHeatNumber(heatReq.getHeatNumber());
                heat.setManufacturer(heatReq.getManufacturer());
                heat.setOfferedQty(toBigDecimal(heatReq.getOfferedQty()));

                heat.setTcNumber(heatReq.getTcNumber());
                if (heatReq.getTcDate() != null) {
                    heat.setTcDate(LocalDate.parse(heatReq.getTcDate()));
                }

                heat.setTcQuantity(toBigDecimal(heatReq.getTcQuantity()));
                heat.setQtyLeft(toBigDecimal(heatReq.getQtyLeft()));
                heat.setQtyAccepted(toBigDecimal(heatReq.getQtyAccepted()));
                heat.setQtyRejected(toBigDecimal(heatReq.getQtyRejected()));
                heat.setRejectionReason(heatReq.getRejectionReason());

                heat.setCreatedAt(LocalDateTime.now());
                heat.setUpdatedAt(LocalDateTime.now());

                heatEntities.add(heat);

                // ================== UPDATE INVENTORY ==================
                // Update inventory offered quantity for this heat/TC combination
                // This joins the main transaction so it rolls back if workflow fails.
                try {
                    if (heatReq.getHeatNumber() != null && heatReq.getTcNumber() != null
                            && heatReq.getOfferedQty() != null) {
                        
                        String subPoNo = rmRequest.getSubPoNumber();
                        com.sarthi.dto.InventoryEntryResponseDto existingEntry = inventoryEntryService.getInventoryEntryByHeatAndTcAndSubPo(heatReq.getHeatNumber(), heatReq.getTcNumber(), subPoNo);
                        
                        if (existingEntry != null) {
                            logger.info("Updating inventory for Heat: {}, TC: {}, Sub PO: {}, Offered: {}",
                                    heatReq.getHeatNumber(), heatReq.getTcNumber(), subPoNo, heatReq.getOfferedQty());

                            inventoryEntryService.updateOfferedQuantity(
                                    heatReq.getHeatNumber(),
                                    heatReq.getTcNumber(),
                                    subPoNo,
                                    toBigDecimal(heatReq.getOfferedQty()));

                            logger.info("✅ Inventory updated successfully for Heat: {}", heatReq.getHeatNumber());
                        } else {
                            logger.warn("⚠️ Inventory entry not found for Heat: {}, TC: {}, Sub PO: {}. Skipping inventory update. Inspection call will still be created.", heatReq.getHeatNumber(), heatReq.getTcNumber(), subPoNo);
                        }
                    }
                } catch (Exception e) {
                    // Log error but don't fail the inspection call creation
                    logger.warn("⚠️ Failed to update inventory for Heat: {}, TC: {}. Error: {}",
                            heatReq.getHeatNumber(), heatReq.getTcNumber(), e.getMessage());
                }
            }
        }

        rmDetails.setHeatQuantities(heatEntities);

        // ================== CHEMICAL ANALYSIS ==================
        List<RmChemicalAnalysis> chemEntities = new ArrayList<>();

        if (rmRequest.getChemicalAnalysis() != null) {
            for (RmChemicalAnalysisRequestDto chemReq : rmRequest.getChemicalAnalysis()) {

                RmChemicalAnalysis chem = new RmChemicalAnalysis();
                chem.setRmInspectionDetails(rmDetails);

                chem.setHeatNumber(chemReq.getHeatNumber());
                chem.setCarbon(toBigDecimal(chemReq.getCarbon()));
                chem.setManganese(toBigDecimal(chemReq.getManganese()));
                chem.setSilicon(toBigDecimal(chemReq.getSilicon()));
                chem.setSulphur(toBigDecimal(chemReq.getSulphur()));
                chem.setPhosphorus(toBigDecimal(chemReq.getPhosphorus()));
                chem.setChromium(toBigDecimal(chemReq.getChromium()));

                chem.setCreatedAt(LocalDateTime.now());
                chem.setUpdatedAt(LocalDateTime.now());

                chemEntities.add(chem);
            }
        }

        rmDetails.setChemicalAnalysisList(chemEntities);

        InspectionCall savedIc = inspectionCallRepository.save(inspectionCall);

        // Trigger workflow ONLY on success of save, but inside the same transaction
        // so if workflow fails, the save is rolled back.
        String workflowName = "INSPECTION CALL";
        Integer createdByUserId = null;
        try {
            createdByUserId = Integer.valueOf(savedIc.getCreatedBy());
        } catch (NumberFormatException e) {
            logger.warn("⚠️ createdBy is not a valid integer: {}. Skipping workflow initiation.", savedIc.getCreatedBy());
        }

        if (createdByUserId != null) {
            workflowService.initiateWorkflow(
                    savedIc.getIcNumber(),
                    createdByUserId,
                    workflowName,
                    "560001"
            );
            logger.info("✅ Workflow initiated for IC: {}", savedIc.getIcNumber());
        }

        return savedIc;
    }

    private BigDecimal toBigDecimal(Double value) {
        return value != null ? BigDecimal.valueOf(value) : null;
    }

    @Override
    public boolean checkIfCallExistsForPoSerial(String poSerialNo) {
        logger.info("Checking if inspection call exists for PO Serial No: {}", poSerialNo);
        boolean exists = inspectionCallRepository.existsByPoSerialNo(poSerialNo);
        logger.info("Inspection call exists for PO Serial No {}: {}", poSerialNo, exists);
        return exists;
    }


    @Override
    @Transactional
    public InspectionCall modifyInspectionCall(
            String icNumber,
            InspectionCallRequestDto icDto,
            RmInspectionDetailsRequestDto rmDto) {

        InspectionCall inspection =
                inspectionCallRepository
                        .findByIcNumber(icNumber)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Inspection Call Not Found"));

        RmInspectionDetails rmDetails =
                inspection.getRmInspectionDetails();

        // Validate: Decrease in call quantity should not be allowed
        if (rmDto != null && rmDetails != null) {
            if (rmDto.getOfferedQtyErc() != null && rmDetails.getOfferedQtyErc() != null) {
                if (rmDto.getOfferedQtyErc() < rmDetails.getOfferedQtyErc()) {
                    throw new IllegalArgumentException("Modification not allowed: Call quantity cannot be decreased. Previous quantity: " 
                            + rmDetails.getOfferedQtyErc() + ", entered: " + rmDto.getOfferedQtyErc());
                }
            }
            if (rmDto.getTotalOfferedQtyMt() != null && rmDetails.getTotalOfferedQtyMt() != null) {
                if (java.math.BigDecimal.valueOf(rmDto.getTotalOfferedQtyMt()).compareTo(rmDetails.getTotalOfferedQtyMt()) < 0) {
                    throw new IllegalArgumentException("Modification not allowed: Call quantity cannot be decreased. Previous quantity: " 
                            + rmDetails.getTotalOfferedQtyMt() + " MT, entered: " + rmDto.getTotalOfferedQtyMt() + " MT");
                }
            }
        }

        // =====================================================
        // PROCESS INSPECTION CALL DTO
        // =====================================================

        processDtoFields(
                icDto,
                inspection,
                inspection,
                "inspection_call",
                1,
                icDto.getUpdatedBy());

        // =====================================================
        // PROCESS RM DETAILS DTO
        // =====================================================

        processDtoFields(
                rmDto,
                rmDetails,
                inspection,
                "rm_inspection_details",
                1,
                icDto.getUpdatedBy());

        // =====================================================
        // PROCESS HEAT QUANTITIES
        // =====================================================
        if (rmDto.getHeatQuantities() != null) {
            List<RmHeatQuantity> existingHeats = heatQuantityRepository.findByRmDetailId(Math.toIntExact(rmDetails.getId()));
            String subPoNo = rmDto.getSubPoNumber() != null && !rmDto.getSubPoNumber().trim().isEmpty()
                    ? rmDto.getSubPoNumber()
                    : rmDetails.getSubPoNumber();
            java.util.Set<Long> matchedExistingIds = new java.util.HashSet<>();
            List<RmHeatQuantity> updatedHeatList = new ArrayList<>();

            // 1. Update existing heats or insert new ones (matching by BOTH heatNumber and tcNumber)
            for (RmHeatQuantityRequestDto dto : rmDto.getHeatQuantities()) {
                if (dto.getHeatNumber() == null || dto.getHeatNumber().trim().isEmpty()) {
                    continue;
                }

                String heatNo = dto.getHeatNumber().trim();
                String tcNo = dto.getTcNumber() != null ? dto.getTcNumber().trim() : "";

                RmHeatQuantity heat = existingHeats.stream()
                        .filter(existing -> existing.getId() != null
                                && !matchedExistingIds.contains(existing.getId())
                                && heatNo.equalsIgnoreCase(existing.getHeatNumber())
                                && (tcNo.isEmpty() && (existing.getTcNumber() == null || existing.getTcNumber().trim().isEmpty())
                                || !tcNo.isEmpty() && tcNo.equalsIgnoreCase(existing.getTcNumber())))
                        .findFirst()
                        .orElse(null);

                if (heat != null) {
                    matchedExistingIds.add(heat.getId());

                    // Inventory Adjustment: Compare old and new values for the same TC
                    BigDecimal oldQty = heat.getOfferedQty() != null ? heat.getOfferedQty() : BigDecimal.ZERO;
                    BigDecimal newQty = toBigDecimal(dto.getOfferedQty()) != null ? toBigDecimal(dto.getOfferedQty()) : BigDecimal.ZERO;
                    BigDecimal difference = newQty.subtract(oldQty);

                    if (difference.compareTo(BigDecimal.ZERO) != 0 && !tcNo.isEmpty()) {
                        try {
                            logger.info("Adjusting inventory for heat: {}, TC: {}, Sub PO: {}, difference: {}", heatNo, tcNo, subPoNo, difference);
                            inventoryEntryService.updateOfferedQuantity(heatNo, tcNo, subPoNo, difference);
                        } catch (Exception e) {
                            logger.error("Failed to adjust inventory for heat: " + heatNo + ", TC: " + tcNo, e);
                        }
                    }

                    // Update existing RmHeatQuantity record
                    heat.setManufacturer(dto.getManufacturer());
                    heat.setOfferedQty(toBigDecimal(dto.getOfferedQty()));
                    heat.setTcNumber(dto.getTcNumber());
                    if (dto.getTcDate() != null && !dto.getTcDate().trim().isEmpty()) {
                        heat.setTcDate(LocalDate.parse(dto.getTcDate()));
                    } else {
                        heat.setTcDate(null);
                    }
                    heat.setTcQuantity(toBigDecimal(dto.getTcQuantity()));
                    heat.setQtyLeft(toBigDecimal(dto.getQtyLeft()));
                    heat.setQtyAccepted(toBigDecimal(dto.getQtyAccepted()));
                    heat.setQtyRejected(toBigDecimal(dto.getQtyRejected()));
                    heat.setRejectionReason(dto.getRejectionReason());
                    heat.setUpdatedAt(LocalDateTime.now());
                    RmHeatQuantity saved = heatQuantityRepository.save(heat);
                    if (difference.compareTo(BigDecimal.ZERO) != 0) {
                        saveModificationHistory(inspection, null, "rm_heat_quantities",
                                "offeredQty (heat " + heatNo + " / TC " + tcNo + ")", oldQty, newQty, icDto.getUpdatedBy());
                    }
                    updatedHeatList.add(saved);
                } else {
                    // Heat + TC combination is new: deduct new quantity from inventory
                    BigDecimal newQty = toBigDecimal(dto.getOfferedQty()) != null ? toBigDecimal(dto.getOfferedQty()) : BigDecimal.ZERO;
                    if (!tcNo.isEmpty() && newQty.compareTo(BigDecimal.ZERO) > 0) {
                        try {
                            logger.info("Deducting inventory for new heat: {}, TC: {}, Sub PO: {}, Qty: {}", heatNo, tcNo, subPoNo, newQty);
                            inventoryEntryService.updateOfferedQuantity(heatNo, tcNo, subPoNo, newQty);
                        } catch (Exception e) {
                            logger.error("Failed to deduct inventory for new heat: " + heatNo + ", TC: " + tcNo, e);
                        }
                    }

                    // Insert new RmHeatQuantity record
                    RmHeatQuantity newHeat = new RmHeatQuantity();
                    newHeat.setRmInspectionDetails(rmDetails);
                    newHeat.setHeatNumber(dto.getHeatNumber());
                    newHeat.setManufacturer(dto.getManufacturer());
                    newHeat.setOfferedQty(toBigDecimal(dto.getOfferedQty()));
                    newHeat.setTcNumber(dto.getTcNumber());
                    if (dto.getTcDate() != null && !dto.getTcDate().trim().isEmpty()) {
                        newHeat.setTcDate(LocalDate.parse(dto.getTcDate()));
                    }
                    newHeat.setTcQuantity(toBigDecimal(dto.getTcQuantity()));
                    newHeat.setQtyLeft(toBigDecimal(dto.getQtyLeft()));
                    newHeat.setQtyAccepted(toBigDecimal(dto.getQtyAccepted()));
                    newHeat.setQtyRejected(toBigDecimal(dto.getQtyRejected()));
                    newHeat.setRejectionReason(dto.getRejectionReason());
                    newHeat.setCreatedAt(LocalDateTime.now());
                    newHeat.setUpdatedAt(LocalDateTime.now());
                    RmHeatQuantity saved = heatQuantityRepository.save(newHeat);
                    recordRowChange(inspection, "rm_heat_quantities", "ADDED",
                            "heat " + newHeat.getHeatNumber() + " / TC " + newHeat.getTcNumber(), saved);
                    updatedHeatList.add(saved);
                }
            }

            // 2. Delete existing heats no longer present in request
            for (RmHeatQuantity existing : existingHeats) {
                if (existing.getId() != null && !matchedExistingIds.contains(existing.getId())) {
                    // Reinstate quantity to inventory
                    BigDecimal oldQty = existing.getOfferedQty();
                    if (oldQty != null && oldQty.compareTo(BigDecimal.ZERO) > 0 && existing.getHeatNumber() != null && existing.getTcNumber() != null) {
                        try {
                            logger.info("Reinstating inventory for deleted heat: {}, TC: {}, Sub PO: {}, Qty: {}", existing.getHeatNumber(), existing.getTcNumber(), subPoNo, oldQty);
                            inventoryEntryService.updateOfferedQuantity(existing.getHeatNumber(), existing.getTcNumber(), subPoNo, oldQty.negate());
                        } catch (Exception e) {
                            logger.error("Failed to reinstate inventory for deleted heat: " + existing.getHeatNumber() + ", TC: " + existing.getTcNumber(), e);
                        }
                    }
                    recordRowChange(inspection, "rm_heat_quantities", "DELETED",
                            "heat " + existing.getHeatNumber() + " / TC " + existing.getTcNumber(), existing);
                    heatQuantityRepository.delete(existing);
                }
            }

            rmDetails.setHeatQuantities(updatedHeatList);

            String distinctHeats = updatedHeatList.stream()
                    .map(RmHeatQuantity::getHeatNumber)
                    .filter(h -> h != null && !h.trim().isEmpty())
                    .map(String::trim)
                    .distinct()
                    .collect(java.util.stream.Collectors.joining(","));
            if (!distinctHeats.isEmpty()) {
                rmDetails.setHeatNumbers(distinctHeats);
            }
        }

        // =====================================================
        // PROCESS CHEMICAL ANALYSIS
        // =====================================================
        if (rmDto.getChemicalAnalysis() != null) {
            List<RmChemicalAnalysis> existingChems = rmChemicalAnalysisRepository.findByRmInspectionDetailsId(Math.toIntExact(rmDetails.getId()));
            java.util.Set<Long> matchedChemIds = new java.util.HashSet<>();
            List<RmChemicalAnalysis> updatedChemList = new ArrayList<>();

            for (RmChemicalAnalysisRequestDto dto : rmDto.getChemicalAnalysis()) {
                if (dto.getHeatNumber() == null || dto.getHeatNumber().trim().isEmpty()) {
                    continue;
                }

                String heatNo = dto.getHeatNumber().trim();
                RmChemicalAnalysis chem = existingChems.stream()
                        .filter(existing -> existing.getId() != null
                                && !matchedChemIds.contains(existing.getId())
                                && heatNo.equalsIgnoreCase(existing.getHeatNumber()))
                        .findFirst()
                        .orElse(null);

                if (chem != null) {
                    matchedChemIds.add(chem.getId());
                    // Update existing
                    chem.setCarbon(toBigDecimal(dto.getCarbon()));
                    chem.setManganese(toBigDecimal(dto.getManganese()));
                    chem.setSilicon(toBigDecimal(dto.getSilicon()));
                    chem.setSulphur(toBigDecimal(dto.getSulphur()));
                    chem.setPhosphorus(toBigDecimal(dto.getPhosphorus()));
                    chem.setChromium(toBigDecimal(dto.getChromium()));
                    chem.setUpdatedAt(LocalDateTime.now());
                    RmChemicalAnalysis saved = rmChemicalAnalysisRepository.save(chem);
                    updatedChemList.add(saved);
                } else {
                    // Insert new
                    RmChemicalAnalysis newChem = new RmChemicalAnalysis();
                    newChem.setRmInspectionDetails(rmDetails);
                    newChem.setHeatNumber(dto.getHeatNumber());
                    newChem.setCarbon(toBigDecimal(dto.getCarbon()));
                    newChem.setManganese(toBigDecimal(dto.getManganese()));
                    newChem.setSilicon(toBigDecimal(dto.getSilicon()));
                    newChem.setSulphur(toBigDecimal(dto.getSulphur()));
                    newChem.setPhosphorus(toBigDecimal(dto.getPhosphorus()));
                    newChem.setChromium(toBigDecimal(dto.getChromium()));
                    newChem.setCreatedAt(LocalDateTime.now());
                    newChem.setUpdatedAt(LocalDateTime.now());
                    RmChemicalAnalysis saved = rmChemicalAnalysisRepository.save(newChem);
                    updatedChemList.add(saved);
                }
            }

            // Delete chemical analyses no longer present in the request
            for (RmChemicalAnalysis existing : existingChems) {
                if (existing.getId() != null && !matchedChemIds.contains(existing.getId())) {
                    recordRowChange(inspection, "rm_chemical_analysis", "DELETED",
                            "chemical heat " + existing.getHeatNumber(), existing);
                    rmChemicalAnalysisRepository.delete(existing);
                }
            }

            rmDetails.setChemicalAnalysisList(updatedChemList);
        }

        // =====================================================
        // FINAL UPDATE
        // =====================================================

        inspection.setIsModified(true);

        inspection.setUpdatedBy(icDto.getUpdatedBy());

        inspection.setUpdatedAt(
                LocalDateTime.now());

        return inspectionCallRepository.save(inspection);
    }

    @Override
    public void processDtoFields(
            Object dto,
            Object entity,
            InspectionCall inspection,
            String tableName,
            Integer modificationVersion,
            String modifiedBy) {

        if (dto == null || entity == null) {
            return;
        }

        Field[] dtoFields =
                dto.getClass().getDeclaredFields();

        for (Field dtoField : dtoFields) {

            try {

                if (java.util.Collection.class.isAssignableFrom(dtoField.getType()) ||
                    java.util.Map.class.isAssignableFrom(dtoField.getType())) {
                    continue;
                }

                dtoField.setAccessible(true);

                Object newValue =
                        dtoField.get(dto);

                // skip null fields
                if (newValue == null) {
                    continue;
                }

                String fieldName =
                        dtoField.getName();

                Field entityField =
                        entity.getClass()
                                .getDeclaredField(fieldName);

                entityField.setAccessible(true);

                Object oldValue =
                        entityField.get(entity);

                // skip same values
                if (Objects.equals(
                        String.valueOf(oldValue),
                        String.valueOf(newValue))) {
                    continue;
                }

                // =================================================
                // UPDATE ENTITY
                // =================================================

                Class<?> targetType = entityField.getType();
                Object convertedValue = newValue;

                if (newValue != null) {
                    if (targetType.equals(LocalDate.class) && newValue instanceof String) {
                        convertedValue = LocalDate.parse((String) newValue);
                    } else if (targetType.equals(LocalDateTime.class) && newValue instanceof String) {
                        convertedValue = LocalDateTime.parse((String) newValue);
                    } else if (targetType.equals(BigDecimal.class)) {
                        if (newValue instanceof Double) {
                            convertedValue = BigDecimal.valueOf((Double) newValue);
                        } else if (newValue instanceof Integer) {
                            convertedValue = BigDecimal.valueOf((Integer) newValue);
                        } else if (newValue instanceof String) {
                            convertedValue = new BigDecimal((String) newValue);
                        }
                    } else if (targetType.equals(Long.class) || targetType.equals(long.class)) {
                        if (newValue instanceof Integer) {
                            convertedValue = ((Integer) newValue).longValue();
                        } else if (newValue instanceof String) {
                            convertedValue = Long.parseLong((String) newValue);
                        }
                    } else if (targetType.equals(Double.class) || targetType.equals(double.class)) {
                        if (newValue instanceof Integer) {
                            convertedValue = ((Integer) newValue).doubleValue();
                        } else if (newValue instanceof String) {
                            convertedValue = Double.parseDouble((String) newValue);
                        }
                    } else if (targetType.equals(Integer.class) || targetType.equals(int.class)) {
                        if (newValue instanceof String) {
                            convertedValue = Integer.parseInt((String) newValue);
                        }
                    }
                }

                entityField.set(entity, convertedValue);

                // =================================================
                // SAVE MODIFICATION HISTORY
                // =================================================

                saveModificationHistory(
                        inspection,
                        modificationVersion,
                        tableName,
                        fieldName,
                        oldValue,
                        newValue,
                        modifiedBy);

                logger.info(
                        "Field Updated :: {} -> {}",
                        fieldName,
                        newValue);

            } catch (NoSuchFieldException e) {

                logger.warn(
                        "Field Not Found In Entity :: {}",
                        dtoField.getName());

            } catch (Exception e) {

                logger.error(
                        "Error Updating Field :: {}",
                        dtoField.getName(),
                        e);
            }
        }
    }

    @Override
    public void saveModificationHistory(
            InspectionCall inspection,
            Integer modificationVersion,
            String tableName,
            String fieldName,
            Object oldValue,
            Object newValue,
            String modifiedBy) {

        writeHistory(inspection, tableName, fieldName, oldValue, newValue, "UPDATE", modifiedBy);
    }

    /**
     * Records a whole row added to or removed from a call on edit (e.g. a lot or heat), so deleted data is not lost.
     * changeType: ADDED / DELETED. rowLabel: e.g. "lot FJ 6/65 / heat J854502".
     */
    @Override
    public void recordRowChange(InspectionCall inspection, String tableName, String changeType, String rowLabel, Object row) {
        try {
            String snapshot = row == null ? null : new com.fasterxml.jackson.databind.ObjectMapper()
                    .findAndRegisterModules()
                    .writeValueAsString(rowSummary(row));
            boolean deleted = "DELETED".equalsIgnoreCase(changeType);
            writeHistory(inspection, tableName, rowLabel, deleted ? snapshot : null, deleted ? null : snapshot,
                    changeType.toUpperCase(), null);
        } catch (Exception e) {
            logger.warn("Could not record {} row history for {}: {}", changeType, inspection != null ? inspection.getIcNumber() : null, e.getMessage());
        }
    }

    /** Simple field → value map of an entity (skips relations / collections) for history snapshots. */
    private java.util.Map<String, Object> rowSummary(Object row) {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        for (Field f : row.getClass().getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            Class<?> t = f.getType();
            boolean simple = t.isPrimitive() || Number.class.isAssignableFrom(t) || CharSequence.class.isAssignableFrom(t)
                    || Boolean.class == t || java.time.temporal.Temporal.class.isAssignableFrom(t) || t.isEnum();
            if (!simple) continue;
            try { f.setAccessible(true); Object v = f.get(row); if (v != null) m.put(f.getName(), String.valueOf(v)); }
            catch (Exception ignored) { }
        }
        return m;
    }

    /** Logged-in user id from the login token; falls back to what the caller passed. */
    private String currentUserIdOr(String fallback) {
        try {
            org.springframework.security.core.Authentication auth =
                    org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof com.sarthi.entity.UserMaster u && u.getUserId() != null) {
                return String.valueOf(u.getUserId());
            }
        } catch (Exception ignored) { }
        return fallback;
    }

    /** One version number per edit request for a call: max recorded + 1, reused for every change in the same request. */
    private Integer versionForThisEdit(Long callId) {
        if (callId == null) return 1;
        String key = "sarthi.modVersion." + callId;
        try {
            org.springframework.web.context.request.RequestAttributes ra =
                    org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
            if (ra != null) {
                Object v = ra.getAttribute(key, org.springframework.web.context.request.RequestAttributes.SCOPE_REQUEST);
                if (v instanceof Integer i) return i;
                Integer max = modificationHistoryRepository.findMaxVersion(callId);
                Integer next = (max != null ? max : 0) + 1;
                ra.setAttribute(key, next, org.springframework.web.context.request.RequestAttributes.SCOPE_REQUEST);
                return next;
            }
        } catch (Exception ignored) { }
        Integer max = modificationHistoryRepository.findMaxVersion(callId);
        return (max != null ? max : 0) + 1;
    }

    private void writeHistory(InspectionCall inspection, String tableName, String fieldName,
                              Object oldValue, Object newValue, String changeType, String modifiedBy) {
        InspectionModificationHistory history =
                new InspectionModificationHistory();

        history.setInspectionCallId(
                inspection.getId());

        history.setIcNumber(
                inspection.getIcNumber());

        history.setModificationVersion(
                versionForThisEdit(inspection.getId()));

        history.setTableName(
                tableName);

        history.setFieldName(
                fieldName);

        history.setOldValue(
                oldValue != null
                        ? oldValue.toString()
                        : null);

        history.setNewValue(
                newValue != null
                        ? newValue.toString()
                        : null);

        history.setModifiedBy(
                currentUserIdOr(modifiedBy));

        history.setModifiedAt(
                LocalDateTime.now());

        history.setChangeType(changeType);

        modificationHistoryRepository.save(history);
    }
}
