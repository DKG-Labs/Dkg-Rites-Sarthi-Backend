package com.sarthi.service.Impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.dto.rawmaterial.RmIcCertWithDateDto;
import com.sarthi.dto.processmaterial.ProcessIcCertWithDateDto;
import com.sarthi.dto.IcDtos.FinalInspectionDetailsRequestDto;
import com.sarthi.dto.IcDtos.FinalInspectionLotDetailsRequestDto;
import com.sarthi.dto.IcDtos.InspectionCallRequestDto;
import com.sarthi.entity.finalmaterial.FinalInspectionDetails;
import com.sarthi.entity.finalmaterial.FinalInspectionLotDetails;
import com.sarthi.entity.finalmaterial.FinalProcessIcMapping;
import com.sarthi.entity.rawmaterial.InspectionCall;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.repository.InspectionCompleteDetailsRepository;
import com.sarthi.repository.finalmaterial.FinalInspectionDetailsRepository;
import com.sarthi.repository.finalmaterial.FinalInspectionLotDetailsRepository;
import com.sarthi.repository.finalmaterial.FinalProcessIcMappingRepository;
import com.sarthi.repository.ercdiversion.ErcDiversionRequestRepository;
import com.sarthi.repository.processmaterial.ProcessInspectionDetailsRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.service.FinalInspectionCallService;
import com.sarthi.service.InspectionCallService;
import com.sarthi.util.IcNumberGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service implementation for Final Inspection Call operations
 */
@Service
public class FinalInspectionCallServiceImpl implements FinalInspectionCallService {

    private static final Logger logger = LoggerFactory.getLogger(FinalInspectionCallServiceImpl.class);

    @Autowired
    private InspectionCallRepository inspectionCallRepository;

    @Autowired
    private FinalInspectionDetailsRepository finalInspectionDetailsRepository;

    @Autowired
    private FinalInspectionLotDetailsRepository finalInspectionLotDetailsRepository;

    @Autowired
    private FinalProcessIcMappingRepository finalProcessIcMappingRepository;

    @Autowired
    private InspectionCompleteDetailsRepository inspectionCompleteDetailsRepository;

    @Autowired
    private ProcessInspectionDetailsRepository processInspectionDetailsRepository;

    @Autowired
    private IcNumberGenerator icNumberGenerator;

    @Autowired
    private InspectionCallService inspectionCallService;

    @Autowired
    private com.sarthi.service.WorkflowService workflowService;

    @Autowired
    private com.sarthi.repository.ercdiversion.ErcDiversionItemRepository ercDiversionItemRepository;

    // Cert format: {RIO}/{callNo}/{ieShort}  e.g. N/EP-0907260002/S.K.P
    private static String extractCallNoFromCert(String certNo) {
        if (certNo == null) return certNo;
        String[] parts = certNo.split("/");
        return parts.length >= 2 ? parts[1] : certNo;
    }

    @Autowired
    private ErcDiversionRequestRepository ercDiversionRequestRepository;

    @Autowired(required = false)
    private ErcCallDuplicateValidator ercCallDuplicateValidator;

    private Optional<InspectionCall> findInspectionCallByCertOrCallNo(String certOrCallNo) {
        if (certOrCallNo == null || certOrCallNo.trim().isEmpty()) {
            return Optional.empty();
        }
        String clean = certOrCallNo.trim();
        Optional<InspectionCall> opt = inspectionCallRepository.findByIcNumber(clean);
        if (opt.isPresent()) {
            return opt;
        }

        // Try extracting call number from certificate format (e.g. N/EP-0814260008/S.K.P -> EP-0814260008)
        if (clean.matches("^[A-Z0-9/]+-.*")) {
            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("[^/]+/([^/]+)/");
            java.util.regex.Matcher matcher = pattern.matcher(clean);
            if (matcher.find()) {
                String extractedCallNo = matcher.group(1);
                opt = inspectionCallRepository.findByIcNumber(extractedCallNo);
                if (opt.isPresent()) {
                    return opt;
                }
            }
        }

        return Optional.empty();
    }

