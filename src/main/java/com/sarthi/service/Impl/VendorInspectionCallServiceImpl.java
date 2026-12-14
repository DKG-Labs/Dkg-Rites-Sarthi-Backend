package com.sarthi.service.Impl;

import com.sarthi.dto.VendorInspectionCallStatusDto;
import com.sarthi.entity.WorkflowTransition;
import com.sarthi.entity.rawmaterial.InspectionCall;
import com.sarthi.entity.rawmaterial.RmInspectionDetails;
import com.sarthi.entity.processmaterial.ProcessInspectionDetails;
import com.sarthi.entity.finalmaterial.FinalInspectionDetails;
import com.sarthi.entity.PoHeader;
import com.sarthi.entity.UserMaster;
import com.sarthi.repository.WorkflowTransitionRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.repository.finalmaterial.FinalInspectionLotDetailsRepository;
import com.sarthi.repository.finalmaterial.FinalCumulativeResultsRepository;
import com.sarthi.repository.RmHeatFinalResultRepository;
import com.sarthi.repository.processmaterial.ProcessLineFinalResultRepository;
import com.sarthi.repository.PoHeaderRepository;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.repository.rawmaterial.RmHeatQuantityRepository;
import com.sarthi.repository.InventoryEntryRepository;
import com.sarthi.service.AzureBlobStorageService;
import com.sarthi.service.CaseLetterService;
import com.sarthi.service.VendorInspectionCallService;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.constant.AppConstant;
import com.sarthi.entity.InspectionCompleteDetails;
import com.sarthi.entity.InventoryEntry;
import com.sarthi.entity.finalmaterial.FinalInspectionDetails;
import com.sarthi.entity.finalmaterial.FinalInspectionLotDetails;
import com.sarthi.entity.finalmaterial.FinalProcessIcMapping;
import com.sarthi.entity.processmaterial.ProcessRmIcMapping;
import com.sarthi.entity.rawmaterial.RmHeatQuantity;
import com.sarthi.repository.finalmaterial.FinalProcessIcMappingRepository;
import com.sarthi.repository.processmaterial.ProcessInspectionDetailsRepository;
import com.sarthi.repository.processmaterial.ProcessRmIcMappingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Service implementation for Vendor Inspection Call operations.
 */
@Service
public class VendorInspectionCallServiceImpl implements VendorInspectionCallService {

