package com.sarthi.service.rawmaterial.impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.dto.rawmaterial.*;
import com.sarthi.entity.InspectionCompleteDetails;
import com.sarthi.entity.RmHeatFinalResult;
import com.sarthi.entity.rawmaterial.*;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.repository.InspectionCompleteDetailsRepository;
import com.sarthi.repository.RmHeatFinalResultRepository;
import com.sarthi.repository.ercdiversion.ErcDiversionRequestRepository;
import com.sarthi.repository.rawmaterial.*;
import com.sarthi.service.rawmaterial.RawMaterialInspectionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

/**
 * Service implementation for Raw Material Inspection operations.
 * Handles data retrieval from 4 RM tables with proper entity-to-DTO mapping.
 */
@Service
@Transactional(readOnly = true)
public class RawMaterialInspectionServiceImpl implements RawMaterialInspectionService {

        private static final Logger logger = LoggerFactory.getLogger(RawMaterialInspectionServiceImpl.class);

        private final InspectionCallRepository inspectionCallRepository;
        private final RmInspectionDetailsRepository rmDetailsRepository;
        private final RmHeatQuantityRepository heatQuantityRepository;
        private final InspectionCompleteDetailsRepository inspectionCompleteDetailsRepository;
        private final RmHeatFinalResultRepository rmHeatFinalResultRepository;
        private final RmChemicalAnalysisRepository rmChemicalAnalysisRepository;
        private final ErcDiversionRequestRepository ercDiversionRequestRepository;

        @Autowired
        public RawMaterialInspectionServiceImpl(
                        InspectionCallRepository inspectionCallRepository,
                        RmInspectionDetailsRepository rmDetailsRepository,
                        RmHeatQuantityRepository heatQuantityRepository,
                        InspectionCompleteDetailsRepository inspectionCompleteDetailsRepository,
                        RmHeatFinalResultRepository rmHeatFinalResultRepository,
                        RmChemicalAnalysisRepository rmChemicalAnalysisRepository,
                        ErcDiversionRequestRepository ercDiversionRequestRepository) {
                this.inspectionCallRepository = inspectionCallRepository;
                this.rmDetailsRepository = rmDetailsRepository;
                this.heatQuantityRepository = heatQuantityRepository;
                this.inspectionCompleteDetailsRepository = inspectionCompleteDetailsRepository;
                this.rmHeatFinalResultRepository = rmHeatFinalResultRepository;
                this.rmChemicalAnalysisRepository = rmChemicalAnalysisRepository;
                this.ercDiversionRequestRepository = ercDiversionRequestRepository;
        }

        // Cert format: {RIO}/{callNo}/{ieShort}  e.g. N/ER-0720260004/KK
        private static String extractCallNoFromCert(String certNo) {
                if (certNo == null) return certNo;
                String call = com.sarthi.util.IcNumbers.callNoOf(certNo);
                if (call != null) return call;
                String[] parts = certNo.split("/");
                return parts.length >= 2 ? parts[1] : certNo;
        }

        /* ==================== Inspection Call Operations ==================== */

        @Override
        public List<InspectionCallDto> getAllRawMaterialCalls() {
                logger.info("Fetching all Raw Material inspection calls");
                return inspectionCallRepository.findAllRawMaterialCallsWithDetails()
                                .stream()
                                .map(this::mapToCallDto)
                                .collect(Collectors.toList());
        }

        @Override
        public List<InspectionCallDto> getRawMaterialCallsByStatus(String status) {
                logger.info("Fetching Raw Material calls by status: {}", status);
                return inspectionCallRepository.findRawMaterialCallsByStatusWithDetails(status)
                                .stream()
                                .map(this::mapToCallDto)
                                .collect(Collectors.toList());
        }

        @Override
        public InspectionCallDto getInspectionCallById(Integer id) {
                logger.info("Fetching inspection call by ID: {}", id);
                InspectionCall call = inspectionCallRepository.findById(id)
                                .orElseThrow(() -> createNotFoundException("Inspection call not found with ID: " + id));
                return mapToCallDtoWithDetails(call);
        }

