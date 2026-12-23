package com.sarthi.service.Impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.dto.IcWorkflowTransitionDto;
import com.sarthi.dto.InspectionDataDto;
import com.sarthi.dto.DashboardKPIsDto;
import com.sarthi.dto.WorkflowDto;
import com.sarthi.dto.WorkflowDtos.TransitionActionReqDto;
import com.sarthi.dto.WorkflowDtos.TransitionDto;
import com.sarthi.dto.WorkflowDtos.WorkflowTransitionDto;
import com.sarthi.entity.*;
import com.sarthi.entity.WorkflowDeleteHistory;
import com.sarthi.entity.finalmaterial.FinalIcEdit;
import com.sarthi.entity.processmaterial.ProcessIcEdit;
import com.sarthi.entity.processmaterial.ProcessInspectionDetails;
import com.sarthi.entity.rawmaterial.InspectionCall;
import com.sarthi.entity.rawmaterial.RmHeatQuantity;
import com.sarthi.entity.rawmaterial.RmIcEdit;
import com.sarthi.entity.rawmaterial.RmInspectionDetails;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import com.sarthi.repository.*;
import com.sarthi.repository.finalmaterial.FinalIcEditRepository;
import com.sarthi.repository.finalmaterial.FinalInspectionDetailsRepository;
import com.sarthi.repository.finalmaterial.FinalInspectionLotDetailsRepository;
import com.sarthi.repository.finalmaterial.FinalProcessIcMappingRepository;
import com.sarthi.repository.processmaterial.ProcessIcEditRepository;
import com.sarthi.repository.processmaterial.ProcessInspectionDetailsRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.repository.rawmaterial.RmHeatQuantityRepository;
import com.sarthi.repository.rawmaterial.RmIcEditRepository;
import com.sarthi.repository.rawmaterial.RmInspectionDetailsRepository;
import com.sarthi.service.WorkflowService;
import com.sarthi.util.RioUtil;

import com.sarthi.util.NotificationService;
import jakarta.persistence.criteria.CriteriaBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.hibernate.query.sqm.tree.SqmNode.log;

@Service
public class WorkflowServiceImpl implements WorkflowService {
    @Autowired
    private WorkflowMasterRepository workflowMasterRepository;
    @Autowired
    private ErcIcNumberSyncService ercIcNumberSyncService;
    @Autowired
    private com.sarthi.notification.sms.CallSmsNotifier callSmsNotifier;
    @Autowired
    private UserMasterRepository userMasterRepository;
    @Autowired
    private TransitionMasterRepository transitionMasterRepository;
    @Autowired
    private WorkflowTransitionRepository workflowTransitionRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.sarthi.service.CallIeStatusSnapshotService callIeStatusSnapshotService;
    @Autowired
    private RoleMasterRepository roleMasterRepository;
    @Autowired
    private PincodeClusterRepository pincodeClusterRepository;
    @Autowired
    private ClusterRioUserRepository clusterRioUserRepository;
    @Autowired
    private RegionClusterRepository regionClusterRepository;
    @Autowired
    private ClusterPrimaryIeRepository clusterPrimaryIeRepository;
    @Autowired
    private ClusterSecondaryIeRepository clusterSecondaryIeRepository;
    @Autowired
    private TransitionConditionMasterRepository transitionConditionMasterRepository;
    @Autowired
    private ClusterCmUserRepository clusterCmUserRepository;
    @Autowired
    private ProcessIeMasterRepository processIeMasterRepository;
    @Autowired
    private ProcessIeMappingRepository processIeMappingRepository;
    @Autowired
    private RegionSbuHeadRepository regionSbuHeadRepository;
    @Autowired
    private InspectionCallRepository inspectionCallRepository;

    @Autowired
    private IeFieldsMappingRepository ieFieldsMappingRepository;
    @Autowired
    private PincodePoIMappingRepository pincodePoIMappingRepository;
    @Autowired
    private IePincodePoiMappingRepository iePincodePoiMappingRepository;
    @Autowired
    private ieControllingManagerRepository ieControllingManagerRepository;

    @Autowired
    private  ProcessIeUsersRepository processIeUsersRepository;
    @Autowired
    private IePoiMappingRepository iePoiMappingRepository;
    @Autowired
    private InspectionCompleteDetailsRepository inspectionCompleteDetailsRepository;

    @Autowired
    private FinalIeMappingRepository finalIeMappingRepository;

    @Autowired
    private ProcessIeQtyRepository processIeQtyRepository;

    @Autowired
    private ProcessInspectionDetailsRepository processInspectionDetailsRepository;

    @Autowired(required = false)
    private com.sarthi.repository.processmaterial.ProcessLineFinalResultRepository processLineFinalResultRepository;

    @Autowired
    private FinalInspectionDetailsRepository finalInspectionDetailsRepository;

    @Autowired
    private FinalInspectionLotDetailsRepository finalInspectionLotDetailsRepository;

    @Autowired
    private FinalProcessIcMappingRepository finalProcessIcMappingRepository;

    @Autowired
    private PoHeaderRepository poHeaderRepository;
    @Autowired
    private VendorMasterRepository vendorMasterRepository;
    @Autowired
    private RmInspectionDetailsRepository rmInspectionDetailsRepository;
    @Autowired
    private RmHeatQuantityRepository rmHeatQuantityRepository;
    @Autowired
    private InventoryEntryRepository inventoryEntryRepository;

    @Autowired
    private PoiProcessIeMappingRepository poiProcessIeMappingRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private CallCancellationDetailRepository callCancellationDetailRepository;
    @Autowired
    private VendorFinancialLiabilityRepository vendorFinancialLiabilityRepository;
    @Autowired
    private PoItemRepository poItemRepository;
    @Autowired
    private com.sarthi.callvalue.service.CallValueService callValueService;
    @Autowired(required = false)
    private IbsCallRegistrationRepository ibsCallRegistrationRepository;
    @Autowired(required = false)
    private com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCallRepository railInspectionCallRepository;

    @Autowired(required = false)
    private com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperInspectionCallRepository sleeperInspectionCallRepository;
    @Autowired(required = false)
    private InspectionCallDetailsRepository inspectionCallDetailsRepository;
    @Autowired
    private WorkflowDeleteHistoryRepository workflowDeleteHistoryRepository;
    @Autowired
    private RmIcEditRepository rmIcEditRepository;
    @Autowired
    private com.sarthi.repository.rawmaterial.RmIcSaveChangesRepository rmIcSaveChangesRepository;
    @Autowired
    private com.sarthi.repository.processmaterial.ProcessIcSaveChangesRepository processIcSaveChangesRepository;
    @Autowired
    private com.sarthi.repository.finalmaterial.FinalIcSaveChangesRepository finalIcSaveChangesRepository;
    @Autowired
    private com.sarthi.service.AzureBlobStorageService azureBlobStorageService;
    @Autowired
    private ProcessIcEditRepository processIcEditRepository;
    @Autowired
    private FinalIcEditRepository finalIcEditRepository;
    @Autowired(required = false)
    private com.sarthi.repository.certificate.CertificateStorageRepository certificateStorageRepository;
    @Autowired(required = false)
    private IeProfileRepository ieProfileRepository;
    @Autowired(required = false)
    private RioUserRepository rioUserRepository;
    @Autowired(required = false)
    private com.sarthi.repository.UserRoleMasterRepository userRoleMasterRepository;
    private static final Logger log =
            LoggerFactory.getLogger(WorkflowServiceImpl.class);



    public void validateUser(Integer userId) {
        UserMaster userMaster = userMasterRepository.findById(userId).orElseThrow(() -> new InvalidInputException(new ErrorDetails(AppConstant.USER_NOT_FOUND, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION, "User not found.")));
    }
    @Override
    @Transactional
    public WorkflowTransitionDto initiateWorkflow(String requestId, Integer createdBy, String workflowName, String pincode) {


        // Validate vendor
      //  userService.validateUser(createdBy);
        validateUser(createdBy);

        // UPDATE INSPECTION CALL CREATED_BY FIELD
        // When workflow is initiated, update the inspection_call.created_by to the actual user ID
        try {
            InspectionCall inspectionCall = inspectionCallRepository.findByIcNumber(requestId).orElse(null);
            if (inspectionCall != null &&
                (inspectionCall.getCreatedBy() == null ||
                 inspectionCall.getCreatedBy().equalsIgnoreCase("system") ||
                 inspectionCall.getCreatedBy().equals("0"))) {

                inspectionCall.setCreatedBy(String.valueOf(createdBy));
                inspectionCall.setUpdatedBy(String.valueOf(createdBy));
                inspectionCallRepository.save(inspectionCall);
                System.out.println("✅ Updated inspection_call.created_by to: " + createdBy + " for IC: " + requestId);
            }
        } catch (Exception e) {
            System.out.println("⚠️ Could not update inspection_call.created_by: " + e.getMessage());
            // Don't fail the workflow if this update fails
        }

        // Fetch workflow
         WorkflowMaster workflow = workflowMasterRepository.findByWorkflowName(workflowName);

        if (Objects.isNull(workflow)) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Workflow not found"
                    )
            );
        }

      //  TransitionMaster transition = null;

        // Fetch initial transition
        TransitionMaster transition = transitionMasterRepository
                .findByWorkflowIdAndTransitionOrder(workflow.getWorkflowId(), 1)
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Initial transition not found"
                        )
                ));
        // Prevent duplicate workflow
        WorkflowTransition exists = workflowTransitionRepository
                .findByWorkflowIdAndRequestId(workflow.getWorkflowId(), requestId);
      if (Objects.nonNull(exists)) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Workflow already initiated for this request"
                    )
            );
        }
        // If IE is scheduling IC → start workflowId=2
        if (workflowName.equalsIgnoreCase("IE INSPECTION")) {

              //  WorkflowTransition last =
                //        workflowTransitionRepository.findTopByRequestIdOrderByWorkflowTransitionIdDesc(requestId);
            WorkflowTransition last =
                    workflowTransitionRepository
                            .findTopByRequestIdAndStatusOrderByWorkflowTransitionIdDesc(requestId, "CALL_REGISTERED");

            System.out.println("Last CALL_REGISTERED record: " + last);

            System.out.print(last);
         //    String inspectionType ="PROCESS";
          Optional<InspectionCall> i = inspectionCallRepository.findByIcNumber(requestId);

          InspectionCall ic =null;
          if(i.isPresent()){
              ic= i.get();
          }
          validateErcIeCaseRioAccess(createdBy, requestId, ic);
               if(ic.getTypeOfCall().equalsIgnoreCase("PROCESS")){
                  //  && last.getNextRoleName().equalsIgnoreCase("IE")
                 //  validateProcessIeAction(last.getProcessIeUserId(),createdBy);
                 /*  validateProcessIeAction(

                           last.getProcessIeUserId().longValue(),
                           createdBy.longValue(), ic.getPlaceOfInspection()
                   );*/
                   validateProcessIeAction(
                           createdBy.longValue(), ic.getPlaceOfInspection()
                   );

               }else if (ic.getTypeOfCall().equalsIgnoreCase("FINAL")) {

                   validateFinalIeAction(
                           last.getWorkflowTransitionId(),
                           createdBy,
                           last.getAssignedToUser()
                   );
               }else {
                   if (last.getAssignedToUser() == null ||
                           !last.getAssignedToUser().equals(createdBy)) {// Only assigned IE can act

                       throw new InvalidInputException(
                               new ErrorDetails(
                                       AppConstant.ACCESS_DENIED,
                                       AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                       AppConstant.ERROR_TYPE_VALIDATION,
                                       "You are not authorized to act on this inspection call."
                               )
                       );
                   }
               }

            // Fetch first transition of IE workflow
            TransitionMaster transitionMaster = transitionMasterRepository
                    .findByWorkflowIdAndTransitionOrder(workflow.getWorkflowId(), 1)
                    .orElseThrow(() -> new BusinessException(
                            new ErrorDetails(
                                    AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "Initial IE transition not found"
                            )
                    ));

            System.out.print(transitionMaster);
            WorkflowTransition entry = new WorkflowTransition();
            entry.setWorkflowId(workflow.getWorkflowId());
            entry.setTransitionId(transition.getTransitionId());
            entry.setRequestId(requestId);
            entry.setStatus("IE_SCHEDULED");
            entry.setAction("IE_SCHEDULE_CALL");
            entry.setRemarks("IE has scheduled the call");
            entry.setCreatedBy(last != null ? last.getCreatedBy() : createdBy);
            entry.setModifiedBy(createdBy);
            entry.setCreatedDate(new Date());
            entry.setCurrentRole(String.valueOf(transitionMaster.getCurrentRoleId()));
            entry.setNextRole(String.valueOf(transitionMaster.getNextRoleId()));
            entry.setCurrentRoleName(roleNameById(transitionMaster.getCurrentRoleId()));
            entry.setNextRoleName(roleNameById(transitionMaster.getNextRoleId()));
            if (ic.getTypeOfCall().equalsIgnoreCase("Raw Material") || ic.getTypeOfCall().equalsIgnoreCase("FINAL") || ic.getTypeOfCall().equalsIgnoreCase("Final")) {
                entry.setAssignedToUser(createdBy);
            } else {
                entry.setAssignedToUser(null);
            }
            entry.setJobStatus("ASSIGNED");
            entry.setProcessIeUserId(last.getProcessIeUserId());
            entry.setWorkflowSequence(last.getWorkflowSequence()+1);
            entry.setRio(last != null ? last.getRio() : null);
            workflowTransitionRepository.save(entry);

            if ("Final".equalsIgnoreCase(ic.getTypeOfCall()) || "FINAL".equalsIgnoreCase(ic.getTypeOfCall())) {
                if (entry.getAssignedToUser() != null) {
                    FinalIeMapping finalMapping = new FinalIeMapping();
                    finalMapping.setWorkflowTransitionId(entry.getWorkflowTransitionId());
                    finalMapping.setIeUserId(entry.getAssignedToUser());
                    finalIeMappingRepository.save(finalMapping);
                }
            }

            return mapWorkflowTransition(entry);
        }

        Integer assignedRioUserId =null;
        String rio = null;
        PincodePoIMapping poi = null;


          if (workflowName.equalsIgnoreCase("INSPECTION CALL")) {

              // Step 1: Get cluster by pincode
           /*   PincodeCluster cluster = pincodeClusterRepository.findByPincode(pincode)
                      .orElseThrow(() -> new BusinessException(
                              new ErrorDetails(
                                      AppConstant.ERROR_CODE_RESOURCE,
                                      AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                      AppConstant.ERROR_TYPE_VALIDATION,
                                      "No cluster found for pincode")));

              // Step 2: Get region for that cluster
              RegionCluster region = regionClusterRepository.findByClusterName(cluster.getClusterName())
                      .orElseThrow(() -> new BusinessException(
                              new ErrorDetails(
                                      AppConstant.ERROR_CODE_RESOURCE,
                                      AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                      AppConstant.ERROR_TYPE_VALIDATION,
                               "No region found for cluster")
                      ));

              // Find RIO user for that region
              ClusterRioUser rioUser = clusterRioUserRepository.findByClusterName(cluster.getClusterName())
                      .orElseThrow(() -> new BusinessException(
                              new ErrorDetails(
                                      AppConstant.ERROR_CODE_RESOURCE,
                                      AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                      AppConstant.ERROR_TYPE_VALIDATION,
                         "No RIO user found for region")
                      ));*/

              InspectionCall ic = inspectionCallRepository.findByIcNumber(requestId)
                      .orElseThrow(() -> new BusinessException(
                              new ErrorDetails(
                                      AppConstant.ERROR_CODE_INVALID,
                                      AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                      AppConstant.ERROR_TYPE_VALIDATION,
                                      "Place of Inspection (POI) is not assigned"
                              )
                      ));

              //  PincodePoIMapping poi = pincodePoIMappingRepository.findByPoiCode(ic.getPlaceOfInspection());


              poi =
                      pincodePoIMappingRepository.findByPoiCode(ic.getPlaceOfInspection())
                              .orElse(null);
              String stage = null;
              if(ic.getTypeOfCall().equalsIgnoreCase("Raw Material")){
                  stage ="R";
              }else if(ic.getTypeOfCall().equalsIgnoreCase("Process")){
                  stage="P";
              }else{
                  stage="F";
              }
              String product ="ERC";
              String pinCode = poi != null ? poi.getPinCode() : pincode;

              if (pinCode != null && !pinCode.isBlank()) {
                  IEFieldsMapping mapping =
                          ieFieldsMappingRepository
                                  .findByPinCodeProductAndStageMatch(pinCode, product, stage)
                                  .orElse(null);
                  if (mapping != null && mapping.getRio() != null) {
                      rio = mapping.getRio();
                  }
              }

              if (rio == null || rio.isBlank()) {
                  rio = "NRIO";
              }
          }

        // Create transition entry
        WorkflowTransition entry = new WorkflowTransition();
        entry.setWorkflowId(workflow.getWorkflowId());
        entry.setTransitionId(transition.getTransitionId());
        entry.setRequestId(requestId);
        entry.setStatus(AppConstant.CREATED_TYPE);
        entry.setJobStatus(AppConstant.CREATED_TYPE);
        entry.setAssignedToUser(null);
        entry.setCurrentRoleName(roleNameById(transition.getCurrentRoleId()));
        entry.setNextRole(String.valueOf(transition.getNextRoleId()));
        entry.setCurrentRole(String.valueOf(transition.getCurrentRoleId()));
        entry.setNextRoleName(roleNameById(transition.getNextRoleId()));
        entry.setCreatedBy(createdBy);
        entry.setCreatedDate(new Date());
        entry.setWorkflowSequence(1);

        if(workflow.getWorkflowName().equalsIgnoreCase("INSPECTION CALL")){
            entry.setAssignedToUser(null);
            entry.setRio(rio);
            String productType = "ERC";
            try {
                notificationService.sendInspectionCallAssignedToRio(
                      productType,  rio,
                        requestId
                );
            } catch (Exception ne) {
                // Ignore notification failure
            }
        }

        workflowTransitionRepository.save(entry);

        // DIRECT CALL FORWARDING: If an IE is mapped for this POI, auto-forward to CALL_REGISTERED!
        if (workflow.getWorkflowName().equalsIgnoreCase("INSPECTION CALL")) {
            InspectionCall ic = inspectionCallRepository.findByIcNumber(requestId).orElse(null);
            if (ic != null && ic.getPlaceOfInspection() != null) {
                String stage = "R";
                if ("Process".equalsIgnoreCase(ic.getTypeOfCall())) {
                    stage = "P";
                } else if ("Final".equalsIgnoreCase(ic.getTypeOfCall())) {
                    stage = "F";
                }

                String poiPinCode = (poi != null && poi.getPinCode() != null) ? poi.getPinCode() : pincode;
                Integer mappedIeUserId = resolveMappedIeForErc(ic, poiPinCode, stage);

                if (mappedIeUserId != null) {
                    // Call value rule: >= Rs 50 lakh (incl. GST) needs Regular IE(s), else park at Call Desk
                    com.sarthi.callvalue.dto.AssignmentDecision decision = callValueService.checkAutoAssignment(
                            com.sarthi.callvalue.CallValueConstants.PRODUCT_ERC, requestId,
                            ercAutoAssignIeUserIds(ic, mappedIeUserId, stage));
                    entry.setCallValue(decision.callValue());
                    entry.setParkReason(decision.parkReason());
                    workflowTransitionRepository.save(entry);
                    if (decision.parked()) {
                        return mapWorkflowTransition(entry);
                    }

                    WorkflowTransitionDto autoVerifiedDto = autoVerifyAndRegisterErcCall(entry, ic, mappedIeUserId, stage, rio, createdBy);
                    if (autoVerifiedDto != null) {
                        return autoVerifiedDto;
                    }
                }
            }
        }

        return mapWorkflowTransition(entry);
    }

    /**
     * Automatically verifies and registers an ERC inspection call to the mapped IE.
     */
    public WorkflowTransitionDto autoVerifyAndRegisterErcCall(
            WorkflowTransition current,
            InspectionCall ic,
            Integer mappedIeUserId,
            String stage,
            String rio,
            Integer actionBy
    ) {
        TransitionMaster verifyTransition = transitionMasterRepository.findByTransitionName("VERIFY_CALL");
        TransitionMaster callRegTransition = transitionMasterRepository.findByTransitionName("CALL_REGISTERED");

        if (verifyTransition == null || callRegTransition == null) {
            return null;
        }

        Integer creator = actionBy != null ? actionBy : (current.getCreatedBy() != null ? current.getCreatedBy() : mappedIeUserId);
        String effectiveRio = rio != null ? rio : current.getRio();

        // 1. Create VERIFIED transition
        WorkflowTransition verified = new WorkflowTransition();
        verified.setWorkflowId(current.getWorkflowId());
        verified.setTransitionId(verifyTransition.getTransitionId());
        verified.setRequestId(current.getRequestId());
        verified.setStatus("VERIFIED");
        verified.setAction("AUTO_VERIFY");
        verified.setRemarks("Auto-forwarded: Verified via POI mapping");
        verified.setCreatedBy(creator);
        verified.setCreatedDate(new Date());
        verified.setRio(effectiveRio);
        verified.setWorkflowSequence(current.getWorkflowSequence() + 1);
        verified.setCurrentRole(String.valueOf(verifyTransition.getCurrentRoleId()));
        verified.setCurrentRoleName(roleNameById(verifyTransition.getCurrentRoleId()));
        verified.setNextRole(String.valueOf(verifyTransition.getNextRoleId()));
        verified.setNextRoleName(roleNameById(verifyTransition.getNextRoleId()));
        workflowTransitionRepository.save(verified);

        // 2. Create CALL_REGISTERED transition
        WorkflowTransition callReg = new WorkflowTransition();
        callReg.setWorkflowId(current.getWorkflowId());
        callReg.setTransitionId(callRegTransition.getTransitionId());
        callReg.setRequestId(current.getRequestId());
        callReg.setStatus("CALL_REGISTERED");
        // Same job status as the manual Call Desk verify: the IE / Process IE pending lists
        // (findPendingByRoles / findPendingByRole) only accept 'VERIFIED', not 'CALL_REGISTERED'.
        callReg.setJobStatus("VERIFIED");
        callReg.setAction("AUTO_REGISTER");
        callReg.setRemarks("Auto-forwarded: Registered to mapped IE");
        callReg.setCreatedBy(creator);
        callReg.setCreatedDate(new Date());
        callReg.setRio(effectiveRio);
        callReg.setWorkflowSequence(verified.getWorkflowSequence() + 1);
        // Process call: like the manual Call Desk verify, no single IE is assigned; it is open to every
        // Process IE mapped to the POI (poi_process_ie_mapping -> processIes). RM / Final go to the mapped IE.
        boolean isProcessCall = "P".equals(stage) || "Process".equalsIgnoreCase(ic.getTypeOfCall());
        if (!isProcessCall) {
            callReg.setAssignedToUser(mappedIeUserId);
        }
        callReg.setCurrentRole(String.valueOf(callRegTransition.getCurrentRoleId()));
        callReg.setCurrentRoleName(roleNameById(callRegTransition.getCurrentRoleId()));
        // Process call: same Process IE role override as the manual Call Desk path (role 3 IE -> 7 Process IE),
        // otherwise the call goes to "IE" and the mapped Process IE never sees it in the pending list.
        Integer callRegNextRoleId = callRegTransition.getNextRoleId();
        if (isProcessCall && callRegNextRoleId != null && callRegNextRoleId == 3) {
            callRegNextRoleId = 7; // ROLE ID FOR PROCESS IE
        }
        callReg.setNextRole(String.valueOf(callRegNextRoleId));
        callReg.setNextRoleName(roleNameById(callRegNextRoleId));
        workflowTransitionRepository.save(callReg);

        // 3. If Final call: populate final_ie_mapping
        if ("F".equals(stage) || "Final".equalsIgnoreCase(ic.getTypeOfCall())) {
            List<IePincodePoiMapping> ieMappings = iePincodePoiMappingRepository.findByPoiCode(ic.getPlaceOfInspection());
            if (ieMappings != null) {
                for (IePincodePoiMapping m : ieMappings) {
                    if (m.getEmployeeCode() != null && !m.getEmployeeCode().trim().isEmpty()) {
                        UserMaster u = userMasterRepository.findByEmployeeCode(m.getEmployeeCode().trim());
                        if (u != null) {
                            FinalIeMapping fim = new FinalIeMapping();
                            fim.setWorkflowTransitionId(callReg.getWorkflowTransitionId());
                            fim.setIeUserId(u.getUserId());
                            finalIeMappingRepository.save(fim);
                        }
                    }
                }
            }
        }

        // 4. Send registered notification
        try {
            notificationService.sendCallRegisteredNotification(current.getRequestId(), ic.getPlaceOfInspection(), "CALL_REGISTERED");
        } catch (Exception ne) {}

        return mapWorkflowTransition(callReg);
    }

    /**
     * IEs the auto-assigned call would reach: Process call → every Process IE mapped to the POI
     * (call is open to all of them); RM / Final → the single mapped IE.
     */
    private List<Integer> ercAutoAssignIeUserIds(InspectionCall ic, Integer mappedIeUserId, String stage) {
        boolean isProcessCall = "P".equals(stage) || "Process".equalsIgnoreCase(ic.getTypeOfCall());
        if (isProcessCall && ic.getPlaceOfInspection() != null) {
            List<Long> ids = poiProcessIeMappingRepository.findUserIdsByPoiCode(ic.getPlaceOfInspection().trim());
            if (ids != null && !ids.isEmpty()) {
                return ids.stream().filter(java.util.Objects::nonNull).map(Long::intValue).toList();
            }
        }
        return List.of(mappedIeUserId);
    }

    /**
     * Resolves the mapped IE userId for an ERC inspection call based on POI mapping tables.
     * Returns the mapped IE's userId, or null if unmapped / ambiguous.
     */
    private Integer resolveMappedIeForErc(InspectionCall ic, String pinCode, String stage) {
        if (ic == null || ic.getPlaceOfInspection() == null) {
            return null;
        }
        String poiCode = ic.getPlaceOfInspection().trim();
        String callNo = ic.getIcNumber();

        // 1. Process stage ("P" / "EP") uses poi_process_ie_mapping
        if ("P".equalsIgnoreCase(stage) || (callNo != null && callNo.startsWith("EP")) || "PROCESS".equalsIgnoreCase(ic.getTypeOfCall())) {
            try {
                List<Long> userIds = poiProcessIeMappingRepository.findUserIdsByPoiCode(poiCode);
                if (userIds != null && !userIds.isEmpty() && userIds.get(0) != null) {
                    return userIds.get(0).intValue();
                }
            } catch (Exception e) {}
            return null;
        }

        // 2. Raw Material ("R") and Final ("F") stages:
        // Priority 1: Check findIeEmpCodeWithName (the exact query used by Call Desk to display CURRENT SYSTEM MAPPED IE)
        try {
            List<String> ieEmpNames = iePincodePoiMappingRepository.findIeEmpCodeWithName(poiCode);
            if (ieEmpNames != null && !ieEmpNames.isEmpty()) {
                for (String ieStr : ieEmpNames) {
                    if (ieStr == null || ieStr.isBlank()) continue;
                    String empCode = null;
                    if (ieStr.contains("-")) {
                        empCode = ieStr.split("-")[0].trim();
                    } else if (ieStr.contains("(") && ieStr.contains(")")) {
                        empCode = ieStr.substring(ieStr.indexOf('(') + 1, ieStr.indexOf(')')).trim();
                    } else {
                        empCode = ieStr.trim();
                    }
                    if (empCode != null && !empCode.isEmpty()) {
                        Optional<UserMaster> optUm = userMasterRepository.findFirstByEmployeeCode(empCode);
                        if (optUm.isPresent()) {
                            return optUm.get().getUserId();
                        }
                        UserMaster um = userMasterRepository.findByEmployeeCode(empCode);
                        if (um != null) {
                            return um.getUserId();
                        }
                    }
                }
            }
        } catch (Exception e) {}

        // Priority 2: Primary IE
        try {
            if (pinCode != null && !pinCode.isBlank()) {
                List<String> primaryIe = iePincodePoiMappingRepository.findPrimaryIe(pinCode, "ERC", poiCode);
                if (primaryIe != null && primaryIe.size() == 1 && primaryIe.get(0) != null && !primaryIe.get(0).trim().isEmpty()) {
                    String empCode = primaryIe.get(0).trim();
                    Optional<UserMaster> optUm = userMasterRepository.findFirstByEmployeeCode(empCode);
                    if (optUm.isPresent()) {
                        return optUm.get().getUserId();
                    }
                    UserMaster um = userMasterRepository.findByEmployeeCode(empCode);
                    if (um != null) {
                        return um.getUserId();
                    }
                }
            }
        } catch (Exception e) {}

        // Priority 3: Secondary IE
        try {
            if (pinCode != null && !pinCode.isBlank()) {
                List<String> secondaryIe = iePincodePoiMappingRepository.findSecondaryIe(pinCode, "ERC", poiCode);
                if (secondaryIe != null && secondaryIe.size() == 1 && secondaryIe.get(0) != null && !secondaryIe.get(0).trim().isEmpty()) {
                    String empCode = secondaryIe.get(0).trim();
                    Optional<UserMaster> optUm = userMasterRepository.findFirstByEmployeeCode(empCode);
                    if (optUm.isPresent()) {
                        return optUm.get().getUserId();
                    }
                    UserMaster um = userMasterRepository.findByEmployeeCode(empCode);
                    if (um != null) {
                        return um.getUserId();
                    }
                }
            }
        } catch (Exception e) {}

        // Priority 4: Fallback directly by POI code
        try {
            List<IePincodePoiMapping> poiMappings = iePincodePoiMappingRepository.findByPoiCode(poiCode);
            if (poiMappings == null || poiMappings.isEmpty()) {
                String cleanPoi = poiCode.replaceAll("^:+", "").trim();
                poiMappings = iePincodePoiMappingRepository.findByPoiCode(cleanPoi);
            }
            if (poiMappings != null && !poiMappings.isEmpty()) {
                for (IePincodePoiMapping m : poiMappings) {
                    if (m.getEmployeeCode() != null && !m.getEmployeeCode().trim().isEmpty()) {
                        Optional<UserMaster> optUm = userMasterRepository.findFirstByEmployeeCode(m.getEmployeeCode().trim());
                        if (optUm.isPresent()) {
                            return optUm.get().getUserId();
                        }
                    }
                }
            }
        } catch (Exception e) {}

        return null;
    }


    private void validateFinalIeAction(
            Integer workflowTransitionId,
            Integer actionBy,
            Integer assignedToUser
    ) {
        boolean allowed = finalIeMappingRepository
                .existsByWorkflowTransitionIdAndIeUserId(workflowTransitionId, actionBy);

        // Fallback: if no FinalIeMapping row exists for this transition (e.g. DSC_SIGN_IC
        // transition was created without copying rows), check assigned_to_user directly.
        if (!allowed && assignedToUser != null) {
            allowed = assignedToUser.equals(actionBy);
        }

        if (!allowed) {
            throw new InvalidInputException(
                    new ErrorDetails(
                            AppConstant.ACCESS_DENIED,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "You are not authorized to act on this FINAL inspection."
                    )
            );
        }
    }
/*
    private void validateProcessIeAction(Long processIeUserId, Long actionBy,String poicode) {

//        List<ProcessIeUsers> mappings =
//                processIeUsersRepository.findAllByProcessUserId(Math.toIntExact(processIeUserId));

        List<Long> mappings =
                processIeUsersRepository.findIeUsersByProcessIeAndPoi(Math.toIntExact(processIeUserId), poicode);

        System.out.println(mappings);
        if (mappings.isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "No IE users mapped under Process IE user: " + processIeUserId
                    )
            );
        }

//        List<Long> allowedUsers = mappings.stream()
//                .map(ProcessIeUsers::getIeUserId)
//                .collect(Collectors.toList());
//
//        allowedUsers.add(processIeUserId);

        if (!mappings.contains(actionBy)) {
            throw new InvalidInputException(
                    new ErrorDetails(
                            AppConstant.ACCESS_DENIED,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "You are not authorized to perform this action. " +
                                    "User " + actionBy + " is not under Process IE user " + processIeUserId
                    )
            );
        }
    }*/

    private void validateProcessIeAction(Long actionBy, String poiCode) {

        //  Get all userIds mapped to POI
        List<Long> userIds =
                poiProcessIeMappingRepository.findUserIdsByPoiCode(poiCode);

        if (userIds == null || userIds.isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "No Process IE mapped for POI: " + poiCode
                    )
            );
        }

        //  Validate user
        if (!userIds.contains(actionBy)) {
            throw new InvalidInputException(
                    new ErrorDetails(
                            AppConstant.ACCESS_DENIED,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "You are not authorized for POI " + poiCode +
                                    ". User " + actionBy + " is not mapped."
                    )
            );
        }
    }

