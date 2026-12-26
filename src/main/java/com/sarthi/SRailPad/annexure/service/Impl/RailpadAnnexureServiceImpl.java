package com.sarthi.SRailPad.annexure.service.Impl;

import com.sarthi.SRailPad.annexure.dto.RailpadAnnexureHeaderDto;
import com.sarthi.SRailPad.annexure.dto.RailpadAnnexureResponseDto;
import com.sarthi.SRailPad.annexure.service.RailpadAnnexureService;
import com.sarthi.SRailPad.dto.RailpadFinalIcEditDTO;
import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import com.sarthi.SRailPad.service.inspectionCall.RailInspectionCallService;
import com.sarthi.entity.PoHeader;
import com.sarthi.repository.PoHeaderRepository;
import com.sarthi.repository.PoItemRepository;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.SRailPad.service.RailpadFinalIcEditService;
import com.sarthi.SRailPad.service.RailpadFinalIcSaveChangesService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalAdhesionTestService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalAshContentService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalCompressionSetService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalElectricalResistanceService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalElongationService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalHardnessTestService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalInspectionLotResultsService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalLoadTestService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalModulusService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalNcrAdhesionTestService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalNcrBreakingLoadTestService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalNcrNylonCordTestService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalOzoneTestService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalPeriodicAbrasionService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalPeriodicDurabilityService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalPeriodicTgaService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalResilienceTestService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalSecantStiffnessTestService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalSpecificGravityService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalTensileStrengthService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalTensionSetService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalVisualDimensionalInspectionService;
import com.sarthi.SRailPad.service.ieVerification.RailFinalWeightTestService;
import com.sarthi.constant.AppConstant;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RailpadAnnexureServiceImpl implements RailpadAnnexureService {

    private final RailFinalInspectionLotResultsService lotResultsService;
    private final RailFinalHardnessTestService hardnessService;
    private final RailFinalTensileStrengthService tensileService;
    private final RailFinalElongationService elongationService;
    private final RailFinalModulusService modulusService;
    private final RailFinalCompressionSetService compressionService;
    private final RailFinalTensionSetService tensionService;
    private final RailFinalLoadTestService loadService;
    private final RailFinalElectricalResistanceService electricalService;
    private final RailFinalSpecificGravityService specificGravityService;
    private final RailFinalAshContentService ashService;
    private final RailFinalResilienceTestService resilienceService;
    private final RailFinalOzoneTestService ozoneService;
    private final RailFinalPeriodicDurabilityService durabilityService;
    private final RailFinalPeriodicTgaService tgaService;
    private final RailFinalPeriodicAbrasionService abrasionService;
    private final RailFinalAdhesionTestService adhesionService;
    private final RailFinalSecantStiffnessTestService secantService;
    private final RailFinalNcrAdhesionTestService ncrAdhesionService;
    private final RailFinalNcrBreakingLoadTestService ncrBreakingService;
    private final RailFinalNcrNylonCordTestService ncrCordService;
    private final RailFinalVisualDimensionalInspectionService visualDimService;
    private final RailFinalWeightTestService weightService;
    private final RailpadFinalIcEditService icEditService;
    private final RailpadFinalIcSaveChangesService icSaveChangesService;
    private final RailInspectionCallService inspectionCallService;
    private final UserMasterRepository userMasterRepository;
    private final PoHeaderRepository poHeaderRepository;
    private final PoItemRepository poItemRepository;

    @Override
    public RailpadAnnexureResponseDto getPolymerContent(String callNo, String icNumber) {
        return build(callNo, icNumber, Map.of("tga", tgaService::getByCallNo));
    }

    @Override
    public RailpadAnnexureResponseDto getComposition(String callNo, String icNumber) {
        return build(callNo, icNumber, Map.of("sg", specificGravityService::getByCallNo, "ash", ashService::getByCallNo));
    }

    @Override
    public RailpadAnnexureResponseDto getVisual(String callNo, String icNumber) {
        return build(callNo, icNumber, Map.of("visualDim", visualDimService::getByCallNo));
    }

    @Override
    public RailpadAnnexureResponseDto getDimension(String callNo, String icNumber) {
        return build(callNo, icNumber, Map.of("visualDim", visualDimService::getByCallNo));
    }

    @Override
    public RailpadAnnexureResponseDto getPhysical(String callNo, String icNumber) {
        return build(callNo, icNumber, Map.of(
                "hardness", hardnessService::getByCallNo,
                "tensile", tensileService::getByCallNo,
                "elongation", elongationService::getByCallNo,
                "modulus", modulusService::getByCallNo,
                "compression", compressionService::getByCallNo,
                "tension", tensionService::getByCallNo,
                "load", loadService::getByCallNo,
                "electrical", electricalService::getByCallNo));
    }

    @Override
    public RailpadAnnexureResponseDto getResilience(String callNo, String icNumber) {
        return build(callNo, icNumber, Map.of(
                "resilience", resilienceService::getByCallNo,
                "ozone", ozoneService::getByCallNo,
                "durability", durabilityService::getByCallNo,
                "tga", tgaService::getByCallNo,
                "abrasion", abrasionService::getByCallNo));
    }

    // Both pad families are returned; the screen picks NCRGRSP or CGRSP rows by pad type
    @Override
    public RailpadAnnexureResponseDto getAdhesion(String callNo, String icNumber) {
        return build(callNo, icNumber, Map.of(
                "ncrAdhesion", ncrAdhesionService::getByCallNo,
                "ncrBreaking", ncrBreakingService::getByCallNo,
                "adhesion", adhesionService::getByCallNo,
                "secant", secantService::getByCallNo));
    }

    @Override
    public RailpadAnnexureResponseDto getNylonCordWeight(String callNo, String icNumber) {
        return build(callNo, icNumber, Map.of("ncrCord", ncrCordService::getByCallNo, "weight", weightService::getByCallNo));
    }

    // One bulk lookup (no N+1); full name when set, else user name
    @Override
    public Map<String, String> getUserNames(List<Integer> userIds) {
        if (userIds == null || userIds.isEmpty()) return Map.of();
        Map<String, String> names = new LinkedHashMap<>();
        userMasterRepository.findAllById(userIds.stream().filter(Objects::nonNull).distinct().limit(50).toList())
                .forEach(u -> names.put(String.valueOf(u.getUserId()),
                        u.getFullName() != null && !u.getFullName().isBlank() ? u.getFullName() : u.getUsername()));
        return names;
    }

    // ITP observation column covers every final test, so all are loaded in one request
    @Override
    public RailpadAnnexureResponseDto getItp(String callNo, String icNumber) {
        Map<String, Function<String, List<?>>> all = new LinkedHashMap<>();
        all.put("visualDim", visualDimService::getByCallNo);
        all.put("hardness", hardnessService::getByCallNo);
        all.put("tensile", tensileService::getByCallNo);
        all.put("elongation", elongationService::getByCallNo);
        all.put("modulus", modulusService::getByCallNo);
        all.put("compression", compressionService::getByCallNo);
        all.put("tension", tensionService::getByCallNo);
        all.put("load", loadService::getByCallNo);
        all.put("electrical", electricalService::getByCallNo);
        all.put("ash", ashService::getByCallNo);
        all.put("sg", specificGravityService::getByCallNo);
        all.put("tga", tgaService::getByCallNo);
        all.put("durability", durabilityService::getByCallNo);
        all.put("resilience", resilienceService::getByCallNo);
        all.put("ozone", ozoneService::getByCallNo);
        all.put("abrasion", abrasionService::getByCallNo);
        all.put("adhesion", adhesionService::getByCallNo);
        all.put("secant", secantService::getByCallNo);
        all.put("weight", weightService::getByCallNo);
        all.put("ncrCord", ncrCordService::getByCallNo);
        all.put("ncrAdhesion", ncrAdhesionService::getByCallNo);
        all.put("ncrBreaking", ncrBreakingService::getByCallNo);
        return build(callNo, icNumber, all);
    }

    /** Loads the annexure's tests plus lot results and IC header for one call. */
    private RailpadAnnexureResponseDto build(String callNo, String icNumber, Map<String, Function<String, List<?>>> loaders) {
        if (callNo == null || callNo.isBlank()) {
            throw new InvalidInputException(new ErrorDetails(AppConstant.INVALID_INPUT, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                    AppConstant.ERROR_TYPE_VALIDATION, "Call number is required"));
        }
        String call = callNo.trim();
        Map<String, List<?>> tests = new LinkedHashMap<>();
        loaders.forEach((key, loader) -> tests.put(key, nonNull(loader.apply(call))));
        List<?> lotResults = nonNull(lotResultsService.getByCallNo(call));

        List<Object> allRows = new ArrayList<>(lotResults);
        tests.values().forEach(allRows::addAll);
        // Offered qty (Nos) of the call = sum of the lots' offered qty in the final lot results
        int offeredNos = lotResults.stream()
                .map(r -> new BeanWrapperImpl(r).getPropertyValue("offeredQty"))
                .filter(Number.class::isInstance).mapToInt(n -> ((Number) n).intValue()).sum();
        // Pad type / drawing as raised in the call (e.g. "6mm NCR GRSP", RDSO/T-8747): decides 6 mm vs 10 mm values
        RailInspectionCall raised = inspectionCallService.getByCallNo(call);
        String testPadType = distinctText(allRows, "railpadType").stream().findFirst().orElse("");
        return RailpadAnnexureResponseDto.builder()
                .callNo(call)
                .ibsCaseNo(ibsCaseNo(raised))
                .offeredQtyNos(offeredNos)
                .lots(distinctText(allRows, "lotNo"))
                .padType(raised != null && raised.getRailPadType() != null && !raised.getRailPadType().isBlank()
                        ? raised.getRailPadType() : testPadType)
                .drawingNo(raised == null ? "" : Objects.toString(raised.getDrawingNo(), ""))
                .callLots(callLotNos(raised))
                .header(header(call, icNumber))
                .tests(tests)
                .build();
    }

    // IC edit (final signed values) first; each field falls back to the save-changes draft
    private RailpadAnnexureHeaderDto header(String callNo, String icNumber) {
        String key = icNumber == null || icNumber.isBlank() ? callNo : icNumber.trim();
        RailpadFinalIcEditDTO edit = icEditService.getByIcNumber(key);
        RailpadFinalIcEditDTO draft = icSaveChangesService.getByIcNumber(key);
        return RailpadAnnexureHeaderDto.builder()
                .icNo(first(edit, draft, RailpadFinalIcEditDTO::getIcNumber, key))
                .date(first(edit, draft, RailpadFinalIcEditDTO::getCertificateDate, ""))
                .bookNo(first(edit, draft, RailpadFinalIcEditDTO::getBookNo, ""))
                .setNo(first(edit, draft, RailpadFinalIcEditDTO::getSetNo, ""))
                .ieName(first(edit, draft, RailpadFinalIcEditDTO::getInspectingEngineer, ""))
                .description(first(edit, draft, RailpadFinalIcEditDTO::getDescription, ""))
                .inspectionDate(first(edit, draft, RailpadFinalIcEditDTO::getDatesOfInspection, ""))
                .placeOfInspection(first(edit, draft, RailpadFinalIcEditDTO::getPlaceOfInspection, ""))
                .sealingPattern(first(edit, draft, RailpadFinalIcEditDTO::getSealingPattern, ""))
                .build();
    }

    private static String first(RailpadFinalIcEditDTO edit, RailpadFinalIcEditDTO draft,
                                Function<RailpadFinalIcEditDTO, String> field, String fallback) {
        for (RailpadFinalIcEditDTO dto : new RailpadFinalIcEditDTO[]{edit, draft}) {
            String value = dto == null ? null : field.apply(dto);
            if (value != null && !value.isBlank()) return value;
        }
        return fallback;
    }

    // The test DTOs share lotNo / railpadType properties but no common type, so read them by name
    private static List<String> distinctText(List<?> rows, String property) {
        Set<String> values = new LinkedHashSet<>();
        for (Object row : rows) {
            if (row == null) continue;
            BeanWrapperImpl bean = new BeanWrapperImpl(row);
            Object value = bean.isReadableProperty(property) ? bean.getPropertyValue(property) : null;
            if (value != null && !value.toString().isBlank()) values.add(value.toString().trim());
        }
        return new ArrayList<>(values);
    }

    // IBS case no. as on the Rail Pad call lists: PO header case no., else the case no. of the call's PO item (Sr.)
    private String ibsCaseNo(RailInspectionCall raised) {
        if (raised == null || raised.getPoNo() == null || raised.getPoNo().isBlank()) return "";
        PoHeader po = poHeaderRepository.findByPoNo(raised.getPoNo().trim()).orElse(null);
        if (po == null) return "";
        if (po.getCaseNo() != null && !po.getCaseNo().isBlank()) return po.getCaseNo().trim();
        String sr = raised.getPoSr() == null ? "" : raised.getPoSr().trim();
        return poItemRepository.findByPoHeader_Id(po.getId()).stream()
                .filter(i -> i.getCaseNo() != null && !i.getCaseNo().isBlank())
                .filter(i -> sr.isEmpty() || sr.equalsIgnoreCase(Objects.toString(i.getItemSrNo(), "").trim()))
                .map(i -> i.getCaseNo().trim()).findFirst().orElse("");
    }

    // Vendor's lot numbers as raised in the call, in call order (shown as the annexure lot headings)
    private static List<String> callLotNos(RailInspectionCall raised) {
        if (raised == null || raised.getLots() == null) return List.of();
        return raised.getLots().stream()
                .map(lot -> lot.getLotNo() == null ? "" : lot.getLotNo().trim())
                .filter(lotNo -> !lotNo.isEmpty())
                .toList();
    }

    private static List<?> nonNull(List<?> rows) {
        return rows == null ? List.of() : rows;
    }
}