        @Override
        public InspectionCallDto getInspectionCallByIcNumber(String icNumber) {
                logger.info("Fetching inspection call by IC number: {}", icNumber);
                InspectionCall call = inspectionCallRepository.findByIcNumber(icNumber)
                                .orElseThrow(() -> createNotFoundException("Inspection call not found: " + icNumber));
                return mapToCallDtoWithDetails(call);
        }

        /* ==================== RM Inspection Details Operations ==================== */

        @Override
        public RmInspectionDetailsDto getRmDetailsByCallId(Integer inspectionCallId) {
                logger.info("Fetching RM details for call ID: {}", inspectionCallId);
                return rmDetailsRepository.findByIcId(Long.valueOf(inspectionCallId))
                                .map(this::mapToDetailsDto)
                                .orElse(null);
        }

        /* ==================== Heat Quantity Operations ==================== */

        @Override
        public List<RmHeatQuantityDto> getHeatQuantitiesByRmDetailId(Integer rmDetailId) {
                logger.info("Fetching heat quantities for RM detail ID: {}", rmDetailId);
                return heatQuantityRepository.findByRmDetailId(rmDetailId)
                                .stream()
                                .map(this::mapToHeatDto)
                                .collect(Collectors.toList());
        }

        @Override
        public RmHeatQuantityDto getHeatQuantityById(Integer heatId) {
                logger.info("Fetching heat quantity by ID: {}", heatId);
                RmHeatQuantity heat = heatQuantityRepository.findById(heatId)
                                .orElseThrow(() -> createNotFoundException(
                                                "Heat quantity not found with ID: " + heatId));
                return mapToHeatDto(heat);
        }

        /* ==================== Process IC Support Operations ==================== */

        @Override
        public List<RmIcCertWithDateDto> getCompletedRmIcNumbers(String poSerialNo) {
                return getCompletedRmIcNumbers(poSerialNo, null);
        }

        @Override
        public List<RmIcCertWithDateDto> getCompletedRmIcNumbers(String poSerialNo, String callCategory) {
                logger.info("Fetching completed RM IC certificate numbers for PO Serial No: {}, callCategory: {}", poSerialNo, callCategory);

                List<Object[]> results;
                boolean isDiverted = "DIVERTED".equalsIgnoreCase(callCategory);

                if (poSerialNo != null && !poSerialNo.trim().isEmpty()) {
                        if (isDiverted) {
                                logger.info("Using PO Serial-filtered query for Diverted RM ICs: {}", poSerialNo);
                                results = inspectionCompleteDetailsRepository
                                                .findDivertedRmIcCertificateNumbersWithDateByPoSerialNo(poSerialNo);
                        } else if ("FRESH".equalsIgnoreCase(callCategory)) {
                                logger.info("Using PO Serial-filtered query for Fresh RM ICs: {}", poSerialNo);
                                results = inspectionCompleteDetailsRepository
                                                .findFreshCompletedRmIcCertificateNumbersWithDateByPoSerialNo(poSerialNo);
                        } else {
                                logger.info("Using PO Serial-filtered query for PO Serial No: {}", poSerialNo);
                                results = inspectionCompleteDetailsRepository
                                                .findCompletedRmIcCertificateNumbersWithDateByPoSerialNo(poSerialNo);
                        }
                } else {
                        logger.info("No PO Serial filter provided, fetching all ER ICs");
                        results = inspectionCompleteDetailsRepository.findAllCompletedRmIcsWithDate();
                }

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
                                .map((RmIcCertWithDateDto dto) -> extractCallNoFromCert(dto.getCertificateNo()))
                                .collect(Collectors.toList());
                // only COMPLETE diversions remove the RM IC; after a PARTIAL one the rest of the material is still
                // on this PO serial and can be offered in a fresh Process call (e.g. ER-1024260001 → ER-26111801)
                List<String> divertedCallNos = ercDiversionRequestRepository.findCompletelyDivertedSourceIcNos(callNos);

                if (!divertedCallNos.isEmpty()) {
                        logger.info("Excluding {} diverted RM IC(s): {}", divertedCallNos.size(), divertedCallNos);
                }

                return allIcs.stream()
                                .filter(dto -> !divertedCallNos.contains(extractCallNoFromCert(dto.getCertificateNo())))
                                .collect(Collectors.toList());
        }