/*
    private void validateProcessIeAction(Integer processIeUserId, Integer actionBy) {


        List<ProcessIeMapping> mappings =
                processIeMappingRepository.findByProcessIeUserId(processIeUserId);

        if (mappings.isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "No IE users mapped under Process IE user: " + processIeUserId)
            );
        }

        List<Integer> allowedIeUsers = mappings.stream()
                .map(ProcessIeMapping::getIeUserId)
                .collect(Collectors.toList());
        allowedIeUsers.add(processIeUserId);
        System.out.print("users"+ allowedIeUsers);

        //  If actionBy is NOT part of allowed list Reject
        if (!allowedIeUsers.contains(actionBy)) {
            throw new InvalidInputException(
                    new ErrorDetails(
                            AppConstant.ACCESS_DENIED,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "You are not authorized to perform this action. " +
                                    "User " + actionBy + " is not under Process IE user " + processIeUserId
                    )
            );
        }
    }*/

    private static final List<String> PROCESS_SWIFTS =
            List.of("A", "B", "C", "G");

    private boolean shouldValidateErcIeRio(WorkflowTransition current, String actionRaw) {
        if (current == null) {
            return false;
        }
        String action = actionRaw != null ? actionRaw.trim().toUpperCase() : "";
        if (action.equals("VERIFY") || action.equals("RETURN_TO_VENDOR") || action.equals("FIX_ROUTING")
                || action.equals("CREATE_CALL") || action.equals("CALL_REGISTERED")
                || action.equals("CONFIRM_CANCEL_AFTER_PAYMENT") || action.equals("REQUEST_QTY_EDIT")
                || action.startsWith("PAYMENT_") || action.startsWith("PARKED_PAYMENT_")
                || action.startsWith("CM_") || action.startsWith("SBU_HEAD_")
                || action.startsWith("WITHDRAW")) {
            return false;
        }
        String nextRole = current.getNextRoleName() != null ? current.getNextRoleName().trim() : "";
        if (nextRole.equalsIgnoreCase("RIO Help Desk") || nextRole.equalsIgnoreCase("Vendor")
                || nextRole.equalsIgnoreCase("Finance") || nextRole.equalsIgnoreCase("Control Manager")
                || nextRole.equalsIgnoreCase("SBU Head")) {
            return false;
        }
        Integer wfId = current.getWorkflowId();
        return wfId != null && (wfId == 2 || wfId == 4
                || (wfId == 1 && (action.equals("CANCEL_CALL") || action.equals("CANCEL")
                        || action.equals("CANCELLED") || action.equals("VERIFY_MATERIAL_AVAILABILITY"))));
    }

    private void validateErcIeCaseRioAccess(Integer actionBy, String callNo, InspectionCall knownCall) {
        if (callNo == null || callNo.isBlank()) {
            return;
        }
        InspectionCall ic = knownCall != null ? knownCall : inspectionCallRepository.findByIcNumber(callNo.trim()).orElse(null);
        if (ic == null || ic.getPoNo() == null || ic.getPoNo().isBlank()) {
            return;
        }
        PoHeader ph = poHeaderRepository.findFirstByPoNoOrL5PoNo(ic.getPoNo().trim()).orElse(null);
        String caseNo = ph != null ? ph.getCaseNo() : null;
        if ((caseNo == null || caseNo.trim().isEmpty()) && ph != null && ic.getPoSerialNo() != null) {
            List<PoItem> items = poItemRepository.findByPoHeader_Id(ph.getId());
            if (items != null) {
                caseNo = items.stream()
                        .filter(i -> i.getItemSrNo() != null && i.getItemSrNo().trim().equalsIgnoreCase(ic.getPoSerialNo().trim()))
                        .map(PoItem::getCaseNo)
                        .filter(c -> c != null && !c.trim().isEmpty())
                        .findFirst()
                        .orElse(items.stream().map(PoItem::getCaseNo).filter(c -> c != null && !c.trim().isEmpty()).findFirst().orElse(null));
            }
        }
        UserMaster actionUser = actionBy != null ? userMasterRepository.findByUserId(actionBy).orElse(null) : null;
        RioUtil.validateIeCaseRioAccess(
                RioUtil.getAuthenticatedUser(),
                actionUser,
                userRoleMasterRepository,
                ieProfileRepository,
                rioUserRepository,
                caseNo,
                callNo
        );
    }


    @Override
    @Transactional
    public WorkflowTransitionDto  performTransitionAction(TransitionActionReqDto req) {

       // String userId = CommonUtils.getUserIdFromAuthHeader(authorizationHeader);

        // Validate user
       validateUser(req.getActionBy());

       System.out.print(req);
        // Fetch current workflow transition
       WorkflowTransition current = workflowTransitionRepository
                .findById(req.getWorkflowTransitionId())
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Workflow transition not found"
                        )
                ));

        if (shouldValidateErcIeRio(current, req.getAction())) {
            String targetCallNo = (req.getRequestId() != null && !req.getRequestId().isBlank())
                    ? req.getRequestId().trim() : current.getRequestId();
            validateErcIeCaseRioAccess(req.getActionBy(), targetCallNo, null);
        }

        // GENERATE_IC action (Issuance of IC Tab: Update status so IC form can proceed)
        if (req.getAction() != null && req.getAction().equalsIgnoreCase("GENERATE_IC")) {
            current.setStatus("GENERATE_IC");
            current.setAction("GENERATE_IC");
            if (req.getActionBy() != null) {
                current.setModifiedBy(req.getActionBy());
            }
            if (req.getRemarks() != null && !req.getRemarks().isBlank()) {
                current.setRemarks(req.getRemarks());
            }
            workflowTransitionRepository.save(current);
            return mapWorkflowTransition(current);
        }

        // DSC_SIGN_IC action (E-Signed Certificate: Complete the call and move to Completed Calls)
        if (req.getAction() != null && req.getAction().equalsIgnoreCase("DSC_SIGN_IC")) {
            WorkflowTransition signed = new WorkflowTransition();
            signed.setWorkflowId(current.getWorkflowId());
            signed.setTransitionId(current.getTransitionId() != null ? current.getTransitionId() : 0);
            signed.setRequestId(current.getRequestId());
            signed.setStatus("DSC_SIGN_IC");
            signed.setAction("DSC_SIGN_IC");
            signed.setJobStatus("COMPLETED");
            signed.setRemarks(req.getRemarks() != null && !req.getRemarks().isBlank() ? req.getRemarks() : "IC Signed with DSC");
            signed.setCreatedDate(new Date());
            signed.setCreatedBy(current.getCreatedBy());
            signed.setModifiedBy(req.getActionBy());
            signed.setAssignedToUser(current.getAssignedToUser());
            signed.setProcessIeUserId(current.getProcessIeUserId());
            signed.setCurrentRole(current.getNextRole() != null ? current.getNextRole() : current.getCurrentRole());
            signed.setCurrentRoleName(current.getNextRoleName() != null ? current.getNextRoleName() : current.getCurrentRoleName());
            signed.setRio(current.getRio());
            signed.setSwiftCode(current.getSwiftCode());
            signed.setPrimarySwift(current.getPrimarySwift());
            signed.setWorkflowSequence((current.getWorkflowSequence() != null ? current.getWorkflowSequence() : 1) + 1);
            workflowTransitionRepository.save(signed);

            if (signed.getAssignedToUser() != null) {
                FinalIeMapping fm = new FinalIeMapping();
                fm.setWorkflowTransitionId(signed.getWorkflowTransitionId());
                fm.setIeUserId(signed.getAssignedToUser());
                finalIeMappingRepository.save(fm);
            }

            return mapWorkflowTransition(signed);
        }

        // Safe TransitionMaster lookup: only lookup if transitionId is valid (> 0)
        TransitionMaster transition = null;
        if (current.getTransitionId() != null && current.getTransitionId() > 0) {
            transition = transitionMasterRepository.findById(current.getTransitionId()).orElse(null);
        }

        // GLOBAL CANCELLATION HANDLER (Handles cancellation at any stage: Workflow 1, Workflow 2, or Workflow 4)
        if ((req.getAction() != null && req.getAction().equalsIgnoreCase("VERIFY_MATERIAL_AVAILABILITY")
                && "NO".equalsIgnoreCase(req.getMaterialAvailable()))
                || (req.getAction() != null && req.getAction().equalsIgnoreCase("CANCEL_CALL"))
                || (req.getAction() != null && req.getAction().equalsIgnoreCase("CANCEL"))
                || (req.getAction() != null && req.getAction().equalsIgnoreCase("CANCELLED"))) {
            return handleCallCancellation(current, req);
        }

        // DIVERSION WORKFLOW (ID = 4)
        if (current.getWorkflowId() != null && current.getWorkflowId() == 4) {
            // SEND_CALL_TO_IBS for Diverted calls: Mark call as CLOSED and update status
            if (req.getAction() != null && (req.getAction().equalsIgnoreCase("SEND_CALL_TO_IBS")
                    || req.getAction().equalsIgnoreCase("Send call to ibs")
                    || req.getAction().equalsIgnoreCase("SEND CALL TO IBS")
                    || req.getAction().equalsIgnoreCase("SENT_TO_IBS"))) {
                String reqId = (req.getRequestId() != null && !req.getRequestId().isBlank())
                        ? req.getRequestId().trim() : current.getRequestId();
                WorkflowTransition ibsTransition = new WorkflowTransition();
                ibsTransition.setWorkflowId(current.getWorkflowId());
                ibsTransition.setTransitionId(current.getTransitionId() != null ? current.getTransitionId() : 0);
                ibsTransition.setRequestId(reqId);
                ibsTransition.setStatus("SEND_CALL_TO_IBS");
                ibsTransition.setAction("SEND_CALL_TO_IBS");
                ibsTransition.setJobStatus("CLOSED");
                ibsTransition.setNextRole(null);
                ibsTransition.setNextRoleName(null);
                ibsTransition.setRemarks(req.getRemarks() != null && !req.getRemarks().isBlank()
                        ? req.getRemarks() : "Send call to IBS confirmed by IE");
                ibsTransition.setCreatedDate(new Date());
                ibsTransition.setCreatedBy(current.getCreatedBy());
                ibsTransition.setModifiedBy(req.getActionBy());
                ibsTransition.setAssignedToUser(current.getAssignedToUser());
                ibsTransition.setProcessIeUserId(current.getProcessIeUserId());
                ibsTransition.setCurrentRole(current.getNextRole() != null ? current.getNextRole() : current.getCurrentRole());
                ibsTransition.setCurrentRoleName(current.getNextRoleName() != null ? current.getNextRoleName() : current.getCurrentRoleName());
                ibsTransition.setRio(current.getRio());
                ibsTransition.setSwiftCode(current.getSwiftCode());
                ibsTransition.setPrimarySwift(current.getPrimarySwift());
                ibsTransition.setWorkflowSequence((current.getWorkflowSequence() != null ? current.getWorkflowSequence() : 1) + 1);
                workflowTransitionRepository.save(ibsTransition);

                // Sync with InspectionCall entity status
                try {
                    Optional<InspectionCall> icOpt = inspectionCallRepository.findByIcNumber(reqId);
                    if (icOpt.isPresent()) {
                        InspectionCall icCall = icOpt.get();
                        icCall.setStatus("SEND_CALL_TO_IBS");
                        inspectionCallRepository.save(icCall);
                    }
                } catch (Exception ex) {
                    log.error("Failed to update InspectionCall status to SEND_CALL_TO_IBS: ", ex);
                }

                // Sync with IBS registration if ibsCallRegistrationRepository exists
                try {
                    if (ibsCallRegistrationRepository != null) {
                        var ibsList = ibsCallRegistrationRepository.findByCallNumber(reqId);
                        if (ibsList != null && !ibsList.isEmpty()) {
                            var ibsEntry = ibsList.get(0);
                            ibsEntry.setStatus("SUCCESS");
                            ibsEntry.setReason(req.getRemarks() != null ? req.getRemarks() : "Call sent to IBS by IE");
                            ibsEntry.setAcknowledgedAt(java.time.LocalDateTime.now());
                            ibsCallRegistrationRepository.save(ibsEntry);
                        }
                    }
                } catch (Exception ex) {
                    log.warn("Could not update IBS registration for call {}: {}", reqId, ex.getMessage());
                }

                return mapWorkflowTransition(ibsTransition);
            }

            return mapWorkflowTransition(current);
        }

        // IE WORKFLOW (ID = 2)
        if (current.getWorkflowId() == 2) {



         //   TransitionMaster nextTransition = transitionMasterRepository.findByTransitionName(req.getAction());
          //  System.out.print(nextTransition);
            WorkflowTransition last =null;
          if(req.getAction().equalsIgnoreCase("INITIATE_INSPECTION")){
          last = workflowTransitionRepository
                              .findTopByRequestIdAndStatusOrderByWorkflowTransitionIdDesc(req.getRequestId(), "IE_SCHEDULED");
          }else{
            last = workflowTransitionRepository
                      .findTopByRequestIdOrderByWorkflowTransitionIdDesc(current.getRequestId());

          }
            // Check if this action is defined in the transition master for this workflow
            boolean isTransitionDefined = transitionMasterRepository.findByWorkflowId(current.getWorkflowId())
                    .stream()
                    .anyMatch(t -> t.getCurrentAction() != null && t.getCurrentAction().equalsIgnoreCase(req.getAction()));

            //  Stop if inspection already completed, but allow defined transitions (like IC generation/signing) to proceed
            if (last != null && !isTransitionDefined &&
                    ("INSPECTION_COMPLETE_CONFIRM".equalsIgnoreCase(last.getStatus())
                            || "INSPECTION_COMPLETE_CONFIRM".equalsIgnoreCase(last.getAction()))) {
                ProcessIeQty qty = new ProcessIeQty();
                qty.setRequestId(req.getRequestId());
                qty.setSwiftCode(req.getShiftCode() != null ? req.getShiftCode() : "A");
                qty.setIeUserId(req.getActionBy());
                qty.setInspectedQty(req.getInspectedQty());
                qty.setOfferedQty(req.getOfferedQty());
                qty.setManufactureQty(req.getManufacturedQty());
                qty.setHeatNo(req.getHeatNo());
                qty.setRejectedQty(req.getRejectedQty());

                //qty.setOfferedQty(req.getOfferedQty());
                qty.setLotNumber(req.getLotNo());
                qty.setCompleted(false);

                System.out.println("Inspection already completed. No new transition.");

                return mapWorkflowTransition(last); // Exit early
            }


//            String inspectionType ="PROCESS";
            Optional<InspectionCall> insp = inspectionCallRepository.findByIcNumber(req.getRequestId());

            InspectionCall call =null;
          if(insp.isPresent()){
              call=insp.get();
          }

         //   String inspectionType ="Raw Material";
            if(call.getTypeOfCall().equalsIgnoreCase("PROCESS")){
              //  validateProcessIeAction(last.getProcessIeUserId(),req.getActionBy());
              /*  validateProcessIeAction(
                        last.getProcessIeUserId().longValue(),
                        req.getActionBy().longValue(), call.getPlaceOfInspection()
                );*/
                validateProcessIeAction(
                        req.getActionBy().longValue(), call.getPlaceOfInspection()
                );

            }else if (call.getTypeOfCall().equalsIgnoreCase("FINAL")) {

                validateFinalIeAction(
                        last.getWorkflowTransitionId(),
                        req.getActionBy(),
                        last.getAssignedToUser()
                );
            }else if (last.getAssignedToUser() == null ||
                    !last.getAssignedToUser().equals(req.getActionBy())) {

                throw new InvalidInputException(
                        new ErrorDetails(
                                AppConstant.ACCESS_DENIED,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "You are not authorized to act on this inspection call."
                        )
                );
            }
            if (req.getAction().equalsIgnoreCase("CANCEL_CALL")) {
                return cancelCallByIE(current, req);
            }


            if (req.getAction().startsWith("IE_REQUEST_RESCHEDULE")
                    || req.getAction().startsWith("CM_APPROVE_RESCHEDULE")
                    || req.getAction().startsWith("CM_REJECT_RESCHEDULE")
                    || req.getAction().startsWith("CM_FORWARD_TO_SBU_HEAD")
                    || req.getAction().startsWith("SBU_HEAD_APPROVE_RESCHEDULE")
                    || req.getAction().startsWith("SBU_HEAD_REJECT_RESCHEDULE")) {

                TransitionMaster nextTransition = resolveConditionalTransition(current, req);

                WorkflowTransition next = createNextTransition(
                        current,
                        nextTransition,
                        req.getAction(),
                        req.getRemarks(),
                        req
                );

                // IE ASSIGNMENT LOGIC
                InspectionCall ic = inspectionCallRepository
                        .findByIcNumber(req.getRequestId())
                        .orElseThrow(() -> new BusinessException(
                                new ErrorDetails(
                                        AppConstant.ERROR_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "Inspection Call not found"
                                )
                        ));

                String inspectionType = ic.getTypeOfCall();

                if ("FINAL".equalsIgnoreCase(inspectionType)) {
                    workflowTransitionRepository.save(next);
                    if (next.getAssignedToUser() != null) {
                        FinalIeMapping fm = new FinalIeMapping();
                        fm.setWorkflowTransitionId(next.getWorkflowTransitionId());
                        fm.setIeUserId(next.getAssignedToUser());
                        finalIeMappingRepository.save(fm);
                    }
                }

                assignRescheduleUser(next, current, req);

                workflowTransitionRepository.save(next);
                return mapWorkflowTransition(next);
            }

            if(req.getAction().equalsIgnoreCase("CONFIRM_CANCEL_AFTER_PAYMENT")){
                return confirmCancelAfterPayment(current,req);
            }

            if ("ENTRY_INSPECTION_RESULTS".equalsIgnoreCase(req.getAction())) {

                InspectionCall ic =
                        inspectionCallRepository
                                .findByIcNumber(req.getRequestId())
                                .orElseThrow(() -> new BusinessException(
                                        new ErrorDetails(
                                                AppConstant.ERROR_CODE_RESOURCE,
                                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                                AppConstant.ERROR_TYPE_VALIDATION,
                                                "Invalid IC code"
                                        )
                                ));

                if(ic.getTypeOfCall().equalsIgnoreCase("Process")) {
                    String swift = req.getShiftCode(); // Use shiftCode from request first

                    if (swift == null || swift.isBlank()) {
                        swift = current.getSwiftCode(); // Fallback to current transition swift
                    }

                    if (swift == null || swift.isBlank()) {
                       swift="G";
                    }

                    // Total allowed qty (from process_inspection_details)
                    int totalOfferedQty =
                            processInspectionDetailsRepository
                                    .findOfferedQtyByIcId(ic.getId());

                    if (totalOfferedQty <= 0) {
                        throw new BusinessException(
                                new ErrorDetails(
                                        AppConstant.INVALID_WORKFLOW_TRANSITION,
                                        AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "Offered quantity not available. Cannot enter inspection results."
                                )
                        );
                    }

                    // Already inspected qty (history sum)
//                int alreadyInspectedQty =
//                        processIeQtyRepository
//                                .sumInspectedQtyByRequestId(req.getRequestId());

                    //  Lot number from request
                    String lotNo = req.getLotNo();

                    int lotOfferedQty = req.getOfferedQty();
                    if (lotOfferedQty <= 0 && processLineFinalResultRepository != null) {
                        Integer maxOffered = processLineFinalResultRepository
                                .findOfferedQtyByCallNoAndLotNumber(req.getRequestId(), lotNo);
                        if (maxOffered != null && maxOffered > 0) {
                            lotOfferedQty = maxOffered;
                        }
                    }
                    if (lotOfferedQty <= 0) {
                        lotOfferedQty = processInspectionDetailsRepository.findOfferedQtyByIcId(ic.getId());
                    }

                    int newQty = req.getInspectedQty();

                    // Cumulative accepted quantity strictly calculated from process_line_final_result:
                    // (shearing_manufactured - total_rejected).
                    // Since pause inspection runs before workflow transition, process_line_final_result already includes this shift.
                    Integer cumulativeAccepted = (processLineFinalResultRepository != null)
                            ? processLineFinalResultRepository.sumAcceptedQtyByCallNoAndLotNumber(req.getRequestId(), lotNo)
                            : null;
                    int totalAccepted = (cumulativeAccepted != null) ? cumulativeAccepted : 0;
                    if (totalAccepted == 0 && newQty > 0) {
                        totalAccepted = newQty;
                    }

                    // LOT-WISE VALIDATION against process_line_final_result
                    if (lotOfferedQty > 0 && totalAccepted > lotOfferedQty) {
                        throw new BusinessException(
                                new ErrorDetails(
                                        AppConstant.INVALID_WORKFLOW_TRANSITION,
                                        AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "Entered quantity exceeds offered quantity for Lot "
                                                + lotNo +
                                                ". Remaining qty: "
                                                + (lotOfferedQty - totalAccepted)
                                )
                        );
                    }


                    ProcessIeQty qty = new ProcessIeQty();
                    qty.setRequestId(req.getRequestId());
                    qty.setSwiftCode(swift);
                    qty.setIeUserId(req.getActionBy());
                    qty.setInspectedQty(newQty);
                    qty.setOfferedQty(lotOfferedQty);
                    qty.setManufactureQty(req.getManufacturedQty());
                    qty.setHeatNo(req.getHeatNo());
                    qty.setRejectedQty(req.getRejectedQty());
                    qty.setDateOfInspection(req.getDateOfInspection());

                    //qty.setOfferedQty(req.getOfferedQty());
                    qty.setLotNumber(req.getLotNo());
                    qty.setCompleted(false);

                    processIeQtyRepository.save(qty);


                    if ("PROCESS".equalsIgnoreCase(ic.getTypeOfCall())) {

//                        int totalOfferedQty =
//                                processInspectionDetailsRepository
//                                        .findOfferedQtyByIcId(ic.getId());

                        int inspectedQty =
                                processIeQtyRepository
                                        .sumInspectedQtyByRequestId(req.getRequestId());

                       // if (inspectedQty < totalOfferedQty) {

                            WorkflowTransition pause = createNextTransition(
                                    current,
                                    resolveConditionalTransition(current, req),
                                    "PAUSE_INSPECTION_RESUME_NEXT_DAY",
                                    "Partial inspection done. Remaining qty pending.",
                                    req
                            );

                            pause.setStatus("PAUSE_INSPECTION_RESUME_NEXT_DAY");
                            pause.setAction("PAUSE_INSPECTION_RESUME_NEXT_DAY");
                            pause.setJobStatus("PAUSED");
                            pause.setAssignedToUser(current.getProcessIeUserId());

                            workflowTransitionRepository.save(pause);
                            if (callIeStatusSnapshotService != null) {
                                callIeStatusSnapshotService.captureFromErcTransition(pause);
                            }
                            return mapWorkflowTransition(pause);
                       // }
                    }

                }
            }



            if(req.getActionBy().equals("INITIATE_INSPECTION")){
                // AUTO EXPIRE ANY PENDING QTY EDIT REQUEST
                WorkflowTransition pendingQty = workflowTransitionRepository
                        .findTopByRequestIdAndStatus(current.getRequestId(), "QTY_EDIT_REQUESTED");

                if (pendingQty != null) {
                    System.out.println("Qty edit request expired automatically because inspection started.");
                    // Optional: update status in DB
                    pendingQty.setStatus("QTY_EDIT_EXPIRED");
                    workflowTransitionRepository.save(pendingQty);
                }
            }
            // If action is NOT VERIFY_PO_DETAILS then check whether last action was VERIFY_PO_DETAILS
            if (req.getAction().equalsIgnoreCase("ENTER_SHIFT_DETAILS_AND_START_INSPECTION")) {

                if (last == null ||
                        (
                                !last.getAction().equalsIgnoreCase("VERIFY_PO_DETAILS") &&
                                        !last.getAction().equalsIgnoreCase("PAUSE_INSPECTION_RESUME_NEXT_DAY")
                        )
                ) {

                    throw new BusinessException(
                            new ErrorDetails(
                                    AppConstant.INVALID_WORKFLOW_TRANSITION,
                                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "Please verify PO details before proceeding."
                            )
                    );
                }


                // Auto-Set PoStatus OK
               req.setPoStatus("OK");
            }

            TransitionMaster nextTransition = resolveConditionalTransition(current, req);
            if (nextTransition == null) {
                throw new BusinessException(new ErrorDetails(
                        AppConstant.ERROR_CODE_RESOURCE,
                        AppConstant.ERROR_TYPE_CODE_RESOURCE,
                        AppConstant.ERROR_TYPE_VALIDATION,
                        "No transition could be resolved for action: " + req.getAction()
                ));
            }
            WorkflowTransition next = createNextTransition(
                    current,
                    nextTransition,
                    req.getAction() == null ? "DONE" : req.getAction(),
                    req.getRemarks(),
                    req
            );



            // IE ASSIGNMENT LOGIC
            InspectionCall im = inspectionCallRepository
                    .findByIcNumber(req.getRequestId())
                    .orElseThrow(() -> new BusinessException(
                            new ErrorDetails(
                                    AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "Inspection Call not found"
                            )
                    ));



            if (im != null && "PROCESS".equalsIgnoreCase(im.getTypeOfCall())) {

                // First swift
                if (current.getSwiftCode() == null) {

                    next.setSwiftCode("A");
                    next.setPrimarySwift(true);

                } else {

                    next.setSwiftCode(current.getSwiftCode());
                    next.setPrimarySwift(false);
                }
            }
            String inspectionType = im.getTypeOfCall();

            if ("FINAL".equalsIgnoreCase(inspectionType)) {
                workflowTransitionRepository.save(next);
                if (next.getAssignedToUser() != null) {
                    FinalIeMapping fm = new FinalIeMapping();
                    fm.setWorkflowTransitionId(next.getWorkflowTransitionId());
                    fm.setIeUserId(next.getAssignedToUser());
                    finalIeMappingRepository.save(fm);
                }
            }

            if (req.getAction().equalsIgnoreCase("SEND_CALL_TO_IBS")
                    || req.getAction().equalsIgnoreCase("Send call to ibs")) {

                next.setStatus("SEND_CALL_TO_IBS");
                next.setAction("SEND_CALL_TO_IBS");
                next.setJobStatus("CLOSED");
                next.setNextRole(null);
                next.setNextRoleName(null);
                if (req.getRemarks() != null && !req.getRemarks().isEmpty()) {
                    next.setRemarks(req.getRemarks());
                } else {
                    next.setRemarks("Call sent to IBS");
                }

                try {
                    Optional<InspectionCall> icOpt = inspectionCallRepository.findByIcNumber(req.getRequestId());
                    if (icOpt.isPresent()) {
                        InspectionCall icCall = icOpt.get();
                        icCall.setStatus("SEND_CALL_TO_IBS");
                        inspectionCallRepository.save(icCall);
                    }
                } catch (Exception ex) {
                    log.error("Failed to update InspectionCall status to SEND_CALL_TO_IBS: ", ex);
                }
            }

            if (req.getAction().equalsIgnoreCase("VERIFY_MATERIAL_AVAILABILITY")
                    && "NO".equalsIgnoreCase(req.getMaterialAvailable())) {


                next.setStatus("CANCELLED");
                next.setJobStatus("CANCELLED");
                if (req.getRemarks() != null && !req.getRemarks().isEmpty()) {
                    next.setRemarks(req.getRemarks());
                } else {
                    next.setRemarks("Cancelled - Material Not Available");
                }

                if (im != null) {
                    try {
                        restoreCallQuantitiesAndInventory(im, req.getRequestId());
                    } catch (Exception ex) {
                        log.error("Failed to restore call quantities and inventory for cancelled call {}: ", req.getRequestId(), ex);
                    }
                }

                // SRS Call Cancellation Processing
                try {
                    String dynamicVendorCode = cancellationVendorId(im, req.getVendorCode());

                    String creatorId = req.getActionBy() != null ? String.valueOf(req.getActionBy()) :
                                      (req.getUpdatedBy() != null ? req.getUpdatedBy() : null);

                    CallCancellationDetail cancellationDetail = new CallCancellationDetail();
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
                    cancellationDetail.setFinalCancellationCharges(req.getFinalCancellationCharges() != null ? req.getFinalCancellationCharges() : BigDecimal.ZERO);
                    cancellationDetail.setDocumentName(req.getDocumentName());
                    cancellationDetail.setActionBy(req.getActionBy() != null ? req.getActionBy().longValue() : 0L);
                    cancellationDetail.setCreatedBy(creatorId);
                    cancellationDetail.setUpdatedBy(creatorId);

                    callCancellationDetailRepository.save(cancellationDetail);

                    // If CHARGEABLE and final cancellation charges > 0, record vendor financial liability
                    if ("CHARGEABLE".equalsIgnoreCase(req.getCancellationBasis()) && 
                        req.getFinalCancellationCharges() != null && 
                        req.getFinalCancellationCharges().compareTo(BigDecimal.ZERO) > 0) {

                        VendorFinancialLiability liability = new VendorFinancialLiability();
                        liability.setCallNumber(req.getRequestId());
                        liability.setVendorCode(dynamicVendorCode);
                        liability.setLiabilityType("CANCELLATION_CHARGES");
                        liability.setAmount(req.getFinalCancellationCharges());
                        liability.setPaymentStatus("PENDING");
                        liability.setCreatedBy(creatorId);
                        liability.setUpdatedBy(creatorId);

                        vendorFinancialLiabilityRepository.save(liability);
                    }
                } catch (Exception ex) {
                    log.error("Failed to persist CallCancellationDetail / VendorFinancialLiability: ", ex);
                }
            }
            if (req.getAction().equalsIgnoreCase("ENTRY_INSPECTION_RESULTS")
                    && "NOT OK".equalsIgnoreCase(req.getMaterialAvailable())) {

                if(req.getMaterialName().equalsIgnoreCase("Raw material") || req.getMaterialName().equalsIgnoreCase("Final")){
                    String paymentType = "PAYABLE";
                    boolean paymentDone = true;

                    if (paymentType.equalsIgnoreCase("PAYABLE") && paymentDone) {
                        next.setStatus(AppConstant.REJECT_TYPE);
                        next.setRemarks("Rejected - Material Not Available");
                    }
                    else if (!paymentDone) {
                        next.setStatus("BLOCKED");
                        next.setRemarks("Blocked - Payment Pending + No Material");
                    }
                    else {
                        next.setStatus(AppConstant.REJECT_TYPE);
                        next.setRemarks("Rejected - Payment Done + No Material");
                    }
                }

            }




            // If next role is CM Assign CM user
            //CHANGE HERE
            if (req.getAction().equalsIgnoreCase("REQUEST_CORRECTION_TO_CM") && roleNameById(nextTransition.getNextRoleId()).equalsIgnoreCase("Control Manager")) {

                Integer ieUserId = current.getAssignedToUser() != null
                        ? current.getAssignedToUser()
                        : req.getActionBy();

             //   Integer cmUserId = getCmUserFromIeUser(ieUserId);
                Optional<UserMaster> um = userMasterRepository.findByUserId(ieUserId);

                Integer cmUserId =null;
                if(um.isPresent()){
                    UserMaster u = um.get();
                    cmUserId =  getCmUserFromIeEmployeeCode(u.getEmployeeCode());
                }

//                if (cmUserId == null) {
//                    throw new BusinessException(
//                            new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
//                                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
//                                    AppConstant.ERROR_TYPE_VALIDATION,
//                                    "No CM user found for IE cluster")
//                    );
//                }


                next.setAssignedToUser(cmUserId);
            }
            if (roleNameById(nextTransition.getCurrentRoleId()).equalsIgnoreCase("Control Manager")) {
                next.setAssignedToUser(current.getCreatedBy());
            }



            workflowTransitionRepository.save(next);
            if (callIeStatusSnapshotService != null) {
                callIeStatusSnapshotService.captureFromErcTransition(next);
            }

           // workflowTransitionRepository.save(next);

            /*SAVE WHEN INSPECTION IS COMPLETED */
            if ("INSPECTION_COMPLETE_CONFIRM".equalsIgnoreCase(next.getStatus())) {

                InspectionCall ic = inspectionCallRepository
                        .findByIcNumber(next.getRequestId())
                        .orElseThrow(() -> new BusinessException(
                                new ErrorDetails(
                                        AppConstant.ERROR_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "Inspection Call not found"
                                )
                        ));

                if (ic != null && "PROCESS".equalsIgnoreCase(ic.getTypeOfCall())) {

                    ProcessIeQty qty = new ProcessIeQty();
                    qty.setRequestId(req.getRequestId());
                    qty.setSwiftCode(req.getShiftCode() != null ? req.getShiftCode() : "A");
                    qty.setIeUserId(req.getActionBy());
                    qty.setInspectedQty(req.getInspectedQty());
                    qty.setOfferedQty(req.getOfferedQty());
                    qty.setManufactureQty(req.getManufacturedQty());
                    qty.setHeatNo(req.getHeatNo());
                    qty.setRejectedQty(req.getRejectedQty());

                    //qty.setOfferedQty(req.getOfferedQty());
                    qty.setLotNumber(req.getLotNo());
                    qty.setCompleted(false);

                    processIeQtyRepository.save(qty);

                  /*  Long icId = ic.getId();

//                    Optional<ProcessInspectionDetails> list = processInspectionDetailsRepository.findByIcIdCals(icId);

                    int totalOfferedQty =
                            processInspectionDetailsRepository.findOfferedQtyByIcId(ic.getId());

//                    int totalOfferedQty = list.stream()
//                            .mapToInt(ProcessInspectionDetails::getOfferedQty)
//                            .sum();

                    int inspectedQty =
                            processIeQtyRepository
                                    .sumInspectedQtyByRequestId(next.getRequestId());

                    if (inspectedQty < totalOfferedQty) {

                        next.setStatus("PAUSE_INSPECTION_RESUME_NEXT_DAY");
                        next.setRemarks("Partial inspection done. Remaining qty pending.");

                        next.setAction("PAUSE_INSPECTION_RESUME_NEXT_DAY");
                        next.setJobStatus("PAUSED");
                        workflowTransitionRepository.save(next);
                       /* WorkflowTransition nextSwift =
                                createNextTransition(
                                        next,
                                        nextTransition,
                                        "ENTER_SHIFT_DETAILS",
                                        "Continue inspection in next shift",
                                        req
                                );

                        nextSwift.setSwiftCode(null);
                        nextSwift.setPrimarySwift(false);
                        nextSwift.setAssignedToUser(current.getProcessIeUserId());

                        workflowTransitionRepository.save(nextSwift);*/
                       // return mapWorkflowTransition(next);
                  //  }
                   // if (inspectedQty == totalOfferedQty) {

                        next.setStatus("INSPECTION_COMPLETE_CONFIRM");
                        next.setAction("INSPECTION_COMPLETE_CONFIRM");
                        next.setRemarks("Process inspection completed.");

                        workflowTransitionRepository.save(next);
                     //   return mapWorkflowTransition(next);
                    //}
                }

                UserMaster user = userMasterRepository
                        .findByUserId(next.getModifiedBy())
                        .orElseThrow(() -> new BusinessException(
                                new ErrorDetails(
                                        AppConstant.ERROR_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "User not found"
                                )
                        ));

                PincodePoIMapping poi =
                        pincodePoIMappingRepository.findByPoiCode(ic.getPlaceOfInspection())
                                .orElseThrow(() -> new BusinessException(
                                        new ErrorDetails(
                                                AppConstant.ERROR_CODE_RESOURCE,
                                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                                AppConstant.ERROR_TYPE_VALIDATION,
                                                "Invalid POI code"
                                        )
                                ));
                String stage = null;
                if(ic.getTypeOfCall().equalsIgnoreCase("Raw Material")){
                    stage ="R";
                }else if(ic.getTypeOfCall().equalsIgnoreCase("Process")){
                    stage="P";
                }else{
                    stage="F";
                }
                String product ="ERC";
                String pinCode = poi.getPinCode();

                IEFieldsMapping mapping =
                        ieFieldsMappingRepository
                                .findByPinCodeProductAndStageMatch(pinCode, product, stage)
                                .orElseThrow(() -> new BusinessException(
                                        new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                                AppConstant.ERROR_TYPE_VALIDATION,
                                                "Please contact Admin. No IE has been mapped.")));

                String  rio =mapping.getRio();
                InspectionCompleteDetails details = new InspectionCompleteDetails();

                //  Call No
                details.setCallNo(ic.getIcNumber());

                //  PO No
                details.setPoNo(ic.getPoNo());

                details.setCertificateNo(generateCertificateNo(rio, ic.getIcNumber(),user.getShortName()));

                details.setCreatedOn(LocalDateTime.now());

               inspectionCompleteDetailsRepository.save(details);
            }



            return mapWorkflowTransition(next);

        }






        if (current.getAssignedToUser() != null &&
                current.getNextRoleName().equalsIgnoreCase("RIO Help Desk")) {

            if (!current.getAssignedToUser().equals(req.getActionBy())) {

                throw new InvalidInputException(
                        new ErrorDetails(
                                AppConstant.ACCESS_DENIED,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "You are not authorized to act on this inspection call."
                        )
                );
            }
        }



        String action = req.getAction().toUpperCase();

        switch (action) {

            case "VERIFY":
            case "VERIFY_PO_DETAILS":
                return verifyCall(current, req);

            case "RETURN_TO_VENDOR":
                return returnToVendor(current, req);

            case "FIX_ROUTING":
                return fixRouting(current, req);
            case "CREATE_CALL":
                return vendorResubmit(current, req);

            case "CM_RETURN_TO_IE":
                return cmReturnToIe(current, req);
            case "PAYMENT_VERIFICATION":
                return handleFinancePaymentVerification(current, req);

            case "PARKED_PAYMENT_NOT_RECEIVED":
                return handlePaymentNotReceived(current, req);
            case "CALL_REGISTERED":
                return handlePaymentReceived(current, req);
            case "PAYMENT_CONFIRMED_CANCEL":   // when po verification stage try cancle but blocked due payment then use this trastion to cancle
                return confirmCancelAfterPayment(current, req);
            case "REQUEST_QTY_EDIT":
                return requestQtyEdit(current, req);   //if vendor want to request for qty chnage of IC

            case "CM_QTY_DECISION":
                return cmQtyDecision(current, req);  // cm decision after vendor request for qty change of IC




            default:
                throw new InvalidInputException(new ErrorDetails(AppConstant.INVALID_WORKFLOW_TRANSITION, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_VALIDATION, "Invalid action:" +action));

        }
    }

    private String generateCertificateNo(String rioName,
                                         String callNo,
                                         String userShortName) {


        String rioFirstLetter = (rioName != null && !rioName.isEmpty())
                ? rioName.substring(0, 1).toUpperCase()
                : "X";

        return rioFirstLetter
                + "/" + callNo
                + "/" + userShortName.toUpperCase();
    }


    private WorkflowTransitionDto confirmCancelAfterPayment(WorkflowTransition current, TransitionActionReqDto req) {

        TransitionMaster t =
                transitionMasterRepository.findByTransitionName("CONFIRM_CANCEL_AFTER_PAYMENT");

        WorkflowTransition next = createNextTransition(
                current,
                t,
                "CANCELLED",
                "Payment received - Call fully cancelled",
                req
        );

        next.setJobStatus("CANCELLED");

        workflowTransitionRepository.save(next);
        return mapWorkflowTransition(next);
    }

    private WorkflowTransitionDto handleCallCancellation(WorkflowTransition current, TransitionActionReqDto req) {
        WorkflowTransition last = workflowTransitionRepository
                .findTopByRequestIdOrderByWorkflowTransitionIdDesc(req.getRequestId() != null ? req.getRequestId() : current.getRequestId());

        WorkflowTransition next = new WorkflowTransition();
        next.setWorkflowId(current.getWorkflowId());
        next.setTransitionId(current.getTransitionId());
        next.setRequestId(req.getRequestId() != null && !req.getRequestId().trim().isEmpty() ? req.getRequestId().trim() : current.getRequestId());
        next.setCurrentRole(current.getNextRole() != null ? current.getNextRole() : current.getCurrentRole());
        next.setCurrentRoleName(current.getNextRoleName() != null ? current.getNextRoleName() : current.getCurrentRoleName());
        next.setNextRole(null);
        next.setNextRoleName(null);
        next.setStatus("CANCELLED");
        next.setJobStatus("CANCELLED");
        next.setAction(req.getAction() != null ? req.getAction() : "VERIFY_MATERIAL_AVAILABILITY");

        String cancelRemarks = req.getRemarks() != null && !req.getRemarks().isEmpty()
                ? req.getRemarks()
                : (req.getCancellationDescription() != null ? req.getCancellationDescription() : "Cancelled - Material Not Available");
        next.setRemarks(cancelRemarks);

        next.setCreatedDate(new Date());
        next.setCreatedBy(current.getCreatedBy());
        next.setModifiedBy(req.getActionBy());

        String currentRio = current.getRio();
        if (currentRio == null || currentRio.isBlank()) {
            currentRio = last != null ? last.getRio() : null;
        }
        if (currentRio == null || currentRio.isBlank()) {
            currentRio = workflowTransitionRepository.findRioByCallNoAndStatusCreated(req.getRequestId());
        }
        next.setRio(currentRio);

        if (last != null && last.getWorkflowSequence() != null) {
            next.setWorkflowSequence(last.getWorkflowSequence() + 1);
        } else if (current.getWorkflowSequence() != null) {
            next.setWorkflowSequence(current.getWorkflowSequence() + 1);
        } else {
            next.setWorkflowSequence(1);
        }

        // 1. Update InspectionCall table status to CANCELLED
        String cleanCallNo = req.getRequestId() != null && !req.getRequestId().trim().isEmpty() ? req.getRequestId().trim() : current.getRequestId();
        Optional<InspectionCall> icOpt = inspectionCallRepository.findByIcNumber(cleanCallNo);
        if (icOpt.isPresent()) {
            InspectionCall ic = icOpt.get();
            ic.setStatus("CANCELLED");
            inspectionCallRepository.save(ic);

            // Re-initiate quantities used for that call to 0 and restore inventory (same as withdrawn)
            try {
                restoreCallQuantitiesAndInventory(ic, cleanCallNo);
            } catch (Exception ex) {
                log.error("Failed to restore call quantities and inventory for cancelled call {}: ", cleanCallNo, ex);
            }
        }

        // 2. Persist SRS CallCancellationDetail & VendorFinancialLiability
        try {
            String dynamicVendorCode = cancellationVendorId(icOpt.orElse(null), req.getVendorCode());

            String creatorId = req.getActionBy() != null ? String.valueOf(req.getActionBy()) :
                              (req.getUpdatedBy() != null ? req.getUpdatedBy() : null);

            CallCancellationDetail cancellationDetail = new CallCancellationDetail();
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
            cancellationDetail.setFinalCancellationCharges(req.getFinalCancellationCharges() != null ? req.getFinalCancellationCharges() : BigDecimal.ZERO);
            cancellationDetail.setDocumentName(req.getDocumentName());
            cancellationDetail.setActionBy(req.getActionBy() != null ? req.getActionBy().longValue() : 0L);
            cancellationDetail.setCreatedBy(creatorId);
            cancellationDetail.setUpdatedBy(creatorId);

            callCancellationDetailRepository.save(cancellationDetail);

            // If CHARGEABLE and final cancellation charges > 0, record vendor financial liability
            if ("CHARGEABLE".equalsIgnoreCase(req.getCancellationBasis()) && 
                req.getFinalCancellationCharges() != null && 
                req.getFinalCancellationCharges().compareTo(BigDecimal.ZERO) > 0) {

                VendorFinancialLiability liability = new VendorFinancialLiability();
                liability.setCallNumber(req.getRequestId());
                liability.setVendorCode(dynamicVendorCode);
                liability.setLiabilityType("CANCELLATION_CHARGES");
                liability.setAmount(req.getFinalCancellationCharges());
                liability.setPaymentStatus("PENDING");
                liability.setCreatedBy(creatorId);
                liability.setUpdatedBy(creatorId);

                vendorFinancialLiabilityRepository.save(liability);
            }
        } catch (Exception ex) {
            log.error("Failed to persist CallCancellationDetail / VendorFinancialLiability: ", ex);
        }

        workflowTransitionRepository.save(next);
        return mapWorkflowTransition(next);
    }

    private WorkflowTransitionDto cancelCallByIE(WorkflowTransition current, TransitionActionReqDto req) {
    System.out.print(current);
        if (!roleNameById(Integer.valueOf(current.getNextRole()))
                .equalsIgnoreCase("IE") && !roleNameById(Integer.valueOf(current.getNextRole()))
                .equalsIgnoreCase("Process IE")) {
            throw new InvalidInputException(
                    new ErrorDetails(AppConstant.ACCESS_DENIED,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Only IE can cancel the call")
            );
        }

       /* String paymentType = req.getPaymentType();
        boolean paymentCompleted =
                req.getPaymentCompleted() != null &&
                        req.getPaymentCompleted().equalsIgnoreCase("true");
*/
        String paymentType = "PAYABLE";
        Boolean paymentCompleted = false;

        String status;
        String jobStatus;

        if ("NON_PAYABLE".equalsIgnoreCase(paymentType)) {
            status = "CANCELLED";
            jobStatus = "CANCELLED";
        }
        else if ("PAYABLE".equalsIgnoreCase(paymentType) && !paymentCompleted) {
            status = "BLOCKED";
            jobStatus = "BLOCKED";
        }
        else { // PAYABLE + Completed
            status = "CANCELLED";
            jobStatus = "CANCELLED";
        }


        TransitionMaster transition =
                transitionMasterRepository.findByTransitionNameAndWorkflowId(
                        "CANCEL_CALL",
                        current.getWorkflowId()
                );

        WorkflowTransition next = createNextTransition(
                current,
                transition,
                status,
                req.getRemarks() == null ? "Call cancelled by IE" : req.getRemarks(),
                req
        );

        next.setJobStatus(jobStatus);

        workflowTransitionRepository.save(next);
        return mapWorkflowTransition(next);
    }

private WorkflowTransitionDto verifyCall(WorkflowTransition current, TransitionActionReqDto req) {

    TransitionMaster verifyTransition =
            transitionMasterRepository.findByTransitionName("VERIFY_CALL");

    WorkflowTransition verified = createNextTransition(
            current, verifyTransition, "VERIFIED", "Inspection Call Verified", req
    );
    workflowTransitionRepository.save(verified);


    Optional<InspectionCall> i = inspectionCallRepository.findByIcNumber(req.getRequestId());
    InspectionCall insp = null;
    if(i.isPresent()){
        insp = i.get();
    }


    String inspectionType =insp.getTypeOfCall();
   // String  inspectionType ="PROCESS";
   // String inspectionType ="PROCESS";
    // Get actual inspection type
  //  String inspectionType = req.getInspectionType(); // RAW_MATERIAL / FINAL / PROCESS

    // RAW MATERIAL → Send to Finance
  /*  if ("Raw Material".equalsIgnoreCase(inspectionType)) {

        TransitionMaster paymentVerifyTransition =
                transitionMasterRepository.findByTransitionName("PAYMENT_VERIFICATION");

        WorkflowTransition financeStep = createNextTransition(
                verified,
                paymentVerifyTransition,
                "PAYMENT_VERIFICATION",
                "Awaiting Finance Verification",
                req
        );

      //  financeStep.setAssignedToUser(getFinanceUserForRio(current.getCreatedBy()));
        financeStep.setAssignedToUser(1);
        workflowTransitionRepository.save(financeStep);

        return mapWorkflowTransition(financeStep);
    }*/

    // FINAL / PROCESS → direct CALL_REGISTERED
    TransitionMaster callRegTransition =
            transitionMasterRepository.findByTransitionName("CALL_REGISTERED");

    WorkflowTransition callReg = createNextTransition(
            verified,
            callRegTransition,
            "CALL_REGISTERED",
            "Call Registered",
            req
    );

    if ("PROCESS".equalsIgnoreCase(inspectionType)) {

        // Call value rule: process call is open to every mapped Process IE
        List<Long> processIeIds = poiProcessIeMappingRepository.findUserIdsByPoiCode(insp.getPlaceOfInspection());
        callReg.setParkReason(callValueService.guardManualAssignment(
                com.sarthi.callvalue.CallValueConstants.PRODUCT_ERC, req.getRequestId(),
                processIeIds == null ? List.of() : processIeIds.stream().filter(java.util.Objects::nonNull).map(Long::intValue).toList(),
                req.getOverrideConfirmed(), req.getActionBy()));

        // First time PROCESS IE assignment → use the Process IE user ID
      //  Integer processIeUserId = getProcessIeUserFromPoi(insp.getPlaceOfInspection(), 0);

      //  callReg.setAssignedToUser(processIeUserId);
      //  callReg.setProcessIeUserId(processIeUserId);

    }

    else {

        InspectionCall ic = inspectionCallRepository.findByIcNumber(req.getRequestId())
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_INVALID,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Place of Inspection (POI) is not assigned"
                        )
                ));

      //  PincodePoIMapping poi = pincodePoIMappingRepository.findByPoiCode(ic.getPlaceOfInspection());


        PincodePoIMapping poi =
                pincodePoIMappingRepository.findByPoiCode(ic.getPlaceOfInspection())
                        .orElse(null);
        if (poi == null && (req.getAssignUserId() == null || req.getAssignUserId() <= 0)) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Invalid POI code"
                    )
            );
        }
        String stage = null;
        if(ic.getTypeOfCall().equalsIgnoreCase("Raw Material")){
            stage ="R";
        }else if(ic.getTypeOfCall().equalsIgnoreCase("Process")){
            stage="P";
        }else{
            stage="F";
        }


        // RAW / FINAL → normal IE assignment from POI mapping
        Integer assignedUserId = null;
        if (req.getAssignUserId() != null && req.getAssignUserId() > 0) {
            assignedUserId = req.getAssignUserId();
        } else {
            try {
                assignedUserId = assignIE(poi.getPinCode(),"ERC",stage,ic.getPlaceOfInspection() );
            } catch (Exception ex) {
                WorkflowTransition lastTx = workflowTransitionRepository.findTopByRequestIdOrderByWorkflowTransitionIdDesc(req.getRequestId());
                if (lastTx != null && lastTx.getAssignedToUser() != null) {
                    assignedUserId = lastTx.getAssignedToUser();
                } else {
                    throw ex;
                }
            }
        }
        // Call value rule: >= Rs 50 lakh to a non-regular IE needs confirmation; note kept as history
        callReg.setParkReason(callValueService.guardManualAssignment(
                com.sarthi.callvalue.CallValueConstants.PRODUCT_ERC, req.getRequestId(),
                assignedUserId == null ? List.of() : List.of(assignedUserId),
                req.getOverrideConfirmed(), req.getActionBy()));
        callReg.setAssignedToUser(assignedUserId);
    }

    workflowTransitionRepository.save(callReg);
    notificationService.sendCallRegisteredNotification(
            req.getRequestId(),
            insp.getPlaceOfInspection(),
            "CALL_REGISTERED"
    );

     if("Final".equalsIgnoreCase(inspectionType)) {
        //  Fetch IE mappings using POI code
        List<IePincodePoiMapping> ieMappings =
                iePincodePoiMappingRepository.findByPoiCode(insp.getPlaceOfInspection());

        for (IePincodePoiMapping mapping : ieMappings) {
            String employeeCode = mapping.getEmployeeCode();
            UserMaster userOpt =
                    userMasterRepository.findByEmployeeCode(employeeCode);
            if (userOpt != null) {
                Integer userId = userOpt.getUserId();
                FinalIeMapping finalMapping = new FinalIeMapping();
                finalMapping.setWorkflowTransitionId(callReg.getWorkflowTransitionId());
                finalMapping.setIeUserId(userId);
                finalIeMappingRepository.save(finalMapping);
            }
        }
    }

    return mapWorkflowTransition(callReg);

}




    private WorkflowTransitionDto returnToVendor(WorkflowTransition current, TransitionActionReqDto req) {

        TransitionMaster rejectTransition = transitionMasterRepository
                .findByTransitionName("RETURN_TO_VENDOR");

        WorkflowTransition next = createNextTransition(current, rejectTransition, "RETURNED",
                req.getRemarks(), req);
        WorkflowTransition vendorCreated =
                workflowTransitionRepository.findByStatusRequestIdAndCurrentRoleName("Created", req.getRequestId(), "Vendor");
        next.setAssignedToUser(vendorCreated.getCreatedBy());

        workflowTransitionRepository.save(next);
        return mapWorkflowTransition(next);
    }

    private WorkflowTransitionDto fixRouting(WorkflowTransition current, TransitionActionReqDto req) {

        TransitionMaster fixRoutingTransition = transitionMasterRepository
                .findByTransitionName("FIX_ROUTING");

        WorkflowTransition last =
                workflowTransitionRepository.findTopByRequestIdOrderByWorkflowTransitionIdDesc(req.getRequestId());


        WorkflowTransition next = createNextTransition(current, fixRoutingTransition, "ROUTED_CORRECTION",
                "Routing corrected & forwarded to correct RIO", req);
        next.setAssignedToUser(req.getAssignUserId());
        next.setRio(req.getRioRouteChange());
        next.setWorkflowSequence(last.getWorkflowSequence()+1);

        workflowTransitionRepository.save(next);
        return mapWorkflowTransition(next);
    }

    private WorkflowTransitionDto vendorResubmit(WorkflowTransition current, TransitionActionReqDto req) {

        WorkflowTransition last = workflowTransitionRepository
                .findTopByRequestIdOrderByWorkflowTransitionIdDesc(current.getRequestId());

        if (last.getAssignedToUser() == null ||
                !last.getAssignedToUser().equals(req.getActionBy())) {// Only assigned IE can act

            throw new InvalidInputException(
                    new ErrorDetails(
                            AppConstant.ACCESS_DENIED,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "You are not authorized to act on this inspection call."
                    )
            );
        }
        TransitionMaster transition = transitionMasterRepository
                .findByTransitionName(req.getAction());

        if (transition == null) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "transition not defined"));
        }

        WorkflowTransition next = new WorkflowTransition();
        next.setWorkflowId(current.getWorkflowId());
        next.setTransitionId(transition.getTransitionId());
        next.setRequestId(current.getRequestId());
        next.setStatus(AppConstant.Vendor_ReSubmitted);
        next.setAction(AppConstant.APPROVE_TYPE);
        next.setRemarks(req.getRemarks() == null ? "Resubmitted after correction" : req.getRemarks());
        //next.setCreatedBy(req.getActionBy());
        next.setCreatedBy(current.getCreatedBy());
        next.setModifiedBy(req.getActionBy());
        next.setCreatedDate(new Date());
        //  next.setCurrentRole(String.valueOf(transition.getCurrentRoleId()));
        //  next.setNextRole(String.valueOf(transition.getNextRoleId()));
        next.setCurrentRoleName(roleNameById(transition.getCurrentRoleId()));
        next.setNextRole(String.valueOf(transition.getNextRoleId()));
        next.setCurrentRole(String.valueOf(transition.getCurrentRoleId()));
        next.setNextRoleName(roleNameById(transition.getNextRoleId()));

        next.setJobStatus("IN_PROGRESS");
       /* PincodeCluster cluster = pincodeClusterRepository.findByPincode(req.getPincode())
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "No cluster found for pincode")));

        // Step 2: Get region for that cluster
        RegionCluster region = regionClusterRepository.findByClusterName(cluster.getClusterName())
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "No region found for cluster")
                ));

        // Step 3: Find RIO user for that region
        ClusterRioUser rioUser = clusterRioUserRepository.findByClusterName(cluster.getClusterName())
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "No RIO user found for region")
                ));

        Integer assignedRioUserId = rioUser.getRioUserId();

        next.setAssignedToUser(assignedRioUserId);*/
        InspectionCall ic = inspectionCallRepository.findByIcNumber(req.getRequestId())
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_INVALID,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Place of Inspection (POI) is not assigned"
                        )
                ));

        //  PincodePoIMapping poi = pincodePoIMappingRepository.findByPoiCode(ic.getPlaceOfInspection());


        PincodePoIMapping poi =
                pincodePoIMappingRepository.findByPoiCode(ic.getPlaceOfInspection())
                        .orElse(null);
        if (poi == null && (req.getAssignUserId() == null || req.getAssignUserId() <= 0)) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Invalid POI code"
                    )
            );
        }
        String stage = null;
        if(ic.getTypeOfCall().equalsIgnoreCase("Raw Material")){
            stage ="R";
        }else if(ic.getTypeOfCall().equalsIgnoreCase("Process")){
            stage="P";
        }else{
            stage="F";
        }
        String product ="ERC";
        String pinCode = poi.getPinCode();

        IEFieldsMapping mapping =
                ieFieldsMappingRepository
                        .findByPinCodeProductAndStageMatch(pinCode, product, stage)
                        .orElseThrow(() -> new BusinessException(
                                new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "Please contact Admin. No IE has been mapped.")));

         String  rio =mapping.getRio();

         next.setRio(rio);

        next.setWorkflowSequence(last.getWorkflowSequence()+1);

        workflowTransitionRepository.save(next);

        return mapWorkflowTransition(next);
    }

    private TransitionMaster resolveConditionalTransition(
            WorkflowTransition current,
            TransitionActionReqDto req
    ) {

        TransitionMaster previous =
                transitionMasterRepository.findById(current.getTransitionId())
                        .orElseThrow(() ->
                                new BusinessException(new ErrorDetails(
                                        AppConstant.ERROR_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "Previous transition not found"
                                ))
                        );


        System.out.println("DEBUG prevTransitionId=" + previous.getTransitionId()
                + ", name=" + previous.getTransitionName()
                + ", currRole=" + previous.getCurrentRoleId()
                + ", nextRole=" + previous.getNextRoleId()
                + ", uiAction=" + req.getAction());

        if (req.getAction() != null && (req.getAction().equalsIgnoreCase("SEND_CALL_TO_IBS") || req.getAction().equalsIgnoreCase("Send call to ibs"))) {
            return transitionMasterRepository.findByWorkflowId(current.getWorkflowId())
                    .stream()
                    .filter(t -> (t.getCurrentAction() != null && (t.getCurrentAction().equalsIgnoreCase("SEND_CALL_TO_IBS") || t.getCurrentAction().equalsIgnoreCase("Send call to ibs")))
                            || (t.getTransitionName() != null && t.getTransitionName().equalsIgnoreCase("SEND_CALL_TO_IBS")))
                    .findFirst()
                    .orElseGet(() -> {
                        TransitionMaster fallback = new TransitionMaster();
                        fallback.setTransitionName("SEND_CALL_TO_IBS");
                        fallback.setWorkflowId(current.getWorkflowId());
                        fallback.setCurrentRoleId(3);
                        fallback.setNextRoleId(null);
                        fallback.setCurrentAction("SEND_CALL_TO_IBS");
                        fallback.setNextAction("CLOSED");
                        return fallback;
                    });
        }

        if (Objects.equals(previous.getCurrentRoleId(), previous.getNextRoleId())) {



            // We only use CURRENT_ACTION = UI action, for the SAME role.

            List<TransitionMaster> actionTransitions =
                    transitionMasterRepository.findByWorkflowId(current.getWorkflowId())
                            .stream()
                            // same actor role
                            .filter(t -> Objects.equals(t.getCurrentRoleId(), previous.getNextRoleId()))
                            // CURRENT_ACTION must match the action user performed
                            .filter(t -> t.getCurrentAction() != null &&
                                    t.getCurrentAction().equalsIgnoreCase(req.getAction()))
                            .toList();

            if (actionTransitions.isEmpty()) {
                throw new BusinessException(new ErrorDetails(
                        AppConstant.INVALID_WORKFLOW_TRANSITION,
                        AppConstant.ERROR_TYPE_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_VALIDATION,
                        "No transition found for CURRENT_ACTION: " + req.getAction()
                ));
            }

            // Normally only one row will match → use first
            return actionTransitions.get(0);
        }

        Integer currentRoleId = previous.getNextRoleId();

        List<TransitionMaster> transitions =
                transitionMasterRepository
                        .findByWorkflowId(current.getWorkflowId())
                        .stream()
                        .filter(t -> Objects.equals(t.getCurrentRoleId(), currentRoleId))
                        .toList();

        for (TransitionMaster t : transitions) {

            if (t.getConditionId() != null) {
                TransitionConditionMaster cond =
                        transitionConditionMasterRepository.findById(t.getConditionId()).orElse(null);

                if (cond != null && validateCondition(cond, req)) {
                    return t;
                }
            }
        }

        // No match found
        throw new BusinessException(new ErrorDetails(
                AppConstant.INVALID_WORKFLOW_TRANSITION,
                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION,
                "No matching transition found for action " + req.getAction()
        ));
    }




    private boolean validateCondition(TransitionConditionMaster cond, TransitionActionReqDto req) {

        switch (cond.getConditionKey()) {

            case "PO_STATUS":
                return req.getPoStatus() != null &&
                        req.getPoStatus().equalsIgnoreCase(cond.getConditionValue());

            case "CM_DECISION":
                return req.getCmDecision() != null &&
                        req.getCmDecision().equalsIgnoreCase(cond.getConditionValue());
            case "SBU_HEAD_DECISION":
                return req.getSbuHeadDecision() != null &&
                        req.getSbuHeadDecision().equalsIgnoreCase(cond.getConditionValue());

            case "PAYMENT_TYPE":
                return req.getPaymentType() != null &&
                        req.getPaymentType().equalsIgnoreCase(cond.getConditionValue());

            case "MATERIAL_AVAILABLE":
                return req.getMaterialAvailable() != null &&
                        req.getMaterialAvailable().equalsIgnoreCase(cond.getConditionValue());

            case "RESULT_STATUS":
                return req.getResultStatus() != null &&
                        req.getResultStatus().equalsIgnoreCase(cond.getConditionValue());

            case "CM_FINAL_APPROVAL":
                return req.getCmFinalApproval() != null &&
                        req.getCmFinalApproval().equalsIgnoreCase(cond.getConditionValue());
        }
        return false;
    }


    private WorkflowTransition createNextTransition(
            WorkflowTransition current,
            TransitionMaster transition,
            String status,
            String remarks,
            TransitionActionReqDto req
    ) {
        WorkflowTransition last =
                workflowTransitionRepository.findTopByRequestIdOrderByWorkflowTransitionIdDesc(req.getRequestId());
System.out.print(last);
        WorkflowTransition next = new WorkflowTransition();
        next.setWorkflowId(current.getWorkflowId());
        next.setTransitionId(transition.getTransitionId());
       // next.setTransitionOrder(transition.getTransitionOrder());
        next.setRequestId(current.getRequestId());
        next.setStatus(status);
        next.setAction(req.getAction());
        next.setRemarks(remarks);
        next.setCreatedDate(new Date());
     //   next.setCreatedBy(req.getActionBy());
        next.setCreatedBy(current.getCreatedBy());
        next.setModifiedBy(req.getActionBy());
        
        String currentRio = current.getRio();
        if (currentRio == null || currentRio.isBlank()) {
            currentRio = last != null ? last.getRio() : null;
        }
        if (currentRio == null || currentRio.isBlank()) {
            currentRio = workflowTransitionRepository.findRioByCallNoAndStatusCreated(req.getRequestId());
        }
        next.setRio(currentRio);
      //  String inspectionType = "PROCESS";
     //   String inspectionType ="Raw Material";

        InspectionCall ic = inspectionCallRepository
                .findByIcNumber(req.getRequestId())
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Inspection Call not found"
                        )
                ));

        String inspectionType = ic.getTypeOfCall();
        //PROCESS IE ROLE OVERRIDE
        if (inspectionType != null
                && inspectionType.equalsIgnoreCase("PROCESS")) {

            Integer processIeRoleId = 7; //  ROLE ID FOR PROCESS IE

            // If current role is IE (3), override to Process IE
            if (transition.getCurrentRoleId()!= null && transition.getCurrentRoleId() == 3) {
                next.setCurrentRole(String.valueOf(processIeRoleId));
                next.setCurrentRoleName(roleNameById(processIeRoleId));
            }else{
                next.setCurrentRoleName(roleNameById(transition.getCurrentRoleId()));
                next.setCurrentRole(String.valueOf(transition.getCurrentRoleId()));
            }
            // If next role is IE (3), override to Process IE
            if (transition.getNextRoleId() != null && transition.getNextRoleId() == 3) {
                next.setNextRole(String.valueOf(processIeRoleId));
                next.setNextRoleName(roleNameById(processIeRoleId));
            }else{
                next.setNextRole(String.valueOf(transition.getNextRoleId()));
                next.setNextRoleName(roleNameById(transition.getNextRoleId()));
            }
        }else{
            next.setCurrentRoleName(roleNameById(transition.getCurrentRoleId()));
            next.setNextRole(String.valueOf(transition.getNextRoleId()));
            next.setCurrentRole(String.valueOf(transition.getCurrentRoleId()));
            next.setNextRoleName(roleNameById(transition.getNextRoleId()));
        }

        Integer assignedUser = current.getAssignedToUser();
        if (assignedUser == null && last != null) {
            assignedUser = last.getAssignedToUser();
        }
        if (ic.getTypeOfCall() != null && (ic.getTypeOfCall().equalsIgnoreCase("Raw Material") || ic.getTypeOfCall().equalsIgnoreCase("Final") || ic.getTypeOfCall().equalsIgnoreCase("FINAL"))) {
            if (req.getActionBy() != null) {
                assignedUser = req.getActionBy();
            }
        }
        next.setAssignedToUser(assignedUser);

        if (ic.getTypeOfCall() != null && ic.getTypeOfCall().equalsIgnoreCase("Process")) {
            Integer processUser = current.getProcessIeUserId();
            if (processUser == null && last != null) {
                processUser = last.getProcessIeUserId();
            }
            next.setProcessIeUserId(processUser);
        }


