package com.sarthi.Sleeper.service.Impl;

import com.sarthi.Sleeper.dto.SleeperTransitionActionReqDto;
import com.sarthi.Sleeper.dto.SleeperWorkflowTransactionDto;
import com.sarthi.Sleeper.entity.SleeperPincodePoIMapping;
import com.sarthi.Sleeper.entity.SleeperPoiIeMapping;
import com.sarthi.Sleeper.entity.SleeperTransitionMaster;
import com.sarthi.Sleeper.entity.SleeperWorkflowTransaction;
import com.sarthi.Sleeper.entity.ProductionDeclaration.ProductionDeclaration;
import com.sarthi.Sleeper.repository.*;
import com.sarthi.Sleeper.repository.ProductionDeclaration.ProductionDeclarationRepository;
import com.sarthi.Sleeper.service.SleeperWorkflowService;
import com.sarthi.constant.AppConstant;
import com.sarthi.entity.*;
import com.sarthi.Sleeper.dto.SleeperRemapSubmitDto;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import com.sarthi.repository.*;
import com.sarthi.Sleeper.util.SleeperQtyUtil;
import com.sarthi.util.NotificationService;
import com.sarthi.util.ResponseBuilder;
import com.sarthi.util.RioUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall;
import com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCompleteDetails;
import com.sarthi.Sleeper.entity.FinalInspection.SleeperFinalIcEdit;
import com.sarthi.Sleeper.entity.FinalInspection.SleeperFinalIcSaveChanges;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperInspectionCallRepository;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperInspectionCompleteDetailsRepository;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperFinalIcEditRepository;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperFinalIcSaveChangesRepository;

import com.sarthi.Sleeper.entity.FinalInspection.SleeperCallCancellationDetail;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperCallCancellationDetailRepository;
import com.sarthi.Sleeper.entity.FinalInspection.SleeperVendorFinancialLiability;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperVendorFinancialLiabilityRepository;
import com.sarthi.Sleeper.dto.SleeperCancelledPaymentCallDto;
import java.math.BigDecimal;
import lombok.extern.slf4j.Slf4j;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import com.sarthi.Sleeper.entity.VendorPlant;

@Slf4j
@Service
public class SleeperWorkflowServiceImpl implements SleeperWorkflowService {

    @Autowired
    private SleeperWorkflowRepository repository;
    @Autowired
    private com.sarthi.callvalue.service.CallValueService callValueService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.sarthi.service.CallIeStatusSnapshotService callIeStatusSnapshotService;
    @Autowired
    private SleeperIcNumberSyncService sleeperIcNumberSyncService;
    @Autowired
    private com.sarthi.notification.sms.CallSmsNotifier callSmsNotifier;
    @Autowired
    private ProductionBatchIcLockService productionBatchIcLockService;
    @Autowired
    private SleeperWorkflowMasterRepository workflowRepository;

    @Autowired
    private SleeperModuleRepository moduleRepository;
    @Autowired
    private SleeperPincodePoIMappingRepository sleeperPincodePoIMappingRepository;

    @Autowired
    private UserRoleMasterRepository userRoleMasterRepository;
    @Autowired
    private UserMasterRepository userMasterRepository;
    @Autowired
    private SleeperPoiIeMappingRepository poiIeMappingRepository;
    @Autowired
    private SleeperTransitionMasterRepository sleeperTransitionMasterRepository;
    @Autowired
    private RoleMasterRepository roleMasterRepository;
    @Autowired
    private IeFieldsMappingRepository ieFieldsMappingRepository;
    @Autowired
    private RioUserRepository rioUserRepository;
    @Autowired
    private ProductionDeclarationRepository productionDeclarationRepository;

    @Autowired
    private MixDesignRepository mixDesignRepository;
    @Autowired
    private PlantProfileRepository plantProfileRepository;
    @Autowired
    private RawMaterialSourceRepository rawMaterialSourceRepository;
    @Autowired
    private HtsWireRepository htsWireRepository;
    @Autowired
    private CementReceiptRepository cementReceiptRepository;
    @Autowired
    private AdmixtureInventoryRepository admixtureInventoryRepository;
    @Autowired
    private AggregatesInventoryRepository aggregatesInventoryRepository;
    @Autowired
    private SgciInsertInventoryRepository sgciInsertInventoryRepository;
    @Autowired
    private DowelInventoryRepository dowelInventoryRepository;
    @Autowired
    private RawMaterialConsumptionRepository rawMaterialConsumptionRepository;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private VendorPlantRepository vendorPlantRepository;
    @Autowired
    private SleeperInspectionCallRepository sleeperInspectionCallRepository;
    @Autowired
    private SleeperInspectionCompleteDetailsRepository sleeperInspectionCompleteDetailsRepository;
    @Autowired
    private SleeperFinalIcEditRepository sleeperFinalIcEditRepository;
    @Autowired
    private com.sarthi.bookset.BookSetUsageGuard bookSetGuard;
    @Autowired
    private SleeperFinalIcSaveChangesRepository sleeperFinalIcSaveChangesRepository;
    @Autowired
    private com.sarthi.repository.certificate.CertificateStorageRepository certificateStorageRepository;
    @Autowired
    private PoHeaderRepository poHeaderRepository;
    @Autowired
    private PoItemRepository poItemRepository;
    @Autowired
    private SleeperScheduleRepository sleeperScheduleRepository;
    @Autowired
    private SleeperCallCancellationDetailRepository sleeperCallCancellationDetailRepository;
    @Autowired
    private SleeperVendorFinancialLiabilityRepository sleeperVendorFinancialLiabilityRepository;
    @Autowired
    private com.sarthi.repository.IbsCallRegistrationRepository ibsCallRegistrationRepository;
    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
    @Autowired
    private WorkflowDeleteHistoryRepository workflowDeleteHistoryRepository;

    public void validateUser(Integer userId) {
        if (!userMasterRepository.existsById(userId)) {
            throw new InvalidInputException(
                    new ErrorDetails(AppConstant.USER_NOT_FOUND, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION, "User not found."));
        }
    }

    /*
     * @Override
     * public SleeperWorkflowTransactionDto initiateWorkflow(
     * String requestId,
     * Long moduleId,
     * Long workflowId,
     * Long createdBy) {
     * 
     * validateUser(Math.toIntExact(createdBy));
     * validateWorkflowAndModule(workflowId, moduleId);
     * 
     * SleeperWorkflowTransaction tx = new SleeperWorkflowTransaction();
     * 
     * 
     * SleeperPincodePoIMapping mapping =
     * sleeperPincodePoIMappingRepository.findByVendorCode(String.valueOf(createdBy)
     * );
     * 
     * tx.setRequestId(requestId);
     * tx.setModuleId(moduleId);
     * tx.setWorkflowId(workflowId);
     * 
     * tx.setCurrentRole("Vendor");
     * tx.setNextRole("IE");
     * tx.setAction(AppConstant.CREATED_TYPE);
     * tx.setStatus(AppConstant.CREATED_TYPE);
     * 
     * tx.setPoiCode(mapping.getPoiCode());
     * tx.setCreatedBy(createdBy);
     * tx.setCreatedDate(LocalDateTime.now());
     * 
     * SleeperWorkflowTransaction saved = repository.save(tx);
     * 
     * return mapToResponse(saved);
     * }
     */
    @Override
    public SleeperWorkflowTransactionDto initiateWorkflow(
            String requestId,
            Long moduleId,
            Long workflowId,
            Long createdBy, String vendorCode, String plantId) {

        validateUser(Math.toIntExact(createdBy));
        if (workflowId == 1) {
            validateWorkflowAndModule(workflowId, moduleId);
        }
        SleeperWorkflowTransaction tx = new SleeperWorkflowTransaction();

        SleeperPincodePoIMapping mapping = sleeperPincodePoIMappingRepository
                .findByVendorCode(String.valueOf(createdBy));
        if (mapping == null && vendorCode != null && !vendorCode.trim().isEmpty()) {
            mapping = sleeperPincodePoIMappingRepository.findByVendorCode(vendorCode.trim());
            if (mapping == null) {
                mapping = sleeperPincodePoIMappingRepository.findByVendorCode(vendorCode.replaceAll("^[:\\s]+", "").trim());
            }
        }

        tx.setRequestId(requestId);
        tx.setModuleId(moduleId);
        tx.setWorkflowId(workflowId);
        tx.setVendorCode(vendorCode);
        tx.setPlantId(plantId);

        // workflowId = 2 use TRANSITION_MASTER
        if (workflowId == 2) {

            SleeperTransitionMaster transition = sleeperTransitionMasterRepository
                    .findFirstByWorkflowIdAndCurrentActionOrderByTransitionOrderAsc(
                            workflowId.intValue(), AppConstant.CREATED_TYPE)
                    .orElseThrow(() -> new RuntimeException("Transition not configured"));

            tx.setCurrentRole(getRoleName(transition.getCurrentRoleId()));
            tx.setNextRole(getRoleName(transition.getNextRoleId()));

            tx.setAction(transition.getCurrentAction());
            tx.setStatus(AppConstant.CREATED_TYPE);
            if (transition.getNextRoleId().equals(2)) {
                String rio = null;

                // Step 1: Pick up RIO from vendor_plant of that plantId
                if (plantId != null && !plantId.trim().isEmpty()) {
                    List<com.sarthi.Sleeper.entity.VendorPlant> matchingPlants = vendorPlantRepository.findMatchingPlants(plantId.trim());
                    if (matchingPlants != null && !matchingPlants.isEmpty()) {
                        for (com.sarthi.Sleeper.entity.VendorPlant vp : matchingPlants) {
                            if (vp.getRio() != null && !vp.getRio().trim().isEmpty()) {
                                rio = vp.getRio().trim();
                                break;
                            }
                        }
                    }
                    if (rio == null) {
                        String cleanPlant = plantId.replaceAll("^[:\\s]+", "").trim();
                        var vpOpt = vendorPlantRepository.findByPlantId(plantId);
                        if (vpOpt.isEmpty() && !cleanPlant.isEmpty()) {
                            vpOpt = vendorPlantRepository.findByPlantId(cleanPlant);
                        }
                        if (vpOpt.isPresent() && vpOpt.get().getRio() != null && !vpOpt.get().getRio().trim().isEmpty()) {
                            rio = vpOpt.get().getRio().trim();
                        }
                    }
                }

                // Fallback to vendorCode lookup in vendor_plant
                if (rio == null && vendorCode != null && !vendorCode.trim().isEmpty()) {
                    String cleanVendor = vendorCode.replaceAll("^[:\\s]+", "").trim();
                    List<com.sarthi.Sleeper.entity.VendorPlant> vpList = vendorPlantRepository.findByVendorCode(cleanVendor);
                    if (vpList != null && !vpList.isEmpty()) {
                        for (com.sarthi.Sleeper.entity.VendorPlant vp : vpList) {
                            if (vp.getRio() != null && !vp.getRio().trim().isEmpty()) {
                                rio = vp.getRio().trim();
                                break;
                            }
                        }
                    }
                }

                // Fallback to IEFieldsMapping if not found in vendor_plant
                if (rio == null && mapping != null && mapping.getPoiCode() != null) {
                    try {
                        SleeperPincodePoIMapping poi = sleeperPincodePoIMappingRepository.findByPoiCode(mapping.getPoiCode()).orElse(null);
                        if (poi != null && poi.getPinCode() != null) {
                            String stage = "F";
                            String product = "Sleeper";
                            IEFieldsMapping map = ieFieldsMappingRepository
                                    .findByPinCodeProductAndStageMatch(poi.getPinCode(), product, stage).orElse(null);
                            if (map != null && map.getRio() != null) {
                                rio = map.getRio().trim();
                            }
                        }
                    } catch (Exception e) {
                        // ignore fallback error
                    }
                }

                if (rio != null) {
                    tx.setRio(rio);
                    String productType = "SLEEPER";
                    notificationService.sendInspectionCallAssignedToRio(productType, requestId, rio);
                }
            }

        } else {
            // workflowId = 1
            tx.setCurrentRole("Vendor");
            tx.setNextRole("IE");

            tx.setAction(AppConstant.CREATED_TYPE);
            tx.setStatus(AppConstant.CREATED_TYPE);
        }

        if (mapping != null) {
            tx.setPoiCode(mapping.getPoiCode());
        }
        tx.setCreatedBy(createdBy);
        tx.setCreatedDate(LocalDateTime.now());

        SleeperWorkflowTransaction saved = repository.save(tx);

        // DIRECT CALL FORWARDING: If a Main IE is mapped to the POI/plant, auto-forward to Main IE
        if (workflowId != null && workflowId == 2L) {
            List<SleeperPoiIeMapping> ieMappings = null;
            if (tx.getPoiCode() != null && tx.getPlantId() != null) {
                ieMappings = poiIeMappingRepository.findByPoiCodeAndPlantIdAndIeType(tx.getPoiCode(), tx.getPlantId(), "Main IE");
                if (ieMappings == null || ieMappings.isEmpty()) {
                    ieMappings = poiIeMappingRepository.findByPoiCodeAndPlantIdAndIeType(tx.getPoiCode(), tx.getPlantId(), "MAIN_IE");
                }
            }
            if ((ieMappings == null || ieMappings.isEmpty()) && tx.getPlantId() != null) {
                ieMappings = poiIeMappingRepository.findByPlantIdAndIeType(tx.getPlantId(), "Main IE");
                if (ieMappings == null || ieMappings.isEmpty()) {
                    ieMappings = poiIeMappingRepository.findByPlantIdAndIeType(tx.getPlantId(), "MAIN_IE");
                }
            }
            if ((ieMappings == null || ieMappings.isEmpty()) && tx.getPoiCode() != null) {
                ieMappings = poiIeMappingRepository.findByPoiCodeAndIeType(tx.getPoiCode(), "Main IE");
                if (ieMappings == null || ieMappings.isEmpty()) {
                    ieMappings = poiIeMappingRepository.findByPoiCodeAndIeType(tx.getPoiCode(), "MAIN_IE");
                }
            }

            if (ieMappings != null && !ieMappings.isEmpty() && ieMappings.get(0).getIeUserId() != null) {
                Integer mappedIeUserId = ieMappings.get(0).getIeUserId();

                // Call value rule: >= Rs 50 lakh (incl. GST) needs a Regular IE, else park at Call Desk
                com.sarthi.callvalue.dto.AssignmentDecision decision = callValueService.checkAutoAssignment(
                        com.sarthi.callvalue.CallValueConstants.PRODUCT_SLEEPER, requestId, List.of(mappedIeUserId));
                saved.setCallValue(decision.callValue());
                saved.setParkReason(decision.parkReason());
                saved = repository.save(saved);
                if (decision.parked()) {
                    return mapToResponse(saved);
                }

                SleeperWorkflowTransaction verifiedTx = new SleeperWorkflowTransaction();
                verifiedTx.setRequestId(requestId);
                verifiedTx.setWorkflowId(2L);
                verifiedTx.setVendorCode(vendorCode);
                verifiedTx.setPlantId(plantId);
                verifiedTx.setPoiCode(tx.getPoiCode());
                verifiedTx.setRio(tx.getRio());
                verifiedTx.setCurrentRole("RIO Help Desk");
                verifiedTx.setNextRole("Main IE");
                verifiedTx.setAction("VERIFY");
                // PENDING (like a manual Call Desk verify): the Main IE pending list only shows CREATED/PENDING.
                // "RIO_VERIFIED" here hid auto-forwarded calls from the IE. Job status still says RIO_VERIFIED.
                verifiedTx.setStatus("PENDING");
                verifiedTx.setJobStatus(determineJobStatus("VERIFY"));
                verifiedTx.setAssignedToUser(Long.valueOf(mappedIeUserId));
                verifiedTx.setCreatedBy(createdBy);
                verifiedTx.setModifiedBy(createdBy);
                verifiedTx.setCreatedDate(LocalDateTime.now());
                SleeperWorkflowTransaction savedVerified = repository.save(verifiedTx);
                return mapToResponse(savedVerified);
            }
        }

        return mapToResponse(saved);
    }

    private String getRoleName(Integer roleId) {

        return roleMasterRepository.findById(roleId)
                .map(RoleMaster::getRoleName)
                .orElse(null);
    }

    private SleeperWorkflowTransactionDto mapToResponse(SleeperWorkflowTransaction tx) {
        return mapToResponse(tx, new java.util.HashMap<>());
    }

