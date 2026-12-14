package com.sarthi.service.Impl;

import com.sarthi.dto.CallLetterDetailsDto;
import com.sarthi.entity.PoHeader;
import com.sarthi.entity.PoItem;
import com.sarthi.entity.UserMaster;
import com.sarthi.entity.RmHeatFinalResult;
import com.sarthi.entity.finalmaterial.FinalInspectionDetails;
import com.sarthi.entity.processmaterial.ProcessInspectionDetails;
import com.sarthi.entity.rawmaterial.InspectionCall;
import com.sarthi.entity.rawmaterial.RmInspectionDetails;
import com.sarthi.entity.rawmaterial.RmHeatQuantity;
import com.sarthi.repository.PoHeaderRepository;
import com.sarthi.repository.PoItemRepository;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.repository.RmHeatFinalResultRepository;
import com.sarthi.repository.finalmaterial.FinalCumulativeResultsRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.repository.rawmaterial.RmHeatQuantityRepository;
import com.sarthi.service.CallLetterService;
import com.sarthi.Sleeper.entity.ProductionDeclaration.ProductionDeclaration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.sarthi.util.CommonUtils;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.stream.Collectors;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Implementation of CallLetterService.
 * Joins inspection_calls + po_header + po_item + type-specific detail tables
 * to produce the enriched DTO consumed by the PDF generator.
 */
@Service
public class CallLetterServiceImpl implements CallLetterService {

    private static final Logger logger = LoggerFactory.getLogger(CallLetterServiceImpl.class);

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    // Sleeper dimension forms save a rejection as "<parameter>: <sub-reason>" with a side token, e.g. "Rail Seat: Rail Seat (+)"
    private static final String REASON_SEPARATOR = ":";
    private static final String PLUS_SIDE = "(+)";
    private static final String MINUS_SIDE = "(-)";

    static class DefectDetail {
        final String reason;
        final Long moduleId;
        DefectDetail(String reason, Long moduleId) {
            this.reason = reason;
            this.moduleId = moduleId;
        }
    }

    /** How strongly a rejected-result row speaks for its sleeper; see {@link #indexRejectionRows}. */
    private record RejectionRank(boolean hasReason, boolean active, long id) {
        boolean outranks(RejectionRank other) {
            if (hasReason != other.hasReason) return hasReason;
            if (active != other.active) return active;
            return id < other.id;
        }
    }

    private static boolean toActive(Object value) {
        if (value == null) return true; // only an explicit false marks a superseded row
        if (value instanceof Boolean b) return b;
        if (value instanceof Number n) return n.intValue() != 0;
        String s = String.valueOf(value).trim();
        return !(s.equals("0") || s.equalsIgnoreCase("false"));
    }

    /**
     * Index rows of findRejectionDetailsByBatchNumbers
     * (batch_number, sleeper_no, sleeper_id, rejection_reason, mod_id, casting_date, id, active) by sleeper.
     * <p>
     * Every inspection module saves its own row for a sleeper, and a later module re-saves a sleeper rejected earlier
     * without knowing why. The module that first rejected the sleeper holds the reason, so per sleeper the row kept is:
     * one with a reason, then an active one, then the earliest (lowest id). The row order of the query does not matter.
     * <p>
     * Batch and sleeper numbers repeat across casting dates, so a dated result is keyed by its cast date and is used only
     * for that date (or for a call batch without a cast date); see {@link #findDefect}.
     */
    static java.util.Map<String, DefectDetail> indexRejectionRows(List<Object[]> rows) {
        java.util.Map<String, DefectDetail> defects = new java.util.HashMap<>();
        if (rows == null) return defects;
        java.util.Map<String, RejectionRank> ranks = new java.util.HashMap<>();
        for (Object[] row : rows) {
            if (row == null || row.length < 4) continue;
            String bNo = row[0] != null ? String.valueOf(row[0]).trim() : "";
            String sNo = row[1] != null ? String.valueOf(row[1]).trim() : "";
            if (sNo.isEmpty()) continue;
            String reason = row[3] != null ? String.valueOf(row[3]).trim() : "";
            Long modId = null;
            if (row.length >= 5 && row[4] instanceof Number n) modId = n.longValue();
            LocalDate rowCastDate = row.length >= 6 ? toLocalDate(row[5]) : null;
            long id = row.length >= 7 && row[6] instanceof Number n ? n.longValue() : Long.MAX_VALUE;
            boolean active = row.length < 8 || toActive(row[7]);

            String cleanBNo = bNo.replaceAll("(?i)^batch\\s*[-_:]*\\s*", "").trim();
            String cleanSNo = sNo.replaceAll("\\s+", "").toLowerCase();
            DefectDetail dd = new DefectDetail(reason, modId);
            RejectionRank rank = new RejectionRank(!reason.isEmpty(), active, id);

            String prefix = rowCastDate != null ? ANY_DATE_PREFIX : "";
            List<String> keys = new java.util.ArrayList<>();
            if (rowCastDate != null) keys.add(defectKey(cleanBNo, rowCastDate, cleanSNo));
            keys.add(prefix + cleanBNo.toLowerCase() + ":" + cleanSNo);
            keys.add(prefix + bNo.toLowerCase() + ":" + cleanSNo);
            keys.add(prefix + cleanSNo);
            for (String key : keys) {
                RejectionRank current = ranks.get(key);
                if (current == null || rank.outranks(current)) {
                    ranks.put(key, rank);
                    defects.put(key, dd);
                }
            }
        }
        return defects;
    }

    /** Prefix of the batch-number-only keys of results that carry a cast date. */
    private static final String ANY_DATE_PREFIX = "any|";

    /** Rejection lookup key for one sleeper of one batch cast on one date. */
    private static String defectKey(String cleanBatchNo, LocalDate castDate, String cleanSleeperNo) {
        return cleanBatchNo.toLowerCase() + "@" + castDate + ":" + cleanSleeperNo;
    }

    /**
     * The rejection of this sleeper in this batch. A call batch with a cast date uses the result of that cast date,
     * else a result saved without a cast date; it never takes a result of another casting of the same batch number.
     * A call batch without a cast date can use any result for the batch number (newest first).
     */
    private static DefectDetail findDefect(java.util.Map<String, DefectDetail> defects, String cleanBatchNo,
                                           String rawBatchNo, LocalDate castDate, String cleanSleeperNo) {
        DefectDetail dd = castDate != null ? defects.get(defectKey(cleanBatchNo, castDate, cleanSleeperNo)) : null;
        for (String prefix : castDate != null ? new String[]{""} : new String[]{"", ANY_DATE_PREFIX}) {
            if (dd == null) dd = defects.get(prefix + cleanBatchNo.toLowerCase() + ":" + cleanSleeperNo);
            if (dd == null) dd = defects.get(prefix + rawBatchNo.toLowerCase() + ":" + cleanSleeperNo);
            if (dd == null) dd = defects.get(prefix + cleanSleeperNo);
        }
        return dd;
    }