//        if(inspectionType.equalsIgnoreCase("PROCESS")){
//            next.setProcessIeUserId(current.getProcessIeUserId());
//        }
        next.setJobStatus(determineJobStatus(req.getAction()));
        next.setWorkflowSequence(last.getWorkflowSequence()+1);
     //   workflowTransitionRepository.save(next);

        return next;
    }
/*
    private Integer assignIE(String pincode) {

        //  Get Cluster
        PincodeCluster cluster = pincodeClusterRepository.findByPincode(pincode)
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Cluster not found for pincode")));

        String clusterName = cluster.getClusterName();

        // Always assign primary IE if available (no workload check)
        Integer primaryIe = getPrimaryIeForCluster(clusterName);
        if (primaryIe != null) {
            return primaryIe;
        }

        //  If no primary IE → choose best secondary IE
        Integer secondaryIe = getSecondaryIeForCluster(clusterName);
        if (secondaryIe != null) {
            return secondaryIe;
        }

        throw new BusinessException(
                new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                        AppConstant.ERROR_TYPE_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_VALIDATION,
                        "No IE available for assignment")
        );
    }*/
private Integer assignIE(
        String pinCode,
        String product,
        String stage,
        String poiCode) {

    // 1. Validate Pin + Product + Stage → RIO
//    IEFieldsMapping mapping =
//            ieFieldsMappingRepository
//                    .findByPinCodeAndProductAndStage(pinCode, product, stage)
//                    .orElseThrow(() -> new BusinessException(
//                            new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
//                                    AppConstant.ERROR_TYPE_CODE_RESOURCE,
//                                    AppConstant.ERROR_TYPE_VALIDATION,
//                                    "Please contact Admin. No IE has been mapped.")));

    System.out.print(pinCode+" "+product +" "+ stage +" "+poiCode);

    IEFieldsMapping mapping =
            ieFieldsMappingRepository
                    .findByPinCodeProductAndStageMatch(pinCode, product, stage)
                    .orElseThrow(() -> new BusinessException(
                            new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "Please contact Admin. No IE has been mapped.")));


    String rio = mapping.getRio();
     // Validate POI
    boolean poiValid = pincodePoIMappingRepository
            .existsByPinCodeAndPoiCode(pinCode, poiCode);

    if (!poiValid) {
        throw new BusinessException(
                new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                        AppConstant.ERROR_TYPE_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_VALIDATION,
                        "Invalid POI for pin code")
        );
    }

    // 3. Try PRIMARY IE
