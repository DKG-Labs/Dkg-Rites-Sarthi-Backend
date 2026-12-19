package com.sarthi.SRailPad.service.Impl.inspectionCall;

import com.sarthi.constant.AppConstant;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import com.sarthi.SRailPad.entity.RailWorkflowTransaction;
import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionLot;
import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionBatch;
import com.sarthi.SRailPad.repository.RailWorkflowTransactionRepository;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCallRepository;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCompleteDetailsRepository;
import com.sarthi.SRailPad.repository.inspectionCall.RailProcessCallDetailsRepository;
import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCompleteDetails;
import com.sarthi.SRailPad.service.inspectionCall.RailInspectionCallService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RailInspectionCallServiceImpl implements RailInspectionCallService {

    private final RailInspectionCallRepository repository;
    private final com.sarthi.processcall.service.RailProcessCallLimitValidator railProcessCallLimitValidator;
    private final RailProcessCallDetailsRepository processCallDetailsRepository;
    private final com.sarthi.repository.PoHeaderRepository poHeaderRepository;
    private final com.sarthi.repository.VendorMasterRepository vendorMasterRepository;
    private final RailWorkflowTransactionRepository railWorkflowTransactionRepository;
    private final com.sarthi.repository.PoItemRepository poItemRepository;
    private final com.sarthi.repository.PoMaHeaderRepository poMaHeaderRepository;
    private final com.sarthi.SRailPad.repository.ieVerification.RailFinalInspectionLotResultsRepository railFinalInspectionLotResultsRepository;
    private final RailInspectionCompleteDetailsRepository railInspectionCompleteDetailsRepository;
    private final com.sarthi.SRailPad.service.Impl.RailIcNumberSyncService railIcNumberSyncService;
    private final com.sarthi.SRailPad.repository.RailPoiIeMappingRepository railPoiIeMappingRepository;
    private final com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCallAuditRepository railInspectionCallAuditRepository;
    private final com.sarthi.SRailPad.service.RailWorkflowService railWorkflowService;
    private final com.sarthi.callvalue.service.CallValueService callValueService;
    private final com.sarthi.installment.service.InstallmentNumberService installmentNumberService;
    private final com.sarthi.repository.SarthiIbsPoiMappingRepository ibsPoiMappingRepository;
    private final com.sarthi.SRailPad.repository.inspectionCall.RailWithdrawnProcessCallRepository railWithdrawnProcessCallRepository;
    private final com.sarthi.SRailPad.repository.inspectionCall.RailWithdrawnFinalCallRepository railWithdrawnFinalCallRepository;
    private final com.sarthi.SRailPad.repository.inspectionCall.RailInspectionBatchRepository railInspectionBatchRepository;
    private final com.sarthi.SRailPad.repository.RailCallCancellationDetailRepository railCallCancellationDetailRepository;
    private final com.sarthi.SRailPad.repository.RailPadPincodePoIMappingRepository railPadPincodePoIMappingRepository;

    /** Material diversion: reserves / releases diverted balance for DIVERTED calls. Lazy to avoid a dependency cycle. */
    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private com.sarthi.SRailPad.diversion.service.RailDiversionService railDiversionService;

    @org.springframework.beans.factory.annotation.Autowired
    private com.sarthi.SRailPad.diversion.repository.RailDiversionRequestRepository railDiversionRequestRepository;
    private final com.sarthi.SRailPad.repository.RailVendorPlantsRepository railVendorPlantsRepository;
    private final com.sarthi.SRailPad.repository.plantDeclaration.RailApprovedQAPRepository railApprovedQAPRepository;
    private final com.sarthi.repository.UserMasterRepository userMasterRepository;

    @org.springframework.beans.factory.annotation.Autowired
    private com.sarthi.SRailPad.repository.inspectionCall.RailInspectionScheduleRepository railInspectionScheduleRepository;

    @org.springframework.beans.factory.annotation.Autowired
    private jakarta.persistence.EntityManager entityManager;

    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    private static final String[] units = { "", "ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN", "EIGHT", "NINE",
            "TEN", "ELEVEN", "TWELVE", "THIRTEEN", "FOURTEEN", "FIFTEEN", "SIXTEEN", "SEVENTEEN", "EIGHTEEN",
            "NINETEEN" };
    private static final String[] tens = { "", "", "TWENTY", "THIRTY", "FORTY", "FIFTY", "SIXTY", "SEVENTY", "EIGHTY",
            "NINETY" };

    private String convertToWords(long n) {
        if (n < 0)
            return "MINUS " + convertToWords(-n);
        if (n == 0)
            return "ZERO";
        if (n < 20)
            return units[(int) n];
        if (n < 100)
            return tens[(int) (n / 10)] + ((n % 10 != 0) ? " " : "") + units[(int) (n % 10)];
        // Remainder words only when the remainder is not 0 (300 -> "THREE HUNDRED", not "THREE HUNDREDZERO")
        if (n < 1000)
            return units[(int) (n / 100)] + " HUNDRED" + ((n % 100 != 0) ? " " + convertToWords(n % 100) : "");
        if (n < 100000)
            return convertToWords(n / 1000) + " THOUSAND" + ((n % 1000 != 0) ? " " + convertToWords(n % 1000) : "");
        if (n < 10000000)
            return convertToWords(n / 100000) + " LAKH" + ((n % 100000 != 0) ? " " + convertToWords(n % 100000) : "");
        return convertToWords(n / 10000000) + " CRORE" + ((n % 10000000 != 0) ? " " + convertToWords(n % 10000000) : "");
    }

    @Override
    @Transactional
    public RailInspectionCall create(RailInspectionCall call) {
        // Process call: max 5 pending (not yet under inspection) per plant + PO Sr.
        railProcessCallLimitValidator.validate(call);

        // Determine prefix based on call type
        String prefix = "PROCESS".equalsIgnoreCase(call.getCallType()) ? "RPP-" : "RPF-";

        // Generate Call No: PREFIX-yyMMddNN
        String datePart = LocalDate.now().format(DateTimeFormatter.ofPattern("yyMMdd"));
        String pattern = prefix + datePart + "%";
        Optional<String> lastCallNo = repository.findLastCallNoByPattern(pattern);

        int seq = 1;
        if (lastCallNo.isPresent()) {
            try {
                String lastSeqStr = lastCallNo.get().substring(lastCallNo.get().length() - 2);
                seq = Integer.parseInt(lastSeqStr) + 1;
            } catch (Exception e) {
                System.err.println("Error parsing sequence from last call no: " + lastCallNo.get());
            }
        }

        String generatedCallNo = String.format("%s%s%02d", prefix, datePart, seq);
        while (repository.existsByCallNo(generatedCallNo) || railWorkflowTransactionRepository.existsByRequestId(generatedCallNo)
                || railDiversionRequestRepository.existsByRequestNo(generatedCallNo)) {
            seq++;
            generatedCallNo = String.format("%s%s%02d", prefix, datePart, seq);
        }
        call.setCallNo(generatedCallNo);

        if (call.getCreatedBy() == null) {
            call.setCreatedBy(1L);
        }
        if (call.getVendorCode() != null) {
            call.setVendorCode(call.getVendorCode().replaceAll("^:", ""));
        }
        if (call.getPlantId() != null) {
            call.setPlantId(call.getPlantId().replaceAll("^:", ""));
        }

        // Clean up poNo and poSr
        if (call.getPoNo() != null && call.getPoNo().contains("/")) {
            String[] parts = call.getPoNo().split("/");
            if (parts.length >= 2) {
                call.setPoNo(parts[0].trim());
                if (call.getPoSr() == null || call.getPoSr().isBlank()) {
                    call.setPoSr(parts[1].trim());
                }
            }
        }

        // Pending cancellation / rejection charges block only Final (RPF) calls; Process (RPP) calls stay allowed
        if (call.getPlantId() != null && !"PROCESS".equalsIgnoreCase(call.getCallType())
                && railWorkflowService.isPlantBlockedForCallRaising(call.getPlantId(), call.getVendorCode())) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.INTER_SERVER_ERROR,
                    AppConstant.ERROR_TYPE_CODE_INTERNAL,
                    AppConstant.ERROR_TYPE_ERROR,
                    "Call raising is blocked for plant (" + call.getPlantId()
                    + ") due to pending cancellation charges. Please clear outstanding payment in Payment Details module."));
        }

        // Block if IBS Vendor Code is not configured — resolve POI code via railpad_pincode_poi_mapping first
        if (call.getPlantId() != null && !call.getPlantId().isBlank()) {
            String rawPlantId = call.getPlantId();
            String plantPrefix = (rawPlantId.contains("/"))
                    ? rawPlantId.split("/")[0].replace(":", "").trim()
                    : rawPlantId.replace(":", "").trim();
            String cleanVendorCode = (call.getVendorCode() != null)
                    ? call.getVendorCode().replace(":", "").trim() : "";

            com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping poiMappingEntry = null;
            if (!plantPrefix.isEmpty()) {
                poiMappingEntry = railPadPincodePoIMappingRepository.findByVendorCode(plantPrefix)
                        .orElseGet(() -> railPadPincodePoIMappingRepository.findByVendorCode(":" + plantPrefix)
                        .orElseGet(() -> {
                            java.util.List<com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping> list =
                                    railPadPincodePoIMappingRepository.findByPoiCode(plantPrefix);
                            return (list != null && !list.isEmpty()) ? list.get(0) : null;
                        }));
            }
            if (poiMappingEntry == null && !cleanVendorCode.isEmpty()) {
                poiMappingEntry = railPadPincodePoIMappingRepository.findByVendorCode(cleanVendorCode)
                        .orElseGet(() -> railPadPincodePoIMappingRepository.findByVendorCode(":" + cleanVendorCode)
                        .orElse(null));
            }

            String poiCode = (poiMappingEntry != null && poiMappingEntry.getPoiCode() != null)
                    ? poiMappingEntry.getPoiCode().trim() : plantPrefix;

            java.util.Optional<com.sarthi.entity.IBS.SarthiIbsPoiMapping> ibsMapping =
                    ibsPoiMappingRepository.findBestMatch(poiCode, "railpad");
            if (ibsMapping.isEmpty() || ibsMapping.get().getIbsVendorCode() == null
                    || ibsMapping.get().getIbsVendorCode().isBlank()) {
                throw new BusinessException(new ErrorDetails(
                        AppConstant.INTER_SERVER_ERROR,
                        AppConstant.ERROR_TYPE_CODE_INTERNAL,
                        AppConstant.ERROR_TYPE_ERROR,
                        "Call raising is blocked: IBS Vendor Code is not configured for POI ("
                        + poiCode + "). Please contact RITES admin to update the IBS mapping."));
            }
        }

        // Validate and initiate workflow BEFORE persisting to database.
        // The call is not saved yet, so the call value rule (auto-forward) reads its qty / PO from this object.
        final String callNoForWorkflow = generatedCallNo;
        callValueService.withPendingRailPadCall(call, () -> railWorkflowService.initiateWorkflow(
                callNoForWorkflow,
                0L, // moduleId
                2L, // workflowId
                call.getCreatedBy(),
                call.getVendorCode(),
                call.getPlantId(),
                null // shift
        ));

        if (call.getRemarks() != null && !call.getRemarks().isBlank()) {
            try {
                RailWorkflowTransaction initWf = railWorkflowTransactionRepository
                        .findFirstByRequestIdOrderByWorkflowTransitionIdDesc(generatedCallNo);
                if (initWf != null) {
                    initWf.setRemarks(call.getRemarks().trim());
                    railWorkflowTransactionRepository.save(initWf);
                }
            } catch (Exception ignored) {
            }
        }

        // Ensure bidirectional links are set for JPA cascade
        if (call.getLots() != null) {
            if (call.getNoOfLots() == null || call.getNoOfLots() == 0) {
                call.setNoOfLots(call.getLots().size());
            }
            defaultBlankLotNumbers(call.getLots());
            for (RailInspectionLot lot : call.getLots()) {
                lot.setInspectionCall(call);
                if (lot.getBatches() != null) {
                    for (RailInspectionBatch batch : lot.getBatches()) {
                        batch.setLot(lot);
                        if (batch.getDrawingNo() == null || batch.getDrawingNo().isBlank()) {
                            batch.setDrawingNo(call.getDrawingNo());
                        }
                        if (batch.getQtyToUse() != null && batch.getQuantity() == null) {
                            batch.setQuantity(batch.getQtyToUse());
                        } else if (batch.getQuantity() != null && batch.getQtyToUse() == null) {
                            batch.setQtyToUse(batch.getQuantity());
                        }
                        if (batch.getAvailableQty() != null && batch.getQtyToUse() != null
                                && batch.getBalanceQty() == null) {
                            batch.setBalanceQty(Math.max(0, batch.getAvailableQty() - batch.getQtyToUse()));
                        }
                    }
                }
            }
        }

        validateLotBatchTotals(call.getCallType(), call.getRailPadType(), call.getLots());

        // Material diversion: a DIVERTED call is raised on a diverted IC and must stay within its balance
        boolean divertedCall = "DIVERTED".equalsIgnoreCase(call.getCallNature());
        if (divertedCall) {
            if (call.getSourceIcNo() == null || call.getSourceIcNo().isBlank()) {
                throw new BusinessException(new ErrorDetails(AppConstant.INVALID_INPUT, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_VALIDATION, "Select the diverted IC for a Diverted call"));
            }
            call.setCallCategory("DIVERTED");
            call.setIsDivertedMaterial(true);
        } else {
            call.setCallNature("FRESH");
            call.setCallCategory("FRESH");
            call.setIsDivertedMaterial(false);
            call.setSourceIcNo(null);
        }

        RailInspectionCall savedCall = repository.save(call);

        if (divertedCall) {
            Integer offered = (call.getNoOfSets() != null && call.getNoOfSets() > 0
                    && call.getRailPadType() != null && call.getRailPadType().toUpperCase().contains("NCRGRSP"))
                    ? call.getNoOfSets() : call.getTotalQty();
            railDiversionService.reserveForCall(savedCall.getCallNo(), call.getSourceIcNo(),
                    java.math.BigDecimal.valueOf(offered == null ? 0 : offered));
        }

        // If it's a PROCESS call, save the child details
        if ("PROCESS".equalsIgnoreCase(savedCall.getCallType())) {
            com.sarthi.SRailPad.entity.inspectionCall.RailProcessCallDetails details = new com.sarthi.SRailPad.entity.inspectionCall.RailProcessCallDetails();
            details.setInspectionCall(savedCall);
            details.setDrawingNo(call.getDrawingNo());
            details.setUom(call.getUom());
            details.setQtyOnOrder(call.getQtyOnOrder());
            details.setQtyAcceptedTillNow(call.getQtyAcceptedTillNow());
            details.setQtyDesiredForFinal(call.getQtyDesiredForFinal());
            details.setQtyDue(call.getQtyDue());
            details.setProductionInitiationDate(call.getProductionInitiationDate());
            details.setCreatedBy(call.getCreatedBy());
            details.setUpdatedBy(call.getUpdatedBy());

            processCallDetailsRepository.save(details);
        }

        return savedCall;
    }

    @Override
    public List<RailInspectionCall> getAllByVendorCode(String vendorCode) {
        List<RailInspectionCall> calls = repository.findAllByVendorCode(vendorCode);
        calls.forEach(this::enrichCallData);
        return calls;
    }

    @Override
    public List<RailInspectionCall> getAllByPlantId(String plantId) {
        // Calls store the plant id without the leading ':' ("1007406/Mohali") while the vendor app sends
        // ":1007406/Mohali" — match both spellings.
        String raw = plantId == null ? "" : plantId.trim();
        String bare = raw.startsWith(":") ? raw.substring(1) : raw;
        List<RailInspectionCall> calls = new java.util.ArrayList<>(repository.findAllByPlantId(raw));
        for (String variant : java.util.List.of(bare, ":" + bare)) {
            if (!variant.equals(raw)) {
                for (RailInspectionCall c : repository.findAllByPlantId(variant)) {
                    if (calls.stream().noneMatch(x -> java.util.Objects.equals(x.getId(), c.getId()))) calls.add(c);
                }
            }
        }
        calls.forEach(this::enrichCallData);
        return calls;
    }

    @Override
    public Page<RailInspectionCall> getPaginatedCallsByVendor(String vendorCode, Pageable pageable) {
        Page<RailInspectionCall> callsPage = repository.findByVendorCodeOrderByCreatedAtDesc(vendorCode, pageable);
        callsPage.forEach(this::enrichCallData);
        return callsPage;
    }

    @Override
    public Page<RailInspectionCall> getPaginatedCallsByPlant(String plantId, String statusType, Pageable pageable) {
        List<String> completedStatuses = Arrays.asList(
                "WITHDRAWN", "Withdrawn", "WITHDRAW", "Withdraw",
                "REJECTED", "Rejected", "REJECT", "Reject",
                "CANCEL", "Cancel", "CANCELLED", "Cancelled",
                "SEND_CALL_TO_IBS", "Send_call_to_ibs", "SEND CALL TO IBS", "Send call to ibs",
                "SEND_TO_IBS", "Send_to_ibs", "SEND TO IBS", "Send to ibs",
                "CLOSED", "Closed");
        Page<RailInspectionCall> page;
        if ("pending".equalsIgnoreCase(statusType)) {
            page = repository.findPendingCallsForPlantNative(plantId, completedStatuses, pageable);
        } else {
            page = repository.findByPlantIdOrderByCreatedAtDesc(plantId, pageable);
        }

        page.forEach(this::enrichCallData);
        return page;
    }

    @Override
    public Page<RailInspectionCall> getCompletedPaginatedCallsByPlant(String plantId, Pageable pageable) {
        syncMissingWithdrawnCalls();
        List<String> completedStatuses = Arrays.asList(
                "WITHDRAWN", "Withdrawn", "WITHDRAW", "Withdraw",
                "REJECTED", "Rejected", "REJECT", "Reject",
                "CANCEL", "Cancel", "CANCELLED", "Cancelled",
                "SEND_CALL_TO_IBS", "Send_call_to_ibs", "SEND CALL TO IBS", "Send call to ibs",
                "SEND_TO_IBS", "Send_to_ibs", "SEND TO IBS", "Send to ibs",
                "CLOSED", "Closed");
        Page<RailInspectionCall> page = repository.findCompletedCallsForPlantNative(plantId, completedStatuses, pageable);
        page.forEach(this::enrichCallData);
        return page;
    }

    /**
     * Final calls (non-NCRGRSP, where lot size and batch qty are both in Nos.): each lot's batches must add up to the
     * lot size, so a lot is never saved with part of its batches missing (RPF-26121402 / RPF-26121602, 16-Dec-2026).
     */
    private void validateLotBatchTotals(String callType, String railPadType, List<RailInspectionLot> lots) {
        if ("PROCESS".equalsIgnoreCase(callType) || lots == null) return;
        if (railPadType != null && railPadType.toUpperCase().contains("NCRGRSP")) return;
        for (RailInspectionLot lot : lots) {
            if (lot.getLotSize() == null || lot.getBatches() == null || lot.getBatches().isEmpty()) continue;
            int batchSum = lot.getBatches().stream()
                    .mapToInt(b -> b.getQtyToUse() != null ? b.getQtyToUse() : (b.getQuantity() != null ? b.getQuantity() : 0))
                    .sum();
            if (batchSum != lot.getLotSize()) {
                throw new BusinessException(new ErrorDetails(AppConstant.INVALID_INPUT, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                        AppConstant.ERROR_TYPE_VALIDATION, "Lot " + lot.getLotNo() + ": batch quantities add up to " + batchSum
                        + " but lot size is " + lot.getLotSize() + ". Please re-select the batches for this lot."));
            }
        }
    }

    private void syncMissingWithdrawnCalls() {
        try {
            List<com.sarthi.SRailPad.entity.inspectionCall.RailWithdrawnProcessCall> processArchives = railWithdrawnProcessCallRepository
                    .findAll();
            for (com.sarthi.SRailPad.entity.inspectionCall.RailWithdrawnProcessCall p : processArchives) {
                if (repository.findByCallNo(p.getCallNo()).isEmpty()) {
                    RailInspectionCall call = new RailInspectionCall();
                    call.setCallNo(p.getCallNo());
                    call.setPoNo(p.getPoNo());
                    call.setPoSr(p.getPoSr());
                    call.setVendorCode(p.getVendorCode());
                    call.setPlantId(p.getPlantId());
                    call.setRailPadType(p.getRailPadType());
                    call.setDrawingNo(p.getDrawingNo());
                    call.setTotalQty(p.getQtyDesiredForFinal() != null ? p.getQtyDesiredForFinal() : p.getQtyOnOrder());
                    call.setCallType("PROCESS");
                    call.setStatus("WITHDRAW");
                    if (p.getWithdrawnAt() != null) {
                        call.setCreatedAt(p.getWithdrawnAt());
                        call.setUpdatedAt(p.getWithdrawnAt());
                    }
                    repository.save(call);
                }
            }

            List<com.sarthi.SRailPad.entity.inspectionCall.RailWithdrawnFinalCall> finalArchives = railWithdrawnFinalCallRepository
                    .findAll();
            for (com.sarthi.SRailPad.entity.inspectionCall.RailWithdrawnFinalCall f : finalArchives) {
                if (repository.findByCallNo(f.getCallNo()).isEmpty()) {
                    RailInspectionCall call = new RailInspectionCall();
                    call.setCallNo(f.getCallNo());
                    call.setPoNo(f.getPoNo());
                    call.setPoSr(f.getPoSr());
                    call.setVendorCode(f.getVendorCode());
                    call.setPlantId(f.getPlantId());
                    call.setRailPadType(f.getRailPadType());
                    call.setDrawingNo(f.getDrawingNo());
                    call.setTotalQty(f.getTotalQty());
                    call.setNoOfLots(f.getNoOfLots());
                    call.setInspectionDate(f.getInspectionDate());
                    call.setProcessIcNo(f.getProcessIcNo());
                    call.setCallType("FINAL");
                    call.setStatus("WITHDRAW");
                    if (f.getWithdrawnAt() != null) {
                        call.setCreatedAt(f.getWithdrawnAt());
                        call.setUpdatedAt(f.getWithdrawnAt());
                    }
                    repository.save(call);
                }
            }
        } catch (Exception e) {
            System.err.println("Error syncing missing withdrawn calls: " + e.getMessage());
        }
    }

    @Override
    public RailInspectionCall getById(Long id) {
        RailInspectionCall call = repository.findById(id).orElse(null);
        if (call != null) {
            enrichCallData(call);
        }
        return call;
    }

    @Override
    public RailInspectionCall getByCallNo(String callNo) {
        RailInspectionCall call = repository.findByCallNo(callNo).orElse(null);
        if (call != null) {
            enrichCallData(call);
        }
        return call;
    }

    private void enrichCallData(RailInspectionCall call) {
        if (call == null)
            return;

        // Force initialize lazy lots and batches for JSON serialization and drawingNo
        // resolution
        if (call.getLots() != null && !call.getLots().isEmpty()) {
            call.getLots().forEach(lot -> {
                if (lot.getBatches() != null) {
                    lot.getBatches().size();
                    if ((call.getDrawingNo() == null || call.getDrawingNo().isBlank()
                            || "N/A".equalsIgnoreCase(call.getDrawingNo())) && !lot.getBatches().isEmpty()) {
                        String bDrg = lot.getBatches().get(0).getDrawingNo();
                        if (bDrg != null && !bDrg.isBlank()) {
                            call.setDrawingNo(bDrg);
                        }
                    }
                }
            });
        }

        // Infer Rail Pad Type if missing
        if (call.getRailPadType() == null || call.getRailPadType().isBlank()
                || "N/A".equalsIgnoreCase(call.getRailPadType())) {
            String drg = call.getDrawingNo();
            if (drg != null) {
                if (drg.contains("888") || drg.contains("889") || drg.contains("701") || drg.contains("8779")
                        || drg.contains("9774") || drg.contains("4218") || drg.contains("890")
                        || drg.contains("6154")) {
                    call.setRailPadType("6.00mm NCRGRSP");
                } else if (drg.contains("6618") || drg.contains("8327")) {
                    call.setRailPadType("6.20mm CGRSP");
                } else if (drg.contains("8528") || drg.contains("8747") || drg.contains("8998")
                        || drg.contains("8694")) {
                    call.setRailPadType("10.00mm CGRSP");
                } else if (drg.contains("3703") || drg.contains("3711") || drg.contains("4159")) {
                    call.setRailPadType("6.00mm GRSP");
                } else {
                    call.setRailPadType("6.00mm NCRGRSP");
                }
            } else {
                call.setRailPadType("6.00mm NCRGRSP");
            }
        }

        String barePoNo = call.getPoNo();
        if (barePoNo != null && barePoNo.contains("/")) {
            barePoNo = barePoNo.split("/")[0];
        }

        // 1. Fetch PO Header for RLY info and Vendor Details
        Optional<com.sarthi.entity.PoHeader> headerOpt = poHeaderRepository.findByPoNo(barePoNo);
        if (headerOpt.isPresent()) {
            com.sarthi.entity.PoHeader header = headerOpt.get();
            call.setScrCode(header.getRlyShortName());

            String rlyPrefix = header.getRlyShortName() != null ? header.getRlyShortName() : "";
            call.setRlyPoSrNo(rlyPrefix + "/" + call.getPoNo());

            // Try to extract vendor name from header first
            if (header.getVendorDetails() != null) {
                call.setVendorName(extractVendorName(header.getVendorDetails()));
            }
        }

        // 1.1 Fetch PO Item for UOM and Qty based on PO Sr No
        String itemSr = call.getPoSr();
        if ((itemSr == null || itemSr.isBlank()) && call.getPoNo() != null && call.getPoNo().contains("/")) {
            String[] parts = call.getPoNo().split("/");
            if (parts.length > 1) {
                itemSr = parts[1].trim();
            }
        }
        if (itemSr != null && !itemSr.isBlank()) {
            final String lookupSr = itemSr;
            Optional<com.sarthi.entity.PoItem> itemOpt = poItemRepository.findByPoHeader_PoNoAndItemSrNo(barePoNo,
                    lookupSr);
            if (itemOpt.isEmpty()) {
                try {
                    int srInt = Integer.parseInt(lookupSr);
                    String formattedSr = String.format("%03d", srInt);
                    itemOpt = poItemRepository.findByPoHeader_PoNoAndItemSrNo(barePoNo, formattedSr);
                    if (itemOpt.isEmpty()) {
                        itemOpt = poItemRepository.findByPoHeader_PoNoAndItemSrNo(barePoNo, String.valueOf(srInt));
                    }
                } catch (Exception ignored) {
                }
            }
            if (itemOpt.isPresent()) {
                com.sarthi.entity.PoItem pi = itemOpt.get();
                if (pi.getUom() != null && !pi.getUom().isBlank()) {
                    call.setUom(pi.getUom().trim());
                }
                if (pi.getQty() != null) {
                    call.setQtyOnOrder(pi.getQty());
                }
            }
        }

        // Determine effective UOM: For PROCESS (RPP) always "Nos.", for FINAL (RPF) use
        // PO Item UOM or "Set"
        if ("PROCESS".equalsIgnoreCase(call.getCallType())
                || (call.getCallNo() != null && call.getCallNo().startsWith("RPP-"))) {
            call.setUom("Nos.");
        } else if (call.getUom() == null || call.getUom().isBlank()) {
            call.setUom((call.getNoOfSets() != null && call.getNoOfSets() > 0) ? "Set" : "Nos.");
        }

        // 2. Fetch Vendor Master for official Name if still null
        if (call.getVendorName() == null || "N/A".equals(call.getVendorName())) {
            Optional<com.sarthi.entity.VendorMaster> vendorOpt = vendorMasterRepository
                    .findByVendorCode(call.getVendorCode());
            vendorOpt.ifPresent(v -> call.setVendorName(v.getVendorName()));
        }

        // 3. Fetch latest status dynamically from workflow transactions
        if (call.getCallNo() != null) {
            Optional<String> cancelTx = railWorkflowTransactionRepository
                    .findLatestCancelledStatusByRequestId(call.getCallNo());
            if (cancelTx.isPresent() && !cancelTx.get().isBlank()) {
                call.setStatus("CANCELLED");
            } else if (railCallCancellationDetailRepository != null
                    && railCallCancellationDetailRepository.findByCallNumber(call.getCallNo()).isPresent()) {
                call.setStatus("CANCELLED");
            } else {
                String latestStatus = railWorkflowTransactionRepository
                        .findLatestStatusByRequestId(call.getCallNo())
                        .orElse(call.getStatus());
                call.setStatus(latestStatus);
            }
        }

        // 4. Fetch schedule if exists
        if (call.getCallNo() != null && railInspectionScheduleRepository != null) {
            try {
                Optional<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionSchedule> schedOpt = 
                        railInspectionScheduleRepository.findTopByCallNoOrderByIdDesc(call.getCallNo());
                if (schedOpt.isEmpty()) {
                    schedOpt = railInspectionScheduleRepository.findByCallNo(call.getCallNo());
                }
                if (schedOpt.isPresent()) {
                    com.sarthi.SRailPad.entity.inspectionCall.RailInspectionSchedule sched = schedOpt.get();
                    call.setScheduledDate(sched.getScheduleDate());
                    call.setScheduleStatus(sched.getStatus() != null ? sched.getStatus() : "Scheduled");
                }
            } catch (Exception ignored) {
            }
        }

        // 5. Populate IE Assigned Name & Check IC_GENERATION action in workflow
        // transactions
        boolean isVerified = false;
        boolean hasIcGen = false;
        String lastAction = null;
        String assignedIeName = null;

        if (call.getCallNo() != null) {
            List<com.sarthi.SRailPad.entity.RailWorkflowTransaction> txList = railWorkflowTransactionRepository
                    .findByRequestIdOrderByWorkflowTransitionIdDesc(call.getCallNo());
            if (txList != null && !txList.isEmpty()) {
                isVerified = txList.stream().anyMatch(tx -> {
                    String act = tx.getAction() != null ? tx.getAction().toUpperCase() : "";
                    String st = tx.getStatus() != null ? tx.getStatus().toUpperCase() : "";
                    return act.contains("VERIFY") || act.contains("SCHEDULE") || act.contains("INITIATE")
                            || act.contains("ISSUE") || act.contains("COMPLET") || act.contains("PAUSE")
                            || st.contains("VERIFY") || st.contains("REGISTERED") || st.contains("SCHEDULE")
                            || st.contains("INITIATE") || st.contains("ISSUE") || st.contains("COMPLET") || st.contains("PAUSE");
                });

                hasIcGen = txList.stream()
                        .anyMatch(tx -> tx.getAction() != null && (tx.getAction().equalsIgnoreCase("IC_GENERATION") ||
                                tx.getAction().equalsIgnoreCase("IC_ISSUE")));

                // Latest transaction is index 0 (ordered by workflowTransitionId DESC)
                com.sarthi.SRailPad.entity.RailWorkflowTransaction latestTx = txList.get(0);
                if (latestTx.getAction() != null) {
                    lastAction = latestTx.getAction();
                }
                call.setLatestAction(lastAction);
                call.setJobStatus(latestTx.getJobStatus());
                call.setWorkflowStatus(latestTx.getStatus());

                // Resolve IE name from assignedToUser in the transactions
                for (com.sarthi.SRailPad.entity.RailWorkflowTransaction tx : txList) {
                    if (tx.getAssignedToUser() != null && tx.getAssignedToUser() > 0) {
                        try {
                            Optional<com.sarthi.entity.UserMaster> userOpt = userMasterRepository
                                    .findByUserId(tx.getAssignedToUser().intValue());
                            if (userOpt.isPresent()) {
                                com.sarthi.entity.UserMaster u = userOpt.get();
                                assignedIeName = (u.getFullName() != null && !u.getFullName().isBlank())
                                        ? u.getFullName().trim()
                                        : u.getUsername();
                                String mob = (u.getMobileNumber() != null && !u.getMobileNumber().isBlank())
                                        ? u.getMobileNumber().trim()
                                        : (u.getAlternateMobileNumber() != null ? u.getAlternateMobileNumber().trim() : "");
                                if (!mob.isEmpty()) {
                                    call.setIeContactNo(mob);
                                    call.setIeMobile(mob);
                                }
                                break;
                            }
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
        }

        call.setIsIcGenerated(hasIcGen);
        call.setLatestAction(lastAction);

        // Determine subStatus and displayStatus for vendor portal
        String displayStatus = "Pending - Call Raised";
        String subStatus = "Call Raised";
        
        String stUpper = call.getStatus() != null ? call.getStatus().toUpperCase() : "";
        String jbUpper = call.getJobStatus() != null ? call.getJobStatus().toUpperCase() : "";
        String actUpper = call.getLatestAction() != null ? call.getLatestAction().toUpperCase() : "";
        
        if (stUpper.contains("WITHDRAW")) {
            displayStatus = "Withdrawn";
            subStatus = "Withdrawn";
        } else if (stUpper.contains("CANCEL")) {
            displayStatus = "Cancelled";
            subStatus = "Cancelled";
        } else if (stUpper.contains("REJECT")) {
            displayStatus = "Rejected";
            subStatus = "Rejected";
        } else if (stUpper.contains("IBS") || actUpper.contains("IBS") || "CLOSED".equalsIgnoreCase(stUpper)) {
            displayStatus = "Send Call to IBS";
            subStatus = "Sent to IBS";
        } else if (actUpper.contains("GENERATE_IC") || actUpper.contains("DSC_SIGN") || actUpper.contains("E_SIGN") || actUpper.contains("ESIGN") || stUpper.contains("GENERATE_IC")) {
            displayStatus = "Completed - E-Signed";
            subStatus = "E-Signed";
        } else if (actUpper.contains("IC_ISSUE") || actUpper.contains("ISSUE_IC") || actUpper.contains("IC_ISSUED") || stUpper.contains("IC_ISSUE")) {
            displayStatus = "Completed - IC Issued";
            subStatus = "IC Issued";
        } else if (actUpper.contains("COMPLETE") || actUpper.contains("FINISH") || stUpper.contains("COMPLETE") || jbUpper.contains("COMPLETE")) {
            displayStatus = "Completed";
            subStatus = "Completed";
        } else if (jbUpper.contains("PAUSE") || actUpper.contains("PAUSE")) {
            displayStatus = "Under Inspection - Paused";
            subStatus = "Paused for Next Schedule";
        } else if (jbUpper.contains("INITIATE") || jbUpper.contains("INSPECT") || actUpper.contains("INSPECT")) {
            displayStatus = "Under Inspection";
            subStatus = "Under inspection";
        } else if (call.getScheduledDate() != null || jbUpper.contains("SCHEDULE") || actUpper.contains("SCHEDULE") || stUpper.contains("SCHEDULE")) {
            displayStatus = "Pending - Call Scheduled";
            subStatus = "Call Scheduled";
        } else if (jbUpper.contains("PO_VERIF") || stUpper.contains("PO_VERIF")) {
            displayStatus = "Pending - PO Verification";
            subStatus = "PO Verification";
        } else if (actUpper.contains("VERIFY") || stUpper.contains("REGISTERED") || stUpper.contains("VERIFIED")) {
            displayStatus = "Pending - Call Registered";
            subStatus = "Call Registered";
        } else {
            displayStatus = "Pending - Call Raised";
            subStatus = "Call Raised";
        }
        
        call.setDisplayStatus(displayStatus);
        call.setSubStatus(subStatus);

        if (assignedIeName != null && !assignedIeName.isBlank()) {
            call.setIeAssignedName(assignedIeName);
        } else if (!isVerified) {
            call.setIeAssignedName("No ie assigned");
        } else {
            List<String> mainIeNames = railPoiIeMappingRepository.findMainIeNamesByPlantId(call.getPlantId(), null);
            if (mainIeNames != null && !mainIeNames.isEmpty()) {
                call.setIeAssignedName(String.join(", ", mainIeNames));
            } else {
                call.setIeAssignedName("No ie assigned");
            }
        }

        // If IE contact number is still not resolved, look it up via rail_poi_ie_mapping or user_master
        if ((call.getIeContactNo() == null || call.getIeContactNo().isBlank()) && call.getIeAssignedName() != null && !call.getIeAssignedName().equalsIgnoreCase("No ie assigned")) {
            if (jdbcTemplate != null) {
                try {
                    String plantIdClean = call.getPlantId() != null ? call.getPlantId().replace(":", "").trim() : "";
                    List<String> mobiles = jdbcTemplate.query(
                        "SELECT COALESCE(NULLIF(TRIM(um.MOBILENUMBER), ''), um.ALTERNATE_MOBILE_NUMBER) as mob " +
                        "FROM rail_poi_ie_mapping rpm " +
                        "JOIN user_master um ON um.userid = rpm.ie_user_id " +
                        "WHERE REPLACE(rpm.plant_id, ':', '') = ? " +
                        "  AND (UPPER(REPLACE(rpm.ie_type, ' ', '_')) = 'MAIN_IE' OR UPPER(rpm.ie_type) = 'MAIN IE') " +
                        "  AND (um.MOBILENUMBER IS NOT NULL OR um.ALTERNATE_MOBILE_NUMBER IS NOT NULL) LIMIT 1",
                        (rs, rowNum) -> rs.getString("mob"),
                        plantIdClean
                    );
                    if (mobiles != null && !mobiles.isEmpty() && mobiles.get(0) != null && !mobiles.get(0).isBlank()) {
                        call.setIeContactNo(mobiles.get(0).trim());
                        call.setIeMobile(mobiles.get(0).trim());
                    } else {
                        // Fallback: look up by full name in user_master
                        String ieTargetName = call.getIeAssignedName().trim();
                        List<String> userMobiles = jdbcTemplate.query(
                            "SELECT COALESCE(NULLIF(TRIM(um.MOBILENUMBER), ''), um.ALTERNATE_MOBILE_NUMBER) as mob " +
                            "FROM user_master um " +
                            "WHERE (LOWER(TRIM(um.FULL_NAME)) = LOWER(?) OR LOWER(TRIM(um.USERNAME)) = LOWER(?)) " +
                            "  AND (um.MOBILENUMBER IS NOT NULL OR um.ALTERNATE_MOBILE_NUMBER IS NOT NULL) LIMIT 1",
                            (rs, rowNum) -> rs.getString("mob"),
                            ieTargetName, ieTargetName
                        );
                        if (userMobiles != null && !userMobiles.isEmpty() && userMobiles.get(0) != null && !userMobiles.get(0).isBlank()) {
                            call.setIeContactNo(userMobiles.get(0).trim());
                            call.setIeMobile(userMobiles.get(0).trim());
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        }

        // 5. If Railpad Type is NCRGRSP, fetch offered and accepted quantity from rail_final_inspection_lot_results
        boolean isNcrgrsp = call.getRailPadType() != null && (
                call.getRailPadType().toUpperCase().contains("NCR")
                || call.getRailPadType().toUpperCase().contains("NYLON CORD")
                || call.getRailPadType().toUpperCase().contains("9790")
        );

        if (isNcrgrsp && call.getCallNo() != null && !call.getCallNo().isBlank()) {
            Optional<com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults> lotResultOpt = 
                    railFinalInspectionLotResultsRepository.findFirstByCallNoOrderByIdAsc(call.getCallNo());
            if (lotResultOpt.isEmpty()) {
                lotResultOpt = railFinalInspectionLotResultsRepository.findFirstByCallNo(call.getCallNo());
            }
            if (lotResultOpt.isPresent()) {
                com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults lotRes = lotResultOpt.get();
                if (lotRes.getOfferedQty() != null) {
                    call.setTotalQty(lotRes.getOfferedQty());
                    call.setOfferedQty(lotRes.getOfferedQty());
                }
                if (lotRes.getAcceptedQty() != null) {
                    call.setQtyAcceptedTillNow(lotRes.getAcceptedQty());
                    call.setAcceptedQty(lotRes.getAcceptedQty());
                }
                if (lotRes.getRejectedQty() != null) {
                    call.setRejectedQty(lotRes.getRejectedQty());
                }
            }
        }

        // Fetch IC Number & IC Date (created_at) - Primary tables: railpad_process_ic_edit, railpad_final_ic_edit
        if (call.getCallNo() != null && jdbcTemplate != null) {
            String callNo = call.getCallNo().trim();
            boolean isProcess = callNo.startsWith("RPP-") || "PROCESS".equalsIgnoreCase(call.getCallType());
            String primaryTable = isProcess ? "railpad_process_ic_edit" : "railpad_final_ic_edit";
            String secondaryTable = isProcess ? "railpad_final_ic_edit" : "railpad_process_ic_edit";

            for (String tbl : new String[]{primaryTable, secondaryTable}) {
                try {
                    List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                        "SELECT ic_number, created_at FROM " + tbl + " " +
                        "WHERE ic_number = ? " +
                        "   OR ic_number LIKE CONCAT('%/', ?, '/%') " +
                        "   OR ic_number LIKE CONCAT('%', ?, '%') " +
                        "ORDER BY id DESC LIMIT 1",
                        callNo, callNo, callNo
                    );
                    if (rows != null && !rows.isEmpty()) {
                        Object ic = rows.get(0).get("ic_number");
                        Object ca = rows.get(0).get("created_at");
                        if (ic != null && !ic.toString().isBlank()) {
                            call.setIcNo(ic.toString().trim());
                        }
                        if (ca instanceof java.time.LocalDateTime) {
                            call.setIcDate(((java.time.LocalDateTime) ca).format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")));
                            break;
                        } else if (ca instanceof java.sql.Timestamp) {
                            call.setIcDate(((java.sql.Timestamp) ca).toLocalDateTime().format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")));
                            break;
                        } else if (ca instanceof java.sql.Date) {
                            call.setIcDate(((java.sql.Date) ca).toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")));
                            break;
                        } else if (ca != null) {
                            String s = ca.toString().trim();
                            if (s.length() >= 10) {
                                String sub = s.substring(0, 10);
                                if (sub.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
                                    String[] p = sub.split("-");
                                    call.setIcDate(p[2] + "-" + p[1] + "-" + p[0]);
                                } else {
                                    call.setIcDate(sub);
                                }
                            }
                            break;
                        }
                    }
                } catch (Exception ignored) {}
            }
        }

        // Secondary fallback: rail_inspection_complete_details (only if still missing)
        if ((call.getIcNo() == null || call.getIcNo().isBlank() || call.getIcDate() == null || call.getIcDate().isBlank())
                && call.getCallNo() != null && railInspectionCompleteDetailsRepository != null) {
            try {
                railInspectionCompleteDetailsRepository.findFirstByCallNoOrderByCreatedOnDesc(call.getCallNo())
                        .ifPresent(icd -> {
                            if ((call.getIcNo() == null || call.getIcNo().isBlank()) && icd.getCertificateNo() != null && !icd.getCertificateNo().isBlank()) {
                                call.setIcNo(icd.getCertificateNo().trim());
                            }
                            if ((call.getIcDate() == null || call.getIcDate().isBlank()) && icd.getCreatedOn() != null) {
                                call.setIcDate(icd.getCreatedOn().format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")));
                            }
                        });
            } catch (Exception ignored) {}
        }

        // Tertiary fallback: certificate_storage
        if ((call.getIcNo() == null || call.getIcNo().isBlank() || call.getIcDate() == null || call.getIcDate().isBlank())
                && call.getCallNo() != null && jdbcTemplate != null) {
            try {
                List<Map<String, Object>> csRows = jdbcTemplate.queryForList(
                    "SELECT ic_number, ic_date, uploaded_at FROM certificate_storage WHERE ic_number = ? OR ic_number LIKE ? OR file_name LIKE ? ORDER BY id DESC LIMIT 1",
                    call.getCallNo(), "%" + call.getCallNo() + "%", "%" + call.getCallNo() + "%"
                );
                if (csRows != null && !csRows.isEmpty()) {
                    Object ic = csRows.get(0).get("ic_number");
                    Object icd = csRows.get(0).get("ic_date");
                    Object up = csRows.get(0).get("uploaded_at");
                    if ((call.getIcNo() == null || call.getIcNo().isBlank()) && ic != null && !ic.toString().isBlank()) {
                        call.setIcNo(ic.toString().trim());
                    }
                    if (call.getIcDate() == null || call.getIcDate().isBlank()) {
                        if (icd instanceof java.sql.Date) {
                            call.setIcDate(((java.sql.Date) icd).toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")));
                        } else if (up instanceof java.sql.Timestamp) {
                            call.setIcDate(((java.sql.Timestamp) up).toLocalDateTime().format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")));
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        String rawSt = (call.getStatus() != null ? call.getStatus() : "") + " " + (call.getDisplayStatus() != null ? call.getDisplayStatus() : "");
        boolean isIbsCall = rawSt.toUpperCase().contains("IBS") || rawSt.toUpperCase().contains("COMPLET");
        if (isIbsCall) {
            if (call.getIcNo() == null || call.getIcNo().isBlank()) {
                call.setIcNo("N/" + call.getCallNo() + "/ARV");
            }
            if (call.getIcDate() == null || call.getIcDate().isBlank()) {
                if (call.getInspectionDate() != null) {
                    call.setIcDate(call.getInspectionDate().format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")));
                } else if (call.getCreatedAt() != null) {
                    call.setIcDate(call.getCreatedAt().format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")));
                }
            }
        }

        // Populate acceptedQty for general calls if still null
        if (call.getAcceptedQty() == null && call.getCallNo() != null && !call.getCallNo().isBlank()) {
            try {
                Optional<com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults> lotResultOpt = 
                        railFinalInspectionLotResultsRepository.findFirstByCallNoOrderByIdAsc(call.getCallNo());
                if (lotResultOpt.isEmpty()) {
                    lotResultOpt = railFinalInspectionLotResultsRepository.findFirstByCallNo(call.getCallNo());
                }
                if (lotResultOpt.isPresent() && lotResultOpt.get().getAcceptedQty() != null) {
                    call.setAcceptedQty(lotResultOpt.get().getAcceptedQty());
                }
            } catch (Exception ignored) {
            }
        }
        if (call.getAcceptedQty() == null) {
            String st = call.getStatus() != null ? call.getStatus().toUpperCase() : "";
            if (st.contains("WITHDRAW") || st.contains("CANCEL") || st.contains("REJECT")) {
                call.setAcceptedQty(0);
            } else {
                call.setAcceptedQty(call.getTotalQty() != null ? call.getTotalQty() : (call.getOfferedQty() != null ? call.getOfferedQty() : 0));
            }
        }
    }

    private String extractVendorName(String raw) {
        if (raw == null || raw.isBlank())
            return null;
        String[] parts = raw.split("~");
        String segment = parts[0];
        int dashIdx = segment.lastIndexOf('-');
        if (dashIdx > 0)
            return segment.substring(0, dashIdx).trim();
        return segment.trim();
    }

    private String extractVendorAddress(String raw) {
        if (raw == null || raw.isBlank())
            return "";
        String[] parts = raw.split("~");
        if (parts.length <= 1)
            return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < parts.length; i++) {
            String p = parts[i] != null ? parts[i].trim() : "";
            if (p.isEmpty())
                continue;
            if (sb.length() > 0)
                sb.append(", ");
            sb.append(p);
        }
        return sb.toString();
    }

    private String formatPoiAddress(com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping poi) {
        if (poi == null) return "";
        StringBuilder sb = new StringBuilder();
        String addr = (poi.getAddress() != null) ? poi.getAddress().trim() : "";
        if (!addr.isBlank()) sb.append(addr);
        String district = (poi.getDistrict() != null) ? poi.getDistrict().trim() : "";
        if (!district.isBlank() && !sb.toString().toUpperCase().contains(district.toUpperCase())) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(district);
        }
        String state = (poi.getState() != null) ? poi.getState().trim() : "";
        if (!state.isBlank() && !sb.toString().toUpperCase().contains(state.toUpperCase())) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(state);
        }
        if (!sb.toString().toUpperCase().contains("INDIA")) {
            if (sb.length() > 0) sb.append(", INDIA");
        }
        String pinCode = (poi.getPinCode() != null) ? poi.getPinCode().trim() : "";
        if (!pinCode.isBlank() && !sb.toString().contains(pinCode)) {
            sb.append(" - ").append(pinCode);
        }
        return sb.toString();
    }

    @Override
    public com.sarthi.SRailPad.dto.RailpadIcCertificateDto getRailpadIcDetails(String callNo) {
        RailInspectionCall call = repository.findByCallNo(callNo)
                .orElseThrow(() -> new RuntimeException("Call not found: " + callNo));

        String poNo = call.getPoNo();
        String poSr = call.getPoSr();
        if (poNo != null && poNo.contains("/")) {
            String[] parts = poNo.split("/");
            poNo = parts[0].trim();
            if ((poSr == null || poSr.trim().isEmpty()) && parts.length > 1) {
                poSr = parts[1].trim();
            }
        }

        com.sarthi.entity.PoHeader poHeader = poHeaderRepository.findByPoNo(poNo).orElse(null);
        if (poHeader == null) {
            poHeader = poHeaderRepository.findFirstByPoNoOrL5PoNo(poNo).orElse(null);
        }
        com.sarthi.entity.PoItem poItem = null;
        if (poHeader != null) {
            List<com.sarthi.entity.PoItem> items = poItemRepository.findByPoHeader_Id(poHeader.getId());
            String targetPoSr = poSr != null ? poSr.trim() : "";
            poItem = items.stream()
                    .filter(item -> {
                        if (item.getItemSrNo() == null)
                            return false;
                        String isr = item.getItemSrNo().trim();
                        if (isr.equalsIgnoreCase(targetPoSr))
                            return true;
                        try {
                            return Integer.parseInt(isr) == Integer.parseInt(targetPoSr);
                        } catch (Exception e) {
                            return false;
                        }
                    })
                    .findFirst()
                    .orElse(items.isEmpty() ? null : items.get(0));
        }

        List<com.sarthi.entity.CricsPos.PoMaHeader> amendments = poMaHeaderRepository.findByPoNo(poNo).stream()
                .sorted((a, b) -> b.getMaDate().compareTo(a.getMaDate()))
                .limit(4)
                .collect(Collectors.toList());

        List<String> latest4Amendments = amendments.stream()
                .map(ma -> "M.A.NO. " + ma.getMaNo() + " dated "
                        + (ma.getMaDate() != null ? ma.getMaDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                                : ""))
                .collect(Collectors.toList());

        Double qtyOnOrder = poItem != null && poItem.getQty() != null ? poItem.getQty() : 0.0;

        Double prevOffered = repository.sumTotalQtyByPoAndSrBeforeDate(poNo, poSr, call.getCreatedAt());
        prevOffered = prevOffered != null ? prevOffered : 0.0;

        List<Object[]> prevPassedRejected = railFinalInspectionLotResultsRepository.sumQtyByPoAndSrBeforeDate(poNo,
                poSr, call.getCreatedAt());
        Double prevPassed = 0.0;
        if (prevPassedRejected != null && !prevPassedRejected.isEmpty() && prevPassedRejected.get(0) != null) {
            Object[] arr = prevPassedRejected.get(0);
            prevPassed = arr[0] != null ? ((Number) arr[0]).doubleValue() : 0.0;
        }

        List<com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults> currentResults = railFinalInspectionLotResultsRepository
                .findAllByCallNo(callNo);
        Double qtyNowPassed = 0.0;
        Double qtyNowRejected = 0.0;

        boolean isNCRGRSP = (call.getRailPadType() != null && (call.getRailPadType().toUpperCase().contains("NCR")
                || call.getRailPadType().toUpperCase().contains("NYLON CORD")
                || call.getRailPadType().toUpperCase().contains("9790")))
                || (currentResults.stream()
                        .anyMatch(r -> r.getRailpadType() != null && (r.getRailpadType().toUpperCase().contains("NCR")
                                || r.getRailpadType().toUpperCase().contains("NYLON CORD")
                                || r.getRailpadType().toUpperCase().contains("9790"))))
                || (poItem != null && poItem.getUom() != null && "SET".equalsIgnoreCase(poItem.getUom().trim()));

        if (isNCRGRSP) {
            // For NCRGRSP, set accepted/rejected is repeated for each lot in the call.
            // Take the value directly without adding/summing them.
            if (!currentResults.isEmpty()) {
                qtyNowPassed = currentResults.stream()
                        .map(r -> r.getAcceptedQty() != null ? r.getAcceptedQty().doubleValue() : 0.0)
                        .max(Double::compare).orElse(0.0);
                qtyNowRejected = currentResults.stream()
                        .map(r -> r.getRejectedQty() != null ? r.getRejectedQty().doubleValue() : 0.0)
                        .max(Double::compare).orElse(0.0);
            }
        } else {
            for (com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults r : currentResults) {
                if (r.getAcceptedQty() != null)
                    qtyNowPassed += r.getAcceptedQty().doubleValue();
                if (r.getRejectedQty() != null)
                    qtyNowRejected += r.getRejectedQty().doubleValue();
            }
        }

        Double qtyNowOffered = call.getTotalQty() != null ? call.getTotalQty().doubleValue() : 0.0;
        if (isNCRGRSP) {
            if (call.getNoOfSets() != null && call.getNoOfSets() > 0) {
                qtyNowOffered = call.getNoOfSets().doubleValue();
            } else if (!currentResults.isEmpty()) {
                qtyNowOffered = currentResults.stream()
                        .map(r -> r.getOfferedQty() != null ? r.getOfferedQty().doubleValue() : 0.0)
                        .max(Double::compare).orElse(qtyNowOffered);
            }
        }
        // Material diversion: a diverted-passed call has no inspection of its own; the diverted qty is passed as is
        boolean divertedPassed = "DIVERTED_PASSED".equalsIgnoreCase(call.getCallCategory());
        if (divertedPassed) {
            double diverted = (isNCRGRSP && call.getNoOfSets() != null && call.getNoOfSets() > 0)
                    ? call.getNoOfSets().doubleValue()
                    : (call.getTotalQty() != null ? call.getTotalQty().doubleValue() : 0.0);
            qtyNowOffered = diverted;
            qtyNowPassed = diverted;
            qtyNowRejected = 0.0;
        }
        Double qtyStillDue = qtyOnOrder - prevPassed - qtyNowPassed;

        List<com.sarthi.SRailPad.entity.RailWorkflowTransaction> transitions = railWorkflowTransactionRepository
                .findByRequestIdOrderByCreatedDateAsc(callNo);
        java.util.Set<LocalDate> visitDatesSet = new java.util.HashSet<>();
        boolean inspectionStarted = false;
        if (transitions != null) {
            for (com.sarthi.SRailPad.entity.RailWorkflowTransaction wt : transitions) {
                String status = wt.getStatus() != null ? wt.getStatus() : "";
                String action = wt.getAction() != null ? wt.getAction() : "";
                if ("INSPECTION_INITIATION".equalsIgnoreCase(status) || "INITIATE_INSPECTION".equalsIgnoreCase(action)
                        || "INITIATE_CALL".equalsIgnoreCase(action)
                        || "INSPECTION_IN_PROGRESS".equalsIgnoreCase(status)) {
                    inspectionStarted = true;
                }
                if (inspectionStarted && wt.getCreatedDate() != null) {
                    visitDatesSet.add(wt.getCreatedDate().toLocalDate());
                }
                if ("INSPECTION_COMPLETE_CONFIRM".equalsIgnoreCase(status)
                        || "INSPECTION_COMPLETE_CONFIRM".equalsIgnoreCase(action)
                        || "FINISH".equalsIgnoreCase(action)) {
                    if (wt.getCreatedDate() != null) {
                        visitDatesSet.add(wt.getCreatedDate().toLocalDate());
                    }
                    break;
                }
            }
        }

        List<LocalDate> visitDates = visitDatesSet.stream().sorted().collect(Collectors.toList());
        String datesString = visitDates.stream().map(d -> d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                .collect(Collectors.joining(", "));
        String visitsCount = visitDates.isEmpty() ? "0" : convertToWords(visitDates.size());

        if (callNo.startsWith("RPP-")) {
            try {
                String sql = """
                            SELECT DISTINCT v.casting_date
                            FROM rail_process_inspection_result r
                            JOIN rail_process_inspection_batch b ON b.result_id = r.id
                            JOIN rail_ie_production_info info ON b.declaration_batch_id = info.id
                            JOIN rail_ie_production_verification v ON info.verification_id = v.id
                            WHERE r.inspection_call_id = :callId AND v.casting_date IS NOT NULL
                            ORDER BY v.casting_date ASC
                        """;
                List<java.sql.Date> castingDates = entityManager.createNativeQuery(sql)
                        .setParameter("callId", call.getId())
                        .getResultList();

                if (castingDates != null && !castingDates.isEmpty()) {
                    List<LocalDate> cDates = castingDates.stream().map(java.sql.Date::toLocalDate)
                            .collect(Collectors.toList());
                    datesString = cDates.stream().map(d -> d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                            .collect(Collectors.joining(", "));
                    visitsCount = convertToWords(cDates.size());
                }
            } catch (Exception ignored) {
            }
        }

        String vendorName = poHeader != null ? extractVendorName(poHeader.getVendorDetails()) : "";
        String vendorAddr = poHeader != null ? extractVendorAddress(poHeader.getVendorDetails()) : "";
        String vendorFull = vendorName + (vendorAddr.isBlank() ? "" : ", " + vendorAddr);
        if (vendorFull.trim().isEmpty() && call.getVendorCode() != null) {
            Optional<com.sarthi.entity.VendorMaster> vendorOpt = vendorMasterRepository
                    .findByVendorCode(call.getVendorCode());
            if (vendorOpt.isPresent()) {
                vendorFull = vendorOpt.get().getVendorName();
            }
        }

        // Fetch Place of Inspection (plant_name & plant_address) from rail_vendor_plant
        // and Contractor (company_name & company_address) from railpad_pincode_poi_mapping
        final String rawPlantId = call.getPlantId() != null ? call.getPlantId().trim() : "";
        final String plantVendorPart = (rawPlantId.contains("/")) ? rawPlantId.split("/")[0].replace(":", "").trim() : "";
        final String plantNamePart = (rawPlantId.contains("/")) ? rawPlantId.split("/")[1].replace(":", "").trim() : rawPlantId.replace(":", "").trim();
        final String rawVendorCode = call.getVendorCode() != null ? call.getVendorCode().replace(":", "").trim() : "";
        final String cleanVendorCode = rawVendorCode.isEmpty() && !plantVendorPart.isEmpty() ? plantVendorPart : rawVendorCode;

        com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants plant = null;
        if (!rawPlantId.isBlank()) {
            final String cleanPlantId = rawPlantId.replace(":", "");
            plant = railVendorPlantsRepository.findByPlantId(rawPlantId)
                    .orElseGet(() -> railVendorPlantsRepository.findByPlantId(":" + cleanPlantId)
                    .orElseGet(() -> railVendorPlantsRepository.findByPlantId(cleanPlantId)
                    .orElse(null)));
        }
        if (plant == null && !cleanVendorCode.isEmpty()) {
            List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> vPlants = railVendorPlantsRepository.findByVendorCode(cleanVendorCode);
            if (vPlants == null || vPlants.isEmpty()) {
                vPlants = railVendorPlantsRepository.findByVendorCode(":" + cleanVendorCode);
            }
            if (vPlants != null && !vPlants.isEmpty()) {
                if (!plantNamePart.isEmpty()) {
                    for (com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants p : vPlants) {
                        if ((p.getPlantName() != null && p.getPlantName().trim().equalsIgnoreCase(plantNamePart))
                                || (p.getPlantId() != null && p.getPlantId().contains(plantNamePart))) {
                            plant = p;
                            break;
                        }
                    }
                }
                if (plant == null) {
                    plant = vPlants.get(0);
                }
            }
        }

        com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping poiMapping = null;
        // The POI mapping is stored under the plant's vendor id (e.g. 253), not the IMMS vendor code (:12094)
        if (plant != null && plant.getVendorId() != null) {
            poiMapping = railPadPincodePoIMappingRepository.findByVendorCode(String.valueOf(plant.getVendorId())).orElse(null);
        }
        if (poiMapping == null && !cleanVendorCode.isEmpty()) {
            final String prefixedVendorCode = ":" + cleanVendorCode;
            poiMapping = railPadPincodePoIMappingRepository.findByVendorCode(cleanVendorCode)
                    .orElseGet(() -> railPadPincodePoIMappingRepository.findByVendorCode(prefixedVendorCode)
                    .orElse(null));
        }
        if (poiMapping == null && !plantVendorPart.isEmpty()) {
            final String prefixedPlantVendorPart = ":" + plantVendorPart;
            poiMapping = railPadPincodePoIMappingRepository.findByVendorCode(plantVendorPart)
                    .orElseGet(() -> railPadPincodePoIMappingRepository.findByVendorCode(prefixedPlantVendorPart)
                    .orElse(null));
        }
        if (poiMapping == null && plant != null && plant.getCompanyName() != null && !plant.getCompanyName().isBlank()) {
            List<com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping> list = railPadPincodePoIMappingRepository.findByCompanyName(plant.getCompanyName().trim());
            if (list != null && !list.isEmpty()) {
                poiMapping = list.get(0);
            }
        }
        if (poiMapping == null && !plantVendorPart.isEmpty()) {
            List<com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping> list = railPadPincodePoIMappingRepository.findByPoiCode(plantVendorPart);
            if (list != null && !list.isEmpty()) {
                poiMapping = list.get(0);
            }
        }

        // 1. Construct Contractor display: company name & company address (from railpad_pincode_poi_mapping, fallback to rail_vendor_plant)
        String compName = (poiMapping != null && poiMapping.getUnitName() != null && !poiMapping.getUnitName().isBlank())
                ? poiMapping.getUnitName().trim()
                : (poiMapping != null && poiMapping.getCompanyName() != null && !poiMapping.getCompanyName().isBlank())
                ? poiMapping.getCompanyName().trim()
                : (plant != null && plant.getCompanyName() != null && !plant.getCompanyName().isBlank()
                        ? plant.getCompanyName().trim()
                        : (poHeader != null ? extractVendorName(poHeader.getVendorDetails()) : ""));

        String compAddr = (poiMapping != null && poiMapping.getAddress() != null && !poiMapping.getAddress().isBlank())
                ? poiMapping.getAddress().trim()
                : (plant != null && plant.getPlantAddress() != null && !plant.getPlantAddress().isBlank()
                        ? plant.getPlantAddress().trim()
                        : (poHeader != null ? extractVendorAddress(poHeader.getVendorDetails()) : ""));

        String contractorDisplay = "";
        if (!compName.isBlank() && !compAddr.isBlank()) {
            if (compAddr.toUpperCase().startsWith(compName.toUpperCase())) {
                contractorDisplay = compAddr;
            } else {
                contractorDisplay = compName + ", " + compAddr;
            }
        } else if (!compName.isBlank()) {
            contractorDisplay = compName;
        } else {
            contractorDisplay = compAddr;
        }
        if (contractorDisplay.isBlank()) {
            contractorDisplay = vendorFull;
        }

        // 2. Construct Place of Inspection display: plant name & plant address (from rail_vendor_plant, fallback to railpad_pincode_poi_mapping)
        String pName = (plant != null && plant.getPlantName() != null && !plant.getPlantName().isBlank())
                ? plant.getPlantName().trim()
                : (poiMapping != null && poiMapping.getUnitName() != null && !poiMapping.getUnitName().isBlank()
                        ? poiMapping.getUnitName().trim()
                        : "");

        String pAddr = (plant != null && plant.getPlantAddress() != null && !plant.getPlantAddress().isBlank())
                ? plant.getPlantAddress().trim()
                : (poiMapping != null && poiMapping.getAddress() != null && !poiMapping.getAddress().isBlank()
                        ? poiMapping.getAddress().trim()
                        : compAddr);

        if (plant != null && plant.getPlantPincode() != null && !plant.getPlantPincode().isBlank()
                && !pAddr.contains(plant.getPlantPincode().trim())) {
            pAddr += (pAddr.isBlank() ? "" : ", ") + plant.getPlantPincode().trim();
        }

        String placeOfInspectionDisplay = "";
        if (!pName.isBlank() && !pAddr.isBlank()) {
            if (pAddr.toUpperCase().startsWith(pName.toUpperCase())) {
                placeOfInspectionDisplay = pAddr;
            } else {
                placeOfInspectionDisplay = pName + ", " + pAddr;
            }
        } else if (!pName.isBlank()) {
            placeOfInspectionDisplay = pName;
        } else {
            placeOfInspectionDisplay = pAddr;
        }
        if (placeOfInspectionDisplay.isBlank()) {
            placeOfInspectionDisplay = vendorFull;
        }

        String poDateStr = poHeader != null && poHeader.getPoDate() != null
                ? poHeader.getPoDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                : "";

        String caseNo = (poHeader != null && poHeader.getCaseNo() != null && !poHeader.getCaseNo().trim().isEmpty())
                ? poHeader.getCaseNo().trim()
                : (poItem != null && poItem.getCaseNo() != null ? poItem.getCaseNo().trim() : "");
        String caseNoBracket = (caseNo != null && !caseNo.isBlank()) ? " (CASE NO. " + caseNo + ")" : "";

        String uom = poItem != null && poItem.getUom() != null ? poItem.getUom() : "Nos";

        String passedWordsTemplate = String.format(
                "QUANTITY NOW PASSED %s %s ONLY. INCLUDING ONE NOS CONSUMED IN MF TESTING. %s NOS. REJECTED DURING INSPECTION AS PER ANNEXURE-I TO IC ATTACHED.%s",
                convertToWords(qtyNowPassed.longValue()), uom.toUpperCase(), convertToWords(qtyNowRejected.longValue()),
                caseNoBracket);

        String rejectionReasonTemplate = qtyNowRejected > 0 ? "REJECTED DURING INSPECTION AS DETAILED IN ANNEXURE-I"
                : "Not Applicable";

        // Determine Region from rail_workflow_transaction RIO
        String rio = railWorkflowTransactionRepository.findRioByCallNo(callNo);
        String regionName = "RITES LIMITED, NORTHERN REGION, DELHI";
        String rioFirstLetter = "X";
        if (rio != null && !rio.trim().isEmpty()) {
            rioFirstLetter = rio.trim().substring(0, 1).toUpperCase();
            switch (rio.trim().toUpperCase()) {
                case "NRIO":
                    regionName = "RITES LIMITED, NORTHERN REGION, DELHI";
                    break;
                case "WRIO":
                    regionName = "RITES LIMITED, WESTERN REGION, MUMBAI";
                    break;
                case "SRIO":
                    regionName = "RITES LIMITED, SOUTHERN REGION, CHENNAI";
                    break;
                case "ERIO":
                    regionName = "RITES LIMITED, EASTERN REGION, KOLKATA";
                    break;
                case "CRIO":
                    regionName = "RITES LIMITED, CENTRAL REGION, BHILAI";
                    break;
            }
        }

        // Call reassigned after FINISH and IC not issued yet: IC number takes the current IE's name
        railIcNumberSyncService.syncIeSuffix(callNo);
        String certificateNo = railInspectionCompleteDetailsRepository.findFirstByCallNoOrderByCreatedOnDesc(callNo)
                .map(RailInspectionCompleteDetails::getCertificateNo)
                .orElse("");
        if (certificateNo != null && !certificateNo.isEmpty()) {
            String[] parts = certificateNo.split("/");
            if (parts.length >= 3) {
                certificateNo = rioFirstLetter + "/" + parts[1] + "/" + parts[2].toUpperCase();
            } else if (certificateNo.contains("/")) {
                int lastSlash = certificateNo.lastIndexOf('/');
                certificateNo = rioFirstLetter + "/"
                        + certificateNo.substring(certificateNo.indexOf('/') + 1, lastSlash + 1)
                        + certificateNo.substring(lastSlash + 1).toUpperCase();
            }
        }

        String itemSr = poItem != null && poItem.getItemSrNo() != null && !poItem.getItemSrNo().trim().isEmpty()
                ? poItem.getItemSrNo().trim()
                : (poSr != null ? poSr.trim() : "001");
        try {
            itemSr = String.format("%03d", Integer.parseInt(itemSr));
        } catch (Exception ignored) {
        }

        String rawDesc = poItem != null && poItem.getItemDesc() != null ? poItem.getItemDesc() : "";
        String formattedDesc = rawDesc;
        if (!rawDesc.toUpperCase().startsWith("PO SR NO")) {
            formattedDesc = "PO SR NO: " + itemSr + " " + rawDesc;
        }

        com.sarthi.SRailPad.dto.RailpadIcCertificateDto dto = new com.sarthi.SRailPad.dto.RailpadIcCertificateDto();
        dto.setBookNo("");
        dto.setSetNo("");
        dto.setCertificateDate(LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        dto.setCertificateNo(certificateNo);
        dto.setRegion(regionName);
        // Offered / Passed installment no. per PO + stage (Process / Final); an IE edit on the IC still overrides it
        com.sarthi.installment.dto.InstallmentNumbers installments = installmentNumberService.forRailPadCall(call.getCallNo());
        dto.setOfferedInsttNo(installments != null ? installments.offered() : "");
        dto.setPassedInsttNo(installments != null ? installments.passed() : "");
        dto.setContractorName(contractorDisplay);
        dto.setManufacturer(placeOfInspectionDisplay);
        dto.setConsigneeManufacturer(placeOfInspectionDisplay);
        dto.setPlaceOfInspection(placeOfInspectionDisplay);
        String rly = (poHeader != null && poHeader.getRlyShortName() != null && !poHeader.getRlyShortName().trim().isEmpty())
                ? poHeader.getRlyShortName().trim()
                : (poHeader != null && poHeader.getRlyCd() != null ? poHeader.getRlyCd().trim() : "");
        String basePoDetails;
        if (!itemSr.isEmpty() && itemSr.contains(poNo) && !poNo.isEmpty()) {
            basePoDetails = (rly.isEmpty() ? "" : rly + "/") + itemSr;
        } else {
            basePoDetails = (rly.isEmpty() ? "" : rly + "/") +
                    poNo +
                    (itemSr.isEmpty() ? "" : "/" + itemSr);
        }
        dto.setContractReferences(basePoDetails + (poDateStr.isEmpty() ? "" : " dated " + poDateStr));
        dto.setLatest4Amendments(latest4Amendments);
        dto.setBillPayingOfficer(
                poItem != null && poItem.getBillPayOffDesc() != null ? poItem.getBillPayOffDesc() : "");
        dto.setConsignee(poItem != null && poItem.getConsigneeDetail() != null ? poItem.getConsigneeDetail() : "");
        String purchaserDetail = poHeader != null && poHeader.getPurchaserDetail() != null
                ? poHeader.getPurchaserDetail()
                : "";
        if (purchaserDetail.contains("~")) {
            purchaserDetail = purchaserDetail.replaceAll("~\\d+~", "/")
                    .replace("~", "/")
                    .replaceAll("/+", "/")
                    .replaceAll("\\s+", " ")
                    .trim();
        }
        dto.setPurchasingAuthority(purchaserDetail);
        dto.setItemNo(itemSr);
        dto.setDescriptionOfStores(formattedDesc);
        dto.setQuantityOnOrder(qtyOnOrder);
        dto.setCumulativeQtyOfferedPreviously(prevOffered);
        dto.setQtyPrevPassed(prevPassed);
        dto.setQtyNowOffered(qtyNowOffered);
        dto.setQtyNowPassed(qtyNowPassed);
        dto.setQtyNowRejected(qtyNowRejected);
        dto.setQtyStillDue(qtyStillDue);
        dto.setUom(uom);
        dto.setQuantityNowPassedInWords(passedWordsTemplate);
        dto.setNoOfItemsChecked("ONE");
        String callDateStr = call.getCreatedAt() != null
                ? call.getCreatedAt().toLocalDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                : "";
        String desiredDateStr = call.getInspectionDate() != null
                ? call.getInspectionDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                : "";
        String fullCallDate = !callDateStr.isEmpty() && !desiredDateStr.isEmpty()
                ? callDateStr + ", Desired Date: " + desiredDateStr
                : (!callDateStr.isEmpty() ? callDateStr : desiredDateStr);
        dto.setDateOfCall(fullCallDate);
        dto.setNoOfVisits(visitsCount);
        dto.setDateOfInspection(datesString);
        dto.setTrRecDt("");
        dto.setReasonOfRejection(rejectionReasonTemplate);
        dto.setCaseNo(caseNo);

        // Fetch Approved QAP from rail_approved_qap
        String qapFormatted = "";
        try {
            String vName = poHeader != null ? extractVendorName(poHeader.getVendorDetails()) : "";
            List<com.sarthi.SRailPad.entity.plantDeclaration.ApprovedQAP> qapList = railApprovedQAPRepository
                    .findApprovedQapByAnyMatch(cleanVendorCode, rawPlantId, vName);

            if (qapList == null || qapList.isEmpty()) {
                qapList = railApprovedQAPRepository.findAll();
            }

            if (qapList != null && !qapList.isEmpty()) {
                com.sarthi.SRailPad.entity.plantDeclaration.ApprovedQAP qap = qapList.get(0);
                String qNo = qap.getQapNo() != null ? qap.getQapNo().trim() : "";
                if (!qNo.isEmpty() && !qNo.toUpperCase().contains("REV")) {
                    qNo = qNo + ", REV-01";
                }
                LocalDate effLocalDate = qap.getEffectiveDate();
                if (effLocalDate == null) {
                    effLocalDate = qap.getApprovalDate();
                }
                if (effLocalDate == null) {
                    effLocalDate = qap.getValidityDate();
                }
                if (effLocalDate == null && qap.getCreatedDate() != null) {
                    effLocalDate = qap.getCreatedDate().toLocalDate();
                }

                String effDate = (effLocalDate != null)
                        ? effLocalDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                        : "";

                if (!qNo.toUpperCase().contains("EFFECTIVE DATE")) {
                    if (!effDate.isEmpty()) {
                        qapFormatted = qNo + ", Effective Date: " + effDate;
                    } else {
                        qapFormatted = qNo;
                    }
                } else {
                    qapFormatted = qNo;
                }
            }
        } catch (Exception ignored) {
        }
        dto.setQapNo(qapFormatted);
        dto.setDrgNo(call.getDrawingNo() != null ? call.getDrawingNo() : "");

        // Material diversion details for the IC header / remark
        dto.setCallCategory(call.getCallCategory() != null ? call.getCallCategory() : "FRESH");
        dto.setSourceIcNo(call.getSourceIcNo());
        dto.setDiversionRequestNo(call.getDiversionRequestNo());
        if (divertedPassed && call.getDiversionRequestNo() != null) {
            railDiversionRequestRepository.findByRequestNo(call.getDiversionRequestNo()).ifPresent(r -> {
                dto.setDiversionType(r.getDiversionType() != null ? r.getDiversionType().name() : null);
                String letter = r.getRailwayPermissionNo() != null
                        ? " (railway permission " + r.getRailwayPermissionNo()
                          + (r.getRailwayPermissionDate() != null ? " dt " + r.getRailwayPermissionDate().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) : "")
                          + ")"
                        : "";
                dto.setDiversionNote("Material diverted from Source IC " + r.getSourceIcNo() + letter);
                if (r.getSourceIcNo() != null && dto.getQuantityNowPassedInWords() != null) {
                    dto.setQuantityNowPassedInWords(dto.getQuantityNowPassedInWords()
                            + " MATERIAL DIVERTED FROM SOURCE IC " + r.getSourceIcNo() + ".");
                }
            });
            java.util.LinkedHashSet<String> lots = new java.util.LinkedHashSet<>();
            for (Object[] l : railDiversionRequestRepository.findItemLotsByRequestNo(call.getDiversionRequestNo())) {
                String v = l[0] != null && !l[0].toString().isBlank() ? l[0].toString().trim()
                        : (l[1] != null ? l[1].toString().trim() : "");
                if (!v.isEmpty()) lots.add(v);
            }
            dto.setDivertedLotNo(lots.isEmpty() ? null : String.join(", ", lots));
        } else if ("DIVERTED".equalsIgnoreCase(call.getCallCategory()) && call.getSourceIcNo() != null) {
            dto.setDiversionNote("Raised on diverted IC " + call.getSourceIcNo());
        }

        return dto;
    }

    @Override
    public List<RailInspectionCall> getProcessCallsByTypeDrawingAndPlant(String railPadType, String drawingNo, String plantId) {
        return repository.findProcessCallsByTypeAndDrawingAndPlant(railPadType, drawingNo, plantId);
    }

    /*
            String plantId) {
        return repository.findProcessCallsByTypeAndDrawingAndPlant(railPadType, drawingNo, plantId);
    }

    private boolean isPoSrMatching(RailInspectionCall c, String targetPoSr) {
        if (targetPoSr == null || targetPoSr.isBlank()) {
            return true;
        }
        if (c == null) {
            return false;
        }
        String cSr = c.getPoSr();
        if ((cSr == null || cSr.isBlank()) && c.getPoNo() != null && c.getPoNo().contains("/")) {
            String[] parts = c.getPoNo().split("/");
            if (parts.length > 1) {
                cSr = parts[1].trim();
            }
        }
        if (cSr == null || cSr.isBlank()) {
            return false;
        }
        cSr = cSr.trim();
        String tSr = targetPoSr.trim();
        if (cSr.equalsIgnoreCase(tSr)) {
            return true;
        }
        try {
            return Integer.parseInt(cSr) == Integer.parseInt(tSr);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    */
    @Override
    public List<RailInspectionCall> getProcessCalls(String railPadType, String drawingNo, String plantId, String poNo,
            String poSr) {
        String cleanPoNo = (poNo != null && poNo.contains("/")) ? poNo.split("/")[0].trim()
                : (poNo != null ? poNo.trim() : null);
        String cleanPoSr = (poSr != null && !poSr.isBlank()) ? poSr.trim() : null;
        if (cleanPoSr == null && poNo != null && poNo.contains("/")) {
            String[] parts = poNo.split("/");
            if (parts.length > 1 && !parts[1].isBlank()) {
                cleanPoSr = parts[1].trim();
            }
        }

        // Only calls already sent to IBS are offered as process calls
        return filterSentToIbs(findProcessCallsAnyStatus(railPadType, drawingNo, plantId, cleanPoNo, cleanPoSr));
    }

    private static final String STATUS_SEND_CALL_TO_IBS = "SEND_CALL_TO_IBS";

    private static List<RailInspectionCall> filterSentToIbs(List<RailInspectionCall> calls) {
        if (calls == null) return new ArrayList<>();
        return calls.stream().filter(c -> STATUS_SEND_CALL_TO_IBS.equalsIgnoreCase(c.getStatus())).toList();
    }

    private List<RailInspectionCall> findProcessCallsAnyStatus(String railPadType, String drawingNo, String plantId,
            String cleanPoNo, String cleanPoSr) {
        if (cleanPoNo != null && !cleanPoNo.isEmpty()) {
            // Merge both sources: complete_details stores PO_NO as "PO/SR" or just "PO", so either lookup alone can miss calls
            java.util.Map<Long, RailInspectionCall> merged = new java.util.LinkedHashMap<>();
            List<RailInspectionCompleteDetails> completeDetails = railInspectionCompleteDetailsRepository
                    .findProcessCallsByPoNoAndSr(cleanPoNo, cleanPoSr != null ? cleanPoSr : "");
            if (completeDetails != null && !completeDetails.isEmpty()) {
                List<String> callNos = completeDetails.stream()
                        .map(RailInspectionCompleteDetails::getCallNo)
                        .filter(c -> c != null && c.toUpperCase().startsWith("RPP"))
                        .distinct()
                        .toList();

                if (!callNos.isEmpty()) {
                    List<RailInspectionCall> calls = repository.findByCallNoIn(callNos);
                    if (calls != null && !calls.isEmpty()) {
                        if (cleanPoSr != null && !cleanPoSr.isBlank()) {
                            final String targetSr = cleanPoSr;
                            calls = calls.stream().filter(c -> isPoSrMatching(c, targetSr)).toList();
                        }
                        // Only the selected rail pad type, plant and (if chosen) drawing
                        calls = calls.stream()
                                .filter(c -> sameText(c.getRailPadType(), railPadType))
                                .filter(c -> isBlankText(plantId) || samePlant(c.getPlantId(), plantId))
                                .filter(c -> isBlankText(drawingNo)
                                        || com.sarthi.SRailPad.util.RailPadDrawingNo.same(c.getDrawingNo(), drawingNo))
                                .toList();
                        calls.forEach(c -> merged.putIfAbsent(c.getId(), c));
                    }
                }
            }
            List<RailInspectionCall> fallbackCalls = repository.findProcessCalls(railPadType, drawingNo, plantId, cleanPoNo, cleanPoSr != null ? cleanPoSr : "");
            if ((fallbackCalls == null || fallbackCalls.isEmpty()) && cleanPoSr != null && !cleanPoSr.isBlank()) {
                try {
                    int srInt = Integer.parseInt(cleanPoSr);
                    String altSr = cleanPoSr.startsWith("0") ? String.valueOf(srInt) : String.format("%03d", srInt);
                    fallbackCalls = repository.findProcessCalls(railPadType, drawingNo, plantId, cleanPoNo, altSr);
                } catch (Exception ignored) {
                }
            }
            if (fallbackCalls != null && cleanPoSr != null && !cleanPoSr.isBlank()) {
                final String targetSr = cleanPoSr;
                fallbackCalls = fallbackCalls.stream().filter(c -> isPoSrMatching(c, targetSr)).toList();
            }
            if (fallbackCalls != null) {
                fallbackCalls.forEach(c -> merged.putIfAbsent(c.getId(), c));
            }
            return new ArrayList<>(merged.values());
        }
        return repository.findProcessCallsByTypeAndDrawingAndPlant(railPadType, drawingNo, plantId);
    }

    private boolean isPoSrMatching(RailInspectionCall c, String targetPoSr) {
        if (targetPoSr == null || targetPoSr.isBlank()) {
            return true;
        }
        if (c == null) {
            return false;
        }
        String cSr = c.getPoSr();
        if ((cSr == null || cSr.isBlank()) && c.getPoNo() != null && c.getPoNo().contains("/")) {
            String[] parts = c.getPoNo().split("/");
            if (parts.length > 1) {
                cSr = parts[1].trim();
            }
        }
        if (cSr == null || cSr.isBlank()) {
            return false;
        }
        cSr = cSr.trim();
        String tSr = targetPoSr.trim();
        if (cSr.equalsIgnoreCase(tSr)) {
            return true;
        }
        try {
            return Integer.parseInt(cSr) == Integer.parseInt(tSr);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isBlankText(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** Empty filter matches everything; otherwise case- and space-insensitive equality (e.g. "6.00mm NCRGRSP"). */
    private static boolean sameText(String value, String filter) {
        if (isBlankText(filter)) return true;
        if (value == null) return false;
        return value.replace(" ", "").equalsIgnoreCase(filter.replace(" ", ""));
    }

    /** Rail Pad plant ids appear with and without the leading ':' (":1007406/Mohali" = "1007406/Mohali"). */
    private static boolean samePlant(String value, String filter) {
        if (value == null) return false;
        return value.replace(":", "").trim().equalsIgnoreCase(filter.replace(":", "").trim());
    }

    /** A lot saved without a lot number cannot be inspected (IE screens key on it): fill blanks as LOT-1, LOT-2 … by position. */
    private static void defaultBlankLotNumbers(List<RailInspectionLot> lots) {
        if (lots == null) return;
        for (int i = 0; i < lots.size(); i++) {
            RailInspectionLot lot = lots.get(i);
            if (lot != null && (lot.getLotNo() == null || lot.getLotNo().isBlank())) {
                lot.setLotNo("LOT-" + (i + 1));
            }
        }
    }

    @Override
    @Transactional
    public RailInspectionCall modifyCall(com.sarthi.SRailPad.dto.RailCallModificationDto dto) {
        if (dto == null || dto.getCallNo() == null || dto.getCallNo().trim().isEmpty()) {
            throw new IllegalArgumentException("Call No is required for modification.");
        }

        RailInspectionCall call = repository.findByCallNo(dto.getCallNo())
                .orElseThrow(() -> new RuntimeException("Inspection call not found: " + dto.getCallNo()));

        String user = dto.getUpdatedBy() != null && !dto.getUpdatedBy().isBlank() ? dto.getUpdatedBy() : "Vendor";
        List<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCallAudit> auditList = new ArrayList<>();

        // 1. Check Type of Rail Pad
        if (dto.getRailPadType() != null && !dto.getRailPadType().trim().isEmpty() &&
                !dto.getRailPadType().trim()
                        .equalsIgnoreCase(call.getRailPadType() != null ? call.getRailPadType().trim() : "")) {
            auditList.add(createAuditObject(call.getCallNo(), "Type of Rail Pad", call.getRailPadType(),
                    dto.getRailPadType().trim(), user));
            call.setRailPadType(dto.getRailPadType().trim());
        }

        // 2. Fetch process details once (No N+1)
        com.sarthi.SRailPad.entity.inspectionCall.RailProcessCallDetails processDetails = processCallDetailsRepository
                .findByInspectionCall_CallNo(call.getCallNo()).orElse(null);

        String inputDrawingNo = (dto.getDrawingNo() != null && !dto.getDrawingNo().trim().isEmpty())
                ? dto.getDrawingNo().trim()
                : (dto.getNcrgrspType() != null && !dto.getNcrgrspType().trim().isEmpty() ? dto.getNcrgrspType().trim()
                        : null);

        String oldDrawingNo = processDetails != null && processDetails.getDrawingNo() != null
                ? processDetails.getDrawingNo()
                : call.getDrawingNo();
        if (inputDrawingNo != null
                && !inputDrawingNo.equalsIgnoreCase(oldDrawingNo != null ? oldDrawingNo.trim() : "")) {
            auditList.add(createAuditObject(call.getCallNo(), "Drawing No", oldDrawingNo, inputDrawingNo, user));
            call.setDrawingNo(inputDrawingNo);
            if (processDetails != null) {
                processDetails.setDrawingNo(inputDrawingNo);
            }
        }

        // Sets and Lots count
        if (dto.getNoOfSets() != null && dto.getNoOfSets() > 0) {
            call.setNoOfSets(dto.getNoOfSets());
        }
        if (dto.getNoOfLots() != null && dto.getNoOfLots() > 0) {
            call.setNoOfLots(dto.getNoOfLots());
        }

        // Process Certificate(s)
        String certNo = (dto.getProcessIcNo() != null && !dto.getProcessIcNo().isBlank())
                ? dto.getProcessIcNo().trim()
                : (dto.getProcessInspectionCertNo() != null ? dto.getProcessInspectionCertNo().trim() : "");
        if (!certNo.isBlank()) {
            call.setProcessIcNo(certNo);
        }

        // Validate: Decrease in call quantity should not be allowed
        int oldQtyVal = call.getTotalQty() != null ? call.getTotalQty() : (call.getOfferedQty() != null ? call.getOfferedQty() : 0);
        int newQtyVal = dto.getTotalQty() != null ? dto.getTotalQty() : 0;
        if (oldQtyVal > 0 && newQtyVal > 0 && newQtyVal < oldQtyVal) {
            throw new IllegalArgumentException("Modification not allowed: Call quantity cannot be decreased. Previous quantity: " 
                    + oldQtyVal + ", entered: " + newQtyVal);
        }
        if (dto.getNoOfSets() != null && call.getNoOfSets() != null && call.getNoOfSets() > 0 && dto.getNoOfSets() < call.getNoOfSets()) {
            throw new IllegalArgumentException("Modification not allowed: Number of sets cannot be decreased. Previous sets: " 
                    + call.getNoOfSets() + ", entered: " + dto.getNoOfSets());
        }

        // 3. Check Quantity Desired For Final Inspection
        if (dto.getTotalQty() != null && dto.getTotalQty() > 0 &&
                !dto.getTotalQty().equals(call.getTotalQty())) {
            String oldQty = call.getTotalQty() != null ? String.valueOf(call.getTotalQty()) : "0";
            String newQty = String.valueOf(dto.getTotalQty());
            auditList.add(
                    createAuditObject(call.getCallNo(), "Quantity Desired for Final Inspection", oldQty, newQty, user));
            call.setTotalQty(dto.getTotalQty());
            if (processDetails != null) {
                processDetails.setQtyDesiredForFinal(dto.getTotalQty());
            }
        }

        // 4. Check Approx. Date of Production Initiation / Desired Inspection Date
        if (dto.getInspectionDate() != null && !dto.getInspectionDate().trim().isEmpty()) {
            try {
                LocalDate newDate = LocalDate.parse(dto.getInspectionDate().trim());
                LocalDate oldDate = call.getInspectionDate();
                if (oldDate == null || !oldDate.equals(newDate)) {
                    String oldDateStr = oldDate != null ? oldDate.toString() : "N/A";
                    auditList.add(createAuditObject(call.getCallNo(), "Approx. Date of Production Initiation",
                            oldDateStr, newDate.toString(), user));
                    call.setInspectionDate(newDate);
                    if (processDetails != null) {
                        processDetails.setProductionInitiationDate(newDate);
                    }
                }
            } catch (Exception e) {
                throw new IllegalArgumentException("Invalid date format: " + dto.getInspectionDate());
            }
        }

        // 5. Update Lots and Batches if provided in modification
        if (dto.getLots() != null && !dto.getLots().isEmpty()) {
            validateLotBatchTotals(call.getCallType(), call.getRailPadType(), dto.getLots());
            defaultBlankLotNumbers(dto.getLots());
            if (call.getLots() != null) {
                call.getLots().clear();
            } else {
                call.setLots(new ArrayList<>());
            }
            for (RailInspectionLot lot : dto.getLots()) {
                lot.setInspectionCall(call);
                if (lot.getBatches() != null) {
                    for (RailInspectionBatch batch : lot.getBatches()) {
                        batch.setLot(lot);
                        if (batch.getQtyToUse() != null && batch.getQuantity() == null) {
                            batch.setQuantity(batch.getQtyToUse());
                        } else if (batch.getQuantity() != null && batch.getQtyToUse() == null) {
                            batch.setQtyToUse(batch.getQuantity());
                        }
                        if (batch.getAvailableQty() != null && batch.getQtyToUse() != null
                                && batch.getBalanceQty() == null) {
                            batch.setBalanceQty(Math.max(0, batch.getAvailableQty() - batch.getQtyToUse()));
                        }
                    }
                }
                call.getLots().add(lot);
            }
            call.setNoOfLots(dto.getLots().size());
        }

        if (processDetails != null) {
            processCallDetailsRepository.save(processDetails);
        }

        if (dto.getRemarks() != null && !dto.getRemarks().isBlank()) {
            call.setRemarks(dto.getRemarks().trim());
        }

        // Update workflow transition record if exists
        try {
            RailWorkflowTransaction targetWf = railWorkflowTransactionRepository
                    .findFirstByRequestIdOrderByWorkflowTransitionIdDesc(call.getCallNo());
            if (targetWf != null) {
                String modRemark = (dto.getRemarks() != null && !dto.getRemarks().isBlank())
                        ? dto.getRemarks().trim()
                        : ("Modified by " + user);
                targetWf.setRemarks(modRemark);
                targetWf.setUpdatedDate(java.time.LocalDateTime.now());
                railWorkflowTransactionRepository.save(targetWf);
            }
        } catch (Exception ignored) {
        }

        // Batch save audit entries safely if table exists
        if (!auditList.isEmpty()) {
            try {
                railInspectionCallAuditRepository.saveAll(auditList);
            } catch (Exception ignored) {
            }
        }

        RailInspectionCall savedCall = repository.save(call);
        enrichCallData(savedCall);
        return savedCall;
    }

    private com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCallAudit createAuditObject(String callNo,
            String fieldName, String oldValue, String newValue, String user) {
        com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCallAudit audit = new com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCallAudit();
        audit.setCallNo(callNo);
        audit.setFieldName(fieldName);
        audit.setOldValue(oldValue != null ? oldValue : "N/A");
        audit.setNewValue(newValue != null ? newValue : "N/A");
        audit.setCreatedBy(user);
        audit.setUpdatedBy(user);
        return audit;
    }

    @Override
    @Transactional
    public String withdrawCall(com.sarthi.SRailPad.dto.RailWithdrawRequestDto dto) {
        String rawCallNo = (dto.getCallNo() != null && !dto.getCallNo().isBlank())
                ? dto.getCallNo()
                : (dto.getRequestId() != null ? dto.getRequestId() : "");
        if (rawCallNo.isBlank()) {
            throw new IllegalArgumentException("Call No / RequestId is required for withdrawal.");
        }

        String callNo = rawCallNo.trim();
        RailInspectionCall call = repository.findByCallNo(callNo)
                .orElseThrow(() -> new RuntimeException("Inspection call not found: " + callNo));

        // Material diversion: give the withdrawn DIVERTED call's reserved qty back to the diverted IC
        if ("DIVERTED".equalsIgnoreCase(call.getCallCategory())) {
            railDiversionService.releaseForCall(callNo);
        }

        String withdrawnBy = dto.getWithdrawnBy() != null && !dto.getWithdrawnBy().isBlank()
                ? dto.getWithdrawnBy().trim()
                : (dto.getActionBy() != null && !dto.getActionBy().isBlank() ? dto.getActionBy().trim()
                        : (call.getVendorCode() != null ? call.getVendorCode() : "Vendor"));
        String remarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";

        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        mapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        mapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        boolean isProcess = "PROCESS".equalsIgnoreCase(call.getCallType()) || callNo.startsWith("RPP-");

        if (isProcess) {
            com.sarthi.SRailPad.entity.inspectionCall.RailProcessCallDetails details = processCallDetailsRepository
                    .findByInspectionCall_CallNo(callNo).orElse(null);

            com.sarthi.SRailPad.entity.inspectionCall.RailWithdrawnProcessCall archivedProcess = new com.sarthi.SRailPad.entity.inspectionCall.RailWithdrawnProcessCall();

            archivedProcess.setCallNo(call.getCallNo());
            archivedProcess.setPoNo(call.getPoNo());
            archivedProcess.setPoSr(call.getPoSr());
            archivedProcess.setVendorCode(call.getVendorCode());
            archivedProcess.setPlantId(call.getPlantId());
            archivedProcess.setRailPadType(call.getRailPadType());
            archivedProcess.setDrawingNo(
                    details != null && details.getDrawingNo() != null ? details.getDrawingNo() : call.getDrawingNo());

            if (details != null) {
                archivedProcess.setUom(details.getUom());
                archivedProcess.setQtyOnOrder(details.getQtyOnOrder());
                archivedProcess.setQtyAcceptedTillNow(details.getQtyAcceptedTillNow());
                archivedProcess.setQtyDesiredForFinal(details.getQtyDesiredForFinal());
                archivedProcess.setQtyDue(details.getQtyDue());
                archivedProcess.setProductionInitiationDate(details.getProductionInitiationDate());
            }

            archivedProcess.setWithdrawnBy(withdrawnBy);
            archivedProcess.setWithdrawnRemarks(remarks);
            archivedProcess.setWithdrawnAt(java.time.LocalDateTime.now());

            String jsonStr = "{}";
            try {
                jsonStr = mapper.writeValueAsString(call);
            } catch (Exception ignored) {
            }
            archivedProcess.setOriginalDataJson(jsonStr);

            // Use JdbcTemplate for optional archival to prevent JPA transaction poisoning
            // if table is missing
            try {
                jdbcTemplate.update(
                        "INSERT INTO rail_withdrawn_process_calls " +
                                "(call_no, po_no, po_sr, vendor_code, plant_id, rail_pad_type, drawing_no, uom, qty_on_order, qty_accepted_till_now, qty_desired_for_final, qty_due, production_initiation_date, withdrawn_by, withdrawn_remarks, withdrawn_at, original_data_json) "
                                +
                                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        archivedProcess.getCallNo(), archivedProcess.getPoNo(), archivedProcess.getPoSr(),
                        archivedProcess.getVendorCode(),
                        archivedProcess.getPlantId(), archivedProcess.getRailPadType(), archivedProcess.getDrawingNo(),
                        archivedProcess.getUom(),
                        archivedProcess.getQtyOnOrder(), archivedProcess.getQtyAcceptedTillNow(),
                        archivedProcess.getQtyDesiredForFinal(), archivedProcess.getQtyDue(),
                        archivedProcess.getProductionInitiationDate(), archivedProcess.getWithdrawnBy(),
                        archivedProcess.getWithdrawnRemarks(),
                        archivedProcess.getWithdrawnAt(), archivedProcess.getOriginalDataJson());
            } catch (Exception e) {
                try {
                    railWithdrawnProcessCallRepository.save(archivedProcess);
                } catch (Exception ignored) {
                }
            }

            // Delete child process details
            if (details != null) {
                try {
                    processCallDetailsRepository.delete(details);
                } catch (Exception e) {
                    try {
                        jdbcTemplate.update("DELETE FROM rail_process_call_details WHERE id = ?", details.getId());
                    } catch (Exception ignored) {
                    }
                }
            }
        } else {
            com.sarthi.SRailPad.entity.inspectionCall.RailWithdrawnFinalCall archivedFinal = new com.sarthi.SRailPad.entity.inspectionCall.RailWithdrawnFinalCall();

            archivedFinal.setCallNo(call.getCallNo());
            archivedFinal.setPoNo(call.getPoNo());
            archivedFinal.setPoSr(call.getPoSr());
            archivedFinal.setVendorCode(call.getVendorCode());
            archivedFinal.setPlantId(call.getPlantId());
            archivedFinal.setRailPadType(call.getRailPadType());
            archivedFinal.setDrawingNo(call.getDrawingNo());
            archivedFinal.setTotalQty(call.getTotalQty());
            archivedFinal.setNoOfLots(call.getNoOfLots());
            archivedFinal.setInspectionDate(call.getInspectionDate());
            archivedFinal.setProcessIcNo(call.getProcessIcNo());
            archivedFinal.setWithdrawnBy(withdrawnBy);
            archivedFinal.setWithdrawnRemarks(remarks);
            archivedFinal.setWithdrawnAt(java.time.LocalDateTime.now());

            List<String> bList = new ArrayList<>();
            List<String> dList = new ArrayList<>();
            if (call.getLots() != null) {
                for (RailInspectionLot lot : call.getLots()) {
                    if (lot.getBatches() != null) {
                        for (RailInspectionBatch b : lot.getBatches()) {
                            if (b.getBatchNo() != null && !b.getBatchNo().isBlank()) {
                                bList.add(b.getBatchNo().trim());
                            }
                            if (b.getDrawingNo() != null && !b.getDrawingNo().isBlank()) {
                                dList.add(b.getDrawingNo().trim());
                            }
                        }
                    }
                }
            }

            archivedFinal.setBatchNumbers(bList.stream().distinct().collect(Collectors.joining(", ")));
            archivedFinal.setSubDrawingNo(dList.stream().distinct().collect(Collectors.joining(", ")));

            String lotsJson = null;
            String origJson = "{}";
            try {
                if (call.getLots() != null) {
                    lotsJson = mapper.writeValueAsString(call.getLots());
                }
                origJson = mapper.writeValueAsString(call);
            } catch (Exception ignored) {
            }
            archivedFinal.setLotsAndBatchesJson(lotsJson);
            archivedFinal.setOriginalDataJson(origJson);

            // Use JdbcTemplate for optional archival to prevent JPA transaction poisoning
            // if table is missing
            try {
                jdbcTemplate.update(
                        "INSERT INTO rail_withdrawn_final_calls " +
                                "(call_no, po_no, po_sr, vendor_code, plant_id, rail_pad_type, drawing_no, total_qty, no_of_lots, inspection_date, process_ic_no, withdrawn_by, withdrawn_remarks, withdrawn_at, batch_numbers, sub_drawing_no, lots_and_batches_json, original_data_json) "
                                +
                                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        archivedFinal.getCallNo(), archivedFinal.getPoNo(), archivedFinal.getPoSr(),
                        archivedFinal.getVendorCode(),
                        archivedFinal.getPlantId(), archivedFinal.getRailPadType(), archivedFinal.getDrawingNo(),
                        archivedFinal.getTotalQty(),
                        archivedFinal.getNoOfLots(), archivedFinal.getInspectionDate(), archivedFinal.getProcessIcNo(),
                        archivedFinal.getWithdrawnBy(),
                        archivedFinal.getWithdrawnRemarks(), archivedFinal.getWithdrawnAt(),
                        archivedFinal.getBatchNumbers(), archivedFinal.getSubDrawingNo(),
                        archivedFinal.getLotsAndBatchesJson(), archivedFinal.getOriginalDataJson());
            } catch (Exception e) {
                try {
                    railWithdrawnFinalCallRepository.save(archivedFinal);
                } catch (Exception ignored) {
                }
            }

            // Reset batch quantities safely
            if (call.getLots() != null) {
                for (RailInspectionLot lot : call.getLots()) {
                    if (lot.getBatches() != null) {
                        for (RailInspectionBatch b : lot.getBatches()) {
                            b.setQtyToUse(0);
                            b.setQuantity(0);
                            b.setBalanceQty(0);
                            try {
                                railInspectionBatchRepository.save(b);
                            } catch (Exception ignored) {
                            }
                        }
                    }
                }
            }
            try {
                jdbcTemplate.update(
                        "UPDATE rail_inspection_batch b " +
                                "JOIN rail_inspection_lot l ON b.lot_id = l.id " +
                                "JOIN rail_inspection_call c ON l.inspection_call_id = c.id " +
                                "SET b.qty_to_use = 0, b.quantity = 0, b.balance_qty = 0 " +
                                "WHERE c.call_no = ?",
                        callNo);
            } catch (Exception ignored) {
            }
        }

        // Update workflow transition to WITHDRAW status (preserve transaction record)
        RailWorkflowTransaction targetWf = null;
        if (dto.getWorkflowTransitionId() != null) {
            targetWf = railWorkflowTransactionRepository.findById(dto.getWorkflowTransitionId().intValue())
                    .orElse(null);
        }
        if (targetWf == null) {
            targetWf = railWorkflowTransactionRepository.findFirstByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
        }

        if (targetWf != null) {
            targetWf.setStatus("WITHDRAW");
            targetWf.setAction("WITHDRAW");
            targetWf.setJobStatus("WITHDRAW");
            targetWf.setRemarks(remarks);
            targetWf.setNextRole(null);
            targetWf.setUpdatedDate(java.time.LocalDateTime.now());
            if (dto.getActionBy() != null) {
                try {
                    targetWf.setModifiedBy(Long.parseLong(dto.getActionBy().trim()));
                } catch (Exception ignored) {
                }
            }
            try {
                railWorkflowTransactionRepository.save(targetWf);
            } catch (Exception e) {
                try {
                    jdbcTemplate.update(
                            "UPDATE rail_workflow_transaction SET status='WITHDRAW', action='WITHDRAW', job_status='WITHDRAW', remarks=?, updated_date=NOW() WHERE workflow_transition_id=?",
                            remarks, targetWf.getWorkflowTransitionId());
                } catch (Exception ignored) {
                }
            }
        } else {
            RailWorkflowTransaction newWf = new RailWorkflowTransaction();
            newWf.setRequestId(callNo);
            newWf.setStatus("WITHDRAW");
            newWf.setAction("WITHDRAW");
            newWf.setJobStatus("WITHDRAW");
            newWf.setRemarks(remarks);
            newWf.setVendorCode(call.getVendorCode());
            newWf.setPlantId(call.getPlantId());
            newWf.setCreatedDate(java.time.LocalDateTime.now());
            newWf.setUpdatedDate(java.time.LocalDateTime.now());
            if (dto.getActionBy() != null) {
                try {
                    newWf.setModifiedBy(Long.parseLong(dto.getActionBy().trim()));
                } catch (Exception ignored) {
                }
            }
            try {
                railWorkflowTransactionRepository.save(newWf);
            } catch (Exception e) {
                try {
                    jdbcTemplate.update(
                            "INSERT INTO rail_workflow_transaction (request_id, status, action, job_status, remarks, vendor_code, plant_id, created_date, updated_date) VALUES (?, 'WITHDRAW', 'WITHDRAW', 'WITHDRAW', ?, ?, ?, NOW(), NOW())",
                            callNo, remarks, call.getVendorCode(), call.getPlantId());
                } catch (Exception ignored) {
                }
            }
        }

        // Delete audit records using JdbcTemplate to prevent JPA transaction poisoning
        // if table missing
        try {
            jdbcTemplate.update("DELETE FROM rail_inspection_call_audit WHERE call_no = ?", callNo);
        } catch (Exception ignored) {
        }

        // Update main call record status to WITHDRAW so it reflects in Completed Calls
        call.setStatus("WITHDRAW");
        repository.save(call);

        return "Call " + callNo + " successfully withdrawn and archived.";
    }
}
