package com.sarthi.callvalue.service.impl;

import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCallRepository;
import com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperInspectionCallRepository;
import com.sarthi.callvalue.CallValueConstants;
import com.sarthi.callvalue.dto.AssignmentDecision;
import com.sarthi.callvalue.dto.CallValueInfoDto;
import com.sarthi.callvalue.service.CallValueService;
import com.sarthi.entity.PoHeader;
import com.sarthi.entity.PoItem;
import com.sarthi.entity.UserMaster;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.entity.rawmaterial.InspectionCall;
import com.sarthi.repository.PoHeaderRepository;
import com.sarthi.repository.PoItemRepository;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.repository.IePincodePoiMappingRepository;
import com.sarthi.repository.PoiProcessIeMappingRepository;
import com.sarthi.Sleeper.entity.SleeperWorkflowTransaction;
import com.sarthi.Sleeper.repository.SleeperPoiIeMappingRepository;
import com.sarthi.Sleeper.repository.SleeperWorkflowRepository;
import com.sarthi.SRailPad.entity.RailWorkflowTransaction;
import com.sarthi.SRailPad.repository.RailPoiIeMappingRepository;
import com.sarthi.SRailPad.repository.RailWorkflowTransactionRepository;
import com.sarthi.repository.finalmaterial.FinalInspectionDetailsRepository;
import com.sarthi.repository.processmaterial.ProcessInspectionDetailsRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.repository.rawmaterial.RmInspectionDetailsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import static com.sarthi.callvalue.CallValueConstants.PRODUCT_ERC;
import static com.sarthi.callvalue.CallValueConstants.PRODUCT_RAIL_PAD;
import static com.sarthi.callvalue.CallValueConstants.PRODUCT_SLEEPER;
import static com.sarthi.callvalue.CallValueConstants.REGULAR;
import static com.sarthi.callvalue.CallValueConstants.REGULAR_IE_LIMIT;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CallValueServiceImpl implements CallValueService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final InspectionCallRepository inspectionCallRepository;
    private final RmInspectionDetailsRepository rmInspectionDetailsRepository;
    private final ProcessInspectionDetailsRepository processInspectionDetailsRepository;
    private final FinalInspectionDetailsRepository finalInspectionDetailsRepository;
    private final SleeperInspectionCallRepository sleeperInspectionCallRepository;
    private final RailInspectionCallRepository railInspectionCallRepository;
    private final PoHeaderRepository poHeaderRepository;
    private final PoItemRepository poItemRepository;
    private final UserMasterRepository userMasterRepository;
    private final IePincodePoiMappingRepository iePincodePoiMappingRepository;
    private final PoiProcessIeMappingRepository poiProcessIeMappingRepository;
    private final SleeperWorkflowRepository sleeperWorkflowRepository;
    private final SleeperPoiIeMappingRepository sleeperPoiIeMappingRepository;
    private final RailWorkflowTransactionRepository railWorkflowTransactionRepository;
    private final RailPoiIeMappingRepository railPoiIeMappingRepository;

    // ---------------------------------------------------------------- Call Desk info

    @Override
    public CallValueInfoDto getCallValueInfo(String product, String callNo) {
        boolean covered = isRuleApplicable(product, callNo);
        BigDecimal value = covered ? getCallValue(product, callNo) : null;
        List<CallValueInfoDto.MappedIe> ies = users(mappedIeUserIds(product, callNo)).stream()
                .map(u -> new CallValueInfoDto.MappedIe(u.getUserId(), displayName(u), u.getEmployeeCode(),
                        u.getEmploymentType(), isRegular(u)))
                .toList();
        boolean high = covered && (value == null || value.compareTo(REGULAR_IE_LIMIT) >= 0);
        return new CallValueInfoDto(value, REGULAR_IE_LIMIT, high, ies);
    }

    /** Rail Pad call being raised on this thread (not yet in rail_inspection_call); see withPendingRailPadCall. */
    private static final ThreadLocal<RailInspectionCall> PENDING_RAIL_CALL = new ThreadLocal<>();

    @Override
    public void withPendingRailPadCall(RailInspectionCall call, Runnable action) {
        PENDING_RAIL_CALL.set(call);
        try {
            action.run();
        } finally {
            PENDING_RAIL_CALL.remove();
        }
    }

    /** The Rail Pad call by number: the one being raised on this thread, else from rail_inspection_call. */
    private Optional<RailInspectionCall> railCall(String callNo) {
        RailInspectionCall pending = PENDING_RAIL_CALL.get();
        if (pending != null && callNo.equals(pending.getCallNo())) return Optional.of(pending);
        return railInspectionCallRepository.findByCallNo(callNo);
    }

    /**
     * The ₹50 lakh rule covers only ERC Raw Material (ER) and Final (EF) and Rail Pad Final (RPF).
     * Process calls (ERC EP, Rail Pad RPP) and all Sleeper calls are never parked or warned.
     */
    private boolean isRuleApplicable(String product, String callNo) {
        if (product == null || callNo == null || callNo.isBlank()) return false;
        String no = callNo.trim();
        try {
            return switch (product) {
                case PRODUCT_ERC -> inspectionCallRepository.findByIcNumber(no)
                        .map(ic -> !"Process".equalsIgnoreCase(trim(ic.getTypeOfCall())))
                        .orElse(false);
                case PRODUCT_RAIL_PAD -> railCall(no)
                        .map(c -> "FINAL".equalsIgnoreCase(trim(c.getCallType())))
                        .orElse(false);
                default -> false;
            };
        } catch (Exception e) {
            log.warn("Call value rule check failed for {} {}: {}", product, callNo, e.getMessage());
            return false;
        }
    }

    /** IEs the call is mapped to: ERC Process → all Process IEs of the POI; ERC RM/Final → POI IEs; Sleeper / Rail Pad → plant Main IE. */
    private List<Integer> mappedIeUserIds(String product, String callNo) {
        if (callNo == null || callNo.isBlank()) return List.of();
        String no = callNo.trim();
        try {
            if (PRODUCT_SLEEPER.equals(product)) {
                List<SleeperWorkflowTransaction> rows = sleeperWorkflowRepository.findByRequestIdOrderByWorkflowTransitionIdDesc(no);
                String plantId = rows == null || rows.isEmpty() ? null : rows.get(0).getPlantId();
                if (plantId == null) return List.of();
                var maps = sleeperPoiIeMappingRepository.findByPlantIdAndIeType(plantId, "Main IE");
                if (maps == null || maps.isEmpty()) maps = sleeperPoiIeMappingRepository.findByPlantIdAndIeType(plantId, "MAIN_IE");
                return maps == null ? List.of() : maps.stream().map(m -> m.getIeUserId()).filter(Objects::nonNull).toList();
            }
            if (PRODUCT_RAIL_PAD.equals(product)) {
                List<RailWorkflowTransaction> rows = railWorkflowTransactionRepository.findByRequestIdOrderByWorkflowTransitionIdDesc(no);
                if (rows == null || rows.isEmpty()) return List.of();
                RailWorkflowTransaction row = rows.get(0);
                String plantId = row.getPlantId() != null ? row.getPlantId().trim() : "";
                var maps = railPoiIeMappingRepository.findMappingsByPlantOrPoiAndIeType(plantId, row.getPoiCode(), "MAIN_IE");
                return maps == null ? List.of() : maps.stream().map(m -> m.getIeUserId()).filter(Objects::nonNull).toList();
            }
            InspectionCall ic = inspectionCallRepository.findByIcNumber(no).orElse(null);
            if (ic == null || ic.getPlaceOfInspection() == null) return List.of();
            String poi = ic.getPlaceOfInspection().trim();
            if ("Process".equalsIgnoreCase(ic.getTypeOfCall())) {
                List<Long> ids = poiProcessIeMappingRepository.findUserIdsByPoiCode(poi);
                return ids == null ? List.of() : ids.stream().filter(Objects::nonNull).map(Long::intValue).toList();
            }
            List<Integer> ids = new ArrayList<>();
            var maps = iePincodePoiMappingRepository.findByPoiCode(poi);
            if (maps != null) {
                for (var m : maps) {
                    if (m.getEmployeeCode() == null || m.getEmployeeCode().isBlank()) continue;
                    userMasterRepository.findFirstByEmployeeCode(m.getEmployeeCode().trim())
                            .ifPresent(u -> ids.add(u.getUserId()));
                }
            }
            return ids;
        } catch (Exception e) {
            log.warn("Mapped IEs not available for {} {}: {}", product, callNo, e.getMessage());
            return List.of();
        }
    }

    // ---------------------------------------------------------------- call value

    @Override
    public BigDecimal getCallValue(String product, String callNo) {
        if (callNo == null || callNo.isBlank()) return null;
        try {
            return switch (product) {
                case PRODUCT_ERC -> ercValue(callNo.trim());
                case PRODUCT_SLEEPER -> sleeperValue(callNo.trim());
                case PRODUCT_RAIL_PAD -> railPadValue(callNo.trim());
                default -> null;
            };
        } catch (Exception e) {
            log.warn("Call value not available for {} {}: {}", product, callNo, e.getMessage());
            return null;
        }
    }

    /** Offered qty in the PO item's unit: Nos, or MT when the PO item is in MT (rate per MT). */
    private BigDecimal ercValue(String callNo) {
        InspectionCall ic = inspectionCallRepository.findByIcNumber(callNo).orElse(null);
        if (ic == null) return null;
        PoItem item = findPoItem(ic.getPoNo(), ic.getPoSerialNo());
        BigDecimal qty = isMt(item) ? ercOfferedMt(ic) : ercOfferedQty(ic);
        return value(qty, item);
    }

    /** RM: offered MT of the heats; Process / Final: offered Nos x kg per ERC / 1000. */
    private BigDecimal ercOfferedMt(InspectionCall ic) {
        if (!"Process".equalsIgnoreCase(trim(ic.getTypeOfCall())) && !"Final".equalsIgnoreCase(trim(ic.getTypeOfCall()))) {
            BigDecimal mt = rmInspectionDetailsRepository.findByIcId(ic.getId())
                    .map(rm -> rm.getTotalOfferedQtyMt()).orElse(null);
            if (positive(mt) != null) return mt;
        }
        BigDecimal nos = ercOfferedQty(ic);
        return nos == null ? null
                : nos.multiply(ercKgPerPiece(ic.getErcType())).divide(BigDecimal.valueOf(1000), 3, RoundingMode.HALF_UP);
    }

    /** kg per ERC (same factors as the RM call form): MK-III 0.91, J-type 0.915, else MK-V 1.14. */
    private static BigDecimal ercKgPerPiece(String ercType) {
        String t = ercType == null ? "" : ercType.toUpperCase();
        if (t.contains("III")) return new BigDecimal("0.91");
        if (t.contains("J")) return new BigDecimal("0.915");
        return new BigDecimal("1.14");
    }

    private static boolean isMt(PoItem item) {
        String u = item == null || item.getUom() == null ? "" : item.getUom().trim().toUpperCase();
        return u.equals("MT") || u.startsWith("MT.") || u.equals("MTS") || u.equals("MTS.") || u.contains("METRIC") || u.contains("TONNE");
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    /** RM: ERC equivalent (Nos; MT alone cannot be valued). Process: sum of offered. Final: total offered. */
    private BigDecimal ercOfferedQty(InspectionCall ic) {
        String type = ic.getTypeOfCall() == null ? "" : ic.getTypeOfCall().trim();
        if ("Process".equalsIgnoreCase(type)) {
            int sum = processInspectionDetailsRepository.sumOfferedQtyByIcId(ic.getId());
            return sum > 0 ? BigDecimal.valueOf(sum) : null;
        }
        if ("Final".equalsIgnoreCase(type)) {
            return finalInspectionDetailsRepository.findByIcId(ic.getId())
                    .map(f -> f.getTotalOfferedQty())
                    .filter(q -> q != null && q > 0)
                    .map(BigDecimal::valueOf).orElse(null);
        }
        return rmInspectionDetailsRepository.findByIcId(ic.getId())
                .map(rm -> rm.getOfferedQtyErc())
                .filter(q -> q != null && q > 0)
                .map(BigDecimal::valueOf).orElse(null);
    }

    private BigDecimal sleeperValue(String callNo) {
        SleeperInspectionCall call = sleeperInspectionCallRepository.findByCallNo(callNo).orElse(null);
        if (call == null) return null;
        return value(positive(call.getTotalOffered()), findPoItem(call.getPoNo(), call.getSrNo()));
    }

    /** Rail Pad: pieces, or number of sets when the PO item is in Sets (rate is per set). */
    private BigDecimal railPadValue(String callNo) {
        RailInspectionCall call = railCall(callNo).orElse(null);
        if (call == null) return null;
        PoItem item = findPoItem(call.getPoNo(), call.getPoSr());
        boolean sets = item != null && item.getUom() != null && item.getUom().trim().toUpperCase().startsWith("SET");
        Integer qty = sets ? call.getNoOfSets() : call.getTotalQty();
        return value(qty != null && qty > 0 ? BigDecimal.valueOf(qty) : null, item);
    }

    /** qty × rate × (1 + GST % / 100); null when qty, rate or GST % is missing. */
    private static BigDecimal value(BigDecimal qty, PoItem item) {
        if (qty == null || item == null) return null;
        BigDecimal rate = positive(item.getRate());
        BigDecimal gst = item.getSalesTaxPercent();
        if (rate == null || gst == null || gst.signum() < 0) return null;
        return qty.multiply(rate)
                .multiply(BigDecimal.ONE.add(gst.divide(HUNDRED, 6, RoundingMode.HALF_UP)))
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * PO item of a call: "PO/SR" or "RLY/PO/SR" in poNo, or the separate serial. Serial also matches
     * numerically ("01" = "1"). Falls back to the only item of a single-item PO; otherwise not found.
     */
    private PoItem findPoItem(String rawPoNo, String rawSr) {
        if (rawPoNo == null || rawPoNo.isBlank()) return null;
        String poNo = rawPoNo.trim();
        String sr = rawSr != null && !rawSr.isBlank() ? rawSr.trim() : null;
        if (poNo.contains("/")) {
            // "PO/SR", "RLY/PO/SR" or "RLY/PO": drop railway prefixes (letters only, e.g. WR, NR)
            List<String> parts = java.util.Arrays.stream(poNo.split("/")).map(String::trim)
                    .filter(s -> !s.isEmpty() && !s.matches("[A-Za-z]+")).toList();
            if (parts.isEmpty()) return null;
            poNo = parts.get(0);
            if (sr == null && parts.size() >= 2) sr = parts.get(1);
        }
        if (sr != null && sr.contains("/")) {
            String[] parts = sr.split("/");
            sr = parts[parts.length - 1].trim();
        }
        if (sr != null) {
            Optional<PoItem> direct = poItemRepository.findFirstByPoHeader_PoNoAndItemSrNo(poNo, sr);
            if (direct.isPresent()) return direct.get();
        }
        PoHeader header = poHeaderRepository.findFirstByPoNo(poNo).orElse(null);
        if (header == null || header.getItems() == null || header.getItems().isEmpty()) return null;
        if (sr != null) {
            for (PoItem item : header.getItems()) {
                if (sameSerial(item.getItemSrNo(), sr)) return item;
            }
        }
        return header.getItems().size() == 1 ? header.getItems().get(0) : null;
    }

    private static boolean sameSerial(String a, String b) {
        if (a == null || b == null) return false;
        if (a.trim().equalsIgnoreCase(b.trim())) return true;
        try {
            return Integer.parseInt(a.trim()) == Integer.parseInt(b.trim());
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static BigDecimal positive(BigDecimal v) {
        return v != null && v.signum() > 0 ? v : null;
    }

    // ---------------------------------------------------------------- Regular-IE rule

    @Override
    public AssignmentDecision checkAutoAssignment(String product, String callNo, Collection<Integer> mappedIeUserIds) {
        if (!isRuleApplicable(product, callNo)) {
            return new AssignmentDecision(null, null);
        }
        BigDecimal value = getCallValue(product, callNo);
        if (value == null) {
            return new AssignmentDecision(null,
                    "Parked: call value not available (PO rate / GST % or offered qty missing) – assign manually");
        }
        if (value.compareTo(REGULAR_IE_LIMIT) < 0) {
            return new AssignmentDecision(value, null);
        }
        List<UserMaster> ies = users(mappedIeUserIds);
        List<UserMaster> nonRegular = ies.stream().filter(u -> !isRegular(u)).toList();
        if (nonRegular.isEmpty()) {
            return new AssignmentDecision(value, null);
        }
        String names = String.join(", ", nonRegular.stream().map(CallValueServiceImpl::describe).toList());
        String who = ies.size() > 1
                ? nonRegular.size() + " of " + ies.size() + " mapped IEs are not Regular: " + names
                : "mapped IE " + names + " is not Regular";
        return new AssignmentDecision(value,
                "Parked: call value " + rupees(value) + " (incl. GST) ≥ ₹50 lakh; " + who + " – assign manually");
    }

    @Override
    public String manualAssignmentWarning(String product, String callNo, Integer ieUserId) {
        UserMaster ie = ieUserId == null ? null : userMasterRepository.findById(ieUserId).orElse(null);
        if (ie == null || isRegular(ie) || !isRuleApplicable(product, callNo)) return null;
        BigDecimal value = getCallValue(product, callNo);
        if (value != null && value.compareTo(REGULAR_IE_LIMIT) < 0) return null;
        String amount = value == null ? "of unknown value" : rupees(value) + " (incl. GST)";
        return "This call is " + amount + "; " + describe(ie) + " is not Regular. Assign anyway?";
    }

    @Override
    public String overrideNote(String product, String callNo, Integer ieUserId, Integer actionByUserId) {
        UserMaster ie = ieUserId == null ? null : userMasterRepository.findById(ieUserId).orElse(null);
        UserMaster by = actionByUserId == null ? null : userMasterRepository.findById(actionByUserId).orElse(null);
        BigDecimal value = getCallValue(product, callNo);
        return "Override: assigned to non-regular IE " + (ie != null ? describe(ie) : String.valueOf(ieUserId))
                + " by " + (by != null ? displayName(by) : String.valueOf(actionByUserId))
                + " – call " + (value != null ? rupees(value) : "value not available") + " ≥ ₹50 lakh";
    }

    @Override
    public String guardManualAssignment(String product, String callNo, Collection<Integer> ieUserIds,
                                        Boolean overrideConfirmed, Integer actionByUserId) {
        if (ieUserIds == null) return null;
        List<String> warnings = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        for (Integer ieUserId : new LinkedHashSet<>(ieUserIds)) {
            String warning = manualAssignmentWarning(product, callNo, ieUserId);
            if (warning != null) {
                warnings.add(warning);
                notes.add(overrideNote(product, callNo, ieUserId, actionByUserId));
            }
        }
        if (warnings.isEmpty()) return null;
        if (!Boolean.TRUE.equals(overrideConfirmed)) {
            throw new BusinessException(new ErrorDetails(400, 400, CallValueConstants.CONFIRM_ERROR_TYPE,
                    String.join("\n", warnings)));
        }
        return String.join("; ", notes);
    }

    private List<UserMaster> users(Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        List<Integer> unique = new ArrayList<>(new LinkedHashSet<>(ids.stream().filter(Objects::nonNull).toList()));
        return userMasterRepository.findAllById(unique);
    }

    private static boolean isRegular(UserMaster u) {
        return u.getEmploymentType() != null && REGULAR.equalsIgnoreCase(u.getEmploymentType().trim());
    }

    /** "Name (EMP123, CONTRACTUAL)"; blank type shown as "type not set". */
    private static String describe(UserMaster u) {
        String type = u.getEmploymentType() == null || u.getEmploymentType().isBlank()
                ? "type not set" : u.getEmploymentType().trim().toUpperCase();
        String code = u.getEmployeeCode() != null && !u.getEmployeeCode().isBlank() ? u.getEmployeeCode().trim() + ", " : "";
        return displayName(u) + " (" + code + type + ")";
    }

    private static String displayName(UserMaster u) {
        if (u.getFullName() != null && !u.getFullName().isBlank()) return u.getFullName().trim();
        return u.getUsername() != null ? u.getUsername().trim() : String.valueOf(u.getUserId());
    }

    private static String rupees(BigDecimal v) {
        NumberFormat f = NumberFormat.getNumberInstance(new Locale("en", "IN"));
        f.setMaximumFractionDigits(0);
        return "₹" + f.format(v.setScale(0, RoundingMode.HALF_UP));
    }
}