//    Optional<Integer> primaryIe =
//            iePincodePoiMappingRepository
//                    .findPrimaryIe(pinCode, product, poiCode);
//
//    if (primaryIe.isPresent()) {
//        return primaryIe.get();
//    }
//
//    // 4. Try SECONDARY IE
//    Optional<Integer> secondaryIe =
//            iePincodePoiMappingRepository
//                    .findSecondaryIe(pinCode, product, poiCode, rio);
//
//    if (secondaryIe.isPresent()) {
//        return secondaryIe.get();
//    }
    List<String> primaryIe = iePincodePoiMappingRepository.findPrimaryIe(pinCode, product, poiCode);
    if (primaryIe != null && primaryIe.size() > 1) {
        throw new BusinessException(
                new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                        AppConstant.ERROR_TYPE_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_VALIDATION,
                        "Duplicate employee code mapping found in IE Pincode POI mapping for POI: " + poiCode 
                        + " (Pin Code: " + pinCode + ", Product: " + product + "). Please delete the duplicate mapping or contact Admin.")
        );
    }
    if (primaryIe != null && primaryIe.size() == 1) {
        String empCode = primaryIe.get(0) != null ? primaryIe.get(0).trim() : "";
        Optional<UserMaster> optUm = userMasterRepository.findFirstByEmployeeCode(empCode);
        if (optUm.isPresent()) {
            return optUm.get().getUserId();
        }
        UserMaster um = userMasterRepository.findByEmployeeCode(empCode);
        if (um != null) {
            return um.getUserId();
        }
    }

    List<String> secondaryIe = iePincodePoiMappingRepository.findSecondaryIe(pinCode, product, poiCode);
    if (secondaryIe != null && secondaryIe.size() > 1) {
        throw new BusinessException(
                new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                        AppConstant.ERROR_TYPE_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_VALIDATION,
                        "Duplicate employee code mapping found in Secondary IE Pincode POI mapping for POI: " + poiCode 
                        + " (Pin Code: " + pinCode + ", Product: " + product + "). Please delete the duplicate mapping or contact Admin.")
        );
    }
    if (secondaryIe != null && secondaryIe.size() == 1) {
        String empCode = secondaryIe.get(0) != null ? secondaryIe.get(0).trim() : "";
        Optional<UserMaster> optUm = userMasterRepository.findFirstByEmployeeCode(empCode);
        if (optUm.isPresent()) {
            return optUm.get().getUserId();
        }
        UserMaster um = userMasterRepository.findByEmployeeCode(empCode);
        if (um != null) {
            return um.getUserId();
        }
    }

    // 5. Fallback directly by POI
    List<IePincodePoiMapping> poiMappings = iePincodePoiMappingRepository.findByPoiCode(poiCode);
    if (poiMappings == null || poiMappings.isEmpty()) {
        String cleanPoi = poiCode != null ? poiCode.replaceAll("^:+", "").trim() : "";
        poiMappings = iePincodePoiMappingRepository.findByPoiCode(cleanPoi);
    }
    if (poiMappings != null && !poiMappings.isEmpty()) {
        for (IePincodePoiMapping m : poiMappings) {
            if (m.getEmployeeCode() != null && !m.getEmployeeCode().trim().isEmpty()) {
                Optional<UserMaster> optUm = userMasterRepository.findFirstByEmployeeCode(m.getEmployeeCode().trim());
                if (optUm.isPresent()) {
                    return optUm.get().getUserId();
                }
            }
        }
    }

    // 6. No IE
    throw new BusinessException(
            new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                    AppConstant.ERROR_TYPE_VALIDATION,
                    "No IE available for assignment")
    );
}


    private int getIeWorkload(Integer ieUserId) {
        return workflowTransitionRepository.countActiveCallsForIE(ieUserId);
    }

    private Integer getPrimaryIeForCluster(String clusterName) {

        ClusterPrimaryIe primary = clusterPrimaryIeRepository
                .findByClusterName(clusterName)
                .orElse(null);

        return primary != null ? primary.getIeUserId() : null;
    }

    private Integer getSecondaryIeForCluster(String clusterName) {

        List<ClusterSecondaryIe> list =
                clusterSecondaryIeRepository.findByClusterNameOrderByPriorityOrderAsc(clusterName);

        if (list.isEmpty()) return null;

        Integer bestIe = null;
        int minWorkload = Integer.MAX_VALUE;

        for (ClusterSecondaryIe ie : list) {
            int workload = getIeWorkload(ie.getIeUserId());
            if (workload < minWorkload) {
                minWorkload = workload;
                bestIe = ie.getIeUserId();
            }
        }

        return bestIe;
    }




    private WorkflowTransitionDto cmReturnToIe(WorkflowTransition current, TransitionActionReqDto req) {

       /* if (req.getNextIeUserId() == null) {
            throw new InvalidInputException(
                    new ErrorDetails(
                            AppConstant.INVALID_WORKFLOW_TRANSITION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "IE user ID required when CM returns IC"
                    )
            );
        }*/

        WorkflowTransition last =
                        workflowTransitionRepository.findTopByRequestIdOrderByWorkflowTransitionIdDesc(req.getRequestId());

                TransitionMaster transition = transitionMasterRepository
                .findByTransitionName("CM_RETURN_TO_IE");

        WorkflowTransition next = new WorkflowTransition();
        next.setWorkflowId(current.getWorkflowId());
        next.setTransitionId(transition.getTransitionId());
        next.setRequestId(current.getRequestId());
        next.setStatus("RETURNED_BY_CM");
        next.setAction("CM_RETURN_TO_IE");
        next.setRemarks(req.getRemarks());
        //next.setCreatedBy(req.getActionBy());
        next.setCreatedBy(current.getCreatedBy());
        next.setModifiedBy(req.getActionBy());
        next.setCreatedDate(new Date());
      //  next.setCurrentRoleName("CM");
      //  next.setNextRoleName("IE");
      //  next.setCurrentRole("4"); // CM
      //  next.setNextRole("3");    // IE
        next.setCurrentRoleName(roleNameById(transition.getCurrentRoleId()));
        next.setNextRole(String.valueOf(transition.getNextRoleId()));
        next.setCurrentRole(String.valueOf(transition.getCurrentRoleId()));
        next.setNextRoleName(roleNameById(transition.getNextRoleId()));
        next.setAssignedToUser(req.getAssignUserId()); // <-- assigns to secondary selected  by cm

        next.setJobStatus("ASSIGNED");
        next.setWorkflowSequence(last.getWorkflowSequence());

        workflowTransitionRepository.save(next);

        return mapWorkflowTransition(next);
    }


    private String roleNameById(Integer roleId) {
        if (Objects.nonNull(roleId)) {
            return roleMasterRepository.findById(roleId).orElse(new RoleMaster()).getRoleName();
        } else {
            return null;
        }
    }

//     private WorkflowTransitionDto mapWorkflowTransition(WorkflowTransition wt) {

//         Optional<InspectionCall> ic = inspectionCallRepository.findByIcNumber(wt.getRequestId());

//         InspectionCall i =null;
//         if(ic.isPresent()){
//             i = ic.get();
//         }
//         WorkflowTransitionDto dto = new WorkflowTransitionDto();
//         if(wt.getProcessIeUserId()!= null) {
//             int processIe = wt.getProcessIeUserId();
//             String poi = i.getPlaceOfInspection();

//             List<Integer> ieUsers = null;

//             ieUsers = getIeUsersByProcessIeAndPoi(processIe, poi);


//             ieUsers.add(processIe);
//             dto.setProcessIes(ieUsers);
//         }

//         if (i != null && "Final".equalsIgnoreCase(i.getTypeOfCall())) {

//             List<FinalIeMapping> mappings =
//                     finalIeMappingRepository
//                             .findByWorkflowTransitionId(wt.getWorkflowTransitionId());

//             List<Integer> finalIes = mappings.stream()
//                     .map(FinalIeMapping::getIeUserId)
//                     .collect(Collectors.toList());

//             dto.setFinalIes(finalIes);
//         }

//         dto.setWorkflowTransitionId(wt.getWorkflowTransitionId());
//         dto.setWorkflowId(wt.getWorkflowId());
//         dto.setTransitionId(wt.getTransitionId());
//         dto.setRequestId(wt.getRequestId());
//         dto.setStatus(wt.getStatus());
//         dto.setAction(wt.getAction());
//         //dto.setAction(wt.getStatus());
//         dto.setRemarks(wt.getRemarks());
//         dto.setCreatedBy(wt.getCreatedBy());
//         dto.setCreatedDate(wt.getCreatedDate());
//         dto.setCurrentRole(wt.getCurrentRole());
//         dto.setNextRole(wt.getNextRole());
//         dto.setAssignedToUser(wt.getAssignedToUser());
//         dto.setWorkflowSequence(wt.getWorkflowSequence());
//         dto.setModifiedBy(wt.getModifiedBy());
//         dto.setRio(wt.getRio());


//         if(ic.isPresent()){
//             dto.setPoNo(i.getPoNo());
//             dto.setVendorName(i.getVendorId());
//             dto.setProductType(i.getTypeOfCall());
//             dto.setDesiredInspectionDate(String.valueOf(i.getDesiredInspectionDate()));

//                 // Compute inspection date range from workflow transitions for this request
//                 try {
//                         java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd.MM.yyyy");
//                         List<WorkflowTransition> transitions = workflowTransitionRepository.findByRequestId(wt.getRequestId());

//                         java.util.Set<String> startStatuses = new java.util.HashSet<>(java.util.Arrays.asList("INITIATE_INSPECTION", "IE_SCHEDULED", "INSPECTION_IN_PROGRESS"));
//                         java.util.Set<String> endStatuses = new java.util.HashSet<>(java.util.Arrays.asList("INSPECTION_COMPLETE_CONFIRM", "INSPECTION_COMPLETE"));

//                         java.util.Date start = transitions.stream()
//                                 .filter(t -> t.getStatus() != null && startStatuses.contains(t.getStatus().toUpperCase()))
//                                 .map(WorkflowTransition::getCreatedDate)
//                                 .min(java.util.Date::compareTo)
//                                 .orElse(null);

//                         java.util.Date end = transitions.stream()
//                                 .filter(t -> t.getStatus() != null && endStatuses.contains(t.getStatus().toUpperCase()))
//                                 .map(WorkflowTransition::getCreatedDate)
//                                 .max(java.util.Date::compareTo)
//                                 .orElse(null);

//                         if (start != null && end != null) {
//                                 dto.setInspectionDate(sdf.format(start) + " - " + sdf.format(end));
//                         } else if (start != null) {
//                                 dto.setInspectionDate(sdf.format(start));
//                         }
//                 } catch (Exception ex) {
//                         // ignore
//                 }
//         }
//       //  dto.setTransitionOrder(wt.getTransitionOrder());
//         return dto;
//     }

//     /**
//      * Optimized version of mapWorkflowTransition that uses pre-fetched data
//      * to avoid N+1 query problem
//      */
//     private WorkflowTransitionDto mapWorkflowTransitionOptimized(
//             WorkflowTransition wt,
//             Map<String, InspectionCall> inspectionCallMap,
//             Map<Integer, List<Integer>> finalIeMappings) {

//         InspectionCall i = inspectionCallMap.get(wt.getRequestId());

//         WorkflowTransitionDto dto = new WorkflowTransitionDto();

//         // Handle Process IE mappings (skip for now to avoid additional queries)
//         if (wt.getProcessIeUserId() != null && i != null) {
//             int processIe = wt.getProcessIeUserId();
//             String poi = i.getPlaceOfInspection();

//             try {
//                 List<Integer> ieUsers = getIeUsersByProcessIeAndPoi(processIe, poi);
//                 ieUsers.add(processIe);
//                 dto.setProcessIes(ieUsers);
//             } catch (Exception e) {
//                 // Silently handle errors to avoid breaking the entire list
//                 dto.setProcessIes(Collections.singletonList(processIe));
//             }
//         }

//         // Handle Final IE mappings using pre-fetched data
//         if (i != null && "Final".equalsIgnoreCase(i.getTypeOfCall())) {
//             List<Integer> finalIes = finalIeMappings.getOrDefault(
//                     wt.getWorkflowTransitionId(),
//                     Collections.emptyList()
//             );
//             dto.setFinalIes(finalIes);
//         }

//         // Map basic fields
//         dto.setWorkflowTransitionId(wt.getWorkflowTransitionId());
//         dto.setWorkflowId(wt.getWorkflowId());
//         dto.setTransitionId(wt.getTransitionId());
//         dto.setRequestId(wt.getRequestId());
//         dto.setStatus(wt.getStatus());
//         dto.setAction(wt.getAction());
//         dto.setRemarks(wt.getRemarks());
//         dto.setCreatedBy(wt.getCreatedBy());
//         dto.setCreatedDate(wt.getCreatedDate());
//         dto.setCurrentRole(wt.getCurrentRole());
//         dto.setNextRole(wt.getNextRole());
//         dto.setAssignedToUser(wt.getAssignedToUser());
//         dto.setWorkflowSequence(wt.getWorkflowSequence());
//         dto.setModifiedBy(wt.getModifiedBy());
//         dto.setRio(wt.getRio());

//         // Map inspection call data using pre-fetched data
//         if (i != null) {
//             dto.setPoNo(i.getPoNo());
//             dto.setVendorName(i.getVendorId());
//             dto.setProductType(i.getTypeOfCall());
//             dto.setDesiredInspectionDate(String.valueOf(i.getDesiredInspectionDate()));
//                         // Compute inspection date range from workflow transitions for this request
//                         try {
//                                 java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd.MM.yyyy");
//                                 List<WorkflowTransition> transitions = workflowTransitionRepository.findByRequestId(wt.getRequestId());

//                                 java.util.Set<String> startStatuses = new java.util.HashSet<>(java.util.Arrays.asList("INITIATE_INSPECTION", "IE_SCHEDULED", "INSPECTION_IN_PROGRESS"));
//                                 java.util.Set<String> endStatuses = new java.util.HashSet<>(java.util.Arrays.asList("INSPECTION_COMPLETE_CONFIRM", "INSPECTION_COMPLETE"));

//                                 java.util.Date start = transitions.stream()
//                                                 .filter(t -> t.getStatus() != null && startStatuses.contains(t.getStatus().toUpperCase()))
//                                                 .map(WorkflowTransition::getCreatedDate)
//                                                 .min(java.util.Date::compareTo)
//                                                 .orElse(null);

//                                 java.util.Date end = transitions.stream()
//                                                 .filter(t -> t.getStatus() != null && endStatuses.contains(t.getStatus().toUpperCase()))
//                                                 .map(WorkflowTransition::getCreatedDate)
//                                                 .max(java.util.Date::compareTo)
//                                                 .orElse(null);

//                                 if (start != null && end != null) {
//                                         dto.setInspectionDate(sdf.format(start) + " - " + sdf.format(end));
//                                 } else if (start != null) {
//                                         dto.setInspectionDate(sdf.format(start));
//                                 }
//                         } catch (Exception ex) {
//                                 // ignore
//                         }
//         }

//         return dto;
//     }

private WorkflowTransitionDto mapWorkflowTransition(WorkflowTransition wt) {

        Optional<InspectionCall> ic = inspectionCallRepository.findByIcNumber(wt.getRequestId());

        InspectionCall i =null;
        if(ic.isPresent()){
            i = ic.get();
        }
        WorkflowTransitionDto dto = new WorkflowTransitionDto();
      //  if(wt.getProcessIeUserId()!= null) {
    if(wt.getRequestId() != null && wt.getRequestId().startsWith("EP")){
            Integer processIe = wt.getProcessIeUserId();
            String poi = i != null ? i.getPlaceOfInspection() : null;

            List<Integer> ieUsers = null;
            if (poi != null) {
                try {
                    ieUsers = getIeUsersByProcessIeAndPlaceOfInsp(processIe, poi);
                } catch (Exception e) {
                    log.warn("Could not find process IE mapping for POI {}: {}", poi, e.getMessage());
                }
            }

            if (ieUsers == null || ieUsers.isEmpty()) {
                ieUsers = (processIe != null) ? Collections.singletonList(processIe) : Collections.emptyList();
            }

            dto.setProcessIes(ieUsers);
        }

        if (i != null && "Final".equalsIgnoreCase(i.getTypeOfCall())) {

            List<FinalIeMapping> mappings =
                    finalIeMappingRepository
                            .findByWorkflowTransitionId(wt.getWorkflowTransitionId());

            List<Integer> finalIes = mappings.stream()
                    .map(FinalIeMapping::getIeUserId)
                    .collect(Collectors.toList());

            dto.setFinalIes(finalIes);
        }

        dto.setWorkflowTransitionId(wt.getWorkflowTransitionId());
        dto.setWorkflowId(wt.getWorkflowId());
        dto.setTransitionId(wt.getTransitionId());
        dto.setRequestId(wt.getRequestId());
        dto.setStatus(wt.getStatus());
        dto.setAction(wt.getAction());
        //dto.setAction(wt.getStatus());
        dto.setRemarks(wt.getRemarks());
        dto.setParkReason(wt.getParkReason());
        dto.setCallValue(wt.getCallValue());
        dto.setCreatedBy(wt.getCreatedBy() != null ? String.valueOf(wt.getCreatedBy()) : null);
        dto.setCreatedDate(wt.getCreatedDate());
        dto.setCurrentRole(wt.getCurrentRole());
        dto.setNextRole(wt.getNextRole());
        dto.setAssignedToUser(wt.getAssignedToUser());
        dto.setWorkflowSequence(wt.getWorkflowSequence());
        dto.setModifiedBy(wt.getModifiedBy() != null ? String.valueOf(wt.getModifiedBy()) : null);
        dto.setRio(wt.getRio());


        if(ic.isPresent()){
            dto.setPoNo(i.getPoNo());
            dto.setVendorName(i.getVendorId());
            dto.setProductType(i.getTypeOfCall());
            dto.setDesiredInspectionDate(String.valueOf(i.getDesiredInspectionDate()));
        }
      //  dto.setTransitionOrder(wt.getTransitionOrder());
        return dto;
    }

  /*  @Cacheable(
            value = "ieUsersByProcessPoi",
            key = "#processIeUserId + '_' + #poiCode"
    )
    private List<Integer> getIeUsersByProcessIeAndPlaceOfInsp(
            Integer processIeUserId,
            String poiCode
    ) {

        List<Long> ieUserIds =
                processIeUsersRepository
                        .findIeUsersByProcessIeAndPoi(
                                processIeUserId, poiCode);


        if (ieUserIds.isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "No IE found for POI " + poiCode +
                                    " under Process IE " + processIeUserId
                    )
            );
        }

        return new ArrayList<>(
                ieUserIds.stream()
                        .map(Long::intValue)
                        .toList()
        );

    }
*/
//  @Cacheable(
//          value = "ieUsersByProcessPoi",
//          key = "#processIeUserId + '_' + #poiCode"
//  )
  private List<Integer> getIeUsersByProcessIeAndPlaceOfInsp(
          Integer processIeUserId,
          String poiCode
  ) {


      List<Long> userIds =
              poiProcessIeMappingRepository.findUserIdsByPoiCode(poiCode);

      if (userIds == null || userIds.isEmpty()) {
          throw new BusinessException(
                  new ErrorDetails(
                          AppConstant.ERROR_CODE_RESOURCE,
                          AppConstant.ERROR_TYPE_CODE_RESOURCE,
                          AppConstant.ERROR_TYPE_VALIDATION,
                          "No Process IE found for POI " + poiCode
                  )
          );
      }


      return new ArrayList<>(
              userIds.stream()
                      .map(Long::intValue)
                      .toList()
      );
  }
/*
    private List<Integer> getIeUsersByProcessIeAndPoi(Integer processIeUserId, String poiCode) {

        //  Get all IE mappings under Process IE
        List<ProcessIeUsers> ieMappings =
                processIeUsersRepository.findAllByProcessUserId(processIeUserId);

        if (ieMappings.isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "No IE mapped to Process IE: " + processIeUserId
                    )
            );
        }

        //  Filter IEs by POI
        List<Integer> ieUserIds = new ArrayList<>();

        for (ProcessIeUsers map : ieMappings) {
            Integer ieUserId = Math.toIntExact(map.getIeUserId());

            boolean poiExists =
                    iePoiMappingRepository.existsByIeUserIdAndPoiCode(ieUserId, poiCode);

            if (poiExists) {
                ieUserIds.add(ieUserId);
            }
        }

        if (ieUserIds.isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "No IE found for POI " + poiCode + " under Process IE " + processIeUserId
                    )
            );
        }

        return ieUserIds;
    }
*/
private List<Integer> getIeUsersByProcessIeAndPoi(
        Integer processIeUserId,
        String poiCode
) {


    List<Long> userIds =
            poiProcessIeMappingRepository.findUserIdsByPoiCode(poiCode);

    if (userIds == null || userIds.isEmpty()) {
        throw new BusinessException(
                new ErrorDetails(
                        AppConstant.ERROR_CODE_RESOURCE,
                        AppConstant.ERROR_TYPE_CODE_RESOURCE,
                        AppConstant.ERROR_TYPE_VALIDATION,
                        "No Process IE found for POI: " + poiCode
                )
        );
    }


    if (processIeUserId != null && processIeUserId != 0) {
        userIds = userIds.stream()
                .filter(id -> id.equals(Long.valueOf(processIeUserId)))
                .toList();

        if (userIds.isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Process IE " + processIeUserId + " not mapped to POI " + poiCode
                    )
            );
        }
    }


    return userIds.stream()
            .map(Long::intValue)
            .toList();
}

/*
    private Integer getCmUserFromIeUser(Integer ieUserId) {

        // Step 1: Find cluster of IE (check primary)
        ClusterPrimaryIe primaryIe = clusterPrimaryIeRepository
                .findByIeUserId(ieUserId)
                .orElse(null);

        String clusterName = null;

        if (primaryIe != null) {
            clusterName = primaryIe.getClusterName();
        } else {
            // Check secondary IE list
            ClusterSecondaryIe secondaryIe = clusterSecondaryIeRepository
                    .findByIeUserId(ieUserId)
                    .orElse(null);

            if (secondaryIe != null) {
                clusterName = secondaryIe.getClusterName();
            }
        }

        if (clusterName == null) return null;

        // Find CM for that cluster
        ClusterCmUser cmUser = clusterCmUserRepository
                .findByClusterName(clusterName)
                .orElse(null);

        return cmUser != null ? cmUser.getCmUserId() : null;
    }*/

    private Integer getCmUserFromIeEmployeeCode(String ieEmployeeCode) {

        return ieControllingManagerRepository
                .findByIeEmployeeCode(ieEmployeeCode)
                .map(IeControllingManager::getCmUserId)
                .orElse(null);
    }


    private String determineJobStatus(String action) {

        if (action == null) return "UNKNOWN";

        switch (action.toUpperCase()) {

            case "VERIFY":
            case "VERIFY_PO_DETAILS":
                return "VERIFIED";

            case "CM_RETURN_TO_IE":
                return "IN_PROGRESS";

            case "ENTER_SHIFT_DETAILS_AND_START_INSPECTION":
            case "VERIFY_MATERIAL_AVAILABILITY":
            case "ENTRY_INSPECTION_RESULTS":
                return "IN_PROGRESS";

            case "REQUEST_CORRECTION_TO_CM":
                return "APPROVED";

            case "PAUSE_INSPECTION_RESUME_NEXT_DAY":
                return "PAUSED";
            case "PARTIAL_INSPECTION_COMPLETED":
                return "PAUSED";
            case "BLOCK_DUE_TO_PAYMENT":
                return "BLOCKED";

            case "COMPLETE_INSPECTION":
            case "INSPECTION_COMPLETE_CONFIRM":
            case "SUBMIT_INSPECTION_RESULTS":
                return "COMPLETED";
            case "CM_REJECT_CORRECTION":
                return  "REJECTED";

            case "VENDOR_CANCEL":
            case "CANCEL_DUE_TO_NO_MATERIAL":
                return "CANCELLED";

            default:
                return "IN_PROGRESS";
        }
    }
/*
    private TransitionMaster handlePaymentCheck(TransitionActionReqDto req, List<TransitionMaster> transitions) {

        //here we have to fetch data from payement master ic is payable or non payable
        String paymentType = "PAYABLE";     // PAYABLE / NON_PAYABLE
        Boolean paymentCompleted = false; // TRUE / FALSE

        TransitionMaster cancelled = transitions.stream()
                .filter(t -> t.getTransitionName().equalsIgnoreCase("CALL_CANCELLED_NON_PAYABLE"))
                .findFirst().orElse(null);

        TransitionMaster blocked = transitions.stream()
                .filter(t -> t.getTransitionName().equalsIgnoreCase("CALL_BLOCKED_PENDING_PAYMENT"))
                .findFirst().orElse(null);

        if (paymentType == null) return null;

        // NON PAYABLE → cancel
        if (paymentType.equalsIgnoreCase("NON_PAYABLE")) {
            return cancelled;
        }

        // PAYABLE CASE
        if (paymentType.equalsIgnoreCase("PAYABLE")) {

            if (paymentCompleted != null && !paymentCompleted) {
                return blocked;   // Payable but payment not done → BLOCK
            }

            // Payable & Payment done → Cancel
            return cancelled;
        }

        return null;
    }*/

    private TransitionMaster handlePaymentCheck(TransitionActionReqDto req, List<TransitionMaster> transitions) {

        /*   // 1. Fetch IC payment details using requestId
        ICPaymentMaster payment = icPaymentMasterRepository
                .findByRequestId(req.getRequestId())
                .orElse(null);

        if (payment == null) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Payment details not found for requestId: " + req.getRequestId())
            );
        }*/
        //here we have to fetch data from payement master ic is payable or non payable
        String paymentType = "NON_PAYABLE";     // PAYABLE / NON_PAYABLE
        Boolean paymentCompleted = false; // TRUE / FALSE

        System.out.print(paymentCompleted);
        System.out.print(paymentType);
       // String paymentType = payment.getPaymentType(); // PAYABLE / NON_PAYABLE
      //  Boolean paymentCompleted = payment.getPaymentCompleted(); // true / false

        // 2. Find the transitions
        TransitionMaster cancelled = transitions.stream()
                .filter(t -> t.getTransitionName().equalsIgnoreCase("CALL_CANCELLED_NON_PAYABLE"))
                .findFirst().orElse(null);

        System.out.print("cancelled" +cancelled);
        TransitionMaster blocked = transitions.stream()
                .filter(t -> t.getTransitionName().equalsIgnoreCase("CALL_BLOCKED_PENDING_PAYMENT"))
                .findFirst().orElse(null);
        System.out.print("blocked" +blocked);
        // 3. Apply logic

        // NON PAYABLE → Cancel directly
        if ("NON_PAYABLE".equalsIgnoreCase(paymentType)) {
            return cancelled;
        }

        // PAYABLE CASE
        if ("PAYABLE".equalsIgnoreCase(paymentType)) {

            // If payment NOT completed → BLOCK
            if (paymentCompleted != null && !paymentCompleted) {
                return blocked;
            }

            // If payment completed → CANCEL (CM rejected even after payment)
            return cancelled;
        }

        return null;
    }

    private WorkflowTransitionDto handleFinancePaymentVerification(
            WorkflowTransition current, TransitionActionReqDto req) {

        boolean paymentReceived =
                req.getPaymentReceivedStatus() != null &&
                        req.getPaymentReceivedStatus().equalsIgnoreCase("YES");

        if (!paymentReceived) {
            // Payment not received → PARKED
            TransitionMaster parked =
                    transitionMasterRepository.findByTransitionName("PARKED_PAYMENT_NOT_RECEIVED");

            WorkflowTransition next = createNextTransition(
                    current, parked, "PARKED", "Payment Not Received", req
            );

            next.setAssignedToUser(current.getAssignedToUser()); // Finance keeps it
            workflowTransitionRepository.save(next);

            return mapWorkflowTransition(next);
        }

        // PAYMENT RECEIVED → CALL REGISTERED
        TransitionMaster callReg =
                transitionMasterRepository.findByTransitionName("CALL_REGISTERED");

        WorkflowTransition registered = createNextTransition(
                current, callReg, "CALL_REGISTERED", "Payment Verified - Call Registered", req
        );

      //  registered.setAssignedToUser(assignIE(req.getPincode()));
       InspectionCall ic = inspectionCallRepository.findByIcNumber(req.getRequestId())
               .orElseThrow(() -> new BusinessException(
                       new ErrorDetails(
                               AppConstant.ERROR_CODE_INVALID,
                               AppConstant.ERROR_TYPE_CODE_VALIDATION,
                               AppConstant.ERROR_TYPE_VALIDATION,
                               "Place of Inspection (POI) is not assigned"
                       )
               ));

        System.out.println("Inspection call"+ ic.getPlaceOfInspection());
       // PincodePoIMapping poi = pincodePoIMappingRepository.findByPoiCode(ic.getPlaceOfInspection());


        PincodePoIMapping poi =
                pincodePoIMappingRepository.findByPoiCode(ic.getPlaceOfInspection())
                        .orElse(null);
        if (poi == null && (req.getAssignUserId() == null || req.getAssignUserId() <= 0)) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Invalid POI code"
                    )
            );
        }

        System.out.println("poi"+ poi);
        String stage = null;
        if(ic.getTypeOfCall().equalsIgnoreCase("Raw Material")){
            stage ="R";
        }else if(ic.getTypeOfCall().equalsIgnoreCase("Process")){
            stage="P";
        }else{
            stage="F";
        }
        // RAW / FINAL → normal IE assignment
        // callReg.setAssignedToUser(assignIE(req.getPincode()));

        registered.setAssignedToUser(assignIE(poi.getPinCode(),"ERC",stage,ic.getPlaceOfInspection() ));

        registered.setJobStatus("REGISTERED");

        workflowTransitionRepository.save(registered);
        return mapWorkflowTransition(registered);
    }

    private WorkflowTransitionDto handlePaymentReceived(
            WorkflowTransition current, TransitionActionReqDto req) {

        TransitionMaster callReg =
                transitionMasterRepository.findByTransitionName("CALL_REGISTERED");

        WorkflowTransition next = createNextTransition(
                current, callReg, "CALL_REGISTERED",
                "Payment Received - Call Registered", req
        );

      //  next.setAssignedToUser(assignIE(req.getPincode()));
        InspectionCall ic = inspectionCallRepository.findByIcNumber(req.getRequestId())
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_INVALID,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Place of Inspection (POI) is not assigned"
                        )
                ));

       // PincodePoIMapping poi = pincodePoIMappingRepository.findByPoiCode(ic.getPlaceOfInspection());

        PincodePoIMapping poi =
                pincodePoIMappingRepository.findByPoiCode(ic.getPlaceOfInspection())
                        .orElse(null);
        if (poi == null && (req.getAssignUserId() == null || req.getAssignUserId() <= 0)) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Invalid POI code"
                    )
            );
        }
        String stage = null;
        if(ic.getTypeOfCall().equalsIgnoreCase("Raw Material")){
            stage ="R";
        }else if(ic.getTypeOfCall().equalsIgnoreCase("Process")){
            stage="P";
        }else{
            stage="F";
        }

        // RAW / FINAL → normal IE assignment
        // callReg.setAssignedToUser(assignIE(req.getPincode()));

      next.setAssignedToUser(assignIE(poi.getPinCode(),"ERC",stage,ic.getPlaceOfInspection() ));

        next.setJobStatus("REGISTERED");

        workflowTransitionRepository.save(next);
        return mapWorkflowTransition(next);
    }
    private WorkflowTransitionDto handlePaymentNotReceived(
            WorkflowTransition current, TransitionActionReqDto req) {

        TransitionMaster parked =
                transitionMasterRepository.findByTransitionName("PARKED_PAYMENT_NOT_RECEIVED");

        WorkflowTransition next = createNextTransition(
                current, parked, "PARKED", "Payment Not Received", req
        );

        next.setAssignedToUser(current.getAssignedToUser()); // Finance retains
        workflowTransitionRepository.save(next);

        return mapWorkflowTransition(next);
    }
/*
     @Override
    public List<WorkflowTransitionDto> allPendingWorkflowTransition(String roleName) {

        List<WorkflowTransition> pending;

        if ("IE".equalsIgnoreCase(roleName)) {

            pending = workflowTransitionRepository
                    .findPendingByRoles(List.of("IE", "Process IE"));

        } else {
            pending = workflowTransitionRepository
                    .findPendingByRole(roleName);
        }
        System.out.println(pending);

        return pending.stream()
                .sorted(Comparator.comparing(WorkflowTransition::getRequestId)
                        .thenComparing(WorkflowTransition::getCreatedDate))
                .map(this::mapWorkflowTransition)
                .collect(Collectors.toList());
    }*/