        @Override
        public List<RmHeatQuantityDto> getHeatNumbersByRmIcNumber(String erNumber) {
                logger.info("Fetching heat numbers for ER number: {}", erNumber);

                // 1. Find the inspection call by ER number (ic_number column in
                // inspection_calls table)
                InspectionCall inspectionCall = inspectionCallRepository.findByIcNumber(erNumber)
                                .orElseThrow(() -> createNotFoundException(
                                                "ER number not found in inspection_calls: " + erNumber));

                logger.info("Found inspection call with id: {} for ER number: {}", inspectionCall.getId(), erNumber);

                // 2. Get the RM inspection details for this call using ic_id
                RmInspectionDetails rmDetails = rmDetailsRepository.findByIcId(inspectionCall.getId()).orElse(null);
                if (rmDetails == null) {
                        // Diversion RM call without its own RM details: use the source call's diverted heats
                        List<RmHeatQuantityDto> diverted = divertedHeatsFromSource(erNumber);
                        if (diverted != null) return diverted;
                        throw createNotFoundException("RM details not found for ER number: " + erNumber);
                }

                logger.info("Found RM inspection details with id: {} for ic_id: {}", rmDetails.getId(),
                                inspectionCall.getId());

                // 3. Get all heat quantities for this RM detail using rm_detail_id
                List<RmHeatQuantity> heatQuantities = heatQuantityRepository
                                .findByRmDetailId(Math.toIntExact(rmDetails.getId()));

                logger.info("Found {} heat quantities for RM detail id: {}", heatQuantities.size(), rmDetails.getId());

                // 4. Map to DTOs and enrich with final result data
                List<RmHeatQuantityDto> dtos = heatQuantities.stream()
                                .map(heatQty -> mapToHeatDtoWithFinalResult(heatQty, erNumber))
                                .collect(Collectors.toList());

                // Diversion RM call: no final results of its own, accepted = source IC's accepted weight per heat
                List<RmHeatQuantityDto> fromSource = divertedHeatsFromSource(erNumber);
                if (fromSource != null && !fromSource.isEmpty()) {
                        Map<String, RmHeatQuantityDto> src = new LinkedHashMap<>();
                        for (RmHeatQuantityDto s : fromSource) src.put(s.getHeatNumber().trim().toUpperCase(), s);
                        for (RmHeatQuantityDto d : dtos) {
                                if (d.getWeightAcceptedMt() != null && d.getWeightAcceptedMt() > 0) continue;
                                RmHeatQuantityDto s = d.getHeatNumber() != null
                                                ? src.get(d.getHeatNumber().trim().toUpperCase()) : null;
                                if (s == null) continue;
                                d.setWeightAcceptedMt(s.getWeightAcceptedMt());
                                d.setWeightOfferedMt(s.getWeightOfferedMt());
                        }
                }
                return dtos;
        }

        /**
         * Heats of an RM IC for a fresh Process call on the SOURCE PO serial: accepted weight minus the quantity
         * diverted to other PO serials. Only the vendor's Process call form uses this; diversion screens, IE views and
         * inventory keep the plain list (the diversion screen does its own deduction).
         */
        @Override
        public List<RmHeatQuantityDto> getHeatNumbersByRmIcNumberExcludingDiverted(String erNumber) {
                List<RmHeatQuantityDto> dtos = getHeatNumbersByRmIcNumber(erNumber);
                // a diversion call's own heats are already the diverted quantity: nothing to deduct
                if (ercDiversionRequestRepository.findByRequestNo(erNumber).isPresent()) return dtos;
                deductDivertedQty(erNumber, dtos);
                return dtos;
        }

