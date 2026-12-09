package com.sarthi.Sms.service.Impl;

import com.sarthi.Sms.constant.RailMillAppConstant;
import com.sarthi.Sms.dto.sms.common.DutyStatusResDto;
import com.sarthi.Sms.dto.sms.common.EndDutyReqDto;
import com.sarthi.Sms.dto.sms.common.ReportReqDto;
import com.sarthi.Sms.dto.sms.common.StartDutyReqDto;
import com.sarthi.Sms.dto.sms.common.StartDutyResDto;
import com.sarthi.Sms.dto.welding.*;
import com.sarthi.Sms.entity.rolling.RollingDutyEntity;
import com.sarthi.Sms.entity.welding.*;
import com.sarthi.Sms.exception.SmsErrorDetails;
import com.sarthi.Sms.exception.SmsInvalidArgumentException;
import com.sarthi.Sms.exception.SmsResourceNotFoundException;
import com.sarthi.Sms.repository.welding.*;
import com.sarthi.Sms.service.DutySequenceService;
import com.sarthi.Sms.service.WeldingService;
import com.sarthi.Sms.util.RailMillCommonUtils;
import com.sarthi.Sms.util.DutyEnum;
import org.hibernate.annotations.Fetch;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class WeldingServiceImpl implements WeldingService {

    @Autowired
    private WeldingInspectionDutyRepository wdtyr;

    @Autowired
    private DutySequenceService dss;

    @Autowired
    private WeldingMasterRepository wmr;

    @Autowired
    private WeldingDetailRepository wdr;

    @Autowired
    private WeldingDutyRelationRepository wrr;

    @Autowired
    private WeldingHardnessRepository whr;

    @Autowired
    private WeldingTestSampleRepository wtsr;

    @Autowired
    private WeldingTltRepository wtr;

    @Autowired
    private WeldingMicroRepository wmir;

    @Autowired
    private WeldingMacroRepository wmar;

    @Override
    @Transactional
    public StartDutyResDto startDuty(String authHeader, StartDutyReqDto request) {
        String userId = RailMillCommonUtils.getUserIdFromAuthHeader(authHeader);

        WeldingInspectionDutyEntity entity = new WeldingInspectionDutyEntity();

        DutyStatusResDto dutyStatus = checkDutyStatus(authHeader);

        if (dutyStatus.getIsDutyInProgess()) {
            throw new SmsInvalidArgumentException(new SmsErrorDetails(
                    RailMillAppConstant.USER_ALREADY_EXISTS,
                    RailMillAppConstant.USER_ALREADY_EXISTS,
                    RailMillAppConstant.ERROR_TYPE_VALIDATION,
                    "Cannot start new duty. Previous duty is already in progress"));
        }

        LocalDate date = RailMillCommonUtils.convertStringToDateObject(request.getStartDate());
        com.sarthi.Sms.util.RailMillDutyRules.validateWelding(date, request.getShift(), request.getOrganisation(), request.getMill());
        String dutyId = dss.generateDutyId(DutyEnum.WLD, date);
        entity.setDutyId(dutyId);
        entity.setUserId(userId);
        entity.setDate(date);
        entity.setStartTime(LocalDateTime.now());
        entity.setShift(request.getShift());
        entity.setWeldingLine(request.getWeldingLine());
        entity.setRailGrade(request.getRailGrade());
        entity.setRailSection(request.getRailSection());
        entity.setMill(request.getMill());
        entity.setOrganisation(request.getOrganisation().trim().toUpperCase());

        wdtyr.save(entity);

        StartDutyResDto startDutyResDto = new StartDutyResDto();
        startDutyResDto.setDutyId(entity.getDutyId());
        startDutyResDto.setStartTime(RailMillCommonUtils.extractTime(entity.getStartTime()));
        startDutyResDto.setRailGrade(entity.getRailGrade());
        startDutyResDto.setRailSection(entity.getRailSection());
        startDutyResDto.setWeldingLine(entity.getWeldingLine());
        startDutyResDto.setMill(entity.getMill());
        startDutyResDto.setOrganisation(entity.getOrganisation());
        startDutyResDto.setShift(entity.getShift());
        startDutyResDto.setDate(RailMillCommonUtils.convertDateToString(entity.getDate()));

        return startDutyResDto;
    }

    @Override
    @Transactional
    public void endDuty(EndDutyReqDto req) {
        WeldingInspectionDutyEntity weldingDutyEntity = wdtyr.findById(req.getDutyId())
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(RailMillAppConstant.ERROR_CODE_RESOURCE,
                                RailMillAppConstant.ERROR_TYPE_CODE_RESOURCE,
                                RailMillAppConstant.ERROR_TYPE_RESOURCE,
                                "No duties found for the provided duty ID.")));

        // Check if duty has already ended
        if (Objects.nonNull(weldingDutyEntity.getEndTime())) {
            throw new SmsInvalidArgumentException(new SmsErrorDetails(
                    RailMillAppConstant.ERROR_CODE_VALIDATION,
                    RailMillAppConstant.ERROR_TYPE_CODE_VALIDATION,
                    RailMillAppConstant.ERROR_TYPE_VALIDATION,
                    "Duty has already ended."));
        }

        // Set end time and remarks
        weldingDutyEntity.setEndTime(LocalDateTime.now());
        weldingDutyEntity.setShiftRemarks(req.getShiftRemarks());
        weldingDutyEntity.setMachineSNoHead(req.getMachineSNoHead());
        weldingDutyEntity.setMachineSNoFoot(req.getMachineSNoFoot());
        weldingDutyEntity.setProbeDetailsHead(req.getProbeDetailsHead());
        weldingDutyEntity.setProbeDetailsFoot(req.getProbeDetailsFoot());
        weldingDutyEntity.setProbeDbHead(req.getProbeDbHead());
        weldingDutyEntity.setProbeDbFoot(req.getProbeDbFoot());
        weldingDutyEntity.setRemarksHead(req.getRemarksHead());
        weldingDutyEntity.setRemarksFoot(req.getRemarksFoot());
        weldingDutyEntity.setJointsWeldedPrevShiftBsp1(req.getJointsWeldedPrevShiftBsp1());
        weldingDutyEntity.setJointsWeldedPrevShiftBsp2(req.getJointsWeldedPrevShiftBsp2());
        weldingDutyEntity.setJointsWeldedPrevShiftBsp4(req.getJointsWeldedPrevShiftBsp4());

        // Save the updated duty entity
        wdtyr.save(weldingDutyEntity);
    }

    @Override
    public DutyStatusResDto checkDutyStatus(String authorizationHeader) {
        String userId = RailMillCommonUtils.getUserIdFromAuthHeader(authorizationHeader);
        String dutyId = wdtyr.checkDutyStatus(userId);

        DutyStatusResDto dutyProgressResDto = new DutyStatusResDto();
        dutyProgressResDto.setDutyId(dutyId);
        dutyProgressResDto.setIsDutyInProgess(dutyId != null);

        return dutyProgressResDto;
    }

    @Override
    public StartDutyResDto getOngoingDutyDtls(String ah) {
        String userId = RailMillCommonUtils.getUserIdFromAuthHeader(ah);
        Optional<WeldingInspectionDutyEntity> rdeOpt = wdtyr.getOngoingDutyDtls(userId);

        StartDutyResDto sdrd = new StartDutyResDto();
        if (rdeOpt.isPresent()) {
            WeldingInspectionDutyEntity rde = rdeOpt.get();
            sdrd.setDate(RailMillCommonUtils.convertDateToString(rde.getDate()));
            sdrd.setShift(rde.getShift());
            sdrd.setMill(rde.getMill());
            sdrd.setOrganisation(rde.getOrganisation());
            sdrd.setRailGrade(rde.getRailGrade());
            sdrd.setRailSection(rde.getRailSection());
            sdrd.setDutyId(rde.getDutyId());
            sdrd.setStartTime(RailMillCommonUtils.extractTime(rde.getStartTime()));
        }

        return sdrd;
    }

    @Override
    @Transactional
    public void saveWeldingInspection(String authorizationHeader, WeldingInspectionDto requestDto) {

        // Save welding_inspection_master
        WeldingMasterEntity master = new WeldingMasterEntity();

        master.setDutyId(requestDto.getDutyId());
        master.setPanelId(requestDto.getPanelId());
        master.setNoOfJoints(requestDto.getNoOfJoints());
        master.setPanelLength(requestDto.getPanelLength());
        master.setPanelDecision(requestDto.getPanelDecision());
        master.setPanelRemark(requestDto.getPanelRemark());
        master.setFrontResult(requestDto.getFrontResult());
        master.setBackResult(requestDto.getBackResult());
        master.setFrontResultReasonForNotOk(requestDto.getFrontResultReasonForNotOk());
        master.setBackResultReasonForNotOk(requestDto.getBackResultReasonForNotOk());
        master.setFrontRemark(requestDto.getFrontRemark());
        master.setBackRemark(requestDto.getBackRemark());

        master = wmr.save(master);

        // Save welding_duty_inspection_relation
        WeldingDutyRelationEntity relation = new WeldingDutyRelationEntity();

        // Create and set the embedded primary key
        WeldingDutyInspectionRelationKey relationKey = new WeldingDutyInspectionRelationKey();
        relationKey.setDutyId(requestDto.getDutyId());
        relationKey.setInspectionMasterId(master.getInspectionMasterId());

        // Set the embedded key in the relation entity
        relation.setId(relationKey);
        relation.setPanelDecision(requestDto.getPanelDecision());

        // Save the relation entity
        wrr.save(relation);

        // Save welding_inspection_detail records based on number_of_joints
        // for (int i = 0; i < requestDto.getNoOfJoints(); i++) {
        for (WeldingDetailDto detailDto : requestDto.getWeldList()) {
            WeldingDetailEntity detail = new WeldingDetailEntity();
            detail.setJointNo(detailDto.getJointNo());
            detail.setInspectionMasterId(master.getInspectionMasterId());
            detail.setWeldParameter(detailDto.getWeldParameter());
            detail.setVisual(detailDto.getVisual());
            detail.setMarking(detailDto.getMarking());
            detail.setDimension(detailDto.getDimension());
            detail.setDimensionDetail(detailDto.getDimensionDetail());
            detail.setUsfd(detailDto.getUsfd());
            detail.setRailId1Length(detailDto.getRailId1Length());
            detail.setRailId2Length(detailDto.getRailId2Length());
            detail.setUsfdDetail(detailDto.getUsfdDetail());
            detail.setWeldOperator(detailDto.getWeldOperator());
            detail.setUsfdOperator(detailDto.getUsfdOperator());
            detail.setResult(detailDto.getResult());
            detail.setRailId1(detailDto.getRailId1());
            detail.setRailId2(detailDto.getRailId2());
            detail.setRemark(detailDto.getRemark());

            wdr.save(detail);
        }
    }

    

    @Override
    @Transactional(readOnly = true)
    public List<WeldingInspectionResponseDto> getDetailsByPanelDecision() {
        return wdr.findInspectionDetailsByPanelDecision();
    }

    @Override
    @Transactional
    public void updateWeldingInspection(String authorizationHeader, WeldingInspectionDto req) {
        // Extract user ID from authorization header
        // String userId = RailMillCommonUtils.getUserIdFromAuthHeader(authorizationHeader);

        // Fetch the existing WeldingMasterInspectionEntity by panelId
        // Optional<WeldingMasterInspectionEntity> existingMasterOpt =
        // wmr.findByPanelId(requestDto.getPanelId());
        // if (!existingMasterOpt.isPresent()) {
        // throw new SmsInvalidArgumentException(new SmsErrorDetails(
        // RailMillAppConstant.ERROR_CODE_VALIDATION,
        // RailMillAppConstant.ERROR_TYPE_CODE_VALIDATION,
        // RailMillAppConstant.ERROR_TYPE_VALIDATION,
        // "Panel ID not found in the database."));
        // }

        // // Validate the duty ID (assuming there's a WeldingInspectionDutyRepository)
        // WeldingInspectionDutyEntity dutyEntity =
        // wdtyr.findById(requestDto.getDutyId())
        // .orElseThrow(() -> new SmsInvalidArgumentException(new SmsErrorDetails(
        // RailMillAppConstant.ERROR_CODE_VALIDATION,
        // RailMillAppConstant.ERROR_TYPE_CODE_VALIDATION,
        // RailMillAppConstant.ERROR_TYPE_VALIDATION,
        // "Invalid Duty ID provided.")));

        // if (!dutyEntity.getUserId().equals(userId)) {
        // throw new SmsInvalidArgumentException(new SmsErrorDetails(
        // RailMillAppConstant.ERROR_CODE_VALIDATION,
        // RailMillAppConstant.ERROR_TYPE_CODE_VALIDATION,
        // RailMillAppConstant.ERROR_TYPE_VALIDATION,
        // "You are not authorized to update welding inspection for this duty ID."
        // ));
        // }

        // Update the WeldingMasterInspectionEntity fields with new details from the
        // request DTO

        WeldingMasterEntity wme = wmr.findByInspectionMasterId(req.getId())
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(RailMillAppConstant.ERROR_CODE_RESOURCE,
                                RailMillAppConstant.ERROR_TYPE_CODE_RESOURCE,
                                RailMillAppConstant.ERROR_TYPE_RESOURCE,
                                "No detail found for the provided id.")));
        wme.setNoOfJoints(req.getNoOfJoints());
        wme.setPanelLength(req.getPanelLength());
        wme.setPanelDecision(req.getPanelDecision());
        wme.setPanelRemark(req.getPanelRemark());
        wme.setFrontResult(req.getFrontResult());
        wme.setBackResult(req.getBackResult());
        wme.setFrontResultReasonForNotOk(req.getFrontResultReasonForNotOk());
        wme.setBackResultReasonForNotOk(req.getBackResultReasonForNotOk());
        wme.setFrontRemark(req.getFrontRemark());
        wme.setBackRemark(req.getBackRemark());

        // Save updated WeldingMasterInspectionEntity
        wme = wmr.save(wme);

        // Update the welding_duty_inspection_relation entity
        Optional<WeldingDutyRelationEntity> existingRelationOpt = wrr
                .findById_DutyIdAndId_InspectionMasterId(req.getDutyId(), wme.getInspectionMasterId());
        if (existingRelationOpt.isPresent()) {
            WeldingDutyRelationEntity wdire = existingRelationOpt.get();
            wdire.setPanelDecision(req.getPanelDecision());
            wrr.save(wdire);
        } else {
            // If no existing relation, create a new one
            WeldingDutyRelationEntity newRelation = new WeldingDutyRelationEntity();

            // Create and set the embedded primary key
            WeldingDutyInspectionRelationKey relationKey = new WeldingDutyInspectionRelationKey();
            relationKey.setDutyId(req.getDutyId());
            relationKey.setInspectionMasterId(req.getId());

            // Set the embedded key and other fields in the relation entity
            newRelation.setId(relationKey);
            newRelation.setPanelDecision(req.getPanelDecision());

            // Save the relation entity
            wrr.save(newRelation);

        }

        // Update or insert welding_inspection_detail records based on number_of_joints
        for (int i = 0; i < req.getNoOfJoints(); i++) {
            WeldingDetailDto detailDto = req.getWeldList().get(i);

            // Check if the detail already exists, update or insert accordingly
            Optional<WeldingDetailEntity> existingDetail = wdr
                    .findByJointNo(detailDto.getJointNo());
            WeldingDetailEntity detailEntity = existingDetail.isPresent() ? existingDetail.get()
                    : new WeldingDetailEntity();

            detailEntity.setJointNo(detailDto.getJointNo());
            detailEntity.setInspectionMasterId(wme.getInspectionMasterId());
            detailEntity.setWeldParameter(detailDto.getWeldParameter());
            detailEntity.setMarking(detailDto.getMarking());
            detailEntity.setDimension(detailDto.getDimension());
            detailEntity.setDimensionDetail(detailDto.getDimensionDetail());
            detailEntity.setUsfd(detailDto.getUsfd());
            detailEntity.setUsfdDetail(detailDto.getUsfdDetail());
            detailEntity.setWeldOperator(detailDto.getWeldOperator());
            detailEntity.setUsfdOperator(detailDto.getUsfdOperator());
            detailEntity.setResult(detailDto.getResult());
            detailEntity.setRailId1(detailDto.getRailId1());
            detailEntity.setRailId1Length(detailDto.getRailId1Length());
            detailEntity.setRailId2(detailDto.getRailId2());
            detailEntity.setRailId2Length(detailDto.getRailId2Length());
            detailEntity.setRemark(detailDto.getRemark());

            wdr.save(detailEntity);
        }
    }

    @Override
    @Transactional
    public void saveWeldingHardness(String authHeader, WeldingHardnessRequestDto request) {
        String userId = RailMillCommonUtils.getUserIdFromAuthHeader(authHeader);

        WeldingInspectionDutyEntity dutyEntity = wdtyr.findById(request.getDutyId())
                .orElseThrow(() -> new SmsInvalidArgumentException(new SmsErrorDetails(
                        RailMillAppConstant.ERROR_CODE_VALIDATION,
                        RailMillAppConstant.ERROR_TYPE_CODE_VALIDATION,
                        RailMillAppConstant.ERROR_TYPE_VALIDATION,
                        "Invalid Duty ID provided.")));

        if (!dutyEntity.getUserId().equals(userId)) {
            throw new SmsInvalidArgumentException(new SmsErrorDetails(
                    RailMillAppConstant.ERROR_CODE_VALIDATION,
                    RailMillAppConstant.ERROR_TYPE_CODE_VALIDATION,
                    RailMillAppConstant.ERROR_TYPE_VALIDATION,
                    "You are not authorized to add hardness data for this duty ID."));
        }

        WeldingHardnessEntity hardnessEntity = new WeldingHardnessEntity();
        WeldingHardnessKey hardnessId = new WeldingHardnessKey();
        hardnessId.setTestType(request.getTestType());
        hardnessId.setJointNo(request.getJointNo());
        hardnessEntity.setId(hardnessId);

        hardnessEntity.setMachineNo(request.getMachineNo());
        hardnessEntity.setParentHardnessL(request.getParentHardnessL());
        hardnessEntity.setParentHardnessR(request.getParentHardnessR());
        hardnessEntity.setHazHardnessL(request.getHazHardnessL());
        hardnessEntity.setHazHardnessR(request.getHazHardnessR());
        hardnessEntity.setDeviationL(request.getDeviationL());
        hardnessEntity.setDeviationR(request.getDeviationR());
        hardnessEntity.setRemark(request.getRemark());
        hardnessEntity.setDutyId(request.getDutyId());
        hardnessEntity.setCreatedAt(LocalDateTime.now());
        whr.save(hardnessEntity);
    }

    @Override
    @Transactional
    public void saveWeldingTlt(String authHeader, WeldingTltRequestDto request) {
        String userId = RailMillCommonUtils.getUserIdFromAuthHeader(authHeader);

        WeldingInspectionDutyEntity dutyEntity = wdtyr.findById(request.getDutyId())
                .orElseThrow(() -> new SmsInvalidArgumentException(new SmsErrorDetails(
                        RailMillAppConstant.ERROR_CODE_VALIDATION,
                        RailMillAppConstant.ERROR_TYPE_CODE_VALIDATION,
                        RailMillAppConstant.ERROR_TYPE_VALIDATION,
                        "Invalid Duty ID provided.")));

        if (!dutyEntity.getUserId().equals(userId)) {
            throw new SmsInvalidArgumentException(new SmsErrorDetails(
                    RailMillAppConstant.ERROR_CODE_VALIDATION,
                    RailMillAppConstant.ERROR_TYPE_CODE_VALIDATION,
                    RailMillAppConstant.ERROR_TYPE_VALIDATION,
                    "You are not authorized to add TLT data for this duty ID."));
        }

        WeldingTltEntity tltEntity = new WeldingTltEntity();
        WeldingTltKey tltId = new WeldingTltKey();
        tltId.setTestType(request.getTestType());
        tltId.setJointNumber(request.getJointNo());
        tltEntity.setId(tltId);
        tltEntity.setDeflection(request.getDeflection());
        tltEntity.setMachineNo(request.getMachineNo());
        tltEntity.setSpan(request.getSpan());
        tltEntity.setLoadApplied(request.getLoadApplied());
        tltEntity.setLoadAt20MmDeflection(request.getLoadAt20MmDeflection());
        tltEntity.setIsBroken(request.getIsBroken());
        tltEntity.setRemark(request.getRemark());
        tltEntity.setDutyId(request.getDutyId());
        tltEntity.setCreatedAt(LocalDateTime.now());

        wtr.save(tltEntity);
    }

    @Override
    @Transactional
    public void saveWeldingTestSample(String authHeader, WeldingTestSampleRequestDto request) {
        // String userId = RailMillCommonUtils.getUserIdFromAuthHeader(authHeader);

        // WeldingInspectionDutyEntity dutyEntity = wdtyr.findById(request.getDutyId())
        // .orElseThrow(() -> new SmsInvalidArgumentException(new SmsErrorDetails(
        // RailMillAppConstant.ERROR_CODE_VALIDATION,
        // RailMillAppConstant.ERROR_TYPE_CODE_VALIDATION,
        // RailMillAppConstant.ERROR_TYPE_VALIDATION,
        // "Invalid Duty ID provided.")));

        // if (!dutyEntity.getUserId().equals(userId)) {
        // throw new SmsInvalidArgumentException(new SmsErrorDetails(
        // RailMillAppConstant.ERROR_CODE_VALIDATION,
        // RailMillAppConstant.ERROR_TYPE_CODE_VALIDATION,
        // RailMillAppConstant.ERROR_TYPE_VALIDATION,
        // "You are not authorized to add test samples for this duty ID."));
        // }

        WeldingTestSampleEntity sampleEntity = new WeldingTestSampleEntity();
        WeldingTestSampleKey sampleId = new WeldingTestSampleKey();
        sampleId.setTestType(request.getTestType());
        sampleId.setJointNo(request.getJointNo());
        sampleEntity.setId(sampleId);

        sampleEntity.setRailGrade(request.getRailGrade());
        sampleEntity.setRailSection(request.getRailSection());
        sampleEntity.setPlant(request.getPlant());
        sampleEntity.setStatus(request.getStatus());
        sampleEntity.setDutyId(request.getDutyId());

        wtsr.save(sampleEntity);
    }

    @Override
    @Transactional
    public void deleteWeldInspection(Integer id){
        wmr.deleteById(id);
    }

    @Override
    public WeldingInspectionDto getWeldingDtl(Integer id) {
        WeldingMasterEntity wme = wmr.findById(id)
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(RailMillAppConstant.ERROR_CODE_RESOURCE,
                                RailMillAppConstant.ERROR_TYPE_CODE_RESOURCE,
                                RailMillAppConstant.ERROR_TYPE_RESOURCE,
                                "No detail found for the provided id.")));

        List<WeldingDetailEntity> wdeList = wdr.findByInspectionMasterId(id);

        WeldingInspectionDto wid = new WeldingInspectionDto();

        wid.setId(wme.getInspectionMasterId());
        wid.setBackRemark(wme.getBackRemark());
        wid.setBackResult(wme.getBackResult());
        wid.setBackResultReasonForNotOk(wme.getBackResultReasonForNotOk());
        wid.setDutyId(null);
        wid.setFrontRemark(wme.getFrontRemark());
        wid.setFrontResult(wme.getFrontResult());
        wid.setFrontResultReasonForNotOk(wme.getFrontResultReasonForNotOk());
        wid.setNoOfJoints(wme.getNoOfJoints());
        wid.setPanelDecision(wme.getPanelDecision());
        wid.setPanelId(wme.getPanelId());
        wid.setPanelLength(wme.getPanelLength());
        wid.setPanelRemark(wme.getPanelRemark());

        List<WeldingDetailDto> weldList = wdeList.stream().map(wde -> {
            WeldingDetailDto wdd = new WeldingDetailDto();

            wdd.setDimension(wde.getDimension());
            wdd.setDimensionDetail(wde.getDimensionDetail());
            wdd.setJointNo(wde.getJointNo());
            wdd.setMarking(wde.getMarking());
            wdd.setRailId1(wde.getRailId1());
            wdd.setRailId1Length(wde.getRailId1Length());
            wdd.setRailId2(wde.getRailId2());
            wdd.setRailId2Length(wde.getRailId2Length());
            wdd.setRemark(wde.getRemark());
            wdd.setResult(wde.getResult());
            wdd.setUsfd(wde.getUsfd());
            wdd.setUsfdDetail(wde.getUsfdDetail());
            wdd.setUsfdOperator(wde.getUsfdOperator());
            wdd.setVisual(wde.getVisual());
            wdd.setWeldOperator(wde.getWeldOperator());
            wdd.setWeldParameter(wde.getWeldParameter());

            return wdd;
        }).collect(Collectors.toList());

        wid.setWeldList(weldList);

        return wid;

    }

    @Override
    public List<WeldingTestResDto> getPendingTestSampleDtl() {
        List<Object[]> resObj = wtsr.findMissingRecords();
        return resObj.stream().map(obj -> {
            WeldingTestResDto res = new WeldingTestResDto();
            res.setTestType((String) obj[0]);
            res.setJointNo((String) obj[1]);
            res.setDate((String) obj[2]);
            res.setShift((String) obj[3]);
            res.setMachineNo((String) obj[4]);

            return res;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void saveMicro(WeldingMicroDto req) {
        WeldingMicroEntity wme = new WeldingMicroEntity();

        wme.setDutyId(req.getDutyId());
        wme.setIsMicroFree(req.getIsMicroFree());
        wme.setIsAstmCoarser(req.getIsAstmCoarser());
        wme.setRemarks(req.getRemarks());
        wme.setMachineNo(req.getMachineNo());
        wme.setId(new WeldingMicroId(req.getTestType(), req.getJointNo()));
        wme.setCreatedAt(LocalDateTime.now());
        wmir.save(wme);
    }

    @Override
    @Transactional
    public void saveMacro(WeldingMacroDto req) {
        WeldingMacroEntity wme = new WeldingMacroEntity();

        wme.setDutyId(req.getDutyId());
        wme.setHeadL(req.getHeadL());
        wme.setWebL(req.getWebL());
        wme.setFootL(req.getFootL());
        wme.setHeadR(req.getHeadR());
        wme.setWebR(req.getWebR());
        wme.setFootR(req.getFootR());
        wme.setRemarks(req.getRemarks());
        wme.setMachineNo(req.getMachineNo());
        wme.setId(new WeldingMacroId(req.getTestType(), req.getJointNo()));
        wme.setCreatedAt(LocalDateTime.now());
        wmar.save(wme);
    }

    @Override
    public List<RecentTestSummaryDto> getRecentTestSummary() {
        // List<Object[]> recentTestList = wtsr.getRecentAddedRecord();
        // List<Object[]> counterList = wtsr.getTestTypeJointCount();

        // Fetch the most recent records
        List<Object[]> recentRecords = wtsr.getRecentAddedRecord();

        // Fetch row counts for each joint_number
        List<Object[]> rowCounts = wtsr.getTestTypeJointCount();

        // Iterate through the list and print each row count entry
        rowCounts.forEach(row -> {
            String testType = (String) row[0]; // Assuming the first element is the joint_number
            Long rowCount = (Long) row[1]; // Assuming the second element is the row_count

            System.out.println("Test type: " + testType + ", Row count: " + rowCount);
        });

        // Combine results
        return recentRecords.stream().map(recentRecord -> {
            String jointNo = (String) recentRecord[0];
            // String date = (String) RailMillCommonUtils.convertDateToString((LocalDate)
            // recentRecord[1]);
            String date = RailMillCommonUtils.convertDateToString(((java.sql.Date) recentRecord[1]).toLocalDate());
            String shift = (String) recentRecord[2];
            String testType = (String) recentRecord[3];

            // Find the row count for this joint_no
            long rowCount = rowCounts.stream()
                    .filter(rowCountObj -> testType.equals(rowCountObj[0]))
                    .mapToLong(rowCountObj -> (long) rowCountObj[1])
                    .findFirst()
                    .orElse(0); // Default to 0 if no matching row count is found

            // Create the DTO and populate fields
            RecentTestSummaryDto dto = new RecentTestSummaryDto();
            dto.setJointNo(jointNo);
            dto.setDate(date);
            dto.setShift(shift);
            dto.setTestType(testType);
            dto.setCounter(rowCount);

            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    public List<WeldingMachineWiseCountDto> getMachineWiseTestCount() {
        List<Object[]> machineWiseCount = wtsr.getMachineWiseTestCount();
        return machineWiseCount.stream()
                .map(obj -> new WeldingMachineWiseCountDto(
                        (String) obj[0], // machineNumber
                        ((Number) obj[1]).longValue(), // tltCount
                        ((Number) obj[2]).longValue(), // hardnessCount
                        ((Number) obj[3]).longValue(), // macroCount
                        ((Number) obj[4]).longValue() // microCount
                )).collect(Collectors.toList());
    }

    @Override
    public List<TestSampleReportDto> getTestSampleReport(ReportReqDto req) {
        LocalDateTime startDate = RailMillCommonUtils.convertStringToDateObject(req.getStartDate()).atStartOfDay();
        LocalDateTime endDate = RailMillCommonUtils.convertStringToDateObject(req.getEndDate()).atTime(LocalTime.MAX);

        List<Object[]> resObjList = wtsr.getTestSampleReport(startDate, endDate);

        // Joints since last marking, per mill + welding line, as of the To date (one query for all lines)
        java.util.Map<String, Object[]> sinceByLine = new java.util.HashMap<>();
        for (Object[] s : wtsr.getJointsSinceLastMarking(endDate.toLocalDate())) {
            sinceByLine.put(s[0] + "|" + s[1], s);
        }

        return resObjList.stream().map(obj -> {
            TestSampleReportDto d = new TestSampleReportDto();
            String type = obj[5] == null ? "" : ((String) obj[5]).toUpperCase();
            String joint = (String) obj[6];
            String marked = obj[25] != null ? RailMillCommonUtils.convertDateToString(((java.sql.Date) obj[25]).toLocalDate()) : null;
            String status = (String) obj[7]; // pass / fail recorded on the marked sample

            d.setMill((String) obj[0]);
            d.setRailSection((String) obj[1]);
            d.setRailGrade((String) obj[2]);
            d.setInspectionWorkspot((String) obj[3]);
            d.setWeldingMachineNumber((String) obj[4]);
            d.setTestType(type);
            d.setMarkingDate(marked);
            d.setMarkingShift((String) obj[26]);
            d.setWeldingLine((String) obj[27]);
            switch (type) {
                case "TLT" -> {
                    d.setTltJointNo(joint);
                    d.setTltMarkingDateShift(marked == null ? null : marked + " " + obj[26]);
                    d.setTltTestingStatus(isOne(obj[8]) ? orDash(status) : "Pending");
                    d.setTltLoadDeflection((String) obj[9]);
                    d.setTltRemark((String) obj[10]);
                }
                case "HARDNESS" -> {
                    d.setHardnessJointNo(joint);
                    d.setHardnessMarkingDate(marked);
                    d.setHardnessTestingStatus(isOne(obj[11]) ? (String) obj[12] : "Pending");
                    d.setHardnessDeviation((String) obj[13]);
                    d.setHardnessRemark((String) obj[14]);
                }
                case "MACRO" -> {
                    d.setMacroMicroJointNo(joint);
                    d.setMacroMicroMarkingDate(marked);
                    d.setMacroMicroTestingStatus(isOne(obj[15]) ? orDash(status) : "Pending");
                    d.setMacroMicroHazFullRailFoot(mm(obj[16]));
                    d.setMacroMicroHazOneSideFoot(mm(obj[17]));
                    d.setMacroMicroRemark((String) obj[18]);
                }
                case "MICRO" -> {
                    d.setMacroMicroJointNo(joint);
                    d.setMacroMicroMarkingDate(marked);
                    d.setMicroResult(obj[19] != null ? (String) obj[19] : "Pending");
                    d.setMacroMicroTestingStatus(obj[19] != null ? orDash(status) : "Pending");
                    d.setMacroMicroRemark((String) obj[20]);
                }
                default -> { }
            }
            d.setRailLength1((BigDecimal) obj[21]);
            d.setRailLength2((BigDecimal) obj[22]);
            d.setIeName((String) obj[23]);
            d.setManufacturer((String) obj[24]);

            Object[] since = sinceByLine.get(obj[0] + "|" + obj[27]);
            if (since != null) {
                d.setJointsSinceTltHardness(since[2] != null && since[3] instanceof Number n ? n.longValue() : null);
                d.setJointsSinceMacro(since[4] != null && since[5] instanceof Number n ? n.longValue() : null);
            }
            return d;
        }).collect(Collectors.toList());
    }

    private static boolean isOne(Object v) {
        return v instanceof Number n && n.intValue() == 1;
    }

    private static String orDash(String v) {
        return v == null ? "-" : v;
    }

    /** foot reading in mm, e.g. "12.5 mm" */
    private static String mm(Object v) {
        return v == null ? null : (v instanceof BigDecimal b ? b.stripTrailingZeros().toPlainString() : v.toString()) + " mm";
    }

    @Override
    public List<NewWeldReportDto> getNewWeldingReport(ReportReqDto req){
        LocalDateTime startDate = RailMillCommonUtils.convertStringToDateObject(req.getStartDate()).atStartOfDay();
        LocalDateTime endDate = RailMillCommonUtils.convertStringToDateObject(req.getEndDate()).atTime(LocalTime.MAX);

        List<Object[]> resObjList = wmr.getNewWeldingReport(startDate, endDate);

        return resObjList.stream().map(obj -> new NewWeldReportDto(
                obj[0] != null ? RailMillCommonUtils.convertDateToString(((java.sql.Date) obj[0]).toLocalDate()) : null,  // macroMicroMarkingDate
                // (Long) obj[0],  // dateAndShift
                (String) obj[1],  // inspectionWorkspot
                (String) obj[2], // inspectionWorkspot
                (String) obj[3],  // railSection
                (String) obj[4],  // railGrade
                (String) obj[5],  // panelId
                (String) obj[6],  // jointNumber
                (String) obj[7],  // weldJointResult
                (String) obj[8],  // weldJointReason
                (String) obj[9],  // weldJointRemark
                (String) obj[10],  // railId1
                (String) obj[11], // railId2
                (Integer) obj[12], // panelLength
                (String) obj[13], // panelDecision
                (String) obj[14], // panelRemark
                (BigDecimal) obj[15], // weldingRailLength1
                (BigDecimal) obj[16], // weldingRailLength2
                (String) obj[17],     // ieName
                (String) obj[18]      // manufacturer
        )).collect(Collectors.toList());

    }

    @Override
    public List<WeldingSummaryReportDto> getWeldingSummary(ReportReqDto req){
        LocalDateTime startDate = RailMillCommonUtils.convertStringToDateObject(req.getStartDate()).atStartOfDay();
        LocalDateTime endDate = RailMillCommonUtils.convertStringToDateObject(req.getEndDate()).atTime(LocalTime.MAX);

        List<Object[]> resObjList = wmr.getWeldingSummaryReport(startDate, endDate);

        // One joint per row → one summary row per date + shift + section + grade + workspot + machine + rail length
        java.util.Map<String, WeldingSummaryReportDto> rows = new java.util.LinkedHashMap<>();
        java.util.Map<String, java.util.Set<String>> ies = new java.util.HashMap<>();
        for (Object[] o : resObjList) {
            String date = o[0] != null ? RailMillCommonUtils.convertDateToString(((java.sql.Date) o[0]).toLocalDate()) : null;
            String machine = weldingMachineOf((String) o[5]);
            String length = o[9] instanceof BigDecimal b ? b.stripTrailingZeros().toPlainString() : (o[9] == null ? null : o[9].toString());
            String key = String.join("|", String.valueOf(date), String.valueOf(o[1]), String.valueOf(o[2]), String.valueOf(o[3]),
                    String.valueOf(o[4]), String.valueOf(machine), String.valueOf(length), String.valueOf(o[13]));

            WeldingSummaryReportDto d = rows.computeIfAbsent(key, k -> {
                WeldingSummaryReportDto n = new WeldingSummaryReportDto();
                n.setDate(date);
                n.setShift((String) o[1]);
                n.setRailSection((String) o[2]);
                n.setRailGrade((String) o[3]);
                n.setInspectionWorkspot((String) o[4]);
                n.setWeldingMachineNumber(machine);
                n.setRailLength(length);
                n.setManufacturer((String) o[13]);
                return n;
            });

            d.setNumberOfJointsOfferedForInspection(d.getNumberOfJointsOfferedForInspection() + 1);
            Boolean dim = flag(o[7]);
            if (dim != null) {
                if (dim) d.setDimensionalCheckAccepted(d.getDimensionalCheckAccepted() + 1);
                else d.setDimensionalCheckRejected(d.getDimensionalCheckRejected() + 1);
            }
            Boolean ut = flag(o[8]);
            if (ut != null) {
                if (ut) d.setUtCheckAccepted(d.getUtCheckAccepted() + 1);
                else d.setUtCheckRejected(d.getUtCheckRejected() + 1);
            }
            String result = o[6] == null ? "" : ((String) o[6]).trim().toUpperCase();
            if (result.equals("OK") || result.equals("ACCEPTED")) {
                d.setNumberOfJointsAccepted(d.getNumberOfJointsAccepted() + 1);
            } else if (result.equals("REJECT") || result.equals("REJECTED") || result.equals("CUT & REWELD")) {
                d.setNumberOfJointsRejected(d.getNumberOfJointsRejected() + 1);
            }

            String panel = (String) o[10];
            if (panel != null && !d.getPanelIds().contains(panel)) {
                d.getPanelIds().add(panel);
                String decision = o[11] == null ? "" : ((String) o[11]).trim().toUpperCase();
                if (decision.equals("ACCEPTED")) d.getAcceptedPanelIds().add(panel);
                else if (decision.equals("REJECT") || decision.equals("REJECTED")) d.getRejectedPanelIds().add(panel);
            }
            if (o[12] != null) ies.computeIfAbsent(key, k -> new java.util.LinkedHashSet<>()).add((String) o[12]);
        }
        rows.forEach((key, d) -> {
            d.setNumberOfPanelsOfferedForInspection(d.getPanelIds().size());
            d.setNumberOfPanelsAccepted(d.getAcceptedPanelIds().size());
            d.setNumberOfPanelsRejected(d.getRejectedPanelIds().size());
            d.setIeName(String.join(", ", ies.getOrDefault(key, java.util.Set.of())));
        });
        return new ArrayList<>(rows.values());
    }

    /** Welding machine = joint number's suffix, e.g. 03421124BSP1 → BSP1 */
    private static String weldingMachineOf(String jointNo) {
        if (jointNo == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(BSP\\d+)$", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(jointNo.trim());
        return m.find() ? m.group(1).toUpperCase() : null;
    }

    /** MySQL BIT / TINYINT / BOOLEAN → Boolean (null stays null) */
    private static Boolean flag(Object v) {
        if (v == null) return null;
        if (v instanceof Boolean b) return b;
        if (v instanceof Number n) return n.intValue() != 0;
        if (v instanceof byte[] bytes) return bytes.length > 0 && bytes[0] != 0;
        return Boolean.parseBoolean(v.toString());
    }



    public List<WeldCombinedDto> getInspectionsByDutyId(String dutyId) {
        List<WeldingMasterEntity> masters = wmr.findByDutyId(dutyId);

        List<WeldCombinedDto> result = new ArrayList<>();

        for (WeldingMasterEntity master : masters) {
            WeldCombinedDto dto = new WeldCombinedDto();
            dto.setInspectionMasterId(master.getInspectionMasterId());
            dto.setPanelId(master.getPanelId());
            dto.setDutyId(master.getDutyId());
            dto.setNoOfJoints(master.getNoOfJoints());
            dto.setPanelLength(master.getPanelLength());
            dto.setPanelDecision(master.getPanelDecision());
            dto.setPanelRemark(master.getPanelRemark());
            dto.setFrontRemark(master.getFrontRemark());
            dto.setBackRemark(master.getBackRemark());
            dto.setFrontRemarkForNotOk(master.getFrontResultReasonForNotOk());
            dto.setBackRemarkForNotOk(master.getBackResultReasonForNotOk());
            dto.setFrontRemark(master.getFrontRemark());
            dto.setBackRemark(master.getBackRemark());
            dto.setFrontResult(master.getFrontResult());
            dto.setBackResult(master.getBackResult());


            List<WeldingDetailEntity> details = wmr.findDetailsByInspectionMasterId(master.getInspectionMasterId());
            List<WeldCombinedDto.WeldingDetailDto> detailDtos = details.stream().map(d -> {
                WeldCombinedDto.WeldingDetailDto detailDto = new WeldCombinedDto.WeldingDetailDto();
                detailDto.setJointNo(d.getJointNo());
                detailDto.setWeldParameter(d.getWeldParameter());
                detailDto.setMarking(d.getMarking());
                detailDto.setVisual(d.getVisual());
                detailDto.setDimension(d.getDimension());
                detailDto.setDimensionDetail(d.getDimensionDetail());
                detailDto.setUsfd(d.getUsfd());
                detailDto.setUsfdDetail(d.getUsfdDetail());
                detailDto.setWeldOperator(d.getWeldOperator());
                detailDto.setUsfdOperator(d.getUsfdOperator());
                detailDto.setResult(d.getResult());
                detailDto.setRailId1(d.getRailId1());
                detailDto.setRailId2(d.getRailId2());
                detailDto.setRailId1Length(d.getRailId1Length());
                detailDto.setRailId2Length(d.getRailId2Length());
                detailDto.setRemark(d.getRemark());
                return detailDto;
            }).toList();

            dto.setDetails(detailDtos);

            result.add(dto);
        }

        return result;
    }


}