    @SuppressWarnings("unchecked")
    private SleeperWorkflowTransactionDto mapToResponse(SleeperWorkflowTransaction tx, java.util.Map<String, Object> cache) {
        if (cache == null) {
            cache = new java.util.HashMap<>();
        }

        SleeperWorkflowTransactionDto dto = new SleeperWorkflowTransactionDto();

        dto.setWorkflowTransitionId(Long.valueOf(tx.getWorkflowTransitionId()));
        dto.setWorkflowId(tx.getWorkflowId());
        dto.setModuleId(tx.getModuleId());
        dto.setRequestId(tx.getRequestId());
        dto.setAction(tx.getAction());
        dto.setStatus(tx.getStatus());
        dto.setRemarks(tx.getRemarks());
        dto.setParkReason(tx.getParkReason());
        dto.setCallValue(tx.getCallValue());
        dto.setJobStatus(tx.getJobStatus());

        dto.setCurrentRole(tx.getCurrentRole());
        dto.setNextRole(tx.getNextRole());
        dto.setShift(tx.getShift());

        dto.setVendorCode(tx.getVendorCode());
        dto.setPlantId(tx.getPlantId());
        dto.setPoiCode(tx.getPoiCode());

        dto.setAssignedToUser(tx.getAssignedToUser());

        dto.setCreatedBy(tx.getCreatedBy());
        dto.setModifiedBy(tx.getModifiedBy());

        dto.setCreatedDate(tx.getCreatedDate());
        dto.setUpdatedDate(tx.getUpdatedDate());

        dto.setRio(tx.getRio());

        // Fetch users who can access this POI
        List<SleeperPoiIeMapping> mappings = null;
        String vendorId = null;

        List<Integer> userIds = new ArrayList<>();
        String mappingCacheKey = "ieMap_" + (tx.getPoiCode() != null ? tx.getPoiCode() : "") + "_" + (tx.getPlantId() != null ? tx.getPlantId() : "") + "_" + tx.getWorkflowId();
        if (cache.containsKey(mappingCacheKey)) {
            mappings = (List<SleeperPoiIeMapping>) cache.get(mappingCacheKey);
        } else {
            if (tx.getWorkflowId().equals(2L)) {
                mappings = poiIeMappingRepository
                        .findByPoiCodeAndPlantIdAndIeType(
                                tx.getPoiCode(),
                                tx.getPlantId(),
                                "Main IE");
            } else {
                if ("Vendor".equalsIgnoreCase(tx.getNextRole())) {
                    vendorId = sleeperPincodePoIMappingRepository
                            .findVendorCodeByPoiCode(tx.getPoiCode())
                            .orElse(null);
                } else {
                    mappings = poiIeMappingRepository
                            .findByPoiCodeAndPlantId(
                                    tx.getPoiCode(),
                                    tx.getPlantId());
                }
            }
            cache.put(mappingCacheKey, mappings);
        }

        if (mappings != null && !mappings.isEmpty()) {
            userIds = mappings.stream()
                    .map(SleeperPoiIeMapping::getIeUserId)
                    .toList();

            // Pending for Main IE and NOT yet assigned: fall back to the plant's mapped Main IE.
            // A call already assigned (e.g. after a call-desk reassign) keeps the IE on its latest transaction.
            if ("Main IE".equalsIgnoreCase(tx.getNextRole()) && dto.getAssignedToUser() == null) {
                Integer mainIe = mappings.stream()
                        .filter(m -> m.getIeUserId() != null)
                        .filter(m -> "MAIN_IE".equals(RioUtil.normalizeIeRole(m.getIeType())))
                        .map(SleeperPoiIeMapping::getIeUserId)
                        .findFirst()
                        .orElse(null);
                if (mainIe != null) dto.setAssignedToUser(Long.valueOf(mainIe));
            }
        }
        if (vendorId != null) {
            dto.setAssignedToUser(Long.valueOf(vendorId));
        }

        dto.setAccessibleUserIds(userIds);

        // 1. Enrich PO & Inspection Call details for Sleeper Calls
        if (tx.getRequestId() != null) {
            String callKey = "call_" + tx.getRequestId();
            com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall call = null;
            if (cache.containsKey(callKey)) {
                call = (com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall) cache.get(callKey);
            } else {
                call = sleeperInspectionCallRepository.findByCallNo(tx.getRequestId()).orElse(null);
                cache.put(callKey, call);
            }

            if (call != null) {
                if ((dto.getPlantId() == null || dto.getPlantId().trim().isEmpty()) && call.getPlantId() != null) {
                    dto.setPlantId(call.getPlantId());
                }
                dto.setPoNo(call.getPoNo());
                dto.setPoSr(call.getSrNo());
                // Quantities are decimal: RMT calls can carry fractional offered / accepted / rejected qty.
                BigDecimal finalOffered = SleeperQtyUtil.toQty(call.getTotalOffered());
                BigDecimal finalAccepted = null;
                BigDecimal finalRejected = SleeperQtyUtil.toQty(call.getTotalRejected());
                // call.totalOffered is already the PASSED count; only an IE header's qty_offered_now includes rejections.
                boolean offeredIncludesRejected = false;

                try {
                    List<java.util.Map<String, Object>> fchList = jdbcTemplate.queryForList(
                        "SELECT qty_offered_now, accepted_qty, rejected_qty FROM final_call_inspection_header WHERE call_no = ? ORDER BY id DESC LIMIT 1",
                        call.getCallNo()
                    );
                    if (fchList != null && !fchList.isEmpty()) {
                        java.util.Map<String, Object> fch = fchList.get(0);
                        Object qOff = fch.get("qty_offered_now");
                        Object qAcc = fch.get("accepted_qty");
                        Object qRej = fch.get("rejected_qty");
                        if (SleeperQtyUtil.isPositive(SleeperQtyUtil.toQty(qOff))) {
                            finalOffered = SleeperQtyUtil.toQty(qOff);
                            offeredIncludesRejected = true;
                        }
                        if (qAcc != null) {
                            finalAccepted = SleeperQtyUtil.toQty(qAcc);
                        }
                        if (qRej != null) {
                            finalRejected = SleeperQtyUtil.toQty(qRej);
                        }
                    }
                } catch (Exception ignored) {}

                String sType = call.getSleeperType() != null ? call.getSleeperType().toUpperCase() : "";
                boolean isTurnoutOrSet = sType.contains("TURNOUT") 
                        || sType.contains("SET") 
                        || sType.contains("RT-8838") 
                        || sType.contains("RT-6068")
                        || sType.contains("RT-4865")
                        || sType.contains("RT-9790")
                        || sType.contains("RT-4218")
                        || sType.contains("POINTS")
                        || sType.contains("CROSSING");

                // Set/Turnout: the call's total_offered is the vendor's offered SETS; always show it.
                if (isTurnoutOrSet && call.getTotalOffered() != null && call.getTotalOffered().signum() > 0) {
                    finalOffered = SleeperQtyUtil.toQty(call.getTotalOffered());
                }

                if (finalAccepted == null && finalOffered != null) {
                    finalAccepted = offeredIncludesRejected
                            ? SleeperQtyUtil.acceptedOf(finalOffered, finalRejected)
                            : finalOffered;
                }

                dto.setOfferedQty(finalOffered != null ? finalOffered : SleeperQtyUtil.orZero(dto.getOfferedQty()));
                dto.setAcceptedQty(finalAccepted != null ? finalAccepted : SleeperQtyUtil.orZero(dto.getAcceptedQty()));
                
                // Lookup certificate details: Primary from sleeper_final_ic_edit
                String editKey = "final_ic_edit_" + tx.getRequestId();
                Object[] editRow = cache.containsKey(editKey) ? (Object[]) cache.get(editKey) : null;
                if (editRow == null && jdbcTemplate != null && tx.getRequestId() != null) {
                    try {
                        List<java.util.Map<String, Object>> sfRows = jdbcTemplate.queryForList(
                            "SELECT ic_number, created_at FROM sleeper_final_ic_edit WHERE ic_number = ? OR ic_number LIKE ? OR ic_number LIKE ? ORDER BY id DESC LIMIT 1",
                            tx.getRequestId(), "%/" + tx.getRequestId() + "/%", "%" + tx.getRequestId() + "%"
                        );
                        if (sfRows != null && !sfRows.isEmpty()) {
                            Object certNo = sfRows.get(0).get("ic_number");
                            Object crAt = sfRows.get(0).get("created_at");
                            String icNum = (certNo != null && !certNo.toString().isBlank()) ? certNo.toString().trim() : null;
                            java.time.LocalDate ld = null;
                            if (crAt instanceof java.time.LocalDateTime) {
                                ld = ((java.time.LocalDateTime) crAt).toLocalDate();
                            } else if (crAt instanceof java.sql.Timestamp) {
                                ld = ((java.sql.Timestamp) crAt).toLocalDateTime().toLocalDate();
                            } else if (crAt instanceof java.sql.Date) {
                                ld = ((java.sql.Date) crAt).toLocalDate();
                            } else if (crAt != null) {
                                String s = crAt.toString().trim();
                                if (s.length() >= 10) {
                                    try { ld = java.time.LocalDate.parse(s.substring(0, 10)); } catch (Exception ignored) {}
                                }
                            }
                            if (icNum != null) {
                                editRow = new Object[]{icNum, ld};
                                cache.put(editKey, editRow);
                            }
                        }
                    } catch (Exception ignored) {}
                }

                if (editRow != null && editRow[0] != null) {
                    dto.setIcNo((String) editRow[0]);
                    dto.setIcDate((java.time.LocalDate) editRow[1]);
                } else {
                    String certKey = "cert_" + tx.getRequestId();
                    SleeperInspectionCompleteDetails certDetails = null;
                    if (cache.containsKey(certKey)) {
                        certDetails = (SleeperInspectionCompleteDetails) cache.get(certKey);
                    } else if (sleeperInspectionCompleteDetailsRepository != null) {
                        certDetails = sleeperInspectionCompleteDetailsRepository.findFirstByCallNoOrderByCreatedOnDesc(tx.getRequestId()).orElse(null);
                        cache.put(certKey, certDetails);
                    }

                    if (certDetails != null && certDetails.getCertificateNo() != null && !certDetails.getCertificateNo().trim().isEmpty()) {
                        dto.setIcNo(certDetails.getCertificateNo().trim());
                        if (certDetails.getCreatedOn() != null) {
                            dto.setIcDate(certDetails.getCreatedOn().toLocalDate());
                        } else {
                            dto.setIcDate(tx.getUpdatedDate() != null ? tx.getUpdatedDate().toLocalDate() : (tx.getCreatedDate() != null ? tx.getCreatedDate().toLocalDate() : null));
                        }
                    } else {
                        dto.setIcNo("N/" + tx.getRequestId() + "/ARV");
                        dto.setIcDate(tx.getUpdatedDate() != null ? tx.getUpdatedDate().toLocalDate() : (tx.getCreatedDate() != null ? tx.getCreatedDate().toLocalDate() : null));
                    }
                }

                String uom = null;
                String uomKey = "uom_" + (call.getPoNo() != null ? call.getPoNo().trim() : "") + "_" + (call.getSrNo() != null ? call.getSrNo().trim() : "");
                if (cache.containsKey(uomKey) && cache.get(uomKey) != null) {
                    uom = (String) cache.get(uomKey);
                } else {
                    try {
                        if (call.getPoNo() != null) {
                            List<String> uomList = jdbcTemplate.query(
                                "SELECT pi.uom FROM po_item pi JOIN po_header ph ON pi.po_header_id = ph.id WHERE ph.po_no = ? AND (pi.item_sr_no = ? OR pi.po_sr_no = ?) LIMIT 1",
                                (rs, rowNum) -> rs.getString("uom"),
                                call.getPoNo(), call.getSrNo(), call.getSrNo()
                            );
                            if (uomList != null && !uomList.isEmpty() && uomList.get(0) != null && !uomList.get(0).isBlank()) {
                                uom = uomList.get(0).trim();
                            }
                        }
                    } catch (Exception ignored) {}
                    if (uom != null) {
                        cache.put(uomKey, uom);
                    }
                }

                if (uom == null || uom.isBlank()) {
                    String st = call.getSleeperType() != null ? call.getSleeperType().toUpperCase() : "";
                    if (st.contains("SET") || st.contains("PNC") || st.contains("TURNOUT") || st.contains("4218") || st.contains("4865") || st.contains("9790") || st.contains("4732") || st.contains("DERAIL")) {
                        uom = "Set";
                    } else {
                        uom = "Nos.";
                    }
                }
                dto.setUom(uom);
                dto.setDesiredInspectionDate(call.getDesiredInspectionDate());
                dto.setCallDate(call.getCreatedAt() != null ? call.getCreatedAt() : tx.getCreatedDate());
                dto.setStageOfInspection("Final");
                dto.setProductType("Sleeper");
                if (call.getSleeperType() != null && !call.getSleeperType().trim().isEmpty()) {
                    dto.setSleeperType(call.getSleeperType().trim());
                }

                // PO Header lookup
                String rlyShort = null;
                String rawPoNo = call.getPoNo();
                if (call.getPoNo() != null) {
                    String poKey = "poHeader_" + call.getPoNo();
                    PoHeader poHeader = null;
                    if (cache.containsKey(poKey)) {
                        poHeader = (PoHeader) cache.get(poKey);
                    } else {
                        poHeader = poHeaderRepository.findByPoNo(call.getPoNo()).orElse(null);
                        cache.put(poKey, poHeader);
                    }

                    if (poHeader != null) {
                        rlyShort = poHeader.getRlyShortName();
                        dto.setRlyShortName(rlyShort);

                        // Resolve plant RIO for Sleeper Case No.
                        String plantRio = tx.getRio();
                        if (plantRio == null || plantRio.trim().isEmpty()) {
                            String pId = tx.getPlantId() != null ? tx.getPlantId() : call.getPlantId();
                            if (pId != null && !pId.trim().isEmpty()) {
                                String vpKey = "vpList_" + pId.trim();
                                List<com.sarthi.Sleeper.entity.VendorPlant> vpList = null;
                                if (cache.containsKey(vpKey)) {
                                    vpList = (List<com.sarthi.Sleeper.entity.VendorPlant>) cache.get(vpKey);
                                } else {
                                    vpList = vendorPlantRepository.findMatchingPlants(pId.trim());
                                    cache.put(vpKey, vpList);
                                }

                                if (vpList != null && !vpList.isEmpty()) {
                                    for (com.sarthi.Sleeper.entity.VendorPlant vp : vpList) {
                                        if (vp.getRio() != null && !vp.getRio().trim().isEmpty()) {
                                            plantRio = vp.getRio().trim();
                                            break;
                                        }
                                    }
                                }
                            }
                        }

                        dto.setCaseNo(resolveSleeperCaseNo(poHeader.getCaseNo(), plantRio));
                        if (dto.getRio() == null && plantRio != null) {
                            dto.setRio(plantRio);
                        }

                        if (dto.getVendorName() == null) {
                            dto.setVendorName(poHeader.getVendorDetails());
                        }
                    }
                }

                // Format RLY / PO / SR NO (e.g. NCR / 08241015101234 / 001)
                StringBuilder rlyPoSrBuilder = new StringBuilder();
                if (rlyShort != null && !rlyShort.trim().isEmpty()) {
                    rlyPoSrBuilder.append(rlyShort.trim());
                }
                if (call.getPoNo() != null && !call.getPoNo().trim().isEmpty()) {
                    if (rlyPoSrBuilder.length() > 0) rlyPoSrBuilder.append(" / ");
                    rlyPoSrBuilder.append(call.getPoNo().trim());
                }
                if (call.getSrNo() != null && !call.getSrNo().trim().isEmpty()) {
                    if (rlyPoSrBuilder.length() > 0) rlyPoSrBuilder.append(" / ");
                    rlyPoSrBuilder.append(call.getSrNo().trim());
                }
                dto.setRlyPoSrNo(rlyPoSrBuilder.length() > 0 ? rlyPoSrBuilder.toString() : (rawPoNo != null ? rawPoNo : "-"));

                // PO Item lookup for DP Date and Ext DP Date
                if (call.getPoNo() != null && call.getSrNo() != null) {
                    String itemKey = "poItem_" + call.getPoNo() + "_" + call.getSrNo();
                    PoItem item = null;
                    if (cache.containsKey(itemKey)) {
                        item = (PoItem) cache.get(itemKey);
                    } else {
                        item = poItemRepository.findByPoHeader_PoNoAndItemSrNo(call.getPoNo(), call.getSrNo()).orElse(null);
                        cache.put(itemKey, item);
                    }

                    if (item != null) {
                        if (item.getDeliveryDate() != null) {
                            dto.setDpDate(item.getDeliveryDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
                        }
                        if (item.getExtendedDeliveryDate() != null) {
                            dto.setExtDpDate(item.getExtendedDeliveryDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
                        }
                    }
                }
            }

            // Schedule Date lookup
            try {
                String schedKey = "sched_" + tx.getRequestId();
                com.sarthi.Sleeper.entity.FInalCall.SleeperSchedule sched = null;
                if (cache.containsKey(schedKey)) {
                    sched = (com.sarthi.Sleeper.entity.FInalCall.SleeperSchedule) cache.get(schedKey);
                } else {
                    sched = sleeperScheduleRepository.findByCallNo(tx.getRequestId()).orElse(null);
                    cache.put(schedKey, sched);
                }
                if (sched != null) {
                    dto.setScheduleDate(sched.getScheduleDate());
                }
            } catch (Exception e) {
                log.warn("Error fetching sleeper schedule for call {}: {}", tx.getRequestId(), e.getMessage());
            }
        }

        // 2. Vendor Name & Place of Inspection from vendor_plant
        if (tx.getPlantId() != null && !tx.getPlantId().trim().isEmpty()) {
            String vpKey = "vpList_" + tx.getPlantId().trim();
            List<com.sarthi.Sleeper.entity.VendorPlant> vpList = null;
            if (cache.containsKey(vpKey)) {
                vpList = (List<com.sarthi.Sleeper.entity.VendorPlant>) cache.get(vpKey);
            } else {
                vpList = vendorPlantRepository.findMatchingPlants(tx.getPlantId().trim());
                cache.put(vpKey, vpList);
            }

            if (vpList != null && !vpList.isEmpty()) {
                com.sarthi.Sleeper.entity.VendorPlant vp = vpList.get(0);
                if (dto.getVendorName() == null && vp.getCompanyName() != null) {
                    dto.setVendorName(vp.getCompanyName());
                }
                if (vp.getPlantName() != null) {
                    dto.setPlaceOfInspection(vp.getPlantName() + (tx.getPoiCode() != null ? " (" + tx.getPoiCode() + ")" : ""));
                }
            }
        }
        if (dto.getPlaceOfInspection() == null && tx.getPoiCode() != null) {
            dto.setPlaceOfInspection(tx.getPoiCode());
        }

        // 3. Assigned IE Name
        if (dto.getAssignedToUser() != null) {
            String userKey = "user_" + dto.getAssignedToUser();
            UserMaster user = null;
            if (cache.containsKey(userKey)) {
                user = (UserMaster) cache.get(userKey);
            } else {
                user = userMasterRepository.findById(dto.getAssignedToUser().intValue()).orElse(null);
                cache.put(userKey, user);
            }

            if (user != null) {
                dto.setAssignedToUserName(user.getFullName());
                dto.setIeName(user.getFullName());
                dto.setAssignedToUserEmployeeCode(user.getEmployeeCode());
            }
        } else {
            // If call is not yet assigned (e.g. at RIO Help Desk), fetch mapped Main IE for that plant
            List<SleeperPoiIeMapping> ieMaps = null;
            if (tx.getPoiCode() != null && tx.getPlantId() != null) {
                String ieKey1 = "ieMapMain_" + tx.getPoiCode() + "_" + tx.getPlantId();
                if (cache.containsKey(ieKey1)) {
                    ieMaps = (List<SleeperPoiIeMapping>) cache.get(ieKey1);
                } else {
                    ieMaps = poiIeMappingRepository.findByPoiCodeAndPlantIdAndIeType(tx.getPoiCode(), tx.getPlantId(), "Main IE");
                    if (ieMaps == null || ieMaps.isEmpty()) {
                        ieMaps = poiIeMappingRepository.findByPoiCodeAndPlantIdAndIeType(tx.getPoiCode(), tx.getPlantId(), "MAIN_IE");
                    }
                    cache.put(ieKey1, ieMaps);
                }
            }
            if ((ieMaps == null || ieMaps.isEmpty()) && tx.getPlantId() != null) {
                String ieKey2 = "ieMapPlant_" + tx.getPlantId();
                if (cache.containsKey(ieKey2)) {
                    ieMaps = (List<SleeperPoiIeMapping>) cache.get(ieKey2);
                } else {
                    ieMaps = poiIeMappingRepository.findByPlantIdAndIeType(tx.getPlantId(), "Main IE");
                    if (ieMaps == null || ieMaps.isEmpty()) {
                        ieMaps = poiIeMappingRepository.findByPlantIdAndIeType(tx.getPlantId(), "MAIN_IE");
                    }
                    cache.put(ieKey2, ieMaps);
                }
            }
            if (ieMaps != null && !ieMaps.isEmpty()) {
                Integer mappedIeId = ieMaps.get(0).getIeUserId();
                String userKey = "user_" + mappedIeId;
                UserMaster user = null;
                if (cache.containsKey(userKey)) {
                    user = (UserMaster) cache.get(userKey);
                } else {
                    user = userMasterRepository.findById(mappedIeId).orElse(null);
                    cache.put(userKey, user);
                }
                if (user != null) {
                    dto.setAssignedToUserName(user.getFullName());
                    dto.setIeName(user.getFullName());
                    dto.setAssignedToUserEmployeeCode(user.getEmployeeCode());
                }
            }
        }

        return dto;
    }

    /*
     * @Override
     * public SleeperWorkflowTransactionDto performTransitionAction(
     * SleeperTransitionActionReqDto req) {
     * 
     * SleeperWorkflowTransaction current = repository
     * .findById(req.getWorkflowTransitionId())
     * .orElseThrow(() -> new BusinessException(
     * new ErrorDetails(
     * AppConstant.ERROR_CODE_RESOURCE,
     * AppConstant.ERROR_TYPE_CODE_RESOURCE,
     * AppConstant.ERROR_TYPE_VALIDATION,
     * "Workflow transition not found"
     * )
     * ));
     * 
     * // Validate next role
     * // validateNextRole(req.getActionBy(), current.getNextRole());
     * 
     * validateUserForPoi(current.getPoiCode(), req.getActionBy());
     * String status = determineStatus(req.getAction());
     * 
     * SleeperWorkflowTransaction tx = new SleeperWorkflowTransaction();
     * 
     * tx.setRequestId(req.getRequestId());
     * tx.setModuleId(req.getModuleId());
     * tx.setWorkflowId(current.getWorkflowId());
     * 
     * tx.setAction(req.getAction());
     * tx.setStatus(status);
     * tx.setRemarks(req.getRemarks());
     * 
     * tx.setShift(current.getShift());
     * 
     * tx.setPoiCode(current.getPoiCode());
     * 
     * if(req.getAction().equals("REQUEST_BACK")) {
     * tx.setCurrentRole("IE");
     * tx.setNextRole("Vendor");
     * }
     * else if(req.getAction().equals("RESUBMIT")){
     * tx.setCurrentRole("Vendor");
     * tx.setNextRole("IE");
     * }
     * else{
     * tx.setCurrentRole("IE");
     * }
     * tx.setAssignedToUser(req.getActionBy());
     * 
     * tx.setCreatedBy(current.getCreatedBy());
     * tx.setModifiedBy(req.getActionBy());
     * tx.setCreatedDate(LocalDateTime.now());
     * 
     * SleeperWorkflowTransaction saved = repository.save(tx);
     * 
     * return mapToResponse(saved);
     * }
     * 
     */
    private SleeperWorkflowTransaction resolveCurrentTransaction(SleeperTransitionActionReqDto req) {
        if (req.getWorkflowTransitionId() != null && req.getWorkflowTransitionId() > 0) {
            java.util.Optional<SleeperWorkflowTransaction> opt = repository.findById(req.getWorkflowTransitionId());
            if (opt.isPresent()) {
                return opt.get();
            }
        }
        if (req.getRequestId() != null && !req.getRequestId().trim().isEmpty()) {
            List<SleeperWorkflowTransaction> txList = repository.findByRequestIdOrderByWorkflowTransitionIdDesc(req.getRequestId().trim());
            if (txList != null && !txList.isEmpty()) {
                return txList.get(0);
            }
        }
        return null;
    }

    /** True when the vendor has withdrawn the call (call row WITHDRAWN or latest workflow row WITHDRAW). */
    private boolean isWithdrawnCall(String requestId) {
        if (requestId == null || requestId.trim().isEmpty()) {
            return false;
        }
        String callNo = requestId.trim();
        if (sleeperInspectionCallRepository != null) {
            Optional<com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall> callOpt =
                    sleeperInspectionCallRepository.findByCallNo(callNo);
            if (callOpt.isPresent() && callOpt.get().getStatus() != null
                    && callOpt.get().getStatus().trim().toUpperCase().contains(AppConstant.WITHDRAW_TYPE)) {
                return true;
            }
        }
        SleeperWorkflowTransaction latest = repository.findFirstByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
        if (latest == null) {
            return false;
        }
        for (String value : new String[]{latest.getStatus(), latest.getAction(), latest.getJobStatus()}) {
            if (value != null && value.trim().toUpperCase().contains(AppConstant.WITHDRAW_TYPE)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public SleeperWorkflowTransactionDto performTransitionAction(
            SleeperTransitionActionReqDto req) {

        final SleeperWorkflowTransaction current = resolveCurrentTransaction(req);
        if (current == null) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Workflow transition not found"));
        }

        if ("UNLOCK".equalsIgnoreCase(req.getAction())) {
            // Final IC batch lock: a production batch cannot be unlocked once its Final IC is issued
            if (productionBatchIcLockService.isProductionDeclarationModule(current.getModuleId())
                    && current.getRequestId() != null
                    && current.getRequestId().trim().matches("\\d+")) {
                productionBatchIcLockService.assertEditable(Long.valueOf(current.getRequestId().trim()));
            }

            repository.deleteById(req.getWorkflowTransitionId());

            List<SleeperWorkflowTransaction> existingTxs = repository.findByRequestIdOrderByCreatedDateAsc(req.getRequestId());
            boolean hasRemaining = existingTxs.stream()
                    .anyMatch(t -> t.getModuleId() != null && t.getModuleId().equals(req.getModuleId()) 
                                   && !t.getWorkflowTransitionId().equals(current.getWorkflowTransitionId()));

            if (!hasRemaining) {
                SleeperWorkflowTransaction newTx = new SleeperWorkflowTransaction();
                newTx.setRequestId(req.getRequestId());
                newTx.setModuleId(req.getModuleId());
                newTx.setWorkflowId(current.getWorkflowId() != null ? current.getWorkflowId() : 1L);
                newTx.setVendorCode(current.getVendorCode());
                newTx.setPlantId(current.getPlantId());
                newTx.setPoiCode(current.getPoiCode());
                newTx.setCurrentRole("Vendor");
                newTx.setNextRole("IE");
                newTx.setAction(AppConstant.CREATED_TYPE);
                newTx.setStatus(AppConstant.CREATED_TYPE);
                newTx.setCreatedBy(current.getCreatedBy());
                newTx.setCreatedDate(LocalDateTime.now());
                repository.save(newTx);
            }

            return mapToResponse(current);
        }

        if (shouldValidateSleeperIeRio(current, req.getAction())) {
            String targetCallNo = (req.getRequestId() != null && !req.getRequestId().trim().isEmpty())
                    ? req.getRequestId().trim() : current.getRequestId();
            validateSleeperIeCaseRioAccess(req.getActionBy(), targetCallNo, current);
        }

        if (current.getWorkflowId() == 1 && "IE".equalsIgnoreCase(current.getNextRole())) {
            // validateUserForPoi(current.getPoiCode(), req.getActionBy());
            validateUserForPoi(current.getPoiCode(), current.getPlantId(), req.getActionBy(), current.getAssignedToUser());
        } else if (current.getWorkflowId() == 2
                && "RIO Help Desk".equalsIgnoreCase(current.getNextRole())) {

            // Get employee code from user_master
            String employeeCode = userMasterRepository
                    .findEmployeeCodeByUserId(Math.toIntExact(req.getActionBy()));

            if (employeeCode == null) {
                throw new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Employee code not found for user"));
            }

            // Validate RIO mapping
            boolean exists = rioUserRepository.existsByRioAndEmployeeCode(current.getRio(), employeeCode);

            if (!exists) {
                throw new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "User is not mapped to this RIO"));
            }
        } else if (current.getWorkflowId() == 2
                && "Main IE".equalsIgnoreCase(current.getNextRole())) {

            /*
             * boolean exists = poiIeMappingRepository
             * .existsByPoiCodeAndIeUserIdAndIeType(
             * current.getPoiCode(),
             * Math.toIntExact(req.getActionBy()),
             * "Main IE");
             */

            boolean exists = (current.getAssignedToUser() != null && current.getAssignedToUser().equals(req.getActionBy()))
                    || poiIeMappingRepository
                    .existsByPoiCodeAndPlantIdAndIeUserIdAndIeType(
                            current.getPoiCode(),
                            current.getPlantId(),
                            Math.toIntExact(req.getActionBy()),
                            "Main IE");

            if (!exists) {
                int userId = Math.toIntExact(req.getActionBy());
                String cleanPlant = current.getPlantId() != null ? current.getPlantId().replaceAll("^[:\\s]+", "").trim() : "";
                exists = poiIeMappingRepository.existsByPoiCodeAndPlantIdAndIeUserId(current.getPoiCode(), current.getPlantId(), userId)
                        || (!cleanPlant.isEmpty() && (poiIeMappingRepository.existsByPoiCodeAndPlantIdAndIeUserId(current.getPoiCode(), cleanPlant, userId) || poiIeMappingRepository.existsByPoiCodeAndPlantIdAndIeUserId(current.getPoiCode(), ":" + cleanPlant, userId)))
                        || (current.getPlantId() != null && poiIeMappingRepository.findByPlantId(current.getPlantId()).stream().anyMatch(m -> m.getIeUserId() != null && m.getIeUserId().equals(userId)))
                        || (!cleanPlant.isEmpty() && poiIeMappingRepository.findByPlantId(cleanPlant).stream().anyMatch(m -> m.getIeUserId() != null && m.getIeUserId().equals(userId)))
                        || (!cleanPlant.isEmpty() && poiIeMappingRepository.findByPlantId(":" + cleanPlant).stream().anyMatch(m -> m.getIeUserId() != null && m.getIeUserId().equals(userId)));
            }

            if (!exists) {
                int userId = Math.toIntExact(req.getActionBy());
                List<SleeperPoiIeMapping> userMappings = poiIeMappingRepository.findByIeUserId(userId);
                if (userMappings != null && !userMappings.isEmpty()) {
                    exists = userMappings.stream().anyMatch(m -> isPlantMatch(m.getPlantId(), current.getPlantId()));
                }
            }

            if (!exists) {
                if (req.getAction().equalsIgnoreCase("IC_GENERATION")
                        || req.getAction().equalsIgnoreCase("GENERATE_IC")
                        || req.getAction().equalsIgnoreCase("DSC_SIGN_IC")
                        || req.getAction().equalsIgnoreCase("IC_ISSUE")) {
                    log.warn("Main IE POI/Plant validation bypass for action: {} on request: {} by user: {}",
                            req.getAction(), req.getRequestId(), req.getActionBy());
                } else {
                    throw new BusinessException(
                            new ErrorDetails(
                                    AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "User is not mapped as Main IE for this POI / Plant"));
                }
            }
        }
        String status = null;

        if (current.getWorkflowId() == 1) {
            status = determineStatus(req.getAction());
        }

        SleeperWorkflowTransaction tx = new SleeperWorkflowTransaction();

        tx.setRequestId(req.getRequestId() != null && !req.getRequestId().trim().isEmpty() ? req.getRequestId().trim() : current.getRequestId());
        tx.setModuleId((req.getModuleId() != null && req.getModuleId() > 0) ? req.getModuleId() : current.getModuleId());
        tx.setWorkflowId(current.getWorkflowId());

        tx.setAction(req.getAction());
        tx.setStatus(status);
        tx.setRemarks(req.getRemarks());

        tx.setShift(current.getShift());
        tx.setPoiCode(current.getPoiCode());
        tx.setPlantId(current.getPlantId());
        tx.setVendorCode(current.getVendorCode());
        tx.setRio(current.getRio());

        // Workflow 2 → Special actions handling
        if (req.getAction().equalsIgnoreCase("CANCEL")
                || req.getAction().equalsIgnoreCase("CANCEL_CALL")
                || req.getAction().equalsIgnoreCase("CANCELLED")
                || (req.getAction().equalsIgnoreCase("VERIFY_MATERIAL_AVAILABILITY") && "NO".equalsIgnoreCase(req.getMaterialAvailable()))) {

            tx.setCurrentRole(current.getNextRole() != null ? current.getNextRole() : current.getCurrentRole());
            tx.setNextRole(null);
            tx.setStatus("CANCELLED");
            tx.setJobStatus("CANCELLED");
            tx.setAction("CANCEL");

            String cancelRemarks = req.getRemarks() != null && !req.getRemarks().isEmpty()
                    ? req.getRemarks()
                    : (req.getCancellationDescription() != null ? req.getCancellationDescription() : "Call Cancelled");
            tx.setRemarks(cancelRemarks);

            // 1. Update sleeper_inspection_call status to CANCELLED
            try {
                if (sleeperInspectionCallRepository != null) {
                    Optional<SleeperInspectionCall> icOpt = sleeperInspectionCallRepository.findByCallNo(req.getRequestId());
                    if (icOpt.isPresent()) {
                        SleeperInspectionCall ic = icOpt.get();
                        ic.setStatus("CANCELLED");
                        sleeperInspectionCallRepository.save(ic);
                    }
                }
            } catch (Exception ex) {
                System.err.println("⚠️ Could not update SleeperInspectionCall status: " + ex.getMessage());
            }

            // 2. Save to sleeper_call_cancellation_details
            try {
                if (sleeperCallCancellationDetailRepository != null) {
                    String dynamicVendorCode = req.getVendorCode();
                    if (dynamicVendorCode == null || dynamicVendorCode.isEmpty()) {
                        dynamicVendorCode = current.getVendorCode() != null ? current.getVendorCode() : "";
                    }

                    String creatorId = req.getActionBy() != null ? String.valueOf(req.getActionBy()) :
                                      (req.getUpdatedBy() != null ? req.getUpdatedBy() : null);

                    SleeperCallCancellationDetail cancellationDetail = new SleeperCallCancellationDetail();
                    cancellationDetail.setCallNumber(req.getRequestId());
                    cancellationDetail.setVendorCode(dynamicVendorCode);
                    cancellationDetail.setCancellationBasis(req.getCancellationBasis() != null ? req.getCancellationBasis() : "NON_CHARGEABLE");
                    cancellationDetail.setVisitStatus(req.getVisitStatus());
                    
                    String reasonsStr = req.getReasons();
                    if (reasonsStr == null && req.getCancellationReasons() != null) {
                        reasonsStr = String.join("; ", req.getCancellationReasons());
                    }
                    if (reasonsStr == null) {
                        reasonsStr = cancelRemarks;
                    }
                    cancellationDetail.setReasons(reasonsStr);
                    cancellationDetail.setCancellationDescription(req.getCancellationDescription() != null ? req.getCancellationDescription() : cancelRemarks);
                    cancellationDetail.setMaterialValue(req.getMaterialValue());
                    cancellationDetail.setPercentage(req.getPercentage() != null ? req.getPercentage() : req.getCancellationPercentage());
                    cancellationDetail.setCalculatedCharges(req.getCalculatedCharges());
                    cancellationDetail.setMaximumCap(req.getMaximumCap());
                    cancellationDetail.setFinalCancellationCharges(req.getFinalCancellationCharges() != null ? req.getFinalCancellationCharges() : BigDecimal.ZERO);
                    cancellationDetail.setDocumentName(req.getDocumentName());
                    cancellationDetail.setActionBy(req.getActionBy() != null ? req.getActionBy() : 0L);
                    cancellationDetail.setCreatedBy(creatorId);
                    cancellationDetail.setUpdatedBy(creatorId);

                    sleeperCallCancellationDetailRepository.save(cancellationDetail);

                    if (sleeperVendorFinancialLiabilityRepository != null && !"NON_CHARGEABLE".equalsIgnoreCase(cancellationDetail.getCancellationBasis())) {
                        SleeperVendorFinancialLiability liability = new SleeperVendorFinancialLiability();
                        liability.setCallNumber(cancellationDetail.getCallNumber());
                        liability.setVendorCode(cancellationDetail.getVendorCode());
                        liability.setLiabilityType("CANCELLATION_CHARGES");
                        BigDecimal chargeAmt = cancellationDetail.getFinalCancellationCharges() != null ?
                                cancellationDetail.getFinalCancellationCharges() : BigDecimal.ZERO;
                        // Add 18% GST
                        BigDecimal totalWithGst = chargeAmt.multiply(BigDecimal.valueOf(1.18)).setScale(2, java.math.RoundingMode.HALF_UP);
                        liability.setAmount(totalWithGst);
                        liability.setPaymentStatus("PENDING");
                        sleeperVendorFinancialLiabilityRepository.save(liability);
                    }
                }
            } catch (Exception ex) {
                System.err.println("⚠️ Failed to persist SleeperCallCancellationDetail / SleeperVendorFinancialLiability: " + ex.getMessage());
            }

            tx.setCreatedBy(current.getCreatedBy());
            tx.setModifiedBy(req.getActionBy());
            tx.setCreatedDate(LocalDateTime.now());
            tx.setUpdatedDate(LocalDateTime.now());

            SleeperWorkflowTransaction saved = repository.save(tx);
            return mapToResponse(saved);
        } else if (req.getAction().equalsIgnoreCase("IC_ISSUE")) {
            tx.setCurrentRole(current.getNextRole() != null ? current.getNextRole() : current.getCurrentRole());
            tx.setNextRole(current.getNextRole() != null ? current.getNextRole() : "Main IE");
            tx.setStatus(AppConstant.PENDING_TYPE);
            tx.setJobStatus("IC_ISSUE");
        } else if (req.getAction().equalsIgnoreCase("IC_GENERATION")
                || req.getAction().equalsIgnoreCase("GENERATE_IC")
                || req.getAction().equalsIgnoreCase("DSC_SIGN_IC")) {
            // IC generated by e-sign: its Book No + Set No must have passed IBS verification
            if (!req.getAction().equalsIgnoreCase("DSC_SIGN_IC")) {
                try {
                    bookSetGuard.requireVerified(req.getBookNo(), req.getSetNo());
                } catch (com.sarthi.bookset.BookSetNotVerifiedException e) {
                    throw new BusinessException(new ErrorDetails(
                            AppConstant.ERROR_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            e.getMessage()));
                }
            }

            tx.setCurrentRole(current.getNextRole() != null ? current.getNextRole() : current.getCurrentRole());
            tx.setNextRole(null); // Keep it in a terminal state
            tx.setStatus(AppConstant.COMPLETED_TYPE);
            tx.setJobStatus("IC_GENERATION");
            
        } else if (req.getAction().equalsIgnoreCase("SEND_CALL_TO_IBS")
                || req.getAction().equalsIgnoreCase("SEND CALL TO IBS")
                || req.getAction().equalsIgnoreCase("CLOSED")) {

            // A call withdrawn by the vendor must never be sent to IBS / closed.
            if (isWithdrawnCall(req.getRequestId())) {
                throw new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Call " + req.getRequestId() + " has been withdrawn by the vendor and cannot be sent to IBS."));
            }

            tx.setCurrentRole(current.getNextRole() != null ? current.getNextRole() : current.getCurrentRole());
            tx.setNextRole(null);
            tx.setStatus("SEND_CALL_TO_IBS");
            tx.setJobStatus("CLOSED");
            tx.setAction("SEND_CALL_TO_IBS");

            try {
                if (sleeperInspectionCallRepository != null) {
                    Optional<com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall> icOpt = sleeperInspectionCallRepository.findByCallNo(req.getRequestId());
                    if (icOpt.isPresent()) {
                        com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall ic = icOpt.get();
                        ic.setStatus("SEND_CALL_TO_IBS");
                        sleeperInspectionCallRepository.save(ic);
                    }
                }
            } catch (Exception ex) {
                log.error("Failed to update SleeperInspectionCall status to SEND_CALL_TO_IBS: ", ex);
            }

            tx.setCreatedBy(current.getCreatedBy());
            tx.setModifiedBy(req.getActionBy());
            tx.setCreatedDate(LocalDateTime.now());
            tx.setUpdatedDate(LocalDateTime.now());

            SleeperWorkflowTransaction saved = repository.save(tx);
            return mapToResponse(saved);
        } else if (current.getWorkflowId().equals(2L)) {

            List<SleeperTransitionMaster> transitions =
                    sleeperTransitionMasterRepository
                            .findByWorkflowIdAndCurrentRoleIdAndCurrentAction(
                                    current.getWorkflowId().intValue(),
                                    getRoleId(current.getNextRole()),
                                    req.getAction()
                            );

            SleeperTransitionMaster transition = null;

            if (transitions.size() == 1) {

                transition = transitions.get(0);

            } else {

                List<SleeperTransitionMaster> trans = null;

                if (req.getAction().equalsIgnoreCase("PO_VERIFICATION")
                        || req.getAction().equalsIgnoreCase("MAIN_IE_SCHEDULE_CALL")
                        || req.getAction().equalsIgnoreCase("PAUSE")
                        || req.getAction().equalsIgnoreCase("FINISH")
                        || req.getAction().equalsIgnoreCase("RESUME")
                        || req.getAction().equalsIgnoreCase("WITHHELD")
                        || req.getAction().equalsIgnoreCase("RESCHEDULE_CALL")
                        || req.getAction().equalsIgnoreCase("IC_ISSUE")
                        || req.getAction().equalsIgnoreCase("IC_GENERATION")) {

                    trans =
                            sleeperTransitionMasterRepository
                                     .findByWorkflowIdAndCurrentRoleIdAndCurrentAction(
                                             current.getWorkflowId().intValue(),
                                             getRoleId(current.getCurrentRole()),
                                             current.getAction()
                                     );

                    transition = trans.stream()
                            .filter(t ->
                                    t.getNextAction()
                                            .equalsIgnoreCase(req.getAction()))
                            .findFirst()
                            .orElse(null);

                    if (transition == null) {
                        List<SleeperTransitionMaster> allWfTransitions = sleeperTransitionMasterRepository.findAll().stream()
                                 .filter(t -> t.getWorkflowId() != null && t.getWorkflowId().equals(current.getWorkflowId().intValue()))
                                .toList();
                        Integer nextRoleId = getRoleId(current.getNextRole());
                        Integer currentRoleId = getRoleId(current.getCurrentRole());
                        transition = allWfTransitions.stream()
                                .filter(t -> (t.getCurrentRoleId() != null && (t.getCurrentRoleId().equals(nextRoleId) || t.getCurrentRoleId().equals(currentRoleId)))
                                        && (req.getAction().equalsIgnoreCase(t.getNextAction()) || req.getAction().equalsIgnoreCase(t.getCurrentAction())))
                                .findFirst()
                                .orElse(null);
                    }

                    if (transition == null && !req.getAction().equalsIgnoreCase("IC_ISSUE") && !req.getAction().equalsIgnoreCase("IC_GENERATION")) {
                        throw new BusinessException(
                                new ErrorDetails(
                                        AppConstant.ERROR_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "Transition not configured for action: " + req.getAction()
                                ));
                    }

                    tx.setCurrentRole(current.getNextRole());
                }
            }

            tx.setCurrentRole(current.getNextRole());
            if (current.getWorkflowId() == 2) {
                tx.setJobStatus(determineJobStatus(req.getAction()));
            }

            if (transition == null) {
                if (req.getAction().equalsIgnoreCase("IC_ISSUE") || req.getAction().equalsIgnoreCase("IC_GENERATION")) {
                    tx.setNextRole(current.getNextRole() != null ? current.getNextRole() : "Main IE");
                    tx.setStatus(req.getAction().equalsIgnoreCase("IC_GENERATION") ? AppConstant.COMPLETED_TYPE : AppConstant.PENDING_TYPE);
                } else {
                    throw new BusinessException(
                            new ErrorDetails(
                                    AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "No valid transition found for action: " + req.getAction()
                            ));
                }
            } else {
                if (transition.getNextRoleId() != null) {
                    tx.setNextRole(getRoleName(transition.getNextRoleId()));
                }
                if (transition.getNextRoleId() == null) {
                    tx.setStatus(AppConstant.COMPLETED_TYPE);
                } else {
                    tx.setStatus(AppConstant.PENDING_TYPE);
                }
            }
            if (tx.getNextRole() != null && "RIO Help Desk".equalsIgnoreCase(tx.getNextRole())) {
                if (tx.getRio() == null && tx.getPlantId() != null) {
                    List<com.sarthi.Sleeper.entity.VendorPlant> vpList = vendorPlantRepository.findMatchingPlants(tx.getPlantId());
                    if (vpList != null && !vpList.isEmpty()) {
                        for (com.sarthi.Sleeper.entity.VendorPlant vp : vpList) {
                            if (vp.getRio() != null && !vp.getRio().trim().isEmpty()) {
                                tx.setRio(vp.getRio().trim());
                                break;
                            }
                        }
                    }
                }
                if (tx.getRio() == null && current.getPoiCode() != null) {
                    try {
                        SleeperPincodePoIMapping poi = sleeperPincodePoIMappingRepository.findByPoiCode(current.getPoiCode()).orElse(null);
                        if (poi != null && poi.getPinCode() != null) {
                            String stage = "F";
                            String product = "Sleeper";
                            IEFieldsMapping map = ieFieldsMappingRepository
                                    .findByPinCodeProductAndStageMatch(poi.getPinCode(), product, stage).orElse(null);
                            if (map != null && map.getRio() != null) {
                                tx.setRio(map.getRio().trim());
                            }
                        }
                    } catch (Exception e) {
                        // ignore fallback error
                    }
                }
            }
        } else {
            // Existing workflow logic (workflowId = 1)

            if (req.getAction().equals("REQUEST_BACK")) {
                tx.setCurrentRole("IE");
                tx.setNextRole("Vendor");
            } else if (req.getAction().equals("RESUBMIT")) {
                tx.setCurrentRole("Vendor");
                tx.setNextRole("IE");
            } else {
                tx.setCurrentRole("IE");
            }
        }

        // Step 3: Pick the mapped Main IE user from sleeper_poi_ie_mapping when next role is Main IE.
        // If the call is already with a Main IE (e.g. reassigned via remap), keep that IE instead of
        // re-picking from the plant mapping on every action.
        // "Already with a Main IE" = the previous row was sent to OR done by Main IE. After FINISH the next role
        // is empty, so checking only next_role re-picked the plant's first mapped IE for IC_ISSUE.
        if ("Main IE".equalsIgnoreCase(tx.getNextRole())
                && ("Main IE".equalsIgnoreCase(current.getNextRole()) || "Main IE".equalsIgnoreCase(current.getCurrentRole()))
                && current.getAssignedToUser() != null) {
            tx.setAssignedToUser(current.getAssignedToUser());
        } else if ("Main IE".equalsIgnoreCase(tx.getNextRole())) {
            List<SleeperPoiIeMapping> ieMappings = null;
            if (tx.getPoiCode() != null && tx.getPlantId() != null) {
                ieMappings = poiIeMappingRepository.findByPoiCodeAndPlantIdAndIeType(tx.getPoiCode(), tx.getPlantId(), "Main IE");
                if (ieMappings == null || ieMappings.isEmpty()) {
                    ieMappings = poiIeMappingRepository.findByPoiCodeAndPlantIdAndIeType(tx.getPoiCode(), tx.getPlantId(), "MAIN_IE");
                }
            }
            if ((ieMappings == null || ieMappings.isEmpty()) && tx.getPlantId() != null) {
                ieMappings = poiIeMappingRepository.findByPlantIdAndIeType(tx.getPlantId(), "Main IE");
                if (ieMappings == null || ieMappings.isEmpty()) {
                    ieMappings = poiIeMappingRepository.findByPlantIdAndIeType(tx.getPlantId(), "MAIN_IE");
                }
            }
            if ((ieMappings == null || ieMappings.isEmpty()) && tx.getPoiCode() != null) {
                ieMappings = poiIeMappingRepository.findByPoiCodeAndIeType(tx.getPoiCode(), "Main IE");
                if (ieMappings == null || ieMappings.isEmpty()) {
                    ieMappings = poiIeMappingRepository.findByPoiCodeAndIeType(tx.getPoiCode(), "MAIN_IE");
                }
            }

            if (ieMappings != null && !ieMappings.isEmpty()) {
                Integer mappedIeUserId = ieMappings.get(0).getIeUserId();
                if ("VERIFY".equalsIgnoreCase(req.getAction())) {
                    // Call value rule: >= Rs 50 lakh to a non-regular IE needs confirmation; note kept as history
                    tx.setParkReason(callValueService.guardManualAssignment(
                            com.sarthi.callvalue.CallValueConstants.PRODUCT_SLEEPER, current.getRequestId(),
                            List.of(mappedIeUserId), req.getOverrideConfirmed(),
                            req.getActionBy() != null ? req.getActionBy().intValue() : null));
                }
                tx.setAssignedToUser(Long.valueOf(mappedIeUserId));
            } else if (current.getAssignedToUser() != null) {
                tx.setAssignedToUser(current.getAssignedToUser());
            } else {
                tx.setAssignedToUser(req.getActionBy());
            }
        } else if ("Vendor".equalsIgnoreCase(tx.getNextRole())) {
            tx.setAssignedToUser(current.getCreatedBy());
        } else {
            tx.setAssignedToUser((req.getActionBy() != null && req.getActionBy() > 0) ? req.getActionBy() : current.getAssignedToUser());
        }

        tx.setCreatedBy(current.getCreatedBy());
        tx.setModifiedBy((req.getActionBy() != null && req.getActionBy() > 0) ? req.getActionBy() : (current.getModifiedBy() != null ? current.getModifiedBy() : current.getAssignedToUser()));
        tx.setCreatedDate(LocalDateTime.now());

        SleeperWorkflowTransaction saved = repository.save(tx);
        if (callIeStatusSnapshotService != null) {
            callIeStatusSnapshotService.captureFromSleeperTransition(saved);
        }

        // --- Save to sleeper_inspection_complete_details when Sleeper inspection is FINISHED, IC ISSUED, or IC GENERATED ---
        if ("COMPLETED".equalsIgnoreCase(tx.getStatus())
                || "IC_GENERATION".equalsIgnoreCase(req.getAction())
                || "GENERATE_IC".equalsIgnoreCase(req.getAction())
                || "DSC_SIGN_IC".equalsIgnoreCase(req.getAction())
                || "FINISH".equalsIgnoreCase(req.getAction())
                || "IC_ISSUE".equalsIgnoreCase(req.getAction())) {
            Optional<SleeperInspectionCall> callOpt = sleeperInspectionCallRepository.findByCallNo(tx.getRequestId());
            if (callOpt.isPresent()) {
                SleeperInspectionCall ic = callOpt.get();
                if ("IC_GENERATION".equalsIgnoreCase(req.getAction())
                        || "GENERATE_IC".equalsIgnoreCase(req.getAction())
                        || "DSC_SIGN_IC".equalsIgnoreCase(req.getAction())) {
                    ic.setStatus("COMPLETED");
                    sleeperInspectionCallRepository.save(ic);
                }
                Optional<SleeperInspectionCompleteDetails> existingOpt = sleeperInspectionCompleteDetailsRepository.findFirstByCallNoOrderByCreatedOnDesc(tx.getRequestId());
                if (existingOpt.isEmpty()) {
                    UserMaster user = null;
                    if (req.getActionBy() != null) {
                        user = userMasterRepository.findById(Math.toIntExact(req.getActionBy())).orElse(null);
                    }
                    if (user == null && tx.getAssignedToUser() != null) {
                        user = userMasterRepository.findById(Math.toIntExact(tx.getAssignedToUser())).orElse(null);
                    }
                    if (user == null && current.getAssignedToUser() != null) {
                        user = userMasterRepository.findById(Math.toIntExact(current.getAssignedToUser())).orElse(null);
                    }
                    String userShortName = (user != null && user.getShortName() != null && !user.getShortName().trim().isEmpty())
                            ? user.getShortName().trim().toUpperCase()
                            : "NV";

                    String rio = tx.getRio();
                    if (rio == null || rio.trim().isEmpty()) {
                        rio = current.getRio();
                    }
                    if (rio == null || rio.trim().isEmpty()) {
                        rio = "C";
                    }

                    SleeperInspectionCompleteDetails details = new SleeperInspectionCompleteDetails();
                    details.setCallNo(ic.getCallNo());
                    details.setPoNo(ic.getPoNo());
                    details.setCertificateNo(generateCertificateNo(rio, ic.getCallNo(), userShortName));
                    details.setCreatedOn(LocalDateTime.now());

                    sleeperInspectionCompleteDetailsRepository.save(details);

                    if (req.getBookNo() != null || req.getSetNo() != null) {
                        try {
                            SleeperFinalIcEdit edit = sleeperFinalIcEditRepository.findByIcNumber(ic.getCallNo())
                                    .orElse(new SleeperFinalIcEdit());
                            edit.setIcNumber(ic.getCallNo());
                            edit.setBookNo(req.getBookNo());
                            edit.setSetNo(req.getSetNo());
                            sleeperFinalIcEditRepository.save(edit);
                        } catch (Exception e) {
                            log.error("Error saving SleeperFinalIcEdit: ", e);
                        }
                    }
                }
            }
        }

        // Send notification after RIO Help Desk verifies the call
        if (current.getWorkflowId() == 2
                && "RIO Help Desk".equalsIgnoreCase(current.getNextRole())
                && "VERIFY_CALL".equalsIgnoreCase(req.getAction())) {

            notificationService.sendSleeperCallRegisteredNotification(
                    req.getRequestId(),
                    current.getPlantId(),
                  "CALL_REGISTERED"
            );
        }
        return mapToResponse(saved);
    }

    private String generateCertificateNo(String rioName, String callNo, String userShortName) {
        String rioFirstLetter = (rioName != null && !rioName.trim().isEmpty())
                ? rioName.trim().substring(0, 1).toUpperCase()
                : "C";
        String userSuffix = (userShortName != null && !userShortName.trim().isEmpty())
                ? userShortName.trim().toUpperCase()
                : "NV";
        return rioFirstLetter + "/" + callNo + "/" + userSuffix;
    }

    private String determineJobStatus(String action) {

        switch (action.toUpperCase()) {

            case "CREATED":
                return "CREATED";

            case "VERIFY":
                return "RIO_VERIFIED";

            case "MAIN_IE_SCHEDULE_CALL":
                return "SCHEDULED";

            case "RESCHEDULE_CALL":
                return "RESCHEDULE";

            case "REJECT":
                return "REJECTED";

            case "INITIATE_CALL":
                return "INITIATED";

            case "PO_VERIFICATION":
                return "PO_VERIFICATION";

            case "FINISH":
            case "COMPLETED":
                return "COMPLETED";

            case "PAUSE":
                return "PAUSED";

            case "WITHHELD":
                return "WITHHELD";
            case "RESUME":
                return "RESUME";

            case "IC_ISSUE":
                return "IC_ISSUE";

            case "IC_GENERATION":
            case "GENERATE_IC":
            case "DSC_SIGN_IC":
                return "IC_GENERATION";

            default:
                return "PENDING";
        }
    }

    private Integer getRoleId(String roleName) {

        return roleMasterRepository.findByRoleName(roleName)
                .map(RoleMaster::getRoleId)
                .orElse(null);
    }

    private String determineStatus(String action) {

        switch (action) {

            case "CREATED":
                return AppConstant.CREATED_TYPE;

            case "VERIFY":
                return AppConstant.COMPLETED_TYPE;

            case "REQUEST_BACK":
            case "RESUBMIT":
                return AppConstant.PENDING_TYPE;

            default:
                return AppConstant.PENDING_TYPE;
        }
    }

    private void validateWorkflowAndModule(Long workflowId, Long moduleId) {

        boolean workflowExists = workflowRepository.existsById(workflowId);

        if (!workflowExists) {
            throw new RuntimeException("Workflow not found: " + workflowId);
        }

        boolean moduleValid = moduleRepository.existsByIdAndWorkflowId(moduleId, workflowId);

        if (!moduleValid) {
            throw new RuntimeException(
                    "Module does not belong to workflow");
        }
    }

    private void validateNextRole(Long actionBy, String expectedRole) {

        String userRole = userMasterRepository.findRoleNameByUserId(Math.toIntExact(actionBy));

        if (userRole == null || !userRole.equalsIgnoreCase(expectedRole)) {

            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "User is not allowed to perform this action. Expected role: " + expectedRole));
        }
    }