    @Override
    @Transactional
    public InspectionCall createFinalInspectionCall(
            InspectionCallRequestDto icRequest,
            FinalInspectionDetailsRequestDto finalDetails,
            List<FinalInspectionLotDetailsRequestDto> lotDetailsList) {
        logger.info("========== CREATE FINAL INSPECTION CALL ==========");
        logger.info("IC Request: {}", icRequest);
        logger.info("Final Details: {}", finalDetails);
        logger.info("Lot Details Count: {}", lotDetailsList != null ? lotDetailsList.size() : 0);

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

        // ================== 1. CREATE INSPECTION CALL ==================
        InspectionCall inspectionCall = new InspectionCall();

        // Generate IC Number with daily sequence reset
        LocalDate today = LocalDate.now();
        long dailySequence = inspectionCallRepository.countByTypeOfCallAndCreatedDate("Final", today) + 1;
        String icNumber = icNumberGenerator.generateIcNumber("Final", dailySequence);
        while (inspectionCallRepository.existsByIcNumber(icNumber)
                || ercDiversionRequestRepository.existsByRequestNo(icNumber)) {
            dailySequence++;
            icNumber = icNumberGenerator.generateIcNumber("Final", dailySequence);
        }
        logger.info("Generated IC Number: {} (Daily Sequence: {})", icNumber, dailySequence);

        inspectionCall.setIcNumber(icNumber);
        inspectionCall.setPoNo(icRequest.getPoNo());
        inspectionCall.setPoSerialNo(icRequest.getPoSerialNo());
        inspectionCall.setTypeOfCall(icRequest.getTypeOfCall());
        inspectionCall.setErcType(icRequest.getErcType());
        inspectionCall.setStatus(icRequest.getStatus());
        inspectionCall.setPlaceOfInspection(icRequest.getPlaceOfInspection());
        inspectionCall.setVendorId(icRequest.getVendorId());

        if (icRequest.getDesiredInspectionDate() != null) {
            inspectionCall.setDesiredInspectionDate(LocalDate.parse(icRequest.getDesiredInspectionDate()));
        }

        if (icRequest.getActualInspectionDate() != null) {
            inspectionCall.setActualInspectionDate(LocalDate.parse(icRequest.getActualInspectionDate()));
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

        inspectionCall = inspectionCallRepository.save(inspectionCall);
        logger.info("✅ Final Inspection Call saved with ID: {}", inspectionCall.getId());

        // ================== 2. CREATE FINAL INSPECTION DETAILS ==================
        FinalInspectionDetails finalInspectionDetails = new FinalInspectionDetails();
        finalInspectionDetails.setInspectionCall(inspectionCall);

        // ---- Resolve Process IC numbers (support both single and multi-select) ----
        List<String> processIcList = (finalDetails.getProcessIcNumbers() != null
                && !finalDetails.getProcessIcNumbers().isEmpty())
                ? finalDetails.getProcessIcNumbers()
                : (finalDetails.getProcessIcNumber() != null ? List.of(finalDetails.getProcessIcNumber())
                : List.of());

        String processIcNumbersCsv = processIcList.stream().collect(Collectors.joining(","));
        finalInspectionDetails.setProcessIcNumber(processIcNumbersCsv);

        // Set primary Process IC ID using the first IC in the list
        Optional<InspectionCall> processIcOpt = processIcList.isEmpty()
                ? Optional.empty()
                : findInspectionCallByCertOrCallNo(processIcList.get(0));
        if (processIcOpt.isPresent()) {
            finalInspectionDetails.setProcessIcId(processIcOpt.get().getId().longValue());
        }

        // ---- Resolve RM IC numbers (support both single and multi-select) ----
        List<String> rmIcList = (finalDetails.getRmIcNumbers() != null && !finalDetails.getRmIcNumbers().isEmpty())
                ? finalDetails.getRmIcNumbers()
                : (finalDetails.getRmIcNumber() != null ? List.of(finalDetails.getRmIcNumber()) : List.of());

        // For diverted calls: if no RM IC is provided by vendor, auto-resolve from the selected Process IC
        if (rmIcList.isEmpty() && !processIcList.isEmpty() &&
                (Boolean.TRUE.equals(inspectionCall.getIsDivertedMaterial())
                        || "DIVERTED".equalsIgnoreCase(inspectionCall.getCallCategory())
                        || "DIVERTED_PASSED".equalsIgnoreCase(inspectionCall.getCallCategory()))) {
            List<String> autoRm = inspectionCompleteDetailsRepository.findRmIcsByProcessCertificateNo(processIcList.get(0));
            if (autoRm != null && !autoRm.isEmpty()) {
                rmIcList = autoRm;
                logger.info("Auto-resolved RM ICs for diverted final call: {}", rmIcList);
            }
        }

        String rmIcNumbersCsv = rmIcList.stream().collect(Collectors.joining(","));
        finalInspectionDetails.setRmIcNumber(rmIcNumbersCsv);

        // Set primary RM IC ID using the first IC in the list
        Optional<InspectionCall> rmIcOpt = rmIcList.isEmpty()
                ? Optional.empty()
                : findInspectionCallByCertOrCallNo(rmIcList.get(0));
        if (rmIcOpt.isPresent()) {
            finalInspectionDetails.setRmIcId(rmIcOpt.get().getId().longValue());
        }

        finalInspectionDetails.setCompanyId(finalDetails.getCompanyId());
        finalInspectionDetails.setCompanyName(finalDetails.getCompanyName());
        finalInspectionDetails.setUnitId(finalDetails.getUnitId());
        finalInspectionDetails.setUnitName(finalDetails.getUnitName());
        finalInspectionDetails.setUnitAddress(finalDetails.getUnitAddress());

        finalInspectionDetails.setTotalLots(finalDetails.getTotalLots());
        finalInspectionDetails.setTotalOfferedQty(finalDetails.getTotalOfferedQty());
        finalInspectionDetails.setTotalAcceptedQty(null); // Will be set after inspection
        finalInspectionDetails.setTotalRejectedQty(null); // Will be set after inspection

        finalInspectionDetails = finalInspectionDetailsRepository.save(finalInspectionDetails);
        logger.info(" Final Inspection Details saved with ID: {}", finalInspectionDetails.getId());

        // ================== 3. CREATE FINAL INSPECTION LOT DETAILS ==================
        if (lotDetailsList != null && !lotDetailsList.isEmpty()) {
            for (FinalInspectionLotDetailsRequestDto lotDto : lotDetailsList) {
                FinalInspectionLotDetails lotDetails = new FinalInspectionLotDetails();

                lotDetails.setFinalDetailId(finalInspectionDetails.getId());
                lotDetails.setLotNumber(lotDto.getLotNumber());
                lotDetails.setHeatNumber(lotDto.getHeatNumber());
                lotDetails.setManufacturer(lotDto.getManufacturer());
                lotDetails.setManufacturerHeat(lotDto.getManufacturerHeat());
                lotDetails.setOfferedQty(lotDto.getOfferedQty());

                // Set No. of Bags - Use value from DTO if provided, otherwise calculate
                if (lotDto.getNoOfBags() != null && lotDto.getNoOfBags() > 0) {
                    lotDetails.setNoOfBags(lotDto.getNoOfBags());
                } else if (lotDto.getOfferedQty() != null) {
                    int bags = (int) Math.ceil((double) lotDto.getOfferedQty() / 50);
                    lotDetails.setNoOfBags(bags);
                }

                lotDetails.setQtyAccepted(null); // Will be set after inspection
                lotDetails.setQtyRejected(null); // Will be set after inspection
                lotDetails.setRejectionReason(null);

                // Set Process IC reference if available
                if (lotDto.getProcessIcNumber() != null && !lotDto.getProcessIcNumber().trim().isEmpty()) {
                    String procIcNo = lotDto.getProcessIcNumber().trim();
                    String primaryProcIc = procIcNo.contains(",") ? procIcNo.split(",")[0].trim() : procIcNo;
                    Optional<InspectionCall> processIcForLot = findInspectionCallByCertOrCallNo(primaryProcIc);
                    if (processIcForLot.isPresent()) {
                        lotDetails.setProcessIcId(processIcForLot.get().getId().longValue());
                    }
                    lotDetails.setProcessIcNumber(procIcNo);
                }

                finalInspectionLotDetailsRepository.save(lotDetails);
                logger.info("✅ Final Lot Details saved for Lot: {}", lotDto.getLotNumber());
            }
        }

        // ================== 4. CREATE FINAL PROCESS IC MAPPING ==================
        // Create mapping entries for each lot × each Process IC selected
        if (!processIcList.isEmpty() && lotDetailsList != null && !lotDetailsList.isEmpty()) {
            for (String processIcNumber : processIcList) {
                Optional<InspectionCall> processIcForMapping = findInspectionCallByCertOrCallNo(processIcNumber);
                if (!processIcForMapping.isPresent()) {
                    logger.warn("⚠️ Process IC not found for number: {}. Skipping mapping.", processIcNumber);
                    continue;
                }
                InspectionCall processIc = processIcForMapping.get();

                for (FinalInspectionLotDetailsRequestDto lotDto : lotDetailsList) {
                    FinalProcessIcMapping mapping = new FinalProcessIcMapping();

                    mapping.setFinalIcId(inspectionCall.getId().longValue());
                    mapping.setProcessIcId(processIc.getId().longValue());
                    mapping.setProcessIcNumber(processIcNumber);
                    mapping.setLotNumber(lotDto.getLotNumber());
                    mapping.setHeatNumber(lotDto.getHeatNumber());
                    mapping.setManufacturer(lotDto.getManufacturer());
                    mapping.setProcessQtyAccepted(lotDto.getOfferedQty());
                    mapping.setProcessIcDate(processIc.getDesiredInspectionDate());

                    finalProcessIcMappingRepository.save(mapping);
                    logger.info("✅ Final-Process IC Mapping saved: ProcessIC={} Lot={}", processIcNumber,
                            lotDto.getLotNumber());
                }
            }
        }

        logger.info("========== FINAL INSPECTION CALL CREATED SUCCESSFULLY ==========");
        logger.info("IC Number: {}", icNumber);
        logger.info("Total Lots: {}", lotDetailsList != null ? lotDetailsList.size() : 0);

        // Trigger workflow ONLY on success of save, but inside the same transaction
        // so if workflow fails, the save is rolled back.
        String workflowName = "INSPECTION CALL";
        Integer createdByUserId = null;
        try {
            createdByUserId = Integer.valueOf(inspectionCall.getCreatedBy());
        } catch (NumberFormatException e) {
            logger.warn("⚠️ createdBy is not a valid integer: {}. Skipping workflow initiation.", inspectionCall.getCreatedBy());
        }

        if (createdByUserId != null) {
            workflowService.initiateWorkflow(
                    inspectionCall.getIcNumber(),
                    createdByUserId,
                    workflowName,
                    "560001"
            );
            logger.info("✅ Workflow initiated for IC: {}", inspectionCall.getIcNumber());
        }

        return inspectionCall;
    }

    @Override
    public List<ProcessIcCertWithDateDto> getProcessIcCertificateNumbers(String vendorId) {
        logger.info("Fetching Process IC certificate numbers for vendor: {}", vendorId);
        List<Object[]> results = inspectionCompleteDetailsRepository
                .findProcessIcCertificateNumbersWithDateByVendor(vendorId);
        logger.info("Found {} certificate numbers", results.size());
        return results.stream()
                .map(row -> {
                        String certNo = (String) row[0];
                        LocalDateTime date = null;
                        if (row[1] != null) {
                                if (row[1] instanceof java.sql.Timestamp) {
                                        date = ((java.sql.Timestamp) row[1]).toLocalDateTime();
                                } else if (row[1] instanceof LocalDateTime) {
                                        date = (LocalDateTime) row[1];
                                }
                        }
                        return new ProcessIcCertWithDateDto(certNo, date);
                })
                .filter(dto -> dto.getCertificateNo() != null && !dto.getCertificateNo().isEmpty())
                .collect(Collectors.toList());
    }

    @Override
    public List<String> getRmIcNumbersByCertificateNo(String certificateNo) {
        logger.info("Fetching RM IC numbers for certificate: {}", certificateNo);
        List<String> rmIcNumbers = processInspectionDetailsRepository.findRmIcNumbersByCertificateNo(certificateNo);
        logger.info("Found {} RM IC numbers", rmIcNumbers.size());
        return rmIcNumbers;
    }

    @Override
    public List<String> getLotNumbersByRmIcNumber(String rmIcNumber) {
        logger.info("Fetching lot numbers for RM IC: {}", rmIcNumber);
        List<String> lotNumbers = processInspectionDetailsRepository.findLotNumbersByRmIcNumber(rmIcNumber);
        logger.info("Found {} lot numbers", lotNumbers.size());
        return lotNumbers;
    }

    // ==================== NEW METHODS FOR REVERSED DROPDOWN FLOW
    // ====================

    @Override
    public List<RmIcCertWithDateDto> getRmIcCertificateNumbers(String poSerialNo) {
        return getRmIcCertificateNumbers(poSerialNo, null);
    }

    @Override
    public List<RmIcCertWithDateDto> getRmIcCertificateNumbers(String poSerialNo, String callCategory) {
        logger.info("Fetching RM IC certificate numbers for PO Serial No: {}, callCategory: {}", poSerialNo, callCategory);
        List<Object[]> results;
        boolean isDiverted = "DIVERTED".equalsIgnoreCase(callCategory);

        if (isDiverted) {
            results = inspectionCompleteDetailsRepository
                    .findDivertedRmIcCertificateNumbersWithDateByPoSerialNo(poSerialNo);
        } else if ("FRESH".equalsIgnoreCase(callCategory)) {
            results = inspectionCompleteDetailsRepository
                    .findFreshCompletedRmIcCertificateNumbersWithDateByPoSerialNo(poSerialNo);
        } else {
            results = inspectionCompleteDetailsRepository
                    .findCompletedRmIcCertificateNumbersWithDateByPoSerialNo(poSerialNo);
        }
        logger.info("Found {} RM IC certificate numbers", results.size());

        Map<String, RmIcCertWithDateDto> certMap = new LinkedHashMap<>();
        for (Object[] row : results) {
            String certNo = (String) row[0];
            if (certNo == null || certNo.trim().isEmpty()) continue;
            certNo = certNo.trim();
            LocalDateTime date = null;
            if (row[1] != null) {
                if (row[1] instanceof java.sql.Timestamp) {
                    date = ((java.sql.Timestamp) row[1]).toLocalDateTime();
                } else if (row[1] instanceof LocalDateTime) {
                    date = (LocalDateTime) row[1];
                }
            }
            final LocalDateTime fDate = date;
            certMap.merge(certNo, new RmIcCertWithDateDto(certNo, fDate), (existing, replace) -> {
                if (existing.getCreatedAt() == null) return replace;
                if (replace.getCreatedAt() == null) return existing;
                return replace.getCreatedAt().isAfter(existing.getCreatedAt()) ? replace : existing;
            });
        }
        List<RmIcCertWithDateDto> allIcs = new ArrayList<>(certMap.values());

        if (allIcs.isEmpty() || isDiverted) return allIcs;

        List<String> callNos = allIcs.stream()
                .map(dto -> extractCallNoFromCert(dto.getCertificateNo()))
                .collect(Collectors.toList());
        List<String> divertedCallNos = ercDiversionRequestRepository.findDivertedSourceIcNos(callNos);

        if (!divertedCallNos.isEmpty()) {
            logger.info("Excluding {} diverted RM IC(s): {}", divertedCallNos.size(), divertedCallNos);
        }

        return allIcs.stream()
                .filter(dto -> !divertedCallNos.contains(extractCallNoFromCert(dto.getCertificateNo())))
                .collect(Collectors.toList());
    }

    @Override
    public List<ProcessIcCertWithDateDto> getDivertedProcessIcCertificateNumbers(String poSerialNo) {
        logger.info("Fetching Diverted Process IC certificate numbers for PO Serial No: {}", poSerialNo);
        List<Object[]> results = inspectionCompleteDetailsRepository
                .findDivertedProcessIcCertificateNumbersWithDateByPoSerialNo(poSerialNo);
        logger.info("Found {} Diverted Process IC certificate numbers", results.size());

        Map<String, ProcessIcCertWithDateDto> processCertMap = new LinkedHashMap<>();
        for (Object[] row : results) {
            String certNo = (String) row[0];
            if (certNo == null || certNo.trim().isEmpty()) continue;
            certNo = certNo.trim();
            LocalDateTime date = null;
            if (row[1] != null) {
                if (row[1] instanceof java.sql.Timestamp) {
                    date = ((java.sql.Timestamp) row[1]).toLocalDateTime();
                } else if (row[1] instanceof LocalDateTime) {
                    date = (LocalDateTime) row[1];
                }
            }
            final LocalDateTime fDate = date;
            processCertMap.merge(certNo, new ProcessIcCertWithDateDto(certNo, fDate), (existing, replace) -> {
                if (existing.getCreatedAt() == null) return replace;
                if (replace.getCreatedAt() == null) return existing;
                return replace.getCreatedAt().isAfter(existing.getCreatedAt()) ? replace : existing;
            });
        }
        return new ArrayList<>(processCertMap.values());
    }

    @Override
    public List<String> getRmIcsByProcessCertificate(String processCertificateNo) {
        logger.info("Fetching RM ICs for Process certificate: {}", processCertificateNo);
        return inspectionCompleteDetailsRepository.findRmIcsByProcessCertificateNo(processCertificateNo);
    }

    @Override
    public List<ProcessIcCertWithDateDto> getProcessIcCertificateNumbersByRmCertificate(String rmCertificateNo) {
        logger.info("Fetching Process IC certificate numbers for RM certificate: {}", rmCertificateNo);
        List<Object[]> results = inspectionCompleteDetailsRepository
                .findProcessIcNumbersWithDateByRmIcNumber(rmCertificateNo);
        logger.info("Found {} Process IC certificate numbers", results.size());
        return results.stream()
                .map(row -> {
                        String certNo = (String) row[0];
                        LocalDateTime date = null;
                        if (row[1] != null) {
                                if (row[1] instanceof java.sql.Timestamp) {
                                        date = ((java.sql.Timestamp) row[1]).toLocalDateTime();
                                } else if (row[1] instanceof LocalDateTime) {
                                        date = (LocalDateTime) row[1];
                                }
                        }
                        return new ProcessIcCertWithDateDto(certNo, date);
                })
                .filter(dto -> dto.getCertificateNo() != null && !dto.getCertificateNo().isEmpty())
                .collect(Collectors.toList());
    }

    @Override
    public List<String> getLotNumbersByRmAndProcessCertificates(String rmCertificateNo, String processCertificateNo) {
        logger.info("Fetching lot numbers for RM certificate: {} and Process certificate: {}", rmCertificateNo,
                processCertificateNo);
        List<String> lotNumbers = processInspectionDetailsRepository
                .findLotNumbersByRmAndProcessIcNumbers(rmCertificateNo, processCertificateNo);
        logger.info("Found {} lot numbers", lotNumbers.size());
        return lotNumbers;
    }

    @Override
    public List<String> getHeatNumbersByLotNumber(String lotNumber, String rmCertificateNo, String processCertificateNo) {
        logger.info("Fetching heat numbers for lot number: {}, RM certificate: {}, Process certificate: {}", lotNumber, rmCertificateNo, processCertificateNo);
        List<String> heatNumbers = processInspectionDetailsRepository.findHeatNumbersByLotNumber(lotNumber,
                rmCertificateNo, processCertificateNo);
        if (heatNumbers.isEmpty() && processCertificateNo != null && !processCertificateNo.isEmpty()) {
            String extractedCallNo = extractCallNoFromCert(processCertificateNo);
            if (!processCertificateNo.equals(extractedCallNo)) {
                heatNumbers = processInspectionDetailsRepository.findHeatNumbersByLotNumber(lotNumber,
                        rmCertificateNo, extractedCallNo);
            }
        }
        logger.info("Found {} heat numbers", heatNumbers.size());
        return heatNumbers;
    }

    @Override
    public List<ProcessIcCertWithDateDto> getProcessIcCertificateNumbersByMultipleRmCertificates(List<String> rmCertificateNos) {
        logger.info("Fetching Process IC certificate numbers for multiple RM certificates: {}", rmCertificateNos);
        List<Object[]> results = inspectionCompleteDetailsRepository
                .findProcessIcNumbersWithDateByMultipleRmIcNumbers(rmCertificateNos);
        logger.info("Found {} Process IC certificate numbers", results.size());

        List<ProcessIcCertWithDateDto> allIcs = results.stream()
                .map(row -> {
                        String certNo = (String) row[0];
                        LocalDateTime date = null;
                        if (row[1] != null) {
                                if (row[1] instanceof java.sql.Timestamp) {
                                        date = ((java.sql.Timestamp) row[1]).toLocalDateTime();
                                } else if (row[1] instanceof LocalDateTime) {
                                        date = (LocalDateTime) row[1];
                                }
                        }
                        return new ProcessIcCertWithDateDto(certNo, date);
                })
                .filter(dto -> dto.getCertificateNo() != null && !dto.getCertificateNo().isEmpty())
                .collect(Collectors.toList());

        if (allIcs.isEmpty()) return allIcs;

        // Exclude ICs that are already used as source in an active diversion request
        List<String> callNos = allIcs.stream()
                .map(dto -> extractCallNoFromCert(dto.getCertificateNo()))
                .collect(Collectors.toList());
        List<String> divertedCallNos = ercDiversionRequestRepository.findDivertedSourceIcNos(callNos);

        if (!divertedCallNos.isEmpty()) {
            logger.info("Excluding {} diverted Process IC(s): {}", divertedCallNos.size(), divertedCallNos);
        }

        return allIcs.stream()
                .filter(dto -> !divertedCallNos.contains(extractCallNoFromCert(dto.getCertificateNo())))
                .collect(Collectors.toList());
    }

    @Override
    public List<String> getLotNumbersByMultipleRmAndProcessCertificates(List<String> rmCertificateNos,
                                                                        List<String> processCertificateNos) {
        logger.info("Fetching lot numbers for multiple RM certificates: {} and Process certificates: {}",
                rmCertificateNos, processCertificateNos);
        List<String> cleanProcCerts = (processCertificateNos != null) ? processCertificateNos : java.util.Collections.emptyList();
        Set<String> expandedProcessCerts = new LinkedHashSet<>(cleanProcCerts);
        for (String cert : cleanProcCerts) {
            if (cert != null) {
                String callNo = extractCallNoFromCert(cert);
                if (callNo != null && !callNo.trim().isEmpty()) {
                    expandedProcessCerts.add(callNo.trim());
                }
            }
        }
        List<String> lotNumbers = processInspectionDetailsRepository
                .findLotNumbersByMultipleRmAndProcessIcNumbers(rmCertificateNos, new ArrayList<>(expandedProcessCerts));
        logger.info("Found {} lot numbers", lotNumbers.size());
        return lotNumbers;
    }

    @Override
    public Integer getOfferedEarlierQuantity(String heatNo, String lotNumber) {
        return getOfferedEarlierQuantity(heatNo, lotNumber, null, null);
    }

    @Override
    public Integer getOfferedEarlierQuantity(String heatNo, String lotNumber, String poNo, String poSerialNo) {
        logger.info("Fetching offered earlier quantity for heat: {}, lot: {}, poNo: {}, poSerialNo: {}", heatNo, lotNumber, poNo, poSerialNo);
        String cleanPoNo = (poNo != null && !poNo.trim().isEmpty()) ? poNo.trim() : null;
        String cleanPoSerialNo = (poSerialNo != null && !poSerialNo.trim().isEmpty()) ? poSerialNo.trim() : null;

        Integer quantity = finalInspectionLotDetailsRepository.sumOfferedQtyByHeatNumberAndLotNumberAndPo(
                heatNo, lotNumber, cleanPoNo, cleanPoSerialNo);
        logger.info("Offered earlier quantity: {}", quantity);
        int finalOffered = quantity != null ? quantity : 0;
        if (ercDiversionItemRepository != null && (lotNumber != null || heatNo != null)) {
            java.math.BigDecimal diverted = ercDiversionItemRepository.sumDivertedQuantityForSource(
                    cleanPoNo, heatNo, null, lotNumber);
            if (diverted != null && diverted.compareTo(java.math.BigDecimal.ZERO) > 0) {
                finalOffered += diverted.intValue();
            }
        }
        return finalOffered;
    }

    @Override
    @Transactional
    public InspectionCall modifyFinalInspectionCall(
            String icNumber,
            InspectionCallRequestDto icDto,
            FinalInspectionDetailsRequestDto finalDto,
            List<FinalInspectionLotDetailsRequestDto> lotDtoList) {

        logger.info("========== MODIFY FINAL INSPECTION CALL ==========");
        logger.info("IC Number: {}", icNumber);
        logger.info("IC Dto: {}", icDto);

        InspectionCall inspection = inspectionCallRepository.findByIcNumber(icNumber)
                .orElseThrow(() -> new RuntimeException("Inspection Call Not Found"));

        // 1. Update main InspectionCall using reflection helper
        if (icDto != null) {
            inspectionCallService.processDtoFields(
                    icDto,
                    inspection,
                    inspection,
                    "inspection_call",
                    1,
                    icDto.getUpdatedBy() != null ? icDto.getUpdatedBy() : "SYSTEM_USER"
            );
        }

        // Find existing final details
        FinalInspectionDetails finalDetails = finalInspectionDetailsRepository.findByIcId(inspection.getId().longValue())
                .orElseThrow(() -> new RuntimeException("Final Inspection Details Not Found"));

        // Validate: Decrease in call quantity should not be allowed
        int prevFinalQty = finalDetails.getTotalOfferedQty() != null ? finalDetails.getTotalOfferedQty() : 0;
        int newFinalQty = (finalDto != null && finalDto.getTotalOfferedQty() != null && finalDto.getTotalOfferedQty() > 0)
                ? finalDto.getTotalOfferedQty()
                : (lotDtoList != null ? lotDtoList.stream().mapToInt(l -> l.getOfferedQty() != null ? l.getOfferedQty() : 0).sum() : 0);
        if (prevFinalQty > 0 && newFinalQty > 0 && newFinalQty < prevFinalQty) {
            throw new IllegalArgumentException("Modification not allowed: Call quantity cannot be decreased. Previous quantity: " 
                    + prevFinalQty + ", entered: " + newFinalQty);
        }

        // 2. Update final details using reflection helper
        if (finalDto != null) {
            // Setup RM IC numbers multi-select if updated
            List<String> rmIcList = (finalDto.getRmIcNumbers() != null && !finalDto.getRmIcNumbers().isEmpty())
                    ? finalDto.getRmIcNumbers()
                    : (finalDto.getRmIcNumber() != null ? List.of(finalDto.getRmIcNumber()) : List.of());
            if (!rmIcList.isEmpty()) {
                String rmIcNumbersCsv = rmIcList.stream().collect(Collectors.joining(","));
                finalDetails.setRmIcNumber(rmIcNumbersCsv);
                Optional<InspectionCall> rmIcOpt = findInspectionCallByCertOrCallNo(rmIcList.get(0));
                if (rmIcOpt.isPresent()) {
                    finalDetails.setRmIcId(rmIcOpt.get().getId().longValue());
                }
            }

            // Setup Process IC numbers multi-select if updated
            List<String> processIcList = (finalDto.getProcessIcNumbers() != null && !finalDto.getProcessIcNumbers().isEmpty())
                    ? finalDto.getProcessIcNumbers()
                    : (finalDto.getProcessIcNumber() != null ? List.of(finalDto.getProcessIcNumber()) : List.of());
            if (!processIcList.isEmpty()) {
                String processIcNumbersCsv = processIcList.stream().collect(Collectors.joining(","));
                finalDetails.setProcessIcNumber(processIcNumbersCsv);
                Optional<InspectionCall> processIcOpt = findInspectionCallByCertOrCallNo(processIcList.get(0));
                if (processIcOpt.isPresent()) {
                    finalDetails.setProcessIcId(processIcOpt.get().getId().longValue());
                }
            }

            inspectionCallService.processDtoFields(
                    finalDto,
                    finalDetails,
                    inspection,
                    "final_inspection_details",
                    1,
                    icDto != null && icDto.getUpdatedBy() != null ? icDto.getUpdatedBy() : "SYSTEM_USER"
            );
            finalDetails.setUpdatedAt(LocalDateTime.now());
            finalInspectionDetailsRepository.save(finalDetails);
        }

        // 3. Handle lot details
        if (lotDtoList != null) {
            List<FinalInspectionLotDetails> existingLots = finalInspectionLotDetailsRepository.findByFinalDetailId(finalDetails.getId());

            // Delete lots no longer present
            for (FinalInspectionLotDetails existing : existingLots) {
                boolean stillExists = lotDtoList.stream()
                        .anyMatch(dto -> dto.getLotNumber() != null && dto.getLotNumber().equals(existing.getLotNumber()));
                if (!stillExists) {
                    inspectionCallService.recordRowChange(inspection, "final_inspection_lot_details", "DELETED",
                            "lot " + existing.getLotNumber() + " / heat " + existing.getHeatNumber(), existing);
                    finalInspectionLotDetailsRepository.delete(existing);
                }
            }

            // Update existing and insert new
            for (FinalInspectionLotDetailsRequestDto lotDto : lotDtoList) {
                if (lotDto.getLotNumber() == null || lotDto.getLotNumber().trim().isEmpty()) {
                    continue;
                }

                FinalInspectionLotDetails lot = existingLots.stream()
                        .filter(existing -> lotDto.getLotNumber().equals(existing.getLotNumber()))
                        .findFirst()
                        .orElse(null);

                if (lot != null) {
                    inspectionCallService.processDtoFields(
                            lotDto,
                            lot,
                            inspection,
                            "final_inspection_lot_details",
                            1,
                            icDto != null && icDto.getUpdatedBy() != null ? icDto.getUpdatedBy() : "SYSTEM_USER"
                    );
                    lot.setUpdatedAt(LocalDateTime.now());
                    finalInspectionLotDetailsRepository.save(lot);
                } else {
                    FinalInspectionLotDetails newLot = new FinalInspectionLotDetails();
                    newLot.setFinalDetailId(finalDetails.getId());
                    newLot.setLotNumber(lotDto.getLotNumber());
                    newLot.setHeatNumber(lotDto.getHeatNumber());
                    newLot.setManufacturer(lotDto.getManufacturer());
                    newLot.setManufacturerHeat(lotDto.getManufacturerHeat());
                    newLot.setOfferedQty(lotDto.getOfferedQty());
                    
                    if (lotDto.getNoOfBags() != null && lotDto.getNoOfBags() > 0) {
                        newLot.setNoOfBags(lotDto.getNoOfBags());
                    } else if (lotDto.getOfferedQty() != null) {
                        newLot.setNoOfBags((int) Math.ceil((double) lotDto.getOfferedQty() / 50));
                    }
                    
                    if (lotDto.getProcessIcNumber() != null && !lotDto.getProcessIcNumber().trim().isEmpty()) {
                        String procIcNo = lotDto.getProcessIcNumber().trim();
                        String primaryProcIc = procIcNo.contains(",") ? procIcNo.split(",")[0].trim() : procIcNo;
                        Optional<InspectionCall> processIcForLot = findInspectionCallByCertOrCallNo(primaryProcIc);
                        if (processIcForLot.isPresent()) {
                            newLot.setProcessIcId(processIcForLot.get().getId().longValue());
                        }
                        newLot.setProcessIcNumber(procIcNo);
                    }
                    newLot.setCreatedAt(LocalDateTime.now());
                    newLot.setUpdatedAt(LocalDateTime.now());
                    finalInspectionLotDetailsRepository.save(newLot);
                    inspectionCallService.recordRowChange(inspection, "final_inspection_lot_details", "ADDED",
                            "lot " + newLot.getLotNumber() + " / heat " + newLot.getHeatNumber(), newLot);
                }
            }

            // 4. Recreate Final Process IC Mapping
            finalProcessIcMappingRepository.deleteByFinalIcId(inspection.getId().longValue());

            List<String> processIcList = (finalDto != null && finalDto.getProcessIcNumbers() != null && !finalDto.getProcessIcNumbers().isEmpty())
                    ? finalDto.getProcessIcNumbers()
                    : (finalDetails.getProcessIcNumber() != null ? List.of(finalDetails.getProcessIcNumber().split(",")) : List.of());

            if (!processIcList.isEmpty()) {
                for (String processIcNumber : processIcList) {
                    String cleanProcessIcNo = processIcNumber.trim();
                    Optional<InspectionCall> processIcForMapping = findInspectionCallByCertOrCallNo(cleanProcessIcNo);
                    if (!processIcForMapping.isPresent()) {
                        continue;
                    }
                    InspectionCall processIc = processIcForMapping.get();

                    for (FinalInspectionLotDetailsRequestDto lotDto : lotDtoList) {
                        FinalProcessIcMapping mapping = new FinalProcessIcMapping();
                        mapping.setFinalIcId(inspection.getId().longValue());
                        mapping.setProcessIcId(processIc.getId().longValue());
                        mapping.setProcessIcNumber(cleanProcessIcNo);
                        mapping.setLotNumber(lotDto.getLotNumber());
                        mapping.setHeatNumber(lotDto.getHeatNumber());
                        mapping.setManufacturer(lotDto.getManufacturer());
                        mapping.setProcessQtyAccepted(lotDto.getOfferedQty());
                        mapping.setProcessIcDate(processIc.getDesiredInspectionDate());

                        finalProcessIcMappingRepository.save(mapping);
                    }
                }
            }
        }

        inspection.setIsModified(true);
        inspection.setUpdatedAt(LocalDateTime.now());
        if (icDto != null && icDto.getUpdatedBy() != null) {
            inspection.setUpdatedBy(icDto.getUpdatedBy());
        }

        return inspectionCallRepository.save(inspection);
    }
}