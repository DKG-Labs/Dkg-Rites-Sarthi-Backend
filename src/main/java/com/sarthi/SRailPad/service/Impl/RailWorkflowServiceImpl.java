package com.sarthi.SRailPad.service.Impl;

import com.sarthi.SRailPad.dto.RailTransitionActionReqDto;
import com.sarthi.SRailPad.dto.RailWorkflowTransactionDto;
import com.sarthi.SRailPad.entity.RailTransitionMaster;
import com.sarthi.SRailPad.entity.RailWorkflowTransaction;
import com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping;
import com.sarthi.SRailPad.entity.raipadMapping.RailPoiIeMapping;
import com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants;
import com.sarthi.SRailPad.repository.*;
import com.sarthi.SRailPad.service.RailWorkflowService;
import com.sarthi.Sleeper.entity.SleeperTransitionMaster;
import com.sarthi.constant.AppConstant;
import com.sarthi.entity.IEFieldsMapping;
import com.sarthi.entity.RoleMaster;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.repository.*;
import com.sarthi.entity.UserMaster;
import com.sarthi.SRailPad.entity.RailCallCancellationDetail;
import com.sarthi.SRailPad.entity.RailVendorFinancialLiability;
import com.sarthi.SRailPad.dto.RailpadRemapSubmitDto;
import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCompleteDetails;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCompleteDetailsRepository;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCallRepository;
import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionSchedule;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionScheduleRepository;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionBatchRepository;
import com.sarthi.util.NotificationService;
import com.sarthi.util.RioUtil;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sarthi.entity.WorkflowDeleteHistory;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Service
@Slf4j
@AllArgsConstructor
public class RailWorkflowServiceImpl implements RailWorkflowService {


    private RailModuleRepository railModuleRepository;
    private RailTransitionMasterRepository railTransitionMasterRepository;
    private RailWorkflowTransactionRepository railWorkflowTransactionRepository;
    @org.springframework.beans.factory.annotation.Autowired
    private com.sarthi.callvalue.service.CallValueService callValueService;
    private RailWorkflowRepository railWorkflowRepository;

    private UserMasterRepository userMasterRepository;
    private UserRoleMasterRepository userRoleMasterRepository;
    private RoleMasterRepository roleMasterRepository;
    private RailPoiIeMappingRepository poiIeMappingRepository;
    private RailVendorPlantsRepository railVendorPlantsRepository;
    private RailPadPincodePoIMappingRepository railPadPincodePoIMappingRepository;

    private IeFieldsMappingRepository ieFieldsMappingRepository;

    private RioUserRepository rioUserRepository;

    private RailInspectionCompleteDetailsRepository railInspectionCompleteDetailsRepository;
    private RailInspectionCallRepository railInspectionCallRepository;
    private RailIcNumberSyncService railIcNumberSyncService;
    private com.sarthi.notification.sms.CallSmsNotifier callSmsNotifier;

    @org.springframework.beans.factory.annotation.Autowired
    private com.sarthi.mapping.PlantRioValidator plantRioValidator;

    /** Material diversion: consume / release diverted balance. Lazy to avoid a dependency cycle. */
    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private com.sarthi.SRailPad.diversion.service.RailDiversionService railDiversionService;
    private com.sarthi.repository.VendorMasterRepository vendorMasterRepository;
    private PoHeaderRepository poHeaderRepository;
    private com.sarthi.repository.PoItemRepository poItemRepository;
    private PincodePoIMappingRepository pincodePoIMappingRepository;

    private NotificationService notificationService;
    private RailCallCancellationDetailRepository railCallCancellationDetailRepository;
    private RailVendorFinancialLiabilityRepository railVendorFinancialLiabilityRepository;
    private com.sarthi.repository.IbsCallRegistrationRepository ibsCallRegistrationRepository;
    private RailInspectionBatchRepository railInspectionBatchRepository;
    private RailInspectionScheduleRepository railInspectionScheduleRepository;
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
    private com.sarthi.SRailPad.repository.inspectionCall.RailpadProcessIcSaveChangesRepository railpadProcessIcSaveChangesRepository;
    private com.sarthi.SRailPad.repository.inspectionCall.RailpadFinalIcSaveChangesRepository railpadFinalIcSaveChangesRepository;
    private com.sarthi.SRailPad.repository.inspectionCall.RailpadProcessIcEditRepository railpadProcessIcEditRepository;
    private com.sarthi.SRailPad.repository.inspectionCall.RailpadFinalIcEditRepository railpadFinalIcEditRepository;
    private com.sarthi.repository.certificate.CertificateStorageRepository certificateStorageRepository;
    private WorkflowDeleteHistoryRepository workflowDeleteHistoryRepository;
    private com.sarthi.service.CallIeStatusSnapshotService callIeStatusSnapshotService;

    @Override
    @Transactional
    public RailWorkflowTransactionDto initiateWorkflow(
            String requestId,
            Long moduleId,
            Long workflowId,
            Long createdBy,
            String vendorCode,
            String plantId,
            String shift) {

        // VALIDATE WORKFLOW + MODULE
        if (!workflowId.equals(2L)) {

            validateWorkflowAndModule(
                    workflowId,
                    moduleId);
        }

        RailWorkflowTransaction tx =
                new RailWorkflowTransaction();


        String rawVendorCode = vendorCode != null ? vendorCode.trim() : "";
        String cleanVendorCode = rawVendorCode.startsWith(":") ? rawVendorCode.substring(1) : rawVendorCode;
        String colonVendorCode = rawVendorCode.startsWith(":") ? rawVendorCode : ":" + rawVendorCode;

        String rawPlantId = plantId != null ? plantId.trim() : "";
        String cleanPlantId = rawPlantId.startsWith(":") ? rawPlantId.substring(1) : rawPlantId;
        String colonPlantId = rawPlantId.startsWith(":") ? rawPlantId : ":" + rawPlantId;

        com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants plant =
                railVendorPlantsRepository.findByPlantId(rawPlantId)
                .orElseGet(() -> railVendorPlantsRepository.findByPlantId(cleanPlantId)
                .orElseGet(() -> railVendorPlantsRepository.findByPlantId(colonPlantId).orElse(null)));

        String companyName = (plant != null && plant.getCompanyName() != null) ? plant.getCompanyName() : "";

        // FETCH POI USING VENDOR CODE AND COMPANY NAME WITH MULTI-LEVEL FALLBACK
        RailPadPincodePoIMapping mapping = null;

        if (companyName != null && !companyName.isEmpty()) {
            mapping = railPadPincodePoIMappingRepository
                    .findByVendorCodeAndCompanyName(rawVendorCode, companyName)
                    .orElseGet(() -> railPadPincodePoIMappingRepository.findByVendorCodeAndCompanyName(colonVendorCode, companyName)
                    .orElseGet(() -> railPadPincodePoIMappingRepository.findByVendorCodeAndCompanyName(cleanVendorCode, companyName)
                    .orElse(null)));
        }

        if (mapping == null) {
            mapping = railPadPincodePoIMappingRepository
                    .findByVendorCode(rawVendorCode)
                    .orElseGet(() -> railPadPincodePoIMappingRepository.findByVendorCode(colonVendorCode)
                    .orElseGet(() -> railPadPincodePoIMappingRepository.findByVendorCode(cleanVendorCode)
                    .orElse(null)));
        }

        if (mapping == null && plant != null && plant.getCompanyName() != null && !plant.getCompanyName().isEmpty()) {
            List<RailPadPincodePoIMapping> listByComp = railPadPincodePoIMappingRepository.findByCompanyName(plant.getCompanyName());
            if (listByComp != null && !listByComp.isEmpty()) {
                mapping = listByComp.get(0);
            }
        }

        if (mapping == null) {
            List<RailPadPincodePoIMapping> allMappings = railPadPincodePoIMappingRepository.findAll();
            mapping = allMappings.stream()
                    .filter(m -> m.getVendorCode() != null && (m.getVendorCode().contains(cleanVendorCode) || cleanVendorCode.contains(m.getVendorCode().replace(":", ""))))
                    .findFirst()
                    .orElseGet(() -> allMappings.isEmpty() ? null : allMappings.get(0));
        }

        if (mapping == null) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "No Main ie has been mapped for this plant id"
                    )
            );
        }

        String poiCode = mapping.getPoiCode();

        // 1. Call Raising: check if Main IE is mapped to the vendor plant/POI
        // If not mapped, allow call creation so it stays in Call Desk queue for manual remapping/verification
        if (workflowId != null && workflowId.equals(2L)) {
            boolean hasMainIe = poiIeMappingRepository.hasMainIeMapping(rawPlantId, cleanPlantId, colonPlantId, poiCode);
            if (!hasMainIe) {
                System.out.println("⚠️ Railpad call " + requestId + ": No Main IE mapped yet. Call will queue in Call Desk for manual verification.");
            }
        }

        // 2. Production Declaration fails if no Process IE is mapped to the company/plant
        if (workflowId != null && workflowId.equals(1L) && Long.valueOf(3L).equals(moduleId)) {
            boolean hasProcessIe = poiIeMappingRepository.hasProcessIeMapping(rawPlantId, cleanPlantId, colonPlantId, poiCode);
            if (!hasProcessIe) {
                throw new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "No Process IE has been mapped for this plant ID"
                        )
                );
            }
        }


        String initialAction =
                workflowId.equals(2L)
                        ? "CREATED"
                        : "CREATE";


        RailTransitionMaster transition =
                railTransitionMasterRepository
                        .findFirstByWorkflowIdAndCurrentActionOrderByTransitionOrderAsc(
                                workflowId.intValue(),
                                initialAction
                        )
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Transition not configured"));



        tx.setRequestId(requestId);

        tx.setWorkflowId(workflowId);

        //tx.setModuleId(moduleId);
        if (!workflowId.equals(2L)) {

            tx.setModuleId(moduleId);

        } else {

            tx.setModuleId(null);
        }

        tx.setVendorCode(vendorCode);

        tx.setPlantId(plantId);

        tx.setPoiCode(mapping.getPoiCode());



        tx.setAction(
                transition.getCurrentAction());

        tx.setStatus(
                transition.getCurrentAction());

        tx.setJobStatus(
                transition.getCurrentAction());


        tx.setCurrentRole(
                getRoleName(
                        transition.getCurrentRoleId()));

        tx.setNextRole(
                getRoleName(
                        transition.getNextRoleId()));

        if (workflowId.equals(1L)) {
            if (moduleId != null && (moduleId.equals(3L) || moduleId.equals(2L))) { // 2 = Raw Material Source, 3 = Production Declaration
                tx.setNextRole("Rail Process IE");
            } else {
                tx.setNextRole("Rail Main IE");
            }
        }



        if (workflowId.equals(2L)
                && transition.getNextRoleId() != null
                && transition.getNextRoleId().equals(2)) {

            String rio = (plant != null && plant.getRio() != null && !plant.getRio().isBlank())
                    ? plant.getRio().trim()
                    : null;

            if (rio == null || rio.isBlank()) {
                String pincode = mapping.getPinCode();
                String product = "Rail Pad";
                String stage = "F";

                Optional<IEFieldsMapping> ieMapOpt = ieFieldsMappingRepository
                        .findByPlantPincodeAndProductAndStageMatch(pincode, product, stage);
                if (ieMapOpt.isPresent() && ieMapOpt.get().getRio() != null) {
                    rio = ieMapOpt.get().getRio().trim();
                }
            }

            if (rio == null || rio.isBlank()) {
                rio = "NRIO"; // Default fallback if not mapped
            }

            tx.setRio(rio);
            tx.setAssignedToUser(null);
            String productType = "Rail Pad";
            try {
                notificationService.sendInspectionCallAssignedToRio(productType, rio, requestId);
            } catch (Exception e) {
                log.warn("Could not send RIO notification for {}: {}", requestId, e.getMessage());
            }

        }



        tx.setCreatedBy(createdBy);

        tx.setCreatedDate(LocalDateTime.now());

        tx.setShift(shift);


        RailWorkflowTransaction saved =
                railWorkflowTransactionRepository.save(tx);

        // DIRECT CALL FORWARDING: If a Main IE is mapped, auto-forward to Rail Main IE
        if (workflowId != null && workflowId.equals(2L)) {
            String pId = rawPlantId != null ? rawPlantId.trim() : "";
            List<RailPoiIeMapping> mMappings = poiIeMappingRepository.findMappingsByPlantOrPoiAndIeType(pId, mapping.getPoiCode(), "MAIN_IE");
            if (mMappings != null && !mMappings.isEmpty() && mMappings.get(0).getIeUserId() != null) {
                Long targetAssignedUser = mMappings.get(0).getIeUserId().longValue();

                // Call value rule: >= Rs 50 lakh (incl. GST) needs a Regular IE, else park at Call Desk
                com.sarthi.callvalue.dto.AssignmentDecision decision = callValueService.checkAutoAssignment(
                        com.sarthi.callvalue.CallValueConstants.PRODUCT_RAIL_PAD, requestId,
                        List.of(targetAssignedUser.intValue()));
                saved.setCallValue(decision.callValue());
                saved.setParkReason(decision.parkReason());
                saved = railWorkflowTransactionRepository.save(saved);
                if (decision.parked()) {
                    return mapToResponse(saved);
                }

                RailWorkflowTransaction verifiedTx = new RailWorkflowTransaction();
                verifiedTx.setRequestId(requestId);
                verifiedTx.setWorkflowId(2L);
                verifiedTx.setVendorCode(vendorCode);
                verifiedTx.setPlantId(plantId);
                verifiedTx.setPoiCode(mapping.getPoiCode());
                verifiedTx.setShift(shift);
                verifiedTx.setRio(tx.getRio());
                verifiedTx.setCurrentRole("RIO Help Desk");
                verifiedTx.setNextRole("Rail Main IE");
                verifiedTx.setAction("VERIFY");
                verifiedTx.setStatus(AppConstant.PENDING_TYPE);
                verifiedTx.setJobStatus(determineJobStatus("VERIFY"));
                verifiedTx.setAssignedToUser(targetAssignedUser);
                verifiedTx.setCreatedBy(createdBy);
                verifiedTx.setModifiedBy(createdBy);
                verifiedTx.setCreatedDate(LocalDateTime.now());
                RailWorkflowTransaction savedVerified = railWorkflowTransactionRepository.save(verifiedTx);
                try {
                    notificationService.sendRailPadCallRegisteredNotification(requestId, plantId, "CALL_REGISTERED");
                } catch (Exception ne) {}
                return mapToResponse(savedVerified);
            }
        }

        return mapToResponse(saved);
    }