        /** Accepted weight per heat minus the quantity diverted out of this call (one query; no-op without diversions). */
        private void deductDivertedQty(String callNo, List<RmHeatQuantityDto> dtos) {
                if (dtos == null || dtos.isEmpty()) return;
                Map<String, Double> diverted = new java.util.HashMap<>();
                for (Object[] r : ercDiversionRequestRepository.sumDivertedQtyByHeatForSourceCall(callNo.trim())) {
                        if (r[0] == null || r[1] == null) continue;
                        diverted.put(r[0].toString(), ((Number) r[1]).doubleValue());
                }
                if (diverted.isEmpty()) return;
                for (RmHeatQuantityDto d : dtos) {
                        if (d.getHeatNumber() == null || d.getWeightAcceptedMt() == null) continue;
                        Double out = diverted.get(d.getHeatNumber().trim().toUpperCase());
                        if (out == null || out <= 0) continue;
                        double left = Math.max(0.0, d.getWeightAcceptedMt() - out);
                        d.setWeightAcceptedMt(Math.round(left * 1000.0) / 1000.0);   // MT, 3 decimals
                }
                logger.info("Deducted diverted qty for {} on heats {}", callNo, diverted.keySet());
        }

        /** Diverted heats of a diversion RM call, read from its source call at the diverted qty; null if not a diversion. */
        private List<RmHeatQuantityDto> divertedHeatsFromSource(String divCallNo) {
                com.sarthi.entity.ercdiversion.ErcDiversionRequest req = ercDiversionRequestRepository
                                .findByRequestNo(divCallNo).orElse(null);
                if (req == null || req.getItems() == null || req.getItems().isEmpty()) return null;
                String srcCallNo = req.getSourceCallNo();
                if (srcCallNo == null || srcCallNo.isBlank()) srcCallNo = callNoFromCertificate(req.getSourceIcNo());
                if (srcCallNo == null) return null;
                InspectionCall srcCall = inspectionCallRepository.findByIcNumber(srcCallNo.trim()).orElse(null);
                if (srcCall == null) return null;
                RmInspectionDetails src = rmDetailsRepository.findByIcId(srcCall.getId()).orElse(null);
                if (src == null) return null;

                Map<String, java.math.BigDecimal> divQty = new LinkedHashMap<>();
                for (com.sarthi.entity.ercdiversion.ErcDiversionItem it : req.getItems()) {
                        if (it.getHeatNo() == null || it.getHeatNo().isBlank()) continue;
                        divQty.merge(it.getHeatNo().trim().toUpperCase(),
                                        it.getDiversionQty() != null ? it.getDiversionQty() : java.math.BigDecimal.ZERO,
                                        java.math.BigDecimal::add);
                }
                if (divQty.isEmpty()) return null;

                String srcNo = srcCallNo.trim();
                java.util.Set<String> added = new java.util.HashSet<>();
                List<RmHeatQuantityDto> out = new ArrayList<>();
                for (RmHeatQuantity hq : heatQuantityRepository.findByRmDetailId(Math.toIntExact(src.getId()))) {
                        String h = hq.getHeatNumber() != null ? hq.getHeatNumber().trim().toUpperCase() : "";
                        java.math.BigDecimal qty = divQty.get(h);
                        if (qty == null || !added.add(h)) continue;
                        RmHeatQuantityDto dto = mapToHeatDtoWithFinalResult(hq, srcNo);
                        dto.setOfferedQty(qty.doubleValue());
                        dto.setQtyAccepted(qty.toPlainString());
                        dto.setQtyRejected("0");
                        dto.setQtyLeft("0");
                        // weightOfferedMt / weightAcceptedMt stay as the source IC's (final result of the source call)
                        out.add(dto);
                }
                return out;
        }

