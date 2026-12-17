package com.sarthi.Sms.service.Impl;


import com.sarthi.Sms.dto.sms.*;
import com.sarthi.Sms.dto.sms.common.*;
import com.sarthi.Sms.entity.sms.*;
import com.sarthi.Sms.exception.SmsErrorDetails;
import com.sarthi.Sms.exception.SmsInvalidArgumentException;
import com.sarthi.Sms.exception.SmsResourceNotFoundException;
import com.sarthi.Sms.repository.sms.*;
import com.sarthi.Sms.service.DutySequenceService;
import com.sarthi.Sms.service.SmsService;

import com.sarthi.Sms.util.DutyEnum;
import com.sarthi.Sms.util.SmsCommonUtils;
import com.sarthi.Sms.util.SmsHeatStageEnum;
import com.sarthi.constant.AppConstant;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class SmsServiceImpl implements SmsService {

    @Autowired
    private SmsDutyRepository sdr;

    @Autowired
    private HeatDtlRepository hdr;

    @Autowired
    private DutySequenceService dss;

    @Autowired
    private DutyHeatRelationRepository dhrr;

    @Autowired
    private BloomDtlRepository bdr;

    @Autowired
    private HeatDtlSms2Repository hds2r;

    @Autowired
    private HeatDtlSms3Repository hds3r;

    @Autowired
    private DutyHeatSms2Repository dhs2r;

    @Autowired
    private DutyHeatSms3Repository dhs3r;

    @Autowired
    private BloomDtlSms2Repository bds2r;

    @Autowired
    private BloomDtlSms3Repository bds3r;

    @Override
    @Transactional
    public StartDutyResDto startDuty(String ah, StartDutyReqDto req) {
        SmsDutyEntity se = new SmsDutyEntity();
        Integer userId = SmsCommonUtils.getUserIdFromAuthHeader(ah);

        // check if a duty is already in progres
        DutyStatusResDto dsrd = checkDutyStatus(ah);
        if (dsrd.getIsDutyInProgess()) {
            throw new SmsInvalidArgumentException(new SmsErrorDetails(AppConstant.USER_ALREADY_EXISTS,
                    AppConstant.USER_ALREADY_EXISTS, AppConstant.ERROR_TYPE_VALIDATION,
                    "Cannot start new duty for the user. Previous duty already in progress"));
        }

        LocalDate date = SmsCommonUtils.convertStringToDateObject(req.getStartDate());

        String dutyId = dss.generateDutyId(DutyEnum.SMS, date);
        se.setDutyId(dutyId);
        se.setUserId(userId);
        se.setDate(date);
        se.setRailGrade(req.getRailGrade());
        se.setShift(req.getShift());
        se.setStartTime(LocalDateTime.now());
        se.setSms(req.getSms());
        se.setOrganisation(req.getOrganisation() != null ? req.getOrganisation().trim() : null);
        // Restarting the same shift (same IE, date, shift, SMS, organisation / manufacturer): keep the casting status chosen before
        sdr.findFirstByUserIdAndDateAndShiftAndSmsAndOrganisationAndEndTimeIsNotNullOrderByStartTimeDesc(
                        userId, date, req.getShift(), req.getSms(), se.getOrganisation())
                .map(SmsDutyEntity::getCastingStatus)
                .ifPresent(se::setCastingStatus);
        se = sdr.save(se);

        StartDutyResDto sdrd = new StartDutyResDto();
        sdrd.setDate(SmsCommonUtils.convertDateToString(se.getDate()));
        sdrd.setDutyId(se.getDutyId());
        sdrd.setShift(se.getShift());
        sdrd.setSms(se.getSms());
        sdrd.setStartTime(SmsCommonUtils.extractTime(se.getStartTime()));
        sdrd.setRailGrade(se.getRailGrade());
        sdrd.setOrganisation(se.getOrganisation());
        sdrd.setCastingStatus(se.getCastingStatus());
        return sdrd;
    }

    @Override
    @Transactional
    public void endDuty(EndDutyReqDto req) {
        SmsDutyEntity sde = sdr.findByDutyId(req.getDutyId())
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "No duties found for the provided duty id.")));

        if (Objects.nonNull(sde.getEndTime())) {
            throw new SmsInvalidArgumentException(
                    new SmsErrorDetails(
                            AppConstant.ERROR_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Duty already ended."));
        }
        boolean noCasting = Boolean.TRUE.equals(req.getNoCasting());
        if (noCasting && heatCount(sde) > 0) {
            throw new SmsInvalidArgumentException(new SmsErrorDetails(
                    AppConstant.ERROR_CODE_VALIDATION,
                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                    AppConstant.ERROR_TYPE_VALIDATION,
                    "Heats are recorded in this shift, so it cannot be ended as No Casting."));
        }
        sde.setShiftRemarks(req.getShiftRemarks());
        sde.setCastingStatus(noCasting ? "NO" : "YES");
        sde.setEndTime(LocalDateTime.now());
        sdr.save(sde);
    }

    @Override
    public DutyStatusResDto checkDutyStatus(String ah) {
        Integer userId = SmsCommonUtils.getUserIdFromAuthHeader(ah);
        String dutyId = sdr.checkDutyStatus(userId);
        DutyStatusResDto dsrd = new DutyStatusResDto();
        dsrd.setDutyId(dutyId);
        dsrd.setIsDutyInProgess(dutyId != null);

        return dsrd;
    }

    /** Heats worked in this duty (SMS 2 / SMS 3 duty-heat link tables). */
    private long heatCount(SmsDutyEntity sde) {
        return "SMS 2".equalsIgnoreCase(sde.getSms())
                ? dhs2r.countByDutyHeatRelationIdDutyId(sde.getDutyId())
                : dhs3r.countByDutyHeatRelationIdDutyId(sde.getDutyId());
    }

    /** First editable shift date: today or yesterday (IST); older shifts are read-only. */
    private static LocalDate editableFrom() {
        return LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).minusDays(1);
    }

    private static boolean isShiftEditable(SmsDutyEntity sde) {
        return sde.getDate() == null || !sde.getDate().isBefore(editableFrom());
    }

    private static void assertShiftEditable(SmsDutyEntity sde) {
        if (!isShiftEditable(sde)) {
            throw new SmsInvalidArgumentException(new SmsErrorDetails(
                    AppConstant.ERROR_CODE_VALIDATION,
                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                    AppConstant.ERROR_TYPE_VALIDATION,
                    "This shift is more than 1 day old and is read-only."));
        }
    }

    /** Heats (of the list) worked by an IE other than this duty's IE – their filled fields are locked. */
    private Set<String> heatsWorkedByOtherIe(SmsDutyEntity sde, Collection<String> heatNos) {
        if (heatNos.isEmpty()) return Set.of();
        return new HashSet<>(AppConstant.SMS_2.equalsIgnoreCase(sde.getSms())
                ? dhs2r.findHeatsWorkedByOtherIe(heatNos, sde.getUserId())
                : dhs3r.findHeatsWorkedByOtherIe(heatNos, sde.getUserId()));
    }

    /**
     * Stages (index 1–5) this IE may not change: filled first by another IE. Heats saved before the
     * stageN_filled_by columns have no owner: such a filled stage is locked if another IE worked the heat.
     */
    private static boolean[] lockedStages(SmsHeatStageData h, Integer userId, boolean workedByOtherIe) {
        boolean[] locked = new boolean[SmsHeatStageData.STAGE_COUNT + 1];
        for (int s = 1; s <= SmsHeatStageData.STAGE_COUNT; s++) {
            Integer by = h.getStageFilledBy(s);
            locked[s] = by != null ? !by.equals(userId) : workedByOtherIe && h.hasStageData(s);
        }
        return locked;
    }

    private static boolean[] stagesWithData(SmsHeatStageData h) {
        boolean[] had = new boolean[SmsHeatStageData.STAGE_COUNT + 1];
        for (int s = 1; s <= SmsHeatStageData.STAGE_COUNT; s++) had[s] = h.hasStageData(s);
        return had;
    }

    /** A stage that was empty and now has data is owned by the IE who filled it. */
    private static void claimNewStages(SmsHeatStageData h, boolean[] hadData, Integer userId) {
        for (int s = 1; s <= SmsHeatStageData.STAGE_COUNT; s++) {
            if (h.getStageFilledBy(s) == null && !hadData[s] && h.hasStageData(s)) h.setStageFilledBy(s, userId);
        }
    }

    /** Locked stage keeps its saved value; otherwise the request value is taken. */
    private static <T> T keepIfLocked(boolean locked, T current, T incoming) {
        return locked ? current : incoming;
    }

    private static List<Integer> toStageList(boolean[] locked) {
        List<Integer> stages = new ArrayList<>();
        for (int s = 1; s < locked.length; s++) if (locked[s]) stages.add(s);
        return stages;
    }

    @Override
    public StartDutyResDto getOngoingDutyDtls(String ah) {
        Integer userId = SmsCommonUtils.getUserIdFromAuthHeader(ah);
        Optional<SmsDutyEntity> sdeOpt = sdr.getOngoingDutyDtls(userId);

        StartDutyResDto sdrd = new StartDutyResDto();
        if (sdeOpt.isPresent()) {
            SmsDutyEntity sde = sdeOpt.get();
            sdrd.setDate(SmsCommonUtils.convertDateToString(sde.getDate()));
            sdrd.setDutyId(sde.getDutyId());
            sdrd.setShift(sde.getShift());
            sdrd.setSms(sde.getSms());
            sdrd.setStartTime(SmsCommonUtils.extractTime(sde.getStartTime()));
            sdrd.setRailGrade(sde.getRailGrade());
            sdrd.setOrganisation(sde.getOrganisation());
            sdrd.setCastingStatus(sde.getCastingStatus());
            sdrd.setHeatCount(heatCount(sde));
        }

        return sdrd;
    }

    @Override
    public ShiftSummaryResDto getSmsShiftSummaryDtls(String dutyId) {
        if (Objects.isNull(dutyId) || dutyId.isEmpty()) {
            throw new SmsInvalidArgumentException(new SmsErrorDetails(
                    AppConstant.ERROR_CODE_MISSING_FIELDS,
                    AppConstant.ERROR_TYPE_CODE_MISSING_FIELDS,
                    AppConstant.ERROR_TYPE_MISSING_FIELDS,
                    "Please pass dutyId parameter."));
        }

        // find ems functioning etc details from SmsDutyEntity
        SmsDutyEntity sde = sdr.findByDutyId(dutyId)
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "No duties found for the provided duty id.")));

        List<ShiftSummaryHeatDtlDto> hdl = new ArrayList<>();
        // Shift dated today / yesterday (IST): all IEs' heats of that shift; older: only this IE's own heats
        LocalDate recentFrom = editableFrom();

        if (sde.getSms().equalsIgnoreCase("SMS 2")) {
            List<HeatDtlSms2Entity> hds2eList = hds2r.findShiftSummaryHeats(dutyId, sde.getSms(), sde.getOrganisation(), recentFrom);
            hdl = hds2eList.stream().map(record -> {
                ShiftSummaryHeatDtlDto sshdd = new ShiftSummaryHeatDtlDto(record);
                return sshdd;
            }).collect((Collectors.toList()));


        } else {
            List<HeatDtlSms3Entity> hds3eList = hds3r.findShiftSummaryHeats(dutyId, sde.getSms(), sde.getOrganisation(), recentFrom);
            hdl = hds3eList.stream().map(record -> {
                ShiftSummaryHeatDtlDto sshdd = new ShiftSummaryHeatDtlDto(record);
                return sshdd;
            }).collect((Collectors.toList()));
        }

        // find heats worked in the current duty
        // step 1: find heat number associated with
        // the provided duty id in DutyHeatRelationEntity
        // List<DutyHeatRelationEntity> dutyHeatRelationEntityList = dhrr
        // .findByDutyHeatRelationIdDutyId(dutyId);

        // step 2 : find the heat dtls in HeatDtlEntity
        // List<ShiftSummaryHeatDtlDto> hdl = new ArrayList<ShiftSummaryHeatDtlDto>();
        // List<HeatDtlEntity> hdeList = hdr.findHeatDetailsNotInBloomDetails();
        // for (DutyHeatRelationEntity dhre : dutyHeatRelationEntityList) {
        // HeatDtlEntity hde = hdr
        // .findByHeatNo(dhre.getDutyHeatRelationId().getHeatNo())
        // .orElseThrow(() -> new ResourceNotFoundException(
        // new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
        // AppConstant.ERROR_TYPE_CODE_RESOURCE,
        // AppConstant.ERROR_TYPE_RESOURCE,
        // "No heat detail found for the provided heat number.")));
        // ShiftSummaryHeatDtlDto shiftSummaryHeatDtlDto = new
        // ShiftSummaryHeatDtlDto(hde);
        // hdl.add(shiftSummaryHeatDtlDto);

        // }

        // List<ShiftSummaryHeatDtlDto> hdl = hdeList.stream().map(record -> {
        // ShiftSummaryHeatDtlDto sshdd = new ShiftSummaryHeatDtlDto(record);
        // return sshdd;
        // }).collect((Collectors.toList()));

        Set<String> lockedHeats = heatsWorkedByOtherIe(sde,
                hdl.stream().map(ShiftSummaryHeatDtlDto::getHeatNo).collect(Collectors.toList()));
        hdl.forEach(h -> h.setFilledByOtherIe(lockedHeats.contains(h.getHeatNo())));

        // step 3: make a response and send
        ShiftSummaryResDto ssrd = new ShiftSummaryResDto();
        ssrd.setEditable(isShiftEditable(sde));
        ssrd.setAmlcFunctioning(sde.isAmlcFunctioning());
        ssrd.setDutyId(sde.getDutyId());
        ssrd.setEmsFunctioning(sde.isEmsFunctioning());
        ssrd.setHeatDtlList(hdl);
        ssrd.setHydrogenMeasurementAutomatic(sde.isHydrogenMeasurementAutomatic());
        ssrd.setLadleToTundishUsed(sde.isLadleToTundishUsed());
        ssrd.setMakeOfCastingPowder(sde.getMakeOfCastingPowder());
        ssrd.setMakeOfHydrisProbe(sde.getMakeOfHydrisProbe());
        ssrd.setSlagDetectorFunctioning(sde.isSlagDetectorFunctioning());
        ssrd.setTundishToMouldUsed(sde.isTundishToMouldUsed());

        // -----------------REQUIRES CHANGE WHEN CALIBRATION MODULE IS DONE----------
        ssrd.setHydrisClb(new HydrisClbResDto());

        LecoClbResDto lcrd1 = new LecoClbResDto("Leco 1", "20/04/2024");
        LecoClbResDto lcrd2 = new LecoClbResDto("Leco 2", "21/04/2024");
        LecoClbResDto lcrd3 = new LecoClbResDto("Leco 3", "22/04/2024");
        LecoClbResDto lcrd4 = new LecoClbResDto("Leco 4", "23/04/2024");

        List<LecoClbResDto> lcrdList = new ArrayList<>();
        lcrdList.add(lcrd1);
        lcrdList.add(lcrd2);
        lcrdList.add(lcrd3);
        lcrdList.add(lcrd4);
        ssrd.setLecoClbList(lcrdList);

        // --------------------------------------------------------------

        return ssrd;
    }

    @Override
    @Transactional
    public void saveShiftSummaryDtls(ShiftSummaryReqDto req) {
        SmsDutyEntity sde = sdr.findByDutyId(req.getDutyId())
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "No duties found for the provided duty id.")));
        assertShiftEditable(sde);

        sde.setEmsFunctioning(req.getEmsFunctioning());
        sde.setSlagDetectorFunctioning(req.getSlagDetectorFunctioning());
        sde.setAmlcFunctioning(req.getAmlcFunctioning());
        sde.setHydrogenMeasurementAutomatic(req.getHydrogenMeasurementAutomatic());
        sde.setLadleToTundishUsed(req.getLadleToTundishUsed());
        sde.setTundishToMouldUsed(req.getTundishToMouldUsed());
        sde.setMakeOfCastingPowder(req.getMakeOfCastingPowder());
        sde.setMakeOfHydrisProbe(req.getMakeOfHydrisProbe());

        sdr.save(sde);
    }

    @Override
    @Transactional
    public void addNewHeat(AddHeatReqDto req) {
        if (Objects.isNull(req.getDutyId()) ||
                Objects.isNull(req.getHeatNo()) 
                ) {
            throw new SmsInvalidArgumentException(new SmsErrorDetails(
                    AppConstant.ERROR_CODE_MISSING_FIELDS,
                    AppConstant.ERROR_TYPE_CODE_MISSING_FIELDS,
                    AppConstant.ERROR_TYPE_MISSING_FIELDS,
                    "Missing fields. Please add the required fields."));
        }

        // Optional<HeatDtlEntity> hdeOpt = hdr.findByHeatNo(req.getHeatNo());

        SmsDutyEntity sde = sdr.findByDutyId(req.getDutyId())
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "Duty ID not present in the record.")));
        assertShiftEditable(sde);

        if (sde.getSms().equalsIgnoreCase(AppConstant.SMS_2)) {
            Optional<HeatDtlSms2Entity> hds2eOpt = hds2r.findByHeatNo(req.getHeatNo());

            if (hds2eOpt.isPresent()) {
                throw new SmsInvalidArgumentException(
                        new SmsErrorDetails(
                                AppConstant.ERROR_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Heat already present in the table."));
            }

            DutyHeatSms2Entity dhs2e = new DutyHeatSms2Entity();
            dhs2e.setDutyHeatRelationId(new DutyHeatRelationIdSms2(req.getDutyId(), req.getHeatNo()));
            // dhs2e.setDutyHeatRelationId(new DutyHeatRelationIdSms2(req.getDutyId(), req.getHeatNo()));
            dhs2e.setHeatProcurementStage(SmsHeatStageEnum.NEW.getDescription());
            dhs2e.setHeatSurrenderStage(SmsHeatStageEnum.CONVERTER.getDescription());

            HeatDtlSms2Entity hds2e = new HeatDtlSms2Entity();
            hds2e.setHeatNo(req.getHeatNo());
            hds2e.setTurnDownTemp(req.getTurnDownTemp());
            hds2e.setTurnDownTempWv(req.getTurnDownTempWv());
            hds2e.setHeatStage(SmsHeatStageEnum.CONVERTER.getDescription());
            claimNewStages(hds2e, new boolean[SmsHeatStageData.STAGE_COUNT + 1], sde.getUserId());
            hds2e.setCreatedAt((LocalDateTime.now()));

            hds2r.save(hds2e);
            dhs2r.save(dhs2e);
        } else if (sde.getSms().equalsIgnoreCase(AppConstant.SMS_3)) {
            System.out.println("SMS # ADD NEW HEAT");
            Optional<HeatDtlSms3Entity> hds3eOpt = hds3r.findByHeatNo(req.getHeatNo());

            if (hds3eOpt.isPresent()) {
                throw new SmsInvalidArgumentException(
                        new SmsErrorDetails(
                                AppConstant.ERROR_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Heat already present in the table."));
            }

            DutyHeatSms3Entity dhs3e = new DutyHeatSms3Entity();
            dhs3e.setDutyHeatRelationId(new DutyHeatRelationIdSms3(req.getDutyId(), req.getHeatNo()));
            // dhs3e.setDutyHeatRelationId(new DutyHeatRelationIdSms3(req.getDutyId(), req.getHeatNo()));
            dhs3e.setHeatProcurementStage(SmsHeatStageEnum.NEW.getDescription());
            dhs3e.setHeatSurrenderStage(SmsHeatStageEnum.CONVERTER.getDescription());

            HeatDtlSms3Entity hds3e = new HeatDtlSms3Entity();
            hds3e.setHeatNo(req.getHeatNo());
            hds3e.setTurnDownTemp(req.getTurnDownTemp());
            hds3e.setTurnDownTempWv(req.getTurnDownTempWv());
            hds3e.setHeatStage(SmsHeatStageEnum.CONVERTER.getDescription());
            claimNewStages(hds3e, new boolean[SmsHeatStageData.STAGE_COUNT + 1], sde.getUserId());
            hds3e.setCreatedAt((LocalDateTime.now()));

            hds3r.save(hds3e);
            dhs3r.save(dhs3e);
            System.out.println("SAVED");
        } else {
            throw new SmsInvalidArgumentException(
                    new SmsErrorDetails(
                            AppConstant.ERROR_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Provided SMS number does not match any data."));
        }

        // if (hdeOpt.isPresent()) {
        // throw new InvalidArgumentException(
        // new ErrorDetails(
        // AppConstant.ERROR_CODE_VALIDATION,
        // AppConstant.ERROR_TYPE_CODE_VALIDATION,
        // AppConstant.ERROR_TYPE_VALIDATION,
        // "Heat already present in the list or heat marked as diverted before."));
        // }

        // DutyHeatRelationEntity dhre = new DutyHeatRelationEntity();
        // dhre.setDutyHeatRelationId(new DutyHeatRelationId(req.getDutyId(),
        // req.getHeatNo()));
        // dhre.setHeatProcurementStage(SmsHeatStageEnum.NEW.getDescription());
        // dhre.setHeatSurrenderStage(SmsHeatStageEnum.CONVERTER.getDescription());

        // HeatDtlEntity hde = new HeatDtlEntity();
        // hde.setHeatNo(req.getHeatNo());
        // hde.setTurnDownTemp(req.getTurnDownTemp());
        // hde.setTurnDownTempWv(req.getTurnDownTempWv());
        // hde.setHeatStage(SmsHeatStageEnum.CONVERTER.getDescription());

        // hdr.save(hde);
        // dhrr.save(dhre);
    }

    // @Override
    @Transactional
    public HeatDtlsResDto getHeatDtls(String heatNo, String dutyId) {
        ModelMapper modelMapper = new ModelMapper();
        HeatDtlsResDto hdrd = new HeatDtlsResDto();
        SmsHeatStageData stageData = null;

        SmsDutyEntity sde = sdr.findByDutyId(dutyId)
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "No duties found for the provided duty id.")));

        if (sde.getSms().equalsIgnoreCase(AppConstant.SMS_2)) {
            HeatDtlSms2Entity hds2e = hds2r.findByHeatNo(heatNo)
                    .orElseThrow(() -> new SmsResourceNotFoundException(
                            new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_RESOURCE,
                                    "No heat detail found for the provided heat number in SMS 2. Add turn down temp and save the heat to start new heat in SMS 2.")));

            hdrd = modelMapper.map(hds2e, HeatDtlsResDto.class);
            stageData = hds2e;
        } else if (sde.getSms().equalsIgnoreCase(AppConstant.SMS_3)) {
            HeatDtlSms3Entity hds3e = hds3r.findByHeatNo(heatNo)
                    .orElseThrow(() -> new SmsResourceNotFoundException(
                            new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_RESOURCE,
                                    "No heat detail found for the provided heat number in SMS 2. Add turn down temp and save the heat to start new heat in SMS 2.")));

            hdrd = modelMapper.map(hds3e, HeatDtlsResDto.class);
            stageData = hds3e;
        }

        boolean workedByOtherIe = !heatsWorkedByOtherIe(sde, List.of(heatNo)).isEmpty();
        hdrd.setEditable(isShiftEditable(sde));
        hdrd.setFilledByOtherIe(workedByOtherIe);
        if (stageData != null) {
            hdrd.setLockedStages(toStageList(lockedStages(stageData, sde.getUserId(), workedByOtherIe)));
        }
        return hdrd;

        // HeatDtlEntity hde = hdr.findByHeatNo(heatNo)
        // .orElseThrow(() -> new ResourceNotFoundException(
        // new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
        // AppConstant.ERROR_TYPE_CODE_RESOURCE,
        // AppConstant.ERROR_TYPE_RESOURCE,
        // "No heat detail found for the provided heat number. Add turn down temp and
        // save the heat to start new heat.")));

        // HeatDtlsResDto hdrd1 = modelMapper.map(hde, HeatDtlsResDto.class);

        // HeatDtlsResDto hdrd = new HeatDtlsResDto();
        // hdrd.setHeatNo(hde.getHeatNo());
        // hdrd.setTurnDownTempWv(hde.getTurnDownTempWv());
        // hdrd.setDegassingVacuumWv(hde.getDegassingVacuumWv());
        // hdrd.setDegassingDurationWv(hde.getDegassingDurationWv());
        // hdrd.setHeatStage(hde.getHeatStage());
        // hdrd.setTurnDownTemp(hde.getTurnDownTemp());
        // hdrd.setDegassingVacuum(hde.getDegassingVacuum());
        // hdrd.setDegassingDuration(hde.getDegassingDuration());
        // hdrd.setCastingTemp(hde.getCastingTemp());
        // hdrd.setCastingTemp2(hde.getCastingTemp2());
        // hdrd.setCasterNo(hde.getCasterNo());
        // hdrd.setSequenceNo(hde.getSequenceNo());
        // hdrd.setHydris(hde.getHydris());
        // hdrd.setIsProbeDipped(hde.getIsProbeDipped());
        // hdrd.setIsHydrogenBw80And100(hde.getIsHydrogenBw80And100());
        // hdrd.setNitrogen(hde.getNitrogen());
        // hdrd.setOxygen(hde.getOxygen());
        // hdrd.setNoOfPrimeBlooms(hde.getNoOfPrimeBlooms());
        // hdrd.setPrimeBloomsLength(hde.getPrimeBloomsLength());
        // hdrd.setPrimeBloomsTotalLength(hde.getPrimeBloomsTotalLength());
        // hdrd.setNoOfCoBlooms(hde.getNoOfCoBlooms());
        // hdrd.setCoBloomsLength(hde.getCoBloomsLength());
        // hdrd.setCoBloomsTotalLength(hde.getCoBloomsTotalLength());
        // hdrd.setNoOfRejectedBlooms(hde.getNoOfRejectedBlooms());
        // hdrd.setRejectedBloomsLength(hde.getRejectedBloomsLength());
        // hdrd.setRejectedBloomsTotalLength(hde.getRejectedBloomsTotalLength());
        // hdrd.setWeightOfPrimeBlooms(hde.getWeightOfPrimeBlooms());
        // hdrd.setWeightOfCoBlooms(hde.getWeightOfCoBlooms());
        // hdrd.setWeightOfRejectedBlooms(hde.getWeightOfRejectedBlooms());
        // hdrd.setTotalCastWt(hde.getTotalCastWt());
        // hdrd.setSentToLadle(hde.getSentToLadle());
        // hdrd.setHeatRemark(hde.getHeatRemark());
        // hdrd.setIsDiverted(hde.getIsDiverted());

        // return hdrd1;
    }

    @Override
    @Transactional
    public void updateHeatDtls(UpdateHeatReqDto req) {
        SmsDutyEntity sde = sdr.findByDutyId(req.getDutyId())
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "No duties found for the provided duty id.")));

        assertShiftEditable(sde);
        // Stages filled by another IE keep their values; this IE fills only the remaining stages
        boolean workedByOtherIe = !heatsWorkedByOtherIe(sde, List.of(req.getHeatNo())).isEmpty();

        // DIVERTED HEAT INFO - Allow editing diverted heats in same shift to change status
        // Users can edit diverted heats to make them non-diverted if needed

        if (sde.getSms().equalsIgnoreCase(AppConstant.SMS_2)) {
            HeatDtlSms2Entity hds2e = hds2r.findByHeatNo(req.getHeatNo())
                    .orElseThrow(() -> new SmsResourceNotFoundException(
                            new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_RESOURCE,
                                    "No heat detail found for the provided heat number. Add new heat.")));

            Optional<DutyHeatSms2Entity> dhs2eOpt = dhs2r
                    .findById(new DutyHeatRelationIdSms2(req.getDutyId(), req.getHeatNo()));
            DutyHeatSms2Entity dhs2e = null;

            if (dhs2eOpt.isPresent()) {
                dhs2e = dhs2eOpt.get();
            } else {
                dhs2e = new DutyHeatSms2Entity();
                dhs2e.setDutyHeatRelationId(
                        new DutyHeatRelationIdSms2(req.getDutyId(), req.getHeatNo()));
                dhs2e.setHeatProcurementStage(hds2e.getHeatStage());
            }

            String newHeatStage = getNewHeatStage(req, AppConstant.SMS_2);
            boolean[] lock = lockedStages(hds2e, sde.getUserId(), workedByOtherIe);
            boolean[] hadData = stagesWithData(hds2e);

            hds2e.setHeatStage(newHeatStage);
            hds2e.setTurnDownTemp(keepIfLocked(lock[1], hds2e.getTurnDownTemp(), req.getTurnDownTemp()));
            hds2e.setOtherRemark(req.getOtherRemark());
            hds2e.setDegassingVacuum(keepIfLocked(lock[2], hds2e.getDegassingVacuum(), req.getDegassingVacuum()));
            hds2e.setDegassingDuration(keepIfLocked(lock[2], hds2e.getDegassingDuration(), req.getDegassingDuration()));
            hds2e.setCastingTemp(keepIfLocked(lock[3], hds2e.getCastingTemp(), req.getCastingTemp()));
            hds2e.setCastingTemp2(keepIfLocked(lock[3], hds2e.getCastingTemp2(), req.getCastingTemp2()));
            hds2e.setCasterNo(keepIfLocked(lock[3], hds2e.getCasterNo(), req.getCasterNo()));
            hds2e.setSequenceNo(keepIfLocked(lock[3], hds2e.getSequenceNo(), req.getSequenceNo()));
            hds2e.setHydris(keepIfLocked(lock[3], hds2e.getHydris(), req.getHydris()));
            hds2e.setIsProbeDipped(keepIfLocked(lock[3], hds2e.getIsProbeDipped(), req.getIsProbeDipped()));
            hds2e.setIsHydrogenBw80And100(keepIfLocked(lock[3], hds2e.getIsHydrogenBw80And100(), req.getIsHydrogenBw80And100()));
            hds2e.setNitrogen(keepIfLocked(lock[4], hds2e.getNitrogen(), req.getNitrogen()));
            hds2e.setOxygen(keepIfLocked(lock[4], hds2e.getOxygen(), req.getOxygen()));
            hds2e.setSentToLadle(keepIfLocked(lock[4], hds2e.getSentToLadle(), req.getSentToLadle()));
            hds2e.setNoOfPrimeBlooms(keepIfLocked(lock[5], hds2e.getNoOfPrimeBlooms(), req.getNoOfPrimeBlooms()));
            hds2e.setPrimeBloomsLength(keepIfLocked(lock[5], hds2e.getPrimeBloomsLength(), req.getPrimeBloomsLength()));
            hds2e.setPrimeBloomsTotalLength(keepIfLocked(lock[5], hds2e.getPrimeBloomsTotalLength(), req.getPrimeBloomsTotalLength()));
            hds2e.setWeightOfPrimeBlooms(keepIfLocked(lock[5], hds2e.getWeightOfPrimeBlooms(), req.getWeightOfPrimeBlooms()));
            hds2e.setNoOfCoBlooms(keepIfLocked(lock[5], hds2e.getNoOfCoBlooms(), req.getNoOfCoBlooms()));
            hds2e.setCoBloomsLength(keepIfLocked(lock[5], hds2e.getCoBloomsLength(), req.getCoBloomsLength()));
            hds2e.setCoBloomsTotalLength(keepIfLocked(lock[5], hds2e.getCoBloomsTotalLength(), req.getCoBloomsTotalLength()));
            hds2e.setWeightOfCoBlooms(keepIfLocked(lock[5], hds2e.getWeightOfCoBlooms(), req.getWeightOfCoBlooms()));
            hds2e.setNoOfRejectedBlooms(keepIfLocked(lock[5], hds2e.getNoOfRejectedBlooms(), req.getNoOfRejectedBlooms()));
            hds2e.setRejectedBloomsLength(keepIfLocked(lock[5], hds2e.getRejectedBloomsLength(), req.getRejectedBloomsLength()));
            hds2e.setRejectedBloomsTotalLength(keepIfLocked(lock[5], hds2e.getRejectedBloomsTotalLength(), req.getRejectedBloomsTotalLength()));
            hds2e.setWeightOfRejectedBlooms(keepIfLocked(lock[5], hds2e.getWeightOfRejectedBlooms(), req.getWeightOfRejectedBlooms()));
            hds2e.setTotalCastWt(keepIfLocked(lock[5], hds2e.getTotalCastWt(), req.getTotalCastWt()));
            hds2e.setIsDiverted(req.getIsDiverted());
            hds2e.setHeatRemark(req.getHeatRemark());
            hds2e.setTurnDownTempWv(keepIfLocked(lock[1], hds2e.getTurnDownTempWv(), req.getTurnDownTempWv()));
            hds2e.setDegassingVacuumWv(keepIfLocked(lock[2], hds2e.getDegassingVacuumWv(), req.getDegassingVacuumWv()));
            hds2e.setDegassingDurationWv(keepIfLocked(lock[2], hds2e.getDegassingDurationWv(), req.getDegassingDurationWv()));
            claimNewStages(hds2e, hadData, sde.getUserId());
            hds2e.setUpdatedAt(LocalDateTime.now());
            // Set heatSurrenderStage for dutyHeatEntity, it will be the newHeatStage
            dhs2e.setHeatSurrenderStage(newHeatStage);

            // now save
            hds2r.save(hds2e);
            dhs2r.save(dhs2e);
        } else if (sde.getSms().equalsIgnoreCase(AppConstant.SMS_3)) {
            // HeatDtlSms3Entity hds3e = hds3r.findByHeatNo(req.getHeatNo())
            // .orElseThrow(() -> new ResourceNotFoundException(
            // new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
            // AppConstant.ERROR_TYPE_CODE_RESOURCE,
            // AppConstant.ERROR_TYPE_RESOURCE,
            // "No heat detail found for the provided heat number. Add new heat.")));

            // DutyHeatSms3Entity dhs3e = new DutyHeatSms3Entity();
            // dhs3e.setDutyHeatRelationId(
            // new DutyHeatRelationId(req.getDutyId(), req.getHeatNo()));
            // dhs3e.setHeatProcurementStage(hds3e.getHeatStage());

            HeatDtlSms3Entity hds3e = hds3r.findByHeatNo(req.getHeatNo())
                    .orElseThrow(() -> new SmsResourceNotFoundException(
                            new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_RESOURCE,
                                    "No heat detail found for the provided heat number. Add new heat.")));

            Optional<DutyHeatSms3Entity> dhs3eOpt = dhs3r
                    .findById(new DutyHeatRelationIdSms3(req.getDutyId(), req.getHeatNo()));
            DutyHeatSms3Entity dhs3e = null;

            if (dhs3eOpt.isPresent()) {
                dhs3e = dhs3eOpt.get();
            } else {
                dhs3e = new DutyHeatSms3Entity();
                dhs3e.setDutyHeatRelationId(
                        new DutyHeatRelationIdSms3(req.getDutyId(), req.getHeatNo()));
                dhs3e.setHeatProcurementStage(hds3e.getHeatStage());
            }

            String newHeatStage = getNewHeatStage(req, AppConstant.SMS_3);
            boolean[] lock = lockedStages(hds3e, sde.getUserId(), workedByOtherIe);
            boolean[] hadData = stagesWithData(hds3e);

            hds3e.setHeatStage(newHeatStage);
            hds3e.setTurnDownTemp(keepIfLocked(lock[1], hds3e.getTurnDownTemp(), req.getTurnDownTemp()));
            hds3e.setOtherRemark(req.getOtherRemark());
            hds3e.setDegassingVacuum(keepIfLocked(lock[2], hds3e.getDegassingVacuum(), req.getDegassingVacuum()));
            hds3e.setDegassingDuration(keepIfLocked(lock[2], hds3e.getDegassingDuration(), req.getDegassingDuration()));
            hds3e.setCastingTemp(keepIfLocked(lock[3], hds3e.getCastingTemp(), req.getCastingTemp()));
            hds3e.setCastingTemp2(keepIfLocked(lock[3], hds3e.getCastingTemp2(), req.getCastingTemp2()));
            hds3e.setCasterNo(keepIfLocked(lock[3], hds3e.getCasterNo(), req.getCasterNo()));
            hds3e.setSequenceNo(keepIfLocked(lock[3], hds3e.getSequenceNo(), req.getSequenceNo()));
            hds3e.setHydris(keepIfLocked(lock[3], hds3e.getHydris(), req.getHydris()));
            hds3e.setIsProbeDipped(keepIfLocked(lock[3], hds3e.getIsProbeDipped(), req.getIsProbeDipped()));
            hds3e.setIsHydrogenBw80And100(keepIfLocked(lock[3], hds3e.getIsHydrogenBw80And100(), req.getIsHydrogenBw80And100()));
            hds3e.setNitrogen(keepIfLocked(lock[4], hds3e.getNitrogen(), req.getNitrogen()));
            hds3e.setOxygen(keepIfLocked(lock[4], hds3e.getOxygen(), req.getOxygen()));
            hds3e.setSentToLadle(keepIfLocked(lock[4], hds3e.getSentToLadle(), req.getSentToLadle()));
            hds3e.setNoOfPrimeBlooms(keepIfLocked(lock[5], hds3e.getNoOfPrimeBlooms(), req.getNoOfPrimeBlooms()));
            hds3e.setPrimeBloomsLength(keepIfLocked(lock[5], hds3e.getPrimeBloomsLength(), req.getPrimeBloomsLength()));
            hds3e.setPrimeBloomsTotalLength(keepIfLocked(lock[5], hds3e.getPrimeBloomsTotalLength(), req.getPrimeBloomsTotalLength()));
            hds3e.setWeightOfPrimeBlooms(keepIfLocked(lock[5], hds3e.getWeightOfPrimeBlooms(), req.getWeightOfPrimeBlooms()));
            hds3e.setNoOfCoBlooms(keepIfLocked(lock[5], hds3e.getNoOfCoBlooms(), req.getNoOfCoBlooms()));
            hds3e.setCoBloomsLength(keepIfLocked(lock[5], hds3e.getCoBloomsLength(), req.getCoBloomsLength()));
            hds3e.setCoBloomsTotalLength(keepIfLocked(lock[5], hds3e.getCoBloomsTotalLength(), req.getCoBloomsTotalLength()));
            hds3e.setWeightOfCoBlooms(keepIfLocked(lock[5], hds3e.getWeightOfCoBlooms(), req.getWeightOfCoBlooms()));
            hds3e.setNoOfRejectedBlooms(keepIfLocked(lock[5], hds3e.getNoOfRejectedBlooms(), req.getNoOfRejectedBlooms()));
            hds3e.setRejectedBloomsLength(keepIfLocked(lock[5], hds3e.getRejectedBloomsLength(), req.getRejectedBloomsLength()));
            hds3e.setRejectedBloomsTotalLength(keepIfLocked(lock[5], hds3e.getRejectedBloomsTotalLength(), req.getRejectedBloomsTotalLength()));
            hds3e.setWeightOfRejectedBlooms(keepIfLocked(lock[5], hds3e.getWeightOfRejectedBlooms(), req.getWeightOfRejectedBlooms()));
            hds3e.setTotalCastWt(keepIfLocked(lock[5], hds3e.getTotalCastWt(), req.getTotalCastWt()));
            hds3e.setIsDiverted(req.getIsDiverted());
            hds3e.setHeatRemark(req.getHeatRemark());
            hds3e.setTurnDownTempWv(keepIfLocked(lock[1], hds3e.getTurnDownTempWv(), req.getTurnDownTempWv()));
            hds3e.setDegassingVacuumWv(keepIfLocked(lock[2], hds3e.getDegassingVacuumWv(), req.getDegassingVacuumWv()));
            hds3e.setDegassingDurationWv(keepIfLocked(lock[2], hds3e.getDegassingDurationWv(), req.getDegassingDurationWv()));
            claimNewStages(hds3e, hadData, sde.getUserId());
            hds3e.setUpdatedAt(LocalDateTime.now());
            // set heatSurrenderStage for dutyHeatEntity, it will be the newHeatStage
            dhs3e.setHeatSurrenderStage(newHeatStage);
            // now save
            hds3r.save(hds3e);
            dhs3r.save(dhs3e);
        } 


        else {
            throw new SmsInvalidArgumentException(
                    new SmsErrorDetails(
                            AppConstant.ERROR_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Provided SMS number does not match any data."));
        }

        // // Get heat dtl from heatDtlEntity. If not present, throw error to add new
        // heat.
        // HeatDtlEntity hde = hdr.findByHeatNo(req.getHeatNo())
        // .orElseThrow(() -> new ResourceNotFoundException(
        // new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
        // AppConstant.ERROR_TYPE_CODE_RESOURCE,
        // AppConstant.ERROR_TYPE_RESOURCE,
        // "No heat detail found for the provided heat number. Add new heat.")));

        // // If heat is present
        // // Update dutyHeatRelation entity with dutyId, heatNo and heatProcuementStage
        // // heatProcurement stage will be the heatStage of heatDtlEntity found above
        // DutyHeatRelationEntity dhre = new DutyHeatRelationEntity();
        // dhre.setDutyHeatRelationId(
        // new DutyHeatRelationId(req.getDutyId(), req.getHeatNo()));
        // dhre.setHeatProcurementStage(hde.getHeatStage());

        // // We need to change the heatStage of heats based on the below logic
        // String newHeatStage = null;
        // if (req.getWeightOfPrimeBlooms() != null &&
        // req.getWeightOfCoBlooms() != null &&
        // req.getWeightOfRejectedBlooms() != null &&
        // req.getTotalCastWt() != null) {
        // newHeatStage = SmsHeatStageEnum.BLOOM.getDescription();
        // } else if (req.getNitrogen() != null &&
        // req.getOxygen() != null &&
        // req.getSentToLadle() != null) {
        // newHeatStage = SmsHeatStageEnum.CHEMICAL.getDescription();
        // } else if (req.getCastingTemp() != null &&
        // req.getCasterNo() != null &&
        // req.getSequenceNo() != null &&
        // req.getIsHydrogenBw80And100() != null &&
        // req.getIsProbeDipped()) {
        // newHeatStage = SmsHeatStageEnum.CASTING.getDescription();
        // } else if (req.getDegassingDuration() != null &&
        // req.getDegassingVacuum() != null) {
        // newHeatStage = SmsHeatStageEnum.DEGASSING.getDescription();
        // } else if (req.getTurnDownTemp() != null) {
        // newHeatStage = SmsHeatStageEnum.CONVERTER.getDescription();
        // }

        // hde.setHeatStage(newHeatStage);
        // hde.setTurnDownTemp(req.getTurnDownTemp());
        // hde.setDegassingVacuum(req.getDegassingVacuum());
        // hde.setDegassingDuration(req.getDegassingDuration());
        // hde.setCastingTemp(req.getCastingTemp());
        // hde.setCastingTemp2(req.getCastingTemp2());
        // hde.setCasterNo(req.getCasterNo());
        // hde.setSequenceNo(req.getSequenceNo());
        // hde.setHydris(req.getHydris());
        // hde.setIsProbeDipped(req.getIsProbeDipped());
        // hde.setIsHydrogenBw80And100(req.getIsHydrogenBw80And100());
        // hde.setNitrogen(req.getNitrogen());
        // hde.setOxygen(req.getOxygen());
        // hde.setSentToLadle(req.getSentToLadle());
        // hde.setNoOfPrimeBlooms(req.getNoOfPrimeBlooms());
        // hde.setPrimeBloomsLength(req.getPrimeBloomsLength());
        // hde.setPrimeBloomsTotalLength(req.getPrimeBloomsTotalLength());
        // hde.setWeightOfPrimeBlooms(req.getWeightOfPrimeBlooms());
        // hde.setNoOfCoBlooms(req.getNoOfCoBlooms());
        // hde.setCoBloomsLength(req.getCoBloomsLength());
        // hde.setCoBloomsTotalLength(req.getCoBloomsTotalLength());
        // hde.setWeightOfCoBlooms(req.getWeightOfCoBlooms());
        // hde.setNoOfRejectedBlooms(req.getNoOfRejectedBlooms());
        // hde.setRejectedBloomsLength(req.getRejectedBloomsLength());
        // hde.setRejectedBloomsTotalLength(req.getRejectedBloomsTotalLength());
        // hde.setWeightOfRejectedBlooms(req.getWeightOfRejectedBlooms());
        // hde.setTotalCastWt(req.getTotalCastWt());
        // hde.setIsDiverted(req.getIsDiverted());
        // hde.setHeatRemark(req.getHeatRemark());
        // hde.setTurnDownTempWv(req.getTurnDownTempWv());
        // hde.setDegassingVacuumWv(req.getDegassingVacuumWv());
        // hde.setDegassingDurationWv(req.getDegassingDurationWv());

        // // Set heatSurrenderStage for dutyHeatEntity, it will be the newHeatStage
        // dhre.setHeatSurrenderStage(newHeatStage);

        // // now save
        // hdr.save(hde);
        // dhrr.save(dhre);
    }

    private boolean isStage2Complete(UpdateHeatReqDto req) {
        return req.getDegassingDuration() != null && req.getDegassingVacuum() != null;
    }

    private boolean isStage3Complete(UpdateHeatReqDto req) {
        return req.getCastingTemp() != null &&
               req.getCastingTemp2() != null &&
               req.getCasterNo() != null && !req.getCasterNo().trim().isEmpty() &&
               req.getSequenceNo() != null && !req.getSequenceNo().trim().isEmpty() &&
               req.getHydris() != null;
    }

    private boolean isStage4Complete(UpdateHeatReqDto req) {
        // Oxygen is optional; nitrogen and sentToLadle are mandatory
        return req.getNitrogen() != null &&
               req.getSentToLadle() != null && !req.getSentToLadle().trim().isEmpty();
    }

    /** Bloom details are complete only with a real weight: all filled and total cast weight (or prime + CO + rejected) > 0; all zeros = incomplete. */
    private boolean isStage5Complete(UpdateHeatReqDto req) {
        if (req.getWeightOfPrimeBlooms() == null || req.getWeightOfCoBlooms() == null
                || req.getWeightOfRejectedBlooms() == null || req.getTotalCastWt() == null) {
            return false;
        }
        java.math.BigDecimal bloomWt = req.getWeightOfPrimeBlooms().add(req.getWeightOfCoBlooms()).add(req.getWeightOfRejectedBlooms());
        return req.getTotalCastWt().signum() > 0 || bloomWt.signum() > 0;
    }

    private String getNewHeatStage(UpdateHeatReqDto req, String smsType) {
        if (Boolean.TRUE.equals(req.getIsDiverted())) {
            return "Diverted";
        }

        boolean s2 = isStage2Complete(req);
        boolean s3 = isStage3Complete(req);
        boolean s4 = isStage4Complete(req);

        // Stage 1 (Converter) is optional and does not control progression
        if (!s2) {
            // If Stage 2 is not completed, status remains Degassing (or Converter if empty/stage 1 only)
            if (req.getDegassingDuration() != null || req.getDegassingVacuum() != null ||
                req.getCastingTemp() != null || req.getNitrogen() != null || req.getWeightOfPrimeBlooms() != null) {
                return SmsHeatStageEnum.DEGASSING.getDescription();
            }
            if (req.getTurnDownTemp() != null) {
                return SmsHeatStageEnum.CONVERTER.getDescription();
            }
            return SmsHeatStageEnum.CONVERTER.getDescription();
        }

        // Stage 2 is complete. Check Stage 3:
        if (!s3) {
            return SmsHeatStageEnum.CASTING.getDescription();
        }

        // Stages 2 and 3 are complete. Check Stage 4:
        if (!s4) {
            return SmsHeatStageEnum.CHEMICAL.getDescription();
        }

        // Stages 2, 3 and 4 are complete.
        if (smsType != null && smsType.equalsIgnoreCase(AppConstant.SMS_3)) {
            boolean s5 = isStage5Complete(req);
            if (!s5) {
                return SmsHeatStageEnum.BLOOM.getDescription();
            }
            return SmsHeatStageEnum.COMPLETE.getDescription();
        } else {
            // For SMS 2, completion of Stages 2, 3 and 4 is sufficient
            return SmsHeatStageEnum.COMPLETE.getDescription();
        }
    }

    @Override
    public BloomDtlResDto getBloomDtls(String castNo, String dutyId) {
        BloomDtlResDto bdrd = new BloomDtlResDto();
        SmsDutyEntity sde = sdr.findByDutyId(dutyId)
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "No duties found for the provided duty id.")));

        if (sde.getSms().equalsIgnoreCase(AppConstant.SMS_2)) {
            HeatDtlSms2Entity hds2e = validateSms2Heat(castNo);

            // if(!hds2e.getHeatStage().equalsIngoreCase(SmsHeatStageEnum.BLOOM.getDescription())){

            // }

            // Bloom Inspection only for heats completed in the Heat Summary
            if (!SmsHeatStageEnum.COMPLETE.getDescription().equalsIgnoreCase(hds2e.getHeatStage())) {
                throw new SmsInvalidArgumentException(
                        new SmsErrorDetails(
                                AppConstant.ERROR_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Heat is not completed in the SMS 2 Heat Summary. Cannot fetch details."));
            }

            bdrd.setCastNo(hds2e.getHeatNo());
            bdrd.setNoOfCoBlooms(hds2e.getNoOfCoBlooms());
            bdrd.setNoOfPrimeBlooms(hds2e.getNoOfPrimeBlooms());
        } else if (sde.getSms().equalsIgnoreCase(AppConstant.SMS_3)) {
            HeatDtlSms3Entity hds3e = validateSms3Heat(castNo);

            // if(!hds2e.getHeatStage().equalsIngoreCase(SmsHeatStageEnum.BLOOM.getDescription())){

            // }

            // Bloom Inspection only for heats completed in the Heat Summary
            if (!SmsHeatStageEnum.COMPLETE.getDescription().equalsIgnoreCase(hds3e.getHeatStage())) {
                throw new SmsInvalidArgumentException(
                        new SmsErrorDetails(
                                AppConstant.ERROR_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Heat is not completed in the SMS 3 Heat Summary. Cannot fetch details."));
            }

            bdrd.setCastNo(hds3e.getHeatNo());
            bdrd.setNoOfCoBlooms(hds3e.getNoOfCoBlooms());
            bdrd.setNoOfPrimeBlooms(hds3e.getNoOfPrimeBlooms());
        }

        return bdrd;

        // HeatDtlEntity hde = validateHeatNo(castNo);

        // // if heat did not complete bloom stage
        // if
        // (!hde.getHeatStage().equalsIgnoreCase(SmsHeatStageEnum.BLOOM.getDescription()))
        // {
        // throw new InvalidArgumentException(
        // new ErrorDetails(
        // AppConstant.ERROR_CODE_VALIDATION,
        // AppConstant.ERROR_TYPE_CODE_VALIDATION,
        // AppConstant.ERROR_TYPE_VALIDATION,
        // "Heat did not complete blooming stage. Cannot fetch details."));
        // }

        // BloomDtlResDto bdrd = new BloomDtlResDto();
        // bdrd.setCastNo(hde.getHeatNo());
        // bdrd.setNoOfCoBlooms(hde.getNoOfCoBlooms());
        // bdrd.setNoOfPrimeBlooms(hde.getNoOfPrimeBlooms());

        // return bdrd;
    }

    @Override
    @Transactional
    public void saveBloomInsp(BloomInspReqDto req) {

        SmsDutyEntity sde = sdr.findByDutyId(req.getDutyId())
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "No duties found for the provided duty id.")));
        assertShiftEditable(sde);

        if (sde.getSms().equalsIgnoreCase(AppConstant.SMS_2)) {
            System.out.println("CAST NUMBERL  " + req.getCastNo());
            HeatDtlSms2Entity hds2e = validateSms2Heat(req.getCastNo());

            // if(!hds2e.getHeatStage().equalsIngoreCase(SmsHeatStageEnum.BLOOM.getDescription())){

            // }

            if (!SmsHeatStageEnum.COMPLETE.getDescription().equalsIgnoreCase(hds2e.getHeatStage())) {
                throw new SmsInvalidArgumentException(
                        new SmsErrorDetails(
                                AppConstant.ERROR_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Heat is not completed in the SMS 2 Heat Summary. Cannot save bloom inspection."));
            }

            ModelMapper mm = new ModelMapper();
            BloomDtlSms2Entity bds2e = mm.map(req, BloomDtlSms2Entity.class);
            bds2r.save(bds2e);
        } else if (sde.getSms().equalsIgnoreCase(AppConstant.SMS_3)) {
            HeatDtlSms3Entity hds3e = validateSms3Heat(req.getCastNo());

            // if(!hds2e.getHeatStage().equalsIngoreCase(SmsHeatStageEnum.BLOOM.getDescription())){

            // }

            if (!SmsHeatStageEnum.COMPLETE.getDescription().equalsIgnoreCase(hds3e.getHeatStage())) {
                throw new SmsInvalidArgumentException(
                        new SmsErrorDetails(
                                AppConstant.ERROR_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Heat is not completed in the SMS 3 Heat Summary. Cannot save bloom inspection."));
            }

            ModelMapper mm = new ModelMapper();
            BloomDtlSms3Entity bds3e = mm.map(req, BloomDtlSms3Entity.class);
            bds3r.save(bds3e);
        }

        // validateHeatNo(req.getCastNo());
        // ModelMapper modelMapper = new ModelMapper();
        // BloomDtlEntity bde = modelMapper.map(req, BloomDtlEntity.class);
        // bdr.save(bde);
    }

    @Override
    @Transactional
    public List<ReportResDto> getSmsReport(ReportReqDto req) {
        LocalDateTime startDate = SmsCommonUtils.convertStringToDateObject(req.getStartDate()).atStartOfDay();
        LocalDateTime endDate = SmsCommonUtils.convertStringToDateObject(req.getEndDate()).atTime(LocalTime.MAX);

        List<Object[]> res = hdr.getRecordDtl(startDate, endDate);

        // Apply shift-specific date range filtering if both startShift and endShift are provided
        if (req.getStartShift() != null && req.getEndShift() != null) {
            return res.stream()
                .map(this::mapToReportResDto)
                .filter(dto -> isWithinShiftDateRange(dto, req))
                .collect(Collectors.toList());
        }

        return res.stream().map(this::mapToReportResDto).collect(Collectors.toList());

    }

    /**
     * Helper method to check if a record falls within the shift-specific date range
     * @param dto The report data
     * @param req The request with startShift and endShift
     * @return true if the record is within the specified shift date range
     */
    private boolean isWithinShiftDateRange(ReportResDto dto, ReportReqDto req) {
        try {
            LocalDate recordDate = dto.getDate().toLocalDate();
            LocalDate startDate = SmsCommonUtils.convertStringToDateObject(req.getStartDate());
            LocalDate endDate = SmsCommonUtils.convertStringToDateObject(req.getEndDate());

            String recordShift = dto.getShift();

            // If record is before start date, exclude it
            if (recordDate.isBefore(startDate)) {
                return false;
            }

            // If record is after end date, exclude it
            if (recordDate.isAfter(endDate)) {
                return false;
            }

            // If record is on start date, check if shift is >= startShift
            if (recordDate.equals(startDate)) {
                return isShiftGreaterOrEqual(recordShift, req.getStartShift());
            }

            // If record is on end date, check if shift is <= endShift
            if (recordDate.equals(endDate)) {
                return isShiftLessOrEqual(recordShift, req.getEndShift());
            }

            // If record is between start and end dates, include it
            return true;

        } catch (Exception e) {
            // If there's any parsing error, include the record (fallback)
            return true;
        }
    }

    /**
     * Helper method to compare shifts (A < B < C)
     */
    private boolean isShiftGreaterOrEqual(String shift1, String shift2) {
        int order1 = getShiftOrder(shift1);
        int order2 = getShiftOrder(shift2);
        return order1 >= order2;
    }

    /**
     * Helper method to compare shifts (A < B < C)
     */
    private boolean isShiftLessOrEqual(String shift1, String shift2) {
        int order1 = getShiftOrder(shift1);
        int order2 = getShiftOrder(shift2);
        return order1 <= order2;
    }

    /**
     * Get numeric order for shift comparison (A=1, B=2, C=3)
     */
    private int getShiftOrder(String shift) {
        switch (shift.toUpperCase()) {
            case "A": return 1;
            case "B": return 2;
            case "C": return 3;
            default: return 0; // Unknown shift
        }
    }

    /**
     * Helper method to check if a heat report record falls within the shift-specific date range
     * @param dto The heat report data
     * @param req The request with startShift and endShift
     * @return true if the record is within the specified shift date range
     */
    private boolean isWithinHeatShiftDateRange(SmsHeatReportDto dto, ReportReqDto req) {
        try {
            // Parse dateAndShiftOfCasting which is in format "YYYY-MM-DD SHIFT" (e.g., "2025-04-01 A")
            String dateAndShift = dto.getDateAndShiftOfCasting();
            if (dateAndShift == null || dateAndShift.trim().isEmpty()) {
                return true; // Include if no date info
            }

            String[] parts = dateAndShift.trim().split("\\s+");
            if (parts.length < 2) {
                return true; // Include if format is unexpected
            }

            LocalDate recordDate = LocalDate.parse(parts[0]); // Parse date part
            String recordShift = parts[1]; // Extract shift part

            LocalDate startDate = SmsCommonUtils.convertStringToDateObject(req.getStartDate());
            LocalDate endDate = SmsCommonUtils.convertStringToDateObject(req.getEndDate());

            // If record is before start date, exclude it
            if (recordDate.isBefore(startDate)) {
                return false;
            }

            // If record is after end date, exclude it
            if (recordDate.isAfter(endDate)) {
                return false;
            }

            // If record is on start date, check if shift is >= startShift
            if (recordDate.equals(startDate)) {
                return isShiftGreaterOrEqual(recordShift, req.getStartShift());
            }

            // If record is on end date, check if shift is <= endShift
            if (recordDate.equals(endDate)) {
                return isShiftLessOrEqual(recordShift, req.getEndShift());
            }

            // If record is between start and end dates, include it
            return true;

        } catch (Exception e) {
            // If there's any parsing error, include the record (fallback)
            return true;
        }
    }

    private ReportResDto mapToReportResDto(Object[] row) {
    // Updated mapping to match the new query structure with concatenated caster numbers
    String formattedDate = (String) row[0];  // Already formatted as YYYY-MM-DD
    String sms = (String) row[1];
    String shift = (String) row[2];
    String casterNumbers = (String) row[3];  // Now contains concatenated caster numbers
    String railGrade = (String) row[4];
    Long noOfHeatCasted = ((Number) row[5]).longValue();
    Long noOfHeatRejected = ((Number) row[6]).longValue();
    Long noOfDivertedHeats = ((Number) row[7]).longValue();
    String rejectedHeatNumbers = (String) row[8];
    BigDecimal weightOfHeatsCast = (BigDecimal) row[9];
    BigDecimal weightOfPrimeBlooms = (BigDecimal) row[10];
    BigDecimal weightOfCOBlooms = (BigDecimal) row[11];
    BigDecimal weightOfAcceptedBlooms = (BigDecimal) row[12];
    BigDecimal weightOfRejectedBlooms = (BigDecimal) row[13];
    String reasonForRejection = (String) row[14];

    // Convert formatted date string back to Date object for DTO
    Date date;
    try {
        date = Date.valueOf(formattedDate);
    } catch (Exception e) {
        date = new Date(System.currentTimeMillis()); // fallback to current date
    }

    // Create formatted date and shift string for Excel export (same format as Heat Summary)
    String dateAndShift = formattedDate + " " + shift;

    ReportResDto dto = new ReportResDto(date, sms, shift, casterNumbers, railGrade, noOfHeatCasted, noOfHeatRejected,
            noOfDivertedHeats, rejectedHeatNumbers, weightOfHeatsCast, weightOfPrimeBlooms, weightOfCOBlooms,
            weightOfAcceptedBlooms, weightOfRejectedBlooms, reasonForRejection);

    // Set the formatted date and shift field
    dto.setDateAndShift(dateAndShift);

    return dto;
}

    @Override
    public HeatDtlEntity validateHeatNo(String heatNo) {
        // if heat did not complete bloom stage
        HeatDtlEntity hde = hdr.findByHeatNo(heatNo)
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "No heat detail found for the provided heat number. Add new heat.")));

        // if heat did not complete bloom stage
        if (hde.getIsDiverted()) {
            throw new SmsInvalidArgumentException(
                    new SmsErrorDetails(
                            AppConstant.ERROR_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Heat is marked as diverted."));
        }

        return hde;

    }

    @Override
    public void validateBloomHeat(String heatNo) {
        // if heat did not complete bloom stage
        bdr.findByCastNo(heatNo)
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "Provided heat did not complete bloom inspection yet.")));
    }

    @Override
    public void validateSmsHeat(String heatNo) {
        // if heat did not complete bloom stage
        hdr.findById(heatNo)
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "Provided heat not present in SMS.")));
    }

    @Override
    public List<SmsHeatReportDto> getHeatReport(ReportReqDto req) {
        // LocalDateTime startDate = CommonUtils.convertStringToDateObject(req.getStartDate()).atStartOfDay();
        // LocalDateTime endDate = CommonUtils.convertStringToDateObject(req.getEndDate()).atTime(LocalTime.MAX);

        // List<Object[]> objRes = hdr.getHeatReport(startDate, endDate);

        // return objRes.stream().map(result -> {
        //     SmsHeatReportDto dto = new SmsHeatReportDto();
        //     dto.setHeatNo((String) result[0]);
        //     dto.setSms((String) result[1]);
        //     dto.setCasterNo((String) result[2]);
        //     dto.setRailGrade((String) result[3]);
        //     dto.setDateAndShiftOfCasting((String) result[4]); // Assuming date format "yyyy-MM-dd HH:mm"

        //     dto.setSequenceNo((String) result[5]);
        //     dto.setTurnDownTemp((Integer) result[6]);
        //     dto.setDegassingVacuum((BigDecimal) result[7]);
        //     dto.setDegassingDuration((BigDecimal) result[8]);
        //     dto.setCastingTemp((Integer) result[9]);
        //     dto.setHydrogen((BigDecimal) result[10]);
        //     dto.setNitrogen((BigDecimal) result[11]);
        //     dto.setOxygen((BigDecimal) result[12]);
        //     dto.setChemical((String) result[13]);
        //     dto.setNoOfPrimeBlooms((Integer) result[14]);
        //     dto.setNoOfCoBlooms((Integer) result[15]);
        //     dto.setNoOfRejectedBlooms((Integer) result[16]);
        //     dto.setTotalCastWt((BigDecimal) result[17]);
        //     dto.setHeatRemark((String) result[18]);
        //     dto.setReasonForRejection((String) result[19]);
        //     dto.setProbeMakeName((String) result[20]);
        //     dto.setIsHydrisMeasuredBw80To100mOfCasting((Boolean) result[21]);
        //     dto.setIsProbeDippedBelow300mmFromSlagMetalInterface((Boolean) result[22]);
        //     dto.setMakeOfCastingPowder((String) result[23]);
        //     dto.setIsEmsFunctioning((Boolean) result[24]);
        //     dto.setIsSlagDetectorFunctioning((Boolean) result[25]);
        //     dto.setIsAmlcFunctioning((Boolean) result[26]);
        //     dto.setIsHydrogenMeasurementAutomatic((Boolean) result[27]);
        //     dto.setIsLadleToTundishUsed((Boolean) result[28]);
        //     dto.setIsTundishToMouldUsed((Boolean) result[29]);

        //     return dto;
        // }).collect(Collectors.toList());
        LocalDateTime startDate = SmsCommonUtils.convertStringToDateObject(req.getStartDate()).atStartOfDay();
        LocalDateTime endDate = SmsCommonUtils.convertStringToDateObject(req.getEndDate()).atTime(LocalTime.MAX);
    
        // Fetch raw query results
        List<Object[]> objRes = hdr.getHeatReport(startDate, endDate);

        // Map to DTO and apply shift-specific date range filtering if needed
        List<SmsHeatReportDto> allResults = objRes.stream().map(result -> {
            SmsHeatReportDto dto = new SmsHeatReportDto();
    
            dto.setHeatNo((String) result[0]);
            dto.setSmsNumber((String) result[1]);
            dto.setCasterNumber((String) result[2]);
            dto.setRailGrade((String) result[3]);
            dto.setDateAndShiftOfCasting((String) result[4]);
            dto.setManufacturer(result.length > 30 ? (String) result[30] : null);
            dto.setIeName(result.length > 31 ? (String) result[31] : null);
    
            dto.setSequenceNo((String) result[5]);
            dto.setTurnDownTemp(result[6] != null ? ((Number) result[6]).intValue() : null);
            dto.setDegassingVacuum(result[7] != null ? (BigDecimal) result[7] : null);
            dto.setDegassingDuration(result[8] != null ? (BigDecimal) result[8] : null);
            dto.setCastingTemp(result[9] != null ? ((Number) result[9]).intValue() : null);
            dto.setHydrogen(result[10] != null ? (BigDecimal) result[10] : null);
            dto.setNitrogen(result[11] != null ? (BigDecimal) result[11] : null);
            dto.setOxygen(result[12] != null ? (BigDecimal) result[12] : null);
            dto.setChemical((String) result[13]);
    
            dto.setNoOfPrimeBlooms(result[14] != null ? ((Number) result[14]).intValue() : null);
            dto.setNoOfCoBlooms(result[15] != null ? ((Number) result[15]).intValue() : null);
            dto.setNoOfRejectedBlooms(result[16] != null ? ((Number) result[16]).intValue() : null);
            dto.setTotalCastWt(result[17] != null ? (BigDecimal) result[17] : null);
            dto.setHeatRemark((String) result[18]);
            dto.setReasonForRejection((String) result[19]);
            dto.setProbeMakeName((String) result[20]);
    
            // Boolean fields: convert to Boolean safely
            dto.setIsHydrisMeasuredBw80To100mOfCasting("1".equals(String.valueOf(result[21]).trim()) || "true".equalsIgnoreCase(String.valueOf(result[21])));
            dto.setIsProbeDippedBelow300mmFromSlagMetalInterface("1".equals(String.valueOf(result[22]).trim()) || "true".equalsIgnoreCase(String.valueOf(result[22])));
            dto.setMakeOfCastingPowder((String) result[23]);
            dto.setIsEmsFunctioning("1".equals(String.valueOf(result[24]).trim()) || "true".equalsIgnoreCase(String.valueOf(result[24])));
            dto.setIsSlagDetectorFunctioning("1".equals(String.valueOf(result[25]).trim()) || "true".equalsIgnoreCase(String.valueOf(result[25])));
            dto.setIsAmlcFunctioning("1".equals(String.valueOf(result[26]).trim()) || "true".equalsIgnoreCase(String.valueOf(result[26])));
            dto.setIsHydrogenMeasurementAutomatic("1".equals(String.valueOf(result[27]).trim()) || "true".equalsIgnoreCase(String.valueOf(result[27])));
            dto.setIsLadleToTundishUsed("1".equals(String.valueOf(result[28]).trim()) || "true".equalsIgnoreCase(String.valueOf(result[28])));
            dto.setIsTundishToMouldUsed("1".equals(String.valueOf(result[29]).trim()) || "true".equalsIgnoreCase(String.valueOf(result[29])));
    
            return dto;
        }).collect(Collectors.toList());

        // Apply shift-specific date range filtering if both startShift and endShift are provided
        if (req.getStartShift() != null && req.getEndShift() != null) {
            return allResults.stream()
                .filter(dto -> isWithinHeatShiftDateRange(dto, req))
                .collect(Collectors.toList());
        }

        return allResults;
    }

    @Transactional
    @Override
    public void deleteHeatDtl(DeleteHeatReqDto req) {
        if (req == null || req.getHeatNo() == null || req.getHeatNo().trim().isEmpty()) {
            throw new SmsInvalidArgumentException(new SmsErrorDetails(
                    AppConstant.ERROR_CODE_MISSING_FIELDS,
                    AppConstant.ERROR_TYPE_CODE_MISSING_FIELDS,
                    AppConstant.ERROR_TYPE_MISSING_FIELDS,
                    "Heat number is required for deletion."));
        }

        String sms = req.getSms();
        Optional<SmsDutyEntity> sdeOpt = req.getDutyId() != null ? sdr.findByDutyId(req.getDutyId()) : Optional.empty();
        if (sdeOpt.isPresent()) {
            SmsDutyEntity sde = sdeOpt.get();
            assertShiftEditable(sde);
            // A heat another IE has worked on cannot be deleted from this shift
            if (!heatsWorkedByOtherIe(sde, List.of(req.getHeatNo())).isEmpty()) {
                throw new SmsInvalidArgumentException(new SmsErrorDetails(
                        AppConstant.ERROR_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_VALIDATION,
                        "This heat has data filled by another IE and cannot be deleted."));
            }
            if (sms == null || sms.trim().isEmpty()) {
                sms = sde.getSms();
            }
        }

        if (AppConstant.SMS_2.equalsIgnoreCase(sms)) {
            dhs2r.deleteByHeatNo(req.getHeatNo());
            hds2r.deleteById(req.getHeatNo());
        } else if (AppConstant.SMS_3.equalsIgnoreCase(sms)) {
            dhs3r.deleteByHeatNo(req.getHeatNo());
            hds3r.deleteById(req.getHeatNo());
        } else {
            // Fallback: check existence or delete from both safely
            if (hds2r.existsById(req.getHeatNo())) {
                dhs2r.deleteByHeatNo(req.getHeatNo());
                hds2r.deleteById(req.getHeatNo());
            }
            if (hds3r.existsById(req.getHeatNo())) {
                dhs3r.deleteByHeatNo(req.getHeatNo());
                hds3r.deleteById(req.getHeatNo());
            }
        }
    }

    @Override
    public StageDtlResDto getStageDtl(StageDtlReqDto req) {

        StageDtlResDto res = new StageDtlResDto();
        SmsDutyEntity sde = sdr.findByDutyId(req.getDutyId())
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "No duties found for the provided duty id.")));

        if (sde.getSms().equalsIgnoreCase(AppConstant.SMS_2)) {
            Optional<DutyHeatSms2Entity> dhs2eOpt = dhs2r
                    .findById(new DutyHeatRelationIdSms2(req.getDutyId(), req.getHeatNo()));

            if (dhs2eOpt.isPresent()) {
                res.setHeatProcurementStage(dhs2eOpt.get().getHeatProcurementStage());
                res.setHeatProcurementStageCode(
                        SmsHeatStageEnum.getCodeFromDesc(dhs2eOpt.get().getHeatProcurementStage()));
                res.setHeatSurrenderStage(dhs2eOpt.get().getHeatSurrenderStage());
                res.setHeatSurrenderStageCode(SmsHeatStageEnum.getCodeFromDesc(dhs2eOpt.get().getHeatSurrenderStage()));
            }

        }

        else if (sde.getSms().equalsIgnoreCase(AppConstant.SMS_3)) {
            Optional<DutyHeatSms3Entity> dhs3eOpt = dhs3r
                    .findById(new DutyHeatRelationIdSms3(req.getDutyId(), req.getHeatNo()));

            if (dhs3eOpt.isPresent()) {
                res.setHeatProcurementStage(dhs3eOpt.get().getHeatProcurementStage());
                res.setHeatProcurementStageCode(
                        SmsHeatStageEnum.getCodeFromDesc(dhs3eOpt.get().getHeatProcurementStage()));
                res.setHeatSurrenderStage(dhs3eOpt.get().getHeatSurrenderStage());
                res.setHeatSurrenderStageCode(SmsHeatStageEnum.getCodeFromDesc(dhs3eOpt.get().getHeatSurrenderStage()));
            }

        }

        return res;

        // Optional<DutyHeatRelationEntity> dhreOpt = dhrr
        // .findByDutyHeatRelationId(new DutyHeatRelationId(req.getDutyId(),
        // req.getHeatNo()) );

        // StageDtlResDto res = new StageDtlResDto();

        // if (dhreOpt.isPresent()) {
        // res.setHeatProcurementStage(dhreOpt.get().getHeatProcurementStage());
        // res.setHeatProcurementStageCode(SmsHeatStageEnum.getCodeFromDesc(dhreOpt.get().getHeatProcurementStage()));
        // res.setHeatSurrenderStage(dhreOpt.get().getHeatSurrenderStage());
        // res.setHeatSurrenderStageCode(SmsHeatStageEnum.getCodeFromDesc(dhreOpt.get().getHeatSurrenderStage()));
        // }

        // return res;
    }

    @Override
    public HeatDtlSms2Entity validateSms2Heat(String heatNo) {
        HeatDtlSms2Entity hds2e = hds2r.findByHeatNo(heatNo)
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "Provided heat number not present in SMS 2")));

        if (hds2e.getIsDiverted()) {
            throw new SmsInvalidArgumentException(
                    new SmsErrorDetails(
                            AppConstant.ERROR_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Heat is marked as diverted."));
        }

        return hds2e;
    }

    @Override
    public HeatDtlSms3Entity validateSms3Heat(String heatNo) {
        HeatDtlSms3Entity hds3e = hds3r.findByHeatNo(heatNo)
                .orElseThrow(() -> new SmsResourceNotFoundException(
                        new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_RESOURCE,
                                "Provided heat number not present in SMS 3")));

        if (hds3e.getIsDiverted()) {
            throw new SmsInvalidArgumentException(
                    new SmsErrorDetails(
                            AppConstant.ERROR_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Heat is marked as diverted."));
        }

        return hds3e;
    }

    @Override
    public void validateSms2Sms3Heat(String heatNo) {

        Optional<HeatDtlSms3Entity> hds3eOpt = hds3r.findByHeatNo(heatNo);
        Optional<HeatDtlSms2Entity> hds2eOpt = hds2r.findByHeatNo(heatNo);

        if(hds3eOpt.isPresent() || hds2eOpt.isPresent()){

        }
        else {
            throw new SmsResourceNotFoundException(
                    new SmsErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                            AppConstant.ERROR_TYPE_RESOURCE,
                            "Provided heat number " + heatNo + " not declared in SMS"));
        }

    }

    /**
     * A heat may be used after SMS (Rolling, Testing, QCT, Visual Inspection) only when SMS is fully complete:
     * heat_stage 'Complete' (SMS 2: stages 2–4 done; SMS 3: bloom details also done) and not diverted.
     */
    @Override
    public void validateHeatBloomStage(String heatNo) {
        String stage = null;
        boolean diverted = false;
        String sms = null;

        Optional<HeatDtlSms2Entity> sms2 = hds2r.findByHeatNo(heatNo);
        if (sms2.isPresent()) {
            stage = sms2.get().getHeatStage();
            diverted = Boolean.TRUE.equals(sms2.get().getIsDiverted());
            sms = AppConstant.SMS_2;
        } else {
            Optional<HeatDtlSms3Entity> sms3 = hds3r.findByHeatNo(heatNo);
            if (sms3.isPresent()) {
                stage = sms3.get().getHeatStage();
                diverted = Boolean.TRUE.equals(sms3.get().getIsDiverted());
                sms = AppConstant.SMS_3;
            }
        }

        String complete = SmsHeatStageEnum.COMPLETE.getDescription();
        if (sms != null && !diverted && complete.equalsIgnoreCase(stage)) {
            return;
        }

        String reason;
        if (sms == null) {
            reason = "is not declared in SMS.";
        } else if (diverted || "Diverted".equalsIgnoreCase(stage)) {
            reason = "is diverted in " + sms + ".";
        } else if (SmsHeatStageEnum.BLOOM.getDescription().equalsIgnoreCase(stage)) {
            reason = "has bloom details pending in " + sms + ". Please complete the bloom details in SMS first.";
        } else {
            reason = "is not complete in " + sms + " (current stage: " + (stage == null ? "-" : stage)
                    + "). Please complete all SMS stages first.";
        }
        throw new SmsInvalidArgumentException(new SmsErrorDetails(
                AppConstant.ERROR_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION,
                "Heat number " + heatNo + " " + reason));
    }

    /**
     * Validates that a heat number is not marked as diverted
     * Prevents editing/progression of diverted heats
     */
    private void validateHeatNotDiverted(String heatNo, String smsSystem) {
        System.out.println("DEBUG: Validating heat " + heatNo + " is not diverted in " + smsSystem);

        try {
            if (AppConstant.SMS_2.equalsIgnoreCase(smsSystem)) {
                Optional<HeatDtlSms2Entity> heatOpt = hds2r.findByHeatNo(heatNo);
                if (heatOpt.isPresent() && Boolean.TRUE.equals(heatOpt.get().getIsDiverted())) {
                    System.out.println("DEBUG: Heat " + heatNo + " is DIVERTED in SMS2 - blocking edit operation");
                    throw new SmsInvalidArgumentException(
                        new SmsErrorDetails(
                            AppConstant.ERROR_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Heat number " + heatNo + " is marked as diverted. Diverted heats cannot be edited or progressed to next stages."
                        )
                    );
                }
            } else if (AppConstant.SMS_3.equalsIgnoreCase(smsSystem)) {
                Optional<HeatDtlSms3Entity> heatOpt = hds3r.findByHeatNo(heatNo);
                if (heatOpt.isPresent() && Boolean.TRUE.equals(heatOpt.get().getIsDiverted())) {
                    System.out.println("DEBUG: Heat " + heatNo + " is DIVERTED in SMS3 - blocking edit operation");
                    throw new SmsInvalidArgumentException(
                        new SmsErrorDetails(
                            AppConstant.ERROR_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                            AppConstant.ERROR_TYPE_VALIDATION,
                            "Heat number " + heatNo + " is marked as diverted. Diverted heats cannot be edited or progressed to next stages."
                        )
                    );
                }
            }
            System.out.println("DEBUG: Heat " + heatNo + " is not diverted - allowing edit operation");
        } catch (SmsInvalidArgumentException e) {
            throw e; // Re-throw validation exceptions
        } catch (Exception e) {
            System.out.println("DEBUG: Error checking diverted status for heat " + heatNo + ": " + e.getMessage());
            // Don't block operations due to technical errors
        }
    }

}
