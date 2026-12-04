package com.sarthi.Sleeper.service.Impl;

import com.sarthi.Sleeper.dto.FinalCalDtos.*;
import com.sarthi.Sleeper.entity.FInalCall.FinalCallInspectionSectionB;
import com.sarthi.Sleeper.entity.FInalCall.FinalCallnspectionSectionA;
import com.sarthi.Sleeper.entity.FInalCall.SleeperSchedule;
import com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall;
import com.sarthi.Sleeper.entity.VendorPlant;
import com.sarthi.Sleeper.repository.FinalCallInspectionSectionBRepository;
import com.sarthi.Sleeper.repository.FinalCallnspectionSectionARepository;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperInspectionCallRepository;
import com.sarthi.Sleeper.repository.SleeperScheduleRepository;
import com.sarthi.Sleeper.repository.VendorPlantRepository;
import com.sarthi.Sleeper.service.FinalCallInspectionService;
import com.sarthi.Sleeper.util.SleeperQtyUtil;
import com.sarthi.constant.AppConstant;
import com.sarthi.entity.PoHeader;
import com.sarthi.entity.PoItem;
import com.sarthi.entity.UserMaster;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.repository.PoHeaderRepository;
import com.sarthi.repository.PoItemRepository;
import com.sarthi.repository.RioUserRepository;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.repository.UserRoleMasterRepository;
import com.sarthi.util.NotificationService;
import com.sarthi.util.RioUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FinalCallInspectionServiceImpl implements FinalCallInspectionService {


        private final SleeperInspectionCallRepository callRepo;
        private final PoHeaderRepository poHeaderRepo;
        private final PoItemRepository poItemRepo;

        private final FinalCallnspectionSectionARepository  repoFinalSectionA;
        private final FinalCallInspectionSectionBRepository  repoSectionb;

        private final SleeperScheduleRepository sleeperScheduleRepository;

        private final NotificationService notificationService;

        @Autowired(required = false)
        private UserMasterRepository userMasterRepository;
        @Autowired(required = false)
        private UserRoleMasterRepository userRoleMasterRepository;
        @Autowired(required = false)
        private RioUserRepository rioUserRepository;
        @Autowired(required = false)
        private VendorPlantRepository vendorPlantRepository;
        @Autowired(required = false)
        private JdbcTemplate jdbcTemplate;

        private void validateSleeperScheduleRio(String callNo, Long actorUserId) {
            if (callNo == null || callNo.isBlank() || callRepo == null || poHeaderRepo == null) {
                return;
            }
            SleeperInspectionCall call = callRepo.findByCallNo(callNo.trim()).orElse(null);
            if (call == null || call.getPoNo() == null || call.getPoNo().isBlank()) {
                return;
            }
            PoHeader poHeader = poHeaderRepo.findFirstByPoNoOrL5PoNo(call.getPoNo().trim()).orElse(null);
            if (poHeader == null || poHeader.getCaseNo() == null || poHeader.getCaseNo().isBlank()) {
                return;
            }
            String plantRio = null;
            if (call.getPlantId() != null && !call.getPlantId().isBlank() && vendorPlantRepository != null) {
                List<VendorPlant> vps = vendorPlantRepository.findMatchingPlants(call.getPlantId().trim());
                if (vps != null) {
                    for (VendorPlant vp : vps) {
                        if (vp.getRio() != null && !vp.getRio().isBlank()) {
                            plantRio = vp.getRio().trim();
                            break;
                        }
                    }
                }
            }
            String targetCaseNo = poHeader.getCaseNo().trim();
            if (plantRio != null && !plantRio.isEmpty()) {
                String prefix = plantRio.substring(0, 1).toUpperCase();
                for (String token : targetCaseNo.split(",")) {
                    String trimmed = token.trim();
                    if (trimmed.toUpperCase().startsWith(prefix)) {
                        targetCaseNo = trimmed;
                        break;
                    }
                }
            }
            UserMaster actionUser = (actorUserId != null && userMasterRepository != null)
                    ? userMasterRepository.findByUserId(Math.toIntExact(actorUserId)).orElse(null)
                    : null;
            RioUtil.validateIeCaseRioAccess(
                    RioUtil.getAuthenticatedUser(),
                    actionUser,
                    userRoleMasterRepository,
                    jdbcTemplate,
                    rioUserRepository,
                    targetCaseNo,
                    callNo
            );
        }
        public InspectionCallSection1Response getDetails(String callNo) {

            SleeperInspectionCall call = callRepo.findByCallNo(callNo)
                    .orElseThrow(() -> new RuntimeException("Call not found"));

            PoHeader poHeader = poHeaderRepo.findByPoNo(call.getPoNo())
                    .orElse(null);

            PoItem poItem = null;
            if (poHeader != null) {
                poItem = poItemRepo.findByPoHeader_PoNoAndItemSrNo(call.getPoNo(), call.getSrNo())
                        .orElse(null);

                if (poItem == null && poHeader.getId() != null) {
                    try {
                        String targetSr = call.getSrNo();
                        if (targetSr != null && targetSr.contains("/")) {
                            targetSr = targetSr.substring(targetSr.lastIndexOf("/") + 1).trim();
                        }
                        final String srToMatch = targetSr != null ? targetSr : "";
                        poItem = poItemRepo.findByPoHeader_Id(poHeader.getId()).stream()
                                .filter(pi -> pi.getItemSrNo() != null && (
                                        pi.getItemSrNo().trim().equals(srToMatch) ||
                                        pi.getItemSrNo().trim().replaceFirst("^0+(?!$)", "").equals(srToMatch.replaceFirst("^0+(?!$)", ""))
                                ))
                                .findFirst()
                                .orElse(null);
                    } catch (Exception ignored) {}
                }
            }

            String bpo = null;
            if (poItem != null && poItem.getBillPayOffDesc() != null && !poItem.getBillPayOffDesc().isBlank()) {
                bpo = poItem.getBillPayOffDesc();
            } else if (poHeader != null && poHeader.getBillPayOffName() != null && !poHeader.getBillPayOffName().isBlank()) {
                bpo = poHeader.getBillPayOffName();
            } else if (poHeader != null && poHeader.getBillPayOff() != null && !poHeader.getBillPayOff().isBlank()) {
                bpo = poHeader.getBillPayOff();
            }

            var savedOpt = repoFinalSectionA.findByCallNo(callNo);
            if (savedOpt.isPresent()) {
                FinalCallnspectionSectionA saved = savedOpt.get();
                InspectionCallSection1Response res = new InspectionCallSection1Response();
                res.setRlyPoNo(saved.getRlyPoNo());
                res.setPoDate(saved.getPoDate());
                res.setPoQty(saved.getPoQty());
                res.setUom(poItem != null && poItem.getUom() != null ? poItem.getUom() : "Nos");
                res.setVendorName(saved.getVendorName());
                res.setMaNo(saved.getMaNo());
                res.setMaDate(saved.getMaDate() != null ? saved.getMaDate().toString() : "N/A");
                res.setPurchasingAuthority(saved.getPurchasingAuthority());

                String savedBpo = saved.getBillPayingOfficer();
                if (savedBpo == null || savedBpo.trim().isEmpty() || savedBpo.trim().equals("-")) {
                    savedBpo = bpo;
                }
                res.setBillPayingOfficer(savedBpo != null && !savedBpo.isBlank() ? savedBpo : "-");
                return res;
            }

            InspectionCallSection1Response res = new InspectionCallSection1Response();

            // Mapping UI fields
            if (poHeader != null) {
                res.setRlyPoNo(poHeader.getRlyShortName() + " / " + poHeader.getPoNo() + " / " + call.getSrNo());
                res.setPoDate(poHeader.getPoDate());
                res.setVendorName(poHeader.getVendorDetails());
                res.setPurchasingAuthority(com.sarthi.util.PurchaserFormatter.format(poHeader.getPurchaserDetail()));
            } else {
                res.setRlyPoNo(call.getPoNo() + " / " + call.getSrNo());
            }
            // Exact PO item qty (decimal column), so fractional quantities such as 4238.25 Mtr are not rounded
            res.setPoQty(poItem != null ? poItem.getQtyExact() : null);
            res.setUom(poItem != null && poItem.getUom() != null ? poItem.getUom() : "Nos");
            res.setMaNo("N/A"); // not available in entity
            res.setMaDate("N/A");
            res.setBillPayingOfficer(bpo != null && !bpo.isBlank() ? bpo : "-");

            return res;
        }


    public InspectionCallSection2DetailsResponse getSectionB(String callNo) {

        SleeperInspectionCall call = callRepo.findByCallNo(callNo)
                .orElseThrow(() -> new RuntimeException("Call not found"));

        PoHeader poHeader = poHeaderRepo.findByPoNo(call.getPoNo())
                .orElseThrow(() -> new RuntimeException("PO not found"));

        PoItem poItem = poItemRepo
                .findByPoHeader_PoNoAndItemSrNo(call.getPoNo(), call.getSrNo())
                .orElseThrow(() -> new RuntimeException("PO Item not found"));

        InspectionCallSection2DetailsResponse res = new InspectionCallSection2DetailsResponse();

        res.setInspectionCallNo(call.getCallNo());
        res.setInspectionCallDate(call.getCreatedAt());

        // Desired Inspection Date
        res.setInspectionDesiredDate(call.getDesiredInspectionDate());

        res.setRlyPoSr(poHeader.getRlyShortName() + "/" + poHeader.getPoNo() + "/" + call.getSrNo());

        res.setItemDesc(poItem.getItemDesc());

        res.setProductType(null);
        res.setTypeOfErc(call.getSleeperType());

        res.setPoSrQtyUnit(SleeperQtyUtil.plain(poItem.getQtyExact()) + " " + poItem.getUom());

        res.setConsignee(
                poItem.getConsigneeRly() + "/" + poItem.getConsigneeDetail()
        );

        res.setOrigDp(poItem.getDeliveryDate());
        res.setExtDp(poItem.getExtendedDeliveryDate());

        res.setOrigDpStart(null);

        res.setStageOfInspection(call.getStatus());

        res.setCallQtyMt(call.getTotalOffered());

        // Place of Inspection = the plant the call was raised for (vendor_plant.plant_name via call.plant_id),
        // not the PO firm's registered address. Falls back to firm details if the plant cannot be resolved.
        String plantPoi = null;
        try {
            if (call.getPlantId() != null && !call.getPlantId().isBlank() && vendorPlantRepository != null) {
                List<VendorPlant> vps = vendorPlantRepository.findMatchingPlants(call.getPlantId().trim());
                if (vps != null && !vps.isEmpty()) {
                    VendorPlant vp = vps.stream()
                            .filter(p -> p.getPlantId() != null && p.getPlantId().trim().equals(call.getPlantId().trim()))
                            .findFirst()
                            .orElse(vps.get(0));
                    if (vp.getPlantName() != null && !vp.getPlantName().isBlank()) {
                        plantPoi = vp.getPlantName().trim();
                    }
                }
            }
        } catch (Exception ignored) {
            plantPoi = null;
        }
        res.setPlaceOfInspection(plantPoi != null ? plantPoi : poHeader.getFirmDetails());

        res.setProcessIcNumbers(null);
        res.setRemarks(null);

        return res;
    }

    public SectionARequest create(SectionARequest req) {

        FinalCallnspectionSectionA entity = new FinalCallnspectionSectionA();

        entity.setCallNo(req.getCallNo());
        entity.setRlyPoNo(req.getRlyPoNo());
        entity.setPoDate(req.getPoDate());
        entity.setPoQty(req.getPoQty());
        entity.setVendorName(req.getVendorName());

        entity.setMaNo(req.getMaNo());
        entity.setMaDate(req.getMaDate());

        entity.setPurchasingAuthority(req.getPurchasingAuthority());
        entity.setBillPayingOfficer(req.getBillPayingOfficer());

        entity.setPlantId(req.getPlantId());
        entity.setVendorCode(req.getVendorCode());
        entity.setShift(req.getShift());

        entity.setCreatedBy(req.getCreatedBy());
        entity.setCreatedDate(LocalDateTime.now());

        FinalCallnspectionSectionA saved =
                repoFinalSectionA.save(entity);

        return mapToResponse(saved);
    }

    private SectionARequest mapToResponse(FinalCallnspectionSectionA entity) {

        SectionARequest res = new SectionARequest();

        res.setCallNo(entity.getCallNo());
        res.setRlyPoNo(entity.getRlyPoNo());
        res.setPoDate(entity.getPoDate());
        res.setPoQty(entity.getPoQty());
        res.setVendorName(entity.getVendorName());

        res.setMaNo(entity.getMaNo());
        res.setMaDate(entity.getMaDate());

        res.setPurchasingAuthority(entity.getPurchasingAuthority());
        res.setBillPayingOfficer(entity.getBillPayingOfficer());

        res.setPlantId(entity.getPlantId());
        res.setVendorCode(entity.getVendorCode());
        res.setShift(entity.getShift());

        res.setCreatedBy(entity.getCreatedBy());

        return res;
    }


    public SectionBRequest create(SectionBRequest req) {

       FinalCallInspectionSectionB entity = new FinalCallInspectionSectionB();

        entity.setCallNo(req.getCallNo());

        entity.setInspectionCallDate(req.getInspectionCallDate());
        entity.setInspectionDesiredDate(req.getInspectionDesiredDate());

        entity.setRlyPoSr(req.getRlyPoSr());
        entity.setItemDesc(req.getItemDesc());

        entity.setProductType(req.getProductType());
        entity.setTypeOfErc(req.getTypeOfErc());

        entity.setPoSrQtyUnit(req.getPoSrQtyUnit());
        entity.setConsignee(req.getConsignee());

        entity.setOrigDp(req.getOrigDp());
        entity.setExtDp(req.getExtDp());
        entity.setOrigDpStart(req.getOrigDpStart());

        entity.setStageOfInspection(req.getStageOfInspection());
        entity.setCallQtyMt(req.getCallQtyMt());

        entity.setPlaceOfInspection(req.getPlaceOfInspection());

        entity.setProcessIcNumbers(req.getProcessIcNumbers());
        entity.setRemarks(req.getRemarks());

        entity.setPlantId(req.getPlantId());
        entity.setVendorCode(req.getVendorCode());
        entity.setShift(req.getShift());

        entity.setCreatedBy(req.getCreatedBy());
        entity.setCreatedDate(LocalDateTime.now());

        FinalCallInspectionSectionB res = repoSectionb.save(entity);

        return mapToSectionBResponse(res);
    }

    private SectionBRequest mapToSectionBResponse(FinalCallInspectionSectionB entity) {

        SectionBRequest res = new SectionBRequest();

        res.setCallNo(entity.getCallNo());

        res.setInspectionCallDate(entity.getInspectionCallDate());
        res.setInspectionDesiredDate(entity.getInspectionDesiredDate());

        res.setRlyPoSr(entity.getRlyPoSr());
        res.setItemDesc(entity.getItemDesc());

        res.setProductType(entity.getProductType());
        res.setTypeOfErc(entity.getTypeOfErc());

        res.setPoSrQtyUnit(entity.getPoSrQtyUnit());
        res.setConsignee(entity.getConsignee());

        res.setOrigDp(entity.getOrigDp());
        res.setExtDp(entity.getExtDp());
        res.setOrigDpStart(entity.getOrigDpStart());

        res.setStageOfInspection(entity.getStageOfInspection());
        res.setCallQtyMt(entity.getCallQtyMt());

        res.setPlaceOfInspection(entity.getPlaceOfInspection());

        res.setProcessIcNumbers(entity.getProcessIcNumbers());
        res.setRemarks(entity.getRemarks());

        res.setPlantId(entity.getPlantId());
        res.setVendorCode(entity.getVendorCode());
        res.setShift(entity.getShift());

        res.setCreatedBy(entity.getCreatedBy());

        return res;
    }

    public SleeperScheduleRequest create(SleeperScheduleRequest req) {

        validateSleeperScheduleRio(req.getCallNo(), req.getCreatedBy());

        if (sleeperScheduleRepository.existsByCallNo(req.getCallNo())) {
            req.setUpdatedBy(req.getCreatedBy());
            return update(req);
        }

        SleeperSchedule entity = new SleeperSchedule();

        entity.setCallNo(req.getCallNo());
        entity.setScheduleDate(req.getScheduleDate());
        entity.setReason(req.getReason());

        entity.setPlantId(req.getPlantId());
        entity.setVendorCode(req.getVendorCode());
        entity.setShift(req.getShift());

        entity.setCreatedBy(req.getCreatedBy());
        entity.setCreatedDate(LocalDateTime.now());

        SleeperSchedule saved = sleeperScheduleRepository.save(entity);
        String productType = "SLLEPER";
        notificationService.sendInspectionScheduledNotification(
                productType,
                req.getCallNo(),
                Math.toIntExact(req.getCreatedBy())
        );
        return mapToResponse(saved);
    }

    public SleeperScheduleRequest update(SleeperScheduleRequest req) {

        validateSleeperScheduleRio(req.getCallNo(), req.getUpdatedBy() != null ? req.getUpdatedBy() : req.getCreatedBy());

        SleeperSchedule entity = sleeperScheduleRepository.findByCallNo(req.getCallNo())
                .orElse(null);

        if (entity == null) {
            return create(req);
        }

        entity.setCallNo(req.getCallNo());
        entity.setScheduleDate(req.getScheduleDate());
        entity.setReason(req.getReason());

        if (req.getPlantId() != null) entity.setPlantId(req.getPlantId());
        if (req.getVendorCode() != null) entity.setVendorCode(req.getVendorCode());
        if (req.getShift() != null) entity.setShift(req.getShift());

        entity.setUpdatedBy(req.getUpdatedBy());
        entity.setUpdatedDate(LocalDateTime.now());

        SleeperSchedule updated = sleeperScheduleRepository.save(entity);

        return mapToResponse(updated);
    }

    private SleeperScheduleRequest mapToResponse(SleeperSchedule entity) {

        SleeperScheduleRequest res = new SleeperScheduleRequest();

        res.setCallNo(entity.getCallNo());
        res.setScheduleDate(entity.getScheduleDate());
        res.setReason(entity.getReason());

        res.setPlantId(entity.getPlantId());
        res.setVendorCode(entity.getVendorCode());
        res.setShift(entity.getShift());

        res.setCreatedBy(entity.getCreatedBy());

        return res;
    }

    @Override
    public SleeperScheduleRequest getSchedule(String callNo) {
        return sleeperScheduleRepository.findByCallNo(callNo)
                .map(this::mapToResponse)
                .orElse(null);
    }

}