        @Override
        public InspectionCallDto getInspectionCallByCertificateNo(String certificateNo) {
                logger.info("========== START: Fetching inspection call by certificate number: {} ==========",
                                certificateNo);

                try {
                        // 1. Find the inspection complete details by certificate number
                        logger.info("Step 1: Searching for InspectionCompleteDetails with certificateNo: {}",
                                        certificateNo);
                        InspectionCompleteDetails completeDetails = inspectionCompleteDetailsRepository
                                        .findByCertificateNo(certificateNo)
                                        .orElse(null);

                        // 2. Get the IC number from the call_no field. Diversion ICs are not stored in
                        //    inspection_complete_details: take the call no from the certificate no itself
                        //    ("N/ER-26111801/RTS" -> "ER-26111801", or the bare "ER-26111801").
                        String icNumber;
                        if (completeDetails != null) {
                                logger.info("✅ Step 1 SUCCESS: Found inspection complete details");
                                logger.info("   - Certificate No: {}", completeDetails.getCertificateNo());
                                logger.info("   - Call No (IC Number): {}", completeDetails.getCallNo());
                                logger.info("   - PO No: {}", completeDetails.getPoNo());
                                icNumber = completeDetails.getCallNo();
                        } else {
                                icNumber = callNoFromCertificate(certificateNo);
                                logger.info("Step 1: certificate {} not in inspection_complete_details; using call no {}",
                                                certificateNo, icNumber);
                                if (icNumber == null) {
                                        throw createNotFoundException("Certificate not found: " + certificateNo);
                                }
                        }
                        logger.info("Step 2: Extracted IC number from call_no: {}", icNumber);

                        // 3. Find the inspection call by IC number
                        logger.info("Step 3: Searching for InspectionCall with icNumber: {}", icNumber);
                        InspectionCall inspectionCall = inspectionCallRepository.findByIcNumber(icNumber)
                                        .orElseThrow(() -> {
                                                logger.error("❌ Inspection call not found for IC number: {}", icNumber);
                                                return createNotFoundException(
                                                                "Inspection call not found for IC number: " + icNumber);
                                        });

                        logger.info("✅ Step 3 SUCCESS: Found inspection call");
                        logger.info("   - IC ID: {}", inspectionCall.getId());
                        logger.info("   - IC Number: {}", inspectionCall.getIcNumber());
                        logger.info("   - Company ID: {}", inspectionCall.getCompanyId());
                        logger.info("   - Company Name: {}", inspectionCall.getCompanyName());
                        logger.info("   - Unit ID: {}", inspectionCall.getUnitId());
                        logger.info("   - Unit Name: {}", inspectionCall.getUnitName());

                        // 4. Map to DTO with all details
                        logger.info("Step 4: Mapping InspectionCall to DTO");
                        InspectionCallDto result = mapToCallDtoWithDetails(inspectionCall);

                        logger.info("✅ Step 4 SUCCESS: Mapped to DTO");
                        logger.info("   - DTO Company ID: {}", result.getCompanyId());
                        logger.info("   - DTO Unit ID: {}", result.getUnitId());
                        logger.info("========== END: Successfully fetched inspection call by certificate number ==========");

                        return result;
                } catch (Exception e) {
                        logger.error("❌ ERROR in getInspectionCallByCertificateNo: {}", e.getMessage(), e);
                        throw e;
                }
        }

        /** Call no inside a certificate no: the "ER-/EP-/EF-..." part of "N/ER-26111801/RTS", or the value itself. */
        private String callNoFromCertificate(String certificateNo) {
                if (certificateNo == null || certificateNo.isBlank()) return null;
                String clean = certificateNo.trim();
                for (String part : clean.split("/")) {
                        String p = part.trim();
                        if (p.matches("(?i)^(ER|EP|EF)-.+")) return p;
                }
                return clean.contains("/") ? null : clean;
        }