@Override
public List<WorkflowTransitionDto> allPendingWorkflowTransition(String roleName) {

    long t1 = System.currentTimeMillis();
    List<WorkflowTransition> pending =
            "IE".equalsIgnoreCase(roleName)
                    ? workflowTransitionRepository.findPendingByRoles(
                    List.of("IE", "Process IE"))
                    : workflowTransitionRepository.findPendingByRole(roleName);

    log.info("Workflow query time = {} ms",
            System.currentTimeMillis() - t1);

    long t2 = System.currentTimeMillis();

    List<String> requestIds = pending.stream()
            .map(WorkflowTransition::getRequestId)
            .distinct()
            .toList();

    List<Integer> wtIds = pending.stream()
            .map(WorkflowTransition::getWorkflowTransitionId)
            .toList();

    Map<String, InspectionDataDto> inspectionMap =
            inspectionCallRepository.findLiteByIcNumberIn(requestIds)
                    .stream()
                    .collect(Collectors.toMap(
                            InspectionDataDto::icNumber,
                            Function.identity(),
                            (a, b) -> a
                    ));

    // Bulk fetch PoHeader and VendorMaster for performance and formatting
    List<String> poNos = inspectionMap.values().stream()
            .map(InspectionDataDto::poNo)
            .filter(Objects::nonNull)
            .distinct()
            .toList();
    Map<String, PoHeader> poMap = poHeaderRepository.findByPoNoIn(poNos).stream()
            .collect(Collectors.toMap(PoHeader::getPoNo, Function.identity(), (a, b) -> a));

    List<String> vendorCodes = inspectionMap.values().stream()
            .map(InspectionDataDto::vendorId)
            .filter(Objects::nonNull)
            .distinct()
            .toList();
    Map<String, VendorMaster> vendorMap = vendorMasterRepository.findByVendorCodeIn(withVendorCodeVariants(vendorCodes)).stream()
            .collect(Collectors.toMap(v -> vendorKey(v.getVendorCode()), Function.identity(), (a, b) -> a));

//    Map<String, InspectionCall> inspectionMap = inspectionCallRepository.findByIcNumberIn(requestIds) .stream()
//            .collect(Collectors.toMap( InspectionCall::getIcNumber, Function.identity() ));



    Map<Integer, List<Integer>> finalIeMap =
            finalIeMappingRepository.findByWorkflowTransitionIdIn(wtIds)
                    .stream()
                    .collect(Collectors.groupingBy(
                            FinalIeMapping::getWorkflowTransitionId,
                            Collectors.mapping(
                                    FinalIeMapping::getIeUserId,
                                    Collectors.toList()
                            )
                    ));

    log.info("Workflow bulk processing data fetch time = {} ms", System.currentTimeMillis() - t2);

    // Pass 1: Resolve all IE IDs for each transition and collect all User IDs for name resolution
    Map<Integer, List<Integer>> wtProcessIeMap = new HashMap<>();
    Map<Integer, List<Integer>> wtErEfIeMap = new HashMap<>();
    Set<Integer> allTargetUserIds = new HashSet<>();
    Map<String, List<Integer>> localPoiIeCache = new HashMap<>();
    Map<String, List<Integer>> localErEfPoiIeCache = new HashMap<>();

    for (WorkflowTransition wt : pending) {
        if (wt.getAssignedToUser() != null) allTargetUserIds.add(wt.getAssignedToUser());
        
        if (wt.getRequestId() != null && wt.getRequestId().startsWith("EP")) {
            Integer processIe = wt.getProcessIeUserId();
            InspectionDataDto i = inspectionMap.get(wt.getRequestId());
            if (i != null) {
                String poi = i.placeOfInspection();
                // We use the direct repo call here as it contains the complex UNION logic
                String cacheKey = processIe + "_" + poi;
                List<Integer> ieUsers = localPoiIeCache.computeIfAbsent(
                        cacheKey,
                        k -> getIeUsersByProcessIeAndPlaceOfInsp(processIe, poi)
                );
                List<Integer> finalIeUsers = new ArrayList<>(ieUsers);
                if (processIe != null) {
                    finalIeUsers.add(processIe);
                }
                wtProcessIeMap.put(wt.getWorkflowTransitionId(), finalIeUsers);
                allTargetUserIds.addAll(finalIeUsers);
            }
        } else if (wt.getRequestId() != null && (wt.getRequestId().startsWith("ER") || wt.getRequestId().startsWith("EF"))) {
            if (wt.getAssignedToUser() == null) {
                InspectionDataDto i = inspectionMap.get(wt.getRequestId());
                if (i != null && i.placeOfInspection() != null && !i.placeOfInspection().isBlank()) {
                    String poi = i.placeOfInspection();
                    List<Integer> erEfIes = localErEfPoiIeCache.computeIfAbsent(
                            poi,
                            k -> {
                                List<IePincodePoiMapping> mappings = iePincodePoiMappingRepository.findByPoiCode(k);
                                if (mappings == null || mappings.isEmpty()) {
                                    return Collections.emptyList();
                                }
                                List<String> empCodes = mappings.stream()
                                        .map(IePincodePoiMapping::getEmployeeCode)
                                        .filter(Objects::nonNull)
                                        .toList();
                                if (empCodes.isEmpty()) return Collections.emptyList();
                                return userMasterRepository.findByEmployeeCodeIn(empCodes).stream()
                                        .map(UserMaster::getUserId)
                                        .filter(Objects::nonNull)
                                        .toList();
                            }
                    );
                    if (!erEfIes.isEmpty()) {
                        wtErEfIeMap.put(wt.getWorkflowTransitionId(), erEfIes);
                        allTargetUserIds.addAll(erEfIes);
                    }
                }
            }
        }
        
        // Final IEs
        List<Integer> finalIes = finalIeMap.getOrDefault(wt.getWorkflowTransitionId(), Collections.emptyList());
        allTargetUserIds.addAll(finalIes);
    }

    // Pass 2: Bulk fetch UserMaster names for all collected IDs
    Map<Integer, UserMaster> userMap = Collections.emptyMap();
    if (!allTargetUserIds.isEmpty()) {
        userMap = userMasterRepository.findByUserIdIn(new ArrayList<>(allTargetUserIds)).stream()
                .collect(Collectors.toMap(UserMaster::getUserId, Function.identity(), (a, b) -> a));
    }

    // Pass 3: Assemble DTOs
    final Map<Integer, UserMaster> finalUserMap = userMap;

    // Original call date per request (status/action = Created), one bulk query
    Map<String, Date> callCreatedMap = new HashMap<>();
    if (!requestIds.isEmpty()) {
        for (Object[] r : workflowTransitionRepository.findCreatedDatesByRequestIdIn(requestIds)) {
            if (r[0] != null && r[1] != null) callCreatedMap.put((String) r[0], (Date) r[1]);
        }
    }
    Map<String, PendingCallDetails> pendingDetails = loadPendingCallDetails(requestIds);

    return pending.stream()
            .map(wt -> {
                WorkflowTransitionDto dto = mapWorkflow(wt, inspectionMap, finalIeMap, poMap, vendorMap, wtProcessIeMap.get(wt.getWorkflowTransitionId()), wtErEfIeMap.get(wt.getWorkflowTransitionId()), finalUserMap);
                dto.setCallCreatedDate(callCreatedMap.get(wt.getRequestId()));
                applyPendingCallDetails(dto, pendingDetails.get(wt.getRequestId()));
                return dto;
            })
            .collect(Collectors.toList());
}

    /** Holder for IE pending-calls display data (ERC type, qty, UoM, heats/lots). */
    private static class PendingCallDetails {
        String ercType;
        java.math.BigDecimal qty;
        String uom;
        List<String> heats;
        List<String> lots = new ArrayList<>();
    }

    private Map<String, PendingCallDetails> loadPendingCallDetails(List<String> requestIds) {
        Map<String, PendingCallDetails> map = new HashMap<>();
        if (requestIds == null || requestIds.isEmpty()) return map;
        try {
            for (Object[] r : inspectionCallRepository.findErcTypeByIcNumberIn(requestIds)) {
                if (r[0] != null) map.computeIfAbsent((String) r[0], k -> new PendingCallDetails()).ercType = (String) r[1];
            }
            for (Object[] r : inspectionCallRepository.findRmPendingDetailsByIcNumberIn(requestIds)) {
                if (r[0] == null) continue;
                PendingCallDetails d = map.computeIfAbsent((String) r[0], k -> new PendingCallDetails());
                String heats = (String) r[1];
                if (heats != null && !heats.isBlank()) {
                    d.heats = Arrays.stream(heats.split(",")).map(String::trim).filter(x -> !x.isEmpty()).toList();
                }
                if (r[2] != null) {
                    d.qty = (java.math.BigDecimal) r[2];
                    d.uom = r[3] != null ? (String) r[3] : "MT";
                } else if (r[4] != null) {
                    d.qty = java.math.BigDecimal.valueOf(((Number) r[4]).longValue());
                    d.uom = "Nos.";
                }
            }
            List<Object[]> lotRows = new ArrayList<>(inspectionCallRepository.findProcessLotsByIcNumberIn(requestIds));
            lotRows.addAll(inspectionCallRepository.findFinalLotsByIcNumberIn(requestIds));
            for (Object[] r : lotRows) {
                if (r[0] == null) continue;
                PendingCallDetails d = map.computeIfAbsent((String) r[0], k -> new PendingCallDetails());
                String lot = (String) r[1];
                if (lot != null && !lot.isBlank() && !d.lots.contains(lot)) d.lots.add(lot);
                if (r[2] != null) {
                    d.qty = (d.qty == null ? java.math.BigDecimal.ZERO : d.qty).add(java.math.BigDecimal.valueOf(((Number) r[2]).longValue()));
                    d.uom = "Nos.";
                }
            }
        } catch (Exception e) {
            // Display-only data: never block pending calls if this lookup fails
            log.warn("Unable to load pending call details: {}", e.getMessage());
        }
        return map;
    }

    private void applyPendingCallDetails(WorkflowTransitionDto dto, PendingCallDetails d) {
        if (d == null) return;
        dto.setErcType(d.ercType);
        if (d.qty != null) dto.setOfferedQty(d.qty.stripTrailingZeros().toPlainString());
        dto.setUom(d.uom);
        dto.setHeatNumbers(d.heats);
        if (!d.lots.isEmpty()) dto.setLotNumbers(d.lots);
    }

    private WorkflowTransitionDto mapWorkflow(
            WorkflowTransition wt,
            Map<String, InspectionDataDto> inspectionMap,
            Map<Integer, List<Integer>> finalIeMap,
            Map<String, PoHeader> poMap,
            Map<String, VendorMaster> vendorMap,
            List<Integer> preResolvedProcessIes,
            List<Integer> preResolvedErEfIes,
            Map<Integer, UserMaster> userMap
    ) {
        InspectionDataDto i = inspectionMap.get(wt.getRequestId());
        WorkflowTransitionDto dto = new WorkflowTransitionDto();

        if (preResolvedProcessIes != null) {
            dto.setProcessIes(preResolvedProcessIes);
        }

        if (i != null && "Final".equalsIgnoreCase(i.typeOfCall())) {
            dto.setFinalIes(
                    finalIeMap.getOrDefault(
                            wt.getWorkflowTransitionId(),
                            Collections.emptyList()
                    )
            );
        }

        dto.setWorkflowTransitionId(wt.getWorkflowTransitionId());
        dto.setWorkflowId(wt.getWorkflowId());
        dto.setTransitionId(wt.getTransitionId());
        dto.setRequestId(wt.getRequestId());
        dto.setStatus(wt.getStatus());
        dto.setAction(wt.getAction());
        dto.setRemarks(wt.getRemarks());
        dto.setParkReason(wt.getParkReason());
        dto.setCallValue(wt.getCallValue());
        dto.setCreatedBy(formatUserName(wt.getCreatedBy(), userMap));
        dto.setCreatedDate(wt.getCreatedDate());
        dto.setCurrentRole(wt.getCurrentRole());
        dto.setNextRole(wt.getNextRole());
        dto.setAssignedToUser(wt.getAssignedToUser());
        // Resolve IE Names:
        // For ER and EF calls -> if assignedToUser exists use it; otherwise use mapped IEs from ie_pincode_poi_mapping
        // For EP calls -> use process IEs from POI mapping
        Set<Integer> ieIdsToResolve = new LinkedHashSet<>();
        if (wt.getRequestId() != null && wt.getRequestId().startsWith("EP")) {
            if (dto.getProcessIes() != null) {
                ieIdsToResolve.addAll(dto.getProcessIes());
            }
            if (wt.getAssignedToUser() != null) {
                ieIdsToResolve.add(wt.getAssignedToUser());
            }
        } else if (wt.getRequestId() != null && (wt.getRequestId().startsWith("ER") || wt.getRequestId().startsWith("EF"))) {
            if (wt.getAssignedToUser() != null) {
                ieIdsToResolve.add(wt.getAssignedToUser());
            } else if (preResolvedErEfIes != null && !preResolvedErEfIes.isEmpty()) {
                ieIdsToResolve.addAll(preResolvedErEfIes);
            }
        } else {
            if (wt.getAssignedToUser() != null) {
                ieIdsToResolve.add(wt.getAssignedToUser());
            }
        }

        if (!ieIdsToResolve.isEmpty() && userMap != null) {
            String combinedNames = ieIdsToResolve.stream()
                    .map(id -> formatUserName(id, userMap))
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.joining(", "));

            if (!combinedNames.isEmpty()) {
                dto.setAssignedToUserName(combinedNames);
            }
        } else if (wt.getRequestId() != null && (wt.getRequestId().startsWith("ER") || wt.getRequestId().startsWith("EF"))) {
            dto.setAssignedToUserName("Please contact admin to do mapping");
        }
        
        dto.setWorkflowSequence(wt.getWorkflowSequence());
        dto.setModifiedBy(formatUserName(wt.getModifiedBy(), userMap));
        
        String effectiveRio = wt.getRio();
        if (effectiveRio == null || effectiveRio.isBlank()) {
            effectiveRio = workflowTransitionRepository.findRioByCallNoAndStatusCreated(wt.getRequestId());
        }
        dto.setRio(effectiveRio);

        if (i != null) {
            // PO No Formatting: Railway / PoNo / PoSrNo
            PoHeader ph = poMap.get(i.poNo());
            String poNo = i.poNo() != null ? i.poNo() : "";
            String srNo = i.poSerialNo() != null ? i.poSerialNo() : "";

            // Strip redundant PO prefix from serial number
            if (!poNo.isEmpty() && srNo.startsWith(poNo + "/")) {
                srNo = srNo.substring(poNo.length() + 1);
            }

            String formattedPo = (ph != null ? ph.getRlyShortName() : "") + " / " +
                                 poNo + " / " + srNo;
            dto.setPoNo(formattedPo);
            dto.setRawPoNo(i.poNo());
            dto.setIbsCaseNo(ph != null ? ph.getCaseNo() : "");

            // Vendor Name from Master
            VendorMaster vm = vendorMap.get(vendorKey(i.vendorId()));
            dto.setVendorName(vm != null ? vm.getVendorName() : i.vendorId());

            dto.setProductType(i.typeOfCall());
            dto.setDesiredInspectionDate(
                    String.valueOf(i.desiredInspectionDate())
            );

            // Resolving Place of Inspection Address (Consistency with Certificate logic)
            String directPlace = i.placeOfInspection();
            String companyName = i.companyName() != null ? i.companyName() : "";
            String unitAddress = i.unitAddress() != null ? i.unitAddress() : "";
            String constructedAddress = companyName + (unitAddress == null || unitAddress.isBlank() ? "" : ", " + unitAddress);

            if (directPlace != null && !directPlace.isBlank() && !directPlace.toUpperCase().startsWith("POI")) {
                dto.setPlaceOfInspection(directPlace);
            } else {
                dto.setPlaceOfInspection(constructedAddress.isBlank() ? "-" : constructedAddress);
            }

            // Formatting DP Dates (Consistent with UI expectation)
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");
            if (i.deliveryDate() != null) {
                dto.setDpDate(i.deliveryDate().format(formatter));
            }
            if (i.extendedDeliveryDate() != null) {
                dto.setExtDpDate(i.extendedDeliveryDate().format(formatter));
            }
        }

        return dto;
    }

    @Override
    public List<WorkflowTransitionDto> getPendingWorkflowByPoi(
            String roleName,
            String poi) {

        long t1 = System.currentTimeMillis();

        List<WorkflowTransition> pending =
                "IE".equalsIgnoreCase(roleName)
                        ? workflowTransitionRepository
                        .findPendingByRolesAndPoi(
                                poi,
                                List.of("IE", "Process IE"))
                        : workflowTransitionRepository
                        .findPendingByRoleAndPoi(
                                poi,
                                roleName);

        log.info("Workflow query time = {} ms",
                System.currentTimeMillis() - t1);

        if (pending.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> requestIds = pending.stream()
                .map(WorkflowTransition::getRequestId)
                .distinct()
                .toList();

        List<Integer> wtIds = pending.stream()
                .map(WorkflowTransition::getWorkflowTransitionId)
                .toList();

        Map<String, InspectionDataDto> inspectionMap =
                inspectionCallRepository.findLiteByIcNumberIn(requestIds)
                        .stream()
                        .collect(Collectors.toMap(
                                InspectionDataDto::icNumber,
                                Function.identity(),
                                (a, b) -> a
                        ));

        List<String> poNos = inspectionMap.values().stream()
                .map(InspectionDataDto::poNo)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, PoHeader> poMap =
                poHeaderRepository.findByPoNoIn(poNos)
                        .stream()
                        .collect(Collectors.toMap(
                                PoHeader::getPoNo,
                                Function.identity(),
                                (a, b) -> a
                        ));

        List<String> vendorCodes = inspectionMap.values().stream()
                .map(InspectionDataDto::vendorId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, VendorMaster> vendorMap =
                vendorMasterRepository.findByVendorCodeIn(withVendorCodeVariants(vendorCodes))
                        .stream()
                        .collect(Collectors.toMap(
                                v -> vendorKey(v.getVendorCode()),
                                Function.identity(),
                                (a, b) -> a
                        ));

        Map<Integer, List<Integer>> finalIeMap =
                finalIeMappingRepository.findByWorkflowTransitionIdIn(wtIds)
                        .stream()
                        .collect(Collectors.groupingBy(
                                FinalIeMapping::getWorkflowTransitionId,
                                Collectors.mapping(
                                        FinalIeMapping::getIeUserId,
                                        Collectors.toList()
                                )
                        ));

        Set<Integer> allTargetUserIds = new HashSet<>();
        Map<Integer, List<Integer>> wtProcessIeMap = new HashMap<>();
        Map<Integer, List<Integer>> wtErEfIeMap = new HashMap<>();
        Map<String, List<Integer>> localPoiIeCache = new HashMap<>();
        Map<String, List<Integer>> localErEfPoiIeCache = new HashMap<>();

        for (WorkflowTransition wt : pending) {

            if (wt.getAssignedToUser() != null) {
                allTargetUserIds.add(wt.getAssignedToUser());
            }

            if (wt.getRequestId() != null && wt.getRequestId().startsWith("EP")) {
                Integer processIe = wt.getProcessIeUserId();
                InspectionDataDto i = inspectionMap.get(wt.getRequestId());
                if (i != null) {
                    String callPoi = i.placeOfInspection();
                    String cacheKey = processIe + "_" + callPoi;
                    List<Integer> ieUsers = localPoiIeCache.computeIfAbsent(
                            cacheKey,
                            k -> getIeUsersByProcessIeAndPlaceOfInsp(processIe, callPoi)
                    );
                    List<Integer> finalIeUsers = new ArrayList<>(ieUsers);
                    if (processIe != null) {
                        finalIeUsers.add(processIe);
                    }
                    wtProcessIeMap.put(wt.getWorkflowTransitionId(), finalIeUsers);
                    allTargetUserIds.addAll(finalIeUsers);
                }
            } else if (wt.getRequestId() != null && (wt.getRequestId().startsWith("ER") || wt.getRequestId().startsWith("EF"))) {
                if (wt.getAssignedToUser() == null) {
                    InspectionDataDto i = inspectionMap.get(wt.getRequestId());
                    if (i != null && i.placeOfInspection() != null && !i.placeOfInspection().isBlank()) {
                        String callPoi = i.placeOfInspection();
                        List<Integer> erEfIes = localErEfPoiIeCache.computeIfAbsent(
                                callPoi,
                                k -> {
                                    List<IePincodePoiMapping> mappings = iePincodePoiMappingRepository.findByPoiCode(k);
                                    if (mappings == null || mappings.isEmpty()) {
                                        return Collections.emptyList();
                                    }
                                    List<String> empCodes = mappings.stream()
                                            .map(IePincodePoiMapping::getEmployeeCode)
                                            .filter(Objects::nonNull)
                                            .toList();
                                    if (empCodes.isEmpty()) return Collections.emptyList();
                                    return userMasterRepository.findByEmployeeCodeIn(empCodes).stream()
                                            .map(UserMaster::getUserId)
                                            .filter(Objects::nonNull)
                                            .toList();
                                }
                        );
                        if (!erEfIes.isEmpty()) {
                            wtErEfIeMap.put(wt.getWorkflowTransitionId(), erEfIes);
                            allTargetUserIds.addAll(erEfIes);
                        }
                    }
                }
            }

            List<Integer> finalIes =
                    finalIeMap.getOrDefault(
                            wt.getWorkflowTransitionId(),
                            Collections.emptyList());

            allTargetUserIds.addAll(finalIes);
        }

        Map<Integer, UserMaster> userMap = Collections.emptyMap();

        if (!allTargetUserIds.isEmpty()) {
            userMap =
                    userMasterRepository.findByUserIdIn(
                                    new ArrayList<>(allTargetUserIds))
                            .stream()
                            .collect(Collectors.toMap(
                                    UserMaster::getUserId,
                                    Function.identity(),
                                    (a, b) -> a
                            ));
        }

        final Map<Integer, UserMaster> finalUserMap = userMap;

        return pending.stream()
                .map(wt -> mapWorkflow(
                        wt,
                        inspectionMap,
                        finalIeMap,
                        poMap,
                        vendorMap,
                        wtProcessIeMap.get(
                                wt.getWorkflowTransitionId()),
                        wtErEfIeMap.get(
                                wt.getWorkflowTransitionId()),
                        finalUserMap))
                .collect(Collectors.toList());
    }



    @Override
    public List<WorkflowTransitionDto> allPendingQtyEditTransitions(String roleName) {

        List<WorkflowTransition> pendingQty =
                workflowTransitionRepository.findPendingQtyEditByRole(roleName);

        return pendingQty.stream()
                .sorted(Comparator.comparing(WorkflowTransition::getRequestId)
                        .thenComparing(WorkflowTransition::getCreatedDate))
                .map(this::mapWorkflowTransition)
                .collect(Collectors.toList());
    }




//    private Integer getProcessIeUserFromCluster(String pincode) {
//
//        // 1. Find cluster
//        PincodeCluster cluster = pincodeClusterRepository.findByPincode(pincode)
//                .orElseThrow(() -> new BusinessException(
//                        new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
//                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
//                                AppConstant.ERROR_TYPE_VALIDATION,
//                                "Cluster not found for pincode: " + pincode)
//                ));
//
//        // 2. Find Process IE mapped to that cluster
//        ProcessIeMaster process = processIeMasterRepository
//                .findByClusterName(cluster.getClusterName())
//                .orElseThrow(() -> new BusinessException(
//                        new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
//                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
//                                AppConstant.ERROR_TYPE_VALIDATION,
//                                "No Process IE found for cluster: " + cluster.getClusterName())
//                ));
//
//        return process.getProcessIeUserId();
//    }
/*
    private Integer getProcessIeUserFromPoi(String poiCode) {

        //  Find all IEs for the POI
        List<IePoiMapping> poiMappings = iePoiMappingRepository
                .findAllByPoiCode(poiCode);

        if (poiMappings.isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "No IE found for POI: " + poiCode
                    )
            );
        }

        System.out.println(poiMappings);

        //  Pick Process IE from mapped IEs (first match)
        for (IePoiMapping poiMap : poiMappings) {

            Optional<ProcessIeUsers> processIeOpt =
                    processIeUsersRepository.findByIeUserId(poiMap.getIeUserId());


            if (processIeOpt.isPresent()) {
                return processIeOpt.get().getProcessUserId().intValue();
            }
        }

        //  No Process IE found
        throw new BusinessException(
                new ErrorDetails(
                        AppConstant.ERROR_CODE_RESOURCE,
                        AppConstant.ERROR_TYPE_CODE_RESOURCE,
                        AppConstant.ERROR_TYPE_VALIDATION,
                        "No Process IE mapped for POI: " + poiCode
                )
        );
    }
*/
/*
private Integer getProcessIeUserFromPoi(String poiCode, Integer processIe) {

    // 1. Get latest IE mapped to POI
    IePoiMapping latestPoiIe =
            iePoiMappingRepository
                    .findTopByPoiCodeOrderByCreatedDateDesc(poiCode)
                    .orElseThrow(() -> new BusinessException(
                            new ErrorDetails(
                                    AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "No IE found for POI: " + poiCode
                            )
                    ));
    ProcessIeUsers latestProcessIe =null;
    if(processIe!=0){
        return processIe;
    }else {

        // 2. Get latest Process IE for that IE
       latestProcessIe =
                processIeUsersRepository
                        .findTopByIeUserIdOrderByCreatedDateDesc(
                                latestPoiIe.getIeUserId()
                        )
                        .orElseThrow(() -> new BusinessException(
                                new ErrorDetails(
                                        AppConstant.ERROR_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "No Process IE mapped for IE: " + latestPoiIe.getIeUserId()
                                )
                        ));
    }

    // 3. Return Process User ID
    return latestProcessIe.getProcessUserId().intValue();
}
*/



    @Override
    public List<WorkflowTransitionDto> workflowTransitionHistory(String requestId) {
        log.info("🔍 Fetching Workflow Transition History for Request: {}", requestId);
        List<WorkflowTransition> workflowTransitionList = workflowTransitionRepository.findByRequestId(requestId);
        
        if (workflowTransitionList == null || workflowTransitionList.isEmpty()) {
            return Collections.emptyList();
        }

        // 1. Collect all unique user IDs that need resolution
        Set<Integer> userIds = new HashSet<>();
        for (WorkflowTransition wt : workflowTransitionList) {
            if (wt.getCreatedBy() != null) userIds.add(wt.getCreatedBy());
            if (wt.getModifiedBy() != null) userIds.add(wt.getModifiedBy());
            if (wt.getAssignedToUser() != null) userIds.add(wt.getAssignedToUser());
        }

        // 2. Bulk fetch UserMasters
        Map<Integer, UserMaster> userMap = Collections.emptyMap();
        if (!userIds.isEmpty()) {
            userMap = userMasterRepository.findByUserIdIn(new ArrayList<>(userIds)).stream()
                    .collect(Collectors.toMap(UserMaster::getUserId, Function.identity(), (a, b) -> a));
        }

        // 3. Prepare other bulk data for mapping
        List<Integer> wtIds = workflowTransitionList.stream()
                .map(WorkflowTransition::getWorkflowTransitionId)
                .collect(Collectors.toList());

        Map<Integer, List<Integer>> finalIeMap = finalIeMappingRepository.findByWorkflowTransitionIdIn(wtIds)
                .stream()
                .collect(Collectors.groupingBy(
                        FinalIeMapping::getWorkflowTransitionId,
                        Collectors.mapping(FinalIeMapping::getIeUserId, Collectors.toList())
                ));

        // 4. Assemble DTOs
        final Map<Integer, UserMaster> finalUserMap = userMap;
        return workflowTransitionList.stream()
                .sorted(Comparator.comparing(WorkflowTransition::getWorkflowSequence, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(WorkflowTransition::getWorkflowTransitionId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(wt -> {
                    WorkflowTransitionDto dto = mapWorkflowTransition(wt);
                    // Resolve names using the fetched userMap
                    dto.setCreatedBy(formatUserName(wt.getCreatedBy(), finalUserMap));
                    dto.setModifiedBy(formatUserName(wt.getModifiedBy(), finalUserMap));
                    return dto;
                })
                .collect(Collectors.toList());
    }


    private WorkflowTransitionDto requestQtyEdit(WorkflowTransition current, TransitionActionReqDto req) {


        // Vendor can request only before inspection initiation
        WorkflowTransition initiated = workflowTransitionRepository
                .findTopByRequestIdAndStatus(current.getRequestId(), "INITIATE_INSPECTION");

        if (initiated != null) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.INVALID_WORKFLOW_TRANSITION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Inspection already initiated. Quantity edit not allowed."));
        }

        // Must be after CALL_REGISTERED
        WorkflowTransition callReg = workflowTransitionRepository
                .findTopByRequestIdAndStatus(current.getRequestId(), "CALL_REGISTERED");

        if (callReg == null) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.INVALID_WORKFLOW_TRANSITION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Call must be registered before requesting qty edit."));
        }

        // Cutoff date logic
       WorkflowTransition schedule = workflowTransitionRepository
                .findTopByRequestIdAndStatus(current.getRequestId(), "IE_SCHEDULED");

       // Date inspectionDate = 08-12-2025;
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MM-yyyy");

// Parse LocalDate
        LocalDate inspectionLocalDate = LocalDate.parse("10-12-2025", formatter);

// Convert LocalDate → Date
        Date inspectionDate = Date.from(inspectionLocalDate.atStartOfDay(ZoneId.systemDefault()).toInstant());

        if (schedule != null) {

            Calendar cal = Calendar.getInstance();
            cal.setTime(inspectionDate);
            cal.add(Calendar.DAY_OF_MONTH, -1);  // 1 day before inspection

            if (new Date().after(cal.getTime())) {
                throw new BusinessException(
                        new ErrorDetails(AppConstant.INVALID_WORKFLOW_TRANSITION,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Quantity edit request not allowed after schedule cutoff date.")
                );
            }
        }


        // Forward to CM
        TransitionMaster t = transitionMasterRepository
                .findByTransitionName("REQUEST_QTY_EDIT");

        WorkflowTransition next = createNextTransition(
                current,
                t,
                "QTY_EDIT_REQUESTED",
                req.getRemarks(),
                req
        );

        // Assign CM of this IE's cluster
       // Integer cmUserId = getCmUserFromIeUser(callReg.getAssignedToUser());
        Optional<UserMaster> um = userMasterRepository.findByUserId(callReg.getAssignedToUser());

        Integer cmUserId =null;
        if(um.isPresent()){
            UserMaster u = um.get();
           cmUserId =  getCmUserFromIeEmployeeCode(u.getEmployeeCode());
        }


        next.setAssignedToUser(cmUserId);

        workflowTransitionRepository.save(next);
        return mapWorkflowTransition(next);
    }


    private WorkflowTransitionDto cmQtyDecision(WorkflowTransition current, TransitionActionReqDto req) {

        TransitionMaster nextT = resolveConditionalTransition(current, req);

        if (nextT == null) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.INVALID_WORKFLOW_TRANSITION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "No valid qty edit decision path."));
        }

        WorkflowTransition initiated = workflowTransitionRepository
                .findTopByRequestIdAndStatus(current.getRequestId(), "INITIATE_INSPECTION");

        if (initiated != null) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.INVALID_WORKFLOW_TRANSITION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,"Inspection initiated. CM cannot approve or reject now."));
        }


        WorkflowTransition next = createNextTransition(
                current,
                nextT,
                req.getCmDecision().equalsIgnoreCase("APPROVED") ?
                        "QTY_APPROVED" :
                        "QTY_REJECTED",
                req.getRemarks(),
                req
        );

        // Return back to vendor
        next.setAssignedToUser(current.getCreatedBy());

        workflowTransitionRepository.save(next);
        return mapWorkflowTransition(next);
    }


    @Override
    public List<WorkflowTransitionDto> allBlockedWorkflowTransitions() {

        List<WorkflowTransition> blocked =
                workflowTransitionRepository.findBlockedTransitions();

        return blocked.stream()
                .sorted(Comparator.comparing(WorkflowTransition::getRequestId)
                        .thenComparing(WorkflowTransition::getCreatedDate))
                .map(this::mapWorkflowTransition)
                .collect(Collectors.toList());
    }


    @Override
    public WorkflowDto workflowByWorkflowName(String workflowName) {
        WorkflowDto workflowDto = null;

        if (Objects.nonNull(workflowName)) {
            WorkflowMaster workflowMaster = workflowMasterRepository.findByWorkflowName(workflowName);
            if (Objects.nonNull(workflowMaster)) {
                workflowDto = new WorkflowDto();
                workflowDto.setWorkflowId(workflowMaster.getWorkflowId());
                workflowDto.setWorkflowName(workflowMaster.getWorkflowName());
                workflowDto.setCreatedBy(workflowMaster.getCreatedBy());
                workflowDto.setCreatedDate(workflowMaster.getCreatedDate());
            } else {
                throw new InvalidInputException(new ErrorDetails(AppConstant.WORKFLOW_NOT_FOUND, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_VALIDATION, "Workflow not found."));
            }
        } else {
            throw new InvalidInputException(new ErrorDetails(AppConstant.USER_INVALID_INPUT, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                    AppConstant.ERROR_TYPE_VALIDATION, "Invalid input."));
        }

        return workflowDto;
    }

    @Override
    public List<TransitionDto> transitionsByWorkflowId(Integer workflowId) {

        List<TransitionDto> transitionDtoList = new ArrayList<>();
        List<TransitionMaster> transitionMasterList = transitionMasterRepository.findByWorkflowId(workflowId);

        if (Objects.nonNull(transitionMasterList) && !transitionMasterList.isEmpty()) {
            transitionDtoList = transitionMasterList.stream().map(transitionMaster -> {
                TransitionDto transitionDto = new TransitionDto();
                transitionDto.setWorkflowId(transitionMaster.getWorkflowId());
                transitionDto.setTransitionId(transitionMaster.getTransitionId());
                transitionDto.setCreatedDate(transitionMaster.getCreatedDate());
                transitionDto.setTransitionOrder(transitionMaster.getTransitionOrder());
                transitionDto.setConditionId(transitionMaster.getConditionId());
                transitionDto.setCurrentRoleId(transitionMaster.getCurrentRoleId());
                transitionDto.setNextRoleId(transitionMaster.getNextRoleId());

                transitionDto.setTransitionName(transitionMaster.getTransitionName());
                transitionDto.setWorkflowName(workflowNameById(transitionMaster.getWorkflowId()));
                transitionDto.setCurrentRoleName(roleNameById(transitionMaster.getCurrentRoleId()));
                transitionDto.setNextRoleName(roleNameById(transitionMaster.getNextRoleId()));

                return transitionDto;
            }).collect(Collectors.toList());
        } else {
            throw new InvalidInputException(new ErrorDetails(AppConstant.WORKFLOW_NOT_FOUND, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                    AppConstant.ERROR_TYPE_VALIDATION, "Workflow not found."));
        }
        return transitionDtoList;
    }



    private String workflowNameById(Integer workflowId) {
        if (Objects.nonNull(workflowId)) {
            return workflowMasterRepository.findById(workflowId).orElse(new WorkflowMaster()).getWorkflowName();
        } else {
            return null;
        }
    }

    private void assignRescheduleUser(WorkflowTransition next, WorkflowTransition current, TransitionActionReqDto req) {

        String action = req.getAction();

        if (action.equalsIgnoreCase("IE_REQUEST_RESCHEDULE")) {
          //  next.setAssignedToUser(getCmUserFromIeUser(req.getActionBy()));
            Optional<UserMaster> um = userMasterRepository.findByUserId(req.getActionBy());

            Integer cmUserId;
            if(um.isPresent()){
                UserMaster u = um.get();
                cmUserId =  getCmUserFromIeEmployeeCode(u.getEmployeeCode());
            }
        }
        else if (action.equalsIgnoreCase("CM_FORWARD_TO_SBU_HEAD")) {
            next.setAssignedToUser(getSbuHeadUser(req.getPincode()));
        }
        else if (action.contains("APPROVE") || action.contains("REJECT")) {
            next.setAssignedToUser(current.getCreatedBy());
        }
    }
    private Integer getSbuHeadUser(String pincode) {

        // Get the latest workflow transaction (for clusterName)
      Optional<PincodeCluster> cluster = pincodeClusterRepository.findByPincode(pincode);
        if (cluster == null) {
            throw new BusinessException(
                    new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "No workflow history found for requestId: " + pincode)
            );
        }

        //Get cluster details
        RegionCluster regionCluster =
                regionClusterRepository.findByClusterName(cluster.get().getClusterName())
                        .orElseThrow(() -> new BusinessException(
                                new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "Cluster not found: " + cluster.get().getClusterName())
                        ));

        String regionName = regionCluster.getRegionName();

        // Fetch SBU Head for that region
        RegionSbuHead sbu =
                regionSbuHeadRepository.findByRegionName(regionName)
                        .orElseThrow(() -> new BusinessException(
                                new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "No SBU Head defined for region: " + regionName)
                        ));

        return sbu.getSbuHeadUserId();
    }


    @Override
    public List<IcWorkflowTransitionDto> getInspectionCompletedByModifiedUser(Integer modifiedBy) {
        List<WorkflowTransition> entities = workflowTransitionRepository
                .findCompletedByUserRule(Long.valueOf(modifiedBy));

        if (entities.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> requestIds = entities.stream()
                .map(WorkflowTransition::getRequestId)
                .distinct()
                .toList();

        Map<String, InspectionDataDto> icMap = inspectionCallRepository.findLiteByIcNumberIn(requestIds).stream()
                .collect(Collectors.toMap(InspectionDataDto::icNumber, Function.identity(), (a, b) -> a));

        // Fallback: for requestIds not found by the JOIN query (e.g. diversion calls whose PO serial format differs)
        List<String> missingIds = requestIds.stream().filter(id -> !icMap.containsKey(id)).toList();
        Map<String, InspectionCall> fallbackIcMap = missingIds.isEmpty() ? Collections.emptyMap() :
                inspectionCallRepository.findByIcNumberIn(missingIds).stream()
                        .collect(Collectors.toMap(InspectionCall::getIcNumber, Function.identity(), (a, b) -> a));

        List<String> poNos = icMap.values().stream()
                .map(InspectionDataDto::poNo)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, PoHeader> poMap = poHeaderRepository.findByPoNoIn(poNos).stream()
                .collect(Collectors.toMap(PoHeader::getPoNo, Function.identity(), (a, b) -> a));

        List<String> vendorCodes = icMap.values().stream()
                .map(InspectionDataDto::vendorId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, VendorMaster> vendorMap = vendorMasterRepository.findByVendorCodeIn(withVendorCodeVariants(vendorCodes)).stream()
                .collect(Collectors.toMap(v -> vendorKey(v.getVendorCode()), Function.identity(), (a, b) -> a));

        List<String> poiCodes = icMap.values().stream()
                .map(InspectionDataDto::placeOfInspection)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, PincodePoIMapping> poiMap = pincodePoIMappingRepository.findByPoiCodeIn(poiCodes).stream()
                .collect(Collectors.toMap(PincodePoIMapping::getPoiCode, Function.identity(), (a, b) -> a));

        List<String> pinCodes = poiMap.values().stream()
                .map(PincodePoIMapping::getPinCode)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        List<IEFieldsMapping> allIeMappings = ieFieldsMappingRepository.findByPinCodeInAndProduct(pinCodes, "ERC");

        // Optimize: Group IE mappings by PinCode for faster lookup
        Map<String, List<IEFieldsMapping>> ieGroupedByPin = allIeMappings.stream()
                .collect(Collectors.groupingBy(IEFieldsMapping::getPinCode));

        return entities.stream().map(wt -> {
            IcWorkflowTransitionDto dto = new IcWorkflowTransitionDto();
            dto.setWorkflowTransitionId(wt.getWorkflowTransitionId());
            dto.setWorkflowId(wt.getWorkflowId());
            dto.setTransitionId(wt.getTransitionId());
            dto.setRequestId(wt.getRequestId());
            dto.setCurrentRole(wt.getCurrentRole());
            dto.setNextRole(wt.getNextRole());
            dto.setCurrentRoleName(wt.getCurrentRoleName());
            dto.setNextRoleName(wt.getNextRoleName());
            dto.setStatus(wt.getStatus());
            dto.setAction(wt.getAction());
            dto.setRemarks(wt.getRemarks());
            dto.setCreatedBy(wt.getCreatedBy());
            dto.setModifiedBy(wt.getModifiedBy());
            dto.setAssignedToUser(wt.getAssignedToUser());
            dto.setJobStatus(wt.getJobStatus());
            dto.setProcessIeUserId(wt.getProcessIeUserId());
            dto.setCreatedDate(wt.getCreatedDate());
            dto.setWorkflowSequence(wt.getWorkflowSequence());
            Optional<InspectionCall> ica = inspectionCallRepository.findByIcNumber(wt.getRequestId());

            InspectionCall i =null;
            if(ica.isPresent()){
                i = ica.get();
            }
            if(wt.getRequestId() != null && wt.getRequestId().startsWith("EP")){

                Integer processIe = wt.getProcessIeUserId();
                String poi = i != null ? i.getPlaceOfInspection() : null;

                List<Integer> ieUsers = null;
                if (poi != null) {
                    try {
                        ieUsers = getIeUsersByProcessIeAndPlaceOfInsp(processIe, poi);
                    } catch (Exception e) {
                        log.warn("Could not find process IE mapping for POI {}: {}", poi, e.getMessage());
                    }
                }

                if (ieUsers == null || ieUsers.isEmpty()) {
                    ieUsers = (processIe != null) ? Collections.singletonList(processIe) : Collections.emptyList();
                }
                dto.setProcessIes(ieUsers);
            } else if (wt.getProcessIeUserId() != null) {
                // Diversion Process calls (non-EP prefix): directly assigned IE — populate processIes
                dto.setProcessIes(Collections.singletonList(wt.getProcessIeUserId()));
            }

            if (i != null && "Final".equalsIgnoreCase(i.getTypeOfCall())) {

                List<FinalIeMapping> mappings =
                        finalIeMappingRepository
                                .findByWorkflowTransitionId(wt.getWorkflowTransitionId());

                List<Integer> finalIes = mappings.stream()
                        .map(FinalIeMapping::getIeUserId)
                        .collect(Collectors.toList());

                dto.setFinalIes(finalIes);
            }
            InspectionDataDto ic = icMap.get(wt.getRequestId());
            if (ic != null) {
                // PO No Formatting: Railway / PoNo / PoSrNo
                PoHeader ph = poMap.get(ic.poNo());
                String poNo = ic.poNo() != null ? ic.poNo() : "";
                String srNo = ic.poSerialNo() != null ? ic.poSerialNo() : "";

                // Strip redundant PO prefix from serial number (e.g., "123/001" -> "001")
                if (!poNo.isEmpty() && srNo.startsWith(poNo + "/")) {
                    srNo = srNo.substring(poNo.length() + 1);
                }

                String formattedPo = (ph != null ? ph.getRlyShortName() : "") + " / " +
                                     poNo + " / " + srNo;
                dto.setPoNo(formattedPo);
                dto.setIbsCaseNo(ph != null ? ph.getCaseNo() : "");

                // Vendor Name from Master
                VendorMaster vm = vendorMap.get(vendorKey(ic.vendorId()));
                dto.setVendorName(vm != null ? vm.getVendorName() : ic.vendorId());

                dto.setProductType("ERC-" + ic.typeOfCall());
                dto.setStage(ic.typeOfCall());

                // IE Mapping (RIO)
                PincodePoIMapping poi = poiMap.get(ic.placeOfInspection());
                if (poi != null) {
                    final String pin = poi.getPinCode();
                    final String stageCode = ic.typeOfCall().equalsIgnoreCase("Raw Material") ? "R" :
                                       ic.typeOfCall().equalsIgnoreCase("Process") ? "P" : "F";

                    List<IEFieldsMapping> pinMappings = ieGroupedByPin.get(pin);
                    if (pinMappings != null) {
                        Optional<IEFieldsMapping> mapping = pinMappings.stream()
                                .filter(m -> m.getStage().equals(stageCode) || m.getStage().contains(stageCode))
                                .findFirst();
                        mapping.ifPresent(m -> dto.setRio(m.getRio()));
                    }
                }
            } else {
                // Fallback for calls not found by INNER JOIN (e.g. diversion calls)
                InspectionCall fb = fallbackIcMap.get(wt.getRequestId());
                if (fb != null) {
                    PoHeader ph = fb.getPoNo() != null ? poHeaderRepository.findByPoNo(fb.getPoNo()).orElse(null) : null;
                    String poNo = fb.getPoNo() != null ? fb.getPoNo() : "";
                    String srNo = fb.getPoSerialNo() != null ? fb.getPoSerialNo() : "";
                    if (!poNo.isEmpty() && srNo.startsWith(poNo + "/")) {
                        srNo = srNo.substring(poNo.length() + 1);
                    }
                    dto.setPoNo((ph != null ? ph.getRlyShortName() : "") + " / " + poNo + " / " + srNo);
                    dto.setIbsCaseNo(ph != null ? ph.getCaseNo() : "");
                    if (fb.getVendorId() != null) {
                        VendorMaster vm = vendorMasterRepository.findByVendorCode(fb.getVendorId()).orElse(null);
                        dto.setVendorName(vm != null ? vm.getVendorName() : fb.getVendorId());
                    }
                    if (fb.getTypeOfCall() != null) {
                        dto.setProductType("ERC-" + fb.getTypeOfCall());
                        dto.setStage(fb.getTypeOfCall());
                    }
                    if (wt.getRio() != null && !wt.getRio().isBlank()) {
                        dto.setRio(wt.getRio());
                    } else if (fb.getSourceIcNo() != null && fb.getSourceIcNo().contains("/")) {
                        String prefix = fb.getSourceIcNo().split("/")[0].trim().toUpperCase();
                        dto.setRio(!prefix.isEmpty() ? prefix : "ERIO");
                    } else {
                        dto.setRio("ERIO");
                    }
                }
            }

            return dto;
        }).toList();
    }

    @Override
    public List<IcWorkflowTransitionDto> getSignedInspectionByModifiedUser(Integer modifiedBy) {
        List<WorkflowTransition> entities = workflowTransitionRepository
                .findSignedByUserRule(Long.valueOf(modifiedBy));

        if (entities.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> requestIds = entities.stream()
                .map(WorkflowTransition::getRequestId)
                .distinct()
                .toList();

        Map<String, InspectionDataDto> icMap = inspectionCallRepository.findLiteByIcNumberIn(requestIds).stream()
                .collect(Collectors.toMap(InspectionDataDto::icNumber, Function.identity(), (a, b) -> a));

        List<String> missingRequestIds = requestIds.stream().filter(id -> !icMap.containsKey(id)).toList();
        Map<String, InspectionCall> fallbackIcMap = missingRequestIds.isEmpty() ? Collections.emptyMap() :
                inspectionCallRepository.findByIcNumberIn(missingRequestIds).stream()
                        .collect(Collectors.toMap(InspectionCall::getIcNumber, Function.identity(), (a, b) -> a));

        List<String> poNos = icMap.values().stream()
                .map(InspectionDataDto::poNo)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, PoHeader> poMap = poHeaderRepository.findByPoNoIn(poNos).stream()
                .collect(Collectors.toMap(PoHeader::getPoNo, Function.identity(), (a, b) -> a));

        List<String> vendorCodes = icMap.values().stream()
                .map(InspectionDataDto::vendorId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, VendorMaster> vendorMap = vendorMasterRepository.findByVendorCodeIn(withVendorCodeVariants(vendorCodes)).stream()
                .collect(Collectors.toMap(v -> vendorKey(v.getVendorCode()), Function.identity(), (a, b) -> a));

        List<String> poiCodes = icMap.values().stream()
                .map(InspectionDataDto::placeOfInspection)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, PincodePoIMapping> poiMap = pincodePoIMappingRepository.findByPoiCodeIn(poiCodes).stream()
                .collect(Collectors.toMap(PincodePoIMapping::getPoiCode, Function.identity(), (a, b) -> a));

        List<String> pinCodes = poiMap.values().stream()
                .map(PincodePoIMapping::getPinCode)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        List<IEFieldsMapping> allIeMappings = ieFieldsMappingRepository.findByPinCodeInAndProduct(pinCodes, "ERC");

        // Optimize: Group IE mappings by PinCode for faster lookup
        Map<String, List<IEFieldsMapping>> ieGroupedByPin = allIeMappings.stream()
                .collect(Collectors.groupingBy(IEFieldsMapping::getPinCode));

        return entities.stream().map(wt -> {
            IcWorkflowTransitionDto dto = new IcWorkflowTransitionDto();
            dto.setWorkflowTransitionId(wt.getWorkflowTransitionId());
            dto.setWorkflowId(wt.getWorkflowId());
            dto.setTransitionId(wt.getTransitionId());
            dto.setRequestId(wt.getRequestId());
            dto.setCurrentRole(wt.getCurrentRole());
            dto.setNextRole(wt.getNextRole());
            dto.setCurrentRoleName(wt.getCurrentRoleName());
            dto.setNextRoleName(wt.getNextRoleName());
            dto.setStatus(wt.getStatus());
            dto.setAction(wt.getAction());
            dto.setRemarks(wt.getRemarks());
            dto.setCreatedBy(wt.getCreatedBy());
            dto.setModifiedBy(wt.getModifiedBy());
            dto.setAssignedToUser(wt.getAssignedToUser());
            dto.setJobStatus(wt.getJobStatus());
            dto.setProcessIeUserId(wt.getProcessIeUserId());
            dto.setCreatedDate(wt.getCreatedDate());
            dto.setWorkflowSequence(wt.getWorkflowSequence());
            dto.setRio(wt.getRio());

            InspectionDataDto ic = icMap.get(wt.getRequestId());
            if (ic != null) {
                // PO No Formatting: Railway / PoNo / PoSrNo
                PoHeader ph = poMap.get(ic.poNo());
                String poNo = ic.poNo() != null ? ic.poNo() : "";
                String srNo = ic.poSerialNo() != null ? ic.poSerialNo() : "";

                // Strip redundant PO prefix from serial number (e.g., "123/001" -> "001")
                if (!poNo.isEmpty() && srNo.startsWith(poNo + "/")) {
                    srNo = srNo.substring(poNo.length() + 1);
                }

                String formattedPo = (ph != null ? ph.getRlyShortName() : "") + " / " +
                                     poNo + " / " + srNo;
                dto.setPoNo(formattedPo);
                dto.setIbsCaseNo(ph != null ? ph.getCaseNo() : "");

                // Vendor Name from Master
                VendorMaster vm = vendorMap.get(vendorKey(ic.vendorId()));
                dto.setVendorName(vm != null ? vm.getVendorName() : ic.vendorId());

                dto.setProductType("ERC-" + ic.typeOfCall());
                dto.setStage(ic.typeOfCall());

                // IE Mapping (RIO)
                PincodePoIMapping poi = poiMap.get(ic.placeOfInspection());
                if (poi != null) {
                    final String pin = poi.getPinCode();
                    final String stageCode = ic.typeOfCall().equalsIgnoreCase("Raw Material") ? "R" :
                                       ic.typeOfCall().equalsIgnoreCase("Process") ? "P" : "F";

                    List<IEFieldsMapping> pinMappings = ieGroupedByPin.get(pin);
                    if (pinMappings != null) {
                        Optional<IEFieldsMapping> mapping = pinMappings.stream()
                                .filter(m -> m.getStage().equals(stageCode) || m.getStage().contains(stageCode))
                                .findFirst();
                        mapping.ifPresent(m -> dto.setRio(m.getRio()));
                    }
                }
            } else {
                InspectionCall fallbackIc = fallbackIcMap.get(wt.getRequestId());
                if (fallbackIc != null) {
                    dto.setPoNo(fallbackIc.getPoNo());
                    dto.setVendorName(fallbackIc.getCompanyName() != null ? fallbackIc.getCompanyName() : fallbackIc.getVendorId());
                    String type = fallbackIc.getTypeOfCall();
                    dto.setProductType(type != null ? (type.startsWith("ERC-") ? type : "ERC-" + type) : "ERC-Raw Material");
                    dto.setStage(type);
                }
            }

            return dto;
        }).toList();
    }

    @Override
    public List<IcWorkflowTransitionDto> getClosedInspectionByModifiedUser(Integer modifiedBy) {
        List<WorkflowTransition> entities = workflowTransitionRepository
                .findClosedByUserRule(Long.valueOf(modifiedBy));

        if (entities.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> requestIds = entities.stream()
                .map(WorkflowTransition::getRequestId)
                .distinct()
                .toList();

        // 1. Batch fetch lite ICs
        Map<String, InspectionDataDto> icMap = inspectionCallRepository.findLiteByIcNumberIn(requestIds).stream()
                .collect(Collectors.toMap(InspectionDataDto::icNumber, Function.identity(), (a, b) -> a));

        List<String> missingRequestIds = requestIds.stream().filter(id -> !icMap.containsKey(id)).toList();
        Map<String, InspectionCall> fallbackIcMap = missingRequestIds.isEmpty() ? Collections.emptyMap() :
                inspectionCallRepository.findByIcNumberIn(missingRequestIds).stream()
                        .collect(Collectors.toMap(InspectionCall::getIcNumber, Function.identity(), (a, b) -> a));

        // 2. Batch fetch POs
        List<String> poNos = icMap.values().stream()
                .map(InspectionDataDto::poNo)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, PoHeader> poMap = poHeaderRepository.findByPoNoIn(poNos).stream()
                .collect(Collectors.toMap(PoHeader::getPoNo, Function.identity(), (a, b) -> a));

        // 3. Batch fetch Vendors
        List<String> vendorCodes = icMap.values().stream()
                .map(InspectionDataDto::vendorId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, VendorMaster> vendorMap = vendorMasterRepository.findByVendorCodeIn(withVendorCodeVariants(vendorCodes)).stream()
                .collect(Collectors.toMap(v -> vendorKey(v.getVendorCode()), Function.identity(), (a, b) -> a));

        // 4. Batch fetch POIs & IE mappings
        List<String> poiCodes = icMap.values().stream()
                .map(InspectionDataDto::placeOfInspection)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, PincodePoIMapping> poiMap = pincodePoIMappingRepository.findByPoiCodeIn(poiCodes).stream()
                .collect(Collectors.toMap(PincodePoIMapping::getPoiCode, Function.identity(), (a, b) -> a));

        List<String> pinCodes = poiMap.values().stream()
                .map(PincodePoIMapping::getPinCode)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        List<IEFieldsMapping> allIeMappings = ieFieldsMappingRepository.findByPinCodeInAndProduct(pinCodes, "ERC");
        Map<String, List<IEFieldsMapping>> ieGroupedByPin = allIeMappings.stream()
                .collect(Collectors.groupingBy(IEFieldsMapping::getPinCode));

        // 5. Batch fetch IBS Registration status (Zero N+1)
        Map<String, String> ibsStatusMap = new HashMap<>();
        Map<String, String> ibsReasonMap = new HashMap<>();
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
                log.warn("Error batch fetching IBS status for closed calls: " + ex.getMessage());
            }
        }

        return entities.stream().map(wt -> {
            IcWorkflowTransitionDto dto = new IcWorkflowTransitionDto();
            dto.setWorkflowTransitionId(wt.getWorkflowTransitionId());
            dto.setWorkflowId(wt.getWorkflowId());
            dto.setTransitionId(wt.getTransitionId());
            dto.setRequestId(wt.getRequestId());
            dto.setCurrentRole(wt.getCurrentRole());
            dto.setNextRole(wt.getNextRole());
            dto.setCurrentRoleName(wt.getCurrentRoleName());
            dto.setNextRoleName(wt.getNextRoleName());
            dto.setStatus(wt.getStatus());
            dto.setAction(wt.getAction());
            dto.setRemarks(wt.getRemarks());
            dto.setCreatedBy(wt.getCreatedBy());
            dto.setModifiedBy(wt.getModifiedBy());
            dto.setAssignedToUser(wt.getAssignedToUser());
            dto.setJobStatus(wt.getJobStatus());
            dto.setProcessIeUserId(wt.getProcessIeUserId());
            dto.setCreatedDate(wt.getCreatedDate());
            dto.setWorkflowSequence(wt.getWorkflowSequence());
            dto.setRio(wt.getRio());

            dto.setIbsStatus(ibsStatusMap.getOrDefault(wt.getRequestId(), "PENDING"));
            dto.setIbsReason(ibsReasonMap.getOrDefault(wt.getRequestId(), "Awaiting intake / record creation in IBS"));

            InspectionDataDto ic = icMap.get(wt.getRequestId());
            if (ic != null) {
                PoHeader ph = poMap.get(ic.poNo());
                String poNo = ic.poNo() != null ? ic.poNo() : "";
                String srNo = ic.poSerialNo() != null ? ic.poSerialNo() : "";

                if (!poNo.isEmpty() && srNo.startsWith(poNo + "/")) {
                    srNo = srNo.substring(poNo.length() + 1);
                }

                String formattedPo = (ph != null ? ph.getRlyShortName() : "") + " / " +
                                     poNo + " / " + srNo;
                dto.setPoNo(formattedPo);
                dto.setIbsCaseNo(ph != null ? ph.getCaseNo() : "");

                VendorMaster vm = vendorMap.get(vendorKey(ic.vendorId()));
                dto.setVendorName(vm != null ? vm.getVendorName() : ic.vendorId());

                dto.setProductType("ERC-" + ic.typeOfCall());
                dto.setStage(ic.typeOfCall());

                PincodePoIMapping poi = poiMap.get(ic.placeOfInspection());
                if (poi != null) {
                    final String pin = poi.getPinCode();
                    final String stageCode = ic.typeOfCall().equalsIgnoreCase("Raw Material") ? "R" :
                                       ic.typeOfCall().equalsIgnoreCase("Process") ? "P" : "F";

                    List<IEFieldsMapping> pinMappings = ieGroupedByPin.get(pin);
                    if (pinMappings != null) {
                        Optional<IEFieldsMapping> mapping = pinMappings.stream()
                                .filter(m -> m.getStage().equals(stageCode) || m.getStage().contains(stageCode))
                                .findFirst();
                        mapping.ifPresent(m -> dto.setRio(m.getRio()));
                    }
                }
            } else {
                InspectionCall fallbackIc = fallbackIcMap.get(wt.getRequestId());
                if (fallbackIc != null) {
                    dto.setPoNo(fallbackIc.getPoNo());
                    dto.setVendorName(fallbackIc.getCompanyName() != null ? fallbackIc.getCompanyName() : fallbackIc.getVendorId());
                    String type = fallbackIc.getTypeOfCall();
                    dto.setProductType(type != null ? (type.startsWith("ERC-") ? type : "ERC-" + type) : "ERC-Raw Material");
                    dto.setStage(type);
                }
            }

            return dto;
        }).toList();
    }

    @Transactional
    public String withdrawCall(TransitionActionReqDto dto) {


        // =========================
        // 1. VALIDATION
        // =========================
        if (dto.getWorkflowTransitionId() == null) {
            throw new RuntimeException("WorkflowTransitionId is required");
        }

        // =========================
        // 2. FETCH WORKFLOW
        // =========================
        WorkflowTransition wf = workflowTransitionRepository
                .findById(dto.getWorkflowTransitionId())
                .orElseThrow(() -> new RuntimeException("Record not found"));

        if ("WITHDRAW".equalsIgnoreCase(wf.getStatus())) {
            throw new RuntimeException("Already withdrawn");
        }

        String icNumber = wf.getRequestId();

        // =========================
        // 3. UPDATE WORKFLOW
        // =========================
        wf.setStatus("WITHDRAW");
        wf.setAction("WITHDRAW");
        wf.setJobStatus("WITHDRAW");
        wf.setRemarks(dto.getRemarks());
        wf.setModifiedBy(dto.getActionBy());
        wf.setNextRole(null);



        workflowTransitionRepository.save(wf);

        // =========================
        // 4. GET INSPECTION CALL
        // =========================
        Optional<InspectionCall> callOpt = inspectionCallRepository.findByIcNumber(icNumber);

        if (callOpt.isEmpty()) {
            return "Withdrawn (No inspection call)";
        }

        InspectionCall inspectionCall = callOpt.get();


        String typeOfCall = inspectionCall.getTypeOfCall();
        if (typeOfCall == null) {
            return "Withdrawn (No call type specified)";
        }

        restoreCallQuantitiesAndInventory(inspectionCall, icNumber);

        if (typeOfCall.toUpperCase().contains("RAW")) {
            return "Call withdrawn & inventory restored successfully";
        } else if (typeOfCall.toUpperCase().contains("PROCESS")) {
            return "Process call withdrawn successfully. Quantities reset to 0.";
        } else if (typeOfCall.toUpperCase().contains("FINAL")) {
            return "Final call withdrawn successfully. Quantities reset to 0 and mappings cleared.";
        }

        return "Call withdrawn successfully";
    }

    private void restoreCallQuantitiesAndInventory(InspectionCall inspectionCall, String icNumber) {
        if (inspectionCall == null) return;

        String typeOfCall = inspectionCall.getTypeOfCall();
        if (typeOfCall == null) {
            log.warn("Cannot restore call quantities: no call type specified for call {}", icNumber);
            return;
        }

        if ("Raw Material".equalsIgnoreCase(typeOfCall) || typeOfCall.toUpperCase().contains("RAW")) {
            Optional<RmInspectionDetails> rmDetails =
                    rmInspectionDetailsRepository.findByIcId(inspectionCall.getId());

            rmDetails.ifPresent(rm -> {
                List<RmHeatQuantity> heats =
                        rmHeatQuantityRepository.findByRmDetailId(Math.toIntExact(rm.getId()));

                for (RmHeatQuantity heat : heats) {
                    BigDecimal qty = heat.getOfferedQty();
                    if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) continue;
                    if (heat.getHeatNumber() == null || heat.getTcNumber() == null) continue;
                    try {
                        restoreInventoryJpa(heat.getHeatNumber(), heat.getTcNumber(), qty);
                        log.info("✅ Restored inventory for Heat: {}, TC: {}, Qty: {}", heat.getHeatNumber(), heat.getTcNumber(), qty);
                    } catch (Exception ex) {
                        log.error("Failed to restore inventory for Heat: {}, TC: {}: {}", heat.getHeatNumber(), heat.getTcNumber(), ex.getMessage());
                    }
                    heat.setOfferedQty(BigDecimal.ZERO);
                    rmHeatQuantityRepository.save(heat);
                }

                rm.setTotalOfferedQtyMt(BigDecimal.ZERO);
                rm.setOfferedQtyErc(0);
                rmInspectionDetailsRepository.save(rm);
            });
            log.info("✅ Raw Material call {}: inventory restored and quantities reset to 0", icNumber);
        } else if ("Process".equalsIgnoreCase(typeOfCall) || typeOfCall.toUpperCase().contains("PROCESS")) {
            // 1. Update ProcessIeQty (Results entered by IE)
            List<ProcessIeQty> ieQtys = processIeQtyRepository.findByRequestId(icNumber);
            for (ProcessIeQty qty : ieQtys) {
                qty.setOfferedQty(0);
                qty.setManufactureQty(0);
                qty.setInspectedQty(0);
                qty.setRejectedQty(BigDecimal.ZERO);
                processIeQtyRepository.save(qty);
            }

            // 2. Update ProcessInspectionDetails (Request details/lots)
            List<ProcessInspectionDetails> processDetails = processInspectionDetailsRepository.findByIcId(inspectionCall.getId());
            for (ProcessInspectionDetails detail : processDetails) {
                detail.setOfferedQty(0);
                detail.setQtyAccepted(0);
                detail.setQtyRejected(0);
                processInspectionDetailsRepository.save(detail);
            }

            // 3. Clear ProcessLineFinalResult if call is cancelled/withdrawn
            if (processLineFinalResultRepository != null) {
                try {
                    processLineFinalResultRepository.deleteByInspectionCallNo(icNumber);
                } catch (Exception ex) {
                    log.warn("Could not delete processLineFinalResult for call {}: {}", icNumber, ex.getMessage());
                }
            }

            log.info("✅ Process call {}: quantities reset to 0", icNumber);
        } else if ("Final".equalsIgnoreCase(typeOfCall) || typeOfCall.toUpperCase().contains("FINAL")) {
            // 1. Update FinalInspectionDetails
            Optional<com.sarthi.entity.finalmaterial.FinalInspectionDetails> finalDetailsOpt =
                    finalInspectionDetailsRepository.findByIcId(inspectionCall.getId());

            finalDetailsOpt.ifPresent(details -> {
                details.setTotalOfferedQty(0);
                details.setTotalAcceptedQty(0);
                details.setTotalRejectedQty(0);
                finalInspectionDetailsRepository.save(details);

                // 2. Update FinalInspectionLotDetails
                List<com.sarthi.entity.finalmaterial.FinalInspectionLotDetails> lots =
                        finalInspectionLotDetailsRepository.findByFinalDetailId(details.getId());
                for (com.sarthi.entity.finalmaterial.FinalInspectionLotDetails lot : lots) {
                    lot.setOfferedQty(0);
                    lot.setQtyAccepted(0);
                    lot.setQtyRejected(0);
                    finalInspectionLotDetailsRepository.save(lot);
                }

                // 3. Delete FinalProcessIcMapping records so Process IC quantities are released back
                List<com.sarthi.entity.finalmaterial.FinalProcessIcMapping> mappings =
                        finalProcessIcMappingRepository.findByFinalIcId(inspectionCall.getId());
                if (!mappings.isEmpty()) {
                    finalProcessIcMappingRepository.deleteAll(mappings);
                    log.info("✅ Deleted {} Process IC mappings for call ID: {}", 
                            mappings.size(), inspectionCall.getId());
                }
            });
            log.info("✅ Final call {}: quantities reset to 0 and mappings cleared", icNumber);
        }
    }


    private void restoreInventoryJpa(String heatNumber, String tcNumber, BigDecimal qty) {

        InventoryEntry inv = inventoryEntryRepository
                .findByHeatNumberAndTcNumber(heatNumber, tcNumber)
                .orElseThrow(() -> new RuntimeException(
                        "Inventory not found for Heat: " + heatNumber + " TC: " + tcNumber
                ));


        BigDecimal offeredQty = inv.getOfferedQuantity();
        BigDecimal inspectionQty = inv.getQtyLeftForInspection();

        if (offeredQty == null) offeredQty = BigDecimal.ZERO;
        if (inspectionQty == null) inspectionQty = BigDecimal.ZERO;

        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }


        BigDecimal updatedOffered = offeredQty.subtract(qty);

        if (updatedOffered.compareTo(BigDecimal.ZERO) < 0) {
            updatedOffered = BigDecimal.ZERO; // safety
        }

        // Recalculate qty_left_for_inspection to maintain the invariant: qtyLeft = tcQuantity - offeredQuantity
        BigDecimal tcQty = inv.getTcQuantity() != null ? inv.getTcQuantity() : BigDecimal.ZERO;
        BigDecimal updatedInspection = tcQty.subtract(updatedOffered);


        inv.setOfferedQuantity(updatedOffered);
        inv.setQtyLeftForInspection(updatedInspection);
        inv.recalculateStatus();

        inventoryEntryRepository.save(inv);
    }

    @Override
    public List<WorkflowTransitionDto> allVerifiedWorkflowTransitions(String rio) {
        log.info("🔍 Fetching All Verified & Open Transitions for RIO: {}", rio);
        
        // 1. Fetch latest transitions for the RIO
        List<WorkflowTransition> latest = workflowTransitionRepository.findLatestByRio(rio);
        
        // 2. Filter for "Verified & Open" calls
        // These are calls that are NOT 'Created' (pending verification) 
        // and NOT 'Disposed' (to be implemented)
        List<WorkflowTransition> verified = latest.stream()
                .filter(wt -> {
                    String status = wt.getStatus() != null ? wt.getStatus().toUpperCase() : "";
                    String nextRole = wt.getNextRoleName() != null ? wt.getNextRoleName().toUpperCase() : "";
                    
                    // Exclude calls still waiting for initial verification
                    if ("RIO HELP DESK".equals(nextRole) && ("CREATED".equals(status) || "RESUBMITTED".equals(status))) {
                        return false;
                    }
                    
                    // Exclude completed/disposed/withdrawn/cancelled/withheld statuses from verified/open list
                    if ("INSPECTION_COMPLETE_CONFIRM".equals(status) ||
                        "GENERATE_IC".equals(status) ||
                        "DSC_SIGN_IC".equals(status) ||
                        "WITHDRAW".equals(status) ||
                        "WITHDRAWN".equals(status) ||
                        "CANCELLED".equals(status) ||
                        "CANCEL".equals(status) ||
                        "WITHHELD".equals(status)) {
                        return false;
                    }

                    // Include calls in active stages: VERIFIED, SCHEDULED, INITIATED, etc.
                    return status.contains("VERIFIED") || 
                           status.contains("REGISTERED") || 
                           status.contains("SCHEDULE") || 
                           status.contains("INITIATE") || 
                           status.contains("PROGRESS") || 
                           status.contains("COMPLETE") || 
                           status.contains("CONFIRM") ||
                           status.contains("LAB") ||
                           status.contains("BILLING") ||
                           status.contains("PAYMENT") ||
                           status.contains("BLOCKED") ||
                           status.contains("ASSIGNED") ||
                           "ASSIGNED".equalsIgnoreCase(wt.getJobStatus()) ||
                           "IN_PROGRESS".equalsIgnoreCase(wt.getJobStatus()) ||
                           (wt.getAction() != null && (
                               wt.getAction().toUpperCase().contains("SCHEDULE") ||
                               wt.getAction().toUpperCase().contains("INITIATE") ||
                               wt.getAction().toUpperCase().contains("VERIFY") ||
                               wt.getAction().toUpperCase().contains("INSPECT")
                           ));
                })
                .collect(Collectors.toList());

        if (verified.isEmpty()) {
            return Collections.emptyList();
        }

        // 3. Map to DTOs using bulk-fetching logic (same as allPendingWorkflowTransition)
        List<String> requestIds = verified.stream()
                .map(WorkflowTransition::getRequestId)
                .distinct()
                .collect(Collectors.toList());

        List<Integer> wtIds = verified.stream()
                .map(WorkflowTransition::getWorkflowTransitionId)
                .collect(Collectors.toList());

        Map<String, InspectionDataDto> inspectionMap =
                inspectionCallRepository.findLiteByIcNumberIn(requestIds)
                        .stream()
                        .collect(Collectors.toMap(
                                InspectionDataDto::icNumber,
                                Function.identity(),
                                (a, b) -> a
                        ));

        long t2 = System.currentTimeMillis();

        List<String> poNos = inspectionMap.values().stream()
                .map(InspectionDataDto::poNo)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<String, PoHeader> poMap = poHeaderRepository.findByPoNoIn(poNos).stream()
                .collect(Collectors.toMap(PoHeader::getPoNo, Function.identity(), (a, b) -> a));

        List<String> vendorCodes = inspectionMap.values().stream()
                .map(InspectionDataDto::vendorId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<String, VendorMaster> vendorMap = vendorMasterRepository.findByVendorCodeIn(withVendorCodeVariants(vendorCodes)).stream()
                .collect(Collectors.toMap(v -> vendorKey(v.getVendorCode()), Function.identity(), (a, b) -> a));

        Map<Integer, List<Integer>> finalIeMap =
                finalIeMappingRepository.findByWorkflowTransitionIdIn(wtIds)
                        .stream()
                        .collect(Collectors.groupingBy(
                                FinalIeMapping::getWorkflowTransitionId,
                                Collectors.mapping(
                                        FinalIeMapping::getIeUserId,
                                        Collectors.toList()
                                )
                        ));

    log.info("Verified Workflow bulk processing data fetch time = {} ms", System.currentTimeMillis() - t2);

    // Pass 1: Resolve all IE IDs for each transition and collect all User IDs for name resolution
    Map<Integer, List<Integer>> wtProcessIeMap = new HashMap<>();
    Set<Integer> allTargetUserIds = new HashSet<>();

    for (WorkflowTransition wt : verified) {
        if (wt.getAssignedToUser() != null) allTargetUserIds.add(wt.getAssignedToUser());
        
        if (wt.getRequestId() != null && wt.getRequestId().startsWith("EP")) {
            Integer processIe = wt.getProcessIeUserId();
            InspectionDataDto i = inspectionMap.get(wt.getRequestId());
            if (i != null) {
                String poi = i.placeOfInspection();
                List<Integer> ieUsers = getIeUsersByProcessIeAndPlaceOfInsp(processIe, poi);
                List<Integer> finalIeUsers = new ArrayList<>(ieUsers);
                if (processIe != null) {
                    finalIeUsers.add(processIe);
                }
                wtProcessIeMap.put(wt.getWorkflowTransitionId(), finalIeUsers);
                allTargetUserIds.addAll(finalIeUsers);
            }
        }
        
        // Final IEs
        List<Integer> finalIes = finalIeMap.getOrDefault(wt.getWorkflowTransitionId(), Collections.emptyList());
        allTargetUserIds.addAll(finalIes);
    }

    // Pass 2: Bulk fetch UserMaster names for all collected IDs
    Map<Integer, UserMaster> userMap = Collections.emptyMap();
    if (!allTargetUserIds.isEmpty()) {
        userMap = userMasterRepository.findByUserIdIn(new ArrayList<>(allTargetUserIds)).stream()
                .collect(Collectors.toMap(UserMaster::getUserId, Function.identity(), (a, b) -> a));
    }

    // Pass 3: Assemble DTOs
    final Map<Integer, UserMaster> finalUserMap = userMap;
    return verified.stream()
            .map(wt -> mapWorkflow(wt, inspectionMap, finalIeMap, poMap, vendorMap, wtProcessIeMap.get(wt.getWorkflowTransitionId()), null, finalUserMap))
            .collect(Collectors.toList());
}

@Override
public List<WorkflowTransitionDto> allDisposedWorkflowTransitions(String rio) {
    log.info("🔍 Fetching All Disposed Transitions for RIO: {}", rio);
    
    // 1. Fetch latest transitions for the RIO
    List<WorkflowTransition> latest = workflowTransitionRepository.findLatestByRio(rio);
    
    // 2. Filter for "Disposed" calls
    // These are calls that have status = INSPECTION_COMPLETE_CONFIRM, GENERATE_IC, DSC_SIGN_IC, WITHDRAW, WITHDRAWN, CANCELLED, CANCEL, or WITHHELD
    List<WorkflowTransition> disposed = latest.stream()
            .filter(wt -> {
                String status = wt.getStatus() != null ? wt.getStatus().toUpperCase() : "";
                return "INSPECTION_COMPLETE_CONFIRM".equals(status) || 
                       "GENERATE_IC".equals(status) || 
                       "DSC_SIGN_IC".equals(status) ||
                       "WITHDRAW".equals(status) ||
                       "WITHDRAWN".equals(status) ||
                       "CANCELLED".equals(status) ||
                       "CANCEL".equals(status) ||
                       "WITHHELD".equals(status);
            })
            .collect(Collectors.toList());

    if (disposed.isEmpty()) {
        return Collections.emptyList();
    }

    // 3. Map to DTOs using bulk-fetching logic
    List<String> requestIds = disposed.stream()
            .map(WorkflowTransition::getRequestId)
            .distinct()
            .collect(Collectors.toList());

    List<Integer> wtIds = disposed.stream()
            .map(WorkflowTransition::getWorkflowTransitionId)
            .collect(Collectors.toList());

    Map<String, InspectionDataDto> inspectionMap =
            inspectionCallRepository.findLiteByIcNumberIn(requestIds)
                    .stream()
                    .collect(Collectors.toMap(
                            InspectionDataDto::icNumber,
                            Function.identity(),
                            (a, b) -> a
                    ));

    List<String> poNos = inspectionMap.values().stream()
            .map(InspectionDataDto::poNo)
            .filter(Objects::nonNull)
            .distinct()
            .collect(Collectors.toList());
    Map<String, PoHeader> poMap = poHeaderRepository.findByPoNoIn(poNos).stream()
            .collect(Collectors.toMap(PoHeader::getPoNo, Function.identity(), (a, b) -> a));

    List<String> vendorCodes = inspectionMap.values().stream()
            .map(InspectionDataDto::vendorId)
            .filter(Objects::nonNull)
            .distinct()
            .collect(Collectors.toList());
    Map<String, VendorMaster> vendorMap = vendorMasterRepository.findByVendorCodeIn(withVendorCodeVariants(vendorCodes)).stream()
            .collect(Collectors.toMap(v -> vendorKey(v.getVendorCode()), Function.identity(), (a, b) -> a));

    Map<Integer, List<Integer>> finalIeMap =
            finalIeMappingRepository.findByWorkflowTransitionIdIn(wtIds)
                    .stream()
                    .collect(Collectors.groupingBy(
                            FinalIeMapping::getWorkflowTransitionId,
                            Collectors.mapping(
                                    FinalIeMapping::getIeUserId,
                                    Collectors.toList()
                            )
                    ));

    Map<Integer, List<Integer>> wtProcessIeMap = new HashMap<>();
    Set<Integer> allTargetUserIds = new HashSet<>();

    for (WorkflowTransition wt : disposed) {
        if (wt.getAssignedToUser() != null) allTargetUserIds.add(wt.getAssignedToUser());
        
        if (wt.getRequestId() != null && wt.getRequestId().startsWith("EP")) {
            Integer processIe = wt.getProcessIeUserId();
            InspectionDataDto i = inspectionMap.get(wt.getRequestId());
            if (i != null) {
                String poi = i.placeOfInspection();
                List<Integer> ieUsers = getIeUsersByProcessIeAndPlaceOfInsp(processIe, poi);
                List<Integer> finalIeUsers = new ArrayList<>(ieUsers);
                if (processIe != null) {
                    finalIeUsers.add(processIe);
                }
                wtProcessIeMap.put(wt.getWorkflowTransitionId(), finalIeUsers);
                allTargetUserIds.addAll(finalIeUsers);
            }
        }
        
        List<Integer> finalIes = finalIeMap.getOrDefault(wt.getWorkflowTransitionId(), Collections.emptyList());
        allTargetUserIds.addAll(finalIes);
    }

    Map<Integer, UserMaster> userMap = Collections.emptyMap();
    if (!allTargetUserIds.isEmpty()) {
        userMap = userMasterRepository.findByUserIdIn(new ArrayList<>(allTargetUserIds)).stream()
                .collect(Collectors.toMap(UserMaster::getUserId, Function.identity(), (a, b) -> a));
    }

    final Map<Integer, UserMaster> finalUserMap = userMap;
    return disposed.stream()
            .map(wt -> mapWorkflow(wt, inspectionMap, finalIeMap, poMap, vendorMap, wtProcessIeMap.get(wt.getWorkflowTransitionId()), null, finalUserMap))
            .collect(Collectors.toList());
}

    @Override
    public DashboardKPIsDto getDashboardKPIs(String rio) {
        log.info("📊 Fetching Dashboard KPIs for RIO: {}", rio);
        List<WorkflowTransition> latestTransitions = workflowTransitionRepository.findLatestByRio(rio);

        long fresh = 0, resub = 0, returned = 0;
        long vReg = 0, iePend = 0, assigned = 0, scheduled = 0, underInsp = 0, lab = 0, icPend = 0;
        long billing = 0, payment = 0;

        for (WorkflowTransition wt : latestTransitions) {
            String status = wt.getStatus() != null ? wt.getStatus() : "";
            String action = wt.getAction() != null ? wt.getAction() : "";
            String nextRole = wt.getNextRoleName() != null ? wt.getNextRoleName() : "";

            // Pending Verification Section
            // These are always identified by nextRoleName = 'RIO Help Desk'
            if ("RIO Help Desk".equalsIgnoreCase(nextRole)) {
                if (status.equalsIgnoreCase("Created") || status.equalsIgnoreCase("FRESH")) {
                    fresh++;
                } else if (status.equalsIgnoreCase("ReSubmitted") || status.equalsIgnoreCase("RESUBMISSION")) {
                    resub++;
                } else if (status.toUpperCase().contains("RETURNED") || action.toUpperCase().contains("RETURNED")) {
                    returned++;
                }
            } else {
                // Verified & Open Section
                // We use keywords to match various workflow stages
                String statusUpper = status.toUpperCase();
                String actionUpper = action.toUpperCase();

                if (statusUpper.contains("VERIFIED") || statusUpper.contains("REGISTERED")) {
                    // Distinction between Registered and Assigned
                    if (wt.getAssignedToUser() != null || wt.getProcessIeUserId() != null) {
                        assigned++;
                    } else {
                        vReg++;
                        iePend++; // Usually these are treated together in frontend boxes
                    }
                } else if (statusUpper.contains("SCHEDULE")) {
                    scheduled++;
                } else if (statusUpper.contains("INITIATE") || actionUpper.contains("INITIATE") || statusUpper.contains("PROGRESS")) {
                    underInsp++;
                } else if (statusUpper.contains("COMPLETE") || statusUpper.contains("CONFIRM")) {
                    icPend++;
                } else if (statusUpper.contains("LAB")) {
                    lab++;
                } else if (statusUpper.contains("BILLING")) {
                    billing++;
                } else if (statusUpper.contains("PAYMENT") || statusUpper.contains("BLOCKED")) {
                    payment++;
                }
            }
        }

        return DashboardKPIsDto.builder()
                .rio(rio)
                .pendingVerification(DashboardKPIsDto.PendingVerificationKPIs.builder()
                        .total(fresh + resub + returned)
                        .fresh(fresh)
                        .resubmissions(resub)
                        .returned(returned)
                        .build())
                .verifiedOpen(DashboardKPIsDto.VerifiedOpenKPIs.builder()
                        .total(vReg + iePend + assigned + scheduled + underInsp + lab + icPend + billing + payment)
                        .verifiedRegistered(vReg)
                        .ieAssignmentPending(iePend)
                        .assignedToIE(assigned)
                        .scheduled(scheduled)
                        .underInspection(underInsp)
                        .underLabTesting(lab)
                        .icPending(icPend)
                        .billingPending(billing)
                        .paymentPending(payment)
                        .build())
                .disposed(DashboardKPIsDto.DisposedKPIs.builder().total(0).build()) // To be implemented
                .build();
    }

    private String formatUserName(Integer userId, Map<Integer, UserMaster> userMap) {
        if (userId == null) return null;
        if (userMap != null && userMap.containsKey(userId)) {
            UserMaster um = userMap.get(userId);
            String name = um.getFullName();
            if (um.getEmployeeCode() != null && !um.getEmployeeCode().trim().isEmpty()) {
                name += " (" + um.getEmployeeCode().trim() + ")";
            }
            return name;
        }
        return String.valueOf(userId);
    }

    @Override
    public com.sarthi.dto.RemapDetailsDto getRemapDetails(String callNo, String stage) {
        com.sarthi.dto.RemapDetailsDto dto = new com.sarthi.dto.RemapDetailsDto();

        String poiCode = inspectionCallRepository.findPoiByCallNo(callNo);
        if (poiCode == null) throw new RuntimeException("POI not found for Call No: " + callNo);
        dto.setPoiCode(poiCode);

        // Fetch POI details
        java.util.Optional<com.sarthi.entity.PincodePoIMapping> optMapping = pincodePoIMappingRepository.findByPoiCode(poiCode);
        if (optMapping.isPresent()) {
            dto.setCompanyName(optMapping.get().getCompanyName());
            dto.setUnitName(optMapping.get().getUnitName());
            dto.setUnitAddress(optMapping.get().getAddress());
        }

        // Fetch currently mapped user
        Integer currentUserId = null;
        if (stage.equals("EP")) {
            // from poi_process_ie_mapping via repository
            java.util.List<Long> userIds = poiProcessIeMappingRepository.findUserIdsByPoiCode(poiCode);
            if (!userIds.isEmpty()) {
                currentUserId = userIds.get(0).intValue();
            }
        } else {
            // from workflow_transaction
            WorkflowTransition latest = workflowTransitionRepository.findTopByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
            if (latest != null) {
                currentUserId = latest.getAssignedToUser();
            }
        }

        if (currentUserId != null) {
            java.util.Optional<UserMaster> optUser = userMasterRepository.findById(currentUserId);
            if (optUser.isPresent()) {
                dto.setCurrentMappedUserId(currentUserId);
                dto.setCurrentMappedEmployeeCode(optUser.get().getEmployeeCode());
                dto.setCurrentMappedEmployeeName(optUser.get().getFullName());
                dto.setCurrentMappedEmployeeRole(stage.equals("EP") ? "Process IE" : "IE");
            }
        }

        String targetRole = stage.equals("EP") ? "Process IE" : "IE";
        java.util.List<com.sarthi.dto.RemapDetailsDto.AvailableEmployee> available = new java.util.ArrayList<>();
        
        java.util.Optional<com.sarthi.entity.RoleMaster> optRole = roleMasterRepository.findByRoleName(targetRole);
        if (optRole.isPresent()) {
            java.util.List<Object[]> roleUsers = userMasterRepository.findUserDetailsByRoleId(optRole.get().getRoleId());
            for (Object[] row : roleUsers) {
                available.add(new com.sarthi.dto.RemapDetailsDto.AvailableEmployee(
                    (Integer) row[0],
                    (String) row[1],
                    (String) row[2],
                    targetRole
                ));
            }
        }

        dto.setAvailableEmployees(available);
        return dto;
    }

    @Override
    public Map<String, Object> getRemapPoiDetails(String callNo) {
        Map<String, Object> result = new java.util.HashMap<>();
        String poiCode = inspectionCallRepository.findPoiByCallNo(callNo);
        if (poiCode == null) throw new RuntimeException("POI not found for Call No: " + callNo);
        result.put("poiCode", poiCode);
        
        java.util.Optional<com.sarthi.entity.PincodePoIMapping> optMapping = pincodePoIMappingRepository.findByPoiCode(poiCode);
        if (optMapping.isPresent()) {
            result.put("companyName", optMapping.get().getCompanyName());
            result.put("unitName", optMapping.get().getUnitName());
            result.put("unitAddress", optMapping.get().getAddress());
        }
        return result;
    }

    @Override
    public Map<String, Object> getRemapAssignedUser(String callNo, String stage, String poiCode) {
        Map<String, Object> result = new java.util.HashMap<>();
        Integer currentUserId = null;

        // 1. Check latest workflow transition assignedToUser first
        WorkflowTransition latest = workflowTransitionRepository.findTopByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
        if (latest != null && latest.getAssignedToUser() != null) {
            currentUserId = latest.getAssignedToUser();
        }

        // 2. If it's EF (Final) and assignedToUser was null on latest transition, check final_ie_mapping
        if (currentUserId == null && latest != null && (stage.equalsIgnoreCase("EF") || stage.equalsIgnoreCase("Final") || callNo.contains("EF"))) {
            List<FinalIeMapping> fimList = finalIeMappingRepository.findByWorkflowTransitionId(latest.getWorkflowTransitionId());
            if (!fimList.isEmpty() && fimList.get(0).getIeUserId() != null) {
                currentUserId = fimList.get(0).getIeUserId();
            }
        }

        // 3. Fallback for unassigned calls
        if (currentUserId == null) {
            if (stage.equalsIgnoreCase("EP") || stage.equalsIgnoreCase("Process")) {
                java.util.List<Long> userIds = poiProcessIeMappingRepository.findUserIdsByPoiCode(poiCode);
                if (!userIds.isEmpty()) {
                    currentUserId = userIds.get(0).intValue();
                }
            } else {
                java.util.List<com.sarthi.entity.IePincodePoiMapping> mappings = iePincodePoiMappingRepository.findByPoiCode(poiCode);
                if (!mappings.isEmpty() && mappings.get(0).getEmployeeCode() != null) {
                    UserMaster u = userMasterRepository.findByEmployeeCode(mappings.get(0).getEmployeeCode());
                    if (u != null) currentUserId = u.getUserId();
                }
            }
        }

        if (currentUserId != null) {
            java.util.Optional<UserMaster> optUser = userMasterRepository.findById(currentUserId);
            if (optUser.isPresent()) {
                result.put("currentMappedUserId", currentUserId);
                result.put("currentMappedEmployeeCode", optUser.get().getEmployeeCode());
                result.put("currentMappedEmployeeName", optUser.get().getFullName());
                result.put("currentMappedEmployeeRole", stage.equalsIgnoreCase("EP") ? "Process IE" : "IE");
            }
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> getRemapAvailableEmployees(String stage) {
        return getRemapAvailableEmployees(stage, null);
    }

    @Override
    public List<Map<String, Object>> getRemapAvailableEmployees(String stage, String rio) {
        List<Map<String, Object>> available = new java.util.ArrayList<>();
        boolean isProcessStage = stage != null
                && (stage.equalsIgnoreCase("EP") || stage.toUpperCase().contains("PROCESS"));
        String targetRole = isProcessStage ? "Process IE" : "IE";
        String targetIeRole = isProcessStage ? "PROCESS_IE" : "MAIN_IE";

        java.util.Map<Integer, UserMaster> candidateUsers = new java.util.LinkedHashMap<>();

        try {
            java.util.Optional<com.sarthi.entity.RoleMaster> optRole = roleMasterRepository.findByRoleName(targetRole);
            if (optRole.isPresent()) {
                for (UserMaster u : userMasterRepository.findUsersByRoleId(optRole.get().getRoleId())) {
                    if (u != null && u.getUserId() != null) {
                        candidateUsers.putIfAbsent(u.getUserId(), u);
                    }
                }
            }
        } catch (Exception ignored) {
        }

        try {
            for (UserMaster u : userMasterRepository.findUsersByRoleNameViaJoin(targetRole)) {
                if (u != null && u.getUserId() != null) {
                    candidateUsers.putIfAbsent(u.getUserId(), u);
                }
            }
        } catch (Exception ignored) {
        }

        if (candidateUsers.isEmpty()) {
            return available;
        }

        List<UserMaster> users = new java.util.ArrayList<>(candidateUsers.values());
        Map<String, String> ieProfileRioMap = RioUtil.loadIeProfileRioMap(ieProfileRepository);
        Map<String, String> rioUserMap = RioUtil.loadRioUserMap(rioUserRepository);
        Map<Integer, List<String>> userRolesMap = RioUtil.loadUserRolesMap(userRoleMasterRepository, users);
        // Only IEs of the logged-in call desk user's RIO
        String deskRio = RioUtil.loggedInUserRio(rio, ieProfileRioMap, rioUserMap);

        for (UserMaster u : users) {
            String userRio = RioUtil.resolveUserRio(u, ieProfileRioMap, rioUserMap);
            if (!RioUtil.isRioMatching(deskRio, userRio)) {
                continue;
            }
            List<String> effectiveRoles = RioUtil.resolveEffectiveRoles(u, userRolesMap);
            if (!RioUtil.isProductAndRoleMatching(effectiveRoles, u.getRoleName(), u.getProductType(), "ERC", targetIeRole)) {
                continue;
            }

            Map<String, Object> emp = new java.util.HashMap<>();
            emp.put("userId", u.getUserId());
            emp.put("employeeCode", u.getEmployeeCode());
            emp.put("employeeName", u.getFullName() != null && !u.getFullName().isBlank() ? u.getFullName() : u.getUsername());
            emp.put("role", targetRole);
            emp.put("roleName", u.getRoleName() != null && !u.getRoleName().isBlank()
                    ? u.getRoleName()
                    : (!effectiveRoles.isEmpty() ? String.join(",", effectiveRoles) : targetRole));
            emp.put("roleNames", effectiveRoles);
            emp.put("productType", u.getProductType());
            emp.put("rio", userRio);
            available.add(emp);
        }
        return available;
    }

    @Override
    @Transactional
    public void submitRemap(com.sarthi.dto.RemapSubmitDto dto) {
        String poiCode = dto.getPoiCode();
        String oldEmpCode = dto.getPreviousEmpCode();
        String newEmpCode = dto.getNewEmpCode();
        String callNo = dto.getCallNo();
        String stage = dto.getStage();

        if (newEmpCode == null || newEmpCode.isBlank()) {
            throw new RuntimeException("New employee code is required");
        }

        // The call's own POI code wins: the UI may send a display name (place of inspection) instead of the code
        String callPoi = (callNo == null || callNo.isBlank()) ? null : inspectionCallRepository.findPoiByCallNo(callNo);
        if (callPoi != null && !callPoi.isBlank()) {
            poiCode = callPoi.trim();
        }

        // 1. Look up new user by employeeCode or by userId fallback
        UserMaster newUser = userMasterRepository.findFirstByEmployeeCode(newEmpCode)
                .orElseGet(() -> {
                    try {
                        Integer uid = Integer.parseInt(newEmpCode);
                        return userMasterRepository.findByUserId(uid).orElse(null);
                    } catch (NumberFormatException e) {
                        return null;
                    }
                });

        if (newUser == null) {
            throw new RuntimeException("Employee with code " + newEmpCode + " not found");
        }

        String resolvedNewEmpCode = (newUser.getEmployeeCode() != null && !newUser.getEmployeeCode().isBlank())
                ? newUser.getEmployeeCode()
                : newEmpCode;

        // 2. Look up old user (if provided)
        Integer oldUserId = null;
        String resolvedOldEmpCode = oldEmpCode;
        if (oldEmpCode != null && !oldEmpCode.isBlank()) {
            UserMaster oldUser = userMasterRepository.findFirstByEmployeeCode(oldEmpCode)
                    .orElseGet(() -> {
                        try {
                            Integer uid = Integer.parseInt(oldEmpCode);
                            return userMasterRepository.findByUserId(uid).orElse(null);
                        } catch (NumberFormatException e) {
                            return null;
                        }
                    });
            if (oldUser != null) {
                oldUserId = oldUser.getUserId();
                if (oldUser.getEmployeeCode() != null && !oldUser.getEmployeeCode().isBlank()) {
                    resolvedOldEmpCode = oldUser.getEmployeeCode();
                }
            }
        }

        // 3. Find latest WorkflowTransition
        WorkflowTransition latest = workflowTransitionRepository.findTopByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
        if (latest == null) {
            throw new RuntimeException("No workflow transaction found for Call No: " + callNo);
        }

        // Call value rule: >= Rs 50 lakh to a non-regular IE needs confirmation; note kept as history
        String overrideNote = callValueService.guardManualAssignment(
                com.sarthi.callvalue.CallValueConstants.PRODUCT_ERC, callNo, List.of(newUser.getUserId()),
                dto.getOverrideConfirmed(), dto.getActionBy());
        if (overrideNote != null) {
            latest.setParkReason(overrideNote);
        }

        boolean isProcessStage = (stage != null && (stage.equalsIgnoreCase("EP") || stage.equalsIgnoreCase("Process"))) 
                || (callNo != null && callNo.contains("EP"));

        boolean isFinalStage = (stage != null && (stage.equalsIgnoreCase("EF") || stage.equalsIgnoreCase("Final")))
                || (callNo != null && callNo.contains("EF"));

        boolean isPendingVerification = latest.getStatus() == null 
                || "SUBMITTED".equalsIgnoreCase(latest.getStatus()) 
                || "PENDING_VERIFICATION".equalsIgnoreCase(latest.getStatus())
                || "Created".equalsIgnoreCase(latest.getStatus())
                || "CREATED".equalsIgnoreCase(latest.getStatus())
                || "ReSubmitted".equalsIgnoreCase(latest.getStatus())
                || "RESUBMITTED".equalsIgnoreCase(latest.getStatus())
                || "RETURN_TO_VENDOR".equalsIgnoreCase(latest.getStatus())
                || "RETURNED".equalsIgnoreCase(latest.getStatus());

        // CASE 1: Process calls (EP) -> Update the POI Process IE mapping table
        if (isProcessStage) {
            if (poiCode != null && !poiCode.isBlank()) {
                if (resolvedOldEmpCode != null && !resolvedOldEmpCode.isBlank()) {
                    int updatedRows = poiProcessIeMappingRepository.updateEmployeeCodeByPoiCode(poiCode, resolvedOldEmpCode, resolvedNewEmpCode);
                    if (updatedRows == 0) {
                        List<PoiProcessIeMapping> existing = poiProcessIeMappingRepository.findByPoiCode(poiCode);
                        if (!existing.isEmpty()) {
                            PoiProcessIeMapping m = existing.get(0);
                            m.setEmployeeCode(resolvedNewEmpCode);
                            poiProcessIeMappingRepository.save(m);
                        }
                    }
                } else {
                    List<PoiProcessIeMapping> existing = poiProcessIeMappingRepository.findByPoiCode(poiCode);
                    if (!existing.isEmpty()) {
                        PoiProcessIeMapping m = existing.get(0);
                        m.setEmployeeCode(resolvedNewEmpCode);
                        poiProcessIeMappingRepository.save(m);
                    }
                }
            } else {
                throw new RuntimeException("Please contact admin to do mapping. No POI Code is available for this call.");
            }
        } else if (isPendingVerification) {
            // CASE 2: Unverified / Pending Verification calls (ER / EF) -> Update master POI mapping table (ie_pincode_poi_mapping)
            if (poiCode != null && !poiCode.isBlank()) {
                if (resolvedOldEmpCode != null && !resolvedOldEmpCode.isBlank()) {
                    int updatedRows = iePincodePoiMappingRepository.updateEmployeeCodeByPoiCode(poiCode, resolvedOldEmpCode, resolvedNewEmpCode);
                    if (updatedRows == 0) {
                        List<IePincodePoiMapping> existing = iePincodePoiMappingRepository.findByPoiCode(poiCode);
                        if (!existing.isEmpty()) {
                            for (IePincodePoiMapping m : existing) {
                                m.setEmployeeCode(resolvedNewEmpCode);
                                iePincodePoiMappingRepository.save(m);
                            }
                        } else {
                            IePincodePoiMapping newMapping = new IePincodePoiMapping();
                            newMapping.setPoiCode(poiCode);
                            newMapping.setEmployeeCode(resolvedNewEmpCode);
                            newMapping.setProduct("ERC");
                            newMapping.setIeType("PRIMARY");
                            String foundPinCode = pincodePoIMappingRepository.findPinCodeByPoiCode(poiCode);
                            newMapping.setPinCode(foundPinCode != null ? foundPinCode : "000000");
                            iePincodePoiMappingRepository.save(newMapping);
                        }
                    }
                } else {
                    List<IePincodePoiMapping> existing = iePincodePoiMappingRepository.findByPoiCode(poiCode);
                    if (!existing.isEmpty()) {
                        for (IePincodePoiMapping m : existing) {
                            m.setEmployeeCode(resolvedNewEmpCode);
                            iePincodePoiMappingRepository.save(m);
                        }
                    } else {
                        IePincodePoiMapping newMapping = new IePincodePoiMapping();
                        newMapping.setPoiCode(poiCode);
                        newMapping.setEmployeeCode(resolvedNewEmpCode);
                        newMapping.setProduct("ERC");
                        newMapping.setIeType("PRIMARY");
                        String foundPinCode = pincodePoIMappingRepository.findPinCodeByPoiCode(poiCode);
                        newMapping.setPinCode(foundPinCode != null ? foundPinCode : "000000");
                        iePincodePoiMappingRepository.save(newMapping);
                    }
                }
            } else {
                throw new RuntimeException("Please contact admin to do mapping. No POI Code is available for this call.");
            }
        }

        // ALWAYS update the workflow transition's assigned user for this call!
        Integer smsOldIeUserId = latest.getAssignedToUser() != null ? latest.getAssignedToUser() : oldUserId;
        latest.setAssignedToUser(newUser.getUserId());
        workflowTransitionRepository.save(latest);

        // SMS to new IE / old IE / vendor / CM (after commit, async; no-op unless enabled)
        callSmsNotifier.callReassigned(callNo, smsOldIeUserId, newUser.getUserId());

        // IC not issued yet: the IC number must carry the new IE's name, not the previous IE's
        ercIcNumberSyncService.syncIeSuffix(callNo);

        if (isFinalStage) {
            List<FinalIeMapping> existingMappings = finalIeMappingRepository.findByWorkflowTransitionId(latest.getWorkflowTransitionId());
            if (existingMappings != null && !existingMappings.isEmpty()) {
                boolean updated = false;
                for (FinalIeMapping fim : existingMappings) {
                    if (oldUserId != null && oldUserId.equals(fim.getIeUserId())) {
                        fim.setIeUserId(newUser.getUserId());
                        finalIeMappingRepository.save(fim);
                        updated = true;
                    }
                }
                if (!updated) {
                    FinalIeMapping firstMapping = existingMappings.get(0);
                    firstMapping.setIeUserId(newUser.getUserId());
                    finalIeMappingRepository.save(firstMapping);
                }
            } else {
                FinalIeMapping newMapping = new FinalIeMapping();
                newMapping.setWorkflowTransitionId(latest.getWorkflowTransitionId());
                newMapping.setIeUserId(newUser.getUserId());
                newMapping.setCreatedOn(new java.util.Date());
                finalIeMappingRepository.save(newMapping);
            }
        }
    }

    @Override
    public com.sarthi.dto.PoItemCalculationDto getPoItemCalculationDetails(String callNo, String rawPoNo, String itemSrNo) {
        com.sarthi.dto.PoItemCalculationDto dto = new com.sarthi.dto.PoItemCalculationDto();
        dto.setCallNo(callNo);

        Double offeredQty = null;

        // 1. Resolve from callNo if provided
        if (callNo != null && !callNo.isBlank()) {
            // A) Check ERC Inspection Calls
            Optional<InspectionCall> icOpt = inspectionCallRepository.findFirstByIcNumber(callNo);
            if (icOpt.isPresent()) {
                InspectionCall ic = icOpt.get();
                if (rawPoNo == null || rawPoNo.isBlank()) rawPoNo = ic.getPoNo();
                if (itemSrNo == null || itemSrNo.isBlank()) itemSrNo = ic.getPoSerialNo();
                dto.setVendorName(ic.getCompanyName());

                // 1. Check RM details
                Optional<RmInspectionDetails> rmOpt = rmInspectionDetailsRepository.findByIcId(ic.getId());
                if (rmOpt.isPresent()) {
                    RmInspectionDetails rm = rmOpt.get();
                    if (rm.getOfferedQtyErc() != null && rm.getOfferedQtyErc() > 0) {
                        offeredQty = rm.getOfferedQtyErc().doubleValue();
                    } else if (rm.getTotalOfferedQtyMt() != null && rm.getTotalOfferedQtyMt().compareTo(BigDecimal.ZERO) > 0) {
                        offeredQty = rm.getTotalOfferedQtyMt().doubleValue();
                    }
                }

                // 2. Check Process details
                if (offeredQty == null) {
                    try {
                        int procSum = processInspectionDetailsRepository.sumOfferedQtyByIcId(ic.getId());
                        if (procSum > 0) {
                            offeredQty = (double) procSum;
                        }
                    } catch (Exception ignored) {}
                }

                // 3. Check Final details
                if (offeredQty == null) {
                    Optional<com.sarthi.entity.finalmaterial.FinalInspectionDetails> finOpt = finalInspectionDetailsRepository.findByIcId(ic.getId());
                    if (finOpt.isPresent() && finOpt.get().getTotalOfferedQty() != null && finOpt.get().getTotalOfferedQty() > 0) {
                        offeredQty = finOpt.get().getTotalOfferedQty().doubleValue();
                    }
                }
            }

            // B) Check Railpad Calls
            if (offeredQty == null && railInspectionCallRepository != null) {
                try {
                    Optional<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> ricOpt = railInspectionCallRepository.findByCallNo(callNo);
                    if (ricOpt.isPresent()) {
                        com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall ric = ricOpt.get();
                        if (rawPoNo == null || rawPoNo.isBlank()) rawPoNo = ric.getPoNo();
                        if (itemSrNo == null || itemSrNo.isBlank()) itemSrNo = ric.getPoSr();
                        if (ric.getTotalQty() != null) {
                            offeredQty = ric.getTotalQty().doubleValue();
                        }
                    }
                } catch (Exception ignored) {}
            }

            // C) Check Sleeper Calls
            if (offeredQty == null && sleeperInspectionCallRepository != null) {
                try {
                    Optional<com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall> sicOpt = sleeperInspectionCallRepository.findByCallNo(callNo);
                    if (sicOpt.isPresent()) {
                        com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall sic = sicOpt.get();
                        if (rawPoNo == null || rawPoNo.isBlank()) rawPoNo = sic.getPoNo();
                        if (itemSrNo == null || itemSrNo.isBlank()) itemSrNo = sic.getSrNo();
                        if (sic.getTotalOffered() != null) {
                            offeredQty = sic.getTotalOffered().doubleValue();
                        }
                    }
                } catch (Exception ignored) {}
            }
        }

        // 2. Parse bare PO No and itemSrNo
        String barePoNo = rawPoNo;
        String cleanItemSrNo = itemSrNo;

        if (rawPoNo != null && rawPoNo.contains("/")) {
            String[] parts = rawPoNo.split("/");
            if (parts.length >= 2) {
                barePoNo = parts[parts.length - 2].trim();
                if (cleanItemSrNo == null || cleanItemSrNo.isBlank()) {
                    cleanItemSrNo = parts[parts.length - 1].trim();
                }
            } else {
                barePoNo = parts[0].trim();
            }
        }
        if (cleanItemSrNo != null && cleanItemSrNo.contains("/")) {
            String[] parts = cleanItemSrNo.split("/");
            cleanItemSrNo = parts[parts.length - 1].trim();
        }

        dto.setRawPoNo(rawPoNo);
        dto.setBarePoNo(barePoNo);
        dto.setItemSrNo(cleanItemSrNo);

        // 3. Lookup in PoHeader and PoItem
        if (barePoNo != null && !barePoNo.isBlank()) {
            Optional<PoHeader> phOpt = poHeaderRepository.findFirstByPoNo(barePoNo);
            if (phOpt.isPresent()) {
                PoHeader ph = phOpt.get();
                dto.setRlyShortName(ph.getRlyShortName());
                if (dto.getVendorName() == null) dto.setVendorName(ph.getFirmDetails());
                if (ph.getPoDate() != null) {
                    dto.setPoDate(ph.getPoDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
                }

                // Determine Category (A, B, C)
                LocalDate cutoff = LocalDate.of(2022, 11, 25);
                String cat = "B";
                if (ph.getRlyCd() != null && ph.getRlyCd().toUpperCase().contains("NON")) {
                    cat = "C";
                } else if (ph.getPoNo() != null && ph.getPoNo().toUpperCase().startsWith("LOA")) {
                    cat = "A";
                } else if (ph.getPoDate() != null && ph.getPoDate().toLocalDate().isBefore(cutoff)) {
                    cat = "A";
                }
                dto.setPoCategory(cat);
                if (ph.getItems() != null) {
                    dto.setPoTotalValue(ph.getItems().stream()
                            .map(PoItem::getValue).filter(java.util.Objects::nonNull)
                            .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, java.math.RoundingMode.HALF_UP));
                }

                // Fetch PoItem
                PoItem matchedItem = null;
                if (cleanItemSrNo != null && !cleanItemSrNo.isBlank()) {
                    Optional<PoItem> piOpt = poItemRepository.findFirstByPoHeader_PoNoAndItemSrNo(barePoNo, cleanItemSrNo);
                    if (piOpt.isPresent()) {
                        matchedItem = piOpt.get();
                    } else if (ph.getItems() != null) {
                        for (PoItem pi : ph.getItems()) {
                            if (pi.getItemSrNo() != null) {
                                if (pi.getItemSrNo().equalsIgnoreCase(cleanItemSrNo)) {
                                    matchedItem = pi; break;
                                }
                                try {
                                    if (Integer.parseInt(pi.getItemSrNo().trim()) == Integer.parseInt(cleanItemSrNo.trim())) {
                                        matchedItem = pi; break;
                                    }
                                } catch (Exception ignored) {}
                            }
                        }
                    }
                }
                if (matchedItem == null && ph.getItems() != null && !ph.getItems().isEmpty()) {
                    matchedItem = ph.getItems().get(0);
                }

                if (matchedItem != null) {
                    dto.setItemSrNo(matchedItem.getItemSrNo());
                    dto.setPoQty(matchedItem.getQty());
                    BigDecimal val = matchedItem.getValue() != null ? matchedItem.getValue() : matchedItem.getBasicValue();
                    dto.setPoValue(val != null ? val.setScale(2, java.math.RoundingMode.HALF_UP) : null);
                    
                    BigDecimal r = matchedItem.getRate();
                    if (r == null && val != null && matchedItem.getQty() != null && matchedItem.getQty() > 0) {
                        r = val.divide(BigDecimal.valueOf(matchedItem.getQty()), 4, java.math.RoundingMode.HALF_UP);
                    }
                    dto.setRate(r != null ? r.setScale(2, java.math.RoundingMode.HALF_UP) : null);

                    if (offeredQty != null && r != null) {
                        dto.setOfferedQty(offeredQty);
                        dto.setMaterialValue(r.multiply(BigDecimal.valueOf(offeredQty)).setScale(2, java.math.RoundingMode.HALF_UP));
                    }
                }
            }
        }

        return dto;
    }

    @Transactional
    public void deleteInspectionCompleteRequest(
            String requestId,
            Integer deletedBy) {

        // ---------------------------------------------------------
        // 0. Validate request ID
        // ---------------------------------------------------------
        if (requestId == null || requestId.trim().isEmpty()) {
            throw new IllegalArgumentException("Request ID is required");
        }

        final String normalizedRequestId =
                requestId.trim().toUpperCase();

        // ---------------------------------------------------------
        // 1. Validate request ID prefix
        // ---------------------------------------------------------
        String requestType;

        if (normalizedRequestId.startsWith("EF")) {
            requestType = "EF";
        } else if (normalizedRequestId.startsWith("ER")) {
            requestType = "ER";
        } else if (normalizedRequestId.startsWith("EP")) {
            requestType = "EP";
        } else {
            throw new IllegalArgumentException(
                    "Unsupported request ID prefix: "
                            + normalizedRequestId);
        }

        // ---------------------------------------------------------
        // 2. Get all workflow transitions for this request ID
        // ---------------------------------------------------------
        List<WorkflowTransition> allTransitions =
                workflowTransitionRepository
                        .findByRequestIdOrderByWorkflowTransitionIdAsc(
                                normalizedRequestId);

        if (allTransitions == null || allTransitions.isEmpty()) {
            throw new RuntimeException(
                    "No workflow transition found for request ID: "
                            + normalizedRequestId);
        }

        // ---------------------------------------------------------
        // 3. Define allowed completion & IC issued statuses to delete/rollback
        // ---------------------------------------------------------
        Set<String> postInspectionStatuses = Set.of(
                "INSPECTION_COMPLETE_CONFIRM",
                "GENERATE_IC",
                "DSC_SIGN_IC",
                "ISSUE_IC",
                "IC_ISSUED",
                "IC_GENERATION"
        );

        WorkflowTransition latestTransition = allTransitions.get(allTransitions.size() - 1);
        String latestStatus = latestTransition.getStatus() != null ? latestTransition.getStatus().toUpperCase() : "";

        if (!postInspectionStatuses.contains(latestStatus)) {
            throw new IllegalStateException(
                    "Request " + normalizedRequestId
                            + " cannot be deleted. Latest transition status is: "
                            + latestTransition.getStatus());
        }

        // ---------------------------------------------------------
        // 4. Get inspection complete details if present
        // ---------------------------------------------------------
        Optional<InspectionCompleteDetails> inspectionDetailsOpt =
                inspectionCompleteDetailsRepository
                        .findByCallNo(normalizedRequestId);

        String certificateNo = inspectionDetailsOpt.map(InspectionCompleteDetails::getCertificateNo).orElse(null);
        String poNo = inspectionDetailsOpt.map(InspectionCompleteDetails::getPoNo).orElse(null);
        LocalDateTime inspectionCreatedOn = inspectionDetailsOpt.map(InspectionCompleteDetails::getCreatedOn).orElse(null);

        // ---------------------------------------------------------
        // 5. Collect all post-inspection transitions to delete (working backwards)
        // ---------------------------------------------------------
        List<WorkflowTransition> transitionsToDelete = new ArrayList<>();
        for (int i = allTransitions.size() - 1; i >= 0; i--) {
            WorkflowTransition t = allTransitions.get(i);
            String st = t.getStatus() != null ? t.getStatus().toUpperCase() : "";
            if (postInspectionStatuses.contains(st)) {
                transitionsToDelete.add(t);
            } else {
                // Stop once we hit an active inspection / prior workflow state
                break;
            }
        }

        // ---------------------------------------------------------
        // 6. Record history and delete each post-inspection transition
        // ---------------------------------------------------------
        Date now = new Date();
        for (WorkflowTransition transition : transitionsToDelete) {
            WorkflowDeleteHistory history = new WorkflowDeleteHistory();

            // Request information
            history.setRequestId(normalizedRequestId);
            history.setRequestType(requestType);

            // Workflow information
            history.setWorkflowTransitionId(transition.getWorkflowTransitionId());
            history.setWorkflowId(transition.getWorkflowId());
            history.setTransitionId(transition.getTransitionId());
            history.setCurrentRole(transition.getCurrentRole());
            history.setNextRole(transition.getNextRole());
            history.setCurrentRoleName(transition.getCurrentRoleName());
            history.setNextRoleName(transition.getNextRoleName());
            history.setStatus(transition.getStatus());
            history.setAction(transition.getAction());
            history.setRemarks(transition.getRemarks());
            history.setCreatedBy(transition.getCreatedBy());
            history.setModifiedBy(transition.getModifiedBy());
            history.setAssignedToUser(transition.getAssignedToUser());
            history.setJobStatus(transition.getJobStatus());
            history.setProcessIeUserId(transition.getProcessIeUserId());
            history.setWorkflowSequence(transition.getWorkflowSequence());
            history.setRio(transition.getRio());
            history.setSwiftCode(transition.getSwiftCode());
            history.setPrimarySwift(transition.getPrimarySwift());
            history.setTransitionCreatedDate(transition.getCreatedDate());

            // Inspection complete details
            history.setPoNo(poNo);
            history.setCertificateNo(certificateNo);
            history.setInspectionCreatedOn(inspectionCreatedOn);

            // Deletion audit information
            history.setDeletedBy(deletedBy);
            history.setDeletedOn(now);

            workflowDeleteHistoryRepository.save(history);

            // EF / transition mapping cleanup
            if (transition.getWorkflowTransitionId() != null) {
                finalIeMappingRepository
                        .deleteByWorkflowTransitionId(transition.getWorkflowTransitionId());
            }

            // Delete workflow transition
            workflowTransitionRepository.delete(transition);
        }

        // ---------------------------------------------------------
        // 7. Clean up IC edit records if they were generated
        // ---------------------------------------------------------
        if (certificateNo != null && !certificateNo.trim().isEmpty()) {
            rmIcEditRepository.findByIcNumber(certificateNo).ifPresent(rmIc -> {
                rmIc.setStatus("DELETED");
                rmIc.setDeletedBy(deletedBy);
                rmIcEditRepository.save(rmIc);
            });

            processIcEditRepository.findByIcNumber(certificateNo).ifPresent(processIc -> {
                processIc.setStatus("DELETED");
                processIc.setDeletedBy(deletedBy);
                processIcEditRepository.save(processIc);
            });

            finalIcEditRepository.findByIcNumber(certificateNo).ifPresent(finalIc -> {
                finalIc.setStatus("DELETED");
                finalIc.setDeletedBy(deletedBy);
                finalIcEditRepository.save(finalIc);
            });
        }

        // Also check by normalizedRequestId if IC number matched request id
        rmIcEditRepository.findByIcNumber(normalizedRequestId).ifPresent(rmIc -> {
            rmIc.setStatus("DELETED");
            rmIc.setDeletedBy(deletedBy);
            rmIcEditRepository.save(rmIc);
        });
        processIcEditRepository.findByIcNumber(normalizedRequestId).ifPresent(processIc -> {
            processIc.setStatus("DELETED");
            processIc.setDeletedBy(deletedBy);
            processIcEditRepository.save(processIc);
        });
        finalIcEditRepository.findByIcNumber(normalizedRequestId).ifPresent(finalIc -> {
            finalIc.setStatus("DELETED");
            finalIc.setDeletedBy(deletedBy);
            finalIcEditRepository.save(finalIc);
        });

        // Back to inspection: drop the saved IC form (RM / Process / Final IC save changes) too,
        // otherwise the next IC reloads the old lot quantities instead of the newly entered shifts.
        deleteIcSaveChanges(requestType, certificateNo, normalizedRequestId);

        // ---------------------------------------------------------
        // 8. Delete inspection complete details
        // ---------------------------------------------------------
        inspectionCompleteDetailsRepository
                .deleteByCallNo(normalizedRequestId);
    }


    @Transactional
    public void deleteEsignTransition(
            String requestId,
            Integer deletedBy) {

        // 1. Validate request ID
        if (requestId == null || requestId.trim().isEmpty()) {
            throw new IllegalArgumentException("Request ID is required");
        }

        final String normalizedRequestId = requestId.trim().toUpperCase();

        // 2. Validate request type
        String requestType;
        if (normalizedRequestId.startsWith("ER")) {
            requestType = "ER";
        } else if (normalizedRequestId.startsWith("EF")) {
            requestType = "EF";
        } else if (normalizedRequestId.startsWith("EP")) {
            requestType = "EP";
        } else {
            throw new IllegalArgumentException("Unsupported request ID: " + normalizedRequestId);
        }

        // 3. Get latest workflow transition
        WorkflowTransition dscSignTransition = workflowTransitionRepository
                .findTopByRequestIdOrderByWorkflowTransitionIdDesc(normalizedRequestId);

        if (dscSignTransition == null) {
            throw new IllegalStateException("Workflow transition not found for request ID: " + normalizedRequestId);
        }

        // 4. Validate latest transition
        String status = dscSignTransition.getStatus() != null ? dscSignTransition.getStatus().toUpperCase() : "";
        String action = dscSignTransition.getAction() != null ? dscSignTransition.getAction().toUpperCase() : "";
        boolean isSigned = status.contains("DSC_SIGN_IC") || status.contains("COMPLETED") || action.contains("DSC_SIGN_IC") || action.contains("SIGN");

        if (!isSigned) {
            throw new IllegalStateException(
                    "Request " + normalizedRequestId + " cannot be moved back to IC issuance. Latest status is: " + dscSignTransition.getStatus());
        }

        // 5. Save DSC_SIGN_IC history
        if (workflowDeleteHistoryRepository != null) {
            WorkflowDeleteHistory dscHistory = new WorkflowDeleteHistory();
            dscHistory.setRequestId(dscSignTransition.getRequestId());
            dscHistory.setWorkflowTransitionId(dscSignTransition.getWorkflowTransitionId());
            dscHistory.setWorkflowId(dscSignTransition.getWorkflowId());
            dscHistory.setTransitionId(dscSignTransition.getTransitionId());
            dscHistory.setCurrentRole(dscSignTransition.getCurrentRole());
            dscHistory.setNextRole(dscSignTransition.getNextRole());
            dscHistory.setCurrentRoleName(dscSignTransition.getCurrentRoleName());
            dscHistory.setNextRoleName(dscSignTransition.getNextRoleName());
            dscHistory.setStatus(dscSignTransition.getStatus());
            dscHistory.setAction(dscSignTransition.getAction());
            dscHistory.setRemarks(dscSignTransition.getRemarks());
            dscHistory.setCreatedBy(dscSignTransition.getCreatedBy());
            dscHistory.setModifiedBy(dscSignTransition.getModifiedBy());
            dscHistory.setAssignedToUser(dscSignTransition.getAssignedToUser());
            dscHistory.setJobStatus(dscSignTransition.getJobStatus());
            dscHistory.setProcessIeUserId(dscSignTransition.getProcessIeUserId());
            dscHistory.setWorkflowSequence(dscSignTransition.getWorkflowSequence());
            dscHistory.setRio(dscSignTransition.getRio());
            dscHistory.setSwiftCode(dscSignTransition.getSwiftCode());
            dscHistory.setPrimarySwift(dscSignTransition.getPrimarySwift());
            dscHistory.setTransitionCreatedDate(dscSignTransition.getCreatedDate());
            dscHistory.setDeletedBy(deletedBy);
            dscHistory.setDeletedOn(new Date());

            workflowDeleteHistoryRepository.save(dscHistory);
        }

        // 6. Retrieve IC Number
        String icNumber = null;
        if (inspectionCompleteDetailsRepository != null) {
            try {
                InspectionCompleteDetails inspectionDetails = inspectionCompleteDetailsRepository
                        .findByCallNo(normalizedRequestId)
                        .orElse(null);
                if (inspectionDetails != null && inspectionDetails.getCertificateNo() != null && !inspectionDetails.getCertificateNo().isBlank()) {
                    icNumber = inspectionDetails.getCertificateNo().trim();
                }
            } catch (Exception ex) {
                log.warn("Could not retrieve inspection complete details for {}: {}", normalizedRequestId, ex.getMessage());
            }
        }
        if (icNumber == null || icNumber.isBlank()) {
            icNumber = normalizedRequestId;
        }

        // 6a. Note the signed certificate files before their certificate_storage rows are deleted below
        final java.util.Set<String> certificateFiles = new java.util.LinkedHashSet<>();
        if (certificateStorageRepository != null) {
            certificateStorageRepository.findByIcNumber(icNumber).ifPresent(cs -> certificateFiles.add(cs.getFileName()));
            certificateStorageRepository.findByCallNumber(normalizedRequestId).ifPresent(cs -> certificateFiles.add(cs.getFileName()));
            certificateFiles.removeIf(f -> f == null || f.isBlank());
        }

        // 6b. IC save changes (draft values on the IC form) so the IC is issued afresh
        deleteIcSaveChanges(requestType, icNumber, normalizedRequestId);

        // 7. Delete in specific tables based on type
        if ("ER".equals(requestType)) {
            // ER: rm_ic_edit, certificate_storage
            if (rmIcEditRepository != null) {
                try {
                    rmIcEditRepository.findByIcNumber(icNumber).ifPresent(rmIcEditRepository::delete);
                    rmIcEditRepository.findFirstByIcNumber(icNumber).ifPresent(rmIcEditRepository::delete);
                    rmIcEditRepository.findByIcNumber(normalizedRequestId).ifPresent(rmIcEditRepository::delete);
                } catch (Exception ex) {
                    log.warn("Error deleting RM_IC for request {}: {}", normalizedRequestId, ex.getMessage());
                }
            }
            if (certificateStorageRepository != null) {
                try {
                    certificateStorageRepository.findByIcNumber(icNumber).ifPresent(certificateStorageRepository::delete);
                    certificateStorageRepository.findByCallNumber(normalizedRequestId).ifPresent(certificateStorageRepository::delete);
                } catch (Exception ex) {
                    log.warn("Error deleting CertificateStorage for request {}: {}", normalizedRequestId, ex.getMessage());
                }
            }
        } else if ("EP".equals(requestType)) {
            // EP: process_ic_edit, certificate_storage
            if (processIcEditRepository != null) {
                try {
                    processIcEditRepository.findByIcNumber(icNumber).ifPresent(processIcEditRepository::delete);
                    processIcEditRepository.findByIcNumber(normalizedRequestId).ifPresent(processIcEditRepository::delete);
                } catch (Exception ex) {
                    log.warn("Error deleting PROCESS_IC for request {}: {}", normalizedRequestId, ex.getMessage());
                }
            }
            if (certificateStorageRepository != null) {
                try {
                    certificateStorageRepository.findByIcNumber(icNumber).ifPresent(certificateStorageRepository::delete);
                    certificateStorageRepository.findByCallNumber(normalizedRequestId).ifPresent(certificateStorageRepository::delete);
                } catch (Exception ex) {
                    log.warn("Error deleting CertificateStorage for request {}: {}", normalizedRequestId, ex.getMessage());
                }
            }
        } else if ("EF".equals(requestType)) {
            // EF: final_ic_edit, certificate_storage (final_ie_mapping is cleared for all types below)
            if (finalIcEditRepository != null) {
                try {
                    finalIcEditRepository.findByIcNumber(icNumber).ifPresent(finalIcEditRepository::delete);
                    finalIcEditRepository.findByIcNumber(normalizedRequestId).ifPresent(finalIcEditRepository::delete);
                } catch (Exception ex) {
                    log.warn("Error deleting FINAL_IC for request {}: {}", normalizedRequestId, ex.getMessage());
                }
            }
            if (certificateStorageRepository != null) {
                try {
                    certificateStorageRepository.findByIcNumber(icNumber).ifPresent(certificateStorageRepository::delete);
                    certificateStorageRepository.findByCallNumber(normalizedRequestId).ifPresent(certificateStorageRepository::delete);
                } catch (Exception ex) {
                    log.warn("Error deleting CertificateStorage for request {}: {}", normalizedRequestId, ex.getMessage());
                }
            }
        }

        // 8. final_ie_mapping rows point at this transition (FK_FINAL_IE_WT) for ER, EP and EF alike;
        //    remove them first or MySQL rejects the transition delete.
        if (finalIeMappingRepository != null && dscSignTransition.getWorkflowTransitionId() != null) {
            finalIeMappingRepository.deleteByWorkflowTransitionId(dscSignTransition.getWorkflowTransitionId());
        }

        // 9. Delete ONLY the DSC_SIGN_IC workflow transition
        workflowTransitionRepository.delete(dscSignTransition);

        // 10. Remove the signed PDFs from Azure only after the DB changes commit (a rollback keeps the files)
        if (!certificateFiles.isEmpty() && azureBlobStorageService != null) {
            Runnable deleteFiles = () -> certificateFiles.forEach(fileName -> {
                try {
                    boolean deleted = azureBlobStorageService.deleteFile(fileName);
                    log.info("E-sign delete {}: certificate blob {} removed={}", normalizedRequestId, fileName, deleted);
                } catch (Exception ex) {
                    log.warn("E-sign delete {}: could not remove certificate blob {}: {}", normalizedRequestId, fileName, ex.getMessage());
                }
            });
            if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
                org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                        new org.springframework.transaction.support.TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                deleteFiles.run();
                            }
                        });
            } else {
                deleteFiles.run();
            }
        }
    }

    /** Deletes the saved IC form values (RM / Process / Final) by IC number and by call number. */
    private void deleteIcSaveChanges(String requestType, String icNumber, String callNo) {
        java.util.Set<String> keys = new java.util.LinkedHashSet<>(java.util.Arrays.asList(icNumber, callNo));
        for (String key : keys) {
            if (key == null || key.isBlank()) continue;
            switch (requestType) {
                case "ER" -> { if (rmIcSaveChangesRepository != null) rmIcSaveChangesRepository.findByIcNumber(key).ifPresent(rmIcSaveChangesRepository::delete); }
                case "EP" -> { if (processIcSaveChangesRepository != null) processIcSaveChangesRepository.findByIcNumber(key).ifPresent(processIcSaveChangesRepository::delete); }
                case "EF" -> { if (finalIcSaveChangesRepository != null) finalIcSaveChangesRepository.findByIcNumber(key).ifPresent(finalIcSaveChangesRepository::delete); }
                default -> { }
            }
        }
    }

    /**
     * Vendor id stored on cancellation details / liabilities: the call's vendor id without ':' (e.g. "3763"),
     * never the company name the screen sends; the request value is used only when the call is not found.
     */
    private static String cancellationVendorId(InspectionCall call, String requestVendorCode) {
        String id = call != null ? call.getVendorId() : null;
        if (id == null || id.isBlank()) id = requestVendorCode;
        return id == null ? "" : id.replace(":", "").trim();
    }

    private static boolean samePaymentBlockIdentifier(String first, String second) {
        return first != null && second != null
                && first.replace(":", "").trim().equalsIgnoreCase(second.replace(":", "").trim());
    }

    @Override
    public List<com.sarthi.dto.CancelledPaymentCallDto> getCancelledCallsForPayment(String plantId, String vendorCode) {
        String effectivePlantId = (plantId != null && !plantId.trim().isEmpty() && !"1".equals(plantId.trim())) 
                ? plantId.replace(":", "").trim() : null;
        String effectiveVendorCode = (vendorCode != null && !vendorCode.trim().isEmpty()) 
                ? vendorCode.replace(":", "").trim() : null;

        // Never fall back to all vendors: a blank vendor code returned other vendors' cancelled calls
        // and blocked every vendor from raising calls.
        if (effectiveVendorCode == null || effectiveVendorCode.isBlank()) {
            log.warn("getCancelledCallsForPayment called without vendorCode (plantId={}); returning empty list", plantId);
            return new java.util.ArrayList<>();
        }

        java.util.LinkedHashSet<String> allCallNos = new java.util.LinkedHashSet<>();
        // vendor_code on cancellations/liabilities may be the vendor id (with or without ':') or the company name;
        // the queries also match through inspection_calls.vendor_id, so all three forms are found
        List<String> vendorIds = List.of(effectiveVendorCode, ":" + effectiveVendorCode);

        // 1. Preload cancellation details (Fast filtered by vendor if available)
        java.util.Map<String, CallCancellationDetail> cancelMap = new java.util.HashMap<>();
        if (callCancellationDetailRepository != null) {
            try {
                List<CallCancellationDetail> cancels = callCancellationDetailRepository.findForVendor(vendorIds);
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
                log.warn("Error reading call_cancellation_details: {}", ex.getMessage());
                throw new IllegalStateException("Unable to verify call cancellation charges.", ex);
            }
        }

        // 2. Preload vendor financial liabilities (Fast filtered by vendor if available)
        java.util.Map<String, VendorFinancialLiability> liabilityMap = new java.util.HashMap<>();
        if (vendorFinancialLiabilityRepository != null) {
            try {
                List<VendorFinancialLiability> liabs = vendorFinancialLiabilityRepository.findForVendor(vendorIds);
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
                log.warn("Error reading vendor_financial_liability: {}", ex.getMessage());
                throw new IllegalStateException("Unable to verify vendor cancellation payments.", ex);
            }
        }

        // If no candidate calls exist, return empty immediately (instant response)
        if (allCallNos.isEmpty()) {
            return new java.util.ArrayList<>();
        }

        List<String> callNoList = new java.util.ArrayList<>(allCallNos);

        // 3. Fast indexed batch fetch WorkflowTransitions for only these candidate calls
        java.util.Map<String, WorkflowTransition> txMap = new java.util.HashMap<>();
        if (workflowTransitionRepository != null && !callNoList.isEmpty()) {
            try {
                List<WorkflowTransition> txList = workflowTransitionRepository.findByRequestIdIn(callNoList);
                if (txList != null) {
                    txList.forEach(t -> {
                        if (t.getRequestId() != null && !t.getRequestId().isBlank()) {
                            String reqId = t.getRequestId().trim();
                            WorkflowTransition existing = txMap.get(reqId);
                            if (existing == null || (t.getWorkflowTransitionId() != null && (existing.getWorkflowTransitionId() == null || t.getWorkflowTransitionId() > existing.getWorkflowTransitionId()))) {
                                txMap.put(reqId, t);
                            }
                        }
                    });
                }
            } catch (Exception ex) {
                log.warn("Error reading workflow transitions: {}", ex.getMessage());
                throw new IllegalStateException("Unable to verify cancellation workflow status.", ex);
            }
        }

        // 4. Batch fetch InspectionCalls in a single query (Eliminates N+1)
        java.util.Map<String, InspectionCall> callMap = new java.util.HashMap<>();
        if (inspectionCallRepository != null && !callNoList.isEmpty()) {
            try {
                List<InspectionCall> calls = inspectionCallRepository.findByIcNumberIn(callNoList);
                if (calls != null) {
                    calls.forEach(c -> {
                        if (c.getIcNumber() != null) callMap.put(c.getIcNumber().trim(), c);
                    });
                }
            } catch (Exception ex) {
                log.warn("Error batch fetching InspectionCalls: {}", ex.getMessage());
                throw new IllegalStateException("Unable to resolve the Place of Inspection for cancelled calls.", ex);
            }
        }

        // 5. Batch fetch PoHeaders in a single query (Eliminates N+1)
        java.util.Set<String> poNos = new java.util.HashSet<>();
        callMap.values().forEach(c -> {
            if (c.getPoNo() != null && !c.getPoNo().isBlank()) {
                String barePoNo = c.getPoNo();
                if (barePoNo.contains("/")) {
                    barePoNo = barePoNo.split("/")[0].trim();
                }
                poNos.add(barePoNo);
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

        List<com.sarthi.dto.CancelledPaymentCallDto> result = new java.util.ArrayList<>();

        for (String callNo : allCallNos) {
            InspectionCall callEntity = callMap.get(callNo);
            WorkflowTransition latestTx = txMap.get(callNo);
            CallCancellationDetail cancelDetail = cancelMap.get(callNo);
            VendorFinancialLiability liability = liabilityMap.get(callNo);

            String callPlantId = (callEntity != null && callEntity.getPlaceOfInspection() != null) ? callEntity.getPlaceOfInspection() : null;

            // Apply vendor filter if provided
            if (effectiveVendorCode != null && !effectiveVendorCode.isBlank()) {
                boolean cancellationMatchesVendor = cancelDetail != null
                        && samePaymentBlockIdentifier(cancelDetail.getVendorCode(), effectiveVendorCode);
                boolean liabilityMatchesVendor = liability != null
                        && samePaymentBlockIdentifier(liability.getVendorCode(), effectiveVendorCode);
                boolean callMatchesVendor = callEntity != null
                        && samePaymentBlockIdentifier(callEntity.getVendorId(), effectiveVendorCode);
                if (!cancellationMatchesVendor && !liabilityMatchesVendor && !callMatchesVendor) {
                    continue;
                }
            }

            // Apply plant filter if provided
            if (effectivePlantId != null && !effectivePlantId.isBlank()) {
                if (!samePaymentBlockIdentifier(callPlantId, effectivePlantId)) {
                    continue;
                }
            }

            String cancellationVendorCode = cancelDetail != null ? cancelDetail.getVendorCode() : null;
            String liabilityVendorCode = liability != null ? liability.getVendorCode() : null;
            String inspectionVendorCode = callEntity != null ? callEntity.getVendorId() : null;
            String callVendorCode;
            if (effectiveVendorCode != null && !effectiveVendorCode.isBlank()
                    && samePaymentBlockIdentifier(cancellationVendorCode, effectiveVendorCode)) {
                callVendorCode = cancellationVendorCode;
            } else if (effectiveVendorCode != null && !effectiveVendorCode.isBlank()
                    && samePaymentBlockIdentifier(liabilityVendorCode, effectiveVendorCode)) {
                callVendorCode = liabilityVendorCode;
            } else if (effectiveVendorCode != null && !effectiveVendorCode.isBlank()
                    && samePaymentBlockIdentifier(inspectionVendorCode, effectiveVendorCode)) {
                callVendorCode = inspectionVendorCode;
            } else if (cancellationVendorCode != null && !cancellationVendorCode.isBlank()) {
                callVendorCode = cancellationVendorCode;
            } else if (liabilityVendorCode != null && !liabilityVendorCode.isBlank()) {
                callVendorCode = liabilityVendorCode;
            } else {
                callVendorCode = inspectionVendorCode;
            }

            double base = 0.0;
            boolean isNonChargeable = false;
            String cancelRemarks = (latestTx != null) ? latestTx.getRemarks() : null;
            String action = (latestTx != null) ? latestTx.getAction() : "CANCEL";
            Integer txId = (latestTx != null && latestTx.getWorkflowTransitionId() != null) ? latestTx.getWorkflowTransitionId() : 0;
            java.util.Date createdDate = (latestTx != null && latestTx.getCreatedDate() != null) ? latestTx.getCreatedDate() : new java.util.Date();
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

            com.sarthi.dto.CancelledPaymentCallDto dto = new com.sarthi.dto.CancelledPaymentCallDto();
            dto.setWorkflowTransitionId(txId);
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
                dto.setPoSr(callEntity.getPoSerialNo());
                // Call date = date the call was raised (EF-26111601 -> 2026-11-16), also sent to IBS as callRecvDt.
                // Was the desired inspection date, which made IBS bill lookup fail ("IC record not found").
                dto.setCallDate(callEntity.getCreatedAt() != null
                        ? String.valueOf(callEntity.getCreatedAt().toLocalDate())
                        : (callEntity.getDesiredInspectionDate() != null ? String.valueOf(callEntity.getDesiredInspectionDate()) : null));
                dto.setErcType(callEntity.getErcType());

                // Fetch Case No from preloaded PoHeaders map
                String rawPoNo = callEntity.getPoNo();
                String barePoNo = rawPoNo;
                if (barePoNo != null && barePoNo.contains("/")) {
                    barePoNo = barePoNo.split("/")[0].trim();
                }
                if (barePoNo != null) {
                    PoHeader header = poHeaderMap.get(barePoNo);
                    if (header != null && header.getCaseNo() != null) {
                        dto.setIbsCaseNo(header.getCaseNo());
                    }
                }
            }

            // Fetch call qty if available
            if (inspectionCallDetailsRepository != null) {
                try {
                    java.util.Optional<InspectionCallDetails> icdOpt = inspectionCallDetailsRepository.findByInspectionCallNo(callNo);
                    if (icdOpt.isPresent() && icdOpt.get().getCallQty() != null) {
                        dto.setOfferedQty(icdOpt.get().getCallQty().longValue());
                    }
                } catch (Exception ignored) {}
            }

            // Fetch IBS Call No
            String ibsCallNo = "";
            if (ibsCallRegistrationRepository != null) {
                try {
                    java.util.List<String> srNos = ibsCallRegistrationRepository.findSrNoByCallNumber(callNo);
                    if (srNos != null && !srNos.isEmpty() && srNos.get(0) != null) {
                        ibsCallNo = srNos.get(0).trim();
                    }
                } catch (Exception ex) {
                    log.warn("Could not fetch sr_no for call {}: {}", callNo, ex.getMessage());
                }
            }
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
            // Rejected calls carry a REJECTION_CHARGES liability (no cancellation details)
            boolean isRejection = liability != null && "REJECTION_CHARGES".equalsIgnoreCase(liability.getLiabilityType());
            if (isRejection) dto.setStatus("REJECTED");
            dto.setPaymentReason(isRejection ? "Rejection" : "Cancellation");
            dto.setChargeType(isRejection ? "Rejection" : "Cancellation");
            dto.setPaymentStatus(liabilityPaymentStatus);

            result.add(dto);
        }
        return result;
    }

    @Override
    public boolean isPlantBlockedForCallRaising(String plantId, String vendorCode) {
        List<com.sarthi.dto.CancelledPaymentCallDto> list = getCancelledCallsForPayment(plantId, vendorCode);
        for (com.sarthi.dto.CancelledPaymentCallDto item : list) {
            boolean isChargeable = (item.getTotalPayableAmount() != null && item.getTotalPayableAmount() > 0);
            if (!isChargeable && item.getCancelRemarks() != null) {
                String rem = item.getCancelRemarks().toUpperCase();
                if (rem.contains("CHARGEABLE") && !rem.contains("NON_CHARGEABLE") && !rem.contains("NON-CHARGEABLE")) {
                    isChargeable = true;
                }
            }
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
    public CallCancellationDetail getCancellationDetails(String callNo) {
        if (callNo == null || callNo.isBlank()) return null;
        if (callCancellationDetailRepository != null) {
            return callCancellationDetailRepository.findByCallNumber(callNo.trim()).orElse(null);
        }
        return null;
    }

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

        if (vendorFinancialLiabilityRepository != null) {
            java.util.Optional<VendorFinancialLiability> liabOpt =
                    vendorFinancialLiabilityRepository.findByCallNumber(cleanCallNo);

            VendorFinancialLiability liability;
            if (liabOpt.isPresent()) {
                liability = liabOpt.get();
            } else {
                liability = new VendorFinancialLiability();
                liability.setCallNumber(cleanCallNo);
                liability.setLiabilityType("CANCELLATION_CHARGES");

                if (callCancellationDetailRepository != null) {
                    callCancellationDetailRepository.findByCallNumber(cleanCallNo).ifPresent(cd -> {
                        if (cd.getFinalCancellationCharges() != null) {
                            liability.setAmount(cd.getFinalCancellationCharges());
                        } else if (cd.getCalculatedCharges() != null) {
                            liability.setAmount(cd.getCalculatedCharges());
                        }
                    });
                }
            }
            liability.setPaymentStatus("Approved by RITES Finance");
            vendorFinancialLiabilityRepository.saveAndFlush(liability);
            log.info("Payment marked as 'Approved by RITES Finance' for call {} via IBS verification.", cleanCallNo);
        }
    }

    /** Vendor code without the leading ':' and upper-cased, so ":1024626" and "1024626" find the same vendor. */
    private static String vendorKey(String code) {
        return code == null ? null : code.trim().replaceFirst("^:+", "").toUpperCase();
    }

    /** Vendor codes as stored in vendor_master (with ':') plus the bare form some calls carry (e.g. diversion calls). */
    private static List<String> withVendorCodeVariants(List<String> codes) {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        for (String c : codes) {
            if (c == null || c.isBlank()) continue;
            String bare = c.trim().replaceFirst("^:+", "");
            out.add(c.trim());
            out.add(bare);
            out.add(":" + bare);
        }
        return new java.util.ArrayList<>(out);
    }

}