    /** A native query DATE column arrives as java.sql.Date, LocalDate or text depending on driver/Hibernate version. */
    private static LocalDate toLocalDate(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDate ld) return ld;
        if (value instanceof java.sql.Date d) return d.toLocalDate();
        if (value instanceof java.sql.Timestamp ts) return ts.toLocalDateTime().toLocalDate();
        if (value instanceof java.time.LocalDateTime ldt) return ldt.toLocalDate();
        String s = String.valueOf(value).trim();
        try {
            return s.length() >= 10 ? LocalDate.parse(s.substring(0, 10)) : null;
        } catch (Exception e) {
            return null;
        }
    }

    @Autowired
    private InspectionCallRepository inspectionCallRepository;

    @Autowired
    private PoHeaderRepository poHeaderRepository;

    @Autowired
    private PoItemRepository poItemRepository;

    @Autowired
    private UserMasterRepository userMasterRepository;

    @Autowired
    private RmHeatFinalResultRepository rmHeatFinalResultRepository;

    @Autowired
    private FinalCumulativeResultsRepository finalCumulativeResultsRepository;

    @Autowired
    private RmHeatQuantityRepository rmHeatQuantityRepository;

    @Autowired
    private com.sarthi.repository.WorkflowTransitionRepository workflowTransitionRepository;

    @Autowired
    private com.sarthi.repository.PincodePoIMappingRepository pincodePoIMappingRepository;

    @Autowired
    private com.sarthi.repository.PoiProcessIeMappingRepository poiProcessIeMappingRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperInspectionCallRepository sleeperInspectionCallRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.VendorPlantRepository vendorPlantRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.SleeperPoiIeMappingRepository sleeperPoiIeMappingRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.SleeperWorkflowRepository sleeperWorkflowRepository;

    @Autowired
    private com.sarthi.config.SleeperQtyUomProperties sleeperQtyUomProperties;

    @Autowired
    private com.sarthi.repository.VendorMasterRepository vendorMasterRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.ProductionDeclaration.ProductionDeclarationRepository productionDeclarationRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.ProductionDeclaration.ProductionSleeperRepository productionSleeperRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.EtSleeperDetailsRepository etSleeperDetailsRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.FinalInspectionRepository.InspectionTestResultRepository inspectionTestResultRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.ModulusOfFailureRepository modulusOfFailureRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.MfTestDetailsRepository mfTestDetailsRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.FInalCallRepo.SleeperFinalResultRepository sleeperFinalResultRepository;

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public CallLetterDetailsDto getCallLetterDetails(String requestId) {
        logger.info("Fetching call letter details for requestId: {}", requestId);

        CallLetterDetailsDto dto = new CallLetterDetailsDto();
        dto.setRequestId(requestId);

        // -------------------------------------------------------
        // 1. Fetch the core inspection call row
        // -------------------------------------------------------
        Optional<InspectionCall> icOpt = inspectionCallRepository.findFirstByIcNumber(requestId);
        if (icOpt.isEmpty()) {
            // Check if it is a Sleeper Inspection Call
            Optional<com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall> sleeperOpt = sleeperInspectionCallRepository.findByCallNoWithBatches(requestId);
            if (sleeperOpt.isEmpty()) {
                sleeperOpt = sleeperInspectionCallRepository.findByCallNo(requestId);
            }
            if (sleeperOpt.isPresent()) {
                return enrichFromSleeperCall(sleeperOpt.get(), dto);
            }

            logger.warn("No InspectionCall or SleeperInspectionCall found for requestId: {}", requestId);
            return dto;
        }
        InspectionCall ic = icOpt.get();

        dto.setTypeOfCall(ic.getTypeOfCall());
        dto.setProductType(ic.getTypeOfCall());
        dto.setRemarks(ic.getRemarks());

        String poiCode = ic.getPlaceOfInspection();

        List<String> poiParts = new java.util.ArrayList<>();
        String cName = ic.getCompanyName() != null ? ic.getCompanyName().trim() : "";
        if (!cName.isEmpty()) {
            poiParts.add(cName);
        }
        
        String uName = ic.getUnitName() != null ? ic.getUnitName().trim() : "";
        String uAddress = ic.getUnitAddress() != null ? ic.getUnitAddress().trim() : "";
        
        if (!uName.isEmpty()) {
            String normUName = normalizeForComparison(uName);
            String normUAddress = normalizeForComparison(uAddress);
            String normCName = normalizeForComparison(cName);

            boolean inCName = !cName.isEmpty() && (cName.toLowerCase().contains(uName.toLowerCase()) || normCName.contains(normUName));
            boolean inAddress = !uAddress.isEmpty() && (uAddress.toLowerCase().contains(uName.toLowerCase()) || normUAddress.contains(normUName));
            if (!inCName && !inAddress) {
                poiParts.add(uName);
            }
        }
        if (!uAddress.isEmpty()) {
            poiParts.add(uAddress);
        }

        if (!poiParts.isEmpty()) {
            String joined = String.join(", ", poiParts);
            String[] split = joined.split("[,\\r\\n]+");
            java.util.List<String> unique = new java.util.ArrayList<>();
            java.util.Set<String> seenLower = new java.util.HashSet<>();
            for (String s : split) {
                String trimmed = s.trim();
                if (!trimmed.isEmpty()) {
                    String normalized = normalizeForComparison(trimmed);
                    if (!seenLower.contains(normalized)) {
                        unique.add(trimmed);
                        seenLower.add(normalized);
                    }
                }
            }
            dto.setPlaceOfInspection(String.join(", ", unique));
        } else {
            if (poiCode != null && !poiCode.isBlank()) {
                try {
                    java.util.Optional<com.sarthi.entity.PincodePoIMapping> poiOpt = pincodePoIMappingRepository
                            .findFirstByPoiCode(poiCode);
                    if (poiOpt.isPresent() && poiOpt.get().getAddress() != null) {
                        dto.setPlaceOfInspection(poiOpt.get().getAddress());
                    } else {
                        dto.setPlaceOfInspection(poiCode);
                    }
                } catch (Exception e) {
                    logger.error("Error looking up POI for code: {}", poiCode, e);
                    dto.setPlaceOfInspection(poiCode);
                }
            }
        }

        dto.setDesiredInspectionDate(
                ic.getDesiredInspectionDate() != null ? ic.getDesiredInspectionDate().toString() : null);
        dto.setOfferedInstallmentNo(ic.getIcNumber());

        // Fetch contact details from UserMaster based on vendorId
        if (ic.getVendorId() != null) {
            try {
                Optional<UserMaster> vendorUserOpt = userMasterRepository.findFirstByUserName(ic.getVendorId());
                if (vendorUserOpt.isPresent()) {
                    UserMaster vendorUser = vendorUserOpt.get();
                    dto.setContactPersonName(vendorUser.getFullName());
                    dto.setContactMobile(vendorUser.getMobileNumber());
                    dto.setContactEmail(vendorUser.getEmail());
                }
            } catch (Exception e) {
                logger.error("Error looking up vendor user for vendorId: {}", ic.getVendorId(), e);
            }
        }

        // Fetch RIO from the latest workflow transition for this call that has a non-null RIO
        try {
            com.sarthi.entity.WorkflowTransition wt = workflowTransitionRepository
                    .findFirstByRequestIdAndRioIsNotNullOrderByWorkflowTransitionIdDesc(requestId);
            if (wt != null && wt.getRio() != null) {
                dto.setRio(wt.getRio());
            }
        } catch (Exception e) {
            logger.error("Error fetching RIO for requestId: {}", requestId, e);
        }

        // Fetch Assigned IE details (for Process calls, fetch multiple mapped Process IEs from poi_process_ie_mapping)
        try {
            boolean ieSet = false;
            String callTypeStr = ic.getTypeOfCall() != null ? ic.getTypeOfCall().toLowerCase() : "";
            boolean isProcessCall = requestId.startsWith("EP") || callTypeStr.contains("process");
            boolean isFinalCall = requestId.startsWith("EF") || callTypeStr.contains("final");

            if (isProcessCall && poiCode != null && !poiCode.isBlank()) {
                List<Long> userIds = poiProcessIeMappingRepository.findUserIdsByPoiCode(poiCode);
                if (userIds != null && !userIds.isEmpty()) {
                    List<String> iePairs = new java.util.ArrayList<>();
                    for (Long uId : userIds) {
                        Optional<UserMaster> uOpt = userMasterRepository.findById(uId.intValue());
                        if (uOpt.isPresent()) {
                            UserMaster u = uOpt.get();
                            String name = u.getFullName() != null ? u.getFullName() : u.getUsername();
                            String mobile = u.getMobileNumber();
                            if (name != null && !name.isBlank()) {
                                String pair = (mobile != null && !mobile.isBlank())
                                        ? name + " - " + mobile
                                        : name;
                                if (!iePairs.contains(pair)) {
                                    iePairs.add(pair);
                                }
                            }
                        }
                    }
                    if (!iePairs.isEmpty()) {
                        dto.setIeName(String.join(", ", iePairs));
                        dto.setIeMobile(null);
                        ieSet = true;
                    }
                }
            }

            if (!ieSet) {
                java.util.List<com.sarthi.entity.WorkflowTransition> transitions = workflowTransitionRepository
                        .findByRequestIdOrderByWorkflowTransitionIdDesc(requestId);
                if (transitions != null) {
                    for (com.sarthi.entity.WorkflowTransition transition : transitions) {
                        Integer ieUserId = null;
                        if (transition.getAssignedToUser() != null) {
                            ieUserId = transition.getAssignedToUser();
                        } else if (!isFinalCall && transition.getProcessIeUserId() != null) {
                            ieUserId = transition.getProcessIeUserId();
                        }

                        if (ieUserId != null) {
                            java.util.Optional<UserMaster> ieUserOpt = userMasterRepository.findById(ieUserId);
                            if (ieUserOpt.isPresent()) {
                                UserMaster ieUser = ieUserOpt.get();
                                dto.setIeName(ieUser.getFullName() != null ? ieUser.getFullName() : ieUser.getUsername());
                                dto.setIeMobile(ieUser.getMobileNumber());
                            }
                            break; // found the most recently assigned IE
                        }
                    }
                }
            }
        } catch (Exception e) {
            logger.error("Error fetching IE details for requestId: {}", requestId, e);
        }

        // Raw PO number stored on the IC (e.g. "26255265205057" or "60265359103833/001")
        String rawPoNo = ic.getPoNo();
        String rawPoSerialNo = ic.getPoSerialNo();
        String barePoNo = extractBarePoNo(rawPoNo);
        String poSerialNo = extractCleanSrNo(rawPoSerialNo, rawPoNo);
        logger.info("Resolved poNo: {} (bare: {}), poSerialNo: {} (raw: {})", rawPoNo, barePoNo, poSerialNo, rawPoSerialNo);

        // -------------------------------------------------------
        // 2. Fetch PO Header
        // -------------------------------------------------------
        if (barePoNo != null) {
            try {
                Optional<PoHeader> phOpt = poHeaderRepository.findFirstByPoNo(barePoNo);
                if (phOpt.isEmpty() && !barePoNo.equals(rawPoNo)) {
                    phOpt = poHeaderRepository.findFirstByPoNo(rawPoNo);
                }
                if (phOpt.isPresent()) {
                    PoHeader ph = phOpt.get();
                    dto.setRlyShortName(ph.getRlyShortName());
                    dto.setPoNo(ph.getPoNo());
                    dto.setPurchaserDetail(cleanTildes(ph.getPurchaserDetail()));
                    dto.setVendorName(cleanTildes(ph.getFirmDetails()));
                    dto.setCaseNo(ph.getCaseNo());

                    // Format PO date
                    if (ph.getPoDate() != null) {
                        dto.setPoDate(ph.getPoDate().format(DATE_FMT));
                    }

                    // Build composite "WR / 26255265205057 / 012"
                    String rlyPoSr = buildRlyPoSr(ph.getRlyShortName(), ph.getPoNo(), poSerialNo);
                    dto.setRlyPoSr(rlyPoSr);

                    // Calculate and set total PO Quantity and Value
                    if (ph.getItems() != null && !ph.getItems().isEmpty()) {
                        dto.setPoQuantity(exactPoTotal(ph.getItems()));

                        BigDecimal totalVal = ph.getItems().stream()
                                .map(item -> item.getValue() != null ? item.getValue() : BigDecimal.ZERO)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                        dto.setPoValue(totalVal.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
                    }
                } else {
                    logger.warn("No PoHeader found for poNo: {}", barePoNo);
                    dto.setPoNo(rawPoNo);
                    dto.setRlyPoSr(buildRlyPoSr(null, rawPoNo, poSerialNo));
                }
            } catch (Exception e) {
                logger.error("Error fetching PoHeader for poNo: {}", rawPoNo, e);
                dto.setPoNo(rawPoNo);
            }
        }

        // -------------------------------------------------------
        // 3. Fetch matching PO Item
        // -------------------------------------------------------
        if (barePoNo != null && poSerialNo != null) {
            try {
                Optional<PoItem> piOpt = poItemRepository.findFirstByPoHeader_PoNoAndItemSrNo(barePoNo, poSerialNo);
                if (piOpt.isEmpty() && poSerialNo.length() < 3) {
                    try {
                        String padded = String.format("%03d", Integer.parseInt(poSerialNo));
                        piOpt = poItemRepository.findFirstByPoHeader_PoNoAndItemSrNo(barePoNo, padded);
                    } catch (Exception ignore) {}
                }
                if (piOpt.isEmpty() && !barePoNo.equals(rawPoNo)) {
                    piOpt = poItemRepository.findFirstByPoHeader_PoNoAndItemSrNo(rawPoNo, poSerialNo);
                }
                logger.info("PoItem lookup for poNo={}, itemSrNo={} -> found={}", barePoNo, poSerialNo, piOpt.isPresent());
                if (piOpt.isPresent()) {
                    PoItem pi = piOpt.get();
                    dto.setItemSrNo(pi.getItemSrNo());
                    dto.setItemDesc(cleanTildes(pi.getItemDesc()));
                    dto.setPoQty(pi.getQty() != null ? java.math.BigDecimal.valueOf(pi.getQty()) : null);
                    dto.setUom(pi.getUom());
                    String consignee = (pi.getImmsConsigneeName() != null && !pi.getImmsConsigneeName().isBlank())
                            ? pi.getImmsConsigneeName().trim()
                            : pi.getConsigneeDetail();
                    dto.setConsigneeDetail(cleanTildes(consignee));
                    dto.setBillPayOffDesc(cleanTildes(pi.getBillPayOffDesc()));

                    // Format delivery dates
                    if (pi.getDeliveryDate() != null) {
                        dto.setDeliveryDate(pi.getDeliveryDate().format(DATE_FMT));
                    }
                    if (pi.getExtendedDeliveryDate() != null) {
                        dto.setExtendedDeliveryDate(pi.getExtendedDeliveryDate().format(DATE_FMT));
                    }
                } else {
                    logger.warn("No PoItem found for poNo: {}, itemSrNo: {}", rawPoNo, poSerialNo);
                }
            } catch (Exception e) {
                logger.error("Error fetching PoItem for poNo: {}, itemSrNo: {}", rawPoNo, poSerialNo, e);
            }
        }

        // -------------------------------------------------------
        // 4. Calculate cumulative quantities passed (Raw Material & Final)
        // -------------------------------------------------------
        if (rawPoNo != null && poSerialNo != null) {
            try {
                // Fetch only required columns (icNumber, poSerialNo) to avoid N+1 query loading
                // child entities
                List<Object[]> results = inspectionCallRepository.findIcNumbersAndSerialNumbersByPoNo(rawPoNo);
                final String targetSerialNo = poSerialNo;
                List<String> callNos = results.stream()
                        .filter(row -> {
                            String cRawSerial = (String) row[1];
                            if (cRawSerial == null)
                                return false;
                            String[] parts = cRawSerial.split("/");
                            return parts[parts.length - 1].trim().equals(targetSerialNo);
                        })
                        .map(row -> (String) row[0])
                        .filter(Objects::nonNull)
                        .collect(Collectors.toList());

                // Calculate Raw Material Qty Passed (sum from RmHeatFinalResult)
                BigDecimal totalRmAccepted = BigDecimal.ZERO;
                if (!callNos.isEmpty()) {
                    List<RmHeatFinalResult> heatResults = rmHeatFinalResultRepository.findByInspectionCallNoIn(callNos);
                    for (RmHeatFinalResult hr : heatResults) {
                        if (hr.getWeightAcceptedMt() != null) {
                            totalRmAccepted = totalRmAccepted.add(hr.getWeightAcceptedMt());
                        }
                    }
                }
                dto.setRawMaterialQtyPassed(
                        totalRmAccepted.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() + " MT");

                // Calculate Final Accepted Qty (sum of qtyNowPassed from
                // FinalCumulativeResults)
                int totalFinalPassed = 0;
                if (!callNos.isEmpty()) {
                    List<Object[]> finalQtyList = finalCumulativeResultsRepository.findFinalInspectionQty(callNos);
                    if (finalQtyList != null && !finalQtyList.isEmpty() && finalQtyList.get(0) != null) {
                        Object[] row = finalQtyList.get(0);
                        if (row[0] != null) {
                            totalFinalPassed = ((Number) row[0]).intValue();
                        }
                    }
                }
                String uom = dto.getUom() != null ? dto.getUom() : "Nos.";
                dto.setFinalAcceptedQty(totalFinalPassed + " " + uom);

            } catch (Exception e) {
                logger.error("Error calculating cumulative passed quantities for PO: {}, Serial: {}", rawPoNo,
                        poSerialNo, e);
                dto.setRawMaterialQtyPassed("-");
                dto.setFinalAcceptedQty("-");
            }
        } else {
            dto.setRawMaterialQtyPassed("-");
            dto.setFinalAcceptedQty("-");
        }

        // -------------------------------------------------------
        // 5. Type-specific enrichment
        // -------------------------------------------------------
        String callType = ic.getTypeOfCall();
        if (callType == null)
            callType = "";

        if (callType.toLowerCase().contains("raw")) {
            enrichFromRm(ic, dto);
        } else if (callType.toLowerCase().contains("process")) {
            enrichFromProcess(ic, dto);
        } else if (callType.toLowerCase().contains("final")) {
            enrichFromFinal(ic, dto);
        }

        logger.info("Call letter details built successfully for requestId: {}", requestId);
        return dto;
    }

    // -------------------------------------------------------
    // Raw Material enrichment
    // -------------------------------------------------------
    private void enrichFromRm(InspectionCall ic, CallLetterDetailsDto dto) {
        RmInspectionDetails rm = ic.getRmInspectionDetails();
        if (rm == null)
            return;

        // Item description from RM details takes priority if PO item not available
        if (dto.getItemDesc() == null && rm.getItemDescription() != null) {
            dto.setItemDesc(rm.getItemDescription());
        }

        // Call quantity
        if (rm.getOfferedQtyErc() != null && rm.getOfferedQtyErc() > 0) {
            dto.setCallQty(rm.getOfferedQtyErc().toString());
            dto.setCallUnit(rm.getUnitOfMeasurement() != null ? rm.getUnitOfMeasurement() : "Nos.");
        } else {
            java.math.BigDecimal sumOfHeats = java.math.BigDecimal.ZERO;
            if (rm.getHeatQuantities() != null && !rm.getHeatQuantities().isEmpty()) {
                sumOfHeats = rm.getHeatQuantities().stream()
                        .map(hq -> hq.getOfferedQty() != null ? hq.getOfferedQty() : java.math.BigDecimal.ZERO)
                        .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
            }

            if (sumOfHeats.compareTo(java.math.BigDecimal.ZERO) > 0) {
                dto.setCallQty(sumOfHeats.toPlainString());
                dto.setCallUnit("MT");
            } else if (rm.getTotalOfferedQtyMt() != null) {
                dto.setCallQty(rm.getTotalOfferedQtyMt().toPlainString());
                dto.setCallUnit("MT");
            }
        }

        // Manufacturer
        if (rm.getManufacturer() != null) {
            dto.setManufacturerName(rm.getManufacturer());
        } else {
            dto.setManufacturerName(ic.getCompanyName());
        }

        // Place of inspection fallback
        if (dto.getPlaceOfInspection() == null || dto.getPlaceOfInspection().isBlank()) {
            dto.setPlaceOfInspection(rm.getSupplierAddress());
        }

        // Fetch and map heat details
        if (rm.getId() != null) {
            try {
                List<RmHeatQuantity> hqList = rmHeatQuantityRepository.findByRmDetailId(Math.toIntExact(rm.getId()));
                if (hqList != null && !hqList.isEmpty()) {
                    List<CallLetterDetailsDto.HeatDetail> heatDetailsList = new java.util.ArrayList<>();
                    for (RmHeatQuantity hq : hqList) {
                        CallLetterDetailsDto.HeatDetail hd = new CallLetterDetailsDto.HeatDetail();
                        hd.setHeatNo(hq.getHeatNumber());
                        hd.setTcNo(hq.getTcNumber());
                        hd.setQtyOffered(hq.getOfferedQty() != null ? hq.getOfferedQty().toPlainString() : "-");
                        heatDetailsList.add(hd);
                    }
                    dto.setHeatDetails(heatDetailsList);
                }
            } catch (Exception e) {
                logger.error("Error fetching heat details for RM details ID: {}", rm.getId(), e);
            }
        }
    }

    // -------------------------------------------------------
    // Process enrichment
    // -------------------------------------------------------
    private void enrichFromProcess(InspectionCall ic, CallLetterDetailsDto dto) {
        List<ProcessInspectionDetails> processList = ic.getProcessInspectionDetails();
        if (processList == null || processList.isEmpty()) {
            dto.setManufacturerName(ic.getCompanyName());
            return;
        }

        // Aggregate offered qty across all lots
        int totalOffered = processList.stream()
                .mapToInt(p -> p.getOfferedQty() != null ? p.getOfferedQty() : 0)
                .sum();
        if (totalOffered > 0) {
            dto.setCallQty(String.valueOf(totalOffered));
            dto.setCallUnit("Nos.");
        }

        // Manufacturer from first process detail
        ProcessInspectionDetails first = processList.get(0);
        String mfr = first.getManufacturer() != null ? first.getManufacturer() : first.getCompanyName();
        dto.setManufacturerName(mfr != null ? mfr : ic.getCompanyName());

        // Place of inspection fallback
        if (dto.getPlaceOfInspection() == null || dto.getPlaceOfInspection().isBlank()) {
            String addr = first.getUnitAddress();
            dto.setPlaceOfInspection(addr);
        }
    }

    // -------------------------------------------------------
    // Final enrichment
    // -------------------------------------------------------
    private void enrichFromFinal(InspectionCall ic, CallLetterDetailsDto dto) {
        FinalInspectionDetails fin = ic.getFinalInspectionDetails();
        if (fin == null) {
            dto.setManufacturerName(ic.getCompanyName());
            return;
        }

        if (fin.getTotalOfferedQty() != null && fin.getTotalOfferedQty() > 0) {
            dto.setCallQty(fin.getTotalOfferedQty().toString());
            dto.setCallUnit("Nos.");
        }

        // Manufacturer
        String mfr = fin.getCompanyName();
        dto.setManufacturerName(mfr != null ? mfr : ic.getCompanyName());

        // Place of inspection fallback
        if (dto.getPlaceOfInspection() == null || dto.getPlaceOfInspection().isBlank()) {
            dto.setPlaceOfInspection(fin.getUnitAddress());
        }
    }

    // -------------------------------------------------------
    // Helpers: PO number sanitization & tilde cleaning
    // -------------------------------------------------------
    private String extractBarePoNo(String poNo) {
        if (poNo == null || poNo.isBlank()) return null;
        String trimmed = poNo.trim();
        if (trimmed.contains("/")) {
            String[] parts = trimmed.split("/");
            for (String part : parts) {
                String clean = part.trim();
                if (clean.matches("\\d{10,20}")) {
                    return clean;
                }
            }
            return parts[0].trim();
        }
        return trimmed;
    }

    private String extractCleanSrNo(String srNo, String rawPoNo) {
        if (srNo != null && !srNo.isBlank()) {
            String s = srNo.trim();
            if (s.contains("/")) {
                String[] p = s.split("/");
                return p[p.length - 1].trim();
            }
            return s;
        }
        if (rawPoNo != null && rawPoNo.contains("/")) {
            String[] p = rawPoNo.split("/");
            if (p.length >= 3) {
                return p[2].trim();
            } else if (p.length == 2 && p[1].trim().length() <= 4) {
                return p[1].trim();
            }
        }
        return null;
    }

    private String cleanTildes(String s) {
        if (s == null) return null;
        return s.replace("~", ", ").replaceAll(",\\s*,", ",").replaceAll("\\s+", " ").trim();
    }

    private String buildRlyPoSr(String rly, String poNo, String srNo) {
        String barePo = extractBarePoNo(poNo);
        String cleanSr = extractCleanSrNo(srNo, poNo);
        String cleanRly = (rly != null && !rly.isBlank() && !"-".equals(rly.trim())) ? rly.trim() : null;

        StringBuilder sb = new StringBuilder();
        if (cleanRly != null) {
            sb.append(cleanRly).append(" / ");
        }
        sb.append(barePo != null ? barePo : (poNo != null ? poNo : "-"));
        if (cleanSr != null) {
            sb.append(" / ").append(cleanSr);
        }
        return sb.toString();
    }

    private String normalizeForComparison(String text) {
        if (text == null) return "";
        return text.toLowerCase()
                .replaceAll("unit[-\\s]*viii\\b", "unit-8")
                .replaceAll("unit[-\\s]*vii\\b", "unit-7")
                .replaceAll("unit[-\\s]*vi\\b", "unit-6")
                .replaceAll("unit[-\\s]*iv\\b", "unit-4")
                .replaceAll("unit[-\\s]*v\\b", "unit-5")
                .replaceAll("unit[-\\s]*iii\\b", "unit-3")
                .replaceAll("unit[-\\s]*ii\\b", "unit-2")
                .replaceAll("unit[-\\s]*i\\b", "unit-1")
                .replaceAll("[\\s-]", "");
    }

    /**
     * Total PO quantity from the exact (decimal) item quantities, so 20096.06 Mtr is not cut to 20090.
     * Rows without an exact quantity use the whole-number qty column.
     */
    private static BigDecimal exactPoTotal(java.util.List<PoItem> items) {
        BigDecimal total = BigDecimal.ZERO;
        for (PoItem item : items) {
            if (item.getQtyExact() != null) total = total.add(item.getQtyExact());
            else if (item.getQty() != null) total = total.add(BigDecimal.valueOf(item.getQty()));
        }
        total = total.stripTrailingZeros();
        return total.scale() < 0 ? total.setScale(0) : total;
    }

    private String normalizeSrNo(String srNo) {
        if (srNo == null) return "";
        return srNo.trim().replaceFirst("^0+(?!$)", "");
    }

    private CallLetterDetailsDto enrichFromSleeperCall(com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall sleeperCall, CallLetterDetailsDto dto) {
        dto.setRequestId(sleeperCall.getCallNo());
        dto.setTypeOfCall("Final Inspection");

        String sleeperType = sleeperCall.getSleeperType() != null ? sleeperCall.getSleeperType().toUpperCase() : "";
        boolean isTurnout = sleeperType.contains("SET") || sleeperType.contains("PNC") || sleeperType.contains("TURNOUT")
                || sleeperType.contains("4218") || sleeperType.contains("4865") || sleeperType.contains("9790")
                || sleeperType.contains("4732") || sleeperType.contains("DERAIL");

        java.math.BigDecimal offeredDec = sleeperCall.getTotalOffered();
        boolean hasFraction = offeredDec != null && offeredDec.stripTrailingZeros().scale() > 0;
        if (hasFraction) {
            // Manually declared decimal quantity in metres (Mtr UOM)
            dto.setCallQty(offeredDec.stripTrailingZeros().toPlainString());
            dto.setCallUnit("Mtr");
        } else if (isTurnout) {
            int sets = offeredInt(sleeperCall) > 0 ? offeredInt(sleeperCall) : 1;
            dto.setCallQty(String.valueOf(sets));
            dto.setCallUnit("Set");
        } else {
            int batchTotalOffered = 0;
            if (sleeperCall.getBatchesSelected() != null) {
                for (com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCallBatch b : sleeperCall.getBatchesSelected()) {
                    int g = b.getGoodSleepers() != null ? b.getGoodSleepers().size() : 0;
                    int bad = b.getBadSleepers() != null ? b.getBadSleepers().size() : 0;
                    batchTotalOffered += (g + bad);
                }
            }

            int callQtyVal = batchTotalOffered > 0
                    ? batchTotalOffered
                    : offeredInt(sleeperCall);

            dto.setCallQty(String.valueOf(callQtyVal));
            dto.setCallUnit("Nos.");
        }

        // Calculate offered installment number as integer based on PO Number + Sr Number
        int installmentNo = 1;
        if (sleeperCall.getPoNo() != null && !sleeperCall.getPoNo().isBlank()) {
            try {
                String targetSrNo = sleeperCall.getSrNo() != null ? sleeperCall.getSrNo().trim() : "";
                List<com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall> poCalls =
                        sleeperInspectionCallRepository.findByPoNoOrderByIdAsc(sleeperCall.getPoNo());
                if (poCalls != null && !poCalls.isEmpty()) {
                    int counter = 0;
                    for (com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall c : poCalls) {
                        String cSrNo = c.getSrNo() != null ? c.getSrNo().trim() : "";
                        boolean isSameSrNo = targetSrNo.isEmpty() || cSrNo.isEmpty()
                                || cSrNo.equalsIgnoreCase(targetSrNo)
                                || normalizeSrNo(cSrNo).equalsIgnoreCase(normalizeSrNo(targetSrNo));

                        if (isSameSrNo) {
                            counter++;
                            if ((c.getId() != null && c.getId().equals(sleeperCall.getId()))
                                    || (c.getCallNo() != null && c.getCallNo().equalsIgnoreCase(sleeperCall.getCallNo()))) {
                                installmentNo = counter;
                                break;
                            }
                        }
                    }
                }
            } catch (Exception e) {
                logger.error("Error calculating offered installment number for sleeper call: {}", sleeperCall.getCallNo(), e);
            }
        }
        dto.setOfferedInstallmentNo(String.valueOf(installmentNo));

        if (sleeperCall.getDesiredInspectionDate() != null) {
            dto.setDesiredInspectionDate(sleeperCall.getDesiredInspectionDate().format(DATE_FMT));
        } else if (sleeperCall.getCreatedAt() != null) {
            dto.setDesiredInspectionDate(sleeperCall.getCreatedAt().format(DATE_FMT));
        }

        // Contact & Vendor info from creator / VendorMaster / VendorPlant
        String vendorCode = null;
        if (sleeperCall.getCreatedBy() != null) {
            try {
                Optional<UserMaster> userOpt = userMasterRepository.findById(sleeperCall.getCreatedBy().intValue());
                if (userOpt.isPresent()) {
                    UserMaster u = userOpt.get();
                    dto.setContactPersonName(u.getFullName() != null ? u.getFullName() : u.getUsername());
                    dto.setContactMobile(u.getMobileNumber());
                    dto.setContactEmail(u.getEmail());
                    vendorCode = u.getUsername();
                }

                // Lookup VendorMaster by ID or VendorCode (initial fallback)
                Optional<com.sarthi.entity.VendorMaster> vmOpt = vendorMasterRepository.findById(sleeperCall.getCreatedBy());
                if (vmOpt.isEmpty() && vendorCode != null && !vendorCode.isBlank()) {
                    vmOpt = vendorMasterRepository.findByVendorCode(vendorCode.trim());
                    if (vmOpt.isEmpty() && vendorCode.contains(":")) {
                        vmOpt = vendorMasterRepository.findByVendorCode(vendorCode.replace(":", "").trim());
                    }
                    if (vmOpt.isEmpty() && !vendorCode.startsWith(":")) {
                        vmOpt = vendorMasterRepository.findByVendorCode(":" + vendorCode.trim());
                    }
                }

                if (vmOpt.isPresent()) {
                    com.sarthi.entity.VendorMaster vm = vmOpt.get();
                    if (vm.getVendorName() != null && !vm.getVendorName().isBlank()) {
                        dto.setVendorName(vm.getVendorName().trim());
                        dto.setManufacturerName(vm.getVendorName().trim());
                        if (dto.getContactPersonName() == null || dto.getContactPersonName().isBlank()
                                || dto.getContactPersonName().startsWith(":") || dto.getContactPersonName().equalsIgnoreCase(vendorCode)) {
                            dto.setContactPersonName(vm.getVendorName().trim());
                        }
                    }
                }
            } catch (Exception e) {
                logger.error("Error looking up vendor/user for sleeper call createdBy: {}", sleeperCall.getCreatedBy(), e);
            }
        }

        // Look up VendorPlant: vendor_plant.plant_name takes precedence for Vendor Name, Manufacturer Name, and Place of Inspection
        com.sarthi.Sleeper.entity.VendorPlant resolvedVp = null;
        if (sleeperCall.getPlantId() != null && !sleeperCall.getPlantId().isBlank()) {
            String pId = sleeperCall.getPlantId().trim();
            try {
                List<com.sarthi.Sleeper.entity.VendorPlant> vpList = vendorPlantRepository.findMatchingPlants(pId);
                if (vpList == null || vpList.isEmpty()) {
                    String cleanPlant = pId.replace(":", "");
                    vpList = vendorPlantRepository.findMatchingPlants(cleanPlant);
                }
                if ((vpList == null || vpList.isEmpty()) && pId.contains("/")) {
                    String[] parts = pId.split("/");
                    for (int i = parts.length - 1; i >= 0; i--) {
                        String part = parts[i].trim();
                        if (!part.isEmpty()) {
                            vpList = vendorPlantRepository.findMatchingPlants(part);
                            if (vpList != null && !vpList.isEmpty()) break;
                        }
                    }
                }
                if (vpList != null && !vpList.isEmpty()) {
                    resolvedVp = vpList.get(0);
                } else {
                    Optional<com.sarthi.Sleeper.entity.VendorPlant> vpOpt = vendorPlantRepository.findByPlantId(pId);
                    if (vpOpt.isEmpty() && pId.contains("/")) {
                        for (String part : pId.split("/")) {
                            vpOpt = vendorPlantRepository.findByPlantId(part.trim());
                            if (vpOpt.isPresent()) break;
                        }
                    }
                    if (vpOpt.isPresent()) {
                        resolvedVp = vpOpt.get();
                    }
                }
            } catch (Exception e) {
                logger.error("Error looking up vendor_plant for plantId: {}", pId, e);
            }
        }

        if (resolvedVp == null && sleeperCall.getCreatedBy() != null) {
            try {
                List<com.sarthi.Sleeper.entity.VendorPlant> vpByVendor = vendorPlantRepository.findByVendorId(sleeperCall.getCreatedBy());
                if (vpByVendor != null && !vpByVendor.isEmpty()) {
                    resolvedVp = vpByVendor.get(0);
                }
            } catch (Exception ignore) {}
        }

        if (resolvedVp != null) {
            String plantOrCompanyName = (resolvedVp.getPlantName() != null && !resolvedVp.getPlantName().isBlank())
                    ? resolvedVp.getPlantName().trim()
                    : (resolvedVp.getCompanyName() != null ? resolvedVp.getCompanyName().trim() : null);

            if (plantOrCompanyName != null) {
                dto.setPlaceOfInspection(plantOrCompanyName);
                dto.setVendorName(plantOrCompanyName);
                dto.setManufacturerName(plantOrCompanyName);
                dto.setContactPersonName(plantOrCompanyName);
            }

            if (resolvedVp.getContactPerson() != null && !resolvedVp.getContactPerson().isBlank()
                    && !resolvedVp.getContactPerson().startsWith(":") && !resolvedVp.getContactPerson().equalsIgnoreCase(vendorCode)) {
                dto.setContactPersonName(resolvedVp.getContactPerson().trim());
            }

            if (resolvedVp.getContactPersonNumber() != null && !resolvedVp.getContactPersonNumber().isBlank()) {
                dto.setContactMobile(resolvedVp.getContactPersonNumber().trim());
            }
        } else if (dto.getPlaceOfInspection() == null || dto.getPlaceOfInspection().isBlank()) {
            if (sleeperCall.getPlantId() != null) {
                String pId = sleeperCall.getPlantId().trim();
                if (pId.contains("/")) {
                    String[] parts = pId.split("/");
                    dto.setPlaceOfInspection(parts[parts.length - 1].trim());
                } else {
                    dto.setPlaceOfInspection(pId.replace(":", "").trim());
                }
            }
        }

        // RIO info from workflow or VendorPlant
        try {
            com.sarthi.entity.WorkflowTransition wt = workflowTransitionRepository
                    .findFirstByRequestIdAndRioIsNotNullOrderByWorkflowTransitionIdDesc(sleeperCall.getCallNo());
            if (wt != null && wt.getRio() != null && !wt.getRio().isBlank()) {
                dto.setRio(wt.getRio());
            } else if (sleeperCall.getPlantId() != null && !sleeperCall.getPlantId().isBlank()) {
                String pId = sleeperCall.getPlantId().trim();
                List<com.sarthi.Sleeper.entity.VendorPlant> vpList = vendorPlantRepository.findMatchingPlants(pId);
                if (vpList == null || vpList.isEmpty()) {
                    String cleanPlant = pId.replace(":", "");
                    vpList = vendorPlantRepository.findMatchingPlants(cleanPlant);
                }
                if ((vpList == null || vpList.isEmpty()) && pId.contains("/")) {
                    for (String part : pId.split("/")) {
                        if (!part.trim().isEmpty()) {
                            vpList = vendorPlantRepository.findMatchingPlants(part.trim());
                            if (vpList != null && !vpList.isEmpty()) break;
                        }
                    }
                }
                if (vpList != null && !vpList.isEmpty()) {
                    for (com.sarthi.Sleeper.entity.VendorPlant vp : vpList) {
                        if (vp.getRio() != null && !vp.getRio().trim().isEmpty()) {
                            dto.setRio(vp.getRio().trim());
                            break;
                        }
                    }
                }
                if (dto.getRio() == null || dto.getRio().isBlank()) {
                    Optional<com.sarthi.Sleeper.entity.VendorPlant> vpOpt = vendorPlantRepository.findByPlantId(pId);
                    if (vpOpt.isEmpty() && pId.contains("/")) {
                        for (String part : pId.split("/")) {
                            vpOpt = vendorPlantRepository.findByPlantId(part.trim());
                            if (vpOpt.isPresent()) break;
                        }
                    }
                    if (vpOpt.isPresent() && vpOpt.get().getRio() != null && !vpOpt.get().getRio().trim().isEmpty()) {
                        dto.setRio(vpOpt.get().getRio().trim());
                    }
                }
            }

            // Fallback by createdBy (vendorId) if still not found
            if ((dto.getRio() == null || dto.getRio().isBlank()) && sleeperCall.getCreatedBy() != null) {
                List<com.sarthi.Sleeper.entity.VendorPlant> vpByVendor = vendorPlantRepository.findByVendorId(sleeperCall.getCreatedBy());
                if (vpByVendor != null && !vpByVendor.isEmpty()) {
                    for (com.sarthi.Sleeper.entity.VendorPlant vp : vpByVendor) {
                        if (vp.getRio() != null && !vp.getRio().trim().isEmpty()) {
                            dto.setRio(vp.getRio().trim());
                            break;
                        }
                    }
                }
            }
        } catch (Exception e) {
            logger.error("Error fetching RIO for sleeper call: {}", sleeperCall.getCallNo(), e);
        }

        // IE Details from workflow (only populated if an IE is actually assigned)
        try {
            Integer assignedIeId = null;

            // 1. Check sleeper_workflow_transaction
            List<com.sarthi.Sleeper.entity.SleeperWorkflowTransaction> sleeperTxs = sleeperWorkflowRepository
                    .findByRequestIdOrderByCreatedDateAsc(sleeperCall.getCallNo());
            if (sleeperTxs != null && !sleeperTxs.isEmpty()) {
                for (int i = sleeperTxs.size() - 1; i >= 0; i--) {
                    if (sleeperTxs.get(i).getAssignedToUser() != null) {
                        assignedIeId = sleeperTxs.get(i).getAssignedToUser().intValue();
                        break;
                    }
                }
            }

            // 2. Check general WORKFLOW_TRANSITION if not found
            if (assignedIeId == null) {
                List<com.sarthi.entity.WorkflowTransition> transitions = workflowTransitionRepository
                        .findByRequestIdOrderByWorkflowTransitionIdDesc(sleeperCall.getCallNo());
                if (transitions != null) {
                    for (com.sarthi.entity.WorkflowTransition transition : transitions) {
                        Integer ieUserId = transition.getAssignedToUser() != null ? transition.getAssignedToUser() : transition.getProcessIeUserId();
                        if (ieUserId != null) {
                            assignedIeId = ieUserId;
                            break;
                        }
                    }
                }
            }

            // 3. Populate IE info only if assigned
            if (assignedIeId != null) {
                Optional<UserMaster> ieUserOpt = userMasterRepository.findById(assignedIeId);
                if (ieUserOpt.isPresent()) {
                    UserMaster ieUser = ieUserOpt.get();
                    dto.setIeName(ieUser.getFullName() != null ? ieUser.getFullName() : ieUser.getUsername());
                    dto.setIeMobile(ieUser.getMobileNumber());
                }
            }
        } catch (Exception e) {
            logger.error("Error fetching IE details for sleeper call: {}", sleeperCall.getCallNo(), e);
        }

        // PO Header & Item lookup
        String rawPoNo = sleeperCall.getPoNo();
        String rawSrNo = sleeperCall.getSrNo();
        String barePoNo = extractBarePoNo(rawPoNo);
        String cleanSrNo = extractCleanSrNo(rawSrNo, rawPoNo);

        if (barePoNo != null) {
            try {
                Optional<PoHeader> phOpt = poHeaderRepository.findFirstByPoNo(barePoNo);
                if (phOpt.isEmpty() && !barePoNo.equals(rawPoNo)) {
                    phOpt = poHeaderRepository.findFirstByPoNo(rawPoNo);
                }
                if (phOpt.isPresent()) {
                    PoHeader ph = phOpt.get();
                    dto.setRlyShortName(ph.getRlyShortName());
                    dto.setPoNo(ph.getPoNo());
                    dto.setPurchaserDetail(com.sarthi.util.PurchaserFormatter.format(ph.getPurchaserDetail()));
                    String resolvedCaseNo = resolveSleeperCaseNo(ph.getCaseNo(), dto.getRio());
                    dto.setCaseNo(resolvedCaseNo);
                    if (ph.getPoDate() != null) {
                        dto.setPoDate(ph.getPoDate().format(DATE_FMT));
                    }
                    dto.setRlyPoSr(buildRlyPoSr(ph.getRlyShortName(), ph.getPoNo(), cleanSrNo));

                    if (ph.getItems() != null && !ph.getItems().isEmpty()) {
                        dto.setPoQuantity(exactPoTotal(ph.getItems()));

                        BigDecimal totalVal = ph.getItems().stream()
                                .map(item -> item.getValue() != null ? item.getValue() : BigDecimal.ZERO)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                        dto.setPoValue(totalVal.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
                    }
                } else {
                    dto.setPoNo(rawPoNo);
                    dto.setRlyPoSr(buildRlyPoSr(null, rawPoNo, cleanSrNo));
                }
            } catch (Exception e) {
                logger.error("Error fetching PoHeader for sleeper call: {}", rawPoNo, e);
                dto.setPoNo(rawPoNo);
            }
        }

        if (barePoNo != null && cleanSrNo != null) {
            try {
                Optional<PoItem> piOpt = poItemRepository.findFirstByPoHeader_PoNoAndItemSrNo(barePoNo, cleanSrNo);
                if (piOpt.isEmpty() && cleanSrNo.length() < 3) {
                    try {
                        String padded = String.format("%03d", Integer.parseInt(cleanSrNo));
                        piOpt = poItemRepository.findFirstByPoHeader_PoNoAndItemSrNo(barePoNo, padded);
                    } catch (Exception ignore) {}
                }
                if (piOpt.isEmpty() && !barePoNo.equals(rawPoNo)) {
                    piOpt = poItemRepository.findFirstByPoHeader_PoNoAndItemSrNo(rawPoNo, cleanSrNo);
                }
                if (piOpt.isPresent()) {
                    PoItem pi = piOpt.get();
                    dto.setItemSrNo(pi.getItemSrNo());
                    dto.setItemDesc(cleanTildes(pi.getItemDesc()));
                    // Exact PO item qty (decimal column), so fractional quantities such as 4238.25 are not rounded
                    String exactPoQty = com.sarthi.Sleeper.util.SleeperQtyUtil.plain(pi.getQtyExact());
                    dto.setPoQty(exactPoQty != null ? new java.math.BigDecimal(exactPoQty) : null);
                    if (pi.getUom() != null && !pi.getUom().isBlank()) {
                        String itemUom = pi.getUom().trim();
                        dto.setUom(itemUom);
                        if (sleeperQtyUomProperties.isMeasuredUom(itemUom)) {
                            // Measured UOM (listed in SleeperQtyUomProperties.measuredUoms): the call qty is the declared offered qty
                            dto.setCallUnit(itemUom);
                            String offeredQty = com.sarthi.Sleeper.util.SleeperQtyUtil.plain(sleeperCall.getTotalOffered());
                            if (offeredQty != null) {
                                dto.setCallQty(offeredQty);
                            }
                        } else if (itemUom.toUpperCase().contains("SET")) {
                            dto.setCallUnit("Set");
                            int setQty = offeredInt(sleeperCall) > 0 && offeredInt(sleeperCall) <= 50
                                    ? offeredInt(sleeperCall)
                                    : 1;
                            dto.setCallQty(String.valueOf(setQty));
                        } else {
                            dto.setCallUnit(itemUom);
                        }
                    } else if (dto.getUom() == null) {
                        dto.setUom("Nos.");
                    }
                    String consignee = (pi.getImmsConsigneeName() != null && !pi.getImmsConsigneeName().isBlank())
                            ? pi.getImmsConsigneeName().trim()
                            : pi.getConsigneeDetail();
                    dto.setConsigneeDetail(cleanTildes(consignee));
                    dto.setBillPayOffDesc(cleanTildes(pi.getBillPayOffDesc()));
                    if (pi.getDeliveryDate() != null) {
                        dto.setDeliveryDate(pi.getDeliveryDate().format(DATE_FMT));
                    }
                    if (pi.getExtendedDeliveryDate() != null) {
                        dto.setExtendedDeliveryDate(pi.getExtendedDeliveryDate().format(DATE_FMT));
                    }
                }
            } catch (Exception e) {
                logger.error("Error fetching PoItem for sleeper call: poNo={}, srNo={}", rawPoNo, rawSrNo, e);
            }
        }

        // Batches to heatDetails and batchesSelected
        try {
            if (sleeperCall.getBatchesSelected() != null && !sleeperCall.getBatchesSelected().isEmpty()) {
                List<CallLetterDetailsDto.HeatDetail> heatDetailsList = new java.util.ArrayList<>();
                List<CallLetterDetailsDto.SleeperBatchDetail> batchesList = new java.util.ArrayList<>();

                java.util.Map<Long, Long> batchCountCache = new java.util.HashMap<>();
                java.util.Map<String, ProductionDeclaration> pdBatchCache = new java.util.HashMap<>();

                // Preload all batch names
                java.util.Set<String> allBatchNames = new java.util.HashSet<>();
                for (com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCallBatch batch : sleeperCall.getBatchesSelected()) {
                    if (batch != null && batch.getBatchNo() != null) {
                        String raw = batch.getBatchNo().trim();
                        String clean = raw.replaceAll("(?i)^batch\\s*[-_:]*\\s*", "").trim();
                        allBatchNames.add(raw);
                        allBatchNames.add(clean);
                        allBatchNames.add("Batch " + clean);
                    }
                }

                // 1. Preload all ET sleepers in 1 bulk query
                java.util.Map<String, List<com.sarthi.Sleeper.entity.EtSleeperDetails>> etSleepersByBatch = new java.util.HashMap<>();
                if (!allBatchNames.isEmpty() && etSleeperDetailsRepository != null) {
                    try {
                        List<com.sarthi.Sleeper.entity.EtSleeperDetails> etList = etSleeperDetailsRepository.findByEt_BatchNumberIn(allBatchNames);
                        if (etList != null) {
                            for (com.sarthi.Sleeper.entity.EtSleeperDetails et : etList) {
                                if (et != null && et.getEt() != null && et.getEt().getBatchNumber() != null && et.getSleeperNo() != null) {
                                    if (!isPlantMatch(sleeperCall.getPlantId(), et.getEt().getPlantId(), et.getEt().getVendorCode())) {
                                        continue;
                                    }
                                    String bNo = et.getEt().getBatchNumber().trim();
                                    etSleepersByBatch.computeIfAbsent(bNo, k -> new java.util.ArrayList<>()).add(et);
                                    String cleanBNo = bNo.replaceAll("(?i)^batch\\s*[-_:]*\\s*", "").trim();
                                    etSleepersByBatch.computeIfAbsent(cleanBNo, k -> new java.util.ArrayList<>()).add(et);
                                }
                            }
                        }
                    } catch (Exception ignore) {}
                }

                // 2. Preload ProductionDeclaration records using indexed batch IN query, prioritizing call's PO and Plant
                if (!allBatchNames.isEmpty() && productionDeclarationRepository != null) {
                    try {
                        List<ProductionDeclaration> pds = null;
                        if (sleeperCall.getPoNo() != null && !sleeperCall.getPoNo().isBlank()) {
                            pds = productionDeclarationRepository.findAllByBatchNumbersAndPoNo(allBatchNames, sleeperCall.getPoNo().trim());
                        }
                        if ((pds == null || pds.isEmpty()) && sleeperCall.getPlantId() != null && !sleeperCall.getPlantId().isBlank()) {
                            pds = productionDeclarationRepository.findAllByBatchNumbersAndPlantId(allBatchNames, sleeperCall.getPlantId().trim());
                        }
                        if (pds == null || pds.isEmpty()) {
                            pds = productionDeclarationRepository.findAllByBatchNumbers(allBatchNames);
                        }
                        if (pds != null) {
                            for (ProductionDeclaration item : pds) {
                                if (item != null && item.getBatchNumber() != null) {
                                    String b = item.getBatchNumber().trim();
                                    pdBatchCache.putIfAbsent(b, item);
                                    String cb = b.replaceAll("(?i)^batch\\s*[-_:]*\\s*", "").trim();
                                    pdBatchCache.putIfAbsent(cb, item);
                                    pdBatchCache.putIfAbsent("Batch " + cb, item);
                                }
                            }
                        }
                    } catch (Exception ignore) {}
                }

                // 3. Preload all batch sleeper counts in 1 single bulk query
                java.util.Set<Long> allPdIds = new java.util.HashSet<>();
                for (var pdItem : pdBatchCache.values()) {
                    if (pdItem != null && pdItem.getId() != null) {
                        allPdIds.add(pdItem.getId());
                    }
                }
                if (!allPdIds.isEmpty() && productionSleeperRepository != null) {
                    try {
                        List<Object[]> counts = productionSleeperRepository.countSleepersByBatchIds(new java.util.ArrayList<>(allPdIds));
                        if (counts != null) {
                            for (Object[] row : counts) {
                                if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                                    Long batchId = ((Number) row[0]).longValue();
                                    Long cnt = ((Number) row[1]).longValue();
                                    batchCountCache.put(batchId, cnt);
                                }
                            }
                        }
                    } catch (Exception ignore) {}
                }

                // 4. Preload all rejected inspection test results directly by batch numbers
                java.util.Map<String, DefectDetail> defectByBatchAndSleeper = new java.util.HashMap<>();
                if (!allBatchNames.isEmpty() && inspectionTestResultRepository != null) {
                    try {
                        List<Object[]> rejRows = inspectionTestResultRepository.findRejectionDetailsByBatchNumbers(allBatchNames);
                        defectByBatchAndSleeper.putAll(indexRejectionRows(rejRows));
                    } catch (Exception ex) {
                        logger.warn("Error preloading rejection details by batch numbers: {}", ex.getMessage());
                    }
                }

                java.util.Map<Long, List<com.sarthi.Sleeper.entity.FinalInspection.InspectionTestResult>> resultsByBatchId = new java.util.HashMap<>();
                if (!allPdIds.isEmpty() && inspectionTestResultRepository != null) {
                    try {
                        List<com.sarthi.Sleeper.entity.FinalInspection.InspectionTestResult> allResults = inspectionTestResultRepository.findAllResultsByBatchIds(allPdIds);
                        if (allResults != null) {
                            for (com.sarthi.Sleeper.entity.FinalInspection.InspectionTestResult r : allResults) {
                                if (r != null && r.getTestHeader() != null && r.getTestHeader().getBatchId() != null) {
                                    resultsByBatchId.computeIfAbsent(r.getTestHeader().getBatchId(), k -> new java.util.ArrayList<>()).add(r);
                                }
                            }
                        }
                    } catch (Exception ignore) {}
                }

                // 5. Preload all Moment of Failure (MF / MFT) tested sleepers in 1 bulk query
                java.util.Map<String, List<String>> mfSleepersByBatch = new java.util.HashMap<>();
                if (!allBatchNames.isEmpty()) {
                    if (mfTestDetailsRepository != null) {
                        try {
                            List<com.sarthi.Sleeper.entity.MfTestDetails> mfTests = mfTestDetailsRepository.findByBatchNumbersIn(allBatchNames);
                            if (mfTests != null) {
                                for (com.sarthi.Sleeper.entity.MfTestDetails t : mfTests) {
                                    if (t != null && t.getBatchNo() != null && t.getSampleIdentification() != null && !t.getSampleIdentification().isBlank()) {
                                        if (!isPlantMatch(sleeperCall.getPlantId(), t.getPlantId(), t.getVendorCode())) {
                                            continue;
                                        }
                                        // Batch nos. repeat across drawings on the same day: skip samples of another drawing
                                        if (!isMfDrawingOfCall(sleeperCall.getSleeperType(),
                                                t.getModulusOfFailure() != null ? t.getModulusOfFailure().getSleeperType() : null)) {
                                            continue;
                                        }
                                        String bNo = t.getBatchNo().trim();
                                        String sNo = cleanMfSleeperNo(t.getSampleIdentification());
                                        if (!sNo.isBlank()) {
                                            mfSleepersByBatch.computeIfAbsent(bNo, k -> new java.util.ArrayList<>()).add(sNo);
                                            String cleanBNo = bNo.replaceAll("(?i)^batch\\s*[-_:]*\\s*", "").trim();
                                            mfSleepersByBatch.computeIfAbsent(cleanBNo, k -> new java.util.ArrayList<>()).add(sNo);
                                        }
                                    }
                                }
                            }
                        } catch (Exception ignore) {}
                    }
                    if (modulusOfFailureRepository != null) {
                        try {
                            List<com.sarthi.Sleeper.entity.ModulusOfFailure> mfs = modulusOfFailureRepository.findByBatchNumbersIn(allBatchNames);
                            if (mfs != null) {
                                for (com.sarthi.Sleeper.entity.ModulusOfFailure m : mfs) {
                                    if (m != null && m.getBatchNo() != null && m.getSampleIdentification() != null && !m.getSampleIdentification().isBlank()) {
                                        if (!isPlantMatch(sleeperCall.getPlantId(), m.getPlantId(), m.getVendorCode())) {
                                            continue;
                                        }
                                        // Batch nos. repeat across drawings on the same day: skip samples of another drawing
                                        if (!isMfDrawingOfCall(sleeperCall.getSleeperType(), m.getSleeperType())) {
                                            continue;
                                        }
                                        String bNo = m.getBatchNo().trim();
                                        String sNo = cleanMfSleeperNo(m.getSampleIdentification());
                                        if (!sNo.isBlank()) {
                                            mfSleepersByBatch.computeIfAbsent(bNo, k -> new java.util.ArrayList<>()).add(sNo);
                                            String cleanBNo = bNo.replaceAll("(?i)^batch\\s*[-_:]*\\s*", "").trim();
                                            mfSleepersByBatch.computeIfAbsent(cleanBNo, k -> new java.util.ArrayList<>()).add(sNo);
                                        }
                                    }
                                }
                            }
                        } catch (Exception ignore) {}
                    }
                }

                // Preload previously offered counts per batch from earlier calls of the same PO / plant
                java.util.Map<String, Integer> priorOfferedByBatch = new java.util.HashMap<>();
                if (sleeperCall.getId() != null && sleeperCall.getPoNo() != null) {
                    try {
                        List<com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall> poCalls =
                                sleeperInspectionCallRepository.findByPoNoOrderByIdAsc(sleeperCall.getPoNo());
                        if (poCalls != null) {
                            for (com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall pc : poCalls) {
                                if (pc == null || pc.getId() == null || pc.getId() >= sleeperCall.getId()) continue;
                                // Withdrawn / cancelled calls release their sleepers, so they were never really offered
                                String pcStatus = pc.getStatus() != null ? pc.getStatus().trim() : "";
                                if (pcStatus.equalsIgnoreCase(com.sarthi.constant.AppConstant.WITHDRAWN_TYPE)
                                        || pcStatus.toUpperCase().startsWith("CANCEL")) continue;
                                if (isPlantMatch(sleeperCall.getPlantId(), pc.getPlantId(), null)) {
                                    if (pc.getBatchesSelected() != null) {
                                        for (com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCallBatch pb : pc.getBatchesSelected()) {
                                            if (pb == null || pb.getBatchNo() == null) continue;
                                            String pbRaw = pb.getBatchNo().trim();
                                            String pbClean = pbRaw.replaceAll("(?i)^batch\\s*[-_:]*\\s*", "").trim();
                                            int offeredInPrior = 0;
                                            if (pb.getGoodSleepers() != null) offeredInPrior += pb.getGoodSleepers().size();
                                            if (pb.getBadSleepers() != null) offeredInPrior += pb.getBadSleepers().size();
                                            // Batch numbers repeat across casting dates, so a prior call only counts
                                            // when it offered the SAME batch (batch no + cast date). One key per batch
                                            // so the count is added once (raw and clean keys used to double it).
                                            String pk = priorOfferedKey(pbClean, pb.getCastDate());
                                            if (offeredInPrior > 0 && pk != null) {
                                                priorOfferedByBatch.merge(pk, offeredInPrior, Integer::sum);
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } catch (Exception ex) {
                        logger.warn("Error computing prior offered counts for sleeper call: {}", sleeperCall.getCallNo(), ex);
                    }
                }

                for (com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCallBatch batch : sleeperCall.getBatchesSelected()) {
                    if (batch == null) continue;
                    String rawBatchNo = batch.getBatchNo() != null ? batch.getBatchNo().trim() : "-";
                    String displayBatchNo = rawBatchNo.startsWith("Batch ") ? rawBatchNo : "Batch " + rawBatchNo;
                    String cleanBatch = rawBatchNo.replaceAll("(?i)^batch\\s*[-_:]*\\s*", "").trim();

                    List<String> goodSleepersList = new java.util.ArrayList<>();
                    List<String> rawBadSleepersList = new java.util.ArrayList<>();

                    try {
                        if (batch.getGoodSleepers() != null) {
                            for (com.sarthi.Sleeper.entity.FinalInspection.SleeperDetail s : batch.getGoodSleepers()) {
                                if (s != null && s.getSleeperNo() != null && !s.getSleeperNo().isBlank()) {
                                    goodSleepersList.add(s.getSleeperNo().trim());
                                }
                            }
                        }
                    } catch (Exception ignore) {}

                    try {
                        if (batch.getBadSleepers() != null) {
                            for (com.sarthi.Sleeper.entity.FinalInspection.SleeperDetail s : batch.getBadSleepers()) {
                                if (s != null && s.getSleeperNo() != null && !s.getSleeperNo().isBlank()) {
                                    rawBadSleepersList.add(s.getSleeperNo().trim());
                                }
                            }
                        }
                    } catch (Exception ignore) {}

                    int goodCount = goodSleepersList.size();
                    int badCount = rawBadSleepersList.size();

                    // Look up ProductionDeclaration directly from preloaded pdBatchCache
                    String castDateStr = batch.getCastDate();
                    Integer totalCasted = batch.getTotalCasted();
                    // Prefer the value saved when the call was raised; otherwise count earlier calls of the
                    // same PO/plant that offered this exact batch (batch no + cast date). Without a cast date
                    // the batch cannot be told apart from older batches with the same number, so use 0.
                    String prevKey = priorOfferedKey(cleanBatch, batch.getCastDate());
                    int prevOffered = batch.getPreviouslyOffered() != null && batch.getPreviouslyOffered() > 0
                            ? batch.getPreviouslyOffered()
                            : (prevKey != null ? priorOfferedByBatch.getOrDefault(prevKey, 0) : 0);

                    ProductionDeclaration pd = pdBatchCache.get(rawBatchNo);
                    if (pd == null) {
                        pd = pdBatchCache.get(cleanBatch);
                    }
                    if (pd == null) {
                        pd = pdBatchCache.get(displayBatchNo);
                    }
                    if (pd == null && productionDeclarationRepository != null) {
                        try {
                            if (sleeperCall.getPoNo() != null && !sleeperCall.getPoNo().isBlank()) {
                                pd = productionDeclarationRepository.findLatestByBatchNoAndPoNo(cleanBatch, sleeperCall.getPoNo().trim());
                                if (pd == null) {
                                    pd = productionDeclarationRepository.findLatestByBatchNoAndPoNo(rawBatchNo, sleeperCall.getPoNo().trim());
                                }
                            }
                            if (pd == null && sleeperCall.getPlantId() != null && !sleeperCall.getPlantId().isBlank()) {
                                pd = productionDeclarationRepository.findLatestByBatchNoAndPlantId(cleanBatch, sleeperCall.getPlantId().trim());
                                if (pd == null) {
                                    pd = productionDeclarationRepository.findLatestByBatchNoAndPlantId(rawBatchNo, sleeperCall.getPlantId().trim());
                                }
                            }
                            if (pd == null) {
                                pd = productionDeclarationRepository.findLatestByBatchNoFlexible(rawBatchNo, cleanBatch);
                            }
                            if (pd != null) {
                                pdBatchCache.put(rawBatchNo, pd);
                                pdBatchCache.put(cleanBatch, pd);
                            }
                        } catch (Exception ignore) {}
                    }

                    // Extract castDate and totalCasted from pd if needed
                    if (pd != null) {
                        if (castDateStr == null || castDateStr.isBlank() || "-".equals(castDateStr) || "N/A".equalsIgnoreCase(castDateStr)) {
                            if (pd.getCastingDate() != null) {
                                castDateStr = pd.getCastingDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
                            }
                        }
                        if (totalCasted == null || totalCasted <= 0) {
                            try {
                                Long count = batchCountCache.get(pd.getId());
                                if (count != null && count > 0) {
                                    totalCasted = count.intValue();
                                } else if (pd.getTotalCastedSleepers() != null && pd.getTotalCastedSleepers() > 0) {
                                    totalCasted = pd.getTotalCastedSleepers();
                                }
                            } catch (Exception ignore) {
                                if (pd.getTotalCastedSleepers() != null && pd.getTotalCastedSleepers() > 0) {
                                    totalCasted = pd.getTotalCastedSleepers();
                                }
                            }
                        }
                    }

                    // Normalize ISO format yyyy-MM-dd if batch.getCastDate() provided it in ISO format
                    if (castDateStr != null && castDateStr.matches("^\\d{4}-\\d{2}-\\d{2}.*")) {
                        try {
                            java.time.LocalDate d = java.time.LocalDate.parse(castDateStr.substring(0, 10));
                            castDateStr = d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
                        } catch (Exception ignore) {}
                    }

                    // Fallbacks
                    if (totalCasted == null || totalCasted <= 0) {
                        totalCasted = goodCount + badCount;
                    }
                    if (castDateStr == null || castDateStr.isBlank() || "N/A".equalsIgnoreCase(castDateStr)) {
                        castDateStr = "-";
                    }

                    // Look up ET sleepers from preloaded map (with deduplication)
                    // Batch numbers repeat across casting dates, so keep only ET records cast on this call batch's date
                    LocalDate batchCastDate = CommonUtils.convertStringToDateObject(castDateStr);
                    List<com.sarthi.Sleeper.entity.EtSleeperDetails> etCandidates = new java.util.ArrayList<>();
                    if (etSleepersByBatch.containsKey(rawBatchNo)) {
                        etCandidates.addAll(etSleepersByBatch.get(rawBatchNo));
                    } else if (etSleepersByBatch.containsKey(cleanBatch)) {
                        etCandidates.addAll(etSleepersByBatch.get(cleanBatch));
                    }
                    java.util.Set<String> etSleepersDistinct = new java.util.LinkedHashSet<>();
                    for (com.sarthi.Sleeper.entity.EtSleeperDetails et : etCandidates) {
                        LocalDate etCastDate = et.getEt().getDateOfCasting();
                        if (batchCastDate == null || etCastDate == null || batchCastDate.equals(etCastDate)) {
                            etSleepersDistinct.add(et.getSleeperNo().trim());
                        }
                    }
                    // ET records are keyed by batch number only, so a reused batch number can bring in ET sleepers
                    // from another batch/sleeper type. Keep only sleepers that belong to THIS call's batch.
                    java.util.Set<String> ownSleepers = new java.util.HashSet<>();
                    for (String s : goodSleepersList) ownSleepers.add(s.trim().toUpperCase());
                    for (String s : rawBadSleepersList) ownSleepers.add(s.trim().toUpperCase());
                    if (!ownSleepers.isEmpty()) {
                        etSleepersDistinct.removeIf(s -> !ownSleepers.contains(s.trim().toUpperCase()));
                    }
                    List<String> etSleepersList = new java.util.ArrayList<>(etSleepersDistinct);
                    String etNoStr = String.join(", ", etSleepersList);
                    int etCount = etSleepersList.size();

                    // Prev-offered can never exceed what is left of the batch after this call's offer
                    if (totalCasted > 0) {
                        prevOffered = Math.min(prevOffered, Math.max(0, totalCasted - goodCount - badCount));
                    }
                    int notOffered = Math.max(0, totalCasted - prevOffered - goodCount - badCount);

                    List<com.sarthi.Sleeper.entity.FinalInspection.InspectionTestResult> batchResults = java.util.Collections.emptyList();
                    if (pd != null && pd.getId() != null) {
                        batchResults = resultsByBatchId.getOrDefault(pd.getId(), java.util.Collections.emptyList());
                    }

                    // Format bad sleepers with bracket abbreviations e.g. 1A (SD), 4A (RSD), 10D (OGL)
                    List<String> formattedBadSleepersList = new java.util.ArrayList<>();
                    if (batch.getBadSleepers() != null) {
                        for (com.sarthi.Sleeper.entity.FinalInspection.SleeperDetail s : batch.getBadSleepers()) {
                            if (s == null || s.getSleeperNo() == null || s.getSleeperNo().isBlank()) continue;
                            String sNo = s.getSleeperNo().trim();
                            if (sNo.contains("(") && sNo.contains(")")) {
                                formattedBadSleepersList.add(sNo);
                                continue;
                            }
                            String cleanSNo = sNo.replaceAll("\\s+", "").toLowerCase();
                            DefectDetail foundDd = findDefect(defectByBatchAndSleeper, cleanBatch, rawBatchNo, batchCastDate, cleanSNo);

                            String abbr = "SD";
                            if (foundDd != null) {
                                abbr = mapToAbbreviation(foundDd.reason, foundDd.moduleId);
                            } else if (!batchResults.isEmpty()) {
                                for (com.sarthi.Sleeper.entity.FinalInspection.InspectionTestResult tr : batchResults) {
                                    if ("REJECTED".equalsIgnoreCase(tr.getResult())) {
                                        boolean matchId = s.getSleeperId() != null && s.getSleeperId().equals(tr.getSleeperId());
                                        boolean matchNo = tr.getSleeperNo() != null && tr.getSleeperNo().replaceAll("\\s+", "").equalsIgnoreCase(cleanSNo);
                                        if (matchId || matchNo) {
                                            Long modId = tr.getModuleId();
                                            if (modId == null && tr.getTestHeader() != null && tr.getTestHeader().getModule() != null) {
                                                modId = tr.getTestHeader().getModule().getId();
                                            }
                                            abbr = mapToAbbreviation(tr.getRejectionReason(), modId);
                                            break;
                                        }
                                    }
                                }
                            }
                            formattedBadSleepersList.add(sNo + " (" + abbr + ")");
                        }
                    }
                    if (formattedBadSleepersList.isEmpty() && !rawBadSleepersList.isEmpty()) {
                        for (String sNo : rawBadSleepersList) {
                            if (sNo.contains("(") && sNo.contains(")")) {
                                formattedBadSleepersList.add(sNo);
                            } else {
                                String cleanSNo = sNo.replaceAll("\\s+", "").toLowerCase();
                                DefectDetail foundDd = findDefect(defectByBatchAndSleeper, cleanBatch, rawBatchNo, batchCastDate, cleanSNo);

                                String abbr = "SD";
                                if (foundDd != null) {
                                    abbr = mapToAbbreviation(foundDd.reason, foundDd.moduleId);
                                } else if (!batchResults.isEmpty()) {
                                    for (com.sarthi.Sleeper.entity.FinalInspection.InspectionTestResult tr : batchResults) {
                                        if ("REJECTED".equalsIgnoreCase(tr.getResult()) && tr.getSleeperNo() != null && tr.getSleeperNo().replaceAll("\\s+", "").equalsIgnoreCase(cleanSNo)) {
                                            Long modId = tr.getModuleId();
                                            if (modId == null && tr.getTestHeader() != null && tr.getTestHeader().getModule() != null) {
                                                modId = tr.getTestHeader().getModule().getId();
                                            }
                                            abbr = mapToAbbreviation(tr.getRejectionReason(), modId);
                                            break;
                                        }
                                    }
                                }
                                formattedBadSleepersList.add(sNo + " (" + abbr + ")");
                            }
                        }
                    }
                    String rejNoStr = String.join(", ", formattedBadSleepersList);

                    // Dynamic classification of rejections by defect type (Surf, Dim, Oth, SBT)
                    int rejSurf = 0;
                    int rejDim = 0;
                    int rejOth = 0;
                    int rejSbt = 0;

                    for (String item : formattedBadSleepersList) {
                        String abbrStr = "";
                        int start = item.indexOf("(");
                        int end = item.indexOf(")");
                        if (start != -1 && end > start) {
                            abbrStr = item.substring(start + 1, end).trim();
                        }
                        String cat = classifyRejectionCategory(item, abbrStr, null);
                        if ("sbt".equalsIgnoreCase(cat)) {
                            rejSbt++;
                        } else if ("dim".equalsIgnoreCase(cat)) {
                            rejDim++;
                        } else if ("surf".equalsIgnoreCase(cat)) {
                            rejSurf++;
                        } else {
                            rejOth++;
                        }
                    }

                    int totalClassified = rejSurf + rejDim + rejOth + rejSbt;
                    if (badCount > 0 && totalClassified < badCount) {
                        rejOth += (badCount - totalClassified);
                    }

                    // Look up MF (Moment of Failure) sleepers from preloaded map (with deduplication)
                    java.util.Set<String> mfSleepersDistinct = new java.util.LinkedHashSet<>();
                    if (mfSleepersByBatch.containsKey(rawBatchNo)) {
                        mfSleepersDistinct.addAll(mfSleepersByBatch.get(rawBatchNo));
                    } else if (mfSleepersByBatch.containsKey(cleanBatch)) {
                        mfSleepersDistinct.addAll(mfSleepersByBatch.get(cleanBatch));
                    }
                    // MF tables carry no sleeper type, so the same batch number on the same day/plant can hold
                    // samples of another sleeper type. Keep only samples that belong to THIS call's batch.
                    if (!ownSleepers.isEmpty()) {
                        mfSleepersDistinct.removeIf(s -> !ownSleepers.contains(s.trim().toUpperCase()));
                    }
                    List<String> mfSleepersList = new java.util.ArrayList<>(mfSleepersDistinct);
                    String mfNoStr = String.join(", ", mfSleepersList);
                    int mftCount = mfSleepersList.size();
                    int mftAccepted = mftCount;

                    int normAccepted = Math.max(0, goodCount - etCount - mftAccepted);
                    int etAccepted = etCount;

                    // Populate HeatDetail
                    CallLetterDetailsDto.HeatDetail hd = new CallLetterDetailsDto.HeatDetail();
                    hd.setHeatNo(displayBatchNo);
                    hd.setTcNo("Accepted: " + goodCount + (badCount > 0 ? " | Rejected: " + badCount : ""));
                    int totalBatchOffered = goodCount + badCount;
                    hd.setQtyOffered(String.valueOf(totalBatchOffered));
                    hd.setCastDate(castDateStr);
                    hd.setTotalCasted(totalCasted);
                    hd.setPreviouslyOffered(prevOffered);
                    hd.setGoodCount(goodCount);
                    hd.setBadCount(badCount);
                    hd.setGoodSleepers(goodSleepersList);
                    hd.setBadSleepers(formattedBadSleepersList);
                    hd.setEtSleepers(etSleepersList);
                    hd.setRejNo(rejNoStr);
                    hd.setEtNo(etNoStr);
                    hd.setMfNo(mfNoStr);
                    hd.setNormAccepted(normAccepted);
                    hd.setEtAccepted(etAccepted);
                    hd.setMftAccepted(mftAccepted);
                    hd.setRejSurf(rejSurf);
                    hd.setRejDim(rejDim);
                    hd.setRejOth(rejOth);
                    hd.setRejSbt(rejSbt);
                    hd.setNotOffered(notOffered);
                    heatDetailsList.add(hd);

                    // Populate SleeperBatchDetail
                    CallLetterDetailsDto.SleeperBatchDetail sbd = new CallLetterDetailsDto.SleeperBatchDetail();
                    sbd.setBatchNo(displayBatchNo);
                    sbd.setCastDate(castDateStr);
                    sbd.setTotalCasted(totalCasted);
                    sbd.setPreviouslyOffered(prevOffered);
                    sbd.setGoodSleepers(goodCount);
                    sbd.setBadSleepers(badCount);
                    sbd.setGoodSleepersList(goodSleepersList);
                    sbd.setBadSleepersList(formattedBadSleepersList);
                    sbd.setEtSleepers(etSleepersList);
                    sbd.setRejNo(rejNoStr);
                    sbd.setEtNo(etNoStr);
                    sbd.setMfNo(mfNoStr);
                    sbd.setNormAccepted(normAccepted);
                    sbd.setEtAccepted(etAccepted);
                    sbd.setMftAccepted(mftAccepted);
                    sbd.setRejSurf(rejSurf);
                    sbd.setRejDim(rejDim);
                    sbd.setRejOth(rejOth);
                    sbd.setRejSbt(rejSbt);
                    sbd.setShed(pd != null && pd.getProductionUnit() != null ? pd.getProductionUnit().trim() : "Shed 1");
                    sbd.setNotOffered(notOffered);
                    batchesList.add(sbd);
                }
                dto.setHeatDetails(heatDetailsList);
                dto.setBatchesSelected(batchesList);

                // Compute Shed-1 and Shed-2 batch range strings for the offer list header
                try {
                    java.util.List<String> shed1Batches = new java.util.ArrayList<>();
                    java.util.List<String> shed2Batches = new java.util.ArrayList<>();
                    for (CallLetterDetailsDto.SleeperBatchDetail sbd2 : batchesList) {
                        String shedLabel = sbd2.getShed() != null ? sbd2.getShed().trim().toUpperCase() : "SHED 1";
                        if (shedLabel.contains("2")) {
                            shed2Batches.add(sbd2.getBatchNo());
                        } else {
                            shed1Batches.add(sbd2.getBatchNo());
                        }
                    }
                    dto.setShed1BatchNo(buildBatchRange(shed1Batches));
                    dto.setShed2BatchNo(buildBatchRange(shed2Batches));
                } catch (Exception ignore) {}

                // Measured UOMs keep the declared offered qty as Call Qty; only counted UOMs use the sleeper count
                if (!"Set".equalsIgnoreCase(dto.getCallUnit())
                        && !sleeperQtyUomProperties.isMeasuredUom(dto.getCallUnit())) {
                    int totalSleepersAcceptedAndRejected = 0;
                    for (CallLetterDetailsDto.HeatDetail hd : heatDetailsList) {
                        int g = hd.getGoodCount() != null ? hd.getGoodCount() : 0;
                        int b = hd.getBadCount() != null ? hd.getBadCount() : 0;
                        totalSleepersAcceptedAndRejected += (g + b);
                    }
                    if (totalSleepersAcceptedAndRejected > 0) {
                        dto.setCallQty(String.valueOf(totalSleepersAcceptedAndRejected));
                    }
                }
            }
        } catch (Exception e) {
            logger.error("Error processing batches for sleeper call: {}", sleeperCall.getCallNo(), e);
        }

        // Calculate cumulative passed quantity
        try {
            List<com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall> allCalls = sleeperInspectionCallRepository.getCalls(rawPoNo, rawSrNo);
            if ((allCalls == null || allCalls.isEmpty()) && barePoNo != null && !barePoNo.equals(rawPoNo)) {
                allCalls = sleeperInspectionCallRepository.getCalls(barePoNo, cleanSrNo);
            }
            boolean isSetUnit = "Set".equalsIgnoreCase(dto.getCallUnit());
            int passedQty = 0;
            if (allCalls != null) {
                for (com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall c : allCalls) {
                    String st = c.getStatus() != null ? c.getStatus().trim().toUpperCase() : "";
                    if (st.equals("ACCEPTED") || st.equals("COMPLETED") || st.equals("VERIFIED") ||
                        st.contains("IBS") || st.contains("IC_ISSUE") || st.contains("CLOSED")) {
                        passedQty += ieAcceptedInt(c, isSetUnit);
                    }
                }
            }
            if (passedQty == 0) {
                String curSt = sleeperCall.getStatus() != null ? sleeperCall.getStatus().trim().toUpperCase() : "";
                if (curSt.equals("ACCEPTED") || curSt.equals("COMPLETED") || curSt.equals("VERIFIED") ||
                    curSt.contains("IBS") || curSt.contains("IC_ISSUE") || curSt.contains("CLOSED")) {
                    passedQty = ieAcceptedInt(sleeperCall, isSetUnit);
                }
            }
            dto.setFinalAcceptedQty(passedQty > 0 ? passedQty + " Nos." : "0 Nos.");
            // Measured UOMs: Final Accepted Qty is this call's accepted qty with its decimals, in the PO item's UOM
            if (sleeperQtyUomProperties.isMeasuredUom(dto.getCallUnit())) {
                java.math.BigDecimal thisCallAccepted = sleeperFinalResultRepository.sumAcceptedByCallNumber(sleeperCall.getCallNo());
                if (thisCallAccepted != null) {
                    dto.setFinalAcceptedQty(thisCallAccepted
                            .setScale(com.sarthi.Sleeper.util.SleeperQtyUtil.QTY_SCALE, java.math.RoundingMode.HALF_UP)
                            .toPlainString() + " " + dto.getCallUnit());
                }
            }
            dto.setRawMaterialQtyPassed("N/A");
        } catch (Exception e) {
            logger.error("Error calculating sleeper cumulative quantities", e);
        }

        return dto;
    }

    String mapToAbbreviation(String reason, Long moduleId) {
        if (reason != null && !reason.isBlank()) {
            String r = reason.toUpperCase().trim();
            if (r.contains("TIGHT") && r.contains("SEAT")) return "RST";
            if (r.contains("LOOSE") && r.contains("SEAT")) return "RSL";
            String sidedCode = mapSidedDimensionCode(r);
            if (sidedCode != null) return sidedCode;
            if (r.contains("SEAT") && (r.contains("DEFECT") || r.contains("DAMAGE"))) return "RSD";
            if (r.contains("TOE") && r.contains("GAP") && r.contains("LOOSE")) return "TGL";
            if (r.contains("TOE") && r.contains("GAP") && r.contains("TIGHT")) return "TGT";
            if (r.contains("INSERT") && r.contains("TILT")) return "IT";
            if (r.contains("INSERT") && (r.contains("OUT") || r.contains("MISSING"))) return "IO";
            if (r.contains("INSERT") && r.contains("SINK")) return "IS";
            if (r.contains("OUTER") && r.contains("GAUGE") && (r.contains("LOOSE") || r.contains("+"))) return "OGL";
            if (r.contains("OUTER") && r.contains("GAUGE") && (r.contains("TIGHT") || r.contains("-"))) return "OGT";
            if (r.contains("OUTER") && r.contains("GAUGE")) return "OGL";
            if (r.contains("END") && (r.contains("BROKEN") || r.contains("BREAK"))) return "EB";
            if (r.contains("END") && (r.contains("DAMAGE") || r.contains("DAMAGED"))) return "ED";
            if (r.contains("FTC") || r.contains("TRACK CIRCUIT") || r.contains("NFTC")) return "NFTC";
            if (r.contains("END") && r.contains("HONEY")) return "EHC";
            if (r.contains("SURFACE") && r.contains("HONEY")) return "SHC";
            if (r.contains("HONEY")) return "SHC";
            if (r.contains("SURFACE") || r.contains("VISUAL") || r.contains("SD")) return "SD";
            if (r.contains("CRACK") || r.contains("RC")) return "RC";
            if (r.contains("DEMOULD") || r.contains("RD") || r.contains("DAMAGE")) return "RD";
            if (r.contains("GAUGE") || r.contains("DIMENSION") || r.contains("DIM")) return "RSD";
            if (r.contains("FAILURE") || r.contains("MF")) return "MF";
            if (r.contains("EPOXY") || r.contains("ET")) return "ET";
        }
        if (moduleId != null) {
            if (moduleId == 6L) return "MF";
            if (moduleId == 1L) return "SD";
            if (moduleId == 2L || moduleId == 3L) return "RSD";
            if (moduleId == 4L) return "RD";
        }
        return "SD";
    }

    /**
     * Rail Seat / Toe Gap rejections from the Critical Dimension form carry the side as "(+)" (loose) or "(-)" (tight).
     * Only the parameter part (before ':') is matched, so sub-reasons that merely mention a rail seat
     * (e.g. "Width of Sleeper: Width at Rail Seat (+)") keep their existing code. Returns null when not a sided rejection.
     */
    private String mapSidedDimensionCode(String upperReason) {
        boolean isPlusSide = upperReason.contains(PLUS_SIDE);
        boolean isMinusSide = upperReason.contains(MINUS_SIDE);
        // No side, or both sides (ambiguous): leave it to the existing rules
        if (isPlusSide == isMinusSide) return null;

        int separatorAt = upperReason.indexOf(REASON_SEPARATOR);
        String parameter = separatorAt > 0 ? upperReason.substring(0, separatorAt).trim() : upperReason;
        if (parameter.contains("SEAT")) return isPlusSide ? "RSL" : "RST";
        if (parameter.contains("TOE") && parameter.contains("GAP")) return isPlusSide ? "TGL" : "TGT";
        return null;
    }

    private String classifyRejectionCategory(String reason, String abbr, Long moduleId) {
        String a = abbr != null ? abbr.toUpperCase().trim() : "";
        String r = reason != null ? reason.toUpperCase().trim() : "";

        // 1. SBT (Moment of Resistance / Static Bending Test / Moment of Failure)
        if ("MF".equals(a) || "SBT".equals(a) || Long.valueOf(6L).equals(moduleId) ||
            r.contains("MOR") || r.contains("STATIC BEND") || r.contains("SBT") || r.contains("FAILURE") || r.contains("MOMENT OF")) {
            return "sbt";
        }

        // 2. Dim (Dimensional Rejection)
        if (java.util.List.of("OGL", "OGT", "RSD", "RSL", "RST", "TGL", "TGT", "RG").contains(a) ||
            Long.valueOf(2L).equals(moduleId) || Long.valueOf(3L).equals(moduleId) ||
            r.contains("DIMENSION") || r.contains("GAUGE") || r.contains("SEAT") || r.contains("TOE GAP") || r.contains("OUTER GAUGE")) {
            return "dim";
        }

        // 3. Surf (Surface Defect Rejection)
        if (java.util.List.of("SD", "SHC", "EHC", "RC", "RD").contains(a) ||
            Long.valueOf(1L).equals(moduleId) || Long.valueOf(4L).equals(moduleId) ||
            r.contains("SURFACE") || r.contains("VISUAL") || r.contains("HONEY") || r.contains("CRACK") || r.contains("DEMOULD") || r.contains("DAMAGE")) {
            return "surf";
        }

        return "oth";
    }

    private String resolveSleeperCaseNo(String rawCaseNo, String rio) {
        if (rawCaseNo == null || rawCaseNo.trim().isEmpty()) {
            return null;
        }
        String trimmedCaseNo = rawCaseNo.trim();
        String[] parts = trimmedCaseNo.split(",");

        if (rio != null && !rio.trim().isEmpty()) {
            String cleanRio = rio.trim().toUpperCase();
            String firstLetter = cleanRio.substring(0, 1);
            for (String part : parts) {
                String p = part.trim();
                if (p.toUpperCase().startsWith(firstLetter)) {
                    return p;
                }
            }
        }

        for (String part : parts) {
            String p = part.trim();
            if (!p.isEmpty()) {
                return p;
            }
        }
        return parts[0].trim();
    }

    private static int offeredInt(com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall c) {
        return c != null && c.getTotalOffered() != null ? c.getTotalOffered().intValue() : 0;
    }

    /**
     * Qty the IE actually accepted for a call (sleeper_final_result.total_accepted, or accepted sets for
     * Set items). The vendor's total_offered can differ because the IE may reject more sleepers during
     * final inspection, so it is used only as a fallback when no final result has been saved.
     */
    private int ieAcceptedInt(com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall c, boolean isSetUnit) {
        if (c == null) return 0;
        if (c.getCallNo() != null) {
            try {
                java.math.BigDecimal accepted = isSetUnit
                        ? sleeperFinalResultRepository.sumAcceptedSetsByCallNumber(c.getCallNo())
                        : sleeperFinalResultRepository.sumAcceptedByCallNumber(c.getCallNo());
                if (accepted != null) return accepted.intValue();
            } catch (Exception e) {
                logger.warn("Could not read final result for sleeper call {}: {}", c.getCallNo(), e.getMessage());
            }
        }
        return offeredInt(c);
    }

    private String cleanMfSleeperNo(String s) {
        if (s == null || s.isBlank()) return "";
        String trimmed = s.trim();
        if (trimmed.contains("+")) {
            String[] parts = trimmed.split("\\+");
            String bench = "";
            String mould = "";
            for (String p : parts) {
                String clean = p.trim();
                if (clean.matches("(?i)^shed.*")) continue;
                if (clean.matches("^\\d+$")) bench = clean;
                else if (clean.matches("^[a-zA-Z]$")) mould = clean.toUpperCase();
                else if (clean.matches("^\\d+[a-zA-Z]+$")) return clean.toUpperCase();
            }
            if (!bench.isEmpty() || !mould.isEmpty()) return bench + mould;
        }
        return trimmed;
    }

    // A drawing number, or a range such as "RT-8971 to 8978" / "RT-8971 TO RT-8978"
    private static final java.util.regex.Pattern DRAWING_NO_RANGE =
            java.util.regex.Pattern.compile("(?<!\\d)(\\d{3,9})(?!\\d)(?:\\s*TO\\s*[A-Z]*[\\s/\\-]*(\\d{3,9})(?!\\d))?");

    /**
     * Drawing numbers named in a sleeper type, as [from, to] ranges:
     * "BG: RT-2496" -> [2496, 2496], "RT-8971 to 8978 (Set)" -> [8971, 8978].
     * Empty when the text names no drawing number.
     */
    private List<long[]> drawingNoRanges(String sleeperType) {
        List<long[]> ranges = new java.util.ArrayList<>();
        if (sleeperType == null || sleeperType.isBlank()) return ranges;
        java.util.regex.Matcher m = DRAWING_NO_RANGE.matcher(sleeperType.toUpperCase());
        while (m.find()) {
            long from = Long.parseLong(m.group(1));
            long to = m.group(2) != null ? Long.parseLong(m.group(2)) : from;
            ranges.add(new long[]{from, Math.max(from, to)});
        }
        return ranges;
    }

    /**
     * True when an MF sample's drawing is the call's drawing (or one of the call's set).
     * When either side names no drawing number (e.g. older MF records), there is nothing to
     * compare, so the sample is kept and the batch / sleeper checks decide as before.
     */
    private boolean isMfDrawingOfCall(String callSleeperType, String mfSleeperType) {
        List<long[]> callRanges = drawingNoRanges(callSleeperType);
        List<long[]> mfRanges = drawingNoRanges(mfSleeperType);
        if (callRanges.isEmpty() || mfRanges.isEmpty()) return true;
        for (long[] c : callRanges) {
            for (long[] s : mfRanges) {
                if (s[0] <= c[1] && c[0] <= s[1]) return true;
            }
        }
        return false;
    }

    /**
     * Given a list of batch display strings (e.g. ["Batch 284", "Batch 285", "Batch 292"]),
     * returns a compact range string: "Batch 284 To Batch 292", or a single value, or "-" if empty.
     */
    private String buildBatchRange(java.util.List<String> batchNos) {
        if (batchNos == null || batchNos.isEmpty()) return "-";
        if (batchNos.size() == 1) return batchNos.get(0);
        return batchNos.get(0) + " To " + batchNos.get(batchNos.size() - 1);
    }

    /**
     * Key identifying one production batch for previously-offered counts: batch no + cast date.
     * Cast date is normalised to yyyy-MM-dd (stored as ISO or dd/MM/yyyy). Returns null when the
     * cast date is missing, because the batch cannot then be told apart from older ones with the same number.
     */
    private static String priorOfferedKey(String cleanBatchNo, String castDate) {
        if (cleanBatchNo == null || cleanBatchNo.isBlank() || castDate == null) return null;
        String d = castDate.trim();
        if (d.isEmpty() || "-".equals(d) || "N/A".equalsIgnoreCase(d)) return null;
        try {
            if (d.matches("^\\d{4}-\\d{2}-\\d{2}.*")) {
                d = java.time.LocalDate.parse(d.substring(0, 10)).toString();
            } else if (d.matches("^\\d{2}/\\d{2}/\\d{4}.*")) {
                d = java.time.LocalDate.parse(d.substring(0, 10), DateTimeFormatter.ofPattern("dd/MM/yyyy")).toString();
            }
        } catch (Exception ignore) {}
        return cleanBatchNo.trim().toUpperCase() + "|" + d;
    }

    private boolean isPlantMatch(String callPlantId, String targetPlantId, String targetVendorCode) {
        if (callPlantId == null || callPlantId.isBlank()) return true;
        if ((targetPlantId == null || targetPlantId.isBlank()) && (targetVendorCode == null || targetVendorCode.isBlank())) {
            return false;
        }

        String cleanCall = callPlantId.replaceAll("[^0-9a-zA-Z]", "").toLowerCase();
        String cleanPlant = targetPlantId != null ? targetPlantId.replaceAll("[^0-9a-zA-Z]", "").toLowerCase() : "";
        String cleanVendor = targetVendorCode != null ? targetVendorCode.replaceAll("[^0-9a-zA-Z]", "").toLowerCase() : "";

        // If target has a specific plantId, check if full plant identifier matches
        if (!cleanPlant.isEmpty()) {
            if (cleanCall.equals(cleanPlant) || cleanCall.contains(cleanPlant) || cleanPlant.contains(cleanCall)) {
                return true;
            }
            // Check location name/code suffix after slash if both have one (e.g. ":41647/Kargi" vs ":41647/Pathri")
            String callLoc = callPlantId.contains("/") ? callPlantId.substring(callPlantId.lastIndexOf('/') + 1).replaceAll("[^0-9a-zA-Z]", "").toLowerCase() : "";
            String targetLoc = targetPlantId.contains("/") ? targetPlantId.substring(targetPlantId.lastIndexOf('/') + 1).replaceAll("[^0-9a-zA-Z]", "").toLowerCase() : "";
            if (!callLoc.isEmpty() && !targetLoc.isEmpty()) {
                // Both explicitly specify different locations -> NOT a match!
                return callLoc.equals(targetLoc) || callLoc.contains(targetLoc) || targetLoc.contains(callLoc);
            }
            return false;
        }

        // If targetPlantId is not specified, fall back to vendor code matching only if call has no specific sub-location
        String callNumbers = callPlantId.replaceAll("[^0-9]", "");
        String vendorNumbers = targetVendorCode != null ? targetVendorCode.replaceAll("[^0-9]", "") : "";
        if (!callNumbers.isEmpty() && !vendorNumbers.isEmpty()) {
            return callNumbers.equals(vendorNumbers);
        }

        if (!cleanVendor.isEmpty() && (cleanVendor.contains(cleanCall) || cleanCall.contains(cleanVendor))) {
            return true;
        }

        return false;
    }
}