    private static final Logger logger = LoggerFactory.getLogger(VendorInspectionCallServiceImpl.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Autowired
    private InspectionCallRepository inspectionCallRepository;

    @Autowired
    private WorkflowTransitionRepository workflowTransitionRepository;

    @Autowired
    private PoHeaderRepository poHeaderRepository;

    @Autowired
    private UserMasterRepository userMasterRepository;

    @Autowired
    private RmHeatQuantityRepository rmHeatQuantityRepository;

    @Autowired
    private FinalInspectionLotDetailsRepository finalInspectionLotDetailsRepository;

    @Autowired
    private InventoryEntryRepository inventoryEntryRepository;

    @Autowired
    private AzureBlobStorageService azureBlobStorageService;

    @Autowired
    private RmHeatFinalResultRepository rmHeatFinalResultRepository;

    @Autowired
    private ProcessLineFinalResultRepository processLineFinalResultRepository;

    @Autowired
    private FinalCumulativeResultsRepository finalCumulativeResultsRepository;

    @Autowired(required = false)
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @Override
    @Transactional(readOnly = true)
    public List<VendorInspectionCallStatusDto> getVendorInspectionCallsWithStatus(String vendorId) {
        logger.info("Fetching inspection calls with workflow status for vendor: {}", vendorId);

        long startTime = System.currentTimeMillis();

        // 1. Fetch all inspection calls for the vendor
        long stepStart = System.currentTimeMillis();
        // Vendor code is stored both as ":1084223" (regular calls) and "1084223" (ERC diversion calls created on
        // CM approval) — match both spellings so diversion calls are not missed.
        String bare = vendorId == null ? "" : vendorId.trim().replaceFirst("^:+", "");
        java.util.Set<String> vendorIds = new java.util.LinkedHashSet<>();
        if (vendorId != null) vendorIds.add(vendorId.trim());
        if (!bare.isEmpty()) {
            vendorIds.add(bare);
            vendorIds.add(":" + bare);
        }
        List<InspectionCall> inspectionCalls = vendorIds.isEmpty() ? java.util.Collections.emptyList()
                : inspectionCallRepository.findByVendorIdInOrderByCreatedAtDesc(vendorIds);
        logger.info("Step 1: Fetched {} inspection calls in {}ms", inspectionCalls.size(), (System.currentTimeMillis() - stepStart));

        if (inspectionCalls.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. Collect all necessary IDs for bulk fetching
        List<String> icNumbers = inspectionCalls.stream().map(InspectionCall::getIcNumber).collect(Collectors.toList());
        List<String> poNos = inspectionCalls.stream().map(InspectionCall::getPoNo).distinct().collect(Collectors.toList());

        // 3. Perform bulk fetches
        // Latest Transitions
        stepStart = System.currentTimeMillis();
        Map<String, WorkflowTransition> transitionMap = workflowTransitionRepository.findLatestByRequestIds(icNumbers)
                .stream().collect(Collectors.toMap(WorkflowTransition::getRequestId, wt -> wt, (wt1, wt2) -> wt1));
        logger.info("Step 3a: Fetched {} latest transitions in {}ms", transitionMap.size(), (System.currentTimeMillis() - stepStart));

        // PO Headers
        stepStart = System.currentTimeMillis();
        Map<String, PoHeader> poMap = poHeaderRepository.findByPoNoIn(poNos)
                .stream().collect(Collectors.toMap(PoHeader::getPoNo, ph -> ph, (ph1, ph2) -> ph1));
        logger.info("Step 3b: Fetched {} PO headers in {}ms", poMap.size(), (System.currentTimeMillis() - stepStart));

        // Note: Inspection Details (RM, Process, Final) are already eager-loaded via EntityGraph on findByVendorId

        // User Details (IE Names)
        stepStart = System.currentTimeMillis();
        Set<Integer> userIds = transitionMap.values().stream()
                .flatMap(wt -> Stream.of(wt.getAssignedToUser(), wt.getProcessIeUserId()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Integer, String> userNamesMap = Collections.emptyMap();
        Map<Integer, String> userMobilesMap = Collections.emptyMap();
        if (!userIds.isEmpty()) {
            List<UserMaster> users = userMasterRepository.findByUserIdIn(new ArrayList<>(userIds));
            userNamesMap = users.stream().collect(Collectors.toMap(
                    UserMaster::getUserId,
                    u -> Optional.ofNullable(u.getFullName()).orElse("Unknown"),
                    (e1, e2) -> e1
            ));
            userMobilesMap = users.stream().collect(Collectors.toMap(
                    UserMaster::getUserId,
                    u -> {
                        if (u.getMobileNumber() != null && !u.getMobileNumber().isBlank()) {
                            return u.getMobileNumber().trim();
                        } else if (u.getAlternateMobileNumber() != null && !u.getAlternateMobileNumber().isBlank()) {
                            return u.getAlternateMobileNumber().trim();
                        }
                        return "";
                    },
                    (e1, e2) -> e1
            ));
        }
        logger.info("Step 3c: Fetched {} user names in {}ms", userNamesMap.size(), (System.currentTimeMillis() - stepStart));

        // Additional nested data
        // RM Heat Quantities
        stepStart = System.currentTimeMillis();
        List<Long> rmDetailIds = inspectionCalls.stream()
                .map(InspectionCall::getRmInspectionDetails)
                .filter(Objects::nonNull)
                .map(RmInspectionDetails::getId)
                .collect(Collectors.toList());

        Map<Long, Long> rmHeatCountMap = Collections.emptyMap();
        if (!rmDetailIds.isEmpty()) {
            rmHeatCountMap = rmHeatQuantityRepository.findByRmInspectionDetailsIdIn(rmDetailIds)
                    .stream()
                    .filter(hq -> hq.getHeatNumber() != null && !hq.getHeatNumber().trim().isEmpty())
                    .collect(Collectors.groupingBy(
                            hq -> hq.getRmInspectionDetails().getId(),
                            Collectors.mapping(
                                    hq -> hq.getHeatNumber().trim(),
                                    Collectors.collectingAndThen(Collectors.toSet(), set -> (long) set.size())
                            )
                    ));
        }

        // Final Lot Details
        List<Long> finalDetailIds = inspectionCalls.stream()
                .map(InspectionCall::getFinalInspectionDetails)
                .filter(Objects::nonNull)
                .map(FinalInspectionDetails::getId)
                .collect(Collectors.toList());

        Map<Long, String> finalLotNoMap = Collections.emptyMap();
        if (!finalDetailIds.isEmpty()) {
            finalLotNoMap = finalInspectionLotDetailsRepository.findByFinalDetailIdIn(finalDetailIds)
                    .stream().collect(Collectors.toMap(
                            ld -> ld.getFinalDetailId(),
                            ld -> Optional.ofNullable(ld.getLotNumber()).orElse("N/A"),
                            (ld1, ld2) -> ld1 // Take first lot
                    ));
        }
        logger.info("Step 3d: Fetched extra details (Heat count/Lots) in {}ms", (System.currentTimeMillis() - stepStart));

        // 3e. Bulk-fetch actual accepted quantities from result tables
        stepStart = System.currentTimeMillis();
        List<String> rmIcNumbers = inspectionCalls.stream()
                .filter(ic -> "Raw Material".equalsIgnoreCase(ic.getTypeOfCall()))
                .map(InspectionCall::getIcNumber).collect(Collectors.toList());
        List<String> processIcNumbers = inspectionCalls.stream()
                .filter(ic -> "Process".equalsIgnoreCase(ic.getTypeOfCall()))
                .map(InspectionCall::getIcNumber).collect(Collectors.toList());
        List<String> finalIcNumbers = inspectionCalls.stream()
                .filter(ic -> "Final".equalsIgnoreCase(ic.getTypeOfCall()))
                .map(InspectionCall::getIcNumber).collect(Collectors.toList());

        Map<String, Long> acceptedQtyMap = new HashMap<>();
        if (!rmIcNumbers.isEmpty()) {
            rmHeatFinalResultRepository.sumAcceptedQtyByIcNumbers(rmIcNumbers)
                    .forEach(row -> acceptedQtyMap.put((String) row[0], ((Number) row[1]).longValue()));
        }
        if (!processIcNumbers.isEmpty()) {
            processLineFinalResultRepository.sumAcceptedQtyByIcNumbers(processIcNumbers)
                    .forEach(row -> acceptedQtyMap.put((String) row[0], ((Number) row[1]).longValue()));
        }
        if (!finalIcNumbers.isEmpty()) {
            finalCumulativeResultsRepository.sumAcceptedQtyByIcNumbers(finalIcNumbers)
                    .forEach(row -> acceptedQtyMap.put((String) row[0], ((Number) row[1]).longValue()));
        }
        logger.info("Step 3e: Fetched accepted qtys for {} calls in {}ms", acceptedQtyMap.size(), (System.currentTimeMillis() - stepStart));

        // 3f. Bulk-fetch IC Number & IC Date from edit tables (process_ic_edit, final_ic_edit, rm_ic_edit) FIRST, then fallback
        stepStart = System.currentTimeMillis();
        Map<String, String> certNoMap = new HashMap<>();
        Map<String, String> certDateMap = new HashMap<>();
        if (jdbcTemplate != null && !icNumbers.isEmpty()) {
            try {
                // 1. Primary Source: Query edit tables (process_ic_edit, final_ic_edit, rm_ic_edit) for created_at and ic_number
                for (String tbl : new String[]{"process_ic_edit", "final_ic_edit", "rm_ic_edit"}) {
                    try {
                        String sqlEdit = "SELECT ic_number, created_at FROM " + tbl + " WHERE ic_number IS NOT NULL AND created_at IS NOT NULL ORDER BY id DESC";
                        jdbcTemplate.query(sqlEdit, rs -> {
                            String icNum = rs.getString("ic_number");
                            Object crAtObj = rs.getObject("created_at");
                            if (icNum != null && !icNum.isBlank() && crAtObj != null) {
                                String icTrim = icNum.trim();
                                for (String callNo : icNumbers) {
                                    if (!certNoMap.containsKey(callNo) || !certDateMap.containsKey(callNo)) {
                                        String cleanCall = callNo != null ? callNo.trim() : "";
                                        String rawNum = cleanCall.contains("-") ? cleanCall.substring(cleanCall.indexOf("-") + 1).trim() : cleanCall;
                                        boolean isMatch = icTrim.equals(cleanCall)
                                                || icTrim.contains("/" + cleanCall + "/")
                                                || icTrim.contains(cleanCall)
                                                || (!rawNum.isEmpty() && (icTrim.contains("/" + rawNum + "/") || icTrim.contains(rawNum)));
                                        if (isMatch) {
                                            if (!certNoMap.containsKey(callNo)) {
                                                certNoMap.put(callNo, icTrim);
                                            }
                                            if (!certDateMap.containsKey(callNo)) {
                                                if (crAtObj instanceof java.time.LocalDateTime) {
                                                    certDateMap.put(callNo, ((java.time.LocalDateTime) crAtObj).format(DATE_FORMATTER));
                                                } else if (crAtObj instanceof java.sql.Timestamp) {
                                                    certDateMap.put(callNo, ((java.sql.Timestamp) crAtObj).toLocalDateTime().format(DATE_FORMATTER));
                                                } else if (crAtObj instanceof java.sql.Date) {
                                                    certDateMap.put(callNo, ((java.sql.Date) crAtObj).toLocalDate().format(DATE_FORMATTER));
                                                } else {
                                                    String s = crAtObj.toString().trim();
                                                    if (s.length() >= 10) {
                                                        certDateMap.put(callNo, s.substring(0, 10));
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        });
                    } catch (Exception ignored) {}
                }

                // 2. Secondary fallback: Query inspection_complete_details by CALL_NO for remaining calls
                List<String> missing = icNumbers.stream().filter(n -> !certNoMap.containsKey(n) || !certDateMap.containsKey(n)).collect(Collectors.toList());
                if (!missing.isEmpty()) {
                    for (int i = 0; i < missing.size(); i += 500) {
                        List<String> subList = missing.subList(i, Math.min(i + 500, missing.size()));
                        String inClause = "'" + String.join("','", subList) + "'";
                        String sql = "SELECT CALL_NO, CERTIFICATE_NO, CREATED_ON FROM inspection_complete_details WHERE CALL_NO IN (" + inClause + ") ORDER BY id ASC";
                        jdbcTemplate.query(sql, rs -> {
                            String callNo = rs.getString("CALL_NO");
                            String certNo = rs.getString("CERTIFICATE_NO");
                            Object crOnObj = rs.getObject("CREATED_ON");
                            if (callNo != null) {
                                if (!certNoMap.containsKey(callNo) && certNo != null && !certNo.isBlank()) {
                                    certNoMap.put(callNo, certNo.trim());
                                }
                                if (!certDateMap.containsKey(callNo) && crOnObj != null) {
                                    if (crOnObj instanceof java.time.LocalDateTime) {
                                        certDateMap.put(callNo, ((java.time.LocalDateTime) crOnObj).format(DATE_FORMATTER));
                                    } else if (crOnObj instanceof java.sql.Timestamp) {
                                        certDateMap.put(callNo, ((java.sql.Timestamp) crOnObj).toLocalDateTime().format(DATE_FORMATTER));
                                    } else {
                                        String s = crOnObj.toString().trim();
                                        if (s.length() >= 10) certDateMap.put(callNo, s.substring(0, 10));
                                    }
                                }
                            }
                        });
                    }
                }

                // 3. Tertiary fallback: Query certificate_storage for remaining calls
                List<String> stillMissing = icNumbers.stream().filter(n -> !certNoMap.containsKey(n) || !certDateMap.containsKey(n)).collect(Collectors.toList());
                if (!stillMissing.isEmpty()) {
                    try {
                        String sqlCs = "SELECT ic_number, file_name, ic_date, uploaded_at FROM certificate_storage WHERE ic_number IS NOT NULL ORDER BY id DESC";
                        jdbcTemplate.query(sqlCs, rs -> {
                            String icNum = rs.getString("ic_number");
                            String fName = rs.getString("file_name");
                            java.sql.Date icDt = rs.getDate("ic_date");
                            Object upAtObj = rs.getObject("uploaded_at");
                            for (String callNo : stillMissing) {
                                boolean match = (icNum != null && (icNum.equals(callNo) || icNum.contains("/" + callNo + "/") || icNum.contains(callNo)))
                                        || (fName != null && fName.contains(callNo));
                                if (match) {
                                    if (!certNoMap.containsKey(callNo)) {
                                        certNoMap.put(callNo, (icNum != null && !icNum.isBlank()) ? icNum.trim() : callNo);
                                    }
                                    if (!certDateMap.containsKey(callNo)) {
                                        if (icDt != null) {
                                            certDateMap.put(callNo, icDt.toString());
                                        } else if (upAtObj != null) {
                                            if (upAtObj instanceof java.time.LocalDateTime) {
                                                certDateMap.put(callNo, ((java.time.LocalDateTime) upAtObj).format(DATE_FORMATTER));
                                            } else if (upAtObj instanceof java.sql.Timestamp) {
                                                certDateMap.put(callNo, ((java.sql.Timestamp) upAtObj).toLocalDateTime().format(DATE_FORMATTER));
                                            } else {
                                                String s = upAtObj.toString().trim();
                                                if (s.length() >= 10) certDateMap.put(callNo, s.substring(0, 10));
                                            }
                                        }
                                    }
                                }
                            }
                        });
                    } catch (Exception ignored) {}
                }
            } catch (Exception e) {
                logger.warn("Step 3f: Error bulk-fetching certificates: {}", e.getMessage());
            }
        }
        logger.info("Step 3f: Fetched certificates for {} calls in {}ms", certNoMap.size(), (System.currentTimeMillis() - stepStart));

        // 4. Map each inspection call to DTO using bulk-fetched data
        stepStart = System.currentTimeMillis();
        final Map<Integer, String> finalUserNamesMap = userNamesMap;
        final Map<Integer, String> finalUserMobilesMap = userMobilesMap;
        final Map<Long, Long> finalRmHeatCountMap = rmHeatCountMap;
        final Map<Long, String> finalFinalLotNoMap = finalLotNoMap;
        final Map<String, Long> finalAcceptedQtyMap = acceptedQtyMap;
        final Map<String, String> finalCertNoMap = certNoMap;
        final Map<String, String> finalCertDateMap = certDateMap;

        List<VendorInspectionCallStatusDto> results = inspectionCalls.stream()
                .map(ic -> mapToVendorInspectionCallStatusDtoOptimized(
                        ic,
                        transitionMap.get(ic.getIcNumber()),
                        poMap.get(ic.getPoNo()),
                        ic.getRmInspectionDetails(),
                        ic.getProcessInspectionDetails(),
                        ic.getFinalInspectionDetails(),
                        finalUserNamesMap,
                        finalUserMobilesMap,
                        finalRmHeatCountMap,
                        finalFinalLotNoMap,
                        finalAcceptedQtyMap,
                        finalCertNoMap,
                        finalCertDateMap))
                .collect(Collectors.toList());

        long endTime = System.currentTimeMillis();
        logger.info("Successfully fetched {} inspection calls for vendor: {} in {}ms", results.size(), vendorId, (endTime - startTime));

        return results;
    }

    /**
     * Optimized mapping from InspectionCall entity to VendorInspectionCallStatusDto
     */
    private VendorInspectionCallStatusDto mapToVendorInspectionCallStatusDtoOptimized(
            InspectionCall ic,
            WorkflowTransition latestTransition,
            PoHeader ph,
            RmInspectionDetails rmDetails,
            List<ProcessInspectionDetails> processList,
            FinalInspectionDetails finalDetails,
            Map<Integer, String> userNamesMap,
            Map<Integer, String> userMobilesMap,
            Map<Long, Long> rmHeatCountMap,
            Map<Long, String> finalLotNoMap,
            Map<String, Long> acceptedQtyMap,
            Map<String, String> certNoMap,
            Map<String, String> certDateMap) {

        // Get item name and quantity based on type of call
        String itemName = getItemNameOptimized(ic, rmDetails, processList, finalDetails);
        Integer quantityOffered = getQuantityOfferedOptimized(ic, rmDetails, processList, finalDetails);

        // Fetch PoHeader details
        String rlyShortName = ph != null ? ph.getRlyShortName() : "N/A";
        String rlyCd = ph != null ? ph.getRlyCd() : "N/A";

        // IE Name & Mobile from Map
        String ieName = "Not Assigned";
        String ieContactNo = "";
        if (latestTransition != null) {
            Integer targetUserId = latestTransition.getAssignedToUser();
            if (targetUserId == null || targetUserId <= 0) {
                targetUserId = latestTransition.getProcessIeUserId();
            }
            if (targetUserId != null && targetUserId > 0) {
                ieName = userNamesMap.getOrDefault(targetUserId, "Not Assigned");
                ieContactNo = userMobilesMap.getOrDefault(targetUserId, "");
            }
        }

        // Get Heats/Lots count
        Integer noOfHeatsRM = null;
        String lotNoProcess = null;
        String lotNoFinal = null;
        String uom = "N/A";

        if ("Raw Material".equalsIgnoreCase(ic.getTypeOfCall()) && rmDetails != null) {
            Long count = rmHeatCountMap.get(rmDetails.getId());
            noOfHeatsRM = count != null ? count.intValue() : 0;
            uom = rmDetails.getUnitOfMeasurement();
        } else if ("Process".equalsIgnoreCase(ic.getTypeOfCall()) && processList != null && !processList.isEmpty()) {
            lotNoProcess = processList.get(0).getLotNumber();
        } else if ("Final".equalsIgnoreCase(ic.getTypeOfCall()) && finalDetails != null) {
            lotNoFinal = finalLotNoMap.get(finalDetails.getId());
        }

        String scheduledDate = null;
        boolean isScheduled = (latestTransition != null && (
                "SCHEDULED".equalsIgnoreCase(latestTransition.getStatus()) ||
                "IE_SCHEDULED".equalsIgnoreCase(latestTransition.getStatus()) ||
                "SCHEDULED".equalsIgnoreCase(latestTransition.getJobStatus()) ||
                (latestTransition.getAction() != null && latestTransition.getAction().toUpperCase().contains("SCHEDULE"))
        )) || ic.getActualInspectionDate() != null;
        if (isScheduled && ic.getActualInspectionDate() != null) {
            scheduledDate = ic.getActualInspectionDate().format(DATE_FORMATTER);
        }

        // Determine Certificate No and Date
        String certNo = certNoMap != null ? certNoMap.get(ic.getIcNumber()) : null;
        String certDate = certDateMap != null ? certDateMap.get(ic.getIcNumber()) : null;

        String effectiveStatus = latestTransition != null ? latestTransition.getStatus() : ic.getStatus();
        boolean isIbsOrComplete = effectiveStatus != null && (
                effectiveStatus.toUpperCase().contains("IBS") ||
                effectiveStatus.toUpperCase().contains("COMPLET")
        );

        if (isIbsOrComplete) {
            if (certNo == null || certNo.isBlank()) {
                String ieShort = "ARV";
                if (latestTransition != null && latestTransition.getAssignedToUser() != null) {
                    String fullIe = userNamesMap.get(latestTransition.getAssignedToUser());
                    if (fullIe != null && !fullIe.isBlank()) {
                        String[] parts = fullIe.trim().split("\\s+");
                        ieShort = parts[0].substring(0, Math.min(3, parts[0].length())).toUpperCase();
                    }
                }
                certNo = "N/" + ic.getIcNumber() + "/" + ieShort;
            }
            if (certDate == null || certDate.isBlank()) {
                if (latestTransition != null && latestTransition.getCreatedDate() != null) {
                    certDate = new java.text.SimpleDateFormat("yyyy-MM-dd").format(latestTransition.getCreatedDate());
                } else if (ic.getUpdatedAt() != null) {
                    certDate = ic.getUpdatedAt().format(DATE_FORMATTER);
                } else if (ic.getDesiredInspectionDate() != null) {
                    certDate = ic.getDesiredInspectionDate().format(DATE_FORMATTER);
                }
            }
        }

        return VendorInspectionCallStatusDto.builder()
                .workflowTransitionId(latestTransition != null ? latestTransition.getWorkflowTransitionId() : null)
                .icNumber(ic.getIcNumber())
                .poNo(ic.getPoNo())
                .poSerialNo(ic.getPoSerialNo())
                .typeOfCall(ic.getTypeOfCall())
                .desiredInspectionDate(ic.getDesiredInspectionDate() != null ? ic.getDesiredInspectionDate().format(DATE_FORMATTER) : null)
                .placeOfInspection(ic.getPlaceOfInspection())
                .itemName(itemName)
                .quantityOffered(quantityOffered)
                .workflowStatus(latestTransition != null ? latestTransition.getStatus() : ic.getStatus())
                .currentRoleName(latestTransition != null ? latestTransition.getCurrentRoleName() : null)
                .nextRoleName(latestTransition != null ? latestTransition.getNextRoleName() : null)
                .jobStatus(latestTransition != null ? latestTransition.getJobStatus() : null)
                .companyName(ic.getCompanyName())
                .unitName(ic.getUnitName())
                .createdAt(ic.getCreatedAt() != null ? ic.getCreatedAt().format(DATE_FORMATTER) : null)
                .updatedAt(ic.getUpdatedAt() != null ? ic.getUpdatedAt().format(DATE_FORMATTER) : null)
                .rlyShortName(rlyShortName)
                .rlyCd(rlyCd)
                .ercType(ic.getErcType())
                .noOfHeatsRM(noOfHeatsRM)
                .lotNoProcess(lotNoProcess)
                .lotNoFinal(lotNoFinal)
                .ieName(ieName)
                .ieContactNo(ieContactNo)
                .ieMobile(ieContactNo)
                .uom(uom)
                .scheduledDate(scheduledDate)
                .acceptedQty(acceptedQtyMap.getOrDefault(ic.getIcNumber(), 0L))
                .certificateNo(certNo)
                .certificateDate(certDate)
                .icNo(certNo)
                .icDate(certDate)
                .build();
    }

    private String getItemNameOptimized(InspectionCall ic, RmInspectionDetails rmDetails, List<ProcessInspectionDetails> processList, FinalInspectionDetails finalDetails) {
        if ("Raw Material".equalsIgnoreCase(ic.getTypeOfCall()) && rmDetails != null) {
            return rmDetails.getItemDescription();
        } else if ("Process".equalsIgnoreCase(ic.getTypeOfCall()) && processList != null && !processList.isEmpty()) {
            return "Process Inspection - Lot: " + processList.get(0).getLotNumber();
        } else if ("Final".equalsIgnoreCase(ic.getTypeOfCall()) && finalDetails != null) {
            return "Final Inspection - " + finalDetails.getTotalLots() + " lots";
        }
        return "N/A";
    }

    private Integer getQuantityOfferedOptimized(InspectionCall ic, RmInspectionDetails rmDetails, List<ProcessInspectionDetails> processList, FinalInspectionDetails finalDetails) {
        if ("Raw Material".equalsIgnoreCase(ic.getTypeOfCall()) && rmDetails != null) {
            return rmDetails.getOfferedQtyErc();
        } else if ("Process".equalsIgnoreCase(ic.getTypeOfCall()) && processList != null && !processList.isEmpty()) {
            return processList.stream().filter(p -> p.getOfferedQty() != null).mapToInt(p -> p.getOfferedQty()).sum();
        } else if ("Final".equalsIgnoreCase(ic.getTypeOfCall()) && finalDetails != null) {
            return finalDetails.getTotalOfferedQty();
        }
        return 0;
    }

    // Deprecated methods replaced by optimized versions

    @Autowired
    private com.sarthi.repository.rawmaterial.RmInspectionDetailsRepository rmInspectionDetailsRepository;

    @Autowired
    private com.sarthi.repository.finalmaterial.FinalInspectionDetailsRepository finalInspectionDetailsRepository;

    @Autowired
    private com.sarthi.repository.InspectionCompleteDetailsRepository inspectionCompleteDetailsRepository;

    @Autowired
    private FinalProcessIcMappingRepository finalProcessIcMappingRepository;

    @Autowired
    private ProcessInspectionDetailsRepository processInspectionDetailsRepository;

    @Autowired
    private ProcessRmIcMappingRepository processRmIcMappingRepository;

    @Autowired
    @Lazy
    private CaseLetterService caseLetterService;
    @Override
    @Transactional(readOnly = true)
    public boolean hasTcDocs(String callNo) {
        // DB lookup only — no blob download, so the case letter popup can show "available" for ~0 MB
        if (callNo == null || callNo.isBlank()) return false;
        return !resolveTcFilePaths(callNo).isEmpty();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] getTcDocsByCallNo(String callNo) {
        if (callNo == null || callNo.isBlank()) {
            throw new BusinessException(new ErrorDetails(AppConstant.NO_RECORD_FOUND, AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION, "Call number cannot be empty"));
        }
        String trimmed = callNo.trim();
        Set<String> tcFilePaths = resolveTcFilePaths(callNo);
        return downloadAndMergeTcDocs(trimmed, tcFilePaths);
    }

    private static final Pattern EMBEDDED_IC_PATTERN =
            Pattern.compile("(?i)(?:^|[^A-Z0-9])(E[RPF]-[A-Z0-9-]+?)(?=/|\\s|$)");

    /** Steps 1-5: resolve the TC file paths for a call across ER/EP/EF and diverted chains (DB only). Shared by hasTcDocs and getTcDocsByCallNo. */
    private Set<String> resolveTcFilePaths(String callNo) {
        if (callNo == null || callNo.isBlank()) {
            throw new BusinessException(new ErrorDetails(AppConstant.NO_RECORD_FOUND, AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION, "Call number cannot be empty"));
        }
        return resolveTcFilePaths(callNo, new LinkedHashSet<>());
    }

    private Set<String> resolveTcFilePaths(String callNo, Set<String> visited) {
        if (callNo == null || callNo.isBlank()) {
            return Collections.emptySet();
        }
        String trimmed = callNo.trim();
        String visitKey = trimmed.toUpperCase(Locale.ROOT);
        if (!visited.add(visitKey)) {
            return Collections.emptySet();
        }
        logger.info("Fetching TC docs for call number: {}", trimmed);

        Set<String> heatNumbers = new LinkedHashSet<>();
        Set<String> tcNumbers = new LinkedHashSet<>();
        Set<String> tcFilePaths = new LinkedHashSet<>();
        Set<Long> parentRmIcIds = new LinkedHashSet<>();
        Set<Long> parentProcessIcIds = new LinkedHashSet<>();
        Set<String> parentCallRefs = new LinkedHashSet<>();

        // Step 1: Build IC lookup variants (handling raw ICs, prefixes, and certificate strings like N/ER-xxx/IE)
        List<String> callVariants = buildCallVariants(trimmed);
        InspectionCall matchedCall = findInspectionCallByVariants(trimmed, callVariants);

        if (matchedCall != null) {
            if (matchedCall.getIcNumber() != null && !matchedCall.getIcNumber().isBlank()) {
                String canonicalIc = matchedCall.getIcNumber().trim();
                visited.add(canonicalIc.toUpperCase(Locale.ROOT));
                if (!callVariants.contains(canonicalIc)) {
                    callVariants.add(0, canonicalIc);
                }
            }

            // Diverted calls store parent IC / certificate references in sourceIcNo
            addCsvTokens(parentCallRefs, matchedCall.getSourceIcNo());

            // Step 2: Collect heats, TCs, and parent refs from RM, Process, and Final details
            collectRmDetails(matchedCall, heatNumbers, tcNumbers);
            collectProcessDetails(matchedCall.getId(), heatNumbers, parentRmIcIds, parentCallRefs);
            collectFinalDetails(matchedCall.getId(), heatNumbers, parentRmIcIds, parentProcessIcIds, parentCallRefs);
        }

        // Step 3: Fallback query via RmHeatQuantityRepository
        if (heatNumbers.isEmpty() && tcNumbers.isEmpty()) {
            for (String variant : callVariants) {
                List<RmHeatQuantity> hqList = rmHeatQuantityRepository.findByInspectionCallNo(variant);
                if (hqList != null && !hqList.isEmpty()) {
                    collectFromRmHeatQuantities(hqList, heatNumbers, tcNumbers);
                    break;
                }
            }
        }

        // Step 3b: Walk parent Process ICs -> recurse & also harvest their direct RM refs/heats
        for (Long processIcId : parentProcessIcIds) {
            if (processIcId == null) continue;
            inspectionCallRepository.findFirstById(processIcId)
                    .map(InspectionCall::getIcNumber)
                    .filter(ic -> ic != null && !ic.isBlank())
                    .ifPresent(ic -> tcFilePaths.addAll(resolveTcFilePaths(ic, visited)));
            collectProcessDetails(processIcId, heatNumbers, parentRmIcIds, parentCallRefs);
        }

        // Step 3c: Walk parent RM ICs -> recurse & also harvest their RM heats/TCs directly
        for (Long rmIcId : parentRmIcIds) {
            if (rmIcId == null) continue;
            inspectionCallRepository.findFirstById(rmIcId)
                    .map(InspectionCall::getIcNumber)
                    .filter(ic -> ic != null && !ic.isBlank())
                    .ifPresent(ic -> tcFilePaths.addAll(resolveTcFilePaths(ic, visited)));
            rmInspectionDetailsRepository.findByIcId(rmIcId)
                    .ifPresent(rm -> collectFromRmDetailsEntity(rm, heatNumbers, tcNumbers));
        }

        // Step 3d: Walk parent IC / certificate references (e.g. E/ER-0925260011/ADITYA or EP-xxx)
        for (String ref : parentCallRefs) {
            String resolvedRef = resolveCallNoFromRef(ref);
            if (resolvedRef != null && !resolvedRef.isBlank() && !resolvedRef.equalsIgnoreCase(trimmed)) {
                tcFilePaths.addAll(resolveTcFilePaths(resolvedRef, visited));
            }
        }

        logger.info("Resolved Heat Numbers: {} and TC Numbers: {} for call: {}", heatNumbers, tcNumbers, trimmed);

        // Step 4: Find inventory entries by heat numbers and TC numbers (vendor-scoped first, fallback unscoped for unmatched)
        List<String> vendorCodes = buildVendorCodeVariants(matchedCall != null ? matchedCall.getVendorId() : null);
        collectInventoryTcPaths(heatNumbers, tcNumbers, vendorCodes, tcFilePaths);

        // Step 5: Fallback to repository native query if still empty
        if (tcFilePaths.isEmpty()) {
            for (String variant : callVariants) {
                List<String> paths = inventoryEntryRepository.findTcFilePathsByCallNo(variant);
                if (paths != null && !paths.isEmpty()) {
                    for (String path : paths) {
                        if (path != null && !path.isBlank()) {
                            tcFilePaths.add(path.trim());
                        }
                    }
                    break;
                }
            }
        }

        logger.info("Found {} TC file paths for call {}: {}", tcFilePaths.size(), trimmed, tcFilePaths);
        return tcFilePaths;
    }

    private List<String> buildCallVariants(String trimmed) {
        Set<String> variants = new LinkedHashSet<>();
        variants.add(trimmed);
        String extracted = extractEmbeddedIc(trimmed);
        if (extracted != null) {
            variants.add(extracted);
        }
        if (trimmed.contains("-") && !trimmed.contains("/")) {
            String afterDash = trimmed.substring(trimmed.indexOf("-") + 1).trim();
            if (!afterDash.isBlank()) {
                variants.add(afterDash);
            }
        }
        if (!trimmed.contains("/") && !trimmed.toUpperCase(Locale.ROOT).startsWith("ER-")
                && !trimmed.toUpperCase(Locale.ROOT).startsWith("EP-")
                && !trimmed.toUpperCase(Locale.ROOT).startsWith("EF-")) {
            variants.add("ER-" + trimmed);
            variants.add("EP-" + trimmed);
            variants.add("EF-" + trimmed);
        }
        return new ArrayList<>(variants);
    }

    private InspectionCall findInspectionCallByVariants(String trimmed, List<String> callVariants) {
        for (String variant : callVariants) {
            if (variant == null || variant.isBlank()) continue;
            Optional<InspectionCall> opt = inspectionCallRepository.findByIcNumber(variant);
            if (opt.isPresent()) {
                InspectionCall call = opt.get();
                logger.info("Found InspectionCall with ID: {} for variant: {}", call.getId(), variant);
                return call;
            }
        }
        // Try certificate number lookup if raw string is an issued certificate (e.g. N/ER-0925260011/ADITYA)
        Optional<String> certCallNo = inspectionCompleteDetailsRepository.findByCertificateNo(trimmed)
                .map(InspectionCompleteDetails::getCallNo)
                .filter(c -> c != null && !c.isBlank());
        if (certCallNo.isPresent()) {
            String resolved = certCallNo.get().trim();
            callVariants.add(resolved);
            Optional<InspectionCall> opt = inspectionCallRepository.findByIcNumber(resolved);
            if (opt.isPresent()) {
                logger.info("Found InspectionCall with ID: {} via certificate mapping: {}", opt.get().getId(), resolved);
                return opt.get();
            }
        }
        return null;
    }

    private void collectRmDetails(InspectionCall matchedCall, Set<String> heatNumbers, Set<String> tcNumbers) {
        RmInspectionDetails rmDetails = matchedCall.getRmInspectionDetails();
        if (rmDetails == null) {
            rmDetails = rmInspectionDetailsRepository.findByIcId(matchedCall.getId()).orElse(null);
        }
        if (rmDetails != null) {
            logger.info("Found RmInspectionDetails ID: {} for InspectionCall ID: {}", rmDetails.getId(), matchedCall.getId());
            collectFromRmDetailsEntity(rmDetails, heatNumbers, tcNumbers);
        }
    }

    private void collectFromRmDetailsEntity(RmInspectionDetails rmDetails, Set<String> heatNumbers, Set<String> tcNumbers) {
        addCsvTokens(tcNumbers, rmDetails.getTcNumber());
        addCsvTokens(heatNumbers, rmDetails.getHeatNumbers());
        if (rmDetails.getId() != null) {
            List<RmHeatQuantity> hqList = rmHeatQuantityRepository.findByRmDetailId(Math.toIntExact(rmDetails.getId()));
            collectFromRmHeatQuantities(hqList, heatNumbers, tcNumbers);
        }
    }

    private void collectFromRmHeatQuantities(List<RmHeatQuantity> hqList, Set<String> heatNumbers, Set<String> tcNumbers) {
        if (hqList == null) return;
        for (RmHeatQuantity hq : hqList) {
            addCsvTokens(heatNumbers, hq.getHeatNumber());
            addCsvTokens(tcNumbers, hq.getTcNumber());
        }
    }

    private void collectProcessDetails(Long processIcId, Set<String> heatNumbers,
                                       Set<Long> parentRmIcIds, Set<String> parentCallRefs) {
        if (processIcId == null) return;
        List<ProcessInspectionDetails> pidList = processInspectionDetailsRepository.findByIcId(processIcId);
        if (pidList != null) {
            for (ProcessInspectionDetails pid : pidList) {
                addCsvTokens(heatNumbers, pid.getHeatNumber());
                if (pid.getRmIcId() != null) parentRmIcIds.add(pid.getRmIcId());
                addCsvTokens(parentCallRefs, pid.getRmIcNumber());
            }
        }
        List<ProcessRmIcMapping> primList = processRmIcMappingRepository.findByProcessIcId(processIcId);
        if (primList != null) {
            for (ProcessRmIcMapping prim : primList) {
                addCsvTokens(heatNumbers, prim.getHeatNumber());
                if (prim.getRmIcId() != null) parentRmIcIds.add(prim.getRmIcId());
                addCsvTokens(parentCallRefs, prim.getRmIcNumber());
            }
        }
    }

    private void collectFinalDetails(Long finalIcId, Set<String> heatNumbers, Set<Long> parentRmIcIds,
                                     Set<Long> parentProcessIcIds, Set<String> parentCallRefs) {
        if (finalIcId == null) return;
        FinalInspectionDetails fd = finalInspectionDetailsRepository.findByIcId(finalIcId).orElse(null);
        if (fd != null) {
            if (fd.getRmIcId() != null) parentRmIcIds.add(fd.getRmIcId());
            addCsvTokens(parentCallRefs, fd.getRmIcNumber());
            if (fd.getProcessIcId() != null) parentProcessIcIds.add(fd.getProcessIcId());
            addCsvTokens(parentCallRefs, fd.getProcessIcNumber());

            if (fd.getId() != null) {
                List<FinalInspectionLotDetails> lots = finalInspectionLotDetailsRepository.findByFinalDetailId(fd.getId());
                if (lots != null) {
                    for (FinalInspectionLotDetails lot : lots) {
                        addCsvTokens(heatNumbers, lot.getHeatNumber());
                        if (lot.getProcessIcId() != null) parentProcessIcIds.add(lot.getProcessIcId());
                        addCsvTokens(parentCallRefs, lot.getProcessIcNumber());
                    }
                }
            }
        }
        List<FinalProcessIcMapping> fpimList = finalProcessIcMappingRepository.findByFinalIcId(finalIcId);
        if (fpimList != null) {
            for (FinalProcessIcMapping fpim : fpimList) {
                addCsvTokens(heatNumbers, fpim.getHeatNumber());
                if (fpim.getProcessIcId() != null) parentProcessIcIds.add(fpim.getProcessIcId());
                addCsvTokens(parentCallRefs, fpim.getProcessIcNumber());
            }
        }
    }

    private String resolveCallNoFromRef(String ref) {
        if (ref == null || ref.isBlank()) return null;
        String trimmed = ref.trim();
        Optional<String> fromCert = inspectionCompleteDetailsRepository.findByCertificateNo(trimmed)
                .map(InspectionCompleteDetails::getCallNo)
                .filter(c -> c != null && !c.isBlank());
        if (fromCert.isPresent()) {
            return fromCert.get().trim();
        }
        String extracted = extractEmbeddedIc(trimmed);
        return extracted != null ? extracted : trimmed;
    }

    private String extractEmbeddedIc(String value) {
        if (value == null || value.isBlank()) return null;
        Matcher m = EMBEDDED_IC_PATTERN.matcher(value.trim());
        if (m.find()) {
            return m.group(1).trim();
        }
        if (value.contains("/")) {
            for (String part : value.split("/")) {
                String p = part.trim();
                if (p.matches("(?i)E[RPF]-.+")) {
                    return p;
                }
            }
        }
        return null;
    }

    private void addCsvTokens(Set<String> target, String raw) {
        if (raw == null || raw.isBlank()) return;
        for (String token : raw.split(",")) {
            String t = token.trim();
            if (!t.isBlank()) {
                target.add(t);
            }
        }
    }

    private List<String> buildVendorCodeVariants(String vendorId) {
        if (vendorId == null || vendorId.isBlank()) return Collections.emptyList();
        String trimmed = vendorId.trim();
        Set<String> variants = new LinkedHashSet<>();
        variants.add(trimmed);
        if (trimmed.startsWith(":")) {
            String bare = trimmed.substring(1).trim();
            if (!bare.isBlank()) variants.add(bare);
        } else {
            variants.add(":" + trimmed);
        }
        return new ArrayList<>(variants);
    }

    private void collectInventoryTcPaths(Set<String> heatNumbers, Set<String> tcNumbers,
                                         List<String> vendorCodes, Set<String> tcFilePaths) {
        if (heatNumbers.isEmpty() && tcNumbers.isEmpty()) {
            return;
        }
        Set<String> matchedHeats = new LinkedHashSet<>();
        Set<String> matchedTcs = new LinkedHashSet<>();

        if (!vendorCodes.isEmpty()) {
            if (!heatNumbers.isEmpty()) {
                addMatchingInventoryEntries(
                        inventoryEntryRepository.findByHeatNumberInAndVendorCodeIn(new ArrayList<>(heatNumbers), vendorCodes),
                        tcFilePaths, matchedHeats, matchedTcs);
            }
            if (!tcNumbers.isEmpty()) {
                addMatchingInventoryEntries(
                        inventoryEntryRepository.findByTcNumberInAndVendorCodeIn(new ArrayList<>(tcNumbers), vendorCodes),
                        tcFilePaths, matchedHeats, matchedTcs);
            }
        }

        List<String> remainingHeats = heatNumbers.stream()
                .filter(h -> !matchedHeats.contains(h.toUpperCase(Locale.ROOT)))
                .collect(Collectors.toList());
        List<String> remainingTcs = tcNumbers.stream()
                .filter(t -> !matchedTcs.contains(t.toUpperCase(Locale.ROOT)))
                .collect(Collectors.toList());

        if (!remainingHeats.isEmpty()) {
            addMatchingInventoryEntries(
                    inventoryEntryRepository.findByHeatNumberIn(remainingHeats),
                    tcFilePaths, matchedHeats, matchedTcs);
        }
        if (!remainingTcs.isEmpty()) {
            addMatchingInventoryEntries(
                    inventoryEntryRepository.findByTcNumberIn(remainingTcs),
                    tcFilePaths, matchedHeats, matchedTcs);
        }
    }

    private void addMatchingInventoryEntries(List<InventoryEntry> entries, Set<String> tcFilePaths,
                                             Set<String> matchedHeats, Set<String> matchedTcs) {
        if (entries == null) return;
        for (InventoryEntry ie : entries) {
            if (ie.getTcFilePath() != null && !ie.getTcFilePath().isBlank()) {
                tcFilePaths.add(ie.getTcFilePath().trim());
                if (ie.getHeatNumber() != null && !ie.getHeatNumber().isBlank()) {
                    matchedHeats.add(ie.getHeatNumber().trim().toUpperCase(Locale.ROOT));
                }
                if (ie.getTcNumber() != null && !ie.getTcNumber().isBlank()) {
                    matchedTcs.add(ie.getTcNumber().trim().toUpperCase(Locale.ROOT));
                }
            }
        }
    }

    /** Steps 6-7: download the TC PDFs from Azure (across configured accounts) and merge them via PDFBox. */
    private byte[] downloadAndMergeTcDocs(String trimmed, Set<String> tcFilePaths) {
        if (tcFilePaths.isEmpty()) {
            throw new BusinessException(new ErrorDetails(AppConstant.NO_RECORD_FOUND, AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION, "No TC Documents found for this call number"));
        }

        // Step 6: Download all TC PDF files from Azure Storage (preserving URL host/container)
        List<byte[]> pdfBytesList = new ArrayList<>();
        for (String path : tcFilePaths) {
            if (path == null || path.isBlank()) continue;
            try {
                byte[] pdfBytes = azureBlobStorageService.downloadFileByPath(path);
                if (pdfBytes != null && pdfBytes.length > 0) {
                    pdfBytesList.add(pdfBytes);
                }
            } catch (Exception e) {
                logger.error("Failed to download TC document from blob: {}", path, e);
            }
        }

        if (pdfBytesList.isEmpty()) {
            throw new BusinessException(new ErrorDetails(AppConstant.NO_RECORD_FOUND, AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION, "Failed to download any TC Documents"));
        }

        if (pdfBytesList.size() == 1) {
            return pdfBytesList.get(0);
        }

        // Step 7: Merge multiple TC files into a single PDF
        try {
            return caseLetterService.mergePdfs(pdfBytesList);
        } catch (Exception e) {
            logger.error("Error merging PDF documents for call: {}", trimmed, e);
            throw new BusinessException(new ErrorDetails(AppConstant.INTERNAL_SERVER_ERROR, AppConstant.ERROR_TYPE_CODE_INTERNAL, AppConstant.ERROR_TYPE_INTERNAL, "Error merging TC documents"));
        }
    }
}