        /* ==================== Chemical Analysis Operations ==================== */

        @Override
        public RmChemicalAnalysisDto getChemicalAnalysisByHeatNumber(String heatNumber) {
                logger.info("Fetching chemical analysis for heat number: {}", heatNumber);

                // Fetch all chemical analyses for this heat number, ordered by created_at DESC
                List<RmChemicalAnalysis> analyses = rmChemicalAnalysisRepository
                                .findByHeatNumberOrderByCreatedAtDesc(heatNumber);

                if (analyses.isEmpty()) {
                        logger.info("No chemical analysis found for heat number: {}", heatNumber);
                        return null;
                }

                // Get the most recent one (first in the list)
                RmChemicalAnalysis mostRecent = analyses.get(0);
                logger.info("Found chemical analysis for heat number: {} (created at: {})", heatNumber,
                                mostRecent.getCreatedAt());

                // Map to DTO
                return new RmChemicalAnalysisDto(
                                mostRecent.getHeatNumber(),
                                mostRecent.getCarbon(),
                                mostRecent.getManganese(),
                                mostRecent.getSilicon(),
                                mostRecent.getSulphur(),
                                mostRecent.getPhosphorus(),
                                mostRecent.getChromium());
        }

        /* ==================== Private Mapping Methods ==================== */

        /**
         * Maps InspectionCall entity to DTO (basic fields only)
         */
        private InspectionCallDto mapToCallDto(InspectionCall entity) {
                InspectionCallDto dto = InspectionCallDto.builder()
                                .id(Math.toIntExact(entity.getId()))
                                .icNumber(entity.getIcNumber())
                                .poNo(entity.getPoNo())
                                .poSerialNo(entity.getPoSerialNo())
                                .typeOfCall(entity.getTypeOfCall())
                                .ercType(entity.getErcType())
                                .status(entity.getStatus())
                                .desiredInspectionDate(String.valueOf(entity.getDesiredInspectionDate()))
                                .actualInspectionDate(String.valueOf(entity.getActualInspectionDate()))
                                .placeOfInspection(entity.getPlaceOfInspection())
                                .companyId(entity.getCompanyId())
                                .companyName(entity.getCompanyName())
                                .unitId(entity.getUnitId())
                                .unitName(entity.getUnitName())
                                .unitAddress(entity.getUnitAddress())
                                .remarks(entity.getRemarks())
                                .callCategory(entity.getCallCategory())
                                .callNature(entity.getCallNature())
                                .isDivertedMaterial(entity.getIsDivertedMaterial())
                                .diversionRequestNo(entity.getDiversionRequestNo())
                                .sourceIcNo(entity.getSourceIcNo())
                                .createdBy(entity.getCreatedBy())
                                .updatedBy(entity.getUpdatedBy())
                                .createdAt(String.valueOf(entity.getCreatedAt()))
                                .updatedAt(String.valueOf(entity.getUpdatedAt()))
                                .build();

                // Add RM inspection details if available
                if (entity.getRmInspectionDetails() != null) {
                        dto.setRmInspectionDetails(mapToDetailsDto(entity.getRmInspectionDetails()));
                }

                return dto;
        }

        /**
         * Maps InspectionCall entity to DTO with all related data
         */
        private InspectionCallDto mapToCallDtoWithDetails(InspectionCall entity) {
                InspectionCallDto dto = mapToCallDto(entity);

                // Add RM details and heat quantities if available
                if (entity.getRmInspectionDetails() != null) {
                        RmInspectionDetails rmDetails = entity.getRmInspectionDetails();
                        if (rmDetails.getHeatQuantities() != null) {
                                List<RmHeatQuantityDto> heatDtos = rmDetails.getHeatQuantities()
                                                .stream()
                                                .map(heat -> mapToHeatDtoWithChem(heat, rmDetails.getChemicalAnalysisList()))
                                                .collect(Collectors.toList());
                                dto.setRmHeatQuantities(heatDtos);
                        }
                }

                return dto;
        }

