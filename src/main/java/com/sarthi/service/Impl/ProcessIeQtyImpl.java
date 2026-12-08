package com.sarthi.service.Impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.dto.InspectionQtySummaryResponse;
import com.sarthi.dto.InspectionQtySummaryView;
import com.sarthi.dto.TotalManufaturedQtyOfPoDto;
import com.sarthi.entity.RmHeatFinalResult;
import com.sarthi.entity.rawmaterial.InspectionCall;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.repository.ProcessIeQtyRepository;
import com.sarthi.repository.RmHeatFinalResultRepository;
import com.sarthi.entity.processmaterial.ProcessInspectionDetails;
import com.sarthi.repository.processmaterial.ProcessInspectionDetailsRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.service.ProcessIeQtyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ProcessIeQtyImpl implements ProcessIeQtyService {

        @Autowired
        private ProcessIeQtyRepository processIeQtyRepository;
        @Autowired
        private InspectionCallRepository inspectionCallRepository;
        @Autowired
        private ProcessInspectionDetailsRepository processInspectionDetailsRepository;
        @Autowired
        private RmHeatFinalResultRepository rmHeatFinalResultRepository;
        @Autowired
        private com.sarthi.repository.processmaterial.ProcessLineFinalResultRepository processLineFinalResultRepository;

        // @Override
        // public InspectionQtySummaryResponse getQtySummary(String requestId) {
        //
        // InspectionQtySummaryView view =
        // processIeQtyRepository.getQtySummaryByRequestId(requestId);
        //
        // if (view == null) {
        // return new InspectionQtySummaryResponse(0, 0, 0);
        // }
        //
        // return new InspectionQtySummaryResponse(
        // view.getAcceptedQty(),
        // view.getTotalOfferedQty(),
        // view.getTotalManufactureQty()
        // );
        // }
        /*
         * @Override
         * public InspectionQtySummaryResponse getQtySummary(String requestId) {
         * 
         * 
         * boolean hasProcessQty =
         * processIeQtyRepository.existsByRequestId(requestId);
         * 
         * 
         * if (hasProcessQty) {
         * InspectionCall ic =
         * inspectionCallRepository
         * .findByIcNumber(requestId)
         * .orElseThrow(() -> new BusinessException(
         * new ErrorDetails(
         * AppConstant.ERROR_CODE_RESOURCE,
         * AppConstant.ERROR_TYPE_CODE_RESOURCE,
         * AppConstant.ERROR_TYPE_VALIDATION,
         * "Invalid Inspection Call: " + requestId
         * )
         * ));
         * 
         * 
         * Integer totalOfferedQty =
         * processInspectionDetailsRepository
         * .sumOfferedQtyByIcId(ic.getId());
         * 
         * // InspectionQtySummaryView view =
         * // processIeQtyRepository.getQtySummaryByRequestId(requestId);
         * 
         * List<InspectionQtySummaryView> list =
         * processIeQtyRepository.getLotWiseQtySummary(requestId);
         * 
         * 
         * // if (view == null) {
         * // return new InspectionQtySummaryResponse(0, 0, 0, 0);
         * // }
         * 
         * return new InspectionQtySummaryResponse(
         * view.getAcceptedQty(),
         * totalOfferedQty,
         * view.getTotalManufactureQty(),
         * view.getTotalRejectedQty()
         * );
         * }
         * 
         * 
         * InspectionCall ic =
         * inspectionCallRepository
         * .findByIcNumber(requestId)
         * .orElseThrow(() -> new BusinessException(
         * new ErrorDetails(
         * AppConstant.ERROR_CODE_RESOURCE,
         * AppConstant.ERROR_TYPE_CODE_RESOURCE,
         * AppConstant.ERROR_TYPE_VALIDATION,
         * "Invalid Inspection Call: " + requestId
         * )
         * ));
         * 
         * 
         * Integer totalOfferedQty =
         * processInspectionDetailsRepository
         * .sumOfferedQtyByIcId(ic.getId());
         * System.out.print("totsl"+totalOfferedQty);
         * 
         * 
         * return new InspectionQtySummaryResponse(
         * 0, // acceptedQty
         * totalOfferedQty, // offeredQty from lots
         * 0 , // manufactureQty,
         * 0
         * );
         * }
         */
        @Override
        public List<InspectionQtySummaryResponse> getQtySummary(String requestId) {

                InspectionCall ic = inspectionCallRepository
                                .findByIcNumber(requestId)
                                .orElseThrow(() -> new BusinessException(
                                                new ErrorDetails(
                                                                AppConstant.ERROR_CODE_RESOURCE,
                                                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                                                AppConstant.ERROR_TYPE_VALIDATION,
                                                                "Invalid Inspection Call: " + requestId)));

                Integer offeredQty = processInspectionDetailsRepository
                                .sumOfferedQtyByIcId(ic.getId());

                // Strictly fetch lot-wise summary from process_line_final_result:
                // manufactured = shearingManufactured, rejected = totalRejected, accepted = shearingManufactured - totalRejected
                List<InspectionQtySummaryView> list = processLineFinalResultRepository
                                .getLotWiseQtySummaryFromFinalResult(requestId);

                // If no records exist in process_line_final_result → return offeredQty only
                if (list == null || list.isEmpty()) {
                        return List.of(
                                        new InspectionQtySummaryResponse(
                                                        null, // lotNumber
                                                        offeredQty, // offeredQty
                                                        null, // acceptedQty
                                                        null, // manufacturedQty
                                                        null  // rejectedQty
                                        ));
                }

                // Process qty exists → lot-wise list
                return list.stream()
                                .map(v -> {
                                        Integer lotOffered = (v.getOfferedQty() != null && v.getOfferedQty() > 0)
                                                        ? v.getOfferedQty()
                                                        : offeredQty;
                                        return new InspectionQtySummaryResponse(
                                                        v.getLotNumber(),
                                                        lotOffered,
                                                        v.getAcceptedQty(),
                                                        v.getManufacturedQty(),
                                                        v.getRejectedQty());
                                })
                                .toList();
        }

        @Override
        public String getpoNumberByCallNo(String requestId) {

                InspectionCall ic = inspectionCallRepository
                                .findByIcNumber(requestId)
                                .orElseThrow(() -> new BusinessException(
                                                new ErrorDetails(
                                                                AppConstant.ERROR_CODE_RESOURCE,
                                                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                                                AppConstant.ERROR_TYPE_VALIDATION,
                                                                "Invalid Inspection Call: " + requestId)));
                String input = ic.getPoSerialNo();
                String result = input.substring(input.lastIndexOf("/") + 1);

                return result;
        }

        @Override
        public TotalManufaturedQtyOfPoDto getTotalManufaturedQtyPo(String heatNo, String poSerialNo) {
                return getTotalManufaturedQtyPo(heatNo, poSerialNo, null, null);
        }

        @Override
        public TotalManufaturedQtyOfPoDto getTotalManufaturedQtyPo(String heatNo, String poSerialNo, String callNo) {
                return getTotalManufaturedQtyPo(heatNo, poSerialNo, callNo, null);
        }

        @Override
        public TotalManufaturedQtyOfPoDto getTotalManufaturedQtyPo(String heatNo, String poSerialNo, String callNo, String vendorCode) {
                String lookupCallNo = (callNo != null && !callNo.isBlank()) ? callNo.trim() : null;

                // If callNo was not passed explicitly, check if poSerialNo is an inspection call number
                if (lookupCallNo == null && poSerialNo != null) {
                        if (poSerialNo.startsWith("E") || poSerialNo.startsWith("W/") || poSerialNo.startsWith("N/") 
                                        || poSerialNo.startsWith("S/") || poSerialNo.startsWith("C/") || (poSerialNo.contains("-") && poSerialNo.contains("/"))) {
                                lookupCallNo = poSerialNo.trim();
                        }
                }

                String cleanCallPattern = lookupCallNo != null ? lookupCallNo.trim() : "";
                if (cleanCallPattern.contains("/")) {
                        String[] parts = cleanCallPattern.split("/");
                        for (String part : parts) {
                                if (part.contains("-")) {
                                        cleanCallPattern = part.trim();
                                        break;
                                }
                        }
                }

                // 1. Gather candidates for RM IC and Process IC strictly for this call
                List<String> rmCallCandidates = new java.util.ArrayList<>();
                List<String> processCallNos = new java.util.ArrayList<>();

                InspectionCall ic = null;
                if (lookupCallNo != null) {
                        ic = inspectionCallRepository.findByIcNumber(lookupCallNo).orElse(null);
                        if (ic == null && lookupCallNo.contains("/")) {
                                String[] parts = lookupCallNo.split("/");
                                for (String part : parts) {
                                        if (part.contains("-")) {
                                                ic = inspectionCallRepository.findByIcNumber(part.trim()).orElse(null);
                                                if (ic != null) break;
                                        }
                                }
                        }
                        if (ic == null && !cleanCallPattern.isBlank()) {
                                List<InspectionCall> matchingCalls = inspectionCallRepository.findByIcNumberContaining(cleanCallPattern);
                                if (matchingCalls != null && !matchingCalls.isEmpty()) {
                                        ic = matchingCalls.get(0);
                                }
                        }
                }

                Long rmIcId = ic != null ? ic.getId() : null;

                if (ic != null && "Process".equalsIgnoreCase(ic.getTypeOfCall())) {
                        // Current call is a Process Inspection Call
                        processCallNos.add(ic.getIcNumber());
                        List<ProcessInspectionDetails> pids = processInspectionDetailsRepository.findByIcId(ic.getId());
                        if (pids != null) {
                                for (ProcessInspectionDetails pid : pids) {
                                        if (pid.getRmIcNumber() != null && !pid.getRmIcNumber().isBlank()) {
                                                String rmIc = pid.getRmIcNumber().trim();
                                                if (!rmCallCandidates.contains(rmIc)) {
                                                        rmCallCandidates.add(rmIc);
                                                }
                                                // RM IC is stored as certificate no. ("N/ER-1022260003/HIRDE"); RM results use the
                                                // call no. ("ER-1022260003"), so add that part too (same as the RM-call branch below)
                                                for (String part : rmIc.split("/")) {
                                                        if (part.contains("-") && !rmCallCandidates.contains(part.trim())) {
                                                                rmCallCandidates.add(part.trim());
                                                        }
                                                }
                                        }
                                        if (pid.getRmIcId() != null) {
                                                rmIcId = pid.getRmIcId();
                                        }
                                }
                        }
                        if (!rmCallCandidates.isEmpty() || rmIcId != null) {
                                List<String> siblingCalls = processInspectionDetailsRepository.findProcessCallNumbersByRmIc(rmIcId, rmCallCandidates, cleanCallPattern);
                                if (siblingCalls != null) {
                                        for (String sc : siblingCalls) {
                                                if (!processCallNos.contains(sc)) processCallNos.add(sc);
                                        }
                                }
                        }
                } else {
                        // Lookup call is an RM IC directly or unclassified
                        if (lookupCallNo != null) {
                                rmCallCandidates.add(lookupCallNo);
                                if (lookupCallNo.contains("/")) {
                                        String[] parts = lookupCallNo.split("/");
                                        for (String part : parts) {
                                                if (part.contains("-") && !rmCallCandidates.contains(part.trim())) {
                                                        rmCallCandidates.add(part.trim());
                                                }
                                        }
                                }
                        }
                        if (ic != null && ic.getIcNumber() != null && !rmCallCandidates.contains(ic.getIcNumber())) {
                                rmCallCandidates.add(ic.getIcNumber());
                        }

                        List<String> linkedCalls = processInspectionDetailsRepository.findProcessCallNumbersByRmIc(rmIcId, rmCallCandidates, cleanCallPattern);
                        if (linkedCalls != null) {
                                for (String lc : linkedCalls) {
                                        if (!processCallNos.contains(lc)) processCallNos.add(lc);
                                }
                        }
                }

                // 2. Fetch RM accepted weights strictly from the specific RM IC
                BigDecimal rmAcceptedQty = BigDecimal.ZERO;
                BigDecimal weightAcceptedMt = BigDecimal.ZERO;
                String sealingType = null;
                String steelStampNumber = null;
                String hologramDetails = null;

                if (!rmCallCandidates.isEmpty() || !cleanCallPattern.isBlank()) {
                        List<RmHeatFinalResult> exactRmResults = !rmCallCandidates.isEmpty()
                                        ? rmHeatFinalResultRepository.findByInspectionCallNoInAndHeatNo(rmCallCandidates, heatNo)
                                        : new java.util.ArrayList<>();
                        if (exactRmResults.isEmpty() && !cleanCallPattern.isBlank()) {
                                exactRmResults = rmHeatFinalResultRepository.findByInspectionCallNoContainingAndHeatNo(cleanCallPattern, heatNo);
                        }
                        if (!exactRmResults.isEmpty()) {
                                RmHeatFinalResult exactResult = exactRmResults.get(0);
                                weightAcceptedMt = exactResult.getWeightAcceptedMt() != null ? exactResult.getWeightAcceptedMt() : BigDecimal.ZERO;
                                rmAcceptedQty = exactResult.getAcceptedQtyMt() != null ? exactResult.getAcceptedQtyMt() : BigDecimal.ZERO;
                                if (rmAcceptedQty.compareTo(BigDecimal.ZERO) == 0 && weightAcceptedMt.compareTo(BigDecimal.ZERO) > 0) {
                                        rmAcceptedQty = weightAcceptedMt.multiply(new BigDecimal("1000")).divide(new BigDecimal("1.14"), 0, java.math.RoundingMode.HALF_UP);
                                }
                                sealingType = exactResult.getSealingType();
                                steelStampNumber = exactResult.getSteelStampNumber();
                                hologramDetails = exactResult.getHologramDetails();
                                String icLookup = !rmCallCandidates.isEmpty() ? rmCallCandidates.get(0) : cleanCallPattern;
                                if (icLookup != null && !icLookup.isBlank() && ercDiversionItemRepository != null) {
                                        BigDecimal divSum = ercDiversionItemRepository.sumDivertedQuantityForSource(icLookup, heatNo, null, null);
                                        if (divSum != null && divSum.compareTo(BigDecimal.ZERO) > 0) {
                                                weightAcceptedMt = weightAcceptedMt.subtract(divSum);
                                                if (weightAcceptedMt.compareTo(BigDecimal.ZERO) < 0) weightAcceptedMt = BigDecimal.ZERO;
                                                rmAcceptedQty = weightAcceptedMt.multiply(new BigDecimal("1000")).divide(new BigDecimal("1.14"), 0, java.math.RoundingMode.HALF_UP);
                                        }
                                }
                        }
                }

                // 3. Process quantities strictly from process_line_final_result for this call's process ICs
                TotalManufaturedQtyOfPoDto dto = new TotalManufaturedQtyOfPoDto();
                if (!processCallNos.isEmpty()) {
                        List<Object[]> procRows = processLineFinalResultRepository.sumProcessQtyByCallNosAndHeatNo(processCallNos, heatNo);
                        if (procRows != null && !procRows.isEmpty() && procRows.get(0) != null) {
                                Object[] r = procRows.get(0);
                                long mfg = r[0] != null ? ((Number) r[0]).longValue() : 0L;
                                long rej = r[1] != null ? ((Number) r[1]).longValue() : 0L;
                                long acc = r[2] != null ? ((Number) r[2]).longValue() : 0L;
                                dto.setManufaturedQty(BigDecimal.valueOf(mfg));
                                dto.setRejectedQty(BigDecimal.valueOf(rej));
                                dto.setAcceptedQty(BigDecimal.valueOf(acc));
                        }
                }

                // 4. Offered Earlier strictly for this RM IC
                Integer offeredEarlier = 0;
                if (!rmCallCandidates.isEmpty() || rmIcId != null || !cleanCallPattern.isBlank()) {
                        offeredEarlier = processInspectionDetailsRepository.sumOfferedQtyByRmIcAndHeatNo(rmIcId, rmCallCandidates, cleanCallPattern, heatNo);
                }

                dto.setRmAcceptedQty(rmAcceptedQty);
                dto.setHeatNo(heatNo);
                dto.setWeightAcceptedMt(weightAcceptedMt);
                dto.setOfferedEarlier(offeredEarlier != null ? offeredEarlier : 0);

                if (sealingType != null) dto.setSealingType(sealingType);
                if (steelStampNumber != null) dto.setSteelStampNumber(steelStampNumber);
                if (hologramDetails != null) dto.setHologramDetails(hologramDetails);

                return dto;
        }

        @Autowired(required = false)
        private com.sarthi.repository.ercdiversion.ErcDiversionItemRepository ercDiversionItemRepository;

        @Override
        public int getAcceptedQtyForLot(String requestId, String lotNumber, String heatNo) {
                if (lotNumber == null || lotNumber.isBlank()) {
                        return 0;
                }
                // Strictly follow Process IC logic: calculate accepted quantity from process_line_final_result (single query, no N+1, no fallbacks)
                Integer procAccepted = processLineFinalResultRepository
                                .sumAcceptedQtyByCallNoAndLotNumberAndHeatNo(requestId, lotNumber, heatNo);
                if (procAccepted != null && procAccepted > 0) {
                        return procAccepted;
                }

                // Diverted call fallback: Check erc_material_diversion_item for diverted lots/heats
                if (requestId != null && !requestId.isBlank()) {
                        String cleanReqId = requestId.trim();
                        if (cleanReqId.matches("^[A-Z]/.*")) {
                                String[] parts = cleanReqId.split("/");
                                if (parts.length >= 2) {
                                        cleanReqId = parts[1];
                                }
                        }
                        if (ercDiversionItemRepository != null) {
                                try {
                                        BigDecimal divQty = ercDiversionItemRepository
                                                        .sumDivertedQuantityByTargetCallNoAndLotAndHeat(cleanReqId, lotNumber.trim(), heatNo != null ? heatNo.trim() : null);
                                        if (divQty != null && divQty.compareTo(BigDecimal.ZERO) > 0) {
                                                return divQty.intValue();
                                        }
                                } catch (Exception ignored) {}
                        }

                        // Also check source IC if inspection call has source_ic_no
                        try {
                                java.util.Optional<InspectionCall> callOpt = inspectionCallRepository.findByIcNumber(cleanReqId);
                                if (callOpt.isPresent() && callOpt.get().getSourceIcNo() != null && !callOpt.get().getSourceIcNo().isBlank()) {
                                        String srcIc = callOpt.get().getSourceIcNo().trim();
                                        String[] parts = srcIc.split("/");
                                        String srcCall = parts.length >= 2 ? parts[1] : srcIc;
                                        Integer srcAccepted = processLineFinalResultRepository
                                                        .sumAcceptedQtyByCallNoAndLotNumberAndHeatNo(srcCall, lotNumber, heatNo);
                                        if (srcAccepted != null && srcAccepted > 0) {
                                                return srcAccepted;
                                        }
                                }
                        } catch (Exception ignored) {}
                }

                return 0;
        }

}