    /*
     * private void validateUserForPoi(String poiCode, Long actionBy) {
     * 
     * boolean exists = poiIeMappingRepository
     * .existsByPoiCodeAndIeUserId(poiCode, Math.toIntExact(actionBy));
     * 
     * if (!exists) {
     * throw new BusinessException(
     * new ErrorDetails(
     * AppConstant.ERROR_CODE_RESOURCE,
     * AppConstant.ERROR_TYPE_CODE_VALIDATION,
     * AppConstant.ERROR_TYPE_VALIDATION,
     * "User is not mapped to this POI"
     * )
     * );
     * }
     * }
     */

    private void validateUserForPoi(String poiCode, String plantId, Long actionBy) {
        validateUserForPoi(poiCode, plantId, actionBy, null);
    }

    private void validateUserForPoi(String poiCode, String plantId, Long actionBy, Long assignedToUser) {
        if (actionBy == null) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "User is not mapped to this POI + Plant"));
        }

        if (assignedToUser != null && assignedToUser.equals(actionBy)) {
            return;
        }

        int userId = Math.toIntExact(actionBy);

        // 1. Direct query
        boolean exists = poiIeMappingRepository
                .existsByPoiCodeAndPlantIdAndIeUserId(
                        poiCode,
                        plantId,
                        userId);

        // 2. Check normalized plant variants if plantId is provided
        if (!exists && plantId != null && !plantId.trim().isEmpty()) {
            String cleanPlant = plantId.replaceAll("^[:\\s]+", "").trim();
            exists = poiIeMappingRepository.existsByPoiCodeAndPlantIdAndIeUserId(poiCode, cleanPlant, userId)
                    || poiIeMappingRepository.existsByPoiCodeAndPlantIdAndIeUserId(poiCode, ":" + cleanPlant, userId);
        }

        // 3. Check all mappings for this IE user
        if (!exists) {
            List<SleeperPoiIeMapping> userMappings = poiIeMappingRepository.findByIeUserId(userId);
            if (userMappings != null && !userMappings.isEmpty()) {
                exists = userMappings.stream().anyMatch(m -> {
                    boolean plantMatches = isPlantMatch(m.getPlantId(), plantId);
                    boolean poiMatches = (poiCode == null || poiCode.trim().isEmpty() || m.getPoiCode() == null)
                            || poiCode.trim().equalsIgnoreCase(m.getPoiCode().trim());
                    return (plantMatches && poiMatches) || plantMatches || (poiMatches && (plantId == null || plantId.trim().isEmpty()));
                });
            }
        }

        // 4. Check mappings by plantId
        if (!exists && plantId != null && !plantId.trim().isEmpty()) {
            List<SleeperPoiIeMapping> plantMappings = poiIeMappingRepository.findByPlantId(plantId);
            if (plantMappings != null && !plantMappings.isEmpty()) {
                exists = plantMappings.stream().anyMatch(m -> m.getIeUserId() != null && m.getIeUserId().equals(userId));
            }
            if (!exists) {
                String cleanPlant = plantId.replaceAll("^[:\\s]+", "").trim();
                List<SleeperPoiIeMapping> cleanPlantMappings = poiIeMappingRepository.findByPlantId(cleanPlant);
                if (cleanPlantMappings != null && !cleanPlantMappings.isEmpty()) {
                    exists = cleanPlantMappings.stream().anyMatch(m -> m.getIeUserId() != null && m.getIeUserId().equals(userId));
                }
                if (!exists) {
                    List<SleeperPoiIeMapping> colonPlantMappings = poiIeMappingRepository.findByPlantId(":" + cleanPlant);
                    if (colonPlantMappings != null && !colonPlantMappings.isEmpty()) {
                        exists = colonPlantMappings.stream().anyMatch(m -> m.getIeUserId() != null && m.getIeUserId().equals(userId));
                    }
                }
            }
        }

        // 5. Check mapping by poiCode alone
        if (!exists && poiCode != null && !poiCode.trim().isEmpty()) {
            exists = poiIeMappingRepository.existsByPoiCodeAndIeUserId(poiCode, userId);
        }

        if (!exists) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "User is not mapped to this POI + Plant"));
        }
    }

    @Override
    public List<SleeperWorkflowTransactionDto> allPendingWorkflowTransitions(String roleName) {
        return allPendingWorkflowTransitions(roleName, null, null, null);
    }

    @Override
    public List<SleeperWorkflowTransactionDto> allPendingWorkflowTransitions(
            String roleName, Long assignedTo, String rio, String plantId) {

        List<SleeperWorkflowTransaction> list = null;
        if (roleName.equalsIgnoreCase("Main IE")) {
            if (assignedTo != null) {
                list = repository.findLatestByRoleAndAssignedTo(roleName, assignedTo, plantId);
            } else {
                list = repository.findLatestByRole(roleName);
            }
        } else if (roleName.equalsIgnoreCase("RIO Help Desk")) {
            if (rio != null && !rio.trim().isEmpty()) {
                list = repository.findLatestByRoleAndRio(roleName, rio.trim(), plantId);
            } else {
                list = repository.findLastPendingRequestsByRole(roleName);
            }
        } else {
            list = repository.findLastPendingRequestsByRole(roleName);
        }
        if (list == null || list.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        java.util.Map<String, Object> cache = new java.util.HashMap<>();
        preloadSleeperCache(list, cache);
        return list.stream()
                .map(tx -> this.mapToResponse(tx, cache))
                .toList();
    }

    @Override
    public Page<SleeperWorkflowTransactionDto> allPendingWorkflowTransitionsBasedOnModule(
            String roleName,
            int moduleId,
            String plantId,
            Pageable pageable) {

        String cleanPlantId = plantId != null ? plantId.replaceAll("^[:\\s]+", "").trim() : null;
        if (cleanPlantId != null && cleanPlantId.isEmpty()) {
            cleanPlantId = null;
        }

        if (moduleId == 11) {
            try {
                List<ProductionDeclaration> allDeclarations = productionDeclarationRepository.findAll();
                List<SleeperWorkflowTransaction> existingTxs = repository.findByModuleId(11L);
                java.util.Map<String, SleeperWorkflowTransaction> existingMap = existingTxs.stream()
                        .filter(t -> t.getRequestId() != null)
                        .collect(java.util.stream.Collectors.toMap(
                                SleeperWorkflowTransaction::getRequestId,
                                t -> t,
                                (t1, t2) -> t1.getWorkflowTransitionId() > t2.getWorkflowTransitionId() ? t1 : t2
                        ));

                List<SleeperWorkflowTransaction> toSave = new java.util.ArrayList<>();

                for (ProductionDeclaration pd : allDeclarations) {
                    if (pd.getId() == null) continue;
                    String reqId = String.valueOf(pd.getId());
                    SleeperWorkflowTransaction existingTx = existingMap.get(reqId);

                    String targetPlantId = pd.getPlantId();
                    if (targetPlantId == null || targetPlantId.trim().isEmpty()) {
                        targetPlantId = cleanPlantId;
                    }

                    if (existingTx == null) {
                        SleeperWorkflowTransaction tx = new SleeperWorkflowTransaction();
                        tx.setRequestId(reqId);
                        tx.setModuleId(11L);
                        tx.setWorkflowId(1L);
                        tx.setCurrentRole("Vendor");
                        tx.setNextRole("IE");
                        tx.setAction(AppConstant.CREATED_TYPE);
                        tx.setStatus(AppConstant.CREATED_TYPE);
                        tx.setCreatedBy(pd.getCreatedBy());
                        tx.setVendorCode(pd.getVendorCode());
                        tx.setPlantId(targetPlantId);
                        tx.setCreatedDate(pd.getCreatedDate() != null ? pd.getCreatedDate() : LocalDateTime.now());
                        toSave.add(tx);
                    } else {
                        boolean modified = false;
                        if (existingTx.getPlantId() == null || existingTx.getPlantId().trim().isEmpty()) {
                            existingTx.setPlantId(targetPlantId);
                            modified = true;
                        }
                        if (existingTx.getNextRole() == null || existingTx.getNextRole().trim().isEmpty()) {
                            existingTx.setNextRole("IE");
                            modified = true;
                        }
                        if (modified) {
                            toSave.add(existingTx);
                        }
                    }
                }
                if (!toSave.isEmpty()) {
                    repository.saveAll(toSave);
                }
            } catch (Exception e) {
                System.err.println("Error auto-syncing production declaration workflow transitions: " + e.getMessage());
            }
        }

        Page<SleeperWorkflowTransaction> page = repository.findLatestPendingByModulePaged(roleName, moduleId, cleanPlantId,
                org.springframework.data.domain.PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));

        return mapModuleWisePage(page);
    }

    /**
     * Per-page lookups for module-wise lists: incoming-RM rows are bulk-loaded with one
     * findAllById per material, and POI / vendor / user lookups are memoised so each
     * distinct key hits the DB once per page instead of once per row.
     */
    private final class ModuleWisePageLookups {
        private final java.util.Map<String, Object> rmRows = new java.util.HashMap<>();
        private final java.util.Map<String, List<SleeperPoiIeMapping>> mainIeMappings = new java.util.HashMap<>();
        private final java.util.Map<String, List<SleeperPoiIeMapping>> poiMappings = new java.util.HashMap<>();
        private final java.util.Map<String, String> vendorByPoi = new java.util.HashMap<>();
        private final java.util.Map<Integer, java.util.Optional<UserMaster>> users = new java.util.HashMap<>();

        ModuleWisePageLookups(List<SleeperWorkflowTransaction> txs) {
            java.util.Map<Integer, List<Long>> idsByModule = new java.util.HashMap<>();
            for (SleeperWorkflowTransaction tx : txs) {
                if (tx.getModuleId() == null || tx.getRequestId() == null) continue;
                int m = tx.getModuleId().intValue();
                if ((m >= 5 && m <= 10) || (m >= 13 && m <= 18)) {
                    try {
                        idsByModule.computeIfAbsent(m, k -> new ArrayList<>()).add(Long.valueOf(tx.getRequestId().trim()));
                    } catch (NumberFormatException ignored) {
                        log.warn("Skipping non-numeric requestId '{}' for module {}", tx.getRequestId(), m);
                    }
                }
            }
            idsByModule.forEach((m, ids) -> {
                List<?> rows = switch (m) {
                    case 5 -> htsWireRepository.findAllById(ids);
                    case 6 -> cementReceiptRepository.findAllById(ids);
                    case 7 -> admixtureInventoryRepository.findAllById(ids);
                    case 8 -> aggregatesInventoryRepository.findAllById(ids);
                    case 9 -> sgciInsertInventoryRepository.findAllById(ids);
                    case 10 -> dowelInventoryRepository.findAllById(ids);
                    default -> rawMaterialConsumptionRepository.findAllById(ids);
                };
                for (Object r : rows) rmRows.put(m + ":" + rmId(r), r);
            });
        }

        private Long rmId(Object r) {
            if (r instanceof com.sarthi.Sleeper.entity.VendorHtsWire.HtsWire x) return x.getId();
            if (r instanceof com.sarthi.Sleeper.entity.Cement.CementReceipt x) return x.getId();
            if (r instanceof com.sarthi.Sleeper.entity.AdmixtureInventory x) return x.getId();
            if (r instanceof com.sarthi.Sleeper.entity.AggregatesInventory x) return x.getId();
            if (r instanceof com.sarthi.Sleeper.entity.SgciInsertInventory x) return x.getId();
            if (r instanceof com.sarthi.Sleeper.entity.DowelInventory x) return x.getId();
            return ((com.sarthi.Sleeper.entity.RawMaterialConsumption) r).getId();
        }

        Object rm(SleeperWorkflowTransaction tx) {
            if (tx.getModuleId() == null || tx.getRequestId() == null) return null;
            try {
                return rmRows.get(tx.getModuleId().intValue() + ":" + Long.valueOf(tx.getRequestId().trim()));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }

        List<SleeperPoiIeMapping> mainIe(String poi, String plant) {
            return mainIeMappings.computeIfAbsent(poi + "|" + plant,
                    k -> poiIeMappingRepository.findByPoiCodeAndPlantIdAndIeType(poi, plant, "Main IE"));
        }

        List<SleeperPoiIeMapping> poi(String poi, String plant) {
            return poiMappings.computeIfAbsent(poi + "|" + plant,
                    k -> poiIeMappingRepository.findByPoiCodeAndPlantId(poi, plant));
        }

        String vendor(String poi) {
            return vendorByPoi.computeIfAbsent(String.valueOf(poi), k -> sleeperPincodePoIMappingRepository
                    .findVendorCodeByPoiCode(poi)
                    .orElseThrow(() -> new RuntimeException("Vendor not found for POI " + poi)));
        }

        java.util.Optional<UserMaster> user(Long id) {
            return users.computeIfAbsent(id.intValue(), userMasterRepository::findById);
        }
    }

    private Page<SleeperWorkflowTransactionDto> mapModuleWisePage(Page<SleeperWorkflowTransaction> page) {
        ModuleWisePageLookups lookups = new ModuleWisePageLookups(page.getContent());
        return page.map(tx -> mapToModuleWisePendingResponse(tx, lookups));
    }

    /** Fills Brand / Grade / Batch etc. for incoming RM modules 5-10 from the preloaded row. */
    private void enrichIncomingRm(Object r, SleeperWorkflowTransactionDto dto) {
        if (r instanceof com.sarthi.Sleeper.entity.VendorHtsWire.HtsWire x) {
            dto.setManufacturer(x.getManufacturer());
            dto.setGradeSpec(x.getGradeSpec());
            dto.setInvoiceNumber(x.getInvoiceNumber());
            dto.setRitesIcNumber(x.getRitesIcNumber());
            dto.setDateOfReceipt(x.getDateOfReceipt());
            dto.setTotalQtyReceived(x.getTotalQtyReceived());
        } else if (r instanceof com.sarthi.Sleeper.entity.Cement.CementReceipt x) {
            dto.setManufacturer(x.getManufacturer());
            dto.setGradeSpec(x.getGradeSpec());
            dto.setInvoiceNumber(x.getInvoiceNumber());
            dto.setDateOfReceipt(x.getDateOfReceipt());
            dto.setTotalQtyReceived(x.getTotalQtyReceived());
        } else if (r instanceof com.sarthi.Sleeper.entity.AdmixtureInventory x) {
            dto.setManufacturer(x.getManufacturer());
            dto.setGradeSpec(x.getGradeSpec());
            dto.setInvoiceNumber(x.getInvoiceNumber());
            dto.setDateOfReceipt(x.getDateOfReceipt());
            dto.setTotalQtyReceived(x.getTotalQuantity());
        } else if (r instanceof com.sarthi.Sleeper.entity.AggregatesInventory x) {
            dto.setSource(x.getSource());
            dto.setManufacturer(x.getSource());
            dto.setGradeSpec(x.getGradeSpec());
            dto.setChallanNumber(x.getChallanNumber());
            dto.setDateOfReceipt(x.getDateOfReceipt());
            dto.setTotalQtyReceived(x.getTotalQtyReceived());
        } else if (r instanceof com.sarthi.Sleeper.entity.SgciInsertInventory x) {
            dto.setManufacturer(x.getManufacturer());
            dto.setGradeSpec(x.getGradeType());
            dto.setInvoiceNumber(x.getInvoiceNumber());
            dto.setRitesIcNumber(x.getRitesIcNumber());
            dto.setDateOfReceipt(x.getDateOfReceipt());
            dto.setTotalQtyReceived(x.getTotalQtyReceived() == null ? null : x.getTotalQtyReceived().doubleValue());
        } else if (r instanceof com.sarthi.Sleeper.entity.RawMaterialConsumption x) {
            dto.setDateOfUse(x.getDateOfUse());
            dto.setRawMaterial(x.getRawMaterial());
            dto.setSubType(x.getSubType());
            dto.setUsedFor(x.getUsedFor());
            dto.setSleepersMade(x.getSleepersMade());
            dto.setEstimatedQty(x.getEstimatedQty());
            dto.setActualQty(x.getActualQty());
        } else if (r instanceof com.sarthi.Sleeper.entity.DowelInventory x) {
            dto.setManufacturer(x.getManufacturer());
            dto.setGradeSpec(x.getGradeType());
            dto.setInvoiceNumber(x.getInvoiceNumber());
            dto.setRitesIcNumber(x.getRitesIcNumber());
            dto.setDateOfReceipt(x.getDateOfReceipt());
            dto.setTotalQtyReceived(x.getTotalQtyReceived() == null ? null : x.getTotalQtyReceived().doubleValue());
        }
    }

    private SleeperWorkflowTransactionDto mapToModuleWisePendingResponse(SleeperWorkflowTransaction tx, ModuleWisePageLookups lookups) {

        SleeperWorkflowTransactionDto dto = new SleeperWorkflowTransactionDto();

        dto.setWorkflowTransitionId(Long.valueOf(tx.getWorkflowTransitionId()));
        dto.setWorkflowId(tx.getWorkflowId());
        dto.setModuleId(tx.getModuleId());
        dto.setRequestId(tx.getRequestId());
        dto.setAction(tx.getAction());
        dto.setStatus(tx.getStatus());
        dto.setRemarks(tx.getRemarks());
        dto.setParkReason(tx.getParkReason());
        dto.setCallValue(tx.getCallValue());
        dto.setJobStatus(tx.getJobStatus());

        dto.setCurrentRole(tx.getCurrentRole());
        dto.setNextRole(tx.getNextRole());
        dto.setShift(tx.getShift());

        dto.setVendorCode(tx.getVendorCode());
        dto.setPlantId(tx.getPlantId());
        dto.setPoiCode(tx.getPoiCode());

        dto.setAssignedToUser(tx.getAssignedToUser());
        dto.setCreatedBy(tx.getCreatedBy());
        dto.setModifiedBy(tx.getModifiedBy());

        dto.setCreatedDate(tx.getCreatedDate());
        dto.setUpdatedDate(tx.getUpdatedDate());

        dto.setRio(tx.getRio());
        // Fetch users who can access this POI

        List<SleeperPoiIeMapping> mappings = null;
        String vendorId = null;
        if (tx.getModuleId() != null && tx.getModuleId() == 11) {

            productionDeclarationRepository
                    .findProductionDetailsByRequestId(Long.valueOf(tx.getRequestId()))
                    .ifPresent(p -> {
                        dto.setProductionUnit(p.getProductionUnit());
                        dto.setBatchNumber(p.getBatchNumber());
                        dto.setCastingDate(p.getCastingDate());
                        dto.setTotalCastedSleepers(p.getTotalCastedSleepers());
                    });
        }

        if (tx.getModuleId() != null && tx.getModuleId() == 4) {

            mixDesignRepository.findById(Long.valueOf(tx.getRequestId()))
                    .ifPresent(mix -> {

                        dto.setMixId(mix.getIdentification());
                        dto.setConcreteGrade(mix.getConcreteGrade());
                        dto.setAuthorityOfApproval(mix.getAuthorityOfApproval());

                    });
        }



        if (tx.getModuleId() != null && tx.getModuleId() == 1) {

            plantProfileRepository.findById(Long.valueOf(tx.getRequestId()))
                    .ifPresent(profile -> {

                        dto.setPlantName(profile.getPlantNameLocation());
                        dto.setVendorCode(profile.getVendorCode());
                        dto.setPlantType(profile.getPlantType());
                        dto.setNumberOfSheds(profile.getNumberOfSheds());

                    });
        }

        if (tx.getModuleId() != null && tx.getModuleId() == 3) {

            rawMaterialSourceRepository
                    .findById(Long.valueOf(tx.getRequestId()))
                    .ifPresent(raw -> {

                        dto.setRawMaterialType(raw.getRawMaterialType());
                        dto.setSupplierName(raw.getSupplierName());
                        dto.setApprovalReference(raw.getApprovalReference());
                        dto.setValidFrom(raw.getValidFrom());
                        dto.setValidTo(raw.getValidTo());

                    });
        }

        enrichIncomingRm(lookups.rm(tx), dto);






        List<Integer> userIds = new ArrayList<>();
        if (tx.getWorkflowId().equals(2L)) {
            // Only Main IE for workflow 2
            // mappings = poiIeMappingRepository.findByPoiCodeAndIeType(tx.getPoiCode(),
            // "Main IE");

            mappings = lookups.mainIe(tx.getPoiCode(), tx.getPlantId());
        } else {
            if ("Vendor".equalsIgnoreCase(tx.getNextRole())) {
                vendorId = lookups.vendor(tx.getPoiCode());
            } else {
                // Existing logic
                // mappings = poiIeMappingRepository.findByPoiCode(tx.getPoiCode());

                mappings = lookups.poi(tx.getPoiCode(), tx.getPlantId());
            }
        }
        if (mappings != null) {
            userIds = mappings.stream()
                    .map(SleeperPoiIeMapping::getIeUserId)
                    .toList();
            if ("Main IE".equalsIgnoreCase(tx.getNextRole()) && !userIds.isEmpty() && dto.getAssignedToUser() == null) {
                dto.setAssignedToUser(Long.valueOf(userIds.get(0)));
            }
        }
        if (vendorId != null) {
            dto.setAssignedToUser(Long.valueOf(vendorId));
        }

        dto.setAccessibleUserIds(userIds);

        if (dto.getAssignedToUser() != null) {
            lookups.user(dto.getAssignedToUser()).ifPresent(user -> {
                dto.setAssignedToUserName(user.getFullName());
                dto.setIeName(user.getFullName());
                dto.setAssignedToUserEmployeeCode(user.getEmployeeCode());
            });
        }

        return dto;
    }

    /*
     * @Override
     * public List<SleeperWorkflowTransactionDto> getCompletedRequests() {
     * 
     * List<SleeperWorkflowTransaction> list =
     * repository.findLastCompletedRequests();
     * 
     * return list.stream()
     * .map(this::mapToResponse)
     * .toList();
     * }
     */

    @Override
    public List<SleeperWorkflowTransactionDto> workflowTransitionHistory(String requestId) {
        List<SleeperWorkflowTransaction> list = repository.findByRequestIdOrderByCreatedDateAsc(requestId);

        return list.stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public List<SleeperWorkflowTransactionDto> allCompletedWorkflowTransitions() {

        List<SleeperWorkflowTransaction> list = repository.findCompletedRequests();

        java.util.Map<String, Object> cache = new java.util.HashMap<>();
        preloadSleeperCache(list, cache);
        return list.stream()
                .map(tx -> this.mapToResponse(tx, cache))
                .toList();
    }

    @Override
    public List<SleeperWorkflowTransactionDto> getPendingVerifiedCalls() {
        List<String> pendingActions = java.util.Arrays.asList(
            "VERIFY",
            "MAIN_IE_SCHEDULE_CALL",
            "INITIATE_CALL",
            "PO_VERIFICATION",
            "PAUSE",
            "RESUME",
            "RESCHEDULE_CALL"
        );
        List<SleeperWorkflowTransaction> list = repository.findPendingVerifiedCalls(pendingActions);
        java.util.Map<String, Object> cache = new java.util.HashMap<>();
        preloadSleeperCache(list, cache);
        return list.stream()
                .map(tx -> this.mapToResponse(tx, cache))
                .toList();
    }

    @Override
    public Page<SleeperWorkflowTransactionDto> allCompletedWorkflowTransitions(
            Integer moduleId,
            String plantId,
            Pageable pageable) {

        Page<SleeperWorkflowTransaction> page = repository.findLatestCompletedByModulePaged(moduleId, plantId,
                org.springframework.data.domain.PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));

        return mapModuleWisePage(page);
    }

    @Override
    public List<SleeperWorkflowTransactionDto> allFinalCompletedWorkflowTransitions() {
        return allFinalCompletedWorkflowTransitions(null, null);
    }

    @Override
    public List<SleeperWorkflowTransactionDto> allFinalCompletedWorkflowTransitions(String plantId) {
        return allFinalCompletedWorkflowTransitions(plantId, null);
    }

    @Override
    public List<SleeperWorkflowTransactionDto> allFinalCompletedWorkflowTransitions(String plantId, Long assignedTo) {
        String cleanPlantId = (plantId != null && !plantId.trim().isEmpty()) ? plantId.trim() : null;
        List<SleeperWorkflowTransaction> list = repository.findFinalCompletedRequests(
                cleanPlantId, assignedTo, List.of(AppConstant.WITHDRAW_TYPE, AppConstant.WITHDRAWN_TYPE));

        java.util.Map<String, Object> cache = new java.util.HashMap<>();
        preloadSleeperCache(list, cache);
        List<SleeperWorkflowTransactionDto> dtos = list.stream()
                .map(tx -> this.mapToResponse(tx, cache))
                .toList();

        if (cleanPlantId != null && !cleanPlantId.isEmpty()) {
            dtos = dtos.stream()
                    .filter(dto -> isPlantMatch(dto.getPlantId(), cleanPlantId))
                    .toList();
        }

        return dtos;
    }

    @Override
    public List<SleeperWorkflowTransactionDto> allFinalClosedWorkflowTransitions() {
        return allFinalClosedWorkflowTransitions(null, null);
    }

    @Override
    public List<SleeperWorkflowTransactionDto> allFinalClosedWorkflowTransitions(String plantId) {
        return allFinalClosedWorkflowTransitions(plantId, null);
    }

    @Override
    public List<SleeperWorkflowTransactionDto> allFinalClosedWorkflowTransitions(String plantId, Long userId) {
        String cleanPlantId = (plantId != null && !plantId.trim().isEmpty()) ? plantId.trim() : null;
        List<SleeperWorkflowTransaction> list = userId != null
                ? repository.findFinalClosedRequestsByAssignedUser(cleanPlantId, userId)   // IE: calls assigned to this user
                : (cleanPlantId != null && !cleanPlantId.isEmpty())
                        ? repository.findFinalClosedRequests(cleanPlantId)
                        : repository.findFinalClosedRequests();

        if (list == null || list.isEmpty()) {
            return java.util.Collections.emptyList();
        }

        List<String> requestIds = list.stream()
                .map(SleeperWorkflowTransaction::getRequestId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();

        // Batch fetch IBS status
        java.util.Map<String, String> ibsStatusMap = new java.util.HashMap<>();
        java.util.Map<String, String> ibsReasonMap = new java.util.HashMap<>();
        if (ibsCallRegistrationRepository != null && !requestIds.isEmpty()) {
            try {
                List<Object[]> ibsRows = ibsCallRegistrationRepository.findLatestStatusByCallNumbers(requestIds);
                if (ibsRows != null) {
                    for (Object[] row : ibsRows) {
                        if (row != null && row.length >= 2 && row[0] != null) {
                            String cn = String.valueOf(row[0]).trim();
                            String st = row[1] != null ? String.valueOf(row[1]).trim() : "PENDING";
                            String re = (row.length >= 3 && row[2] != null) ? String.valueOf(row[2]).trim() : "";
                            ibsStatusMap.put(cn, st);
                            ibsReasonMap.put(cn, re);
                        }
                    }
                }
            } catch (Exception ex) {
                log.warn("Error batch fetching IBS status for sleeper closed calls: " + ex.getMessage());
            }
        }

        java.util.Map<String, Object> cache = new java.util.HashMap<>();
        preloadSleeperCache(list, cache);
        List<SleeperWorkflowTransactionDto> dtos = list.stream()
                .map(tx -> {
                    SleeperWorkflowTransactionDto dto = this.mapToResponse(tx, cache);
                    String reqId = tx.getRequestId();
                    dto.setIbsStatus(ibsStatusMap.getOrDefault(reqId, "PENDING"));
                    dto.setIbsReason(ibsReasonMap.getOrDefault(reqId, "Awaiting intake / record creation in IBS"));
                    if (dto.getStatus() == null || dto.getStatus().isEmpty() || "SEND_CALL_TO_IBS".equalsIgnoreCase(dto.getStatus())) {
                        dto.setStatus("Closed - Sent to IBS");
                    }
                    return dto;
                })
                .toList();

        if (cleanPlantId != null && !cleanPlantId.isEmpty()) {
            dtos = dtos.stream()
                    .filter(dto -> isPlantMatch(dto.getPlantId(), cleanPlantId))
                    .toList();
        }

        return dtos;
    }

    private void preloadSleeperCache(List<SleeperWorkflowTransaction> list, java.util.Map<String, Object> cache) {
        if (list == null || list.isEmpty() || cache == null) return;

        List<String> requestIds = list.stream()
                .map(SleeperWorkflowTransaction::getRequestId)
                .filter(r -> r != null && !r.trim().isEmpty())
                .distinct()
                .toList();

        // 1. Preload Sleeper Inspection Calls
        Map<String, SleeperInspectionCall> callMap = new java.util.HashMap<>();
        if (!requestIds.isEmpty() && sleeperInspectionCallRepository != null) {
            try {
                List<SleeperInspectionCall> calls = sleeperInspectionCallRepository.findByCallNoIn(requestIds);
                for (SleeperInspectionCall c : calls) {
                    if (c.getCallNo() != null) {
                        callMap.put(c.getCallNo().trim(), c);
                        cache.put("call_" + c.getCallNo().trim(), c);
                    }
                }
            } catch (Exception e) {
                log.warn("Error preloading sleeper calls: {}", e.getMessage());
            }
        }
        for (String reqId : requestIds) {
            String callCacheKey = "call_" + reqId;
            if (!cache.containsKey(callCacheKey)) {
                cache.put(callCacheKey, null);
            }
        }

        // 2a. Preload sleeper_final_ic_edit (Primary Source: ic_number & created_at)
        if (!requestIds.isEmpty() && jdbcTemplate != null) {
            try {
                String sql = "SELECT ic_number, created_at FROM sleeper_final_ic_edit WHERE ic_number IS NOT NULL AND created_at IS NOT NULL ORDER BY id DESC";
                jdbcTemplate.query(sql, rs -> {
                    String icNum = rs.getString("ic_number");
                    Object crAtObj = rs.getObject("created_at");
                    if (icNum != null && !icNum.isBlank() && crAtObj != null) {
                        String icTrim = icNum.trim();
                        for (String reqId : requestIds) {
                            String key = "final_ic_edit_" + reqId;
                            if (!cache.containsKey(key)) {
                                String cleanReq = reqId.trim();
                                if (icTrim.equals(cleanReq) || icTrim.contains("/" + cleanReq + "/") || icTrim.contains(cleanReq)) {
                                    java.time.LocalDate ld = null;
                                    if (crAtObj instanceof java.time.LocalDateTime) {
                                        ld = ((java.time.LocalDateTime) crAtObj).toLocalDate();
                                    } else if (crAtObj instanceof java.sql.Timestamp) {
                                        ld = ((java.sql.Timestamp) crAtObj).toLocalDateTime().toLocalDate();
                                    } else if (crAtObj instanceof java.sql.Date) {
                                        ld = ((java.sql.Date) crAtObj).toLocalDate();
                                    } else {
                                        String s = crAtObj.toString().trim();
                                        if (s.length() >= 10) {
                                            try { ld = java.time.LocalDate.parse(s.substring(0, 10)); } catch (Exception ignored) {}
                                        }
                                    }
                                    cache.put(key, new Object[]{icTrim, ld});
                                }
                            }
                        }
                    }
                });
            } catch (Exception e) {
                log.warn("Error preloading sleeper_final_ic_edit: {}", e.getMessage());
            }
        }

        // 2. Preload Inspection Complete Details (Certificates)
        if (!requestIds.isEmpty() && sleeperInspectionCompleteDetailsRepository != null) {
            try {
                List<SleeperInspectionCompleteDetails> certList = sleeperInspectionCompleteDetailsRepository.findByCallNoIn(requestIds);
                for (SleeperInspectionCompleteDetails cd : certList) {
                    if (cd.getCallNo() != null) {
                        String key = "cert_" + cd.getCallNo().trim();
                        SleeperInspectionCompleteDetails existing = (SleeperInspectionCompleteDetails) cache.get(key);
                        if (existing == null || (cd.getId() != null && existing.getId() != null && cd.getId() > existing.getId())) {
                            cache.put(key, cd);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("Error preloading sleeper inspection complete details: {}", e.getMessage());
            }
        }
        for (String reqId : requestIds) {
            String certKey = "cert_" + reqId;
            if (!cache.containsKey(certKey)) {
                cache.put(certKey, null);
            }
        }

        // 3. Preload Sleeper Schedules
        if (!requestIds.isEmpty() && sleeperScheduleRepository != null) {
            try {
                List<com.sarthi.Sleeper.entity.FInalCall.SleeperSchedule> schedList = sleeperScheduleRepository.findByCallNoIn(requestIds);
                for (com.sarthi.Sleeper.entity.FInalCall.SleeperSchedule s : schedList) {
                    if (s.getCallNo() != null) {
                        String key = "sched_" + s.getCallNo().trim();
                        com.sarthi.Sleeper.entity.FInalCall.SleeperSchedule existing = (com.sarthi.Sleeper.entity.FInalCall.SleeperSchedule) cache.get(key);
                        if (existing == null || (s.getId() != null && existing.getId() != null && s.getId() > existing.getId())) {
                            cache.put(key, s);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("Error preloading sleeper schedules: {}", e.getMessage());
            }
        }
        for (String reqId : requestIds) {
            String schedKey = "sched_" + reqId;
            if (!cache.containsKey(schedKey)) {
                cache.put(schedKey, null);
            }
        }

        // 4. Preload PO Headers
        List<String> poNos = new ArrayList<>();
        for (SleeperInspectionCall c : callMap.values()) {
            if (c.getPoNo() != null && !c.getPoNo().trim().isEmpty()) {
                String p = c.getPoNo().trim();
                poNos.add(p.contains("/") ? p.split("/")[0].trim() : p);
                poNos.add(p);
            }
        }
        poNos = poNos.stream().filter(p -> p != null && !p.trim().isEmpty()).distinct().toList();

        Map<String, com.sarthi.entity.PoHeader> poHeaderMap = new java.util.HashMap<>();
        if (!poNos.isEmpty() && poHeaderRepository != null) {
            try {
                List<com.sarthi.entity.PoHeader> headers = poHeaderRepository.findByPoNoIn(poNos);
                for (com.sarthi.entity.PoHeader ph : headers) {
                    if (ph.getPoNo() != null) {
                        poHeaderMap.put(ph.getPoNo().trim(), ph);
                        cache.put("poHeader_" + ph.getPoNo().trim(), ph);
                    }
                }
            } catch (Exception e) {
                log.warn("Error preloading PO headers: {}", e.getMessage());
            }
        }
        for (String poNo : poNos) {
            String poKey = "poHeader_" + poNo;
            if (!cache.containsKey(poKey)) {
                cache.put(poKey, null);
            }
        }

        // 5. Preload PO Items
        List<Long> headerIds = poHeaderMap.values().stream().map(com.sarthi.entity.PoHeader::getId).filter(Objects::nonNull).distinct().toList();
        if (!headerIds.isEmpty() && poItemRepository != null) {
            try {
                List<com.sarthi.entity.PoItem> poItems = poItemRepository.findByPoHeader_IdIn(headerIds);
                for (com.sarthi.entity.PoItem item : poItems) {
                    if (item.getPoHeader() != null && item.getPoHeader().getPoNo() != null && item.getItemSrNo() != null) {
                        String poNoTrim = item.getPoHeader().getPoNo().trim();
                        String itemSrTrim = item.getItemSrNo().trim();
                        cache.put("poItem_" + poNoTrim + "_" + itemSrTrim, item);
                        if (item.getUom() != null && !item.getUom().isBlank()) {
                            cache.put("uom_" + poNoTrim + "_" + itemSrTrim, item.getUom().trim());
                        }
                        try {
                            int srInt = Integer.parseInt(itemSrTrim);
                            cache.put("poItem_" + poNoTrim + "_" + srInt, item);
                            cache.put("poItem_" + poNoTrim + "_" + String.format("%03d", srInt), item);
                            if (item.getUom() != null && !item.getUom().isBlank()) {
                                cache.put("uom_" + poNoTrim + "_" + srInt, item.getUom().trim());
                                cache.put("uom_" + poNoTrim + "_" + String.format("%03d", srInt), item.getUom().trim());
                            }
                        } catch (Exception ignored) {}
                    }
                }
            } catch (Exception e) {
                log.warn("Error preloading PO items: {}", e.getMessage());
            }
        }

        // 6. Preload Vendor Plants
        if (vendorPlantRepository != null) {
            try {
                List<VendorPlant> allPlants = vendorPlantRepository.findAll();
                Map<String, List<VendorPlant>> plantGroupMap = new java.util.HashMap<>();
                for (VendorPlant vp : allPlants) {
                    if (vp.getPlantId() != null) {
                        String pid = vp.getPlantId().trim();
                        plantGroupMap.computeIfAbsent(pid, k -> new ArrayList<>()).add(vp);
                        String cleanPid = pid.replaceAll("[:\\s]+", "");
                        if (!cleanPid.equals(pid)) {
                            plantGroupMap.computeIfAbsent(cleanPid, k -> new ArrayList<>()).add(vp);
                        }
                    }
                }
                for (Map.Entry<String, List<VendorPlant>> entry : plantGroupMap.entrySet()) {
                    cache.put("vpList_" + entry.getKey(), entry.getValue());
                }
            } catch (Exception e) {
                log.warn("Error preloading vendor plants: {}", e.getMessage());
            }
        }

        // 7. Preload Users
        List<Long> assignedUserIds = list.stream()
                .map(SleeperWorkflowTransaction::getAssignedToUser)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (!assignedUserIds.isEmpty() && userMasterRepository != null) {
            try {
                List<Integer> intIds = assignedUserIds.stream().map(Long::intValue).distinct().toList();
                List<UserMaster> users = userMasterRepository.findAllById(intIds);
                for (UserMaster u : users) {
                    if (u.getUserId() != null) {
                        cache.put("user_" + u.getUserId(), u);
                        cache.put("user_" + Long.valueOf(u.getUserId()), u);
                    }
                }
            } catch (Exception e) {
                log.warn("Error preloading user master: {}", e.getMessage());
            }
        }

        // 8. Preload POI / IE Mappings
        if (poiIeMappingRepository != null) {
            try {
                List<SleeperPoiIeMapping> allMappings = poiIeMappingRepository.findAll();
                Map<String, List<SleeperPoiIeMapping>> mapGroup = new java.util.HashMap<>();
                for (SleeperPoiIeMapping m : allMappings) {
                    String poi = m.getPoiCode() != null ? m.getPoiCode().trim() : "";
                    String plt = m.getPlantId() != null ? m.getPlantId().trim() : "";
                    String type = m.getIeType() != null ? m.getIeType().trim() : "";
                    
                    mapGroup.computeIfAbsent("ieMap_" + poi + "_" + plt + "_2", k -> new ArrayList<>()).add(m);
                    mapGroup.computeIfAbsent("ieMap_" + poi + "_" + plt + "_1", k -> new ArrayList<>()).add(m);
                    if ("Main IE".equalsIgnoreCase(type) || "MAIN_IE".equalsIgnoreCase(type)) {
                        mapGroup.computeIfAbsent("ieMapMain_" + poi + "_" + plt, k -> new ArrayList<>()).add(m);
                        mapGroup.computeIfAbsent("ieMapPlant_" + plt, k -> new ArrayList<>()).add(m);
                    }
                }
                for (Map.Entry<String, List<SleeperPoiIeMapping>> entry : mapGroup.entrySet()) {
                    cache.put(entry.getKey(), entry.getValue());
                }
            } catch (Exception e) {
                log.warn("Error preloading sleeper POI IE mappings: {}", e.getMessage());
            }
        }
    }

    private boolean isPlantMatch(String callPlantId, String targetPlantId) {
        if (targetPlantId == null || targetPlantId.trim().isEmpty()) return true;
        if (callPlantId == null || callPlantId.trim().isEmpty()) return false;

        String cleanCall = callPlantId.replaceAll("[^a-zA-Z0-9]", "").toLowerCase();
        String cleanTarget = targetPlantId.replaceAll("[^a-zA-Z0-9]", "").toLowerCase();
        if (cleanCall.isEmpty() || cleanTarget.isEmpty()) return false;

        if (cleanCall.equals(cleanTarget)) return true;

        if (cleanCall.contains(cleanTarget) || cleanTarget.contains(cleanCall)) {
            String[] callParts = callPlantId.split("[/:]");
            String[] targetParts = targetPlantId.split("[/:]");
            if (callParts.length > 1 && targetParts.length > 1) {
                String callUnit = callParts[callParts.length - 1].replaceAll("[^a-zA-Z0-9]", "").toLowerCase();
                String targetUnit = targetParts[targetParts.length - 1].replaceAll("[^a-zA-Z0-9]", "").toLowerCase();
                if (!callUnit.isEmpty() && !targetUnit.isEmpty()) {
                    return callUnit.equals(targetUnit) || callUnit.contains(targetUnit) || targetUnit.contains(callUnit);
                }
            }
            return true;
        }
        return false;
    }

    @Override
    public List<java.util.Map<String, Object>> getSleeperRemapAvailableUsers() {
        return getSleeperRemapAvailableUsers(null);
    }

    @Override
    public List<java.util.Map<String, Object>> getSleeperRemapAvailableUsers(String rio) {
        return getSleeperRemapAvailableUsers(rio, null);
    }

    @Override
    public List<java.util.Map<String, Object>> getSleeperRemapAvailableUsers(String rio, String ieRole) {
        String normalizedIeRole = RioUtil.normalizeIeRole(ieRole);
        String targetIeRole = !normalizedIeRole.isEmpty() ? normalizedIeRole : "MAIN_IE";
        Set<Integer> userIds = new java.util.LinkedHashSet<>();

        if ("PROCESS_IE".equals(targetIeRole)) {
            addSleeperUsersByRoleId(userIds, 14);
            addSleeperUsersByRoleName(userIds, "Sleeper Process IE");
            addSleeperUsersByRoleName(userIds, "Process Inspecting Engineer - PSC Sleeper");
        } else {
            try {
                List<Integer> mainIeUserIds = poiIeMappingRepository.findDistinctMainIeUserIds();
                if (mainIeUserIds != null) {
                    for (Integer uid : mainIeUserIds) {
                        if (uid != null) userIds.add(uid);
                    }
                }
            } catch (Exception ignored) {}

            addSleeperUsersByRoleId(userIds, 10);
            addSleeperUsersByRoleName(userIds, "Main IE");
            addSleeperUsersByRoleName(userIds, "Sleeper Main IE");
            addSleeperUsersByRoleName(userIds, "Sleeper IE");
        }

        List<java.util.Map<String, Object>> available = new ArrayList<>();
        if (!userIds.isEmpty()) {
            java.util.Map<String, String> ieProfileRioMap = RioUtil.loadIeProfileRioMap(jdbcTemplate);
            java.util.Map<String, String> rioUserMap = RioUtil.loadRioUserMap(rioUserRepository);

            List<UserMaster> users = userMasterRepository.findAllById(userIds);
            java.util.Map<Integer, List<String>> userRolesMap = RioUtil.loadUserRolesMap(userRoleMasterRepository, users);
            String defaultRole = "PROCESS_IE".equals(targetIeRole) ? "Sleeper Process IE" : "Main IE";
            // Only IEs of the logged-in call desk user's RIO
            String deskRio = RioUtil.loggedInUserRio(rio, ieProfileRioMap, rioUserMap);

            for (UserMaster u : users) {
                String userRio = RioUtil.resolveUserRio(u, ieProfileRioMap, rioUserMap);
                if (!RioUtil.isRioMatching(deskRio, userRio)) {
                    continue;
                }
                List<String> effectiveRoles = RioUtil.resolveEffectiveRoles(u, userRolesMap);
                if (!RioUtil.isProductAndRoleMatching(effectiveRoles, u.getRoleName(), u.getProductType(), "SLEEPER", targetIeRole)) {
                    continue;
                }
                String primaryRole = !effectiveRoles.isEmpty() ? effectiveRoles.get(0) : defaultRole;
                String displayName = u.getFullName() != null && !u.getFullName().isBlank() ? u.getFullName() : u.getUsername();

                java.util.Map<String, Object> emp = new java.util.HashMap<>();
                emp.put("userId", u.getUserId());
                emp.put("employeeCode", u.getEmployeeCode());
                emp.put("fullName", displayName);
                emp.put("name", displayName);
                emp.put("id", u.getUserId());
                emp.put("role", primaryRole);
                emp.put("roleName", u.getRoleName() != null && !u.getRoleName().isBlank()
                        ? u.getRoleName()
                        : (!effectiveRoles.isEmpty() ? String.join(",", effectiveRoles) : defaultRole));
                emp.put("roleNames", effectiveRoles);
                emp.put("productType", u.getProductType());
                emp.put("rio", userRio);
                available.add(emp);
            }
        }
        return available;
    }

    private void addSleeperUsersByRoleId(Set<Integer> userIds, Integer roleId) {
        try {
            List<UserMaster> roleUsers = userMasterRepository.findUsersByRoleId(roleId);
            if (roleUsers != null) {
                for (UserMaster u : roleUsers) {
                    if (u != null && u.getUserId() != null) {
                        userIds.add(u.getUserId());
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private void addSleeperUsersByRoleName(Set<Integer> userIds, String roleName) {
        try {
            List<UserMaster> roleUsers = userMasterRepository.findUsersByRoleNameViaJoin(roleName);
            if (roleUsers != null) {
                for (UserMaster u : roleUsers) {
                    if (u != null && u.getUserId() != null) {
                        userIds.add(u.getUserId());
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    @Override
    public List<String> getMappedMainIeNameByCallNo(String callNo) {
        if (callNo == null || callNo.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        String trimmedCallNo = callNo.trim();
        String targetIeRole = trimmedCallNo.toUpperCase().startsWith("SP") ? "PROCESS_IE" : "MAIN_IE";

        String plantId = null;
        String poiCode = null;
        Long assignedToUser = null;

        // newest first by workflow_transition_id — the assigned IE is the one on the LATEST transaction
        List<SleeperWorkflowTransaction> txList = repository.findByRequestIdOrderByWorkflowTransitionIdDesc(trimmedCallNo);
        if (txList != null && !txList.isEmpty()) {
            for (int i = 0; i < txList.size(); i++) {
                SleeperWorkflowTransaction tx = txList.get(i);
                if (plantId == null && tx.getPlantId() != null && !tx.getPlantId().trim().isEmpty()) {
                    plantId = tx.getPlantId().trim();
                }
                if (poiCode == null && tx.getPoiCode() != null && !tx.getPoiCode().trim().isEmpty()) {
                    poiCode = tx.getPoiCode().trim();
                }
                if (assignedToUser == null && tx.getAssignedToUser() != null) {
                    assignedToUser = tx.getAssignedToUser();
                }
            }
        }

        if (plantId == null || plantId.isEmpty()) {
            Optional<SleeperInspectionCall> optCall = sleeperInspectionCallRepository.findByCallNo(trimmedCallNo);
            if (optCall.isPresent() && optCall.get().getPlantId() != null && !optCall.get().getPlantId().trim().isEmpty()) {
                plantId = optCall.get().getPlantId().trim();
            }
        }

        Set<Integer> mappedUserIds = new java.util.LinkedHashSet<>();
        if (assignedToUser != null) {
            userMasterRepository.findById(assignedToUser.intValue()).ifPresent(assignedUser -> {
                List<UserMaster> singleList = java.util.Collections.singletonList(assignedUser);
                java.util.Map<Integer, List<String>> rolesMap = RioUtil.loadUserRolesMap(userRoleMasterRepository, singleList);
                List<String> effectiveRoles = RioUtil.resolveEffectiveRoles(assignedUser, rolesMap);
                if (RioUtil.isProductAndRoleMatching(effectiveRoles, assignedUser.getRoleName(), assignedUser.getProductType(), "SLEEPER", targetIeRole)) {
                    mappedUserIds.add(assignedUser.getUserId());
                }
            });
        }

        if (mappedUserIds.isEmpty()) {
            List<SleeperPoiIeMapping> mappings = new ArrayList<>();
            if (plantId != null && !plantId.isEmpty()) {
                String cleanPlantId = plantId.replace(":", "").trim();
                String colonPlantId = cleanPlantId.isEmpty() ? "" : (plantId.startsWith(":") ? plantId : ":" + cleanPlantId);
                List<String> plantVariants = new ArrayList<>();
                plantVariants.add(plantId);
                if (!cleanPlantId.isEmpty() && !plantVariants.contains(cleanPlantId)) {
                    plantVariants.add(cleanPlantId);
                }
                if (!colonPlantId.isEmpty() && !plantVariants.contains(colonPlantId)) {
                    plantVariants.add(colonPlantId);
                }

                for (String pv : plantVariants) {
                    if (poiCode != null && !poiCode.isEmpty()) {
                        List<SleeperPoiIeMapping> found = poiIeMappingRepository.findByPoiCodeAndPlantId(poiCode, pv);
                        if (found != null && !found.isEmpty()) {
                            mappings.addAll(found);
                        }
                    }
                    if (mappings.isEmpty()) {
                        List<SleeperPoiIeMapping> found = poiIeMappingRepository.findByPlantId(pv);
                        if (found != null && !found.isEmpty()) {
                            mappings.addAll(found);
                        }
                    }
                    if (!mappings.isEmpty()) {
                        break;
                    }
                }
            }

            if (mappings.isEmpty() && poiCode != null && !poiCode.isEmpty()) {
                List<SleeperPoiIeMapping> found = poiIeMappingRepository.findByPoiCode(poiCode);
                if (found != null && !found.isEmpty()) {
                    mappings.addAll(found);
                }
            }

            for (SleeperPoiIeMapping m : mappings) {
                if (m.getIeUserId() == null) {
                    continue;
                }
                String mappingIeRole = RioUtil.normalizeIeRole(m.getIeType());
                if ("PROCESS_IE".equals(targetIeRole)) {
                    if ("PROCESS_IE".equals(mappingIeRole)) {
                        mappedUserIds.add(m.getIeUserId());
                    }
                } else if (mappingIeRole.isEmpty() || "MAIN_IE".equals(mappingIeRole)) {
                    mappedUserIds.add(m.getIeUserId());
                }
            }
        }

        if (mappedUserIds.isEmpty()) {
            return java.util.Collections.emptyList();
        }

        java.util.Map<Integer, UserMaster> usersById = new java.util.HashMap<>();
        for (UserMaster u : userMasterRepository.findAllById(mappedUserIds)) {
            if (u != null && u.getUserId() != null) {
                usersById.put(u.getUserId(), u);
            }
        }

        List<String> names = new ArrayList<>();
        for (Integer uid : mappedUserIds) {
            UserMaster u = usersById.get(uid);
            if (u != null) {
                String displayName = (u.getFullName() != null && !u.getFullName().isBlank())
                        ? u.getFullName().trim()
                        : (u.getUsername() != null ? u.getUsername().trim() : null);
                if (displayName != null && !displayName.isEmpty() && !names.contains(displayName)) {
                    names.add(displayName);
                }
            }
        }
        return names;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void submitSleeperRemap(SleeperRemapSubmitDto dto) {
        String plantId = dto.getPlantId();
        Integer oldUserId = dto.getOldUserId();
        Integer newUserId = dto.getNewUserId();
        String callNo = dto.getCallNo();

        if (callNo == null || newUserId == null) {
            throw new RuntimeException("Call No and new user ID are required.");
        }

        // Latest transaction = highest workflow_transition_id (the row every dashboard reads).
        // Not by created_date: several rows of a call are often created in the same second.
        List<SleeperWorkflowTransaction> txList = repository.findByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
        SleeperWorkflowTransaction latestTx = (txList != null && !txList.isEmpty()) ? txList.get(0) : null;

        if (plantId == null && latestTx != null) {
            plantId = latestTx.getPlantId();
        }

        // Call value rule: >= Rs 50 lakh to a non-regular IE needs confirmation; note kept as history
        String overrideNote = callValueService.guardManualAssignment(
                com.sarthi.callvalue.CallValueConstants.PRODUCT_SLEEPER, callNo, List.of(newUserId),
                dto.getOverrideConfirmed(), dto.getActionBy());
        if (overrideNote != null && latestTx != null) {
            latestTx.setParkReason(overrideNote);
        }

        // Pending Verification remap: also move the plant's IE mapping from the old IE to the new IE.
        // Verified & Open remap (flag absent/false): only the call is reassigned.
        if (Boolean.TRUE.equals(dto.getUpdatePlantMapping()) && plantId != null) {
            Integer fromUserId = (oldUserId != null && oldUserId > 0)
                    ? oldUserId
                    : (latestTx != null && latestTx.getAssignedToUser() != null
                            ? Integer.valueOf(latestTx.getAssignedToUser().intValue())
                            : null);
            if (fromUserId == null) {
                // Pending Verification calls have no assigned IE yet: use the IE the plant mapping
                // currently gives this call's stage (the same IE Verify would pick).
                fromUserId = resolveCurrentPlantIe(plantId, callNo);
            }
            if (fromUserId == null) {
                log.warn("Sleeper remap {}: no current IE found in plant mapping for plant {}; only the call was reassigned",
                        callNo, plantId);
            } else if (!fromUserId.equals(newUserId)) {
                remapPlantIeMappings(callNo, plantId, fromUserId, newUserId);
            }
        }

        Integer smsOldIeUserId = latestTx != null && latestTx.getAssignedToUser() != null
                ? latestTx.getAssignedToUser().intValue() : oldUserId;
        if (latestTx != null) {
            latestTx.setAssignedToUser(Long.valueOf(newUserId));
            repository.save(latestTx);
        }

        // IC not issued yet: the IC number must carry the new IE's name, not the previous IE's
        sleeperIcNumberSyncService.syncIeSuffix(callNo);

        // SMS to new IE / old IE / vendor / CM (after commit, async; no-op unless enabled)
        callSmsNotifier.callReassigned(callNo, smsOldIeUserId, newUserId);
    }

    /**
     * Moves every mapping row of {@code fromUserId} at the given plant to {@code toUserId}.
     * If the new IE already holds the same IE type at this plant, the old row is removed
     * instead, so no duplicate rows are created. Rows of other IEs are never touched.
     */
    private void remapPlantIeMappings(String callNo, String plantId, Integer fromUserId, Integer toUserId) {
        List<SleeperPoiIeMapping> plantRows = findPlantMappingRows(plantId);

        java.util.Set<String> typesHeldByNewIe = plantRows.stream()
                .filter(m -> toUserId.equals(m.getIeUserId()))
                .map(m -> RioUtil.normalizeIeRole(m.getIeType()))
                .collect(java.util.stream.Collectors.toSet());

        int changed = 0;
        for (SleeperPoiIeMapping m : plantRows) {
            if (!fromUserId.equals(m.getIeUserId())) {
                continue;
            }
            if (typesHeldByNewIe.contains(RioUtil.normalizeIeRole(m.getIeType()))) {
                poiIeMappingRepository.delete(m);
            } else {
                m.setIeUserId(toUserId);
                poiIeMappingRepository.save(m);
            }
            changed++;
        }

        if (changed == 0) {
            log.warn("Sleeper remap {}: IE {} has no mapping rows at plant {}; only the call was reassigned",
                    callNo, fromUserId, plantId);
        }
    }

    /**
     * Returns the IE currently mapped to the plant for this call's stage
     * (stage taken from the call number prefix and normalized with RioUtil, e.g. SF/SR -> Main IE, SP -> Process IE).
     */
    private Integer resolveCurrentPlantIe(String plantId, String callNo) {
        java.util.regex.Matcher stage = java.util.regex.Pattern.compile("^[A-Za-z]+").matcher(callNo.trim());
        if (!stage.find()) {
            return null;
        }
        String stageIeRole = RioUtil.normalizeIeRole(stage.group());
        return findPlantMappingRows(plantId).stream()
                .filter(m -> m.getIeUserId() != null)
                .filter(m -> stageIeRole.equals(RioUtil.normalizeIeRole(m.getIeType())))
                .min(java.util.Comparator.comparing(SleeperPoiIeMapping::getId,
                        java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .map(SleeperPoiIeMapping::getIeUserId)
                .orElse(null);
    }

    /**
     * Loads the plant's mapping rows using the same plant-id spellings the Call Desk uses to show
     * the mapped IE (as sent, without ':' and with a leading ':'), without duplicates.
     */
    private List<SleeperPoiIeMapping> findPlantMappingRows(String plantId) {
        String trimmed = plantId.trim();
        String cleanPlantId = trimmed.replace(":", "").trim();
        java.util.LinkedHashSet<String> variants = new java.util.LinkedHashSet<>();
        variants.add(trimmed);
        if (!cleanPlantId.isEmpty()) {
            variants.add(cleanPlantId);
            variants.add(trimmed.startsWith(":") ? trimmed : ":" + cleanPlantId);
        }

        java.util.Map<Long, SleeperPoiIeMapping> rowsById = new java.util.LinkedHashMap<>();
        for (String variant : variants) {
            List<SleeperPoiIeMapping> found = poiIeMappingRepository.findByPlantId(variant);
            if (found != null) {
                found.forEach(m -> rowsById.putIfAbsent(m.getId(), m));
            }
        }
        return new ArrayList<>(rowsById.values());
    }

    private boolean shouldValidateSleeperIeRio(SleeperWorkflowTransaction current, String actionRaw) {
        if (current == null || current.getWorkflowId() == null || current.getWorkflowId() != 2) {
            return false;
        }
        String action = actionRaw != null ? actionRaw.trim().toUpperCase() : "";
        if (action.equals("VERIFY") || action.equals("RETURN_TO_VENDOR") || action.equals("FIX_ROUTING")
                || action.equals("CREATE_CALL") || action.equals("CALL_REGISTERED")
                || action.startsWith("WITHDRAW")) {
            return false;
        }
        String nextRole = current.getNextRole() != null ? current.getNextRole().trim() : "";
        return !nextRole.equalsIgnoreCase("RIO Help Desk") && !nextRole.equalsIgnoreCase("Vendor");
    }

    private void validateSleeperIeCaseRioAccess(Long actionBy, String callNo, SleeperWorkflowTransaction current) {
        if (callNo == null || callNo.isBlank() || sleeperInspectionCallRepository == null || poHeaderRepository == null) {
            return;
        }
        SleeperInspectionCall call = sleeperInspectionCallRepository.findByCallNo(callNo.trim()).orElse(null);
        if (call == null || call.getPoNo() == null || call.getPoNo().isBlank()) {
            return;
        }
        PoHeader poHeader = poHeaderRepository.findFirstByPoNoOrL5PoNo(call.getPoNo().trim()).orElse(null);
        if (poHeader == null || poHeader.getCaseNo() == null || poHeader.getCaseNo().isBlank()) {
            return;
        }
        String plantRio = current != null ? current.getRio() : null;
        if (plantRio == null || plantRio.trim().isEmpty()) {
            String pId = (current != null && current.getPlantId() != null) ? current.getPlantId() : call.getPlantId();
            if (pId != null && !pId.trim().isEmpty() && vendorPlantRepository != null) {
                List<VendorPlant> vpList = vendorPlantRepository.findMatchingPlants(pId.trim());
                if (vpList != null) {
                    for (VendorPlant vp : vpList) {
                        if (vp.getRio() != null && !vp.getRio().trim().isEmpty()) {
                            plantRio = vp.getRio().trim();
                            break;
                        }
                    }
                }
            }
        }
        String resolvedCaseNo = resolveSleeperCaseNo(poHeader.getCaseNo(), plantRio);
        if (resolvedCaseNo == null || resolvedCaseNo.isBlank()) {
            resolvedCaseNo = poHeader.getCaseNo();
        }
        UserMaster actionUser = actionBy != null ? userMasterRepository.findByUserId(Math.toIntExact(actionBy)).orElse(null) : null;
        RioUtil.validateIeCaseRioAccess(
                RioUtil.getAuthenticatedUser(),
                actionUser,
                userRoleMasterRepository,
                jdbcTemplate,
                rioUserRepository,
                resolvedCaseNo,
                callNo
        );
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

    @Override
    public List<SleeperCancelledPaymentCallDto> getCancelledCallsForPayment(String plantId, String vendorCode) {
        String effectivePlantId = (plantId != null && !plantId.trim().isEmpty() && !"1".equals(plantId.trim())) 
                ? plantId.replace(":", "").trim() : null;
        String effectiveVendorCode = (vendorCode != null && !vendorCode.trim().isEmpty()) 
                ? vendorCode.replace(":", "").trim() : null;

        java.util.LinkedHashSet<String> allCallNos = new java.util.LinkedHashSet<>();

        // 1. Batch preload cancellation details (Filtered by vendor if available)
        java.util.Map<String, SleeperCallCancellationDetail> cancelMap = new java.util.HashMap<>();
        if (sleeperCallCancellationDetailRepository != null) {
            try {
                List<SleeperCallCancellationDetail> cancels = (effectiveVendorCode != null && !effectiveVendorCode.isBlank())
                        ? sleeperCallCancellationDetailRepository.findByVendorCode(effectiveVendorCode)
                        : sleeperCallCancellationDetailRepository.findAll();
                if (cancels != null) {
                    cancels.forEach(cd -> {
                        if (cd.getCallNumber() != null && !cd.getCallNumber().isBlank()) {
                            String cn = cd.getCallNumber().trim();
                            allCallNos.add(cn);
                            cancelMap.put(cn, cd);
                        }
                    });
                }
            } catch (Exception ex) {
                log.warn("Error reading sleeper_call_cancellation_details: {}", ex.getMessage());
            }
        }

        // 2. Batch preload sleeper vendor financial liabilities (Filtered by vendor if available)
        java.util.Map<String, SleeperVendorFinancialLiability> liabilityMap = new java.util.HashMap<>();
        if (sleeperVendorFinancialLiabilityRepository != null) {
            try {
                List<SleeperVendorFinancialLiability> liabs = (effectiveVendorCode != null && !effectiveVendorCode.isBlank())
                        ? sleeperVendorFinancialLiabilityRepository.findByVendorCode(effectiveVendorCode)
                        : sleeperVendorFinancialLiabilityRepository.findAll();
                if (liabs != null) {
                    liabs.forEach(l -> {
                        if (l.getCallNumber() != null && !l.getCallNumber().isBlank()) {
                            String cn = l.getCallNumber().trim();
                            allCallNos.add(cn);
                            liabilityMap.put(cn, l);
                        }
                    });
                }
            } catch (Exception ex) {
                log.warn("Error reading sleeper_vendor_financial_liability: {}", ex.getMessage());
            }
        }

        // If no candidate calls exist, return empty immediately (instant response)
        if (allCallNos.isEmpty()) {
            return new ArrayList<>();
        }

        List<String> callNoList = new java.util.ArrayList<>(allCallNos);

        // 3. Fast indexed batch fetch SleeperWorkflowTransactions for only candidate calls
        java.util.Map<String, SleeperWorkflowTransaction> txMap = new java.util.HashMap<>();
        if (repository != null && !callNoList.isEmpty()) {
            try {
                List<SleeperWorkflowTransaction> txList = repository.findByRequestIdIn(callNoList);
                if (txList != null) {
                    txList.forEach(t -> {
                        if (t.getRequestId() != null && !t.getRequestId().isBlank()) {
                            String reqId = t.getRequestId().trim();
                            SleeperWorkflowTransaction existing = txMap.get(reqId);
                            if (existing == null || (t.getWorkflowTransitionId() != null && (existing.getWorkflowTransitionId() == null || t.getWorkflowTransitionId() > existing.getWorkflowTransitionId()))) {
                                txMap.put(reqId, t);
                            }
                        }
                    });
                }
            } catch (Exception ex) {
                log.warn("Error reading cancelled sleeper workflow transactions: {}", ex.getMessage());
            }
        }

        // 4. Batch fetch SleeperInspectionCalls in a single query (Eliminates N+1)
        java.util.Map<String, SleeperInspectionCall> callMap = new java.util.HashMap<>();
        if (sleeperInspectionCallRepository != null && !callNoList.isEmpty()) {
            try {
                List<SleeperInspectionCall> calls = sleeperInspectionCallRepository.findByCallNoIn(callNoList);
                if (calls != null) {
                    calls.forEach(c -> {
                        if (c.getCallNo() != null) callMap.put(c.getCallNo().trim(), c);
                    });
                }
            } catch (Exception ex) {
                log.warn("Error batch fetching SleeperInspectionCalls: {}", ex.getMessage());
            }
        }

        // 5. Batch fetch PoHeaders in a single query (Eliminates N+1)
        java.util.Set<String> poNos = new java.util.HashSet<>();
        callMap.values().forEach(c -> {
            if (c.getPoNo() != null && !c.getPoNo().isBlank()) {
                String barePoNo = c.getPoNo().contains("/") ? c.getPoNo().split("/")[0].trim() : c.getPoNo().trim();
                if (!barePoNo.isBlank()) poNos.add(barePoNo);
            }
        });
        java.util.Map<String, PoHeader> poHeaderMap = new java.util.HashMap<>();
        if (poHeaderRepository != null && !poNos.isEmpty()) {
            try {
                List<PoHeader> headers = poHeaderRepository.findByPoNoIn(new java.util.ArrayList<>(poNos));
                if (headers != null) {
                    headers.forEach(h -> {
                        if (h.getPoNo() != null) poHeaderMap.put(h.getPoNo().trim(), h);
                    });
                }
            } catch (Exception ex) {
                log.warn("Error batch fetching PoHeaders: {}", ex.getMessage());
            }
        }

        // 6. Preload VendorPlants map (Eliminates N+1)
        java.util.Map<String, com.sarthi.Sleeper.entity.VendorPlant> vendorPlantMap = new java.util.HashMap<>();
        if (vendorPlantRepository != null) {
            try {
                vendorPlantRepository.findAll().forEach(vp -> {
                    if (vp.getPlantId() != null) {
                        vendorPlantMap.put(vp.getPlantId().trim(), vp);
                        vendorPlantMap.put(vp.getPlantId().replace(":", "").trim(), vp);
                    }
                });
            } catch (Exception ex) {
                log.warn("Error preloading VendorPlants: {}", ex.getMessage());
            }
        }

        List<SleeperCancelledPaymentCallDto> result = new ArrayList<>();

        for (String callNo : allCallNos) {
            SleeperInspectionCall callEntity = callMap.get(callNo);
            SleeperWorkflowTransaction latestTx = txMap.get(callNo);
            SleeperCallCancellationDetail cancelDetail = cancelMap.get(callNo);
            SleeperVendorFinancialLiability liability = liabilityMap.get(callNo);

            String callPlantId = null;
            if (callEntity != null && callEntity.getPlantId() != null && !callEntity.getPlantId().isBlank()) {
                callPlantId = callEntity.getPlantId();
            } else if (latestTx != null && latestTx.getPlantId() != null) {
                callPlantId = latestTx.getPlantId();
            }

            String callVendorCode = null;
            if (cancelDetail != null && cancelDetail.getVendorCode() != null && !cancelDetail.getVendorCode().isBlank()) {
                callVendorCode = cancelDetail.getVendorCode();
            } else if (latestTx != null && latestTx.getVendorCode() != null) {
                callVendorCode = latestTx.getVendorCode();
            }

            // Apply vendor filter if provided
            if (effectiveVendorCode != null && !effectiveVendorCode.isBlank()) {
                String cleanCallVendor = (callVendorCode != null) ? callVendorCode.replace(":", "").trim() : "";
                String cleanReqVendor = effectiveVendorCode.replace(":", "").trim();
                if (!cleanCallVendor.equalsIgnoreCase(cleanReqVendor) 
                        && !cleanCallVendor.toLowerCase().contains(cleanReqVendor.toLowerCase())
                        && !cleanReqVendor.toLowerCase().contains(cleanCallVendor.toLowerCase())) {
                    continue;
                }
            }

            // Apply plant filter if provided
            if (effectivePlantId != null && !effectivePlantId.isBlank()) {
                String cleanCallPlant = (callPlantId != null) ? callPlantId.replace(":", "").trim() : "";
                if (!cleanCallPlant.equalsIgnoreCase(effectivePlantId)) {
                    continue;
                }
            }

            double base = 0.0;
            boolean isNonChargeable = false;
            String cancelRemarks = (latestTx != null) ? latestTx.getRemarks() : null;
            String action = (latestTx != null) ? latestTx.getAction() : "CANCEL";
            Long txId = (latestTx != null) ? latestTx.getWorkflowTransitionId() : 0L;
            java.time.LocalDateTime createdDate = (latestTx != null && latestTx.getCreatedDate() != null) ? latestTx.getCreatedDate() : java.time.LocalDateTime.now();
            String documentName = null;

            if (cancelDetail != null) {
                if (cancelDetail.getDocumentName() != null && !cancelDetail.getDocumentName().isBlank()) {
                    documentName = cancelDetail.getDocumentName();
                }
                if ("NON_CHARGEABLE".equalsIgnoreCase(cancelDetail.getCancellationBasis())) {
                    isNonChargeable = true;
                    base = 0.0;
                } else {
                    if (cancelDetail.getFinalCancellationCharges() != null) {
                        base = cancelDetail.getFinalCancellationCharges().doubleValue();
                    } else if (cancelDetail.getCalculatedCharges() != null) {
                        base = cancelDetail.getCalculatedCharges().doubleValue();
                    }
                }
                if (cancelRemarks == null && cancelDetail.getCancellationDescription() != null) {
                    cancelRemarks = cancelDetail.getCancellationDescription();
                }
            }

            if (cancelRemarks != null) {
                String rem = cancelRemarks.toUpperCase();
                if (rem.contains("NON_CHARGEABLE") || rem.contains("NON-CHARGEABLE")) {
                    isNonChargeable = true;
                    base = 0.0;
                }
            }

            if (base == 0.0 && !isNonChargeable && liability != null && liability.getAmount() != null) {
                base = liability.getAmount().doubleValue() / 1.18;
            }

            // Skip non-chargeable calls or zero charges
            if (isNonChargeable || base <= 0.0) {
                continue;
            }

            SleeperCancelledPaymentCallDto dto = new SleeperCancelledPaymentCallDto();
            dto.setWorkflowTransitionId(txId != null ? txId.intValue() : 0);
            dto.setCallNo(callNo);
            dto.setStatus("CANCELLED");
            dto.setCancelRemarks(cancelRemarks);
            dto.setAction(action);
            dto.setPlantId(callPlantId);
            dto.setVendorCode(callVendorCode != null ? callVendorCode : vendorCode);
            dto.setCreatedDate(createdDate);
            dto.setDocumentName(documentName);

            String plantRio = (latestTx != null) ? latestTx.getRio() : null;
            if ((plantRio == null || plantRio.isBlank()) && callPlantId != null) {
                String cleanPId = callPlantId.replace(":", "").trim();
                com.sarthi.Sleeper.entity.VendorPlant vp = vendorPlantMap.get(cleanPId);
                if (vp == null) {
                    vp = vendorPlantMap.get(callPlantId);
                }
                if (vp != null && vp.getRio() != null) {
                    plantRio = vp.getRio().trim();
                }
            }
            dto.setRio(plantRio);

            if (callEntity != null) {
                dto.setPoNo(callEntity.getPoNo());
                long off = callEntity.getTotalOffered() != null ? callEntity.getTotalOffered().longValue() : 0L;
                long rej = callEntity.getTotalRejected() != null ? callEntity.getTotalRejected().longValue() : 0L;
                dto.setOfferedQty(off + rej);
                dto.setCallDate(callEntity.getCreatedAt() != null ? callEntity.getCreatedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) : null);
                dto.setSleeperType(callEntity.getSleeperType());

                // Fetch Case No using plant RIO logic from preloaded map
                String rawPoNo = callEntity.getPoNo();
                String barePoNo = rawPoNo;
                if (barePoNo != null && barePoNo.contains("/")) {
                    barePoNo = barePoNo.split("/")[0].trim();
                }
                if (barePoNo != null) {
                    PoHeader header = poHeaderMap.get(barePoNo);
                    if (header != null && header.getCaseNo() != null) {
                        String matchedCaseNo = resolveSleeperCaseNo(header.getCaseNo(), plantRio);
                        dto.setIbsCaseNo(matchedCaseNo != null ? matchedCaseNo : header.getCaseNo());
                    }
                }
            }

            // Determine RIO Email
            String rioEmail = "nrinspn.fin@rites.com";
            if (plantRio != null) {
                String uRio = plantRio.toUpperCase();
                if (uRio.contains("EAST") || uRio.contains("ER")) rioEmail = "callletter.er@rites.com";
                else if (uRio.contains("WEST") || uRio.contains("WR")) rioEmail = "dfo.wrio@rites.com";
                else if (uRio.contains("SOUTH") || uRio.contains("SR")) rioEmail = "dfo.srio@rites.com";
                else if (uRio.contains("CENT") || uRio.contains("CR")) rioEmail = "dfo.crio@rites.com";
                else if (uRio.contains("NORTH") || uRio.contains("NR")) rioEmail = "nrinspn.fin@rites.com";
            }
            dto.setRioEmail(rioEmail);

            double gst = Math.round((base * 18.0) / 100.0);
            dto.setBasePayableAmount(base);
            dto.setGst(gst);
            dto.setTotalPayableAmount(base + gst);
            dto.setBankAccountDetails("SBI A/c: 39482910482, IFSC: SBIN0001234, Branch: RITES Central");
            dto.setPaymentReason("Cancellation");
            dto.setChargeType("Cancellation");

            String paymentStatus = "Payment Pending";
            if (liability != null && liability.getPaymentStatus() != null) {
                String ps = liability.getPaymentStatus().trim();
                if ("PAID".equalsIgnoreCase(ps) 
                        || "COMPLETED".equalsIgnoreCase(ps) 
                        || "PAYMENT COMPLETED".equalsIgnoreCase(ps) 
                        || "APPROVED".equalsIgnoreCase(ps) 
                        || "Approved by RITES Finance".equalsIgnoreCase(ps)) {
                    paymentStatus = "Approved by RITES Finance";
                } else if ("PENDING".equalsIgnoreCase(ps) || "PAYMENT PENDING".equalsIgnoreCase(ps)) {
                    paymentStatus = "Payment Pending";
                } else if (!ps.isEmpty()) {
                    paymentStatus = ps;
                }
            }
            dto.setPaymentStatus(paymentStatus);

            result.add(dto);
        }
        return result;
    }

    @Override
    // Runs outside any caller transaction: getCancelledCallsForPayment swallows repository errors, and inside
    // submitInspectionCall's transaction a swallowed error still marks it rollback-only and loses the save.
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public boolean isPlantBlockedForCallRaising(String plantId, String vendorCode) {
        List<SleeperCancelledPaymentCallDto> list = getCancelledCallsForPayment(plantId, vendorCode);
        for (SleeperCancelledPaymentCallDto item : list) {
            boolean isChargeable = (item.getTotalPayableAmount() != null && item.getTotalPayableAmount() > 0);
            if (isChargeable) {
                String status = item.getPaymentStatus();
                if (status == null || (!"Approved by RITES Finance".equalsIgnoreCase(status) 
                        && !"APPROVED".equalsIgnoreCase(status)
                        && !"PAID".equalsIgnoreCase(status)
                        && !"COMPLETED".equalsIgnoreCase(status)
                        && !"PAYMENT COMPLETED".equalsIgnoreCase(status))) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public SleeperCallCancellationDetail getCancellationDetails(String callNo) {
        if (sleeperCallCancellationDetailRepository != null && callNo != null) {
            return sleeperCallCancellationDetailRepository.findByCallNumber(callNo.trim()).orElse(null);
        }
        return null;
    }

    // ─── IBS Payment Verification Proxy ──────────────────────────────────────────

    private static final String IBS_GET_BILL_DETAILS_URL =
            "https://ritesinsp.com/IBS2MobileAPI/Sarthi/get-bill-details";

    private String getIbsBearerToken() {
        String envToken = System.getenv("IBS_BEARER_TOKEN");
        if (envToken != null && !envToken.isBlank()) return envToken;
        return "Basic cmltZXMtc2FydGhpOnNhclRISUBAc3BlcmkyNg==";
    }

    @Override
    public java.util.Map<String, Object> verifyIbsPayment(String caseNo, String callDate, int ibsCallSno) {
        try {
            org.springframework.web.client.RestTemplate restTemplate = new org.springframework.web.client.RestTemplate();

            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
            headers.setBearerAuth(getIbsBearerToken());

            java.util.Map<String, Object> requestBody = new java.util.HashMap<>();
            requestBody.put("caseNo", caseNo);
            requestBody.put("callRecvDt", com.sarthi.util.IbsDateFormat.toIbsDate(callDate)); // IBS needs yyyy-MM-dd
            requestBody.put("callSno", ibsCallSno);

            org.springframework.http.HttpEntity<java.util.Map<String, Object>> entity =
                    new org.springframework.http.HttpEntity<>(requestBody, headers);

            @SuppressWarnings("unchecked")
            org.springframework.http.ResponseEntity<java.util.Map> response =
                    restTemplate.postForEntity(IBS_GET_BILL_DETAILS_URL, entity, java.util.Map.class);

            if (response.getBody() != null) {
                return (java.util.Map<String, Object>) response.getBody();
            }
        } catch (Exception e) {
            log.error("Error calling IBS get-bill-details API for Sleeper caseNo={}, callDate={}, ibsCallSno={}: {}",
                    caseNo, callDate, ibsCallSno, e.getMessage());
            java.util.Map<String, Object> errorResp = new java.util.HashMap<>();
            errorResp.put("resultFlag", 0);
            errorResp.put("message", "Failed to reach IBS API: " + e.getMessage());
            errorResp.put("bill_details", java.util.Collections.emptyList());
            errorResp.put("payment_details", java.util.Collections.emptyList());
            errorResp.put("bill_details_error", e.getMessage());
            errorResp.put("payment_details_error", null);
            return errorResp;
        }
        java.util.Map<String, Object> empty = new java.util.HashMap<>();
        empty.put("resultFlag", 0);
        empty.put("message", "No response from IBS API");
        empty.put("bill_details", java.util.Collections.emptyList());
        empty.put("payment_details", java.util.Collections.emptyList());
        return empty;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void markPaymentApprovedByIbs(String callNo) {
        if (callNo == null || callNo.isBlank()) return;
        String cleanCallNo = callNo.trim();

        if (sleeperVendorFinancialLiabilityRepository != null) {
            Optional<SleeperVendorFinancialLiability> liabOpt =
                    sleeperVendorFinancialLiabilityRepository.findByCallNumber(cleanCallNo);

            SleeperVendorFinancialLiability liability;
            if (liabOpt.isPresent()) {
                liability = liabOpt.get();
            } else {
                liability = new SleeperVendorFinancialLiability();
                liability.setCallNumber(cleanCallNo);
                if (sleeperCallCancellationDetailRepository != null) {
                    sleeperCallCancellationDetailRepository.findByCallNumber(cleanCallNo)
                            .ifPresent(cd -> {
                                liability.setVendorCode(cd.getVendorCode());
                                if (cd.getFinalCancellationCharges() != null) {
                                    BigDecimal totalWithGst = cd.getFinalCancellationCharges()
                                            .multiply(BigDecimal.valueOf(1.18))
                                            .setScale(2, java.math.RoundingMode.HALF_UP);
                                    liability.setAmount(totalWithGst);
                                }
                            });
                }
            }
            liability.setPaymentStatus("Approved by RITES Finance");
            liability.setLiabilityType("CANCELLATION_CHARGES");
            sleeperVendorFinancialLiabilityRepository.saveAndFlush(liability);
            log.info("Payment marked as 'Approved by RITES Finance' for call {} via IBS verification in sleeper_vendor_financial_liability.", cleanCallNo);
        }
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void revertToInspection(String requestId, Integer deletedBy) {
        if (requestId == null || requestId.trim().isEmpty()) {
            throw new IllegalArgumentException("Request ID is required");
        }
        String normalizedRequestId = requestId.trim();

        // Fetch PO No and Certificate No if available for delete history
        String certificateNo = null;
        String poNo = null;
        LocalDateTime inspectionCreatedOn = null;
        try {
            if (sleeperInspectionCompleteDetailsRepository != null) {
                Optional<SleeperInspectionCompleteDetails> detOpt = sleeperInspectionCompleteDetailsRepository.findFirstByCallNoOrderByCreatedOnDesc(normalizedRequestId);
                if (detOpt.isPresent()) {
                    certificateNo = detOpt.get().getCertificateNo();
                    poNo = detOpt.get().getPoNo();
                    inspectionCreatedOn = detOpt.get().getCreatedOn();
                }
            }
        } catch (Exception ex) {
            log.warn("Error fetching inspection details for Sleeper {}: {}", normalizedRequestId, ex.getMessage());
        }

        // 1. Delete workflow transitions with action/status related to IC_ISSUE, COMPLETED, FINISH
        // and record each in WorkflowDeleteHistory (mirrors ERC & Railpad)
        List<SleeperWorkflowTransaction> transitions = repository.findByRequestIdOrderByWorkflowTransitionIdDesc(normalizedRequestId);
        if (transitions != null && !transitions.isEmpty()) {
            Date now = new Date();
            for (SleeperWorkflowTransaction tx : transitions) {
                String action = (tx.getAction() != null) ? tx.getAction().toUpperCase() : "";
                String jobStatus = (tx.getJobStatus() != null) ? tx.getJobStatus().toUpperCase() : "";
                String status = (tx.getStatus() != null) ? tx.getStatus().toUpperCase() : "";

                if (action.contains("IC_ISSUE") || action.contains("FINISH") || action.contains("COMPLETED")
                        || jobStatus.contains("IC_ISSUE") || jobStatus.contains("COMPLETED") || jobStatus.contains("FINISH")
                        || status.contains("IC_ISSUE") || status.contains("COMPLETED") || status.contains("FINISH")) {

                    if (workflowDeleteHistoryRepository != null) {
                        try {
                            WorkflowDeleteHistory history = new WorkflowDeleteHistory();
                            history.setRequestId(normalizedRequestId);
                            history.setRequestType("SLEEPER");
                            history.setWorkflowTransitionId(tx.getWorkflowTransitionId());
                            if (tx.getWorkflowId() != null) history.setWorkflowId(tx.getWorkflowId().intValue());
                            history.setCurrentRole(tx.getCurrentRole());
                            history.setNextRole(tx.getNextRole());
                            history.setStatus(tx.getStatus());
                            history.setAction(tx.getAction());
                            history.setRemarks(tx.getRemarks());
                            if (tx.getCreatedBy() != null) history.setCreatedBy(tx.getCreatedBy().intValue());
                            if (tx.getModifiedBy() != null) history.setModifiedBy(tx.getModifiedBy().intValue());
                            if (tx.getAssignedToUser() != null) history.setAssignedToUser(tx.getAssignedToUser().intValue());
                            history.setJobStatus(tx.getJobStatus());
                            history.setRio(tx.getRio());
                            if (tx.getCreatedDate() != null) {
                                history.setTransitionCreatedDate(java.sql.Timestamp.valueOf(tx.getCreatedDate()));
                            }
                            history.setPoNo(poNo);
                            history.setCertificateNo(certificateNo);
                            history.setInspectionCreatedOn(inspectionCreatedOn);
                            history.setDeletedBy(deletedBy);
                            history.setDeletedOn(now);
                            workflowDeleteHistoryRepository.save(history);
                        } catch (Exception ex) {
                            log.warn("Error saving workflow delete history for Sleeper call {}: {}", normalizedRequestId, ex.getMessage());
                        }
                    }

                    repository.delete(tx);
                }
            }
        }

        // 2. Delete from sleeper_final_ic_save_changes
        try {
            if (sleeperFinalIcSaveChangesRepository != null) {
                List<SleeperFinalIcSaveChanges> saves = sleeperFinalIcSaveChangesRepository.findAllByIcNumberFlexible(normalizedRequestId);
                if (saves != null && !saves.isEmpty()) {
                    sleeperFinalIcSaveChangesRepository.deleteAll(saves);
                }
            }
        } catch (Exception ex) {
            log.warn("Error deleting sleeper_final_ic_save_changes for {}: {}", normalizedRequestId, ex.getMessage());
        }

        // 3. Delete from sleeper_inspection_complete_details if present
        try {
            if (sleeperInspectionCompleteDetailsRepository != null) {
                sleeperInspectionCompleteDetailsRepository.findFirstByCallNoOrderByCreatedOnDesc(normalizedRequestId)
                        .ifPresent(sleeperInspectionCompleteDetailsRepository::delete);
            }
        } catch (Exception ex) {
            log.warn("Error deleting sleeper_inspection_complete_details for {}: {}", normalizedRequestId, ex.getMessage());
        }

        // 4. Update SleeperInspectionCall status back to "Pending for verification"
        try {
            if (sleeperInspectionCallRepository != null) {
                sleeperInspectionCallRepository.findByCallNo(normalizedRequestId).ifPresent(ic -> {
                    ic.setStatus("Pending for verification");
                    sleeperInspectionCallRepository.save(ic);
                });
            }
        } catch (Exception ex) {
            log.warn("Error updating sleeper_inspection_call status for {}: {}", normalizedRequestId, ex.getMessage());
        }
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void revertToIcIssuance(String requestId, Integer deletedBy) {
        if (requestId == null || requestId.trim().isEmpty()) {
            throw new IllegalArgumentException("Request ID is required");
        }
        String normalizedRequestId = requestId.trim();

        // Retrieve certificate No & PO No if exists
        String certNo = null;
        String poNo = null;
        LocalDateTime inspectionCreatedOn = null;
        try {
            if (sleeperInspectionCompleteDetailsRepository != null) {
                Optional<SleeperInspectionCompleteDetails> detOpt = sleeperInspectionCompleteDetailsRepository.findFirstByCallNoOrderByCreatedOnDesc(normalizedRequestId);
                if (detOpt.isPresent()) {
                    if (detOpt.get().getCertificateNo() != null) certNo = detOpt.get().getCertificateNo().trim();
                    poNo = detOpt.get().getPoNo();
                    inspectionCreatedOn = detOpt.get().getCreatedOn();
                } else {
                    certNo = sleeperInspectionCompleteDetailsRepository.findCertificateNoByCallNo(normalizedRequestId);
                }
            }
        } catch (Exception ex) {
            log.warn("Could not find certNo for Sleeper {}: {}", normalizedRequestId, ex.getMessage());
        }

        // 1. Delete completion / e-signed transaction from sleeper_workflow_transaction and record history
        List<SleeperWorkflowTransaction> transitions = repository.findByRequestIdOrderByWorkflowTransitionIdDesc(normalizedRequestId);
        if (transitions != null && !transitions.isEmpty()) {
            SleeperWorkflowTransaction latest = transitions.get(0);
            String action = (latest.getAction() != null) ? latest.getAction().toUpperCase() : "";
            String jobStatus = (latest.getJobStatus() != null) ? latest.getJobStatus().toUpperCase() : "";
            String status = (latest.getStatus() != null) ? latest.getStatus().toUpperCase() : "";

            if (action.contains("IC_GENERATION") || action.contains("GENERATE_IC") || action.contains("DSC_SIGN") || action.contains("SIGN")
                    || jobStatus.contains("IC_GENERATION") || jobStatus.contains("COMPLETED") || status.contains("COMPLETED")) {

                if (workflowDeleteHistoryRepository != null) {
                    try {
                        WorkflowDeleteHistory history = new WorkflowDeleteHistory();
                        history.setRequestId(normalizedRequestId);
                        history.setRequestType("SLEEPER");
                        history.setWorkflowTransitionId(latest.getWorkflowTransitionId());
                        if (latest.getWorkflowId() != null) history.setWorkflowId(latest.getWorkflowId().intValue());
                        history.setCurrentRole(latest.getCurrentRole());
                        history.setNextRole(latest.getNextRole());
                        history.setStatus(latest.getStatus());
                        history.setAction(latest.getAction());
                        history.setRemarks(latest.getRemarks());
                        if (latest.getCreatedBy() != null) history.setCreatedBy(latest.getCreatedBy().intValue());
                        if (latest.getModifiedBy() != null) history.setModifiedBy(latest.getModifiedBy().intValue());
                        if (latest.getAssignedToUser() != null) history.setAssignedToUser(latest.getAssignedToUser().intValue());
                        history.setJobStatus(latest.getJobStatus());
                        history.setRio(latest.getRio());
                        if (latest.getCreatedDate() != null) {
                            history.setTransitionCreatedDate(java.sql.Timestamp.valueOf(latest.getCreatedDate()));
                        }
                        history.setPoNo(poNo);
                        history.setCertificateNo(certNo);
                        history.setInspectionCreatedOn(inspectionCreatedOn);
                        history.setDeletedBy(deletedBy);
                        history.setDeletedOn(new Date());
                        workflowDeleteHistoryRepository.save(history);
                    } catch (Exception ex) {
                        log.warn("Error saving workflow delete history in Sleeper revertToIcIssuance for {}: {}", normalizedRequestId, ex.getMessage());
                    }
                }

                repository.delete(latest);
            }
        }

        // 2. Delete from sleeper_final_ic_edit
        try {
            if (sleeperFinalIcEditRepository != null) {
                sleeperFinalIcEditRepository.findByIcNumber(normalizedRequestId).ifPresent(sleeperFinalIcEditRepository::delete);
                if (certNo != null && !certNo.isBlank()) {
                    sleeperFinalIcEditRepository.findByIcNumber(certNo.trim()).ifPresent(sleeperFinalIcEditRepository::delete);
                }
            }
        } catch (Exception ex) {
            log.warn("Error deleting sleeper_final_ic_edit for {}: {}", normalizedRequestId, ex.getMessage());
        }

        // 3. Delete from certificate_storage
        try {
            if (certificateStorageRepository != null) {
                certificateStorageRepository.findByCallNumber(normalizedRequestId).ifPresent(certificateStorageRepository::delete);
                if (certNo != null && !certNo.isBlank()) {
                    certificateStorageRepository.findByIcNumber(certNo.trim()).ifPresent(certificateStorageRepository::delete);
                }
            }
        } catch (Exception ex) {
            log.warn("Error deleting certificate_storage for {}: {}", normalizedRequestId, ex.getMessage());
        }
    }
}