        /**
         * Maps RmInspectionDetails entity to DTO
         */
        private RmInspectionDetailsDto mapToDetailsDto(RmInspectionDetails entity) {
                return RmInspectionDetailsDto.builder()
                                .id(Math.toIntExact(entity.getId()))
                                .icId(Math.toIntExact(
                                                entity.getInspectionCall() != null ? entity.getInspectionCall().getId()
                                                                : null))
                                .itemDescription(entity.getItemDescription())
                                .itemQuantity(entity.getItemQuantity() != null ? entity.getItemQuantity().toString()
                                                : null)
                                .consigneeZonalRailway(entity.getConsigneeZonalRailway())
                                .heatNumbers(entity.getHeatNumbers())
                                .tcNumber(entity.getTcNumber())
                                .tcDate(String.valueOf(entity.getTcDate()))
                                .tcQuantity(entity.getTcQuantity() != null ? entity.getTcQuantity().toString() : null)
                                .manufacturer(entity.getManufacturer())
                                .supplierName(entity.getSupplierName())
                                .supplierAddress(entity.getSupplierAddress())
                                .invoiceNumber(entity.getInvoiceNumber())
                                .invoiceDate(String.valueOf(entity.getInvoiceDate()))
                                .subPoNumber(entity.getSubPoNumber())
                                .subPoDate(String.valueOf(entity.getSubPoDate()))
                                .subPoQty(String.valueOf(entity.getSubPoQty()))
                                .totalOfferedQtyMt(
                                                entity.getTotalOfferedQtyMt() != null
                                                                ? entity.getTotalOfferedQtyMt().toString()
                                                                : null)
                                .offeredQtyErc(entity.getOfferedQtyErc() != null ? entity.getOfferedQtyErc().toString()
                                                : null)
                                .unitOfMeasurement(entity.getUnitOfMeasurement())
                                .rateOfMaterial(String.valueOf(entity.getRateOfMaterial()))
                                .rateOfGst(String.valueOf(entity.getRateOfGst()))
                                .baseValuePo(String.valueOf(entity.getBaseValuePo()))
                                .totalPo(String.valueOf(entity.getTotalPo()))
                                .createdAt(String.valueOf(entity.getCreatedAt()))
                                .updatedAt(String.valueOf(entity.getUpdatedAt()))
                                .build();
        }

        /**
         * Maps RmHeatQuantity entity to DTO
         */
        private RmHeatQuantityDto mapToHeatDto(RmHeatQuantity entity) {
                return RmHeatQuantityDto.builder()
                                .id(Math.toIntExact(entity.getId()))
                                .rmDetailId(Math.toIntExact(
                                                entity.getRmInspectionDetails() != null
                                                                ? entity.getRmInspectionDetails().getId()
                                                                : null))
                                .heatNumber(entity.getHeatNumber())
                                .manufacturer(entity.getManufacturer())
                                .offeredQty(entity.getOfferedQty() != null ? entity.getOfferedQty().doubleValue() : null)
                                .tcNumber(entity.getTcNumber())
                                .tcDate(String.valueOf(entity.getTcDate()))
                                .tcQuantity(entity.getTcQuantity() != null ? entity.getTcQuantity().doubleValue() : null)
                                .qtyLeft(String.valueOf(entity.getQtyLeft()))
                                .qtyAccepted(String.valueOf(entity.getQtyAccepted()))
                                .qtyRejected(String.valueOf(entity.getQtyRejected()))
                                .rejectionReason(entity.getRejectionReason())
                                .createdAt(String.valueOf(entity.getCreatedAt()))
                                .updatedAt(String.valueOf(entity.getUpdatedAt()))
                                .build();
        }