/*
    @Override
    public RailWorkflowTransactionDto performTransitionAction(
            RailTransitionActionReqDto req) {

        RailWorkflowTransaction current =
                railWorkflowTransactionRepository
                        .findById(Math.toIntExact(req.getWorkflowTransitionId()))
                        .orElseThrow(() ->
                                new RuntimeException("Workflow not found"));

        // Validate logged-in user role
        validateNextRole(
                req.getActionBy(),
                current.getNextRole());

        Integer currentRoleId =
                getRoleId(current.getNextRole());

        RailTransitionMaster transition =
                railTransitionMasterRepository.findByWorkflowIdAndCurrentRoleIdAndNextAction(
                        Math.toIntExact(current.getWorkflowId()),
                currentRoleId,
                req.getAction()
        ).orElseThrow(() ->
                                new RuntimeException(
                                        "Transition not configured"));

        RailWorkflowTransaction tx =
                new RailWorkflowTransaction();

        tx.setWorkflowId(current.getWorkflowId());

        tx.setModuleId(current.getModuleId());

        tx.setRequestId(current.getRequestId());

        tx.setShift(req.getShift());

        // NEXT ACTION
        tx.setAction(transition.getNextAction());

        tx.setRemarks(req.getRemarks());

        tx.setVendorCode(current.getVendorCode());

        tx.setPlantId(current.getPlantId());

        tx.setPoiCode(current.getPoiCode());

        // CURRENT ROLE
        tx.setCurrentRole(
                getRoleName(
                        transition.getCurrentRoleId()));

        // NEXT ROLE
        if (transition.getNextRoleId() != null) {

            tx.setNextRole(
                    getRoleName(
                            transition.getNextRoleId()));
        }

        tx.setCreatedBy(current.getCreatedBy());

        tx.setModifiedBy(req.getActionBy());

        tx.setAssignedToUser(req.getActionBy());

        tx.setCreatedDate(LocalDateTime.now());

        tx.setUpdatedDate(LocalDateTime.now());


        // STATUS LOGIC

        if ("VERIFY".equalsIgnoreCase(
                transition.getNextAction())) {

            tx.setStatus("COMPLETED");

            tx.setJobStatus("COMPLETED");

        }
        else if ("RETURN_TO_VENDOR".equalsIgnoreCase(
                transition.getNextAction())) {

            tx.setStatus("RETURNED");

            tx.setJobStatus("RETURNED");

        }
        else {

            tx.setStatus("PENDING");

            tx.setJobStatus("PENDING");
        }


        RailWorkflowTransaction saved =
                railWorkflowTransactionRepository.save(tx);

        return mapToResponse(saved);
    } */


    @Override
    @Transactional
    public RailWorkflowTransactionDto performTransitionAction(
            RailTransitionActionReqDto req) {

        RailWorkflowTransaction current = null;

        // 1. First priority: Check if workflowTransitionId is provided, valid, and matches moduleId
        if (req.getWorkflowTransitionId() != null && req.getWorkflowTransitionId() > 0) {
            RailWorkflowTransaction txById = railWorkflowTransactionRepository
                    .findById(Math.toIntExact(req.getWorkflowTransitionId()))
                    .orElse(null);
            if (txById != null && (req.getModuleId() == null || req.getModuleId().equals(txById.getModuleId()))) {
                current = txById;
            }
        }

        // 2. Second priority: Find by requestId (filtered by moduleId if provided)
        if (current == null && req.getRequestId() != null && !req.getRequestId().isEmpty()) {
            List<RailWorkflowTransaction> allTx = railWorkflowTransactionRepository.findByRequestIdOrderByCreatedDateAsc(req.getRequestId());
            if (allTx != null && !allTx.isEmpty()) {
                if (req.getModuleId() != null) {
                    List<RailWorkflowTransaction> moduleTx = allTx.stream()
                            .filter(t -> t.getModuleId() != null && t.getModuleId().equals(req.getModuleId()))
                            .collect(java.util.stream.Collectors.toList());
                    if (!moduleTx.isEmpty()) {
                        current = moduleTx.get(moduleTx.size() - 1);
                    }
                }
                if (current == null) {
                    current = allTx.get(allTx.size() - 1);
                }
            }
        }

        if (current == null) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Workflow transition not found"
                    )
            );
        }

        // Verify that the transaction is not already in a terminal state
        if (("COMPLETED".equalsIgnoreCase(current.getStatus()) || "COMPLETED".equalsIgnoreCase(current.getJobStatus())) 
            && !req.getAction().equalsIgnoreCase("IC_ISSUE") 
            && !req.getAction().equalsIgnoreCase("IC_GENERATION")
            && !req.getAction().equalsIgnoreCase("DSC_SIGN_IC")
            && !req.getAction().equalsIgnoreCase("GENERATE_IC")
            && !req.getAction().equalsIgnoreCase("SEND_CALL_TO_IBS")
            && !req.getAction().equalsIgnoreCase("SEND CALL TO IBS")
            && !req.getAction().equalsIgnoreCase("SENT_TO_IBS")
            && !req.getAction().equalsIgnoreCase("CLOSE_CALL")
            && !req.getAction().equalsIgnoreCase("CLOSED")) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "This inspection has already been finished."
                    )
            );
        }

        if ("SEND_CALL_TO_IBS".equalsIgnoreCase(current.getStatus()) || "CLOSED".equalsIgnoreCase(current.getJobStatus()) || "CLOSED".equalsIgnoreCase(current.getStatus())) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "This inspection call has already been closed and sent to IBS."
                    )
            );
        }

        if (shouldValidateRailIeRio(current, req.getAction())) {
            String targetCallNo = (req.getRequestId() != null && !req.getRequestId().trim().isEmpty())
                    ? req.getRequestId().trim() : current.getRequestId();
            validateRailIeCaseRioAccess(req.getActionBy(), targetCallNo);
        }



        // Strict Assigned User Verification for in-progress / initiated calls
        if (current.getAssignedToUser() != null && req.getActionBy() != null) {
            Long assignedUserId = current.getAssignedToUser();
            Long actionBy = req.getActionBy();
            
            if (!actionBy.equals(assignedUserId) && !"Rail Vendor".equalsIgnoreCase(current.getNextRole())) {
                boolean isSuperAdmin = userMasterRepository.findById(Math.toIntExact(actionBy))
                        .map(u -> u.getRoleName() != null && (u.getRoleName().toUpperCase().contains("ADMIN") || u.getRoleName().toUpperCase().contains("SUPER")))
                        .orElse(false);
                if (!isSuperAdmin) {
                    throw new BusinessException(
                            new ErrorDetails(
                                    AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "This inspection call is assigned to and in progress with another Inspector (IE)."
                            )
                    );
                }
            }
        }

        if(current.getWorkflowId() == 1) {
            boolean isDirectlyAssigned = current.getAssignedToUser() != null 
                    && req.getActionBy() != null 
                    && current.getAssignedToUser().equals(req.getActionBy());

            if (!isDirectlyAssigned) {
                Long modId = req.getModuleId() != null ? req.getModuleId() : current.getModuleId();
                String requiredIeType = (modId != null && modId == 3) ? "Process IE" : "Main IE";

                boolean exists = poiIeMappingRepository
                        .existsByPoiCodeAndPlantIdAndIeUserIdAndIeType(
                                current.getPoiCode(),
                                current.getPlantId(),
                                Math.toIntExact(req.getActionBy()),
                                requiredIeType
                        );

                if (!exists && current.getPlantId() != null) {
                    List<RailPoiIeMapping> userMappings = poiIeMappingRepository
                            .findByIeUserId(Math.toIntExact(req.getActionBy()));
                    exists = userMappings.stream().anyMatch(m ->
                            m.getIeType() != null &&
                            (m.getIeType().replace(" ", "_").equalsIgnoreCase(requiredIeType.replace(" ", "_")) ||
                             m.getIeType().toLowerCase().contains(requiredIeType.toLowerCase()))
                    );
                }

                if (!exists) {
                    exists = userMasterRepository.findById(Math.toIntExact(req.getActionBy()))
                            .map(u -> u.getRoleName() != null && u.getRoleName().toLowerCase().contains("ie"))
                            .orElse(false);
                }

                if(!exists){
                    throw new BusinessException(
                            new ErrorDetails(
                                    AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "User not mapped as " + requiredIeType
                            )
                    );
                }
            }
        }


        else if(current.getWorkflowId() == 2
                && "RIO Help Desk".equalsIgnoreCase(current.getNextRole())) {

            String employeeCode =
                    userMasterRepository
                            .findEmployeeCodeByUserId(
                                    Math.toIntExact(req.getActionBy()));

            if(employeeCode == null){
                throw new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Employee code not found for user"
                        )
                );
            }

            boolean exists =
                    rioUserRepository.existsByRioAndEmployeeCode(
                            current.getRio(),
                            employeeCode);

            if(!exists){
                throw new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "User is not mapped to this RIO"
                        )
                );
            }
        }


        else if (current.getWorkflowId() == 2
                && (current.getNextRole() == null || current.getNextRole().toLowerCase().contains("main") || current.getNextRole().toLowerCase().contains("ie"))) {

            boolean isDirectlyAssigned = current.getAssignedToUser() != null 
                    && req.getActionBy() != null 
                    && current.getAssignedToUser().equals(req.getActionBy());

            if (!isDirectlyAssigned) {
                boolean exists = poiIeMappingRepository
                        .existsByPoiCodeAndPlantIdAndIeUserIdAndIeType(
                                current.getPoiCode(),
                                current.getPlantId(),
                                Math.toIntExact(req.getActionBy()),
                                "Main IE"
                        );

                if (!exists) {
                    // Fallback check: handle "MAIN_IE", "Main IE", or "MAIN" in rail_poi_ie_mapping
                    List<RailPoiIeMapping> userMappings = poiIeMappingRepository
                            .findByIeUserId(Math.toIntExact(req.getActionBy()));
                    exists = userMappings.stream().anyMatch(m ->
                            m.getIeType() != null &&
                            (m.getIeType().replace(" ", "_").equalsIgnoreCase("MAIN_IE") ||
                             m.getIeType().toLowerCase().contains("main"))
                    );
                }

                if (!exists) {
                    exists = userMasterRepository.findById(Math.toIntExact(req.getActionBy()))
                            .map(u -> u.getRoleName() != null && (u.getRoleName().toLowerCase().contains("main ie") || u.getRoleName().toLowerCase().contains("ie")))
                            .orElse(false);
                }

                if (!exists) {
                    throw new BusinessException(
                            new ErrorDetails(
                                    AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "User is not mapped as Main IE"
                            )
                    );
                }
            }
        }

        String status = null;