        /**
         * Maps RmHeatQuantity entity to DTO with final result data from
         * rm_heat_final_result table
         */
        private RmHeatQuantityDto mapToHeatDtoWithFinalResult(RmHeatQuantity entity, String icNumber) {
                // Start with basic mapping
                RmHeatQuantityDto dto = RmHeatQuantityDto.builder()
                                .id(Math.toIntExact(entity.getId()))
                                .rmDetailId(Math.toIntExact(
                                                entity.getRmInspectionDetails() != null
                                                                ? entity.getRmInspectionDetails().getId()
                                                                : null))
                                .heatNumber(entity.getHeatNumber())
                                .manufacturer(entity.getManufacturer())
                                .offeredQty(entity.getOfferedQty() != null ? entity.getOfferedQty().doubleValue() : null)
                                .tcNumber(entity.getTcNumber())
                                .tcDate(String.valueOf(entity.getTcDate()))
                                .tcQuantity(entity.getTcQuantity() != null ? entity.getTcQuantity().doubleValue() : null)
                                .qtyLeft(String.valueOf(entity.getQtyLeft()))
                                .qtyAccepted(String.valueOf(entity.getQtyAccepted()))
                                .qtyRejected(String.valueOf(entity.getQtyRejected()))
                                .rejectionReason(entity.getRejectionReason())
                                .createdAt(String.valueOf(entity.getCreatedAt()))
                                .updatedAt(String.valueOf(entity.getUpdatedAt()))
                                .build();

                // Fetch final result data from rm_heat_final_result table
                List<RmHeatFinalResult> finalResults = rmHeatFinalResultRepository
                                .findByInspectionCallNoAndHeatNo(icNumber, entity.getHeatNumber());

                if (!finalResults.isEmpty()) {
                        RmHeatFinalResult finalResult = finalResults.get(0);
                        // Set weight_accepted_mt and weight_offered_mt from final result
                        dto.setWeightAcceptedMt(
                                        finalResult.getWeightAcceptedMt() != null
                                                        ? finalResult.getWeightAcceptedMt().doubleValue()
                                                        : null);
                        dto.setWeightOfferedMt(
                                        finalResult.getWeightOfferedMt() != null
                                                        ? finalResult.getWeightOfferedMt().doubleValue()
                                                        : null);

                        logger.debug("Enriched heat {} with final result: accepted={} MT, offered={} MT",
                                        entity.getHeatNumber(), dto.getWeightAcceptedMt(), dto.getWeightOfferedMt());
                } else {
                        logger.debug("No final result found for heat {} in IC {}", entity.getHeatNumber(), icNumber);
                }

                return dto;
        }

        private RmChemicalAnalysisDto mapToChemicalDto(RmChemicalAnalysis entity) {
                RmChemicalAnalysisDto dto = new RmChemicalAnalysisDto();
                dto.setHeatNumber(entity.getHeatNumber());
                dto.setCarbon(entity.getCarbon());
                dto.setManganese(entity.getManganese());
                dto.setSilicon(entity.getSilicon());
                dto.setSulphur(entity.getSulphur());
                dto.setPhosphorus(entity.getPhosphorus());
                dto.setChromium(entity.getChromium());
                return dto;
        }

        private RmHeatQuantityDto mapToHeatDtoWithChem(RmHeatQuantity entity, List<RmChemicalAnalysis> chemList) {
                RmHeatQuantityDto dto = mapToHeatDto(entity);
                if (chemList != null && entity.getHeatNumber() != null) {
                        List<RmChemicalAnalysisDto> chemDtos = chemList.stream()
                                        .filter(c -> entity.getHeatNumber().equalsIgnoreCase(c.getHeatNumber()))
                                        .map(this::mapToChemicalDto)
                                        .collect(Collectors.toList());
                        dto.setChemicalAnalyses(chemDtos);
                }
                return dto;
        }

        /**
         * Creates a BusinessException for resource not found
         */
        private BusinessException createNotFoundException(String message) {
                return new BusinessException(new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                message));
        }
}