//        if(current.getWorkflowId() == 1){
//            status = determineJobStatus(req.getAction());
//        }

        RailWorkflowTransaction tx =
                new RailWorkflowTransaction();

        tx.setRequestId(req.getRequestId());
        tx.setModuleId(req.getModuleId());
        tx.setWorkflowId(current.getWorkflowId());

        tx.setAction(req.getAction());
        tx.setStatus(status);
        tx.setRemarks(req.getRemarks());

        tx.setShift(current.getShift());
        tx.setPoiCode(current.getPoiCode());
        tx.setPlantId(current.getPlantId());
        tx.setVendorCode(current.getVendorCode());



        RailTransitionMaster transition = null;

        if ((req.getAction().equalsIgnoreCase("VERIFY_MATERIAL_AVAILABILITY") && "NO".equalsIgnoreCase(req.getMaterialAvailable()))
                || req.getAction().equalsIgnoreCase("CANCEL_CALL")
                || req.getAction().equalsIgnoreCase("CANCELLED")) {
            
            tx.setCurrentRole(current.getNextRole() != null ? current.getNextRole() : current.getCurrentRole());
            tx.setNextRole(null);
            tx.setStatus("CANCELLED");
            tx.setJobStatus("CANCELLED");
            tx.setAction("VERIFY_MATERIAL_AVAILABILITY");

            String cancelRemarks = req.getRemarks() != null && !req.getRemarks().isEmpty()
                    ? req.getRemarks()
                    : "Cancelled - Material Not Available";
            tx.setRemarks(cancelRemarks);

            // 1. Update rail_inspection_call status to CANCELLED
            try {
                Optional<RailInspectionCall> icOpt = railInspectionCallRepository.findByCallNo(req.getRequestId());
                if (icOpt.isPresent()) {
                    RailInspectionCall ic = icOpt.get();
                    ic.setStatus("CANCELLED");
                    railInspectionCallRepository.save(ic);
                    // Material diversion: cancelled DIVERTED call gives its reserved qty back
                    if ("DIVERTED".equalsIgnoreCase(ic.getCallCategory())) {
                        railDiversionService.releaseForCall(ic.getCallNo());
                    }
                }
            } catch (Exception ex) {
                System.err.println("⚠️ Could not update RailInspectionCall status: " + ex.getMessage());
            }

            // 2. Release/Reset batch quantities for this call in rail_inspection_batch
            try {
                if (jdbcTemplate != null) {
                    jdbcTemplate.update(
                            "UPDATE rail_inspection_batch b " +
                            "JOIN rail_inspection_lot l ON b.lot_id = l.id " +
                            "JOIN rail_inspection_call c ON l.inspection_call_id = c.id " +
                            "SET b.qty_to_use = 0, b.quantity = 0, b.balance_qty = 0 " +
                            "WHERE c.call_no = ?",
                            req.getRequestId()
                    );
                }
            } catch (Exception ex) {
                System.err.println("⚠️ Could not reset rail_inspection_batch quantities: " + ex.getMessage());
            }

            // 3. Save to rail_call_cancellation_details
            try {
                String dynamicVendorCode = req.getVendorCode();
                if (dynamicVendorCode == null || dynamicVendorCode.isEmpty()) {
                    dynamicVendorCode = current.getVendorCode() != null ? current.getVendorCode() : "";
                }

                String creatorId = req.getActionBy() != null ? String.valueOf(req.getActionBy()) :
                                  (req.getUpdatedBy() != null ? req.getUpdatedBy() : null);

                RailCallCancellationDetail cancellationDetail = new RailCallCancellationDetail();
                cancellationDetail.setCallNumber(req.getRequestId());
                cancellationDetail.setVendorCode(dynamicVendorCode);
                cancellationDetail.setCancellationBasis(req.getCancellationBasis() != null ? req.getCancellationBasis() : "NON_CHARGEABLE");
                cancellationDetail.setVisitStatus(req.getVisitStatus());
                cancellationDetail.setReasons(req.getCancellationReasons() != null ? String.join("; ", req.getCancellationReasons()) : req.getRemarks());
                cancellationDetail.setCancellationDescription(req.getCancellationDescription());
                cancellationDetail.setMaterialValue(req.getMaterialValue());
                cancellationDetail.setPercentage(req.getCancellationPercentage());
                cancellationDetail.setCalculatedCharges(req.getCalculatedCharges());
                cancellationDetail.setMaximumCap(req.getMaximumCap());
                cancellationDetail.setFinalCancellationCharges(req.getFinalCancellationCharges() != null ? req.getFinalCancellationCharges() : java.math.BigDecimal.ZERO);
                cancellationDetail.setDocumentName(req.getDocumentName());
                cancellationDetail.setActionBy(req.getActionBy() != null ? req.getActionBy() : 0L);
                cancellationDetail.setCreatedBy(creatorId);
                cancellationDetail.setUpdatedBy(creatorId);

                railCallCancellationDetailRepository.save(cancellationDetail);

                // 4. If CHARGEABLE and charges > 0, log vendor financial liability
                if ("CHARGEABLE".equalsIgnoreCase(req.getCancellationBasis()) && 
                    req.getFinalCancellationCharges() != null && 
                    req.getFinalCancellationCharges().compareTo(java.math.BigDecimal.ZERO) > 0) {

                    RailVendorFinancialLiability liability = new RailVendorFinancialLiability();
                    liability.setCallNumber(req.getRequestId());
                    liability.setVendorCode(dynamicVendorCode);
                    liability.setLiabilityType("CANCELLATION_CHARGES");
                    liability.setAmount(req.getFinalCancellationCharges());
                    liability.setPaymentStatus("PENDING");
                    liability.setCreatedBy(creatorId);
                    liability.setUpdatedBy(creatorId);

                    railVendorFinancialLiabilityRepository.save(liability);
                }
            } catch (Exception ex) {
                System.err.println("⚠️ Failed to persist RailCallCancellationDetail / RailVendorFinancialLiability: " + ex.getMessage());
            }

            tx.setCreatedBy(current.getCreatedBy());
            tx.setModifiedBy(req.getActionBy());
            tx.setCreatedDate(LocalDateTime.now());
            tx.setUpdatedDate(LocalDateTime.now());

            RailWorkflowTransaction saved = railWorkflowTransactionRepository.save(tx);
            return mapToResponse(saved);
        } else if (req.getAction().equalsIgnoreCase("SEND_CALL_TO_IBS")
                || req.getAction().equalsIgnoreCase("SEND CALL TO IBS")
                || req.getAction().equalsIgnoreCase("SENT_TO_IBS")
                || req.getAction().equalsIgnoreCase("CLOSE_CALL")
                || req.getAction().equalsIgnoreCase("CLOSED")) {
            
            tx.setCurrentRole(current.getNextRole() != null ? current.getNextRole() : (current.getCurrentRole() != null ? current.getCurrentRole() : "Main IE"));
            tx.setNextRole(null);
            tx.setStatus("SEND_CALL_TO_IBS");
            tx.setJobStatus("CLOSED");
            tx.setAction("SEND_CALL_TO_IBS");
            
            // Sync with IBS registration if ibsCallRegistrationRepository exists
            try {
                if (ibsCallRegistrationRepository != null) {
                    String reqId = req.getRequestId();
                    var ibsList = ibsCallRegistrationRepository.findByCallNumber(reqId);
                    if (ibsList != null && !ibsList.isEmpty()) {
                        var ibsEntry = ibsList.get(0);
                        ibsEntry.setStatus("SUCCESS");
                        ibsEntry.setReason(req.getRemarks() != null ? req.getRemarks() : "Call sent to IBS by IE");
                        ibsEntry.setAcknowledgedAt(LocalDateTime.now());
                        ibsCallRegistrationRepository.save(ibsEntry);
                    }
                }
            } catch (Exception ex) {
                log.warn("Could not update IBS registration for Railpad call {}: {}", req.getRequestId(), ex.getMessage());
            }

            // Sync with RailInspectionCall entity status
            try {
                if (railInspectionCallRepository != null) {
                    var icOpt = railInspectionCallRepository.findByCallNo(req.getRequestId());
                    if (icOpt.isPresent()) {
                        var ic = icOpt.get();
                        ic.setStatus("SEND_CALL_TO_IBS");
                        railInspectionCallRepository.save(ic);
                    }
                }
            } catch (Exception ex) {
                log.warn("Failed to update RailInspectionCall status to SEND_CALL_TO_IBS: {}", ex.getMessage());
            }

            tx.setCreatedBy(current.getCreatedBy());
            tx.setModifiedBy(req.getActionBy());
            tx.setCreatedDate(LocalDateTime.now());
            tx.setUpdatedDate(LocalDateTime.now());

            RailWorkflowTransaction saved = railWorkflowTransactionRepository.save(tx);
            return mapToResponse(saved);

        } else if (req.getAction().equalsIgnoreCase("IC_ISSUE") 
                || req.getAction().equalsIgnoreCase("IC_GENERATION")
                || req.getAction().equalsIgnoreCase("GENERATE_IC")
                || req.getAction().equalsIgnoreCase("DSC_SIGN_IC")) {
            
            transition = new RailTransitionMaster();
            transition.setNextRoleId(null); // Keep it in a terminal state
            tx.setCurrentRole(current.getNextRole() != null ? current.getNextRole() : current.getCurrentRole());
            tx.setStatus(AppConstant.COMPLETED_TYPE);
            tx.setJobStatus(AppConstant.COMPLETED_TYPE);

            // Material diversion: IC issued for a DIVERTED call -> accepted qty consumed, rejected part released
            if (!req.getAction().equalsIgnoreCase("IC_ISSUE")) {
                railInspectionCallRepository.findByCallNo(tx.getRequestId())
                        .filter(c -> "DIVERTED".equalsIgnoreCase(c.getCallCategory()))
                        .ifPresent(c -> railDiversionService.consumeForCall(c.getCallNo(), null));
            }

        } else if(current.getWorkflowId().equals(2L)) {

            List<RailTransitionMaster> transitions =
                    railTransitionMasterRepository
                            .findByWorkflowIdAndCurrentRoleIdAndCurrentAction(
                                    current.getWorkflowId().intValue(),
                                    getRoleId(current.getNextRole()),
                                    req.getAction()
                            );

            if(transitions.size() == 1){

                transition = transitions.get(0);

            } else {

                List<RailTransitionMaster> trans = null;

                if(req.getAction().equalsIgnoreCase("PO_VERIFICATION")
                        || req.getAction().equalsIgnoreCase("MAIN_IE_SCHEDULE_CALL")
                        || req.getAction().equalsIgnoreCase("PAUSE")
                        || req.getAction().equalsIgnoreCase("FINISH")
                        || req.getAction().equalsIgnoreCase("RESUME")
                        || req.getAction().equalsIgnoreCase("WITHHELD")
                        || req.getAction().equalsIgnoreCase("RESCHEDULE_CALL")) {

                    trans =
                            railTransitionMasterRepository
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
                            .orElseThrow(() -> new BusinessException(
                                    new ErrorDetails(
                                            AppConstant.ERROR_CODE_RESOURCE,
                                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                            AppConstant.ERROR_TYPE_VALIDATION,
                                            "Transition not configured for action: " + req.getAction()
                                    )));

                    tx.setCurrentRole(current.getNextRole());
                }
            }

            tx.setCurrentRole(current.getNextRole());
            if(current.getWorkflowId() == 2) {
                tx.setJobStatus(determineJobStatus(req.getAction()));
            }

            if(transition == null) {
                throw new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "No valid transition found for action: " + req.getAction()
                        ));
            }

            if(transition.getNextRoleId() != null) {

                tx.setNextRole(
                        getRoleName(
                                transition.getNextRoleId()));
            }

            if(transition.getNextRoleId() == null) {

                tx.setStatus(AppConstant.COMPLETED_TYPE);

            } else {

                tx.setStatus(AppConstant.PENDING_TYPE);
            }

            if(transition.getNextRoleId() != null
                    && transition.getNextRoleId().equals(2)) {

                RailPadPincodePoIMapping mapping =
                        railPadPincodePoIMappingRepository
                                .findByVendorCode(current.getVendorCode())
                                .orElseThrow(() -> new BusinessException(
                                        new ErrorDetails(
                                                AppConstant.ERROR_CODE_RESOURCE,
                                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                                AppConstant.ERROR_TYPE_VALIDATION,
                                                "Vendor mapping not found"
                                        )
                                ));

                String stage = "F";
                String product = "Rail Pad";

                String pinCode = mapping.getPinCode();

                IEFieldsMapping map = ieFieldsMappingRepository
                        .findByPlantPincodeAndProductAndStageMatch(
                                pinCode,
                                product,
                                stage
                        )
                        .orElseThrow(() -> new BusinessException(
                                new ErrorDetails(
                                        AppConstant.ERROR_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "No IE mapping found"
                                )
                        ));

                String rio = map.getRio();

                tx.setRio(rio);
            }

        } else {
            Long modId = req.getModuleId() != null ? req.getModuleId() : current.getModuleId();
            String ieRole = (modId != null && (modId.equals(3L) || modId.equals(2L))) ? "Rail Process IE" : "Rail Main IE";

            if(req.getAction().equalsIgnoreCase("RETURN_TO_VENDOR")) {

                tx.setCurrentRole(ieRole);
                tx.setNextRole("Rail Vendor");

            }

            else if(req.getAction().equalsIgnoreCase("RESUBMIT")) {
                tx.setCurrentRole("Rail Vendor");
                tx.setNextRole(ieRole);
            } else {
                tx.setCurrentRole(ieRole);
            }

            if ("VERIFY".equalsIgnoreCase(req.getAction())) {
                tx.setStatus("COMPLETED");
                tx.setJobStatus("COMPLETED");
            } else if ("RETURN_TO_VENDOR".equalsIgnoreCase(req.getAction())) {
                tx.setStatus("RETURNED");
                tx.setJobStatus("RETURNED");
            } else if ("RESUBMIT".equalsIgnoreCase(req.getAction())) {
                System.out.println("[Workflow Service] Action is RESUBMIT, setting status to RESUBMITTED");
                tx.setStatus("RESUBMITTED");
                tx.setJobStatus("RESUBMITTED");
            } else {
                tx.setStatus("PENDING");
                tx.setJobStatus("PENDING");
            }
        }

        if (tx.getRio() == null || tx.getRio().isBlank()) {
            tx.setRio(current.getRio());
        }

        // Determine assignedToUser based on nextRole & plant mapping
        Long targetAssignedUser = req.getActionBy();
        if (current.getAssignedToUser() != null) {
            // Retain original assigned IE for in-progress inspections until completion / IC signing
            targetAssignedUser = current.getAssignedToUser();
        } else if ("Rail Main IE".equalsIgnoreCase(tx.getNextRole()) || "VERIFY".equalsIgnoreCase(req.getAction())) {
            String pId = current.getPlantId() != null ? current.getPlantId().trim() : "";
            List<RailPoiIeMapping> mMappings = poiIeMappingRepository.findMappingsByPlantOrPoiAndIeType(pId, current.getPoiCode(), "MAIN_IE");
            if (mMappings != null && !mMappings.isEmpty() && mMappings.get(0).getIeUserId() != null) {
                targetAssignedUser = mMappings.get(0).getIeUserId().longValue();
            }
        } else if ("Rail Process IE".equalsIgnoreCase(tx.getNextRole())) {
            List<RailPoiIeMapping> pMappings = poiIeMappingRepository.findMappingsByPlantOrPoiAndIeType(current.getPlantId(), current.getPoiCode(), "PROCESS_IE");
            if (pMappings != null && !pMappings.isEmpty() && pMappings.get(0).getIeUserId() != null) {
                targetAssignedUser = pMappings.get(0).getIeUserId().longValue();
            }
        }
        // (skip when no IE is mapped and the call falls back to the acting Call Desk user)
        if ("VERIFY".equalsIgnoreCase(req.getAction()) && targetAssignedUser != null
                && !targetAssignedUser.equals(req.getActionBy())) {
            // Call value rule: >= Rs 50 lakh to a non-regular IE needs confirmation; note kept as history
            tx.setParkReason(callValueService.guardManualAssignment(
                    com.sarthi.callvalue.CallValueConstants.PRODUCT_RAIL_PAD, current.getRequestId(),
                    List.of(targetAssignedUser.intValue()), req.getOverrideConfirmed(),
                    req.getActionBy() != null ? req.getActionBy().intValue() : null));
        }
        tx.setAssignedToUser(targetAssignedUser);

        tx.setCreatedBy(current.getCreatedBy());
        tx.setModifiedBy(req.getActionBy());

        tx.setCreatedDate(LocalDateTime.now());
        tx.setUpdatedDate(LocalDateTime.now());

        RailWorkflowTransaction saved =
                railWorkflowTransactionRepository.save(tx);
        if (callIeStatusSnapshotService != null) {
            callIeStatusSnapshotService.captureFromRailTransition(saved);
        }

        if (current.getWorkflowId() == 2
                && "RIO Help Desk".equalsIgnoreCase(current.getNextRole())
                && "VERIFY".equalsIgnoreCase(req.getAction())) {

            notificationService.sendRailPadCallRegisteredNotification(
                    req.getRequestId(),
                    current.getPlantId(),
                    "CALL_REGISTERED"
            );
        }


        // --- Save to inspection_complete_details when Railpad inspection is FINISHED ---
        if ((Long.valueOf(1L).equals(current.getWorkflowId()) || Long.valueOf(2L).equals(current.getWorkflowId())) && "COMPLETED".equalsIgnoreCase(tx.getStatus()) && req.getAction().equalsIgnoreCase("FINISH")) {
            Optional<RailInspectionCall> callOpt = railInspectionCallRepository.findByCallNo(tx.getRequestId());
            if (callOpt.isPresent()) {
                Optional<RailInspectionCompleteDetails> existingOpt = railInspectionCompleteDetailsRepository.findFirstByCallNoOrderByCreatedOnDesc(tx.getRequestId());
                if (existingOpt.isEmpty()) {
                    RailInspectionCall ic = callOpt.get();
                UserMaster user = userMasterRepository.findById(Math.toIntExact(req.getActionBy())).orElse(null);
                
                String userShortName = user != null && user.getShortName() != null ? user.getShortName() : "XX";
                
                String rio = railWorkflowTransactionRepository.findRioByCallNo(tx.getRequestId());
                if (rio == null || rio.trim().isEmpty()) {
                    rio = current.getRio();
                }
                
                RailInspectionCompleteDetails details = new RailInspectionCompleteDetails();
                details.setCallNo(ic.getCallNo());
                details.setPoNo(ic.getPoNo());
                details.setCertificateNo(generateCertificateNo(rio, ic.getCallNo(), userShortName));
                details.setCreatedOn(LocalDateTime.now());
                
                railInspectionCompleteDetailsRepository.save(details);
                }
            }
        }

        return mapToResponse(saved);
    }

    private String generateCertificateNo(String rioName, String callNo, String userShortName) {
        String rioFirstLetter = (rioName != null && !rioName.trim().isEmpty())
                ? rioName.trim().substring(0, 1).toUpperCase()
                : "X";
        String userSuffix = (userShortName != null && !userShortName.trim().isEmpty())
                ? userShortName.trim().toUpperCase()
                : "XX";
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

            case "INITIATE_CALL":
                return "INITIATED";

            case "PO_VERIFICATION":
                return "PO_VERIFICATION";

            case "FINISH":
            case "COMPLETED":
                return "COMPLETED";

            case "RESUBMIT":
                return "RESUBMITTED";

            case "PAUSE":
                return "PAUSED";

            case "WITHHELD":
                return "WITHHELD";

            case "RESUME":
                return "RESUME";

            case "IC_ISSUE":
                return "IC_ISSUE";

            case "IC_GENERATION":
                return "GENERATED";

            default:
                return "PENDING";
        }
    }


    private RailWorkflowTransactionDto mapToResponse(RailWorkflowTransaction tx) {
        return mapToResponse(tx, new java.util.HashMap<>());
    }

    @SuppressWarnings("unchecked")
    private RailWorkflowTransactionDto mapToResponse(RailWorkflowTransaction tx, java.util.Map<String, Object> cache) {
        if (cache == null) {
            cache = new java.util.HashMap<>();
        }

        RailWorkflowTransactionDto dto = new RailWorkflowTransactionDto();

        dto.setWorkflowTransitionId(Long.valueOf(tx.getWorkflowTransitionId()));
        dto.setWorkflowId(tx.getWorkflowId());
        dto.setModuleId(tx.getModuleId());
        dto.setRequestId(tx.getRequestId());
        dto.setAction(tx.getAction());
        dto.setStatus(tx.getStatus());
        dto.setRemarks(tx.getRemarks());
        dto.setParkReason(tx.getParkReason());
        dto.setCallValue(tx.getCallValue());
        dto.setCurrentRole(tx.getCurrentRole());
        dto.setNextRole(tx.getNextRole());
        dto.setShift(tx.getShift());
        dto.setVendorCode(tx.getVendorCode());
        dto.setCreatedDate(tx.getCreatedDate());
        dto.setUpdatedDate(tx.getUpdatedDate());
        
        String vendorNameCacheKey = "vendorName_" + (tx.getVendorCode() != null ? tx.getVendorCode() : "") + "_" + (tx.getPlantId() != null ? tx.getPlantId() : "");
        String vName = null;
        if (cache.containsKey(vendorNameCacheKey)) {
            vName = (String) cache.get(vendorNameCacheKey);
        } else {
            // 1. Try preloaded VendorMaster by vendorCode
            if (tx.getVendorCode() != null && !tx.getVendorCode().trim().isEmpty()) {
                String vmKey = "vendorMaster_" + tx.getVendorCode().trim();
                if (cache.containsKey(vmKey)) {
                    com.sarthi.entity.VendorMaster vm = (com.sarthi.entity.VendorMaster) cache.get(vmKey);
                    if (vm != null) vName = vm.getVendorName();
                } else {
                    vName = vendorMasterRepository.findByVendorCode(tx.getVendorCode().trim())
                        .map(com.sarthi.entity.VendorMaster::getVendorName)
                        .orElse(null);
                }
            }

            // 2. Try preloaded RailVendorPlants
            if ((vName == null || vName.trim().isEmpty()) && cache.containsKey("all_vendor_plants")) {
                List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> allPlants = 
                    (List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants>) cache.get("all_vendor_plants");
                if (allPlants != null) {
                    if (tx.getVendorCode() != null && !tx.getVendorCode().trim().isEmpty()) {
                        vName = allPlants.stream()
                            .filter(p -> p.getVendorCode() != null && p.getVendorCode().equalsIgnoreCase(tx.getVendorCode().trim()))
                            .map(com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants::getCompanyName)
                            .filter(c -> c != null && !c.trim().isEmpty())
                            .findFirst()
                            .orElse(null);
                    }
                    if ((vName == null || vName.trim().isEmpty()) && tx.getPlantId() != null && !tx.getPlantId().trim().isEmpty()) {
                        String cleanPId = tx.getPlantId().replace(":", "").trim();
                        vName = allPlants.stream()
                            .filter(p -> p.getPlantId() != null && p.getPlantId().replace(":", "").trim().equalsIgnoreCase(cleanPId))
                            .map(com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants::getCompanyName)
                            .filter(c -> c != null && !c.trim().isEmpty())
                            .findFirst()
                            .orElse(null);
                    }
                }
            }

            // 3. Fallback to repository lookups only if cache not preloaded
            if ((vName == null || vName.trim().isEmpty()) && !cache.containsKey("all_vendor_plants")) {
                if (tx.getVendorCode() != null && !tx.getVendorCode().trim().isEmpty()) {
                    vName = railVendorPlantsRepository.findByVendorCode(tx.getVendorCode().trim())
                        .stream()
                        .map(com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants::getCompanyName)
                        .filter(c -> c != null && !c.trim().isEmpty())
                        .findFirst()
                        .orElse(null);
                }
                if ((vName == null || vName.trim().isEmpty()) && tx.getPlantId() != null && !tx.getPlantId().trim().isEmpty()) {
                    String pId = tx.getPlantId().trim();
                    vName = railVendorPlantsRepository.findByPlantId(pId)
                        .map(com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants::getCompanyName)
                        .orElse(null);
                }
            }

            // 4. Try RailInspectionCall by requestId / callNo
            if ((vName == null || vName.trim().isEmpty()) && tx.getRequestId() != null) {
                String callCacheKey = "call_" + tx.getRequestId();
                if (cache.containsKey(callCacheKey)) {
                    com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall c = 
                        (com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall) cache.get(callCacheKey);
                    if (c != null) vName = c.getVendorName();
                } else {
                    try {
                        vName = railInspectionCallRepository.findByCallNo(tx.getRequestId())
                            .map(com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall::getVendorName)
                            .orElse(null);
                    } catch (Exception ignored) {}
                }
            }
            cache.put(vendorNameCacheKey, vName);
        }

        dto.setVendorName(vName != null && !vName.trim().isEmpty() ? vName : tx.getVendorCode());
        dto.setPlantId(tx.getPlantId());
        dto.setPoiCode(tx.getPoiCode());

        // Fetch RailInspectionCall details
        com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall railCall = null;
        if (tx.getRequestId() != null) {
            String callCacheKey = "call_" + tx.getRequestId();
            if (cache.containsKey(callCacheKey)) {
                railCall = (com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall) cache.get(callCacheKey);
            } else {
                railCall = railInspectionCallRepository.findByCallNo(tx.getRequestId()).orElse(null);
                cache.put(callCacheKey, railCall);
            }
        }

        if (railCall != null) {
            if (vName == null || vName.trim().isEmpty()) {
                vName = railCall.getVendorName();
                if (vName != null && !vName.trim().isEmpty()) {
                    dto.setVendorName(vName);
                }
            }
            if (railCall.getInspectionDate() != null) {
                dto.setDesiredInspectionDate(railCall.getInspectionDate());
            }
            if (railCall.getRailPadType() != null && !railCall.getRailPadType().trim().isEmpty()) {
                dto.setRailPadType(railCall.getRailPadType());
            }
            if (railCall.getCreatedAt() != null) {
                dto.setCallDate(railCall.getCreatedAt());
            }
            if (railCall.getTotalQty() != null) {
                dto.setOfferedQty(railCall.getTotalQty());
                dto.setTotalQty(railCall.getTotalQty());
            }
            if (railCall.getNoOfSets() != null) {
                dto.setNoOfSets(railCall.getNoOfSets());
            }
            if (railCall.getNoOfLots() != null) {
                dto.setNoOfLots(railCall.getNoOfLots());
            }
        }

        if (dto.getCallDate() == null && tx.getCreatedDate() != null) {
            dto.setCallDate(tx.getCreatedDate());
        }

        // Fetch RailInspectionSchedule details
        RailInspectionSchedule schedule = null;
        if (tx.getRequestId() != null) {
            String scheduleKey = "schedule_" + tx.getRequestId().trim();
            if (cache.containsKey(scheduleKey)) {
                schedule = (RailInspectionSchedule) cache.get(scheduleKey);
            } else if (railInspectionScheduleRepository != null) {
                schedule = railInspectionScheduleRepository.findByCallNo(tx.getRequestId().trim()).orElse(null);
                cache.put(scheduleKey, schedule);
            }
        }
        if (schedule != null && schedule.getScheduleDate() != null) {
            dto.setScheduleDate(schedule.getScheduleDate());
            dto.setScheduledDate(schedule.getScheduleDate());
        }

        // Determine Stage of Inspection (RPP = Process, RPF / RFF = Final)
        String reqId = tx.getRequestId() != null ? tx.getRequestId().trim().toUpperCase() : "";
        String stage = "Final";
        if (reqId.startsWith("RPP")) {
            stage = "Process";
        } else if (reqId.startsWith("RPF") || reqId.startsWith("RFF")) {
            stage = "Final";
        } else if (railCall != null && "PROCESS".equalsIgnoreCase(railCall.getCallType())) {
            stage = "Process";
        } else if (tx.getWorkflowId() != null && tx.getWorkflowId().equals(1L)) {
            stage = "Process";
        }

        dto.setStageOfInspection(stage);
        dto.setProductType(stage);
        dto.setProductStage(stage);
        dto.setCallType(stage);

        String rawPoNo = railCall != null ? railCall.getPoNo() : null;
        String poSr = railCall != null ? railCall.getPoSr() : null;
        String poNo = null;

        if (rawPoNo != null && !rawPoNo.trim().isEmpty()) {
            if (rawPoNo.contains("/")) {
                String[] parts = rawPoNo.split("/");
                poNo = parts[0].trim();
                if (poSr == null || poSr.trim().isEmpty()) {
                    poSr = parts.length > 1 ? parts[1].trim() : "";
                }
            } else {
                poNo = rawPoNo.trim();
            }
        }

        dto.setPoNo(poNo);
        dto.setPoSr(poSr);

        // Fetch PO Header & PO Item details for Rly/PO/POSR, DP Date & Ext DP Date
        String rlyShortName = "";
        if (poNo != null && !poNo.isEmpty()) {
            try {
                final String finalPoNo = poNo;
                String poHeaderCacheKey = "poHeader_" + finalPoNo;
                com.sarthi.entity.PoHeader poHeader = null;
                if (cache.containsKey(poHeaderCacheKey)) {
                    poHeader = (com.sarthi.entity.PoHeader) cache.get(poHeaderCacheKey);
                } else {
                    poHeader = poHeaderRepository.findByPoNo(finalPoNo).orElse(null);
                    cache.put(poHeaderCacheKey, poHeader);
                }

                if (poHeader != null) {
                    if (poHeader.getCaseNo() != null && !poHeader.getCaseNo().trim().isEmpty()) {
                        dto.setCaseNo(poHeader.getCaseNo().trim());
                        dto.setIbsCaseNo(poHeader.getCaseNo().trim());
                    }

                    rlyShortName = poHeader.getRlyShortName() != null && !poHeader.getRlyShortName().trim().isEmpty() ? poHeader.getRlyShortName().trim()
                            : (poHeader.getRlyCd() != null ? poHeader.getRlyCd().trim() : "");

                    String poItemCacheKey = "poItem_" + poHeader.getId() + "_" + (poSr != null ? poSr.trim() : "");
                    final String targetSr = poSr != null ? poSr.trim() : "";
                    com.sarthi.entity.PoItem poItem = null;
                    if (cache.containsKey(poItemCacheKey)) {
                        poItem = (com.sarthi.entity.PoItem) cache.get(poItemCacheKey);
                    } else {
                        List<com.sarthi.entity.PoItem> items = poItemRepository.findByPoHeader_Id(poHeader.getId());
                        poItem = items.stream()
                                .filter(i -> i.getItemSrNo() != null && i.getItemSrNo().trim().equalsIgnoreCase(targetSr))
                                .findFirst()
                                .orElse(items.isEmpty() ? null : items.get(0));
                        cache.put(poItemCacheKey, poItem);
                    }

                    if (poItem != null) {
                        if ((dto.getCaseNo() == null || dto.getCaseNo().isEmpty()) && poItem.getCaseNo() != null && !poItem.getCaseNo().trim().isEmpty()) {
                            dto.setCaseNo(poItem.getCaseNo().trim());
                            dto.setIbsCaseNo(poItem.getCaseNo().trim());
                        }
                        if (poItem.getDeliveryDate() != null) {
                            dto.setDpDate(poItem.getDeliveryDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
                        }
                        if (poItem.getExtendedDeliveryDate() != null) {
                            dto.setExtDpDate(poItem.getExtendedDeliveryDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
                        }
                    }
                }
            } catch (Exception e) {
                System.err.println("Error mapping PO details: " + e.getMessage());
            }
        }

        dto.setRlyShortName(rlyShortName);

        // Format RLY / PO / PO SR NO (e.g. NCR / 08241015101234 / 001)
        StringBuilder rlyPoSrBuilder = new StringBuilder();
        if (rlyShortName != null && !rlyShortName.trim().isEmpty()) {
            rlyPoSrBuilder.append(rlyShortName.trim());
        }
        if (poNo != null && !poNo.trim().isEmpty()) {
            if (rlyPoSrBuilder.length() > 0) rlyPoSrBuilder.append(" / ");
            rlyPoSrBuilder.append(poNo.trim());
        }
        if (poSr != null && !poSr.trim().isEmpty()) {
            if (rlyPoSrBuilder.length() > 0) rlyPoSrBuilder.append(" / ");
            rlyPoSrBuilder.append(poSr.trim());
        }
        dto.setRlyPoSrNo(rlyPoSrBuilder.length() > 0 ? rlyPoSrBuilder.toString() : (rawPoNo != null ? rawPoNo : "-"));

        // Fetch Place of Inspection (company_name, unit_name, address)
        String poiCodeToSearch = tx.getPoiCode();
        String vendorCodeToSearch = tx.getVendorCode() != null ? tx.getVendorCode() : (railCall != null ? railCall.getVendorCode() : null);

        RailPadPincodePoIMapping poiMapping = null;
        if (poiCodeToSearch != null && !poiCodeToSearch.trim().isEmpty()) {
            String poiCacheKey = "railpad_poi_" + poiCodeToSearch.trim();
            if (cache.containsKey(poiCacheKey)) {
                poiMapping = (RailPadPincodePoIMapping) cache.get(poiCacheKey);
            } else {
                List<RailPadPincodePoIMapping> list = railPadPincodePoIMappingRepository.findByPoiCode(poiCodeToSearch.trim());
                poiMapping = (list != null && !list.isEmpty()) ? list.get(0) : null;
                cache.put(poiCacheKey, poiMapping);
            }
        }
        if (poiMapping == null && vendorCodeToSearch != null && !vendorCodeToSearch.trim().isEmpty()) {
            String vendorPoiCacheKey = "railpad_vendor_poi_" + vendorCodeToSearch.trim();
            if (cache.containsKey(vendorPoiCacheKey)) {
                poiMapping = (RailPadPincodePoIMapping) cache.get(vendorPoiCacheKey);
            } else {
                poiMapping = railPadPincodePoIMappingRepository.findByVendorCode(vendorCodeToSearch.trim()).orElse(null);
                cache.put(vendorPoiCacheKey, poiMapping);
            }
        }

        if (poiMapping != null) {
            List<String> addressParts = new ArrayList<>();
            if (poiMapping.getCompanyName() != null && !poiMapping.getCompanyName().trim().isEmpty()) {
                addressParts.add(poiMapping.getCompanyName().trim());
            }
            if (poiMapping.getUnitName() != null && !poiMapping.getUnitName().trim().isEmpty()) {
                addressParts.add(poiMapping.getUnitName().trim());
            }
            if (poiMapping.getAddress() != null && !poiMapping.getAddress().trim().isEmpty()) {
                addressParts.add(poiMapping.getAddress().trim());
            }
            if (!addressParts.isEmpty()) {
                dto.setPlaceOfInspection(String.join(", ", addressParts));
            }
        }
        if (dto.getPlaceOfInspection() == null || dto.getPlaceOfInspection().trim().isEmpty()) {
            dto.setPlaceOfInspection(tx.getPoiCode() != null ? tx.getPoiCode() : "-");
        }

        dto.setAssignedToUser(tx.getAssignedToUser());
        dto.setCreatedBy(tx.getCreatedBy());
        dto.setModifiedBy(tx.getModifiedBy());
        String effectiveRio = tx.getRio();
        if ((effectiveRio == null || effectiveRio.isBlank()) && tx.getRequestId() != null) {
            String rioCacheKey = "rio_" + tx.getRequestId();
            if (cache != null && cache.containsKey(rioCacheKey)) {
                effectiveRio = (String) cache.get(rioCacheKey);
            } else if (railWorkflowTransactionRepository != null) {
                effectiveRio = railWorkflowTransactionRepository.findRioByCallNo(tx.getRequestId());
                if (cache != null) {
                    cache.put(rioCacheKey, effectiveRio);
                }
            }
        }
        dto.setRio(effectiveRio);
        dto.setJobStatus(tx.getJobStatus());

        List<RailPoiIeMapping> mappings = null;
        String vendorId = null;
        List<Integer> userIds = new ArrayList<>();

        // If next role is Vendor
        if ("Rail Vendor".equalsIgnoreCase(tx.getNextRole())) {
            if (tx.getPoiCode() != null) {
                String vendorIdCacheKey = "vendorId_" + tx.getPoiCode();
                if (cache.containsKey(vendorIdCacheKey)) {
                    vendorId = (String) cache.get(vendorIdCacheKey);
                } else {
                    vendorId = railPadPincodePoIMappingRepository.findVendorCodeByPoiCode(tx.getPoiCode()).orElse(null);
                    cache.put(vendorIdCacheKey, vendorId);
                }
            }
        } else {
            // Process IE / Main IE mappings
            String ieType = "MAIN_IE";
            if ("Rail Process IE".equalsIgnoreCase(tx.getNextRole()) || 
                (tx.getWorkflowId() != null && tx.getWorkflowId().equals(1L) && Long.valueOf(3L).equals(tx.getModuleId()))) {
                ieType = "PROCESS_IE";
            }

            String plantId = tx.getPlantId() != null ? tx.getPlantId().trim() : null;
            String poiCode = tx.getPoiCode() != null ? tx.getPoiCode().trim() : null;
            String mappingCacheKey = "mapping_" + poiCode + "_" + plantId + "_" + ieType;

            if (cache.containsKey(mappingCacheKey)) {
                mappings = (List<RailPoiIeMapping>) cache.get(mappingCacheKey);
            } else if (cache.containsKey("all_poi_ie_mappings")) {
                List<RailPoiIeMapping> allMappings = (List<RailPoiIeMapping>) cache.get("all_poi_ie_mappings");
                final String finalIeType = ieType;
                final String cleanPlant = plantId != null ? plantId.replace(":", "").trim() : null;
                mappings = allMappings.stream()
                        .filter(m -> {
                            boolean plantMatch = (cleanPlant != null && !cleanPlant.isEmpty() && m.getPlantId() != null &&
                                    m.getPlantId().replace(":", "").trim().equalsIgnoreCase(cleanPlant));
                            boolean poiMatch = (poiCode != null && !poiCode.isEmpty() && poiCode.equalsIgnoreCase(m.getPoiCode()));
                            boolean typeMatch = m.getIeType() != null &&
                                    (m.getIeType().equalsIgnoreCase(finalIeType) ||
                                     m.getIeType().replace(" ", "_").equalsIgnoreCase(finalIeType.replace(" ", "_")));
                            return (plantMatch || poiMatch) && typeMatch;
                        })
                        .toList();
                cache.put(mappingCacheKey, mappings);
            } else {
                mappings = poiIeMappingRepository.findMappingsByPlantOrPoiAndIeType(plantId, poiCode, ieType);
                cache.put(mappingCacheKey, mappings != null ? mappings : new ArrayList<>());
            }
        }

        // Accessible users
        if (mappings != null && !mappings.isEmpty()) {
            userIds = mappings.stream()
                    .map(RailPoiIeMapping::getIeUserId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
        }

        // Assign vendor user if next role is Vendor
        if (vendorId != null) {
            final String finalVendorId = vendorId;
            String vendorUserCacheKey = "vendorUser_" + vendorId;
            Long vendorUserId = null;
            if (cache.containsKey(vendorUserCacheKey)) {
                vendorUserId = (Long) cache.get(vendorUserCacheKey);
            } else if (cache.containsKey("all_vendor_plants")) {
                List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> allPlants = 
                    (List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants>) cache.get("all_vendor_plants");
                vendorUserId = allPlants.stream()
                    .filter(p -> p.getVendorCode() != null && p.getVendorCode().equalsIgnoreCase(finalVendorId))
                    .map(com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants::getVendorId)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);
                cache.put(vendorUserCacheKey, vendorUserId);
            } else {
                vendorUserId = railVendorPlantsRepository.findVendorUserIdByVendorCode(finalVendorId).orElse(null);
                cache.put(vendorUserCacheKey, vendorUserId);
            }
            if (vendorUserId != null) {
                dto.setAssignedToUser(vendorUserId);
                userIds = java.util.Collections.singletonList(vendorUserId.intValue());
            }
        }

        Long effectiveAssignedUserId = tx.getAssignedToUser();

        // If not assigned yet on transaction:
        // For Main IE (or Call), assign to the mapped Main IE
        if (effectiveAssignedUserId == null) {
            if ("Rail Main IE".equalsIgnoreCase(tx.getNextRole()) || 
                (tx.getWorkflowId() != null && tx.getWorkflowId().equals(2L)) || 
                (tx.getWorkflowId() != null && tx.getWorkflowId().equals(1L) && !Long.valueOf(3L).equals(tx.getModuleId()))) {
                if (userIds != null && !userIds.isEmpty()) {
                    effectiveAssignedUserId = userIds.get(0).longValue();
                }
            }
        }

        dto.setAssignedToUser(effectiveAssignedUserId);
        dto.setAccessibleUserIds(userIds);

        if (effectiveAssignedUserId != null) {
            String userCacheKey = "user_" + effectiveAssignedUserId;
            UserMaster user = null;
            if (cache.containsKey(userCacheKey)) {
                user = (UserMaster) cache.get(userCacheKey);
            } else {
                user = userMasterRepository.findById(Math.toIntExact(effectiveAssignedUserId)).orElse(null);
                cache.put(userCacheKey, user);
            }
            if (user != null) {
                dto.setAssignedToUserName(user.getFullName());
                dto.setAssignedToUserEmployeeCode(user.getEmployeeCode());
            }
        }

        return dto;
    }

    private String getRoleName(Integer roleId) {

        return roleMasterRepository.findById(roleId)
                .map(RoleMaster::getRoleName)
                .orElse(null);
    }

    private Integer getRoleId(String roleName) {

        return roleMasterRepository.findByRoleName(roleName)
                .map(RoleMaster::getRoleId)
                .orElse(null);
    }

    private void validateWorkflowAndModule(
            Long workflowId,
            Long moduleId) {

        boolean workflowExists =
                railWorkflowRepository.existsById(workflowId);

        if (!workflowExists) {

            throw new RuntimeException(
                    "Workflow not found : " + workflowId);
        }

        boolean moduleValid =
                railModuleRepository.existsByIdAndWorkflowId(
                        moduleId,
                        workflowId
                );

        if (!moduleValid) {

            throw new RuntimeException(
                    "Module does not belong to workflow");
        }
    }

    private void validateNextRole(
            Long actionBy,
            String expectedRole) {

        if (actionBy == null) {
            throw new RuntimeException("Action by user ID cannot be null");
        }

        List<String> userRoles =
                userMasterRepository
                        .findRoleNamesByUserId(
                                Math.toIntExact(actionBy));

        if (userRoles == null || userRoles.isEmpty()) {

            throw new RuntimeException(
                    "No roles mapped to user");
        }

        boolean allowed =
                userRoles.stream()
                        .anyMatch(role ->
                                role != null && role.equalsIgnoreCase(expectedRole));

        if (!allowed) {

            throw new RuntimeException(
                    "User is not allowed to perform this action. Expected role: "
                            + expectedRole);
        }
    }

    @Override
    public List<String> getMappedPlantIdsForUser(Integer userId, String ieType) {
        List<RailPoiIeMapping> mappings = poiIeMappingRepository.findByIeUserId(userId);
        return mappings.stream()
                .filter(m -> m.getIeType() != null && (ieType == null || ieType.isBlank() || ieType.equalsIgnoreCase("ALL") || m.getIeType().replace(" ", "_").equalsIgnoreCase(ieType.replace(" ", "_"))))
                .map(RailPoiIeMapping::getPlantId)
                .filter(p -> p != null && !p.isBlank())
                .distinct()
                .toList();
    }


    @Override
    public List<RailWorkflowTransactionDto> allPendingWorkflowTransitions(
            String roleName) {
        return allPendingWorkflowTransitions(roleName, null, null);
    }

    @Override
    public List<RailWorkflowTransactionDto> allPendingWorkflowTransitions(
            String roleName, String plantId) {
        return allPendingWorkflowTransitions(roleName, plantId, null);
    }

    @Override
    public List<RailWorkflowTransactionDto> allPendingWorkflowTransitions(
            String roleName, String plantId, Long workflowId) {
        return allPendingWorkflowTransitions(roleName, plantId, workflowId, null);
    }

    @Override
    public List<RailWorkflowTransactionDto> allPendingWorkflowTransitions(
            String roleName, String plantId, Long workflowId, Long moduleId) {
        return allPendingWorkflowTransitions(roleName, null, plantId, workflowId, moduleId);
    }

    @Override
    public List<RailWorkflowTransactionDto> allPendingWorkflowTransitions(
            String roleName, Long assignedTo, String plantId, Long workflowId, Long moduleId) {

        List<RailWorkflowTransaction> list = null;

        String cleanPlantId = (plantId != null && !plantId.trim().isEmpty()) ? plantId.trim() : null;

        // Frontend may send a comma-separated multi-role string (e.g. "Rail Main IE, IE").
        // Split and find whether "Rail Main IE" is one of the roles.
        boolean isMainIE = java.util.Arrays.stream(roleName.split(","))
                .map(String::trim)
                .anyMatch(r -> r.equalsIgnoreCase("Rail Main IE"));
        // Use the canonical single role name for DB queries
        String dbRoleName = isMainIE ? "Rail Main IE" : roleName.split(",")[0].trim();

        if (workflowId != null || moduleId != null) {
            if (isMainIE) {
                list = railWorkflowTransactionRepository
                        .findLatestByRoleAndPlantIdAndWorkflowId(dbRoleName, cleanPlantId, workflowId, moduleId, assignedTo);
            } else {
                list = railWorkflowTransactionRepository
                        .findLastPendingRequestsByRoleAndPlantIdAndWorkflowId(dbRoleName, cleanPlantId, workflowId, moduleId, assignedTo);
            }
        } else {
            if (cleanPlantId != null) {
                if (isMainIE) {
                    list = railWorkflowTransactionRepository
                            .findLatestByRoleAndPlantId(dbRoleName, cleanPlantId, assignedTo);
                } else {
                    list = railWorkflowTransactionRepository
                            .findLastPendingRequestsByRoleAndPlantId(dbRoleName, cleanPlantId, assignedTo);
                }
            } else {
                if (isMainIE) {
                    list = railWorkflowTransactionRepository
                            .findLatestByRole(dbRoleName, assignedTo);
                } else {
                    list = railWorkflowTransactionRepository
                            .findLastPendingRequestsByRole(dbRoleName, assignedTo);
                }
            }
        }

        java.util.Map<String, Object> cache = new java.util.HashMap<>();
        if (list != null && !list.isEmpty()) {
            preloadCache(list, cache);
        }
        List<RailWorkflowTransactionDto> result = list.stream()
                .map(tx -> this.mapToResponse(tx, cache))
                .toList();

        if (assignedTo != null) {
            result = result.stream()
                    .filter(dto ->
                        // unassigned (CREATE state) — visible to any IE of the right role mapped to the plant
                        dto.getAssignedToUser() == null ||
                        // or explicitly assigned to this IE
                        dto.getAssignedToUser().equals(assignedTo)
                    )
                    .toList();
        }

        return result;
    }


    @Override
    @Transactional(readOnly = true)
    public List<RailWorkflowTransactionDto>
    workflowTransitionHistory(String requestId) {

        List<RailWorkflowTransaction> list =
                railWorkflowTransactionRepository
                        .findByRequestIdOrderByCreatedDateAsc(requestId);

        java.util.Map<String, Object> cache = new java.util.HashMap<>();
        if (list != null && !list.isEmpty()) {
            preloadCache(list, cache);
        }
        return list.stream()
                .map(tx -> this.mapToResponse(tx, cache))
                .toList();
    }


    @Override
    public List<RailWorkflowTransactionDto> allCompletedWorkflowTransitions() {
        return allCompletedWorkflowTransitions(null, null, null, null);
    }

    @Override
    public List<RailWorkflowTransactionDto> allCompletedWorkflowTransitions(Long userId, String plantId) {
        return allCompletedWorkflowTransitions(userId, plantId, null, null);
    }

    @Override
    public List<RailWorkflowTransactionDto> allCompletedWorkflowTransitions(Long userId, String plantId, Long workflowId) {
        return allCompletedWorkflowTransitions(userId, plantId, workflowId, null);
    }

    @Override
    public List<RailWorkflowTransactionDto> allCompletedWorkflowTransitions(Long userId, String plantId, Long workflowId, Long moduleId) {

        String cleanPlantId = (plantId != null && !plantId.trim().isEmpty()) ? plantId.trim() : null;
        List<RailWorkflowTransaction> list = railWorkflowTransactionRepository
                .findCompletedRequestsByPlantIdAndWorkflowIdAndModuleId(cleanPlantId, workflowId, moduleId);

        java.util.Map<String, Object> cache = new java.util.HashMap<>();
        if (list != null && !list.isEmpty()) {
            preloadCache(list, cache);
        }
        return list.stream()
                .map(tx -> this.mapToResponse(tx, cache))
                .toList();
    }


    private boolean isPlantMatch(String p1, String p2) {
        if (p1 == null || p2 == null) return false;
        String c1 = p1.replaceAll("^[:\\s]+", "").trim().toLowerCase();
        String c2 = p2.replaceAll("^[:\\s]+", "").trim().toLowerCase();
        if (c1.equals(c2)) return true;
        if (c1.contains(c2) || c2.contains(c1)) return true;
        return false;
    }

    @Override
    public List<RailWorkflowTransactionDto> allFinalCompletedWorkflowTransitions() {
        return allFinalCompletedWorkflowTransitions(null);
    }

    @Override
    public List<RailWorkflowTransactionDto> allFinalCompletedWorkflowTransitions(String plantId) {
        String cleanPlantId = (plantId != null && !plantId.trim().isEmpty()) ? plantId.trim() : null;
        List<RailWorkflowTransaction> list = railWorkflowTransactionRepository.findFinalCompletedRequests();

        java.util.Map<String, Object> cache = new java.util.HashMap<>();
        if (list != null && !list.isEmpty()) {
            preloadCache(list, cache);
        }

        List<RailWorkflowTransactionDto> dtos = list.stream()
                .map(tx -> this.mapToResponse(tx, cache))
                .filter(dto -> {
                    String action = (dto.getAction() != null ? dto.getAction() : "").toUpperCase();
                    String status = (dto.getStatus() != null ? dto.getStatus() : "").toUpperCase();
                    String jobStatus = (dto.getJobStatus() != null ? dto.getJobStatus() : "").toUpperCase();
                    boolean isClosed = action.contains("SEND_CALL_TO_IBS") || action.contains("SENT_TO_IBS") || action.contains("CLOSED")
                            || status.contains("SEND_CALL_TO_IBS") || status.contains("SENT_TO_IBS") || status.contains("CLOSED")
                            || jobStatus.contains("SEND_CALL_TO_IBS") || jobStatus.contains("SENT_TO_IBS") || jobStatus.contains("CLOSED");
                    return !isClosed;
                })
                .toList();

        if (cleanPlantId != null && !cleanPlantId.isEmpty()) {
            dtos = dtos.stream()
                    .filter(dto -> isPlantMatch(dto.getPlantId(), cleanPlantId))
                    .toList();
        }

        return dtos;
    }

    @Override
    public List<RailWorkflowTransactionDto> allFinalClosedWorkflowTransitions() {
        return allFinalClosedWorkflowTransitions(null, null);
    }

    @Override
    public List<RailWorkflowTransactionDto> allFinalClosedWorkflowTransitions(String plantId) {
        return allFinalClosedWorkflowTransitions(plantId, null);
    }

    @Override
    public List<RailWorkflowTransactionDto> allFinalClosedWorkflowTransitions(String plantId, Long userId) {
        String cleanPlantId = (plantId != null && !plantId.trim().isEmpty()) ? plantId.trim() : null;
        List<RailWorkflowTransaction> list = (cleanPlantId != null && !cleanPlantId.isEmpty())
                ? railWorkflowTransactionRepository.findFinalClosedRequests(cleanPlantId)
                : railWorkflowTransactionRepository.findFinalClosedRequests();

        if (list == null || list.isEmpty()) {
            return java.util.Collections.emptyList();
        }

        List<String> requestIds = list.stream()
                .map(RailWorkflowTransaction::getRequestId)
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
                log.warn("Could not batch-fetch IBS status for Railpad calls: {}", ex.getMessage());
            }
        }

        java.util.Map<String, Object> cache = new java.util.HashMap<>();
        preloadCache(list, cache);

        return list.stream()
                .map(tx -> {
                    RailWorkflowTransactionDto dto = this.mapToResponse(tx, cache);
                    String reqId = tx.getRequestId() != null ? tx.getRequestId().trim() : "";
                    String ibsSt = ibsStatusMap.getOrDefault(reqId, "PENDING");
                    String ibsRe = ibsReasonMap.getOrDefault(reqId, "");
                    dto.setIbsStatus(ibsSt);
                    dto.setIbsReason(ibsRe);
                    return dto;
                })
                .toList();
    }


    @Override
    public List<String> getMappedCompanyNames(Long userId) {
        List<String> poiCodes = poiIeMappingRepository.findDistinctPoiCodesByIeUserId(Math.toIntExact(userId));
        if (poiCodes.isEmpty()) {
            return new ArrayList<>();
        }

        return railPadPincodePoIMappingRepository.findDistinctCompanyNamesByPoiCodeIn(poiCodes);
    }

    @Override
    public List<String> getPlantsByCompanyName(String companyName) {
        List<String> vendorCodes = railPadPincodePoIMappingRepository.findDistinctVendorCodesByCompanyName(companyName);
        if (vendorCodes.isEmpty()) {
            return new ArrayList<>();
        }

        return railVendorPlantsRepository.findDistinctPlantIdsByVendorCodeIn(vendorCodes);
    }

    @Override
    public List<RailWorkflowTransactionDto> getPendingVerifiedCalls() {
        List<String> pendingActions = java.util.Arrays.asList(
            "VERIFY",
            "MAIN_IE_SCHEDULE_CALL",
            "SCHEDULE_CALL",
            "SCHEDULE",
            "START_INSPECTION",
            "START_CALL",
            "INITIATE_CALL",
            "PO_VERIFICATION",
            "PAUSE",
            "RESUME",
            "RESCHEDULE_CALL",
            "RESCHEDULE",
            "ENTER_SHIFT_DETAILS",
            "SHIFT_DETAILS",
            "ISSUE_IC",
            "IC_ISSUE"
        );
        List<RailWorkflowTransaction> list = railWorkflowTransactionRepository.findPendingVerifiedCalls(pendingActions);
        java.util.Map<String, Object> cache = new java.util.HashMap<>();
        if (list != null && !list.isEmpty()) {
            preloadCache(list, cache);
        }
        return list.stream()
                .map(tx -> this.mapToResponse(tx, cache))
                .toList();
    }

    private void preloadCache(List<RailWorkflowTransaction> list, java.util.Map<String, Object> cache) {
        if (list == null || list.isEmpty() || cache == null) return;

        // 1. Preload calls
        List<String> requestIds = list.stream()
                .map(RailWorkflowTransaction::getRequestId)
                .filter(r -> r != null && !r.trim().isEmpty())
                .distinct()
                .toList();

        Map<String, RailInspectionCall> callMap = new java.util.HashMap<>();
        if (!requestIds.isEmpty()) {
            try {
                List<RailInspectionCall> calls = railInspectionCallRepository.findByCallNoIn(requestIds);
                for (RailInspectionCall c : calls) {
                    if (c.getCallNo() != null) {
                        callMap.put(c.getCallNo(), c);
                        cache.put("call_" + c.getCallNo(), c);
                    }
                }
            } catch (Exception e) {
                System.err.println("Error preloading calls: " + e.getMessage());
            }
        }
        for (String reqId : requestIds) {
            String callCacheKey = "call_" + reqId;
            if (!cache.containsKey(callCacheKey)) {
                cache.put(callCacheKey, null);
            }
        }

        // 1b. Preload RIOs from initial transitions
        if (!requestIds.isEmpty()) {
            try {
                List<Object[]> rioRows = railWorkflowTransactionRepository.findInitialRiosByRequestIds(requestIds);
                for (Object[] row : rioRows) {
                    if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                        cache.put("rio_" + row[0].toString().trim(), row[1].toString().trim());
                    }
                }
            } catch (Exception e) {
                System.err.println("Error preloading RIOs: " + e.getMessage());
            }
        }
        for (String reqId : requestIds) {
            String rioCacheKey = "rio_" + reqId;
            if (!cache.containsKey(rioCacheKey)) {
                cache.put(rioCacheKey, null);
            }
        }

        // 1c. Preload inspection schedules (prevent N+1 queries)
        if (!requestIds.isEmpty() && railInspectionScheduleRepository != null) {
            try {
                List<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionSchedule> schedules =
                        railInspectionScheduleRepository.findByCallNoIn(requestIds);
                for (com.sarthi.SRailPad.entity.inspectionCall.RailInspectionSchedule s : schedules) {
                    if (s.getCallNo() != null) {
                        String key = "schedule_" + s.getCallNo().trim();
                        com.sarthi.SRailPad.entity.inspectionCall.RailInspectionSchedule existing =
                                (com.sarthi.SRailPad.entity.inspectionCall.RailInspectionSchedule) cache.get(key);
                        if (existing == null || (s.getId() != null && existing.getId() != null && s.getId() > existing.getId())) {
                            cache.put(key, s);
                        }
                    }
                }
            } catch (Exception e) {
                System.err.println("Error preloading schedules: " + e.getMessage());
            }
        }
        for (String reqId : requestIds) {
            String scheduleKey = "schedule_" + reqId;
            if (!cache.containsKey(scheduleKey)) {
                cache.put(scheduleKey, null);
            }
        }

        // 2. Preload PO Headers
        List<String> poNos = new ArrayList<>();
        for (RailInspectionCall c : callMap.values()) {
            if (c.getPoNo() != null && !c.getPoNo().trim().isEmpty()) {
                String p = c.getPoNo().trim();
                poNos.add(p.contains("/") ? p.split("/")[0].trim() : p);
            }
        }
        poNos = poNos.stream().distinct().toList();

        Map<String, com.sarthi.entity.PoHeader> poHeaderMap = new java.util.HashMap<>();
        if (!poNos.isEmpty()) {
            try {
                List<com.sarthi.entity.PoHeader> headers = poHeaderRepository.findByPoNoIn(poNos);
                for (com.sarthi.entity.PoHeader ph : headers) {
                    if (ph.getPoNo() != null) {
                        poHeaderMap.put(ph.getPoNo(), ph);
                        cache.put("poHeader_" + ph.getPoNo(), ph);
                    }
                }
            } catch (Exception e) {
                System.err.println("Error preloading PO headers: " + e.getMessage());
            }
        }
        for (String poNo : poNos) {
            String poHeaderCacheKey = "poHeader_" + poNo;
            if (!cache.containsKey(poHeaderCacheKey)) {
                cache.put(poHeaderCacheKey, null);
            }
        }

        // 3. Preload PO Items
        List<Long> headerIds = poHeaderMap.values().stream().map(com.sarthi.entity.PoHeader::getId).filter(Objects::nonNull).toList();
        if (!headerIds.isEmpty()) {
            try {
                List<com.sarthi.entity.PoItem> poItems = poItemRepository.findByPoHeader_IdIn(headerIds);
                for (com.sarthi.entity.PoItem item : poItems) {
                    if (item.getPoHeader() != null && item.getItemSrNo() != null) {
                        String key = "poItem_" + item.getPoHeader().getId() + "_" + item.getItemSrNo().trim();
                        cache.put(key, item);
                    }
                }
            } catch (Exception e) {
                System.err.println("Error preloading PO items: " + e.getMessage());
            }
        }

        // 4. Preload POI Mappings
        List<String> poiCodes = list.stream().map(RailWorkflowTransaction::getPoiCode).filter(p -> p != null && !p.trim().isEmpty()).distinct().toList();
        if (!poiCodes.isEmpty()) {
            try {
                List<RailPadPincodePoIMapping> poiList = railPadPincodePoIMappingRepository.findByPoiCodeIn(poiCodes);
                for (RailPadPincodePoIMapping p : poiList) {
                    if (p.getPoiCode() != null) {
                        cache.put("railpad_poi_" + p.getPoiCode().trim(), p);
                        if (p.getVendorCode() != null) {
                            cache.put("vendorId_" + p.getPoiCode().trim(), p.getVendorCode().trim());
                        }
                    }
                }
            } catch (Exception e) {
                System.err.println("Error preloading POI mappings: " + e.getMessage());
            }
        }
        for (String poiCode : poiCodes) {
            String poiCacheKey = "railpad_poi_" + poiCode.trim();
            if (!cache.containsKey(poiCacheKey)) {
                cache.put(poiCacheKey, null);
            }
            String vendorIdCacheKey = "vendorId_" + poiCode.trim();
            if (!cache.containsKey(vendorIdCacheKey)) {
                cache.put(vendorIdCacheKey, null);
            }
        }

        // 5. Preload VendorMaster & Vendor POI mappings
        List<String> vendorCodes = list.stream()
                .map(RailWorkflowTransaction::getVendorCode)
                .filter(v -> v != null && !v.trim().isEmpty())
                .distinct()
                .toList();
        if (!vendorCodes.isEmpty()) {
            try {
                List<com.sarthi.entity.VendorMaster> vendors = vendorMasterRepository.findByVendorCodeIn(vendorCodes);
                for (com.sarthi.entity.VendorMaster vm : vendors) {
                    if (vm.getVendorCode() != null) {
                        cache.put("vendorMaster_" + vm.getVendorCode().trim(), vm);
                    }
                }
            } catch (Exception e) {
                System.err.println("Error preloading vendor masters: " + e.getMessage());
            }

            try {
                List<RailPadPincodePoIMapping> vendorPoiList = railPadPincodePoIMappingRepository.findByVendorCodeIn(vendorCodes);
                for (RailPadPincodePoIMapping vp : vendorPoiList) {
                    if (vp.getVendorCode() != null) {
                        cache.put("railpad_vendor_poi_" + vp.getVendorCode().trim(), vp);
                    }
                }
            } catch (Exception e) {
                System.err.println("Error preloading vendor POI mappings: " + e.getMessage());
            }
        }
        for (String vc : vendorCodes) {
            String vmKey = "vendorMaster_" + vc.trim();
            if (!cache.containsKey(vmKey)) {
                cache.put(vmKey, null);
            }
            String vendorPoiCacheKey = "railpad_vendor_poi_" + vc.trim();
            if (!cache.containsKey(vendorPoiCacheKey)) {
                cache.put(vendorPoiCacheKey, null);
            }
        }

        // 6. Preload IE Mappings & Plants
        try {
            List<RailPoiIeMapping> allMappings = poiIeMappingRepository.findAll();
            if (allMappings != null) {
                cache.put("all_poi_ie_mappings", allMappings);
            }
        } catch (Exception e) {
            System.err.println("Error preloading IE mappings: " + e.getMessage());
        }

        try {
            List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> allPlants = railVendorPlantsRepository.findAll();
            if (allPlants != null) {
                cache.put("all_vendor_plants", allPlants);
            }
        } catch (Exception e) {
            System.err.println("Error preloading vendor plants: " + e.getMessage());
        }

        // 7. Preload UserMaster for all assigned & mapped users
        Set<Integer> allUserIds = new java.util.HashSet<>();
        for (RailWorkflowTransaction tx : list) {
            if (tx.getAssignedToUser() != null) allUserIds.add(tx.getAssignedToUser().intValue());
            if (tx.getCreatedBy() != null) allUserIds.add(tx.getCreatedBy().intValue());
            if (tx.getModifiedBy() != null) allUserIds.add(tx.getModifiedBy().intValue());
        }
        if (cache.containsKey("all_poi_ie_mappings")) {
            List<RailPoiIeMapping> allMappings = (List<RailPoiIeMapping>) cache.get("all_poi_ie_mappings");
            if (allMappings != null) {
                for (RailPoiIeMapping m : allMappings) {
                    if (m.getIeUserId() != null) allUserIds.add(m.getIeUserId());
                }
            }
        }
        if (!allUserIds.isEmpty()) {
            try {
                List<UserMaster> users = userMasterRepository.findAllById(allUserIds);
                for (UserMaster u : users) {
                    if (u.getUserId() != null) {
                        cache.put("user_" + u.getUserId().longValue(), u);
                    }
                }
            } catch (Exception e) {
                System.err.println("Error preloading users: " + e.getMessage());
            }
        }
    }

    @Override
    public List<java.util.Map<String, Object>> getRailpadRemapAvailableUsers() {
        return getRailpadRemapAvailableUsers(null);
    }

    @Override
    public List<java.util.Map<String, Object>> getRailpadRemapAvailableUsers(String rio) {
        return getRailpadRemapAvailableUsers(rio, null);
    }

    @Override
    public List<java.util.Map<String, Object>> getRailpadRemapAvailableUsers(String rio, String ieRole) {
        String normalizedIeRole = RioUtil.normalizeIeRole(ieRole);
        // ieRole=ALL: both Main IEs and Process IEs (call desk reassign / remapping)
        boolean bothRoles = "ALL".equals(normalizedIeRole);
        String targetIeRole = !normalizedIeRole.isEmpty() && !bothRoles ? normalizedIeRole : "MAIN_IE";
        Set<Integer> userIds = new java.util.LinkedHashSet<>();

        // 1. Railpad POI-IE mappings matching requested IE role
        try {
            List<RailPoiIeMapping> allMappings = poiIeMappingRepository.findAll();
            if (allMappings != null) {
                for (RailPoiIeMapping m : allMappings) {
                    if (m.getIeUserId() == null) {
                        continue;
                    }
                    String mappingIeRole = RioUtil.normalizeIeRole(m.getIeType());
                    if (bothRoles) {
                        userIds.add(m.getIeUserId());
                    } else if ("PROCESS_IE".equals(targetIeRole)) {
                        if ("PROCESS_IE".equals(mappingIeRole)) {
                            userIds.add(m.getIeUserId());
                        }
                    } else if (mappingIeRole.isEmpty() || "MAIN_IE".equals(mappingIeRole)) {
                        userIds.add(m.getIeUserId());
                    }
                }
            }
        } catch (Exception ignored) {}

        // 2. Product- and role-specific Railpad IE roles
        if (bothRoles || "PROCESS_IE".equals(targetIeRole)) {
            addUsersByRoleName(userIds, "Rail Process IE");
            addUsersByRoleName(userIds, "Railpad Process IE");
        }
        if (bothRoles || !"PROCESS_IE".equals(targetIeRole)) {
            try {
                List<UserMaster> r15 = userMasterRepository.findUsersByRoleId(15);
                if (r15 != null) {
                    for (UserMaster u : r15) {
                        if (u.getUserId() != null) userIds.add(u.getUserId());
                    }
                }
            } catch (Exception ignored) {}
            addUsersByRoleName(userIds, "Rail Main IE");
            addUsersByRoleName(userIds, "Railpad Main IE");
        }

        java.util.Map<String, String> ieProfileRioMap = RioUtil.loadIeProfileRioMap(jdbcTemplate);
        java.util.Map<String, String> rioUserMap = RioUtil.loadRioUserMap(rioUserRepository);

        List<java.util.Map<String, Object>> available = new ArrayList<>();
        if (!userIds.isEmpty()) {
            List<UserMaster> users = userMasterRepository.findAllById(userIds);
            java.util.Map<Integer, List<String>> userRolesMap = RioUtil.loadUserRolesMap(userRoleMasterRepository, users);
            String defaultRole = "PROCESS_IE".equals(targetIeRole) ? "Rail Process IE" : "Rail Main IE";
            // Only IEs of the logged-in call desk user's RIO
            String deskRio = RioUtil.loggedInUserRio(rio, ieProfileRioMap, rioUserMap);

            for (UserMaster u : users) {
                String userRio = RioUtil.resolveUserRio(u, ieProfileRioMap, rioUserMap);
                if (!RioUtil.isRioMatching(deskRio, userRio)) {
                    continue;
                }
                List<String> effectiveRoles = RioUtil.resolveEffectiveRoles(u, userRolesMap);
                boolean roleOk = bothRoles
                        ? hasRailpadIeRole(effectiveRoles, u.getRoleName())
                        : RioUtil.isProductAndRoleMatching(effectiveRoles, u.getRoleName(), u.getProductType(), "RAILPAD", targetIeRole);
                if (!roleOk) {
                    continue;
                }
                // Show the user's Rail Pad role (a user may also hold ERC / Sleeper roles, e.g. "IE, Railpad Main IE")
                String primaryRole = railpadRoleOf(effectiveRoles, u.getRoleName());
                if (primaryRole == null) primaryRole = !effectiveRoles.isEmpty() ? effectiveRoles.get(0) : defaultRole;
                String displayName = u.getFullName() != null && !u.getFullName().isBlank() ? u.getFullName() : u.getUsername();

                java.util.Map<String, Object> emp = new java.util.HashMap<>();
                emp.put("userId", u.getUserId());
                emp.put("id", u.getUserId());
                emp.put("employeeCode", u.getEmployeeCode());
                emp.put("fullName", displayName);
                emp.put("name", displayName);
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

    /** Rail Pad Main IE / Process IE roles only (not ERC "IE", Sleeper or Rail SMS roles). */
    private static final Set<String> RAILPAD_IE_ROLES = Set.of(
            "rail main ie", "railpad main ie", "rail process ie", "railpad process ie");

    private boolean hasRailpadIeRole(List<String> effectiveRoles, String roleNameCsv) {
        return railpadRoleOf(effectiveRoles, roleNameCsv) != null;
    }

    /** The user's first Rail Pad Main IE / Process IE role, or null if none. */
    private String railpadRoleOf(List<String> effectiveRoles, String roleNameCsv) {
        List<String> all = new ArrayList<>(effectiveRoles != null ? effectiveRoles : List.of());
        if (roleNameCsv != null) all.addAll(java.util.Arrays.asList(roleNameCsv.split(",")));
        return all.stream()
                .filter(r -> r != null && RAILPAD_IE_ROLES.contains(r.trim().toLowerCase(java.util.Locale.ROOT)))
                .map(String::trim)
                .findFirst().orElse(null);
    }

    private void addUsersByRoleName(Set<Integer> userIds, String roleName) {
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
    public String resolveRailpadPoiCode(String plantId, String providedPoiCode) {
        if (providedPoiCode != null && !providedPoiCode.isBlank() && providedPoiCode.trim().toUpperCase().startsWith("POI")) {
            return providedPoiCode.trim().toUpperCase();
        }

        String rawPlantId = plantId != null ? plantId.trim() : "";
        String cleanPlantId = rawPlantId.startsWith(":") ? rawPlantId.substring(1) : rawPlantId;
        String colonPlantId = rawPlantId.startsWith(":") ? rawPlantId : ":" + rawPlantId;

        RailVendorPlants plant = null;
        if (!rawPlantId.isEmpty()) {
            plant = railVendorPlantsRepository.findByPlantId(rawPlantId)
                    .orElseGet(() -> railVendorPlantsRepository.findByPlantId(cleanPlantId)
                    .orElseGet(() -> railVendorPlantsRepository.findByPlantId(colonPlantId).orElse(null)));
        }

        String companyName = (plant != null && plant.getCompanyName() != null) ? plant.getCompanyName().trim() : "";
        String vendorCode = "";
        if (plant != null && plant.getVendorCode() != null && !plant.getVendorCode().isBlank()) {
            vendorCode = plant.getVendorCode().trim();
        } else if (cleanPlantId.contains("/")) {
            vendorCode = cleanPlantId.split("/")[0].trim();
        } else if (providedPoiCode != null && !providedPoiCode.isBlank()) {
            vendorCode = providedPoiCode.trim();
        }

        String cleanVendorCode = vendorCode.startsWith(":") ? vendorCode.substring(1) : vendorCode;
        String colonVendorCode = vendorCode.startsWith(":") ? vendorCode : ":" + vendorCode;

        if (poiIeMappingRepository != null && !cleanVendorCode.isEmpty()) {
            List<com.sarthi.SRailPad.entity.raipadMapping.RailPoiIeMapping> existing = poiIeMappingRepository.findAll();
            for (com.sarthi.SRailPad.entity.raipadMapping.RailPoiIeMapping m : existing) {
                if (m.getPlantId() != null && m.getPlantId().replace(":", "").startsWith(cleanVendorCode) && m.getPoiCode() != null && !m.getPoiCode().isBlank()) {
                    return m.getPoiCode().trim().toUpperCase();
                }
            }
        }

        RailPadPincodePoIMapping mapping = null;
        if (!companyName.isEmpty() && !cleanVendorCode.isEmpty()) {
            mapping = railPadPincodePoIMappingRepository
                    .findByVendorCodeAndCompanyName(vendorCode, companyName)
                    .orElseGet(() -> railPadPincodePoIMappingRepository.findByVendorCodeAndCompanyName(colonVendorCode, companyName)
                    .orElseGet(() -> railPadPincodePoIMappingRepository.findByVendorCodeAndCompanyName(cleanVendorCode, companyName)
                    .orElse(null)));
        }

        if (mapping == null && !cleanVendorCode.isEmpty()) {
            mapping = railPadPincodePoIMappingRepository
                    .findByVendorCode(vendorCode)
                    .orElseGet(() -> railPadPincodePoIMappingRepository.findByVendorCode(colonVendorCode)
                    .orElseGet(() -> railPadPincodePoIMappingRepository.findByVendorCode(cleanVendorCode)
                    .orElse(null)));
        }

        if (mapping == null && !companyName.isEmpty()) {
            List<RailPadPincodePoIMapping> listByComp = railPadPincodePoIMappingRepository.findByCompanyName(companyName);
            if (listByComp != null && !listByComp.isEmpty()) {
                mapping = listByComp.get(0);
            }
        }

        if (mapping != null && mapping.getPoiCode() != null && !mapping.getPoiCode().isBlank()) {
            return mapping.getPoiCode().trim().toUpperCase();
        }

        if (pincodePoIMappingRepository != null && !cleanVendorCode.isEmpty()) {
            List<com.sarthi.entity.PincodePoIMapping> generalList = pincodePoIMappingRepository.findByVendorCode(cleanVendorCode);
            if (generalList != null && !generalList.isEmpty() && generalList.get(0).getPoiCode() != null) {
                return generalList.get(0).getPoiCode().trim().toUpperCase();
            }
        }

        return (providedPoiCode != null && !providedPoiCode.isBlank()) ? providedPoiCode.trim() : null;
    }

    @Override
    public List<String> getMappedMainIeNameByCallNo(String callNo) {
        if (callNo == null || callNo.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        String plantId = null;
        List<RailWorkflowTransaction> txList = railWorkflowTransactionRepository.findByRequestIdOrderByCreatedDateAsc(callNo.trim());
        if (txList != null && !txList.isEmpty()) {
            for (int i = txList.size() - 1; i >= 0; i--) {
                if (txList.get(i).getPlantId() != null && !txList.get(i).getPlantId().trim().isEmpty()) {
                    plantId = txList.get(i).getPlantId().trim();
                    break;
                }
            }
        }
        if (plantId == null || plantId.trim().isEmpty()) {
            Optional<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> optCall = railInspectionCallRepository.findByCallNo(callNo);
            if (optCall.isPresent() && optCall.get().getPlantId() != null && !optCall.get().getPlantId().trim().isEmpty()) {
                plantId = optCall.get().getPlantId().trim();
            }
        }
        if (plantId != null && !plantId.trim().isEmpty()) {
            String cleanPlantId = plantId.replace(":", "").trim();
            String colonPlantId = plantId.startsWith(":") ? plantId : ":" + cleanPlantId;
            Optional<RailPoiIeMapping> mainIeOpt = poiIeMappingRepository.findByPlantIdAndIeType(plantId, "MAIN_IE");
            if (mainIeOpt.isEmpty()) {
                mainIeOpt = poiIeMappingRepository.findByPlantIdAndIeType(cleanPlantId, "MAIN_IE");
            }
            if (mainIeOpt.isEmpty()) {
                mainIeOpt = poiIeMappingRepository.findByPlantIdAndIeType(colonPlantId, "MAIN_IE");
            }
            if (mainIeOpt.isPresent() && mainIeOpt.get().getIeUserId() != null) {
                Optional<UserMaster> u = userMasterRepository.findById(mainIeOpt.get().getIeUserId());
                if (u.isPresent() && u.get().getFullName() != null && !u.get().getFullName().isBlank()) {
                    return java.util.Collections.singletonList(u.get().getFullName().trim());
                }
            }
        }
        return java.util.Collections.emptyList();
    }

    @Override
    @Transactional
    public void submitRailpadRemap(RailpadRemapSubmitDto dto) {
        String callNo = dto.getCallNo();
        Integer newUserId = dto.getNewUserId();

        if (callNo == null || callNo.trim().isEmpty() || newUserId == null) {
            throw new IllegalArgumentException("callNo and newUserId are required for reassigning");
        }

        // Call value rule: >= Rs 50 lakh to a non-regular IE needs confirmation; note kept as history
        String overrideNote = callValueService.guardManualAssignment(
                com.sarthi.callvalue.CallValueConstants.PRODUCT_RAIL_PAD, callNo.trim(), List.of(newUserId),
                dto.getOverrideConfirmed(), dto.getActionBy());

        // 1. Update assigned_to_user in rail_workflow_transaction
        // Latest transaction = highest workflow_transition_id (not created_date — rows often share the same second)
        List<RailWorkflowTransaction> txList = railWorkflowTransactionRepository.findByRequestIdOrderByWorkflowTransitionIdDesc(callNo.trim());
        if (overrideNote != null && txList != null && !txList.isEmpty()) {
            txList.get(0).setParkReason(overrideNote);
        }
        Integer smsOldIeUserId = dto.getOldUserId();
        if (txList != null && !txList.isEmpty()) {
            Long lastAssigned = txList.get(0).getAssignedToUser();
            if (lastAssigned != null) smsOldIeUserId = lastAssigned.intValue();
            for (RailWorkflowTransaction tx : txList) {
                tx.setAssignedToUser(newUserId != null ? newUserId.longValue() : null);
                tx.setUpdatedDate(LocalDateTime.now());
            }
            railWorkflowTransactionRepository.saveAll(txList);
        }

        // 2. IC not issued yet: the IC number must carry the new IE's name, not the previous IE's
        railIcNumberSyncService.syncIeSuffix(callNo.trim());

        // 3. SMS to new IE / old IE / vendor / CM (after commit, async; no-op unless enabled)
        callSmsNotifier.callReassigned(callNo.trim(), smsOldIeUserId, newUserId);
    }

    @Override
    @Transactional
    public void submitRailpadPendingRemap(RailpadRemapSubmitDto dto) {
        String callNo = dto.getCallNo();
        String plantId = dto.getPlantId();
        Integer newUserId = dto.getNewUserId();

        if (callNo == null || newUserId == null) {
            throw new IllegalArgumentException("callNo and newUserId are required for remapping");
        }

        // 1. Fetch plantId from rail_workflow_transaction or rail_inspection_call
        if (plantId == null || plantId.trim().isEmpty()) {
            List<RailWorkflowTransaction> txList = railWorkflowTransactionRepository.findByRequestIdOrderByCreatedDateAsc(callNo.trim());
            if (txList != null && !txList.isEmpty()) {
                for (int i = txList.size() - 1; i >= 0; i--) {
                    if (txList.get(i).getPlantId() != null && !txList.get(i).getPlantId().trim().isEmpty()) {
                        plantId = txList.get(i).getPlantId().trim();
                        break;
                    }
                }
            }
        }

        if (plantId == null || plantId.trim().isEmpty()) {
            Optional<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> optCall = railInspectionCallRepository.findByCallNo(callNo);
            if (optCall.isPresent() && optCall.get().getPlantId() != null && !optCall.get().getPlantId().trim().isEmpty()) {
                plantId = optCall.get().getPlantId().trim();
            }
        }

        if (plantId == null || plantId.trim().isEmpty()) {
            throw new IllegalArgumentException("Plant ID could not be found for call " + callNo);
        }

        String cleanPlantId = plantId.replace(":", "").trim();
        String colonPlantId = plantId.startsWith(":") ? plantId : ":" + cleanPlantId;

        String upperCall = callNo.trim().toUpperCase(java.util.Locale.ROOT);
        boolean isProcessCall = upperCall.startsWith("RPP")
                || upperCall.startsWith("RP-")
                || (upperCall.startsWith("RP") && !upperCall.startsWith("RPF") && !upperCall.startsWith("RPR"));
        String lookupIeType = isProcessCall ? "PROCESS_IE" : "MAIN_IE";
        String defaultIeTypeLabel = isProcessCall ? "Process IE" : "Main IE";

        // 2. Fetch stage-specific IE user from rail_poi_ie_mapping
        Optional<RailPoiIeMapping> existingOpt = poiIeMappingRepository.findByPlantIdAndIeType(plantId, lookupIeType);
        if (existingOpt.isEmpty()) {
            existingOpt = poiIeMappingRepository.findByPlantIdAndIeType(cleanPlantId, lookupIeType);
        }
        if (existingOpt.isEmpty()) {
            existingOpt = poiIeMappingRepository.findByPlantIdAndIeType(colonPlantId, lookupIeType);
        }

        if (existingOpt.isPresent()) {
            // Plant ID is present: update ie_user_id for this plant and stage
            RailPoiIeMapping existing = existingOpt.get();
            existing.setIeUserId(newUserId);
            poiIeMappingRepository.save(existing);
        } else {
            // Plant ID not present: insert new mapping with selected userId, stage role, and poiCode from railpad_pincode_poi_mapping
            RailPoiIeMapping mapping = new RailPoiIeMapping();
            String correctPoiCode = resolveRailpadPoiCode(plantId, null);
            if (correctPoiCode == null || correctPoiCode.isBlank()) {
                List<RailWorkflowTransaction> txList = railWorkflowTransactionRepository.findByRequestIdOrderByCreatedDateAsc(callNo.trim());
                if (txList != null && !txList.isEmpty()) {
                    for (int i = txList.size() - 1; i >= 0; i--) {
                        if (txList.get(i).getPoiCode() != null && !txList.get(i).getPoiCode().trim().isEmpty()) {
                            correctPoiCode = txList.get(i).getPoiCode().trim();
                            break;
                        }
                    }
                }
            }
            mapping.setPoiCode(correctPoiCode != null ? correctPoiCode : "");
            mapping.setPlantId(colonPlantId);
            mapping.setIeUserId(newUserId);
            mapping.setIeType(defaultIeTypeLabel);
            mapping.setCreatedDate(LocalDateTime.now());
            poiIeMappingRepository.save(mapping);
        }
    }

    @Override
    @Transactional(readOnly = false)
    public String saveRailpadMapping(com.sarthi.SRailPad.dto.RailpadPoiIeMappingReqDto req) {
        if (req == null || req.getIeUserId() == null) {
            throw new RuntimeException("IE User ID is required for mapping");
        }

        String reqPlantId = req.getPlantId() != null ? req.getPlantId().trim() : "";
        String cleanReqPlantId = reqPlantId.replace(":", "");
        boolean isProcessIe = req.getIeType() != null && 
            (req.getIeType().toUpperCase().contains("PROCESS"));

        // Resolve accurate POI Code
        String poiCodeToSave = resolveRailpadPoiCode(req.getPlantId(), req.getPoiCode());

        // If updating an existing mapping (ID provided)
        if (req.getId() != null) {
            java.util.Optional<RailPoiIeMapping> existingOpt = poiIeMappingRepository.findById(req.getId());
            if (existingOpt.isPresent()) {
                RailPoiIeMapping existing = existingOpt.get();
                String existingPlantId = existing.getPlantId() != null ? existing.getPlantId().trim().replace(":", "") : "";
                if (!existingPlantId.equalsIgnoreCase(cleanReqPlantId)) {
                    plantRioValidator.requireRailPlantRio(req.getPlantId());
                }
                // Check if updating ieUserId violates single-plant rule for Process IE
                if (isProcessIe) {
                    List<RailPoiIeMapping> userMappings = poiIeMappingRepository.findByIeUserId(req.getIeUserId());
                    if (userMappings != null) {
                        for (RailPoiIeMapping m : userMappings) {
                            if (!m.getId().equals(req.getId())) {
                                boolean mIsProcess = m.getIeType() != null && m.getIeType().toUpperCase().contains("PROCESS");
                                if (mIsProcess) {
                                    String existingPlant = m.getPlantId() != null ? m.getPlantId().trim().replace(":", "") : "";
                                    if (!existingPlant.isEmpty() && !existingPlant.equalsIgnoreCase(cleanReqPlantId)) {
                                        throw new RuntimeException("This Process IE is already mapped to another Plant ID (" + m.getPlantId() + ")");
                                    }
                                }
                            }
                        }
                    }
                }
                
                existing.setPoiCode(poiCodeToSave);
                existing.setPlantId(req.getPlantId());
                existing.setIeUserId(req.getIeUserId());
                existing.setIeType(isProcessIe ? "Process IE" : "Main IE");
                poiIeMappingRepository.save(existing);
                return "Railpad mapping updated successfully";
            }
        }

        // 1. Check existing mappings for THIS ieUserId when creating new
        List<RailPoiIeMapping> userMappings = poiIeMappingRepository.findByIeUserId(req.getIeUserId());
        if (userMappings != null) {
            for (RailPoiIeMapping m : userMappings) {
                String existingPlant = m.getPlantId() != null ? m.getPlantId().trim().replace(":", "") : "";
                boolean existingIsProcess = m.getIeType() != null && m.getIeType().toUpperCase().contains("PROCESS");

                if (existingIsProcess == isProcessIe && existingPlant.equalsIgnoreCase(cleanReqPlantId)) {
                    if (poiCodeToSave != null && !poiCodeToSave.isEmpty() && !poiCodeToSave.equalsIgnoreCase(m.getPoiCode())) {
                        m.setPoiCode(poiCodeToSave);
                        poiIeMappingRepository.save(m);
                    }
                    return "Railpad mapping already exists for this Plant ID";
                }
            }
        }

        // 2a. Block mapping to a plant that has no RIO
        plantRioValidator.requireRailPlantRio(req.getPlantId());

        // 2. Block mapping if plant/POI is already mapped to another IE for Process or Final (Main IE)
        List<RailPoiIeMapping> existingForPlant = poiIeMappingRepository.findMappingsByPlantOrPoiAndIeType(req.getPlantId(), req.getPoiCode(), req.getIeType());
        if (existingForPlant != null && !existingForPlant.isEmpty()) {
            for (RailPoiIeMapping m : existingForPlant) {
                if (m.getIeUserId() != null && !m.getIeUserId().equals(req.getIeUserId())) {
                    throw new RuntimeException("This plant is already mapped to another IE for Rail Pad " + (isProcessIe ? "Process" : "Final (Main IE)") + ". Only one IE can be mapped.");
                }
            }
        }

        // 3. Create new mapping (Multiple Process IEs per plant ID are allowed)
        RailPoiIeMapping newMapping = new RailPoiIeMapping();
        newMapping.setPoiCode(poiCodeToSave);
        newMapping.setPlantId(req.getPlantId());
        newMapping.setIeUserId(req.getIeUserId());
        newMapping.setIeType(isProcessIe ? "Process IE" : "Main IE");
        newMapping.setCreatedDate(java.time.LocalDateTime.now());

        poiIeMappingRepository.save(newMapping);

        return "Railpad mapping created successfully";
    }

    @Override
    public List<com.sarthi.SRailPad.dto.RailCancelledPaymentCallDto> getCancelledCallsForPayment(String plantId, String vendorCode) {
        String effectivePlantId = (plantId != null && !plantId.trim().isEmpty() && !"1".equals(plantId.trim())) 
                ? plantId.replace(":", "").trim() : null;
        String effectiveVendorCode = (vendorCode != null && !vendorCode.trim().isEmpty()) 
                ? vendorCode.replace(":", "").trim() : null;

        java.util.LinkedHashSet<String> allCallNos = new java.util.LinkedHashSet<>();

        // 1. Batch preload cancellation details (Filtered by vendor if available)
        java.util.Map<String, com.sarthi.SRailPad.entity.RailCallCancellationDetail> cancelMap = new java.util.HashMap<>();
        if (railCallCancellationDetailRepository != null) {
            try {
                List<com.sarthi.SRailPad.entity.RailCallCancellationDetail> cancels = (effectiveVendorCode != null && !effectiveVendorCode.isBlank())
                        ? railCallCancellationDetailRepository.findByVendorCode(effectiveVendorCode)
                        : railCallCancellationDetailRepository.findAll();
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
                log.warn("Error reading rail_call_cancellation_details: {}", ex.getMessage());
            }
        }

        // 2. Batch preload vendor financial liabilities (Filtered by vendor if available)
        java.util.Map<String, com.sarthi.SRailPad.entity.RailVendorFinancialLiability> liabilityMap = new java.util.HashMap<>();
        if (railVendorFinancialLiabilityRepository != null) {
            try {
                List<com.sarthi.SRailPad.entity.RailVendorFinancialLiability> liabs = (effectiveVendorCode != null && !effectiveVendorCode.isBlank())
                        ? railVendorFinancialLiabilityRepository.findByVendorCode(effectiveVendorCode)
                        : railVendorFinancialLiabilityRepository.findAll();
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
                log.warn("Error reading rail_vendor_financial_liability: {}", ex.getMessage());
            }
        }

        // If no candidate calls exist, return empty immediately (instant response)
        if (allCallNos.isEmpty()) {
            return new java.util.ArrayList<>();
        }

        List<String> callNoList = new java.util.ArrayList<>(allCallNos);

        // 3. Fast indexed batch fetch RailWorkflowTransactions for only candidate calls
        java.util.Map<String, RailWorkflowTransaction> txMap = new java.util.HashMap<>();
        if (railWorkflowTransactionRepository != null && !callNoList.isEmpty()) {
            try {
                List<RailWorkflowTransaction> txList = railWorkflowTransactionRepository.findByRequestIdIn(callNoList);
                if (txList != null) {
                    txList.forEach(t -> {
                        if (t.getRequestId() != null && !t.getRequestId().isBlank()) {
                            String reqId = t.getRequestId().trim();
                            RailWorkflowTransaction existing = txMap.get(reqId);
                            if (existing == null || (t.getWorkflowTransitionId() != null && (existing.getWorkflowTransitionId() == null || t.getWorkflowTransitionId() > existing.getWorkflowTransitionId()))) {
                                txMap.put(reqId, t);
                            }
                        }
                    });
                }
            } catch (Exception ex) {
                log.warn("Error reading cancelled rail workflow transactions: {}", ex.getMessage());
            }
        }

        // 4. Batch fetch RailInspectionCalls in a single query (Eliminates N+1)
        java.util.Map<String, com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> callMap = new java.util.HashMap<>();
        if (railInspectionCallRepository != null && !callNoList.isEmpty()) {
            try {
                List<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> calls = railInspectionCallRepository.findByCallNoIn(callNoList);
                if (calls != null) {
                    calls.forEach(c -> {
                        if (c.getCallNo() != null) callMap.put(c.getCallNo().trim(), c);
                    });
                }
            } catch (Exception ex) {
                log.warn("Error batch fetching RailInspectionCalls: {}", ex.getMessage());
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
        java.util.Map<String, com.sarthi.entity.PoHeader> poHeaderMap = new java.util.HashMap<>();
        if (poHeaderRepository != null && !poNos.isEmpty()) {
            try {
                List<com.sarthi.entity.PoHeader> headers = poHeaderRepository.findByPoNoIn(new java.util.ArrayList<>(poNos));
                if (headers != null) {
                    headers.forEach(h -> {
                        if (h.getPoNo() != null) poHeaderMap.put(h.getPoNo().trim(), h);
                    });
                }
            } catch (Exception ex) {
                log.warn("Error batch fetching PoHeaders: {}", ex.getMessage());
            }
        }

        // 6. Batch fetch IBS sr_nos (Eliminates N+1)
        java.util.Map<String, String> ibsSrNoMap = new java.util.HashMap<>();
        if (ibsCallRegistrationRepository != null && !callNoList.isEmpty()) {
            try {
                List<Object[]> srNoRows = ibsCallRegistrationRepository.findSrNosByCallNumbers(callNoList);
                if (srNoRows != null) {
                    srNoRows.forEach(row -> {
                        if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                            String cn = String.valueOf(row[0]).trim();
                            if (!ibsSrNoMap.containsKey(cn)) {
                                ibsSrNoMap.put(cn, String.valueOf(row[1]).trim());
                            }
                        }
                    });
                }
            } catch (Exception ex) {
                log.warn("Error batch fetching IBS sr_nos: {}", ex.getMessage());
            }
        }

        List<com.sarthi.SRailPad.dto.RailCancelledPaymentCallDto> result = new java.util.ArrayList<>();

        for (String callNo : allCallNos) {
            com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall callEntity = callMap.get(callNo);
            RailWorkflowTransaction latestTx = txMap.get(callNo);
            com.sarthi.SRailPad.entity.RailCallCancellationDetail cancelDetail = cancelMap.get(callNo);
            com.sarthi.SRailPad.entity.RailVendorFinancialLiability liability = liabilityMap.get(callNo);

            String callPlantId = null;
            if (callEntity != null && callEntity.getPlantId() != null && !callEntity.getPlantId().isBlank()) {
                callPlantId = callEntity.getPlantId();
            } else if (latestTx != null && latestTx.getPlantId() != null) {
                callPlantId = latestTx.getPlantId();
            }

            String callVendorCode = null;
            if (cancelDetail != null && cancelDetail.getVendorCode() != null && !cancelDetail.getVendorCode().isBlank()) {
                callVendorCode = cancelDetail.getVendorCode();
            } else if (callEntity != null && callEntity.getVendorCode() != null) {
                callVendorCode = callEntity.getVendorCode();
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

            if (base == 0.0 && !isNonChargeable && liability != null && liability.getAmount() != null) {
                base = liability.getAmount().doubleValue();
            }

            if (cancelRemarks != null) {
                String rem = cancelRemarks.toUpperCase();
                if (rem.contains("NON_CHARGEABLE") || rem.contains("NON-CHARGEABLE")) {
                    isNonChargeable = true;
                    base = 0.0;
                } else if (base == 0.0 && rem.contains("FINAL CANCELLATION CHARGES")) {
                    try {
                        String after = rem.substring(rem.indexOf("FINAL CANCELLATION CHARGES"));
                        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[0-9]+(?:,[0-9]+)*(?:\\.[0-9]+)?").matcher(after);
                        if (m.find()) {
                            base = Double.parseDouble(m.group().replace(",", ""));
                        }
                    } catch (Exception ignored) {}
                }
            }

            // Skip non-chargeable calls or zero charges
            if (isNonChargeable || base <= 0.0) {
                continue;
            }

            com.sarthi.SRailPad.dto.RailCancelledPaymentCallDto dto = new com.sarthi.SRailPad.dto.RailCancelledPaymentCallDto();
            dto.setWorkflowTransitionId(txId != null ? txId.intValue() : 0);
            dto.setCallNo(callNo);
            dto.setStatus("CANCELLED");
            dto.setCancelRemarks(cancelRemarks);
            dto.setAction(action);
            dto.setPlantId(callPlantId);
            dto.setVendorCode(callVendorCode != null ? callVendorCode : vendorCode);
            dto.setCreatedDate(createdDate);
            dto.setDocumentName(documentName);

            if (callEntity != null) {
                dto.setPoNo(callEntity.getPoNo());
                dto.setPoSr(callEntity.getPoSr());
                dto.setOfferedQty(callEntity.getTotalQty() != null ? callEntity.getTotalQty() : 0L);
                // Call date = date the call was raised (also sent to IBS as callRecvDt), not the inspection date
                dto.setCallDate(callEntity.getCreatedAt() != null
                        ? String.valueOf(callEntity.getCreatedAt().toLocalDate())
                        : (callEntity.getInspectionDate() != null ? String.valueOf(callEntity.getInspectionDate()) : null));
                dto.setDrawingNo(callEntity.getDrawingNo());
                dto.setRailPadType(callEntity.getRailPadType());

                // Fetch PO Header for Case No from preloaded map
                String rawPoNo = callEntity.getPoNo();
                String barePoNo = rawPoNo;
                if (barePoNo != null && barePoNo.contains("/")) {
                    barePoNo = barePoNo.split("/")[0].trim();
                }
                if (barePoNo != null) {
                    com.sarthi.entity.PoHeader header = poHeaderMap.get(barePoNo);
                    if (header != null && header.getCaseNo() != null) {
                        dto.setIbsCaseNo(header.getCaseNo());
                    }
                }
            }

            // Fetch IBS Call No (sr_no from preloaded map)
            String ibsCallNo = ibsSrNoMap.getOrDefault(callNo, "");
            dto.setIbsCallNo(ibsCallNo);

            String effectiveRio = (latestTx != null) ? latestTx.getRio() : null;
            if (effectiveRio == null || effectiveRio.isBlank()) {
                effectiveRio = "Northern";
            }
            dto.setRio(effectiveRio);

            String rioLower = effectiveRio.toLowerCase();
            String rioEmail = "nrinspn.fin@rites.com";
            if (rioLower.contains("east") || rioLower.contains("er") || rioLower.contains("kolkata")) {
                rioEmail = "callletter.er@rites.com";
            } else if (rioLower.contains("west") || rioLower.contains("wr") || rioLower.contains("mumbai")) {
                rioEmail = "dfo.wrio@rites.com";
            } else if (rioLower.contains("south") || rioLower.contains("sr") || rioLower.contains("chennai")) {
                rioEmail = "dfo.srio@rites.com";
            } else if (rioLower.contains("cent") || rioLower.contains("bhilai") || rioLower.contains("raipur") || rioLower.contains("cr") || rioLower.contains("crio")) {
                rioEmail = "dfo.crio@rites.com";
            }
            dto.setRioEmail(rioEmail);

            String liabilityPaymentStatus = "Payment Pending";
            if (liability != null && liability.getPaymentStatus() != null) {
                String ps = liability.getPaymentStatus().trim();
                if ("PAID".equalsIgnoreCase(ps) 
                        || "COMPLETED".equalsIgnoreCase(ps) 
                        || "PAYMENT COMPLETED".equalsIgnoreCase(ps) 
                        || "APPROVED".equalsIgnoreCase(ps) 
                        || "Approved by RITES Finance".equalsIgnoreCase(ps)) {
                    liabilityPaymentStatus = "Approved by RITES Finance";
                } else if ("PENDING".equalsIgnoreCase(ps) || "PAYMENT PENDING".equalsIgnoreCase(ps)) {
                    liabilityPaymentStatus = "Payment Pending";
                } else if (!ps.isEmpty()) {
                    liabilityPaymentStatus = ps;
                }
            }

            double gst = Math.round((base * 18.0) / 100.0);
            dto.setBasePayableAmount(base);
            dto.setGst(gst);
            dto.setTotalPayableAmount(base + gst);
            dto.setBankAccountDetails("SBI A/c: 39482910482, IFSC: SBIN0001234, Branch: RITES Central");
            dto.setPaymentReason("Cancellation");
            dto.setChargeType("Cancellation");
            dto.setPaymentStatus(liabilityPaymentStatus);

            result.add(dto);
        }
        return result;
    }

    @Override
    public boolean isPlantBlockedForCallRaising(String plantId, String vendorCode) {
        List<com.sarthi.SRailPad.dto.RailCancelledPaymentCallDto> list = getCancelledCallsForPayment(plantId, vendorCode);
        for (com.sarthi.SRailPad.dto.RailCancelledPaymentCallDto item : list) {
            // Check if this call is chargeable
            boolean isChargeable = (item.getTotalPayableAmount() != null && item.getTotalPayableAmount() > 0);
            if (!isChargeable && item.getCancelRemarks() != null) {
                String rem = item.getCancelRemarks().toUpperCase();
                if (rem.contains("CHARGEABLE") && !rem.contains("NON_CHARGEABLE") && !rem.contains("NON-CHARGEABLE")) {
                    isChargeable = true;
                }
            }
            if (isChargeable) {
                // If payment is pending or not approved, plant is blocked from raising new calls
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
    public com.sarthi.SRailPad.entity.RailCallCancellationDetail getCancellationDetails(String callNo) {
        if (callNo == null || callNo.isBlank()) return null;
        if (railCallCancellationDetailRepository != null) {
            return railCallCancellationDetailRepository.findByCallNumber(callNo.trim()).orElse(null);
        }
        return null;
    }

    private boolean shouldValidateRailIeRio(RailWorkflowTransaction current, String actionRaw) {
        if (current == null || current.getWorkflowId() == null || current.getWorkflowId() == 1) {
            return false;
        }
        String action = actionRaw != null ? actionRaw.trim().toUpperCase() : "";
        if (action.equals("VERIFY") || action.equals("RETURN_TO_VENDOR") || action.equals("FIX_ROUTING")
                || action.equals("CREATE_CALL") || action.equals("CALL_REGISTERED")
                || action.equals("UNLOCK") || action.startsWith("WITHDRAW")) {
            return false;
        }
        String nextRole = current.getNextRole() != null ? current.getNextRole().trim() : "";
        return !nextRole.equalsIgnoreCase("RIO Help Desk")
                && !nextRole.equalsIgnoreCase("Rail Vendor")
                && !nextRole.equalsIgnoreCase("Vendor");
    }

    private void validateRailIeCaseRioAccess(Long actionBy, String callNo) {
        if (callNo == null || callNo.isBlank() || railInspectionCallRepository == null || poHeaderRepository == null) {
            return;
        }
        RailInspectionCall ic = railInspectionCallRepository.findByCallNo(callNo.trim()).orElse(null);
        if (ic == null || ic.getPoNo() == null || ic.getPoNo().isBlank()) {
            return;
        }
        com.sarthi.entity.PoHeader poHeader = poHeaderRepository.findFirstByPoNoOrL5PoNo(ic.getPoNo().trim()).orElse(null);
        String caseNo = poHeader != null ? poHeader.getCaseNo() : null;
        if ((caseNo == null || caseNo.trim().isEmpty()) && poHeader != null && poItemRepository != null) {
            List<com.sarthi.entity.PoItem> items = poItemRepository.findByPoHeader_Id(poHeader.getId());
            if (items != null) {
                String targetSr = ic.getPoSr() != null ? ic.getPoSr().trim() : "";
                caseNo = items.stream()
                        .filter(i -> i.getItemSrNo() != null && i.getItemSrNo().trim().equalsIgnoreCase(targetSr))
                        .map(com.sarthi.entity.PoItem::getCaseNo)
                        .filter(c -> c != null && !c.trim().isEmpty())
                        .findFirst()
                        .orElse(items.stream()
                                .map(com.sarthi.entity.PoItem::getCaseNo)
                                .filter(c -> c != null && !c.trim().isEmpty())
                                .findFirst()
                                .orElse(null));
            }
        }
        UserMaster actionUser = actionBy != null
                ? userMasterRepository.findByUserId(Math.toIntExact(actionBy)).orElse(null)
                : null;
        RioUtil.validateIeCaseRioAccess(
                RioUtil.getAuthenticatedUser(),
                actionUser,
                userRoleMasterRepository,
                jdbcTemplate,
                rioUserRepository,
                caseNo,
                callNo
        );
    }

    // ─── IBS Payment Verification Proxy ──────────────────────────────────────────

    private static final String IBS_GET_BILL_DETAILS_URL =
            "https://ritesinsp.com/IBS2MobileAPI/Sarthi/get-bill-details";

    // IBS Bearer token — provided by RITES for server-side integration.
    // Store in environment variable IBS_BEARER_TOKEN for production.
    private String getIbsBearerToken() {
        String envToken = System.getenv("IBS_BEARER_TOKEN");
        if (envToken != null && !envToken.isBlank()) return envToken;
        // Fallback: use same CRIS credentials structure; update when RITES provides dedicated token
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
            log.error("Error calling IBS get-bill-details API for caseNo={}, callDate={}, ibsCallSno={}: {}",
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

        if (railVendorFinancialLiabilityRepository != null) {
            java.util.Optional<com.sarthi.SRailPad.entity.RailVendorFinancialLiability> liabOpt =
                    railVendorFinancialLiabilityRepository.findByCallNumber(cleanCallNo);

            com.sarthi.SRailPad.entity.RailVendorFinancialLiability liability;
            if (liabOpt.isPresent()) {
                liability = liabOpt.get();
            } else {
                // Create a new record if one doesn't exist yet
                liability = new com.sarthi.SRailPad.entity.RailVendorFinancialLiability();
                liability.setCallNumber(cleanCallNo);
                liability.setLiabilityType("CANCELLATION_CHARGES");

                // Attempt to pull amount from cancellation details
                if (railCallCancellationDetailRepository != null) {
                    railCallCancellationDetailRepository.findByCallNumber(cleanCallNo).ifPresent(cd -> {
                        if (cd.getFinalCancellationCharges() != null) {
                            liability.setAmount(cd.getFinalCancellationCharges());
                        } else if (cd.getCalculatedCharges() != null) {
                            liability.setAmount(cd.getCalculatedCharges());
                        }
                    });
                }
            }
            if ((liability.getVendorCode() == null || liability.getVendorCode().isBlank()) && railInspectionCallRepository != null) {
                railInspectionCallRepository.findByCallNo(cleanCallNo).ifPresent(c -> {
                    if (c.getVendorCode() != null) {
                        liability.setVendorCode(c.getVendorCode().replace(":", "").trim());
                    }
                });
            }
            if ((liability.getVendorCode() == null || liability.getVendorCode().isBlank()) && railWorkflowTransactionRepository != null) {
                RailWorkflowTransaction latestTx = railWorkflowTransactionRepository.findFirstByRequestIdOrderByWorkflowTransitionIdDesc(cleanCallNo);
                if (latestTx != null && latestTx.getVendorCode() != null) {
                    liability.setVendorCode(latestTx.getVendorCode().replace(":", "").trim());
                }
            }
            liability.setPaymentStatus("Approved by RITES Finance");
            liability.setUpdatedDate(java.time.LocalDateTime.now());
            railVendorFinancialLiabilityRepository.saveAndFlush(liability);
            log.info("Payment marked as 'Approved by RITES Finance' for call {} via IBS verification in rail_vendor_financial_liability.", cleanCallNo);
        }
    }

    @Override
    @Transactional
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
            if (railInspectionCompleteDetailsRepository != null) {
                Optional<RailInspectionCompleteDetails> detOpt = railInspectionCompleteDetailsRepository.findFirstByCallNoOrderByCreatedOnDesc(normalizedRequestId);
                if (detOpt.isPresent()) {
                    certificateNo = detOpt.get().getCertificateNo();
                    poNo = detOpt.get().getPoNo();
                    inspectionCreatedOn = detOpt.get().getCreatedOn();
                }
            }
        } catch (Exception ex) {
            log.warn("Error fetching inspection details for {}: {}", normalizedRequestId, ex.getMessage());
        }

        if (poNo == null && railInspectionCallRepository != null) {
            try {
                railInspectionCallRepository.findByCallNo(normalizedRequestId).ifPresent(c -> {
                    // fall back to poNo on call
                });
            } catch (Exception ignored) {}
        }

        // 1. Delete transitions with statuses/actions related to IC_ISSUE, COMPLETED, FINISH
        // and record each in WorkflowDeleteHistory (same as ERC)
        List<RailWorkflowTransaction> transitions = railWorkflowTransactionRepository.findByRequestIdOrderByWorkflowTransitionIdDesc(normalizedRequestId);
        if (transitions != null && !transitions.isEmpty()) {
            Date now = new Date();
            for (RailWorkflowTransaction tx : transitions) {
                String action = (tx.getAction() != null) ? tx.getAction().toUpperCase() : "";
                String jobStatus = (tx.getJobStatus() != null) ? tx.getJobStatus().toUpperCase() : "";
                String status = (tx.getStatus() != null) ? tx.getStatus().toUpperCase() : "";

                if (action.contains("IC_ISSUE") || action.contains("FINISH") || action.contains("COMPLETED")
                        || jobStatus.contains("IC_ISSUE") || jobStatus.contains("COMPLETED") || jobStatus.contains("FINISH")
                        || status.contains("IC_ISSUE") || status.contains("COMPLETED") || status.contains("FINISH")) {

                    // Save history record (mirrors ERC WorkflowDeleteHistory)
                    if (workflowDeleteHistoryRepository != null) {
                        try {
                            WorkflowDeleteHistory history = new WorkflowDeleteHistory();
                            history.setRequestId(normalizedRequestId);
                            history.setRequestType("RPP");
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
                            log.warn("Error saving workflow delete history for {}: {}", normalizedRequestId, ex.getMessage());
                        }
                    }

                    railWorkflowTransactionRepository.delete(tx);
                }
            }
        }

        // 2. Delete from railpad_process_save_ic_changes and railpad_final_save_ic_changes
        try {
            if (railpadProcessIcSaveChangesRepository != null) {
                railpadProcessIcSaveChangesRepository.findByIcNumber(normalizedRequestId)
                        .ifPresent(railpadProcessIcSaveChangesRepository::delete);
            }
        } catch (Exception ex) {
            log.warn("Error deleting railpad_process_save_ic_changes for {}: {}", normalizedRequestId, ex.getMessage());
        }

        try {
            if (railpadFinalIcSaveChangesRepository != null) {
                railpadFinalIcSaveChangesRepository.findByIcNumber(normalizedRequestId)
                        .ifPresent(railpadFinalIcSaveChangesRepository::delete);
            }
        } catch (Exception ex) {
            log.warn("Error deleting railpad_final_save_ic_changes for {}: {}", normalizedRequestId, ex.getMessage());
        }

        // 3. Delete from rail_inspection_complete_details if present
        try {
            if (railInspectionCompleteDetailsRepository != null) {
                railInspectionCompleteDetailsRepository.findFirstByCallNoOrderByCreatedOnDesc(normalizedRequestId)
                        .ifPresent(railInspectionCompleteDetailsRepository::delete);
            }
        } catch (Exception ex) {
            log.warn("Error deleting rail_inspection_complete_details for {}: {}", normalizedRequestId, ex.getMessage());
        }

        // 4. Update RailInspectionCall status to PENDING
        try {
            if (railInspectionCallRepository != null) {
                railInspectionCallRepository.findByCallNo(normalizedRequestId).ifPresent(ic -> {
                    ic.setStatus("PENDING");
                    railInspectionCallRepository.save(ic);
                });
            }
        } catch (Exception ex) {
            log.warn("Error updating rail_inspection_call status for {}: {}", normalizedRequestId, ex.getMessage());
        }
    }

    @Override
    @Transactional
    public void revertToIcIssuance(String requestId, Integer deletedBy) {
        if (requestId == null || requestId.trim().isEmpty()) {
            throw new IllegalArgumentException("Request ID is required");
        }
        String normalizedRequestId = requestId.trim();

        // Retrieve certificate No if exists
        String certNo = null;
        String poNo = null;
        LocalDateTime inspectionCreatedOn = null;
        try {
            if (railInspectionCompleteDetailsRepository != null) {
                Optional<RailInspectionCompleteDetails> detOpt = railInspectionCompleteDetailsRepository.findFirstByCallNoOrderByCreatedOnDesc(normalizedRequestId);
                if (detOpt.isPresent()) {
                    if (detOpt.get().getCertificateNo() != null) {
                        certNo = detOpt.get().getCertificateNo().trim();
                    }
                    poNo = detOpt.get().getPoNo();
                    inspectionCreatedOn = detOpt.get().getCreatedOn();
                }
            }
        } catch (Exception ex) {
            log.warn("Could not find certNo for {}: {}", normalizedRequestId, ex.getMessage());
        }

        // 1. Delete completion / e-signed transaction from rail_workflow_transaction and record history
        List<RailWorkflowTransaction> transitions = railWorkflowTransactionRepository.findByRequestIdOrderByWorkflowTransitionIdDesc(normalizedRequestId);
        if (transitions != null && !transitions.isEmpty()) {
            RailWorkflowTransaction latest = transitions.get(0);
            String action = (latest.getAction() != null) ? latest.getAction().toUpperCase() : "";
            String jobStatus = (latest.getJobStatus() != null) ? latest.getJobStatus().toUpperCase() : "";
            String status = (latest.getStatus() != null) ? latest.getStatus().toUpperCase() : "";

            if (action.contains("IC_GENERATION") || action.contains("GENERATE_IC") || action.contains("DSC_SIGN") || action.contains("SIGN")
                    || jobStatus.contains("IC_GENERATION") || jobStatus.contains("COMPLETED") || status.contains("COMPLETED")) {

                if (workflowDeleteHistoryRepository != null) {
                    try {
                        WorkflowDeleteHistory history = new WorkflowDeleteHistory();
                        history.setRequestId(normalizedRequestId);
                        history.setRequestType("RPP");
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
                        log.warn("Error saving workflow delete history in revertToIcIssuance for {}: {}", normalizedRequestId, ex.getMessage());
                    }
                }

                railWorkflowTransactionRepository.delete(latest);
            }
        }

        // 2. Delete from railpad_process_ic_edit and railpad_final_ic_edit
        try {
            if (railpadProcessIcEditRepository != null) {
                railpadProcessIcEditRepository.findByIcNumber(normalizedRequestId).ifPresent(railpadProcessIcEditRepository::delete);
                if (certNo != null && !certNo.isBlank()) {
                    railpadProcessIcEditRepository.findByIcNumber(certNo).ifPresent(railpadProcessIcEditRepository::delete);
                }
            }
        } catch (Exception ex) {
            log.warn("Error deleting railpad_process_ic_edit for {}: {}", normalizedRequestId, ex.getMessage());
        }

        try {
            if (railpadFinalIcEditRepository != null) {
                railpadFinalIcEditRepository.findByIcNumber(normalizedRequestId).ifPresent(railpadFinalIcEditRepository::delete);
                if (certNo != null && !certNo.isBlank()) {
                    railpadFinalIcEditRepository.findByIcNumber(certNo).ifPresent(railpadFinalIcEditRepository::delete);
                }
            }
        } catch (Exception ex) {
            log.warn("Error deleting railpad_final_ic_edit for {}: {}", normalizedRequestId, ex.getMessage());
        }

        // 3. Delete from certificate_storage
        try {
            if (certificateStorageRepository != null) {
                certificateStorageRepository.findByCallNumber(normalizedRequestId).ifPresent(certificateStorageRepository::delete);
                if (certNo != null && !certNo.isBlank()) {
                    certificateStorageRepository.findByIcNumber(certNo).ifPresent(certificateStorageRepository::delete);
                }
            }
        } catch (Exception ex) {
            log.warn("Error deleting certificate_storage for {}: {}", normalizedRequestId, ex.getMessage());
        }
    }
}
