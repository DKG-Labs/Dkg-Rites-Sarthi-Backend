package com.sarthi.service.Impl;

import com.sarthi.dto.PoInspection2ndLevelSerialStatusDto;

import com.sarthi.dto.QuenchingDefectsDto;

import com.sarthi.dto.TemperingDefectsDto;

import com.sarthi.dto.reports.DashboardSummaryDto;

import com.sarthi.dto.reports.InspectionCallStatusDto;

import com.sarthi.dto.reports.*;

import com.sarthi.dto.summaryDtos.*;

import com.sarthi.entity.*;

import com.sarthi.entity.processmaterial.*;

import com.sarthi.entity.rawmaterial.InspectionCall;

import com.sarthi.repository.*;

import com.sarthi.repository.finalmaterial.FinalCumulativeResultsRepository;

import com.sarthi.repository.finalmaterial.FinalInspectionLotDetailsRepository;

import com.sarthi.repository.finalmaterial.FinalInspectionLotResultsRepository;

import com.sarthi.repository.processmaterial.*;

import com.sarthi.repository.rawmaterial.InspectionCallRepository;

import com.sarthi.SRailPad.repository.RailWorkflowTransactionRepository;
import com.sarthi.Sleeper.repository.SleeperWorkflowRepository;
import com.sarthi.Sleeper.entity.SleeperWorkflowTransaction;
import com.sarthi.SRailPad.repository.RailVendorPlantsRepository;
import com.sarthi.SRailPad.repository.RailPadPincodePoIMappingRepository;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionLotRepository;

import com.sarthi.SRailPad.repository.ieVerification.RailIEProductionVerificationRepository;
import com.sarthi.SRailPad.repository.inspectionCall.RailProcessInspectionResultRepository;
import com.sarthi.util.CommonUtils;

import com.sarthi.SRailPad.repository.ieVerification.RailFinalInspectionLotResultsRepository;

import com.sarthi.SRailPad.repository.plantDeclaration.RailProductionDeclarationRepository;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCallRepository;

import com.sarthi.dto.reports.RailPadFinalInspectionSummaryDto;

import com.sarthi.service.reports;

import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.data.domain.Page;

import org.springframework.data.domain.PageImpl;

import org.springframework.data.domain.PageRequest;

import org.springframework.data.domain.Pageable;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import java.time.format.DateTimeFormatter;
import java.util.*;

import java.util.concurrent.TimeUnit;

import java.util.concurrent.CompletableFuture;

import java.util.concurrent.atomic.AtomicInteger;

import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class reportsImpl implements reports {

        // CM filter pushed into the cm-* call queries
        @Autowired
        private com.sarthi.service.CmCallScopeService cmCallScopeService;

        @Autowired
        private com.sarthi.service.CmCallDocumentService cmCallDocumentService;

        @Autowired

        private PoHeaderRepository poHeaderRepository;

        @Autowired

        private PoItemRepository poItemRepository;

        @Autowired

        private InspectionCallRepository inspectionCallRepository;

        @Autowired

        private RmHeatFinalResultRepository rmHeatFinalResultRepository;

        @Autowired

        private ProcessIeQtyRepository processIeQtyRepository;

        @Autowired
        private WorkflowTransitionRepository workflowTransitionRepository;

        @Autowired
        private InspectionCompleteDetailsRepository inspectionCompleteDetailsRepository;

        @Autowired

        private ProcessLineFinalResultRepository processLineFinalResultRepository;

        @Autowired

        private ProcessShearingDataRepository processShearingDataRepository;

        @Autowired
        private ProcessTurningDataRepository processTurningDataRepository;

        @Autowired
        private ProcessMpiDataRepository processMpiDataRepository;

        @Autowired
        private ProcessForgingDataRepository processForgingDataRepository;

        @Autowired

        private ProcessFinalCheckDataRepository processFinalCheckDataRepository;

        @Autowired

        private ProcessTestingFinishingDataRepository processTestingFinishingDataRepository;

        @Autowired

        private ProcessQuenchingDataRepository processQuenchingDataRepository;

        @Autowired

        private ProcessTemperingDataRepository processTemperingDataRepository;

        @Autowired

        private FinalCumulativeResultsRepository finalCumulativeResultsRepository;

        @Autowired

        private RmVisualInspectionRepository rmVisualInspectionRepository;

        @Autowired

        private RmMaterialTestingRepository rmMaterialTestingRepository;

        @Autowired

        private FinalInspectionLotResultsRepository finalInspectionLotResultsRepository;

        @Autowired

        private FinalInspectionLotDetailsRepository finalInspectionLotDetailsRepository;

        @Autowired

        private RailWorkflowTransactionRepository railWorkflowTransactionRepository;

        @Autowired
        private RailIEProductionVerificationRepository railIEProductionVerificationRepository;

        @Autowired
        private RailProcessInspectionResultRepository railProcessInspectionResultRepository;

        @Autowired
        private RailProductionDeclarationRepository railProductionDeclarationRepository;

        @Autowired
        private RailFinalInspectionLotResultsRepository railFinalInspectionLotResultsRepository;
        @Autowired
        private RailInspectionCallRepository railInspectionCallRepository;
        @Autowired
        private PincodePoIMappingRepository pincodePoIMappingRepository;
        @Autowired
        private RailVendorPlantsRepository railVendorPlantsRepository;
        @Autowired
        private RailPadPincodePoIMappingRepository railPadPincodePoIMappingRepository;
        @Autowired
        private RailInspectionLotRepository railInspectionLotRepository;
        @Autowired
        private UserMasterRepository userMasterRepository;
        @Autowired
        private SleeperWorkflowRepository sleeperWorkflowRepository;
        @Autowired
        private com.sarthi.Sleeper.repository.VendorPlantRepository sleeperVendorPlantRepository;
        @Autowired
        private com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperInspectionCallRepository sleeperInspectionCallRepository;
        @Autowired
        private com.sarthi.Sleeper.repository.ProductionDeclaration.ProductionDeclarationRepository productionDeclarationRepository;
        @Autowired
        private com.sarthi.Sleeper.repository.DemouldingDefectiveSleeperRepository demouldingDefectiveSleeperRepository;
        @Autowired
        private com.sarthi.Sleeper.repository.FInalCallRepo.SleeperFinalResultRepository sleeperFinalResultRepository;

        /*
         * 
         * @Override
         * 
         * public List<PoInspection1stLevelStatusDto>
         * 
         * getPoInspection1stLevelStatusList() {
         * 
         * List<PoInspection1stLevelStatusDto> list =
         * 
         * poHeaderRepository.fetchPoInspectionStatus();
         *
         * 
         * 
         * AtomicInteger counter = new AtomicInteger(1);
         * 
         * list.forEach(dto -> dto.setSlNo(counter.getAndIncrement()));
         *
         * 
         * 
         * return list;
         * 
         * }
         * 
         */

        @Override

        public List<PoInspection1stLevelStatusDto> getPoInspection1stLevelStatusList() {
                List<PoInspection1stLevelStatusDto> list = poHeaderRepository.fetchPoInspectionStatus();
                if (list == null || list.isEmpty())
                        return list;

                List<String> poNos = list.stream().map(PoInspection1stLevelStatusDto::getPoNo)
                                .collect(java.util.stream.Collectors.toList());

                // 1. RM Rejection Pct Map
                java.util.Map<String, Double> rmRejectionMap = new java.util.HashMap<>();
                List<Object[]> rmResults = inspectionCallRepository.findRmRejectionPctForPos(poNos);
                if (rmResults != null) {
                        for (Object[] row : rmResults) {
                                String po = (String) row[0];
                                Double pct = (row[1] != null) ? ((Number) row[1]).doubleValue() : 0.0;
                                rmRejectionMap.put(po, pct);
                        }
                }

                // 2. PO to Call Numbers Map
                java.util.Map<String, List<String>> poToCallsMap = new java.util.HashMap<>();
                List<Object[]> callRows = inspectionCallRepository.findCallNumbersByPos(poNos);
                List<String> allCallNos = new java.util.ArrayList<>();
                if (callRows != null) {
                        for (Object[] row : callRows) {
                                String po = (String) row[0];
                                String callNo = (String) row[1];
                                poToCallsMap.computeIfAbsent(po, k -> new java.util.ArrayList<>()).add(callNo);
                                allCallNos.add(callNo);
                        }
                }

                // 3. Final Inspection Map (CallNo -> [passed, rejected])
                java.util.Map<String, double[]> finalMap = new java.util.HashMap<>();
                if (!allCallNos.isEmpty()) {
                        List<Object[]> finalResults = finalCumulativeResultsRepository
                                        .findFinalInspectionQtyBatched(allCallNos);
                        if (finalResults != null) {
                                for (Object[] row : finalResults) {
                                        String callNo = (String) row[0];
                                        double passed = (row[1] != null) ? ((Number) row[1]).doubleValue() : 0.0;
                                        double rejected = (row[2] != null) ? ((Number) row[2]).doubleValue() : 0.0;
                                        finalMap.put(callNo, new double[] { passed, rejected });
                                }
                        }
                }

                // 4. Process Line Map (CallNo -> [manufactured, rejected])
                java.util.Map<String, double[]> processMap = new java.util.HashMap<>();
                if (!allCallNos.isEmpty()) {
                        List<Object[]> processResults = processLineFinalResultRepository
                                        .findProcessLineSummaryByCallNosBatched(allCallNos);
                        if (processResults != null) {
                                for (Object[] row : processResults) {
                                        String callNo = (String) row[0];
                                        double manufactured = (row[1] != null) ? ((Number) row[1]).doubleValue() : 0.0;
                                        double rejected = (row[2] != null) ? ((Number) row[2]).doubleValue() : 0.0;
                                        processMap.put(callNo, new double[] { manufactured, rejected });
                                }
                        }
                }

                AtomicInteger counter = new AtomicInteger(1);

                for (PoInspection1stLevelStatusDto dto : list) {
                        dto.setSlNo(counter.getAndIncrement());

                        dto.setRawMaterialRejectionPercentage(rmRejectionMap.getOrDefault(dto.getPoNo(), 0.0));

                        List<String> callNos = poToCallsMap.getOrDefault(dto.getPoNo(),
                                        java.util.Collections.emptyList());

                        if (callNos.isEmpty()) {
                                dto.setFinalQuantityAcceptedByRites(0);
                                dto.setBalancePoQty(dto.getPoQty());
                                dto.setProcessInspectionRejectionPercentage(0.0);
                                continue;
                        }

                        double passed = 0.0;
                        double rejected = 0.0;
                        for (String callNo : callNos) {
                                double[] res = finalMap.get(callNo);
                                if (res != null) {
                                        passed += res[0];
                                        rejected += res[1];
                                }
                        }

                        int accepted = (int) Math.round(passed);
                        dto.setFinalQuantityAcceptedByRites(accepted);
                        int balance = dto.getPoQty() - accepted;
                        dto.setBalancePoQty(Math.max(balance, 0));

                        double finalRejectPct = 0.0;
                        if (passed + rejected > 0) {
                                finalRejectPct = (rejected * 100.0) / (passed + rejected);
                        }
                        dto.setFinalInspectionRejectionPercentage(finalRejectPct);

                        double totalManufactured = 0;
                        double totalRejected = 0;
                        for (String callNo : callNos) {
                                double[] res = processMap.get(callNo);
                                if (res != null) {
                                        totalManufactured += res[0];
                                        totalRejected += res[1];
                                }
                        }

                        double processRejectionPct = 0.0;
                        if (totalManufactured > 0) {
                                processRejectionPct = (totalRejected * 100.0) / totalManufactured;
                                processRejectionPct = Math.round(processRejectionPct * 100.0) / 100.0;
                        }
                        dto.setProcessInspectionRejectionPercentage(processRejectionPct);
                }

                return list;
        }

        @Override

        public List<PoInspection2ndLevelSerialStatusDto> getSerialStatusByPoNo(String poNo) {

                List<PoInspection2ndLevelSerialStatusDto> list = poItemRepository.fetchSerialStatusByPoNo(poNo);

                AtomicInteger counter = new AtomicInteger(1);

                for (PoInspection2ndLevelSerialStatusDto dto : list) {

                        // ============ Sl No ============

                        dto.setSlNo(counter.getAndIncrement());

                        // ============ Get Call Numbers ============

                        List<String> callNos = inspectionCallRepository

                                        .findCallNosByPoAndSerial(poNo, dto.getRlyPoSrNo());

                        if (callNos == null || callNos.isEmpty()) {

                                dto.setRawMaterialAcceptedMt(0.0);

                                dto.setRawMaterialRejectionPercentage(0.0);

                                dto.setProcessInspectionMaterialAcceptedNos(0);

                                dto.setProcessInspectionMaterialRejectionPercentage(0.0);

                                continue;

                        }

                        // ================= RM Summary =================

                        // ================= RM Summary =================

                        List<Object[]> rmResultList = rmHeatFinalResultRepository

                                        .findRmSummaryByCallNos(callNos);

                        double rmAccepted = 0.0;

                        double rmRejected = 0.0;

                        double rmOffered = 0.0;

                        if (rmResultList != null && !rmResultList.isEmpty()) {

                                Object[] row = rmResultList.get(0);

                                // row[0] = callNo (String) → ignore

                                if (row[1] != null)

                                        rmOffered = ((Number) row[1]).doubleValue();

                                if (row[2] != null)

                                        rmAccepted = ((Number) row[2]).doubleValue();

                                if (row[3] != null)

                                        rmRejected = ((Number) row[3]).doubleValue();

                        }

                        // ================= Set RM =================

                        dto.setRawMaterialAcceptedMt(rmAccepted);

                        double rmRejectionPct = 0.0;

                        if (rmOffered > 0) {

                                rmRejectionPct = (rmRejected * 100.0) / rmOffered;

                        }

                        dto.setRawMaterialRejectionPercentage(rmRejectionPct);

                        // ================= Process Summary =================

                        // List<Object[]> processResultList = processIeQtyRepository

                        // .findProcessSummaryByCallNos(callNos);

                        List<Object[]> processRows = processLineFinalResultRepository

                                        .findProcessLineSummaryByCallNos(callNos);

                        double totalManufactured = 0;

                        double totalRejected = 0;

                        if (processRows != null) {

                                for (Object[] row : processRows) {

                                        if (row[0] != null)

                                                totalManufactured += ((Number) row[0]).doubleValue();

                                        if (row[1] != null)

                                                totalRejected += ((Number) row[1]).doubleValue();

                                }

                        }

                        int processAccepted = (int) (totalManufactured - totalRejected);

                        dto.setProcessInspectionMaterialAcceptedNos(processAccepted);

                        double processRejectionPct = 0.0;

                        if (totalManufactured > 0) {

                                processRejectionPct = (totalRejected * 100.0) / totalManufactured;

                                processRejectionPct = Math.round(processRejectionPct * 100.0) / 100.0;

                        }

                        dto.setProcessInspectionMaterialRejectionPercentage(processRejectionPct);

                        /*
                         * 
                         * int processAccepted = 0;
                         * 
                         * double processRejected = 0.0;
                         * 
                         * double processOffered = 0.0;
                         *
                         * 
                         * 
                         * if (processResultList != null && !processResultList.isEmpty()) {
                         *
                         * 
                         * 
                         * Object[] row = processResultList.get(0);
                         *
                         * 
                         * 
                         * if (row[0] != null)
                         * 
                         * processAccepted = ((Number) row[0]).intValue();
                         *
                         * 
                         * 
                         * if (row[1] != null)
                         * 
                         * processRejected = ((Number) row[1]).doubleValue();
                         *
                         * 
                         * 
                         * if (row[2] != null)
                         * 
                         * processOffered = ((Number) row[2]).doubleValue();
                         * 
                         * }
                         *
                         * 
                         * 
                         * // ================= Set Process =================
                         * 
                         * dto.setProcessInspectionMaterialAcceptedNos(processAccepted);
                         *
                         * 
                         * 
                         * double processRejectionPct = 0.0;
                         *
                         * 
                         * 
                         * if (processOffered > 0) {
                         * 
                         * processRejectionPct = (processRejected * 100.0) / processOffered;
                         * 
                         * }
                         *
                         * 
                         * 
                         * dto.setProcessInspectionMaterialRejectionPercentage(processRejectionPct);
                         *
                         * 
                         * 
                         */

                }

                return list;

        }

        /*
         * 
         * @Override
         * 
         * public List<PoInspection3rdLevelCallStatusDto>
         * 
         * getCallWiseStatusBySerialNo(String serialNo) {
         *
         * 
         * 
         * List<InspectionCall> calls =
         * 
         * inspectionCallRepository.findBySerialNo(serialNo);
         *
         * 
         * 
         * List<PoInspection3rdLevelCallStatusDto> result = new ArrayList<>();
         *
         * 
         * 
         * AtomicInteger counter = new AtomicInteger(1);
         *
         * 
         * 
         * for (InspectionCall call : calls) {
         *
         * 
         * 
         * String callNo = call.getIcNumber();
         *
         *
         * 
         * 
         * 
         * // ============ Get Start & End Date (Single Query) ============
         * 
         * List<Object[]> dateList =
         * 
         * workflowTransitionRepository
         * 
         * .findStartAndEndDateByRequestId(callNo);
         *
         * 
         * 
         * Date startDate = null;
         * 
         * Date completionDate = null;
         *
         * 
         * 
         * if (dateList != null && !dateList.isEmpty()) {
         *
         * 
         * 
         * Object[] dates = dateList.get(0);
         *
         * 
         * 
         * if (dates[0] != null)
         * 
         * startDate = (Date) dates[0];
         *
         * 
         * 
         * if (dates[1] != null)
         * 
         * completionDate = (Date) dates[1];
         * 
         * }
         *
         * 
         * 
         * // ============ Mandays ============
         * 
         * Integer mandays = null;
         *
         * 
         * 
         * if (startDate != null && completionDate != null) {
         *
         * 
         * 
         * long diff =
         * 
         * completionDate.getTime() - startDate.getTime();
         *
         * 
         * 
         * mandays = (int) TimeUnit.MILLISECONDS.toDays(diff);
         *
         * 
         * 
         * if (mandays == 0) mandays = 1;
         * 
         * }
         *
         *
         * 
         * 
         * 
         * // ============ Build DTO ============
         * 
         * PoInspection3rdLevelCallStatusDto dto =
         * 
         * new PoInspection3rdLevelCallStatusDto(
         *
         * 
         * 
         * counter.getAndIncrement(),
         *
         * 
         * 
         * serialNo,
         * 
         * callNo,
         * 
         * call.getTypeOfCall(),
         * 
         * call.getDesiredInspectionDate(),
         *
         * 
         * 
         * startDate,
         * 
         * completionDate,
         *
         * 
         * 
         * mandays,
         *
         * 
         * 
         * null,
         * 
         * null,
         * 
         * null,
         *
         * 
         * 
         * null,
         * 
         * call.getRemarks(),
         *
         * 
         * 
         * callNo
         * 
         * );
         *
         * 
         * 
         * result.add(dto);
         * 
         * }
         *
         * 
         * 
         * return result;
         * 
         * }
         *
         * 
         * 
         */

        @Override

        public List<PoInspection3rdLevelCallStatusDto> getCallWiseStatusBy(String poNo, String serialNo) {

                List<InspectionCall> calls = inspectionCallRepository.findByPoNoAndSerialNo(poNo, serialNo);

                List<PoInspection3rdLevelCallStatusDto> result = new ArrayList<>();

                AtomicInteger counter = new AtomicInteger(1);

                for (InspectionCall call : calls) {

                        String callNo = call.getIcNumber();

                        String callType = call.getTypeOfCall();

                        // ================= Workflow Dates =================

                        List<Object[]> dateList = workflowTransitionRepository

                                        .findStartAndEndDateByRequestId(callNo);

                        Date startDate = null;

                        Date completionDate = null;

                        if (dateList != null && !dateList.isEmpty()) {

                                Object[] dates = dateList.get(0);

                                if (dates[0] != null)

                                        startDate = (Date) dates[0];

                                if (dates[1] != null)

                                        completionDate = (Date) dates[1];

                        }

                        String certificateNo = inspectionCompleteDetailsRepository

                                        .findCertificateNoByCallNo(callNo);

                        // dto.setIcNumber(

                        // certificateNo != null ? certificateNo : "-"

                        // );

                        // ================= Mandays =================

                        Integer mandays = null;

                        if (startDate != null && completionDate != null) {

                                long diff = completionDate.getTime() - startDate.getTime();

                                mandays = (int) TimeUnit.MILLISECONDS.toDays(diff);

                                if (mandays == 0)

                                        mandays = 1;

                        }

                        // ================= Qty Variables =================

                        Double offeredQty = null;

                        Double acceptedQty = null;

                        Double balanceQty = null;

                        Double rejectionPct = null;

                        // ================= RAW MATERIAL =================

                        if (callType != null &&

                                        (callType.toUpperCase().contains("RM")

                                                        || callType.toUpperCase().contains("RAW"))) {

                                List<Object[]> rmList = rmHeatFinalResultRepository

                                                .findRmSummaryByCallNos(

                                                                List.of(callNo));

                                if (rmList != null && !rmList.isEmpty()) {

                                        Object[] row = rmList.get(0);

                                        double offered = 0;

                                        double accepted = 0;

                                        double rejected = 0;

                                        if (row[2] != null)

                                                offered = ((Number) row[2]).doubleValue();

                                        if (row[0] != null)

                                                accepted = ((Number) row[0]).doubleValue();

                                        if (row[1] != null)

                                                rejected = ((Number) row[1]).doubleValue();

                                        offeredQty = offered;

                                        acceptedQty = accepted;

                                        balanceQty = offered - accepted;

                                        if (offered > 0) {

                                                rejectionPct = (rejected * 100.0) / offered;

                                        }

                                }

                        }

                        // ================= PROCESS =================

                        else if (callType != null &&

                                        callType.toUpperCase().contains("PROCESS")) {

                                List<Object[]> processList = processIeQtyRepository

                                                .findProcessQtyByCallNo(callNo);

                                if (processList != null && !processList.isEmpty()) {

                                        Object[] row = processList.get(0);

                                        double offered = 0;

                                        int accepted = 0;

                                        double rejected = 0;

                                        if (row[0] != null)

                                                offered = ((Number) row[0]).doubleValue();

                                        if (row[1] != null)

                                                accepted = ((Number) row[1]).intValue();

                                        if (row[2] != null)

                                                rejected = ((Number) row[2]).doubleValue();

                                        offeredQty = offered;

                                        acceptedQty = (double) accepted;

                                        balanceQty = offered - accepted;

                                        if (offered > 0) {

                                                rejectionPct = (rejected * 100.0) / offered;

                                        }

                                }

                        }

                        // ================= FINAL =================

                        // else → leave null

                        // ================= Build DTO =================

                        PoInspection3rdLevelCallStatusDto dto = new PoInspection3rdLevelCallStatusDto(

                                        counter.getAndIncrement(),

                                        serialNo,

                                        callNo,

                                        callType,

                                        call.getDesiredInspectionDate(),

                                        startDate,

                                        completionDate,

                                        mandays,

                                        offeredQty,

                                        acceptedQty,

                                        balanceQty,

                                        rejectionPct,

                                        call.getRemarks(),

                                        certificateNo != null ? certificateNo : "-");

                        result.add(dto);

                }

                return result;

        }

        @Override

        public Page<PoInspection3rdLevelCallStatusDto> getCallWiseStatusBySerialNo(

                        String poNo,

                        String serialNo,

                        int page,

                        int size) {

                Pageable pageable = PageRequest.of(page, size);

                // Get paginated calls

                Page<InspectionCall> callPage = inspectionCallRepository.findByPoNoAndSerialNo(poNo, serialNo,

                                pageable);

                List<InspectionCall> calls = callPage.getContent();

                if (calls.isEmpty()) {

                        return Page.empty(pageable);

                }

                // Collect call numbers

                List<String> callNos = calls.stream()

                                .map(InspectionCall::getIcNumber)

                                .toList();

                // Bulk fetch all related data

                Map<String, Object[]> workflowMap = workflowTransitionRepository

                                .findStartAndEndDateByRequestIds(callNos)

                                .stream()

                                .collect(Collectors.toMap(

                                                r -> (String) r[0],

                                                r -> r));

                Map<String, String> certificateMap = inspectionCompleteDetailsRepository

                                .findCertificateNosByCallNos(callNos)

                                .stream()

                                .collect(Collectors.toMap(

                                                r -> (String) r[0],

                                                r -> (String) r[1]));

                /*
                 * 
                 * Map<String, Object[]> processMap = processIeQtyRepository
                 * 
                 * .findProcessQtyByCallNos(callNos)
                 * 
                 * .stream()
                 * 
                 * .collect(Collectors.toMap(
                 * 
                 * r -> (String) r[0],
                 * 
                 * r -> r));
                 * 
                 */

                Map<String, Object[]> processMap = processLineFinalResultRepository

                                .findProcessSummaryByCallNos(callNos)

                                .stream()

                                .collect(Collectors.toMap(

                                                r -> (String) r[0],

                                                r -> r));

                Map<String, Object[]> rmMap = rmHeatFinalResultRepository

                                .findRmSummaryByCallNos(callNos)

                                .stream()

                                .collect(Collectors.toMap(

                                                r -> r[0].toString(),

                                                r -> r));
                Map<String, Object[]> finalMap = finalCumulativeResultsRepository
                                .findFinalSummaryByCallNos(callNos)
                                .stream()
                                .collect(Collectors.toMap(
                                                r -> r[0].toString(),
                                                r -> r));

                AtomicInteger counter = new AtomicInteger(page * size + 1);

                List<PoInspection3rdLevelCallStatusDto> dtoList = new ArrayList<>();

                System.out.println("RM MAP KEYS = " + rmMap.keySet());

                // Build DTO

                for (InspectionCall call : calls) {

                        String callNo = call.getIcNumber();

                        String callType = call.getTypeOfCall();

                        System.out.println("CALL NO = " + callNo);

                        // ===== Workflow =====

                        java.util.Date startDate = null;

                        java.util.Date completionDate = null;

                        Object[] wf = workflowMap.get(callNo);

                        if (wf != null) {

                                // createdDate is stored as Timestamp in DB; Timestamp extends java.util.Date
                                startDate = wf[1] != null ? new java.util.Date(((java.util.Date) wf[1]).getTime())
                                                : null;

                                completionDate = wf[2] != null ? new java.util.Date(((java.util.Date) wf[2]).getTime())
                                                : null;

                        }

                        // ===== Certificate =====

                        String certificateNo = certificateMap.getOrDefault(callNo, "-");

                        // ===== Mandays =====

                        Integer mandays = null;

                        if (startDate != null && completionDate != null) {

                                long diff = completionDate.getTime() - startDate.getTime();

                                mandays = (int) TimeUnit.MILLISECONDS.toDays(diff);

                                if (mandays == 0)

                                        mandays = 1;

                        }

                        // ===== Qty =====

                        Double offeredQty = null;

                        Double acceptedQty = null;

                        Double balanceQty = null;

                        Double rejectionPct = null;

                        // RAW MATERIAL

                        // RAW MATERIAL

                        if (callType != null &&

                                        callType.toUpperCase().contains("RAW MATERIAL")) {

                                Object[] row = rmMap.get(callNo);

                                if (row != null) {

                                        double offered = row[1] != null ? ((Number) row[1]).doubleValue() : 0;

                                        double accepted = row[2] != null ? ((Number) row[2]).doubleValue() : 0;

                                        double rejected = row[3] != null ? ((Number) row[3]).doubleValue() : 0;

                                        offeredQty = offered;

                                        acceptedQty = accepted;

                                        balanceQty = offered - accepted;

                                        if (offered > 0) {

                                                rejectionPct = (rejected * 100) / offered;

                                        }

                                }

                        }

                        // PROCESS

                        /*
                         * 
                         * else if (callType != null &&
                         * 
                         * callType.toUpperCase().contains("PROCESS")) {
                         *
                         * 
                         * 
                         * Object[] row = processMap.get(callNo);
                         *
                         * 
                         * 
                         * if (row != null) {
                         *
                         * 
                         * 
                         * double offered = row[1] != null ? ((Number) row[1]).doubleValue() : 0;
                         *
                         * 
                         * 
                         * double accepted = row[2] != null ? ((Number) row[2]).doubleValue() : 0;
                         *
                         * 
                         * 
                         * double rejected = row[3] != null ? ((Number) row[3]).doubleValue() : 0;
                         *
                         * 
                         * 
                         * offeredQty = offered;
                         * 
                         * acceptedQty = accepted;
                         * 
                         * balanceQty = offered - accepted;
                         *
                         * 
                         * 
                         * if (offered > 0) {
                         * 
                         * rejectionPct = (rejected * 100) / offered;
                         * 
                         * }
                         * 
                         * }
                         * 
                         * }
                         * 
                         */

                        else if (callType != null && callType.toUpperCase().contains("PROCESS")) {

                                Object[] row = processMap.get(callNo);

                                if (row != null) {

                                        double manufactured = row[1] != null ? ((Number) row[1]).doubleValue() : 0;

                                        double rejected = row[2] != null ? ((Number) row[2]).doubleValue() : 0;

                                        offeredQty = manufactured;

                                        acceptedQty = manufactured - rejected;

                                        balanceQty = rejected;

                                        if (manufactured > 0) {

                                                rejectionPct = (rejected * 100.0) / manufactured;

                                                rejectionPct = Math.round(rejectionPct * 100.0) / 100.0;

                                        }

                                }

                        }

                        // FINAL
                        else if (callType != null &&
                                        callType.toUpperCase().contains("FINAL")) {

                                Object[] row = finalMap.get(callNo);

                                if (row != null) {

                                        double offered = row[1] != null
                                                        ? ((Number) row[1]).doubleValue()
                                                        : 0;

                                        double accepted = row[2] != null
                                                        ? ((Number) row[2]).doubleValue()
                                                        : 0;

                                        double balance = offered - accepted;

                                        offeredQty = offered;
                                        acceptedQty = accepted;
                                        balanceQty = balance;

                                        if (offered > 0) {
                                                rejectionPct = (balance * 100.0) / offered;
                                                rejectionPct = Math.round(rejectionPct * 100.0) / 100.0;
                                        }
                                }
                        }

                        // ===== DTO =====

                        PoInspection3rdLevelCallStatusDto dto = new PoInspection3rdLevelCallStatusDto(

                                        counter.getAndIncrement(),

                                        serialNo,

                                        callNo,

                                        callType,

                                        call.getDesiredInspectionDate(),

                                        startDate,

                                        completionDate,

                                        mandays,

                                        offeredQty,

                                        acceptedQty,

                                        balanceQty,

                                        rejectionPct,

                                        call.getRemarks(),

                                        certificateNo);

                        dtoList.add(dto);

                }

                return new PageImpl<>(

                                dtoList,

                                pageable,

                                callPage.getTotalElements());

        }

        /*
         *
         * 
         * 
         * public List<FourthLevelInspectionDto> getFourthLevelReport(String callId) {
         *
         * 
         * 
         * InspectionCall call = inspectionCallRepository.findByIcNumber(callId)
         * 
         * .orElseThrow(() -> new RuntimeException("Call not found"));
         *
         * 
         * 
         * FourthLevelInspectionDto dto = new FourthLevelInspectionDto();
         *
         * 
         * 
         * List<ProcessLineFinalResult> processList =
         * 
         * processLineFinalResultRepository.findByInspectionCallNo(callId);
         *
         * 
         * 
         * BasicDetailsDto basic = new BasicDetailsDto();
         *
         * 
         * 
         * basic.setDate(call.getDate());
         * 
         * basic.setShift(call.getShift());
         * 
         * basic.setRlyName(call.getRlyName());
         * 
         * basic.setPoSrNo(call.getPoSrNo());
         * 
         * basic.setLotNumber(call.getLotNumber());
         * 
         * basic.setTotalAcceptedQty(call.getAcceptedQty());
         * 
         * basic.setTotalRejectionQty(call.getRejectedQty());
         *
         * 
         * 
         * dto.setBasicDetails(basic);
         *
         *
         * 
         * 
         * 
         * // ================= PROCESS QTY =================
         * 
         * ProcessQtyDto process = new ProcessQtyDto();
         *
         * 
         * 
         * process.setShearingProductionQty(call.getShearingProd());
         * 
         * process.setShearingRejectionQty(call.getShearingRej());
         *
         * 
         * 
         * process.setTurningProductionQty(call.getTurningProd());
         * 
         * process.setTurningRejectionQty(call.getTurningRej());
         *
         * 
         * 
         * process.setMpiProductionQty(call.getMpiProd());
         * 
         * process.setMpiRejectionQty(call.getMpiRej());
         *
         * 
         * 
         * process.setForgingProductionQty(call.getForgingProd());
         * 
         * process.setForgingRejectionQty(call.getForgingRej());
         *
         * 
         * 
         * process.setQuenchingProductionQty(call.getQuenchingProd());
         * 
         * process.setQuenchingRejectionQty(call.getQuenchingRej());
         *
         * 
         * 
         * process.setTemperingProductionQty(call.getTemperingProd());
         * 
         * process.setTemperingRejectionQty(call.getTemperingRej());
         *
         * 
         * 
         * dto.setProcessQty(process);
         *
         *
         * 
         * 
         * 
         * // ================= SHEARING DEFECTS =================
         * 
         * ShearingDefectsDto shearing = new ShearingDefectsDto();
         *
         * 
         * 
         * shearing.setLengthOfCutBar(call.getLengthCut());
         * 
         * shearing.setOvalityImproperDiaAtEnd(call.getOvality());
         * 
         * shearing.setSharpEdges(call.getSharpEdges());
         * 
         * shearing.setCrackedEdges(call.getCrackedEdges());
         *
         * 
         * 
         * dto.setShearingDefects(shearing);
         *
         *
         * 
         * 
         * 
         * // ================= TURNING DEFECTS =================
         * 
         * TurningDefectsDto turning = new TurningDefectsDto();
         *
         * 
         * 
         * turning.setParallelLength(call.getParallelLength());
         * 
         * turning.setFullTurningLength(call.getFullTurning());
         * 
         * turning.setTurningDia(call.getTurningDia());
         *
         * 
         * 
         * dto.setTurningDefects(turning);
         *
         *
         * 
         * 
         * 
         * // ================= FORGING DEFECTS =================
         * 
         * ForgingDefectsDto forging = new ForgingDefectsDto();
         *
         * 
         * 
         * forging.setForgingTemperature(call.getForgingTemp());
         * 
         * forging.setForgingStabilisationRejection(call.getForgingStable());
         * 
         * forging.setImproperForging(call.getImproperForging());
         * 
         * forging.setForgingMarksNotches(call.getMarks());
         *
         * 
         * 
         * dto.setForgingDefects(forging);
         *
         *
         * 
         * 
         * 
         * // ================= DIMENSIONAL =================
         * 
         * DimensionalDefectsDto dimensional = new DimensionalDefectsDto();
         *
         * 
         * 
         * dimensional.setBoxGauge(call.getBoxGauge());
         * 
         * dimensional.setFlatBearingArea(call.getFlatArea());
         * 
         * dimensional.setFallingGauge(call.getFallingGauge());
         *
         * 
         * 
         * dto.setDimensionalDefects(dimensional);
         *
         *
         * 
         * 
         * 
         * // ================= VISUAL =================
         * 
         * VisualDefectsDto visual = new VisualDefectsDto();
         *
         * 
         * 
         * visual.setSurfaceDefect(call.getSurfaceDefect());
         * 
         * visual.setEmbossingDefect(call.getEmbossing());
         * 
         * visual.setMarking(call.getMarking());
         *
         * 
         * 
         * dto.setVisualDefects(visual);
         *
         *
         * 
         * 
         * 
         * // ================= TESTING =================
         * 
         * TestingDefectsDto testing = new TestingDefectsDto();
         *
         * 
         * 
         * testing.setTemperingHardness(call.getTemperingHardness());
         * 
         * testing.setToeLoad(call.getToeLoad());
         * 
         * testing.setWeight(call.getWeight());
         *
         * 
         * 
         * dto.setTestingDefects(testing);
         *
         *
         * 
         * 
         * 
         * // ================= FINISHING =================
         * 
         * FinishingDefectsDto finishing = new FinishingDefectsDto();
         *
         * 
         * 
         * finishing.setPaintIdentification(call.getPaintId());
         * 
         * finishing.setErcCoating(call.getErcCoating());
         *
         * 
         * 
         * dto.setFinishingDefects(finishing);
         *
         *
         * 
         * 
         * 
         * return dto;
         * 
         * }
         *
         * 
         * 
         */

        /*
         *
         * 
         * 
         * public List<FourthLevelInspectionDto> getFourthLevelReport(String callId) {
         *
         * 
         * 
         * // Get call master
         * 
         * InspectionCall call = inspectionCallRepository
         * 
         * .findByIcNumber(callId)
         * 
         * .orElseThrow(() -> new RuntimeException("Call not found"));
         *
         *
         * 
         * 
         * 
         * // Get all process rows
         * 
         * List<ProcessLineFinalResult> processList =
         * 
         * processLineFinalResultRepository
         * 
         * .findByInspectionCallNo(callId);
         *
         *
         * 
         * 
         * 
         * List<FourthLevelInspectionDto> result = new ArrayList<>();
         *
         *
         * 
         * 
         * 
         * // Each process row → one DTO
         * 
         * for (ProcessLineFinalResult p : processList) {
         *
         * 
         * 
         * FourthLevelInspectionDto dto =
         * 
         * new FourthLevelInspectionDto();
         *
         * 
         * 
         * if (p.getLotNumber() == null || p.getShift()== null) {
         * 
         * // log.warn("Skipping record. lotNo={}, shift={}", lotNo, shift);
         * 
         * continue;
         * 
         * }
         *
         * 
         * 
         * LocalDate date = p.getCreatedAt().toLocalDate();
         * 
         * LocalDateTime startDate = date.atStartOfDay();
         * 
         * LocalDateTime endDate = date.atTime(23, 59, 59);
         * 
         * // ================= BASIC =================
         * 
         * BasicDetailsDto basic = new BasicDetailsDto();
         *
         * 
         * 
         * basic.setDate(p.getCreatedAt().toLocalDate());
         * 
         * basic.setShift(p.getShift());
         * 
         * basic.setRlyName("");
         * 
         * basic.setPoSrNo(call.getPoSerialNo());
         * 
         * basic.setLotNumber(p.getLotNumber());
         * 
         * basic.setTotalAcceptedQty(p.getTotalAccepted());
         * 
         * basic.setTotalRejectionQty(p.getTotalRejected());
         *
         * 
         * 
         * dto.setBasicDetails(basic);
         *
         *
         * 
         * 
         * 
         * // ================= PROCESS =================
         * 
         * ProcessQtyDto process = new ProcessQtyDto();
         *
         * 
         * 
         * process.setShearingProductionQty(p.getShearingManufactured());
         * 
         * process.setShearingRejectionQty(p.getShearingRejected());
         *
         * 
         * 
         * process.setTurningProductionQty(p.getTurningManufactured());
         * 
         * process.setTurningRejectionQty(p.getTurningRejected());
         *
         * 
         * 
         * process.setMpiProductionQty(p.getMpiManufactured());
         * 
         * process.setMpiRejectionQty(p.getMpiRejected());
         *
         * 
         * 
         * process.setForgingProductionQty(p.getForgingManufactured());
         * 
         * process.setForgingRejectionQty(p.getForgingRejected());
         *
         * 
         * 
         * process.setQuenchingProductionQty(p.getQuenchingManufactured());
         * 
         * process.setQuenchingRejectionQty(p.getQuenchingRejected());
         *
         * 
         * 
         * process.setTemperingProductionQty(p.getTemperingManufactured());
         * 
         * process.setTemperingRejectionQty(p.getTemperingRejected());
         *
         * 
         * 
         * dto.setProcessQty(process);
         *
         * 
         * 
         * System.out.println("CALL = " + callId);
         * 
         * System.out.println("LOT  = " + p.getLotNumber());
         * 
         * System.out.println("SHIFT= " + p.getShift());
         * 
         * System.out.println("START= " + startDate);
         * 
         * System.out.println("END  = " + endDate);
         *
         *
         *
         * 
         * 
         * 
         * 
         * // ================= SHEARING DEFECTS =================
         *
         * 
         * 
         * // Get result list
         * 
         * List<Object[]> list =
         * 
         * processShearingDataRepository
         * 
         * .getShearingSumByDate(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * startDate,
         * 
         * endDate
         * 
         * );
         *
         * 
         * 
         * // Extract first row
         * 
         * Object[] sums = null;
         *
         * 
         * 
         * if (list != null && !list.isEmpty()) {
         * 
         * sums = list.get(0); // Get first record
         * 
         * }
         *
         * 
         * 
         * // Debug
         * 
         * if (sums != null) {
         * 
         * System.out.println("Shearing = " + Arrays.toString(sums));
         * 
         * }
         *
         * 
         * 
         * // Map to DTO
         * 
         * ShearingDefectsDto shearing = new ShearingDefectsDto();
         *
         * 
         * 
         * if (sums != null && sums.length == 4) {
         *
         * 
         * 
         * shearing.setLengthOfCutBar(
         * 
         * ((Number) sums[0]).intValue());
         *
         * 
         * 
         * shearing.setOvalityImproperDiaAtEnd(
         * 
         * ((Number) sums[1]).intValue());
         *
         * 
         * 
         * shearing.setSharpEdges(
         * 
         * ((Number) sums[2]).intValue());
         *
         * 
         * 
         * shearing.setCrackedEdges(
         * 
         * ((Number) sums[3]).intValue());
         * 
         * }
         *
         * 
         * 
         * dto.setShearingDefects(shearing);
         *
         *
         *
         *
         *
         * 
         * 
         * 
         * 
         * 
         * 
         * // ================= TURNING DEFECTS =================
         * 
         * List<Object[]> tList =
         * 
         * processTurningDataRepository.getTurningSumByDate(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * startDate,
         * 
         * endDate
         * 
         * );
         *
         * 
         * 
         * Object[] tSums = null;
         *
         * 
         * 
         * if (tList != null && !tList.isEmpty()) {
         * 
         * tSums = tList.get(0);
         * 
         * }
         *
         * 
         * 
         * System.out.println("Turning = " + Arrays.toString(tSums));
         *
         *
         *
         * 
         * 
         * 
         * 
         * TurningDefectsDto turning = new TurningDefectsDto();
         *
         * 
         * 
         * if (tSums != null && tSums.length == 3) {
         *
         * 
         * 
         * turning.setParallelLength(
         * 
         * ((Number) tSums[0]).intValue());
         *
         * 
         * 
         * turning.setFullTurningLength(
         * 
         * ((Number) tSums[1]).intValue());
         *
         * 
         * 
         * turning.setTurningDia(
         * 
         * ((Number) tSums[2]).intValue());
         * 
         * }
         *
         * 
         * 
         * dto.setTurningDefects(turning);
         *
         *
         * 
         * 
         * 
         * // ================= FORGING DEFECTS =================
         *
         * 
         * 
         * List<Object[]> fList =
         * 
         * processForgingDataRepository.getForgingSumByDate(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * startDate,
         * 
         * endDate
         * 
         * );
         *
         * 
         * 
         * Object[] fSums = null;
         *
         * 
         * 
         * if (fList != null && !fList.isEmpty()) {
         * 
         * fSums = fList.get(0);
         * 
         * }
         *
         * 
         * 
         * System.out.println("Forging = " + Arrays.toString(fSums));
         *
         * 
         * 
         * ForgingDefectsDto forging = new ForgingDefectsDto();
         *
         * 
         * 
         * if (fSums != null && fSums.length == 4) {
         *
         * 
         * 
         * forging.setForgingTemperature(
         * 
         * ((Number) fSums[0]).intValue());
         *
         * 
         * 
         * forging.setForgingStabilisationRejection(
         * 
         * ((Number) fSums[1]).intValue());
         *
         * 
         * 
         * forging.setImproperForging(
         * 
         * ((Number) fSums[2]).intValue());
         *
         * 
         * 
         * forging.setForgingMarksNotches(
         * 
         * ((Number) fSums[3]).intValue());
         * 
         * }
         *
         * 
         * 
         * dto.setForgingDefects(forging);
         *
         *
         * 
         * 
         * 
         * List<Object[]> vList =
         * 
         * processFinalCheckDataRepository.getVisualDefectsSumByDate(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * startDate,
         * 
         * endDate
         * 
         * );
         *
         * 
         * 
         * Object[] visualSums = null;
         *
         * 
         * 
         * if (vList != null && !vList.isEmpty()) {
         * 
         * visualSums = vList.get(0);
         * 
         * }
         *
         * 
         * 
         * System.out.println("Visual = " + Arrays.toString(visualSums));
         *
         * 
         * 
         * VisualDefectsDto visual = new VisualDefectsDto();
         *
         * 
         * 
         * if (visualSums != null && visualSums.length == 2) {
         *
         * 
         * 
         * visual.setSurfaceDefect(
         * 
         * ((Number) visualSums[0]).intValue());
         *
         * 
         * 
         * visual.setMarking(
         * 
         * ((Number) visualSums[1]).intValue());
         * 
         * }
         *
         * 
         * 
         * dto.setVisualDefects(visual);
         *
         *
         * 
         * 
         * 
         * Integer forgingEmbossing =
         * 
         * processForgingDataRepository
         * 
         * .getForgingEmbossingSumByDate(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * p.getCreatedAt().toLocalDate()
         * 
         * );
         *
         * 
         * 
         * Integer finalEmbossing =
         * 
         * processFinalCheckDataRepository
         * 
         * .getFinalEmbossingSumByDate(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * p.getCreatedAt().toLocalDate()
         * 
         * );
         *
         *
         * 
         * 
         * 
         * int totalEmbossing =
         * 
         * (forgingEmbossing != null ? forgingEmbossing : 0)
         * 
         * + (finalEmbossing != null ? finalEmbossing : 0);
         *
         *
         * 
         * 
         * 
         * visual.setEmbossingDefect(totalEmbossing);
         *
         * 
         * 
         * dto.setVisualDefects(visual);
         *
         * 
         * 
         * // Tempering hardness (Final Check)
         * 
         * Integer temperingHardness =
         * 
         * processFinalCheckDataRepository
         * 
         * .getTemperingHardnessSumByDate(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * p.getCreatedAt().toLocalDate()
         * 
         * );
         *
         * 
         * 
         * // Testing + Finishing
         * 
         * List<Object[]> tfList =
         * 
         * processTestingFinishingDataRepository
         * 
         * .getTestingFinishingSumByDate(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * startDate,
         * 
         * endDate
         * 
         * );
         *
         * 
         * 
         * Object[] tfSums = null;
         *
         * 
         * 
         * if (tfList != null && !tfList.isEmpty()) {
         * 
         * tfSums = tfList.get(0);
         * 
         * }
         *
         * 
         * 
         * System.out.println("Testing+Finishing = " + Arrays.toString(tfSums));
         *
         *
         * 
         * 
         * 
         * // ========== Testing ==========
         * 
         * TestingDefectsDto testing = new TestingDefectsDto();
         *
         * 
         * 
         * testing.setTemperingHardness(
         * 
         * temperingHardness != null ? temperingHardness : 0);
         *
         * 
         * 
         * if (tfSums != null && tfSums.length == 4) {
         *
         * 
         * 
         * testing.setToeLoad(
         * 
         * ((Number) tfSums[0]).intValue());
         *
         * 
         * 
         * testing.setWeight(
         * 
         * ((Number) tfSums[1]).intValue());
         * 
         * }
         *
         * 
         * 
         * dto.setTestingDefects(testing);
         *
         *
         * 
         * 
         * 
         * // ========== Finishing ==========
         * 
         * FinishingDefectsDto finishing = new FinishingDefectsDto();
         *
         * 
         * 
         * if (tfSums != null && tfSums.length == 4) {
         *
         * 
         * 
         * finishing.setPaintIdentification(
         * 
         * ((Number) tfSums[2]).intValue());
         *
         * 
         * 
         * finishing.setErcCoating(
         * 
         * ((Number) tfSums[3]).intValue());
         * 
         * }
         *
         * 
         * 
         * dto.setFinishingDefects(finishing);
         *
         * 
         * 
         * // ===== BOX GAUGE =====
         * 
         * Integer quenchingBox =
         * 
         * processQuenchingDataRepository
         * 
         * .getQuenchingBoxGaugeSum(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * p.getCreatedAt().toLocalDate()
         * 
         * );
         *
         * 
         * 
         * Integer finalBox =
         * 
         * processFinalCheckDataRepository
         * 
         * .getFinalBoxGaugeSum(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * p.getCreatedAt().toLocalDate()
         * 
         * );
         *
         * 
         * 
         * int totalBoxGauge =
         * 
         * (quenchingBox != null ? quenchingBox : 0)
         * 
         * + (finalBox != null ? finalBox : 0);
         *
         *
         * 
         * 
         * 
         * Integer quenchFlat =
         * 
         * processQuenchingDataRepository
         * 
         * .getQuenchingFlatBearingSum(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * p.getCreatedAt().toLocalDate()
         * 
         * );
         *
         * 
         * 
         * Integer quenchFall =
         * 
         * processQuenchingDataRepository
         * 
         * .getQuenchingFallingGaugeSum(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * p.getCreatedAt().toLocalDate()
         * 
         * );
         *
         * 
         * 
         * Integer finalFlat =
         * 
         * processFinalCheckDataRepository
         * 
         * .getFinalFlatBearingSum(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * p.getCreatedAt().toLocalDate()
         * 
         * );
         *
         * 
         * 
         * Integer finalFall =
         * 
         * processFinalCheckDataRepository
         * 
         * .getFinalFallingGaugeSum(
         * 
         * callId,
         * 
         * p.getLotNumber(),
         * 
         * p.getShift(),
         * 
         * p.getCreatedAt().toLocalDate()
         * 
         * );
         *
         * 
         * 
         * // Safe sum
         * 
         * int flatBearing =
         * 
         * (quenchFlat != null ? quenchFlat : 0)
         * 
         * + (finalFlat != null ? finalFlat : 0);
         *
         * 
         * 
         * int fallingGauge =
         * 
         * (quenchFall != null ? quenchFall : 0)
         * 
         * + (finalFall != null ? finalFall : 0);
         *
         *
         *
         *
         * 
         * 
         * 
         * 
         * 
         * DimensionalDefectsDto dimensional = new DimensionalDefectsDto();
         *
         * 
         * 
         * dimensional.setBoxGauge(totalBoxGauge);
         * 
         * dimensional.setFlatBearingArea(flatBearing);
         * 
         * dimensional.setFallingGauge(fallingGauge);
         *
         * 
         * 
         * dto.setDimensionalDefects(dimensional);
         *
         *
         *
         * 
         * 
         * 
         * 
         * result.add(dto);
         * 
         * }
         *
         *
         * 
         * 
         * 
         * return result;
         * 
         * }
         * 
         */

        public List<FourthLevelInspectionDto> getFourthLevelReport(String callId) {

                // Get call master

                InspectionCall call = inspectionCallRepository

                                .findByIcNumber(callId)

                                .orElseThrow(() -> new RuntimeException("Call not found"));

                String rlyShortName = "";
                if (call.getPoNo() != null) {
                        PoHeader po = poHeaderRepository.findByPoNo(call.getPoNo()).orElse(null);
                        if (po != null && po.getRlyShortName() != null) {
                                rlyShortName = po.getRlyShortName();
                        }
                }

                String displayPoSrNo = call.getPoSerialNo();
                if (!rlyShortName.isEmpty() && displayPoSrNo != null) {
                        displayPoSrNo = rlyShortName + "/" + displayPoSrNo;
                }

                // Get all process rows

                List<ProcessLineFinalResult> processList = processLineFinalResultRepository
                                .findByInspectionCallNo(callId);

                if (processList != null && !processList.isEmpty()) {
                        processList.sort((a, b) -> {
                                if (a.getCreatedAt() != null && b.getCreatedAt() != null) {
                                        return b.getCreatedAt().compareTo(a.getCreatedAt());
                                } else if (a.getCreatedAt() != null) {
                                        return -1;
                                } else if (b.getCreatedAt() != null) {
                                        return 1;
                                } else if (a.getDateOfInspection() != null && b.getDateOfInspection() != null) {
                                        return b.getDateOfInspection().compareTo(a.getDateOfInspection());
                                }
                                return 0;
                        });
                }

                List<FourthLevelInspectionDto> resultList = new ArrayList<>();
                Map<String, String> userEmpCodeCache = new HashMap<>();

                // Load every defect table once for this call; per-shift sums are done in memory below
                Map<String, List<ProcessShearingData>> shearingByShift = groupByLotShift(processShearingDataRepository.findByInspectionCallNo(callId), ProcessShearingData::getLotNo, ProcessShearingData::getShift);
                Map<String, List<ProcessTurningData>> turningByShift = groupByLotShift(processTurningDataRepository.findByInspectionCallNo(callId), ProcessTurningData::getLotNo, ProcessTurningData::getShift);
                Map<String, List<ProcessQuenchingData>> quenchingByShift = groupByLotShift(processQuenchingDataRepository.findByInspectionCallNo(callId), ProcessQuenchingData::getLotNo, ProcessQuenchingData::getShift);
                Map<String, List<ProcessTemperingData>> temperingByShift = groupByLotShift(processTemperingDataRepository.findByInspectionCallNo(callId), ProcessTemperingData::getLotNo, ProcessTemperingData::getShift);
                Map<String, List<ProcessForgingData>> forgingByShift = groupByLotShift(processForgingDataRepository.findByInspectionCallNo(callId), ProcessForgingData::getLotNo, ProcessForgingData::getShift);
                Map<String, List<ProcessFinalCheckData>> finalCheckByShift = groupByLotShift(processFinalCheckDataRepository.findByInspectionCallNo(callId), ProcessFinalCheckData::getLotNo, ProcessFinalCheckData::getShift);
                Map<String, List<ProcessTestingFinishingData>> testingByShift = groupByLotShift(processTestingFinishingDataRepository.findByInspectionCallNo(callId), ProcessTestingFinishingData::getLotNo, ProcessTestingFinishingData::getShift);

                for (ProcessLineFinalResult p : processList) {

                        if (p.getLotNumber() == null || p.getShift() == null) {
                                continue;
                        }

                        LocalDate date = p.getDateOfInspection() != null
                                        ? p.getDateOfInspection()
                                        : (p.getCreatedAt() != null ? p.getCreatedAt().toLocalDate() : null);

                        String createdBy = p.getCreatedBy();
                        String engineerEmpCode = "";
                        if (createdBy != null && !createdBy.trim().isEmpty()) {
                                String cb = createdBy.trim();
                                engineerEmpCode = userEmpCodeCache.computeIfAbsent(cb, key -> {
                                        UserMaster u = null;
                                        try {
                                                Integer uid = Integer.parseInt(key);
                                                u = userMasterRepository.findById(uid).orElse(null);
                                        } catch (NumberFormatException ignored) {}

                                        if (u == null) {
                                                u = userMasterRepository.findFirstByEmployeeCode(key)
                                                                .or(() -> userMasterRepository.findFirstByUserName(key))
                                                                .orElse(null);
                                        }

                                        if (u != null) {
                                                String name = (u.getUsername() != null && !u.getUsername().trim().isEmpty())
                                                                ? u.getUsername().trim()
                                                                : (u.getFullName() != null && !u.getFullName().trim().isEmpty() ? u.getFullName().trim() : "");
                                                String empCode = (u.getEmployeeCode() != null && !u.getEmployeeCode().trim().isEmpty())
                                                                ? u.getEmployeeCode().trim()
                                                                : "";
                                                if (!name.isEmpty() && !empCode.isEmpty()) {
                                                        return name + " (" + empCode + ")";
                                                } else if (!name.isEmpty()) {
                                                        return name;
                                                } else if (!empCode.isEmpty()) {
                                                        return empCode;
                                                }
                                        }
                                        return key;
                                });
                        }

                        FourthLevelInspectionDto dto = new FourthLevelInspectionDto();
                        dto.setId(p.getId());

                        // ================= BASIC =================

                        BasicDetailsDto basic = new BasicDetailsDto();
                        basic.setId(p.getId());
                        basic.setCallNo(callId);
                        basic.setCreatedBy(p.getCreatedBy());
                        basic.setDate(date);
                        basic.setShift(p.getShift());
                        basic.setLineNo(p.getLineNo());
                        basic.setEngineer(engineerEmpCode);
                        basic.setRlyName(rlyShortName);
                        basic.setPoSrNo(displayPoSrNo);
                        basic.setLotNumber(p.getLotNumber());
                        basic.setCreatedAt(p.getCreatedAt());
                        // accepted = shearing manufactured - rejected (same as the process IC)
                        int shearingMfd = p.getShearingManufactured() != null ? p.getShearingManufactured() : 0;
                        int shiftRejected = p.getTotalRejected() != null ? p.getTotalRejected() : 0;
                        basic.setTotalAcceptedQty(Math.max(0, shearingMfd - shiftRejected));
                        basic.setTotalRejectionQty(shiftRejected);
                        dto.setBasicDetails(basic);

                        // ================= PROCESS =================

                        ProcessQtyDto process = new ProcessQtyDto();
                        process.setShearingProductionQty(p.getShearingManufactured() != null ? p.getShearingManufactured() : 0);
                        process.setShearingRejectionQty(p.getShearingRejected() != null ? p.getShearingRejected() : 0);
                        process.setTurningProductionQty(p.getTurningManufactured() != null ? p.getTurningManufactured() : 0);
                        process.setTurningRejectionQty(p.getTurningRejected() != null ? p.getTurningRejected() : 0);
                        process.setMpiProductionQty(p.getMpiManufactured() != null ? p.getMpiManufactured() : 0);
                        process.setMpiRejectionQty(p.getMpiRejected() != null ? p.getMpiRejected() : 0);
                        process.setForgingProductionQty(p.getForgingManufactured() != null ? p.getForgingManufactured() : 0);
                        process.setForgingRejectionQty(p.getForgingRejected() != null ? p.getForgingRejected() : 0);
                        process.setQuenchingProductionQty(p.getQuenchingManufactured() != null ? p.getQuenchingManufactured() : 0);
                        process.setQuenchingRejectionQty(p.getQuenchingRejected() != null ? p.getQuenchingRejected() : 0);
                        process.setTemperingProductionQty(p.getTemperingManufactured() != null ? p.getTemperingManufactured() : 0);
                        process.setTemperingRejectionQty(p.getTemperingRejected() != null ? p.getTemperingRejected() : 0);
                        dto.setProcessQty(process);

                        LocalDateTime createdAt = p.getCreatedAt() != null ? p.getCreatedAt() : LocalDateTime.now();
                        LocalDateTime startDate = createdAt.minusMinutes(2);
                        LocalDateTime endDate = createdAt.plusMinutes(2);
                        String lineNo = p.getLineNo();
                        String lot = p.getLotNumber();
                        String sh = p.getShift();

                        // Rows of each defect table for this shift, picked from the per-call bulk loads above
                        // (same filter as the old SUM queries: lot, shift, line if set, created_at within +/-2 min)
                        List<ProcessShearingData> shR = pickShiftRows(shearingByShift, lot, sh, lineNo, ProcessShearingData::getLineNo, ProcessShearingData::getCreatedAt, startDate, endDate);
                        List<ProcessTurningData> tuR = pickShiftRows(turningByShift, lot, sh, lineNo, ProcessTurningData::getLineNo, ProcessTurningData::getCreatedAt, startDate, endDate);
                        List<ProcessQuenchingData> quR = pickShiftRows(quenchingByShift, lot, sh, lineNo, ProcessQuenchingData::getLineNo, ProcessQuenchingData::getCreatedAt, startDate, endDate);
                        List<ProcessTemperingData> teR = pickShiftRows(temperingByShift, lot, sh, lineNo, ProcessTemperingData::getLineNo, ProcessTemperingData::getCreatedAt, startDate, endDate);
                        List<ProcessForgingData> foR = pickShiftRows(forgingByShift, lot, sh, lineNo, ProcessForgingData::getLineNo, ProcessForgingData::getCreatedAt, startDate, endDate);
                        List<ProcessFinalCheckData> fcR = pickShiftRows(finalCheckByShift, lot, sh, lineNo, ProcessFinalCheckData::getLineNo, ProcessFinalCheckData::getCreatedAt, startDate, endDate);
                        List<ProcessTestingFinishingData> tfR = pickShiftRows(testingByShift, lot, sh, lineNo, ProcessTestingFinishingData::getLineNo, ProcessTestingFinishingData::getCreatedAt, startDate, endDate);

                        // ================= SHEARING DEFECTS =================

                        ShearingDefectsDto shearing = new ShearingDefectsDto();
                        shearing.setLengthOfCutBar(sumOf(shR, ProcessShearingData::getLengthCutBarRejected));
                        shearing.setOvalityImproperDiaAtEnd(sumOf(shR, ProcessShearingData::getImproperDiaRejected));
                        shearing.setSharpEdges(sumOf(shR, ProcessShearingData::getSharpEdgesRejected));
                        shearing.setCrackedEdges(sumOf(shR, ProcessShearingData::getCrackedEdgesRejected));
                        dto.setShearingDefects(shearing);

                        // ================= TURNING DEFECTS =================

                        TurningDefectsDto turning = new TurningDefectsDto();
                        turning.setParallelLength(sumOf(tuR, ProcessTurningData::getParallelLengthRejected));
                        turning.setFullTurningLength(sumOf(tuR, ProcessTurningData::getFullTurningLengthRejected));
                        turning.setTurningDia(sumOf(tuR, ProcessTurningData::getTurningDiaRejected));
                        dto.setTurningDefects(turning);

                        // ================= QUENCHING DEFECTS =================

                        int qBoxGauge = sumOf(quR, ProcessQuenchingData::getBoxGaugeRejected);
                        int qFlat = sumOf(quR, ProcessQuenchingData::getFlatBearingAreaRejected);
                        int qFall = sumOf(quR, ProcessQuenchingData::getFallingGaugeRejected);

                        QuenchingDefectsDto quenching = new QuenchingDefectsDto();
                        quenching.setQuenchingHardness(sumOf(quR, ProcessQuenchingData::getQuenchingHardnessRejected));
                        quenching.setBoxGaugeRejected(qBoxGauge);
                        quenching.setFlatBearingAreaRejected(qFlat);
                        quenching.setFallingGaugeRejected(qFall);
                        dto.setQuenchingDefects(quenching);

                        // ================= TEMPERING DEFECTS =================

                        TemperingDefectsDto tempering = new TemperingDefectsDto();
                        tempering.setTemperingTemp(sumOf(teR, ProcessTemperingData::getTemperingTemperatureRejected));
                        tempering.setTemperingDuration(sumOf(teR, ProcessTemperingData::getTemperingDurationRejected));
                        dto.setTemperingDefects(tempering);

                        // ================= FORGING DEFECTS =================

                        ForgingDefectsDto forging = new ForgingDefectsDto();
                        forging.setForgingTemperature(sumOf(foR, ProcessForgingData::getForgingTempRejected));
                        forging.setForgingStabilisationRejection(sumOf(foR, ProcessForgingData::getForgingStabilisationRejectionRejected));
                        forging.setImproperForging(sumOf(foR, ProcessForgingData::getImproperForgingRejected));
                        forging.setForgingMarksNotches(sumOf(foR, ProcessForgingData::getForgingDefectRejected));
                        dto.setForgingDefects(forging);

                        // ================= VISUAL DEFECTS =================

                        VisualDefectsDto visual = new VisualDefectsDto();
                        visual.setSurfaceDefect(sumOf(fcR, ProcessFinalCheckData::getSurfaceDefectRejected));
                        visual.setMarking(sumOf(fcR, ProcessFinalCheckData::getMarkingRejected));
                        visual.setEmbossingDefect(sumOf(foR, ProcessForgingData::getEmbossingDefectRejected)
                                        + sumOf(fcR, ProcessFinalCheckData::getEmbossingDefectRejected));
                        dto.setVisualDefects(visual);

                        // ================= TESTING DEFECTS =================

                        TestingDefectsDto testing = new TestingDefectsDto();
                        testing.setTemperingHardness(sumOf(fcR, ProcessFinalCheckData::getTemperingHardnessRejected));
                        testing.setToeLoad(sumOf(tfR, ProcessTestingFinishingData::getToeLoadRejected));
                        testing.setWeight(sumOf(tfR, ProcessTestingFinishingData::getWeightRejected));
                        dto.setTestingDefects(testing);

                        // ================= FINISHING DEFECTS =================

                        FinishingDefectsDto finishing = new FinishingDefectsDto();
                        finishing.setPaintIdentification(sumOf(tfR, ProcessTestingFinishingData::getPaintIdentificationRejected));
                        finishing.setErcCoating(sumOf(tfR, ProcessTestingFinishingData::getErcCoatingRejected));
                        dto.setFinishingDefects(finishing);

                        // ================= DIMENSIONAL DEFECTS =================

                        DimensionalDefectsDto dimensional = new DimensionalDefectsDto();
                        dimensional.setBoxGauge(qBoxGauge + sumOf(fcR, ProcessFinalCheckData::getBoxGaugeRejected));
                        dimensional.setFlatBearingArea(qFlat + sumOf(fcR, ProcessFinalCheckData::getFlatBearingAreaRejected));
                        dimensional.setFallingGauge(qFall + sumOf(fcR, ProcessFinalCheckData::getFallingGaugeRejected));
                        dto.setDimensionalDefects(dimensional);

                        if (hasAnyDefectOrProductionData(dto)) {
                                resultList.add(dto);
                        }
                }

                // ================= RETURN FINAL RESULT =================

                return resultList;

        }

        // ---- Bulk-load helpers for getFourthLevelReport (avoid one SUM query per shift per defect) ----

        /**
         * Normalises a value the way MySQL '=' compares it under utf8mb4_unicode_ci:
         * case-insensitive and trailing spaces ignored (leading spaces still count).
         */
        private static String sqlKey(String v) {
                return v == null ? null : v.replaceAll("\\s+$", "").toLowerCase();
        }

        /** Groups a call's defect rows by lot + shift; rows with no lot or shift never matched the old queries. */
        private static <T> Map<String, List<T>> groupByLotShift(List<T> rows,
                        java.util.function.Function<T, String> lotFn, java.util.function.Function<T, String> shiftFn) {
                Map<String, List<T>> map = new HashMap<>();
                if (rows == null) return map;
                for (T r : rows) {
                        String lot = sqlKey(lotFn.apply(r));
                        String shift = sqlKey(shiftFn.apply(r));
                        if (lot == null || shift == null) continue;
                        map.computeIfAbsent(lot + "|" + shift, k -> new ArrayList<>()).add(r);
                }
                return map;
        }

        /** Same filter as the old queries: lot, shift, (lineNo IS NULL OR line_no = lineNo), created_at BETWEEN start AND end. */
        private static <T> List<T> pickShiftRows(Map<String, List<T>> byShift, String lot, String shift, String lineNo,
                        java.util.function.Function<T, String> lineFn, java.util.function.Function<T, LocalDateTime> createdFn,
                        LocalDateTime start, LocalDateTime end) {
                List<T> candidates = byShift.get(sqlKey(lot) + "|" + sqlKey(shift));
                if (candidates == null || candidates.isEmpty()) return Collections.emptyList();
                String line = sqlKey(lineNo);
                List<T> out = new ArrayList<>();
                for (T r : candidates) {
                        if (line != null && !line.equals(sqlKey(lineFn.apply(r)))) continue;
                        LocalDateTime c = createdFn.apply(r);
                        if (c == null || c.isBefore(start) || c.isAfter(end)) continue;
                        out.add(r);
                }
                return out;
        }

        private static <T> int sumOf(List<T> rows, java.util.function.Function<T, Integer> fn) {
                int total = 0;
                for (T r : rows) {
                        Integer v = fn.apply(r);
                        if (v != null) total += v;
                }
                return total;
        }


        private boolean hasAnyDefectOrProductionData(FourthLevelInspectionDto dto) {
                if (dto == null) return false;

                // 1. Accepted or Rejected Qty
                if (dto.getBasicDetails() != null) {
                        if (dto.getBasicDetails().getTotalAcceptedQty() != null && dto.getBasicDetails().getTotalAcceptedQty() > 0) return true;
                        if (dto.getBasicDetails().getTotalRejectionQty() != null && dto.getBasicDetails().getTotalRejectionQty() > 0) return true;
                }

                // 2. Process stage production & rejection
                ProcessQtyDto pq = dto.getProcessQty();
                if (pq != null) {
                        if (pq.getShearingProductionQty() != null && pq.getShearingProductionQty() > 0) return true;
                        if (pq.getShearingRejectionQty() != null && pq.getShearingRejectionQty() > 0) return true;
                        if (pq.getTurningProductionQty() != null && pq.getTurningProductionQty() > 0) return true;
                        if (pq.getTurningRejectionQty() != null && pq.getTurningRejectionQty() > 0) return true;
                        if (pq.getMpiProductionQty() != null && pq.getMpiProductionQty() > 0) return true;
                        if (pq.getMpiRejectionQty() != null && pq.getMpiRejectionQty() > 0) return true;
                        if (pq.getForgingProductionQty() != null && pq.getForgingProductionQty() > 0) return true;
                        if (pq.getForgingRejectionQty() != null && pq.getForgingRejectionQty() > 0) return true;
                        if (pq.getQuenchingProductionQty() != null && pq.getQuenchingProductionQty() > 0) return true;
                        if (pq.getQuenchingRejectionQty() != null && pq.getQuenchingRejectionQty() > 0) return true;
                        if (pq.getTemperingProductionQty() != null && pq.getTemperingProductionQty() > 0) return true;
                        if (pq.getTemperingRejectionQty() != null && pq.getTemperingRejectionQty() > 0) return true;
                }

                // 3. Defects
                if (dto.getShearingDefects() != null) {
                        ShearingDefectsDto d = dto.getShearingDefects();
                        if (d.getLengthOfCutBar() != null && d.getLengthOfCutBar() > 0) return true;
                        if (d.getOvalityImproperDiaAtEnd() != null && d.getOvalityImproperDiaAtEnd() > 0) return true;
                        if (d.getSharpEdges() != null && d.getSharpEdges() > 0) return true;
                        if (d.getCrackedEdges() != null && d.getCrackedEdges() > 0) return true;
                }
                if (dto.getTurningDefects() != null) {
                        TurningDefectsDto d = dto.getTurningDefects();
                        if (d.getParallelLength() != null && d.getParallelLength() > 0) return true;
                        if (d.getFullTurningLength() != null && d.getFullTurningLength() > 0) return true;
                        if (d.getTurningDia() != null && d.getTurningDia() > 0) return true;
                }
                if (dto.getForgingDefects() != null) {
                        ForgingDefectsDto d = dto.getForgingDefects();
                        if (d.getForgingTemperature() != null && d.getForgingTemperature() > 0) return true;
                        if (d.getForgingStabilisationRejection() != null && d.getForgingStabilisationRejection() > 0) return true;
                        if (d.getImproperForging() != null && d.getImproperForging() > 0) return true;
                        if (d.getForgingMarksNotches() != null && d.getForgingMarksNotches() > 0) return true;
                }
                if (dto.getQuenchingDefects() != null) {
                        QuenchingDefectsDto d = dto.getQuenchingDefects();
                        if (d.getQuenchingHardness() != null && d.getQuenchingHardness() > 0) return true;
                }
                if (dto.getTemperingDefects() != null) {
                        TemperingDefectsDto d = dto.getTemperingDefects();
                        if (d.getTemperingTemp() != null && d.getTemperingTemp() > 0) return true;
                        if (d.getTemperingDuration() != null && d.getTemperingDuration() > 0) return true;
                }
                if (dto.getDimensionalDefects() != null) {
                        DimensionalDefectsDto d = dto.getDimensionalDefects();
                        if (d.getBoxGauge() != null && d.getBoxGauge() > 0) return true;
                        if (d.getFlatBearingArea() != null && d.getFlatBearingArea() > 0) return true;
                        if (d.getFallingGauge() != null && d.getFallingGauge() > 0) return true;
                }
                if (dto.getVisualDefects() != null) {
                        VisualDefectsDto d = dto.getVisualDefects();
                        if (d.getSurfaceDefect() != null && d.getSurfaceDefect() > 0) return true;
                        if (d.getEmbossingDefect() != null && d.getEmbossingDefect() > 0) return true;
                        if (d.getMarking() != null && d.getMarking() > 0) return true;
                }
                if (dto.getTestingDefects() != null) {
                        TestingDefectsDto d = dto.getTestingDefects();
                        if (d.getTemperingHardness() != null && d.getTemperingHardness() > 0) return true;
                        if (d.getToeLoad() != null && d.getToeLoad() > 0) return true;
                        if (d.getWeight() != null && d.getWeight() > 0) return true;
                }
                if (dto.getFinishingDefects() != null) {
                        FinishingDefectsDto d = dto.getFinishingDefects();
                        if (d.getPaintIdentification() != null && d.getPaintIdentification() > 0) return true;
                        if (d.getErcCoating() != null && d.getErcCoating() > 0) return true;
                }

                return false;
        }

        @Override
        public DashboardSummaryDto getDashboardSummary() {
                return getDashboardSummary(null, null, null, null);
        }

        public DashboardSummaryDto getDashboardSummary(String vendorPlantCode, String zonalRailway, String startDateStr,
                        String endDateStr) {
                return getDashboardSummary(vendorPlantCode, zonalRailway, startDateStr, endDateStr, null);
        }

        /** product "Sleeper" / "RailPad" skips the heavy ERC card queries, which those tabs do not show. */
        public DashboardSummaryDto getDashboardSummary(String vendorPlantCode, String zonalRailway, String startDateStr,
                        String endDateStr, String product) {
                String prod = product == null ? "" : product.replaceAll("\\s+", "").toLowerCase();
                final boolean skipErc = prod.equals("sleeper") || prod.equals("railpad");
                String vCode = vendorPlantCode == null ? "" : vendorPlantCode;
                String zCode = zonalRailway == null ? "" : zonalRailway;

                LocalDate parsedStartDate = (startDateStr == null || startDateStr.trim().isEmpty())
                                ? LocalDate.of(2000, 1, 1)
                                : LocalDate.parse(startDateStr);
                LocalDate parsedEndDate = (endDateStr == null || endDateStr.trim().isEmpty()) ? LocalDate.now()
                                : LocalDate.parse(endDateStr);

                // ── Run all independent DB queries in PARALLEL to reduce latency
                // ──────────────
                String sDate = (startDateStr != null && !startDateStr.trim().isEmpty()) ? startDateStr : null;
                String eDate = (endDateStr != null && !endDateStr.trim().isEmpty()) ? endDateStr : null;

                CompletableFuture<Long> cfPoIssued = CompletableFuture.supplyAsync(() -> poHeaderRepository
                                .countFilteredPoByItemCatDescr("Elastic Rail Clips", sDate, eDate, vCode, zCode));

                CompletableFuture<Long> cfQtyNos = CompletableFuture.supplyAsync(() -> poItemRepository
                                .sumFilteredQtyByItemCatDescrAndUomNos("Elastic Rail Clips", sDate, eDate, vCode, zCode));

                CompletableFuture<Double> cfQtyMt = CompletableFuture.supplyAsync(() -> poItemRepository
                                .sumFilteredQtyByItemCatDescrAndUomMt("Elastic Rail Clips", sDate, eDate, vCode, zCode));

                CompletableFuture<List<Object[]>> cfFinalResults = skipErc
                                ? CompletableFuture.completedFuture((List<Object[]>) null)
                                : CompletableFuture.supplyAsync(() -> {
                        return finalCumulativeResultsRepository.sumFinalAcceptedAndRejectedRevisedLogic(
                                        parsedStartDate, parsedEndDate, vCode, zCode);
                });

                CompletableFuture<Double> cfAvgProd = skipErc
                                ? CompletableFuture.completedFuture(0.0)
                                : CompletableFuture.supplyAsync(
                                () -> getAvgProductionPerDayWithFilters(parsedStartDate, parsedEndDate, vCode, zCode));

                CompletableFuture<Double> cfProcRej = skipErc
                                ? CompletableFuture.completedFuture(0.0)
                                : CompletableFuture.supplyAsync(
                                () -> calculateProcessRejectionPercentageRevisedLogicWithFilters(parsedStartDate,
                                                parsedEndDate, vCode, zCode));

                CompletableFuture<List<Object[]>> cfFinalRejResults = skipErc
                                ? CompletableFuture.completedFuture((List<Object[]>) null)
                                : CompletableFuture.supplyAsync(
                                () -> finalCumulativeResultsRepository.sumFinalRejectionWithFilters(parsedStartDate,
                                                parsedEndDate, vCode, zCode));

                CompletableFuture<List<Object[]>> cfRmRejResults = skipErc
                                ? CompletableFuture.completedFuture((List<Object[]>) null)
                                : CompletableFuture.supplyAsync(
                                () -> rmHeatFinalResultRepository.sumRmRejectionWithFilters(parsedStartDate,
                                                parsedEndDate, vCode, zCode));

                // Sleeper vendor filter by the vendor's own code: a name contained in another vendor's name
                // (BG SLEEPER / B G SLEEPER WORKS) must not pull in that vendor's POs through the name LIKE matching.
                String sleeperVCode = vCode;
                if (!vCode.isBlank() && !"all".equalsIgnoreCase(vCode.trim())) {
                        List<String> codes = sleeperVendorPlantRepository.findVendorCodesByExactCompanyName(vCode.replace("+", " ").trim());
                        if (codes.size() == 1) sleeperVCode = codes.get(0);
                }
                final String sVCode = sleeperVCode;
                CompletableFuture<Long> cfSleeperPoIssued = CompletableFuture.supplyAsync(() -> poHeaderRepository
                                .countFilteredPoByItemCatDescr("PSC Mainline Sleeper", sDate, eDate, sVCode, zCode));

                CompletableFuture<Long> cfSleeperQtyNos = CompletableFuture.supplyAsync(() -> {
                        Long res = poItemRepository.sumFilteredQtyByItemCatDescrAndUomNos("PSC Mainline Sleeper", sDate,
                                        eDate, sVCode, zCode);
                        return res != null ? res : 0L;
                });

                CompletableFuture<Long> cfSleeperQtySet = CompletableFuture.supplyAsync(() -> {
                        Long res = poItemRepository.sumFilteredQtyByItemCatDescrAndUomSet("PSC Mainline Sleeper", sDate,
                                        eDate, sVCode, zCode);
                        return res != null ? res : 0L;
                });

                CompletableFuture<Long> cfRailPadPoIssued = CompletableFuture.supplyAsync(() -> poHeaderRepository
                                .countFilteredPoByItemCatDescr("Rail Pads", sDate, eDate, vCode, zCode));

                CompletableFuture<Long> cfRailPadQtyNos = CompletableFuture.supplyAsync(() -> {
                        Long res = poItemRepository.sumFilteredQtyByItemCatDescrAndUomNos("Rail Pads", sDate,
                                        eDate, vCode, zCode);
                        return res != null ? res : 0L;
                });

                CompletableFuture<Long> cfRailPadQtySet = CompletableFuture.supplyAsync(() -> {
                        Long res = poItemRepository.sumFilteredQtyByItemCatDescrAndUomSet("Rail Pads", sDate,
                                        eDate, vCode, zCode);
                        return res != null ? res : 0L;
                });

                CompletableFuture<List<Object[]>> cfCallCounts = CompletableFuture
                                .supplyAsync(() -> railWorkflowTransactionRepository.getFilteredRailPadInspectionCallCounts(vCode, zCode, parsedStartDate, parsedEndDate));

                CompletableFuture<Long> cfSleeperIcIssued = CompletableFuture.supplyAsync(() -> {
                        Long count = sleeperWorkflowRepository.countSleeperIcIssuedSmart(
                                        (vCode == null || vCode.trim().isEmpty()) ? null : vCode,
                                        (zCode == null || zCode.trim().isEmpty()) ? null : zCode,
                                        parsedStartDate != null ? parsedStartDate.atStartOfDay() : null,
                                        parsedEndDate != null ? parsedEndDate.atTime(23, 59, 59) : null);
                        return count != null ? count : 0L;
                });

                CompletableFuture<RailPadFinalInspectionSummaryDto> cfFinalSummary = CompletableFuture
                                .supplyAsync(() -> getRailPadFinalInspectionSummary(vCode, zCode, startDateStr, endDateStr));

                // Rail Pad process rejection: RPP calls sent to IBS (same source & filters as the
                // "Process Accepted" card) — row: [0] accepted, [1] rejected, [2] manufactured
                CompletableFuture<long[]> cfRpProcessSummary = CompletableFuture.supplyAsync(() -> {
                        List<Object[]> rows = railWorkflowTransactionRepository.getRailPadProcessInspectionSummary(
                                        vCode, zCode,
                                        (startDateStr == null || startDateStr.trim().isEmpty()) ? null : parsedStartDate.atStartOfDay(),
                                        (endDateStr == null || endDateStr.trim().isEmpty()) ? null : parsedEndDate.atTime(23, 59, 59));
                        long rej = 0L, manuf = 0L;
                        if (rows != null && !rows.isEmpty() && rows.get(0) != null) {
                                Object[] r = rows.get(0);
                                rej = r[1] != null ? ((Number) r[1]).longValue() : 0L;
                                manuf = (r.length > 2 && r[2] != null) ? ((Number) r[2]).longValue() : 0L;
                        }
                        return new long[] { rej, manuf };
                });

                CompletableFuture<Long> cfTotalRejection = cfRpProcessSummary.thenApply(a -> a[0]);

                CompletableFuture<Long> cfProductionDeclared = cfRpProcessSummary.thenApply(a -> a[1]);

                java.time.LocalDate thirtyDaysAgoDate = java.time.LocalDate.now().minusDays(30);
                CompletableFuture<Long> cfRpPiecesSum = CompletableFuture
                                .supplyAsync(() -> railIEProductionVerificationRepository
                                                .sumTotalPiecesProducedLast30Days(thirtyDaysAgoDate));

                CompletableFuture<Long> cfRpPlantCount = CompletableFuture
                                .supplyAsync(() -> railIEProductionVerificationRepository
                                                .countDistinctPlantDaysLast30Days(thirtyDaysAgoDate));

                // Wait for all futures to complete
                CompletableFuture.allOf(cfPoIssued, cfQtyNos, cfQtyMt, cfFinalResults, cfAvgProd,
                                cfProcRej, cfFinalRejResults, cfRmRejResults, cfSleeperPoIssued,
                                cfSleeperQtyNos, cfSleeperQtySet, cfSleeperIcIssued, cfRailPadPoIssued, cfRailPadQtyNos,
                                cfRailPadQtySet, cfCallCounts, cfFinalSummary, cfTotalRejection,
                                cfProductionDeclared, cfRpPiecesSum, cfRpPlantCount).join();

                // ── Collect results
                // ───────────────────────────────────────────────────────────
                long poIssued = cfPoIssued.join();
                Long qtyNos = cfQtyNos.join();
                Double qtyMt = cfQtyMt.join();
                List<Object[]> finalData = cfFinalResults.join();
                long finalQtyPassed = 0L;
                double finalQtyMtPassed = 0.0;
                if (finalData != null && !finalData.isEmpty() && finalData.get(0) != null) {
                        Object[] row = finalData.get(0);
                        finalQtyPassed = row[0] != null ? ((Number) row[0]).longValue() : 0L;
                        finalQtyMtPassed = (row.length > 2 && row[2] != null) ? ((Number) row[2]).doubleValue() : 0.0;
                }
                double avgProductionPerDayWithFilters = cfAvgProd.join();
                double processRejectionPctValue = cfProcRej.join();

                List<Object[]> finalRejResults = cfFinalRejResults.join();
                double finalRejectionPctValue = 0.0;
                if (finalRejResults != null && !finalRejResults.isEmpty() && finalRejResults.get(0) != null) {
                        Object[] row = finalRejResults.get(0);
                        double rejected = row[0] != null ? ((Number) row[0]).doubleValue() : 0.0;
                        double offered = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;
                        if (offered > 0) {
                                finalRejectionPctValue = (rejected * 100.0) / offered;
                        }
                }

                List<Object[]> rmRejResults = cfRmRejResults.join();
                double rmRejectionPctValue = 0.0;
                if (rmRejResults != null && !rmRejResults.isEmpty() && rmRejResults.get(0) != null) {
                        Object[] row = rmRejResults.get(0);
                        double rejected = row[0] != null ? ((Number) row[0]).doubleValue() : 0.0;
                        double offered = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;
                        if (offered > 0) {
                                rmRejectionPctValue = (rejected * 100.0) / offered;
                        }
                }

                List<Object[]> callCounts = cfCallCounts.join();
                long underInspectionCount = 0L;
                long pendingCount = 0L;
                if (callCounts != null && !callCounts.isEmpty() && callCounts.get(0) != null) {
                        Object[] row = callCounts.get(0);
                        underInspectionCount = row[0] != null ? ((Number) row[0]).longValue() : 0L;
                        pendingCount = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                }

                RailPadFinalInspectionSummaryDto finalSummary = cfFinalSummary.join();
                long totalRejection = cfTotalRejection.join();
                long finalRejection = finalSummary.getRejectedQtyNos() + finalSummary.getRejectedQtySet();
                long productionDeclared = cfProductionDeclared.join();
                double railPadRejPercentage = 0.0;
                if (productionDeclared > 0) {
                        railPadRejPercentage = (double) (totalRejection + finalRejection) * 100.0
                                        / (double) productionDeclared;
                }

                Long rpPiecesSum = cfRpPiecesSum.join();
                Long rpPlantCount = cfRpPlantCount.join();
                double railPadAvg = 0.0;
                if (rpPiecesSum != null && rpPiecesSum > 0 && rpPlantCount != null && rpPlantCount > 0) {
                        railPadAvg = rpPiecesSum / (double) rpPlantCount;
                }

                // ── Build DTO
                // ─────────────────────────────────────────────────────────────────
                DashboardSummaryDto dto = new DashboardSummaryDto();
                dto.setPoIssued(poIssued);
                dto.setPoQuantityNos(qtyNos != null ? qtyNos : 0L);
                dto.setPoQuantityMt(qtyMt != null ? qtyMt : 0.0);
                dto.setFinalInspectionQuantity(finalQtyPassed);
                dto.setFinalInspectionQuantityMt(finalQtyMtPassed);
                dto.setAvgProductionPerDay(avgProductionPerDayWithFilters);
                dto.setProcessRejectionPercentage(processRejectionPctValue);
                dto.setFinalRejectionPercentage(finalRejectionPctValue);
                dto.setRmRejectionPercentage(rmRejectionPctValue);
                dto.setSleeperPoIssued(cfSleeperPoIssued.join());
                dto.setSleeperPoQuantityNos(cfSleeperQtyNos.join() != null ? cfSleeperQtyNos.join() : 0L);
                dto.setSleeperPoQuantitySet(cfSleeperQtySet.join() != null ? cfSleeperQtySet.join() : 0L);
                dto.setSleeperIcIssued(cfSleeperIcIssued.join());
                dto.setRailPadPoIssued(cfRailPadPoIssued.join());
                dto.setRailPadPoQuantityNos(cfRailPadQtyNos.join() != null ? cfRailPadQtyNos.join() : 0L);
                dto.setRailPadPoQuantitySet(cfRailPadQtySet.join() != null ? cfRailPadQtySet.join() : 0L);
                dto.setUnderInspectionCalls(underInspectionCount);
                dto.setPendingCalls(pendingCount);
                dto.setRejectedInProcess(totalRejection);
                dto.setRejectedInFinal(finalRejection);
                dto.setTotalProcessProduced(productionDeclared);
                dto.setRailPadRejectionPercentage(Math.round(railPadRejPercentage * 100.0) / 100.0);
                dto.setRailPadAvgProductionPerDay(Math.round(railPadAvg * 100.0) / 100.0);
                dto.setTotalAcceptedNos(finalSummary.getAcceptedQtyNos());
                dto.setTotalAcceptedSet(finalSummary.getAcceptedQtySet());
                dto.setTotalRejectedNos(finalSummary.getRejectedQtyNos());
                dto.setTotalRejectedSet(finalSummary.getRejectedQtySet());

                return dto;

        }

        public List<String> getProcessIcNumbersByUserId(Long userId) {

                List<String> icNumbers = inspectionCallRepository.findIcNumbersByUserId(userId);

                if (icNumbers == null || icNumbers.isEmpty()) {

                        throw new RuntimeException("No IC Numbers found for this user");

                }

                return icNumbers;

        }

        @Override

        public double getAvgProductionPerDay() {
                return calculateAvgProductionPerDayNewLogic();
        }

        @Override
        public double getAvgProductionPerDayWithFilters(java.time.LocalDate startDate, java.time.LocalDate endDate,
                        String vendorPlantCode, String zonalRailway) {
                return calculateAvgProductionPerDayNewLogicWithFilters(startDate, endDate, vendorPlantCode,
                                zonalRailway);
        }

        @Override
        public List<StageRejectionDto> getStageWiseRejection(String startDate, String endDate) {
                return getStageWiseRejection();
        }

        public List<StageRejectionDto> getStageWiseRejection() {

                List<StageRejectionDto> data = new ArrayList<>();

                // Using last 30 days for dynamic stats (consistent with dashboard summary)

                LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);

                // 1. Raw Material Rejection

                List<Object[]> rmResults = rmHeatFinalResultRepository.sumRmRejectionLast30Days(thirtyDaysAgo);

                double rmVal = 0.0;

                if (rmResults != null && !rmResults.isEmpty() && rmResults.get(0) != null) {

                        Object[] row = rmResults.get(0);

                        double rejected = row[0] != null ? ((Number) row[0]).doubleValue() : 0.0;

                        double offered = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;

                        if (offered > 0)

                                rmVal = (rejected * 100.0) / offered;

                }

                data.add(new StageRejectionDto("Raw Material", Math.round(rmVal * 100.0) / 100.0, "#2563eb"));

                // 2. Process Rejection (Revised Logic)

                double procVal = calculateProcessRejectionPercentageRevisedLogic(thirtyDaysAgo);

                data.add(new StageRejectionDto("Process", Math.round(procVal * 100.0) / 100.0, "#f59e0b"));

                // 3. Final Rejection

                List<Object[]> finalResults = finalCumulativeResultsRepository

                                .sumFinalRejectionLast30Days(thirtyDaysAgo);

                double finalVal = 0.0;

                if (finalResults != null && !finalResults.isEmpty() && finalResults.get(0) != null) {

                        Object[] row = finalResults.get(0);

                        double rejected = row[0] != null ? ((Number) row[0]).doubleValue() : 0.0;

                        double offered = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;

                        if (offered > 0)

                                finalVal = (rejected * 100.0) / offered;

                }

                data.add(new StageRejectionDto("Final", Math.round(finalVal * 100.0) / 100.0, "#ef4444"));

                return data;

        }

        @Override
        public List<StageRejectionDto> getManufacturerRejection(String startDate, String endDate) {
                return getManufacturerRejection();
        }

        public List<StageRejectionDto> getManufacturerRejection() {

                List<StageRejectionDto> data = new ArrayList<>();

                LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);

                // Updated logic: Join process_line_final_result with inventory_entries via
                // heat_number

                // to calculate MPI rejection % based on supplier_name.

                List<Object[]> results = processLineFinalResultRepository.findMpiRejectionBySupplier(thirtyDaysAgo);

                // Define colors for the chart

                String[] colors = { "#ef4444", "#f59e0b", "#10b981", "#3b82f6", "#8b5cf6" };

                if (results != null) {

                        for (int i = 0; i < results.size(); i++) {

                                Object[] row = results.get(i);

                                String name = row[0] != null ? row[0].toString() : "Unknown";

                                double percentage = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;

                                // Color mapping: highest rejection is more red/alarming

                                String color = i < colors.length ? colors[i] : "#64748b";

                                data.add(new StageRejectionDto(name, Math.round(percentage * 100.0) / 100.0, color));

                        }

                }

                return data;

        }

        @Override
        public ProcessPerformanceResponseDto getProcessPerformance(String startDate, String endDate) {
                return getProcessPerformance();
        }

        public ProcessPerformanceResponseDto getProcessPerformance() {

                LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);

                java.util.Date thirtyDaysAgoDate = java.util.Date

                                .from(thirtyDaysAgo.atZone(java.time.ZoneId.systemDefault()).toInstant());

                List<Object[]> topResults = processLineFinalResultRepository

                                .findTop5ProcessPerformanceRevisedLogic(thirtyDaysAgo);

                List<Object[]> worstResults = processLineFinalResultRepository

                                .findWorst5ProcessPerformanceRevisedLogic(thirtyDaysAgo);

                List<StageRejectionDto> topList = new ArrayList<>();

                List<StageRejectionDto> worstList = new ArrayList<>();

                // Success colors (Greenish)

                String[] successColors = { "#10b981", "#34d399", "#6ee7b7", "#a7f3d0", "#d1fae5" };

                // Defect colors (Reddish)

                String[] defectColors = { "#ef4444", "#f87171", "#fca5a5", "#fecaca", "#fee2e2" };

                if (topResults != null) {

                        for (int i = 0; i < topResults.size(); i++) {

                                Object[] row = topResults.get(i);

                                String name = row[0] != null ? row[0].toString() : "Unknown";

                                double percentage = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;

                                String color = i < successColors.length ? successColors[i] : "#10b981";

                                topList.add(new StageRejectionDto(name, Math.round(percentage * 100.0) / 100.0, color));

                        }

                }

                if (worstResults != null) {

                        for (int i = 0; i < worstResults.size(); i++) {

                                Object[] row = worstResults.get(i);

                                String name = row[0] != null ? row[0].toString() : "Unknown";

                                double percentage = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;

                                String color = i < defectColors.length ? defectColors[i] : "#ef4444";

                                worstList.add(new StageRejectionDto(name, Math.round(percentage * 100.0) / 100.0,

                                                color));

                        }

                }

                return new ProcessPerformanceResponseDto(topList, worstList);

        }

        @Override

        public List<StageRejectionDto> getDailyRejectionTrend(String startDate, String endDate) {

                List<StageRejectionDto> trend = new ArrayList<>();

                try {

                        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd");

                        LocalDateTime lStart;

                        LocalDateTime lEnd;

                        if (startDate != null && !startDate.isEmpty() && endDate != null && !endDate.isEmpty()) {

                                java.util.Date start = sdf.parse(startDate);

                                java.util.Date end = sdf.parse(endDate);

                                lStart = start.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()

                                                .with(java.time.LocalTime.MIN);

                                lEnd = end.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()

                                                .with(java.time.LocalTime.MAX);

                        } else {

                                lEnd = LocalDateTime.now();

                                lStart = lEnd.minusDays(30).with(java.time.LocalTime.MIN);

                        }

                        List<Object[]> results = processLineFinalResultRepository

                                        .findDailyRejectionTrendRevisedLogic(lStart, lEnd);

                        if (results != null) {

                                for (Object[] row : results) {

                                        String date = row[0] != null ? row[0].toString() : "Unknown";

                                        double percentage = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;

                                        trend.add(new StageRejectionDto(date, Math.round(percentage * 100.0) / 100.0,

                                                        "#8b5cf6"));

                                }

                        }

                } catch (Exception e) {

                        e.printStackTrace();

                }

                return trend;

        }

        @Override

        public List<StageRejectionDto> getManufacturingStepWiseRejection(String startDate, String endDate) {

                List<StageRejectionDto> breakdown = new ArrayList<>();

                LocalDate sDate = CommonUtils.parseDateFlexible(startDate, LocalDate.now().minusDays(30));
                LocalDate eDate = CommonUtils.parseDateFlexible(endDate, LocalDate.now());
                LocalDateTime fromDate = sDate.atStartOfDay();
                LocalDateTime toDate = eDate.atTime(23, 59, 59);
                List<Object[]> results = processLineFinalResultRepository.sumStepWiseRejection(fromDate, toDate);
                if (results != null && !results.isEmpty()) {

                        Object[] row = results.get(0);

                        double shearing = row[0] != null ? ((Number) row[0]).doubleValue() : 0.0;

                        double turning = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;

                        double mpi = row[2] != null ? ((Number) row[2]).doubleValue() : 0.0;

                        double forging = row[3] != null ? ((Number) row[3]).doubleValue() : 0.0;

                        double quenching = row[4] != null ? ((Number) row[4]).doubleValue() : 0.0;

                        double tempering = row[5] != null ? ((Number) row[5]).doubleValue() : 0.0;

                        double totalRejection = shearing + turning + mpi + forging + quenching + tempering;

                        // Define consistent colors from the design

                        String[] colors = { "#3b82f6", "#f59e0b", "#8b5cf6", "#ef4444", "#10b981", "#06b6d4" };

                        if (totalRejection > 0) {

                                breakdown.add(new StageRejectionDto("Shearing",

                                                Math.round((shearing * 100.0) / totalRejection * 100.0) / 100.0,

                                                colors[0]));

                                breakdown.add(new StageRejectionDto("Turning",

                                                Math.round((turning * 100.0) / totalRejection * 100.0) / 100.0,

                                                colors[1]));

                                breakdown.add(new StageRejectionDto("MPI",

                                                Math.round((mpi * 100.0) / totalRejection * 100.0) / 100.0, colors[2]));

                                breakdown.add(new StageRejectionDto("Forging",

                                                Math.round((forging * 100.0) / totalRejection * 100.0) / 100.0,

                                                colors[3]));

                                breakdown.add(new StageRejectionDto("Quenching",

                                                Math.round((quenching * 100.0) / totalRejection * 100.0) / 100.0,

                                                colors[4]));

                                breakdown.add(new StageRejectionDto("Tempering",

                                                Math.round((tempering * 100.0) / totalRejection * 100.0) / 100.0,

                                                colors[5]));

                        } else {

                                // Return zeroed data if no rejections found

                                breakdown.add(new StageRejectionDto("Shearing", 0.0, colors[0]));

                                breakdown.add(new StageRejectionDto("Turning", 0.0, colors[1]));

                                breakdown.add(new StageRejectionDto("MPI", 0.0, colors[2]));

                                breakdown.add(new StageRejectionDto("Forging", 0.0, colors[3]));

                                breakdown.add(new StageRejectionDto("Quenching", 0.0, colors[4]));

                                breakdown.add(new StageRejectionDto("Tempering", 0.0, colors[5]));

                        }

                }

                return breakdown;

        }

        @Override
        public List<InspectionCallStatusDto> getInspectionCallStatus(String vendorPlantCode, String zonalRailway,
                        String startDate, String endDate) {
                return getInspectionCallStatus(vendorPlantCode, zonalRailway, startDate, endDate, null);
        }

        @Override
        public List<InspectionCallStatusDto> getInspectionCallStatus(String vendorPlantCode, String zonalRailway,
                        String startDate, String endDate, String product) {
                boolean isRailPad = (product != null
                                && (product.equalsIgnoreCase("RailPad") || product.equalsIgnoreCase("Rail Pad"))) ||
                                (vendorPlantCode != null && (vendorPlantCode.contains("/") ||
                                                railVendorPlantsRepository.existsByPlantId(vendorPlantCode) ||
                                                railVendorPlantsRepository.existsByVendorCode(vendorPlantCode)));

                if (isRailPad) {
                        return getRailPadStagewiseCallCounts(vendorPlantCode, zonalRailway, startDate, endDate);
                }

                boolean isSleeper = (product != null
                                && (product.equalsIgnoreCase("Sleeper") || product.equalsIgnoreCase("PSC Mainline Sleeper")));
                if (isSleeper) {
                        return getSleeperStagewiseCallCounts(vendorPlantCode, zonalRailway, startDate, endDate);
                }

                return getInspectionCallStatusWithExclLogic(vendorPlantCode, zonalRailway, startDate, endDate);
        }

        private List<InspectionCallStatusDto> getSleeperStagewiseCallCounts(String vendorPlantCode,
                        String zonalRailway, String startDateStr, String endDateStr) {
                // Counts only (no detail rows). Open calls were never limited by the date range, so null dates here.
                long underInspection = 0;
                long pending = 0;
                List<Object[]> counts = sleeperWorkflowRepository.countSleeperInspectionCallStatusFiltered(
                                vendorPlantCode == null ? "" : vendorPlantCode,
                                zonalRailway == null ? "" : zonalRailway, null, null);
                if (counts != null && !counts.isEmpty() && counts.get(0) != null) {
                        Object[] r = counts.get(0);
                        underInspection = r.length > 0 && r[0] != null ? ((Number) r[0]).longValue() : 0L;
                        pending = r.length > 1 && r[1] != null ? ((Number) r[1]).longValue() : 0L;
                }

                List<InspectionCallStatusDto> list = new ArrayList<>();
                list.add(new InspectionCallStatusDto("Total", underInspection, pending));
                list.add(new InspectionCallStatusDto("Process", 0, 0));
                list.add(new InspectionCallStatusDto("Final", underInspection, pending));
                return list;
        }

        // ================= NEW LOGIC FOR PROCESS REJECTION % =================

        // Logic: (Total pieces rejected (from shearing to tempering) / Total pieces

        // produced in Shearing) * 100

        // Added at the bottom for clarity as requested.

        private double calculateProcessRejectionPercentageNewLogic(LocalDateTime thirtyDaysAgo) {

                List<Object[]> results = processLineFinalResultRepository

                                .sumProcessRejectionNewLogicLast30Days(thirtyDaysAgo);

                if (results != null && !results.isEmpty() && results.get(0) != null) {

                        Object[] row = results.get(0);

                        double rejected = row[0] != null ? ((Number) row[0]).doubleValue() : 0.0;

                        double shearingProduced = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;

                        if (shearingProduced > 0) {

                                return (rejected * 100.0) / shearingProduced;

                        }

                }

                return 0.0;

        }

        // ================= NEW LOGIC FOR AVG PRODUCTION / DAY =================

        // Logic: (Sum of total tempering produced in the last 30 days / active
        // production days in the last 30 days)

        private double calculateAvgProductionPerDayNewLogic() {
                LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
                Long temperingSum = processLineFinalResultRepository.sumTemperingManufacturedLast30Days(thirtyDaysAgo);
                if (temperingSum == null || temperingSum == 0) {
                        return 0.0;
                }
                Long activeDays = processLineFinalResultRepository.countDistinctProductionDaysLast30Days(thirtyDaysAgo);
                if (activeDays == null || activeDays == 0) {
                        return 0.0;
                }
                return temperingSum / (double) activeDays;
        }

        private double calculateAvgProductionPerDayNewLogicWithFilters(java.time.LocalDate startDate,
                        java.time.LocalDate endDate, String vendorPlantCode, String zonalRailway) {
                Long temperingSum = processLineFinalResultRepository.sumTemperingManufacturedWithFilters(startDate,
                                endDate, vendorPlantCode, zonalRailway);
                if (temperingSum == null || temperingSum == 0) {
                        return 0.0;
                }
                Long activeDays = processLineFinalResultRepository.countDistinctProductionDaysWithFilters(startDate,
                                endDate, vendorPlantCode, zonalRailway);
                if (activeDays == null || activeDays == 0) {
                        return 0.0;
                }
                return temperingSum / (double) activeDays;
        }

        // ===== NEW: Pareto Analysis – Top 10 Rejection Parameters (all process stages)

        // =====

        private volatile java.util.List<StageRejectionDto> paretoAnalysisCache = null;
        private volatile long paretoCacheLastUpdated = 0;

        @Override
        public List<StageRejectionDto> getParetoAnalysis(String startDate, String endDate) {
                if (paretoAnalysisCache == null || System.currentTimeMillis() - paretoCacheLastUpdated > 300000) {
                        synchronized (this) {
                                if (paretoAnalysisCache == null
                                                || System.currentTimeMillis() - paretoCacheLastUpdated > 300000) {

                                        LocalDate sDate = CommonUtils.parseDateFlexible(startDate, LocalDate.now().minusDays(30));
                                        LocalDate eDate = CommonUtils.parseDateFlexible(endDate, LocalDate.now());
                                        LocalDateTime lStart = sDate.atStartOfDay();
                                        LocalDateTime lEnd = eDate.atTime(23, 59, 59);

                                        List<Object[]> rows = processLineFinalResultRepository
                                                        .getParetoAnalysisRejections(lStart, lEnd);

                                        // List<Object[]> rows =
                                        // processLineFinalResultRepository.getParetoAnalysisRejections(startDate,endDate);
                                        List<StageRejectionDto> result = new ArrayList<>();
                                        if (rows != null && !rows.isEmpty()) {
                                                String[] palette = { "#2563eb", "#f59e0b", "#ef4444", "#10b981",
                                                                "#8b5cf6",
                                                                "#06b6d4", "#f97316", "#ec4899", "#84cc16", "#14b8a6" };
                                                // long grandTotal = rows.stream()
                                                // .mapToLong(r -> r[1] != null ? ((Number) r[1]).longValue() : 0)
                                                // .sum();
                                                // Fetch grand total of ALL defects (not just Top 10)
                                                Long grandTotalObj = processLineFinalResultRepository
                                                                .getTotalDefects(lStart, lEnd);

                                                long grandTotal = grandTotalObj != null ? grandTotalObj : 0;
                                                long runningTotal = 0;
                                                for (int i = 0; i < rows.size(); i++) {
                                                        Object[] row = rows.get(i);
                                                        String name = (String) row[0];
                                                        long count = row[1] != null ? ((Number) row[1]).longValue() : 0;

                                                        double percentage = grandTotal > 0
                                                                        ? (count * 100.0 / grandTotal)
                                                                        : 0;

                                                        runningTotal += count;
                                                        double cumulative = grandTotal > 0
                                                                        ? (runningTotal * 100.0 / grandTotal)
                                                                        : 0;
                                                        StageRejectionDto dto = new StageRejectionDto(name,
                                                                        (double) count,
                                                                        palette[i % palette.length]);
                                                        dto.setCumulative(Math.round(cumulative * 10.0) / 10.0);
                                                        dto.setPercentage(
                                                                        Math.round(percentage * 10.0) / 10.0);
                                                        result.add(dto);
                                                }
                                        }
                                        paretoAnalysisCache = result;
                                        paretoCacheLastUpdated = System.currentTimeMillis();
                                }
                        }
                }
                return paretoAnalysisCache;
        }

        @Override

        public List<StageRejectionDto> getParetoAnalysis(String startDate, String endDate, String product) {

                if (product != null
                                && (product.equalsIgnoreCase("Rail Pad") || product.equalsIgnoreCase("Rail Pads"))) {

                        List<StageRejectionDto> result = new ArrayList<>();

                        try {

                                java.time.LocalDateTime lStart = null;

                                java.time.LocalDateTime lEnd = null;

                                if (startDate != null && !startDate.isEmpty() && endDate != null
                                                && !endDate.isEmpty()) {

                                        lStart = java.time.LocalDate.parse(startDate).atStartOfDay();

                                        lEnd = java.time.LocalDate.parse(endDate).atTime(23, 59, 59);

                                } else {

                                        lEnd = java.time.LocalDateTime.now();

                                        lStart = lEnd.minusMonths(6).with(java.time.LocalTime.MIN);

                                }

                                List<Object[]> rows = railIEProductionVerificationRepository
                                                .findRailPadParetoAnalysisRejections(lStart, lEnd);

                                if (rows == null || rows.isEmpty()) {

                                        return result;

                                }

                                // Colours cycling through a vibrant palette

                                String[] palette = { "#2563eb", "#f59e0b", "#ef4444", "#10b981", "#8b5cf6",

                                                "#06b6d4", "#f97316", "#ec4899", "#84cc16", "#14b8a6" };

                                // Calculate total for cumulative % (Pareto line)

                                long grandTotal = rows.stream()

                                                .mapToLong(r -> r[1] != null ? ((Number) r[1]).longValue() : 0)

                                                .sum();

                                long runningTotal = 0;
                                int colorIndex = 0;
                                for (int i = 0; i < rows.size(); i++) {
                                        Object[] row = rows.get(i);
                                        String name = row[0] != null ? row[0].toString() : "Unknown";
                                        long count = row[1] != null ? ((Number) row[1]).longValue() : 0;
                                        if (count <= 0) {
                                                continue;
                                        }
                                        runningTotal += count;

                                        double cumulative = grandTotal > 0 ? (runningTotal * 100.0 / grandTotal) : 0;

                                        StageRejectionDto dto = new StageRejectionDto(name, (double) count,
                                                        palette[colorIndex % palette.length]);
                                        colorIndex++;
                                        dto.setCumulative(Math.round(cumulative * 10.0) / 10.0); // 1 decimal
                                        result.add(dto);
                                }

                        } catch (Exception e) {

                                e.printStackTrace();

                        }

                        return result;

                } else {

                        return getParetoAnalysis(startDate, endDate);

                }

        }

        // ===== NEW: Inspection Details – Accepted vs. Rejected (RM, Process, Final)

        // =====

        @Override

        public List<InspectionDetailsDto> getInspectionDetails() {

                return getInspectionDetails(null, null, null, null);

        }

        /**
         * 
         * Updated logic for Inspection Calls Status to exclude data related to
         * DummyPo_001.
         * 
         * This considers the requestId in workflow_transition that matches ic_number in
         * inspection_calls.
         * 
         */

        private List<InspectionCallStatusDto> getInspectionCallStatusWithExclLogic(String vendorPlantCode,
                        String zonalRailway, String startDate, String endDate) {

                // Check if vendorPlantCode belongs to Rail Pad (e.g. contains '/' or matches
                // Rail Pad vendor plant)
                boolean isRailPadVendor = vendorPlantCode != null && (vendorPlantCode.contains("/") ||
                                railVendorPlantsRepository.existsByPlantId(vendorPlantCode) ||
                                railVendorPlantsRepository.existsByVendorCode(vendorPlantCode));

                if (isRailPadVendor) {
                        return getRailPadStagewiseCallCounts(vendorPlantCode, zonalRailway, startDate, endDate);
                }

                String excludePo = "DummyPo_001";

                List<Object[]> results = workflowTransitionRepository.getInspectionCallStatusBreakdownExcludingDummyPo(
                                excludePo,
                                vendorPlantCode == null ? "" : vendorPlantCode,
                                zonalRailway == null ? "" : zonalRailway,
                                (startDate == null || startDate.isEmpty()) ? null : startDate,
                                (endDate == null || endDate.isEmpty()) ? null : endDate + " 23:59:59");

                List<InspectionCallStatusDto> list = new ArrayList<>();

                long totalUnder = 0;

                long totalPending = 0;

                if (results != null) {

                        for (Object[] row : results) {

                                String category = (String) row[0];

                                long under = row[1] != null ? ((Number) row[1]).longValue() : 0;

                                long pending = row[2] != null ? ((Number) row[2]).longValue() : 0;

                                list.add(new InspectionCallStatusDto(category, under, pending));

                                totalUnder += under;

                                totalPending += pending;

                        }

                }

                // Prepend Total category with aggregated results

                list.add(0, new InspectionCallStatusDto("Total", totalUnder, totalPending));

                return list;

        }

        private List<InspectionCallStatusDto> getRailPadStagewiseCallCounts(String vendorPlantCode,
                        String zonalRailway, String startDateStr, String endDateStr) {
                java.time.LocalDateTime startDate = (startDateStr == null || startDateStr.isEmpty()) ? null
                                : java.time.LocalDate.parse(startDateStr).atStartOfDay();
                java.time.LocalDateTime endDate = (endDateStr == null || endDateStr.isEmpty()) ? null
                                : java.time.LocalDate.parse(endDateStr).atTime(23, 59, 59);

                List<Object[]> raw = railWorkflowTransactionRepository.getRailPadStagewiseCallCountsRaw(
                                vendorPlantCode == null ? "" : vendorPlantCode,
                                zonalRailway == null ? "" : zonalRailway,
                                startDate, endDate);

                Map<String, long[]> map = new HashMap<>();
                map.put("Process", new long[] { 0, 0 });
                map.put("Final", new long[] { 0, 0 });

                long totalUnder = 0;
                long totalPending = 0;

                if (raw != null) {
                        for (Object[] row : raw) {
                                String stage = row[0] != null ? row[0].toString() : "";
                                long pending = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                                long under = row[2] != null ? ((Number) row[2]).longValue() : 0L;

                                if (map.containsKey(stage)) {
                                        map.put(stage, new long[] { under, pending });
                                }
                                totalUnder += under;
                                totalPending += pending;
                        }
                }

                List<InspectionCallStatusDto> list = new ArrayList<>();
                list.add(new InspectionCallStatusDto("Total", totalUnder, totalPending));
                long[] proc = map.get("Process");
                list.add(new InspectionCallStatusDto("Process", proc[0], proc[1]));
                long[] fin = map.get("Final");
                list.add(new InspectionCallStatusDto("Final", fin[0], fin[1]));

                return list;
        }

        // ================= REVISED LOGIC FOR PROCESS REJECTION % =================

        // Logic: (Total pieces rejected / Total pieces produced in Shearing) * 100

        // Uses the totalRejected field from process_line_final_result

        private double calculateProcessRejectionPercentageRevisedLogic(LocalDateTime thirtyDaysAgo) {
                List<Object[]> results = processLineFinalResultRepository
                                .sumProcessRejectionRevisedLogicLast30Days(thirtyDaysAgo);
                if (results != null && !results.isEmpty() && results.get(0) != null) {
                        Object[] row = results.get(0);
                        double rejected = row[0] != null ? ((Number) row[0]).doubleValue() : 0.0;
                        double shearingProduced = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;
                        if (shearingProduced > 0) {
                                return (rejected * 100.0) / shearingProduced;
                        }
                }
                return 0.0;
        }

        private double calculateProcessRejectionPercentageRevisedLogicWithFilters(LocalDate startDate,
                        LocalDate endDate, String vendorPlantCode, String zonalRailway) {
                List<Object[]> results = processLineFinalResultRepository
                                .sumProcessRejectionRevisedLogicWithFilters(startDate, endDate, vendorPlantCode,
                                                zonalRailway);
                if (results != null && !results.isEmpty() && results.get(0) != null) {
                        Object[] row = results.get(0);
                        double rejected = row[0] != null ? ((Number) row[0]).doubleValue() : 0.0;
                        double shearingProduced = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;
                        if (shearingProduced > 0) {
                                return (rejected * 100.0) / shearingProduced;
                        }
                }
                return 0.0;
        }

        @Override
        public List<InspectionDetailsDto> getInspectionDetails(String startDateStr, String endDateStr,
                        String vendorPlantCode, String zonalRailway) {
                return getInspectionDetails(startDateStr, endDateStr, vendorPlantCode, zonalRailway, null);
        }

        @Override
        public List<InspectionDetailsDto> getInspectionDetails(String startDateStr, String endDateStr,
                        String vendorPlantCode, String zonalRailway, String product) {
                if ("RailPad".equalsIgnoreCase(product) || "Rail Pad".equalsIgnoreCase(product) || "Rail Pads".equalsIgnoreCase(product)) {
                        return getRailPadInspectionDetails(startDateStr, endDateStr, vendorPlantCode, zonalRailway);
                }

                LocalDate startDate = (startDateStr != null && !startDateStr.trim().isEmpty())
                                ? LocalDate.parse(startDateStr)
                                : LocalDate.of(2000, 1, 1);

                LocalDate endDate = (endDateStr != null && !endDateStr.trim().isEmpty()) ? LocalDate.parse(endDateStr)
                                : LocalDate.now();

                String vendor = vendorPlantCode == null ? "" : vendorPlantCode;

                String zone = zonalRailway == null ? "" : zonalRailway;

                // Run RM, Process, Final queries in PARALLEL
                CompletableFuture<List<Object[]>> cfRm = CompletableFuture.supplyAsync(() -> rmHeatFinalResultRepository
                                .sumRmAcceptedAndRejectedRevisedLogic(startDate, endDate, vendor, zone));

                CompletableFuture<List<Object[]>> cfProc = CompletableFuture.supplyAsync(
                                () -> processLineFinalResultRepository.sumProcessAcceptedAndRejectedRevisedLogic(
                                                startDate, endDate, vendor, zone));

                CompletableFuture<List<Object[]>> cfFinal = CompletableFuture.supplyAsync(
                                () -> finalCumulativeResultsRepository.sumFinalAcceptedAndRejectedRevisedLogic(
                                                startDate, endDate, vendor, zone));

                CompletableFuture.allOf(cfRm, cfProc, cfFinal).join();

                List<Object[]> rmData = cfRm.join();
                double rmAcc = 0, rmRej = 0;
                if (rmData != null && !rmData.isEmpty()) {
                        Object[] row = rmData.get(0);
                        rmAcc = row[0] != null ? ((Number) row[0]).doubleValue() : 0;
                        rmRej = row[1] != null ? ((Number) row[1]).doubleValue() : 0;
                }

                List<Object[]> procData = cfProc.join();
                double procAcc = 0, procRej = 0;
                if (procData != null && !procData.isEmpty()) {
                        Object[] row = procData.get(0);
                        procAcc = row[0] != null ? ((Number) row[0]).doubleValue() : 0;
                        procRej = row[1] != null ? ((Number) row[1]).doubleValue() : 0;
                }

                List<Object[]> finalData = cfFinal.join();
                double finalAcc = 0, finalRej = 0;
                if (finalData != null && !finalData.isEmpty()) {
                        Object[] row = finalData.get(0);
                        finalAcc = row[0] != null ? ((Number) row[0]).doubleValue() : 0;
                        finalRej = row[1] != null ? ((Number) row[1]).doubleValue() : 0;
                }

                rmAcc = Math.round(rmAcc);
                rmRej = Math.round(rmRej);
                procAcc = Math.round(procAcc);
                procRej = Math.round(procRej);
                finalAcc = Math.round(finalAcc);
                finalRej = Math.round(finalRej);

                double totalAcc = rmAcc + procAcc + finalAcc;
                double totalRej = rmRej + procRej + finalRej;

                List<InspectionDetailsDto> result = new ArrayList<>();
                result.add(new InspectionDetailsDto("Total", (long) totalAcc, (long) totalRej));
                result.add(new InspectionDetailsDto("RM", (long) rmAcc, (long) rmRej));
                result.add(new InspectionDetailsDto("Process", (long) procAcc, (long) procRej));
                result.add(new InspectionDetailsDto("Final", (long) finalAcc, (long) finalRej));

                return result;

        }

        private List<InspectionDetailsDto> getRailPadInspectionDetails(String startDateStr, String endDateStr,
                        String vendorPlantCode, String zonalRailway) {
                LocalDateTime start = (startDateStr != null && !startDateStr.trim().isEmpty())
                                ? LocalDate.parse(startDateStr).atStartOfDay()
                                : null;
                LocalDateTime end = (endDateStr != null && !endDateStr.trim().isEmpty())
                                ? LocalDate.parse(endDateStr).atTime(23, 59, 59)
                                : null;

                List<Object[]> processSummary = railWorkflowTransactionRepository.getRailPadProcessInspectionSummary(
                                vendorPlantCode, zonalRailway, start, end);
                List<Object[]> finalSummary = railWorkflowTransactionRepository.getRailPadFinalInspectionSummary(
                                vendorPlantCode, zonalRailway, start, end);

                long procAccNos = 0, procAccSet = 0, procRejNos = 0, procRejSet = 0;
                if (processSummary != null && !processSummary.isEmpty() && processSummary.get(0) != null) {
                        Object[] row = processSummary.get(0);
                        procAccNos = row[0] != null ? ((Number) row[0]).longValue() : 0L;
                        procRejNos = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                }

                long finalAccNos = 0, finalAccSet = 0, finalRejNos = 0, finalRejSet = 0;
                if (finalSummary != null && !finalSummary.isEmpty() && finalSummary.get(0) != null) {
                        Object[] row = finalSummary.get(0);
                        finalAccNos = row[0] != null ? ((Number) row[0]).longValue() : 0L;
                        finalAccSet = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                        finalRejNos = row[2] != null ? ((Number) row[2]).longValue() : 0L;
                        finalRejSet = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                }

                List<InspectionDetailsDto> result = new ArrayList<>();
                result.add(new InspectionDetailsDto("Process", procAccNos + procAccSet, procRejNos + procRejSet, procAccNos, procAccSet, procRejNos, procRejSet));
                result.add(new InspectionDetailsDto("Final", finalAccNos + finalAccSet, finalRejNos + finalRejSet, finalAccNos, finalAccSet, finalRejNos, finalRejSet));

                return result;
        }

        @Override
        public InspectionDetailsDto getProcessOverallRejectionAllTime() {
                List<Object[]> procData = processLineFinalResultRepository.sumProcessAcceptedAndRejectedAllTime();
                double procAcc = 0, procRej = 0;
                if (procData != null && !procData.isEmpty()) {
                        Object[] row = procData.get(0);
                        procAcc = row[0] != null ? ((Number) row[0]).doubleValue() : 0;
                        procRej = row[1] != null ? ((Number) row[1]).doubleValue() : 0;
                }
                return new InspectionDetailsDto("Process", (long) Math.round(procAcc), (long) Math.round(procRej));
        }

        @Override

        public List<StageRejectionDto> getMonthlyRejectionTrend(String startDate, String endDate) {

                return getMonthlyRejectionTrend(startDate, endDate, "ERC");

        }

        @Override

        public List<StageRejectionDto> getMonthlyRejectionTrend(String startDate, String endDate, String product) {
                List<StageRejectionDto> trend = new ArrayList<>();
                try {
                        java.time.LocalDateTime lStart = null;
                        java.time.LocalDateTime lEnd = null;

                        if (startDate != null && !startDate.isEmpty() && endDate != null && !endDate.isEmpty()) {
                                lStart = java.time.LocalDate.parse(startDate).atStartOfDay();
                                lEnd = java.time.LocalDate.parse(endDate).atTime(23, 59, 59);
                        } else {
                                lEnd = java.time.LocalDateTime.now();
                                lStart = lEnd.minusMonths(6).with(java.time.LocalTime.MIN);
                        }

                        if (product != null && (product.equalsIgnoreCase("Rail Pad")
                                        || product.equalsIgnoreCase("Rail Pads"))) {
                                List<Object[]> results = railIEProductionVerificationRepository
                                                .findMonthlyRejectionTrend(lStart, lEnd);
                                List<Object[]> finalRejections = railFinalInspectionLotResultsRepository
                                                .findMonthlyFinalRejections(lStart, lEnd);

                                Map<String, Long> finalRejMap = new HashMap<>();
                                if (finalRejections != null) {
                                        for (Object[] row : finalRejections) {
                                                String my = row[0] != null ? row[0].toString().trim().toUpperCase() : "";
                                                long val = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                                                finalRejMap.put(my, val);
                                        }
                                }

                                if (results != null) {
                                        for (Object[] row : results) {
                                                String label = row[0] != null ? row[0].toString() : "Unknown";
                                                long processRejQty = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                                                long totalProduced = row[2] != null ? ((Number) row[2]).longValue() : 0L;
                                                double processPercentage = row[3] != null ? ((Number) row[3]).doubleValue() : 0.0;

                                                String key = label.trim().toUpperCase();
                                                long finalRejQty = finalRejMap.getOrDefault(key, 0L);

                                                double finalPct = 0.0;
                                                if (totalProduced > 0) {
                                                        finalPct = (double) finalRejQty * 100.0 / (double) totalProduced;
                                                        finalPct = Math.round(finalPct * 100.0) / 100.0;
                                                }

                                                double overallPct = Math.round((processPercentage + finalPct) * 100.0) / 100.0;
                                                double avgProd = totalProduced > 0 ? Math.round((totalProduced / 30.0) * 100.0) / 100.0 : 0.0;

                                                StageRejectionDto dto = new StageRejectionDto(label, processPercentage, "#10b981");
                                                dto.setFinalValue(finalPct);
                                                dto.setOverallValue(overallPct);
                                                dto.setProduced(totalProduced);
                                                dto.setProcessRejected(processRejQty);
                                                dto.setFinalRejected(finalRejQty);
                                                dto.setAvgProduction(avgProd);
                                                trend.add(dto);
                                        }
                                }

                        } else if (product != null && (product.equalsIgnoreCase("Sleeper")
                                        || product.equalsIgnoreCase("Sleepers"))) {
                                List<Object[]> prodResults = productionDeclarationRepository.findMonthlyProductionTrend(lStart, lEnd);
                                List<Object[]> demouldResults = demouldingDefectiveSleeperRepository.findMonthlyDemouldingRejections(lStart, lEnd);
                                List<Object[]> finalResults = sleeperFinalResultRepository.findMonthlyFinalRejections(lStart, lEnd);

                                Map<String, Long> demouldMap = new HashMap<>();
                                if (demouldResults != null) {
                                        for (Object[] row : demouldResults) {
                                                String my = row[0] != null ? row[0].toString().trim().toUpperCase() : "";
                                                long rej = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                                                demouldMap.put(my, rej);
                                        }
                                }

                                Map<String, Long> finalRejMap = new HashMap<>();
                                Map<String, Long> finalOfferedMap = new HashMap<>();
                                if (finalResults != null) {
                                        for (Object[] row : finalResults) {
                                                String my = row[0] != null ? row[0].toString().trim().toUpperCase() : "";
                                                long rej = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                                                long offered = row[5] != null ? ((Number) row[5]).longValue() : 0L;
                                                finalRejMap.put(my, rej);
                                                finalOfferedMap.put(my, offered);
                                        }
                                }

                                if (prodResults != null) {
                                        for (Object[] row : prodResults) {
                                                String label = row[0] != null ? row[0].toString() : "Unknown";
                                                long totalProduced = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                                                String key = label.trim().toUpperCase();

                                                long processRej = demouldMap.getOrDefault(key, 0L);
                                                long finalRej = finalRejMap.getOrDefault(key, 0L);
                                                long finalOffered = finalOfferedMap.getOrDefault(key, 0L);

                                                double procPct = totalProduced > 0 ? Math.round(((double) processRej * 100.0 / totalProduced) * 100.0) / 100.0 : 0.0;
                                                double finalPct = (finalOffered > 0) ? Math.round(((double) finalRej * 100.0 / finalOffered) * 100.0) / 100.0 
                                                        : (totalProduced > 0 ? Math.round(((double) finalRej * 100.0 / totalProduced) * 100.0) / 100.0 : 0.0);
                                                double overallPct = totalProduced > 0 ? Math.round(((double) (processRej + finalRej) * 100.0 / totalProduced) * 100.0) / 100.0 : 0.0;
                                                double avgProd = totalProduced > 0 ? Math.round((totalProduced / 30.0) * 100.0) / 100.0 : 0.0;

                                                StageRejectionDto dto = new StageRejectionDto(label, procPct, "#10b981");
                                                dto.setFinalValue(finalPct);
                                                dto.setOverallValue(overallPct);
                                                dto.setProduced(totalProduced);
                                                dto.setProcessRejected(processRej);
                                                dto.setFinalRejected(finalRej);
                                                dto.setAvgProduction(avgProd);
                                                trend.add(dto);
                                        }
                                }

                        } else {
                                // Default: ERC
                                List<Object[]> results = processLineFinalResultRepository.findMonthlyRejectionTrend(lStart, lEnd);
                                List<Object[]> finalResults = finalCumulativeResultsRepository.findMonthlyFinalRejectionTrend(lStart, lEnd);
                                List<Object[]> rmResults = rmHeatFinalResultRepository.findMonthlyRmRejectionTrend(lStart, lEnd);

                                Map<String, long[]> finalMap = new HashMap<>(); // [rej, offered]
                                if (finalResults != null) {
                                        for (Object[] row : finalResults) {
                                                String my = row[0] != null ? row[0].toString().trim().toUpperCase() : "";
                                                long rej = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                                                long offered = row[2] != null ? ((Number) row[2]).longValue() : 0L;
                                                finalMap.put(my, new long[]{rej, offered});
                                        }
                                }

                                Map<String, double[]> rmMap = new HashMap<>(); // [rej, offered]
                                if (rmResults != null) {
                                        for (Object[] row : rmResults) {
                                                String my = row[0] != null ? row[0].toString().trim().toUpperCase() : "";
                                                double rej = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;
                                                double offered = row[2] != null ? ((Number) row[2]).doubleValue() : 0.0;
                                                rmMap.put(my, new double[]{rej, offered});
                                        }
                                }

                                if (results != null) {
                                        for (Object[] row : results) {
                                                String label = row[0] != null ? row[0].toString() : "Unknown";
                                                long processRej = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                                                long totalProduced = row[2] != null ? ((Number) row[2]).longValue() : 0L;
                                                double procPct = row[3] != null ? ((Number) row[3]).doubleValue() : 0.0;
                                                double avgProd = totalProduced > 0 ? Math.round((totalProduced / 30.0) * 100.0) / 100.0 : 0.0;

                                                String key = label.trim().toUpperCase();
                                                long[] finData = finalMap.getOrDefault(key, new long[]{0L, 0L});
                                                long finRej = finData[0];
                                                long finOffered = finData[1];
                                                double finPct = (finOffered > 0) ? Math.round(((double) finRej * 100.0 / finOffered) * 100.0) / 100.0
                                                                : (totalProduced > 0 ? Math.round(((double) finRej * 100.0 / totalProduced) * 100.0) / 100.0 : 0.0);

                                                double[] rmData = rmMap.getOrDefault(key, new double[]{0.0, 0.0});
                                                double rmRej = rmData[0];
                                                double rmOffered = rmData[1];
                                                double rmPct = (rmOffered > 0) ? Math.round((rmRej * 100.0 / rmOffered) * 100.0) / 100.0 : 0.0;

                                                double overallPct = Math.round((procPct + finPct) * 100.0) / 100.0;

                                                StageRejectionDto dto = new StageRejectionDto(label, procPct, "#8b5cf6");
                                                dto.setFinalValue(finPct);
                                                dto.setRmValue(rmPct);
                                                dto.setOverallValue(overallPct);
                                                dto.setProduced(totalProduced);
                                                dto.setProcessRejected(processRej);
                                                dto.setFinalRejected(finRej);
                                                dto.setRmRejected((long) Math.round(rmRej));
                                                dto.setAvgProduction(avgProd);
                                                trend.add(dto);
                                        }
                                }
                        }

                } catch (Exception e) {
                        e.printStackTrace();
                }

                return trend;

        }

        // =========================================================================

        // FILTERED METRICS LOGIC (Calculated at the bottom for easy reference)

        // =========================================================================

        /**
         * 
         * Returns total PO count filtered by 'Elastic Rail Clips' category.
         * 
         */

        private long getFilteredPoIssuedCount() {

                return poHeaderRepository.countPoByItemCatDescr("Elastic Rail Clips");

        }

        /**
         * 
         * Returns total sum of quantity (Nos.) filtered by 'Elastic Rail Clips'
         * category.
         * 
         */

        private Long getFilteredPoQuantityNos() {

                return poItemRepository.sumQtyByItemCatDescrAndUomNos("Elastic Rail Clips");

        }

        /**
         * 
         * Returns total sum of quantity (MT) filtered by 'Elastic Rail Clips' category.
         * 
         */

        private Double getFilteredPoQuantityMt() {

                return poItemRepository.sumQtyByItemCatDescrAndUomMt("Elastic Rail Clips");

        }

        @Override

        public long getSleeperPoCount() {

                return poHeaderRepository.countPoByItemCatDescr("PSC Mainline Sleeper");

        }

        private Long getSleeperPoQuantityNos() {

                return poItemRepository.sumQtyByItemCatDescrAndUomNos("PSC Mainline Sleeper");

        }

        private Long getSleeperPoQuantitySet() {

                return poItemRepository.sumQtyByItemCatDescrAndUomSet("PSC Mainline Sleeper");

        }

        @Override
        public List<PoIssuedDetailDto> getPoIssuedDetails(String itemCatDescr, String vendorPlantCode,
                        String zonalRailway, String startDateStr, String endDateStr) {
                String vCode = vendorPlantCode == null ? "" : vendorPlantCode;
                String zCode = zonalRailway == null ? "" : zonalRailway;
                String startDStr = startDateStr == null ? "" : startDateStr;
                String endDStr = endDateStr == null ? "" : endDateStr;
                String catLower = itemCatDescr != null ? itemCatDescr.toLowerCase() : "";
                boolean isRailpad = catLower.contains("rail") && catLower.contains("pad");
                boolean isSleeper = catLower.contains("sleeper");
                boolean isErc = catLower.contains("clip") || catLower.contains("erc") || catLower.contains("elastic");

                java.time.LocalDateTime startDate = (startDStr != null && !startDStr.trim().isEmpty())
                                ? java.time.LocalDate.parse(startDStr.trim()).atStartOfDay()
                                : null;
                java.time.LocalDateTime endDate = (endDStr != null && !endDStr.trim().isEmpty())
                                ? java.time.LocalDate.parse(endDStr.trim()).atTime(23, 59, 59)
                                : null;

                // Sleeper: filter by the selected vendor's own code, so BG SLEEPER / B G SLEEPER WORKS are not merged
                if (isSleeper && !vCode.isBlank() && !"all".equalsIgnoreCase(vCode.trim())) {
                        List<String> codes = sleeperVendorPlantRepository.findVendorCodesByExactCompanyName(vCode.replace("+", " ").trim());
                        if (codes.size() == 1) vCode = codes.get(0);
                }
                List<Object[]> rawList = poItemRepository.fetchPoIssuedDetailsRaw(itemCatDescr, vCode, zCode, startDate,
                                endDate);
                rawList = rawList == null ? new ArrayList<>() : new ArrayList<>(rawList);   // older POs may be added below

                // Sleeper: Accepted Qty = quantity accepted on ICs issued in the selected period (same rule as the
                // Final Accepted card / IC Issued list), and POs issued earlier that got ICs in the period are listed
                // too, so the list adds up to the card.
                Map<String, Long> sleeperAcceptedInPeriod = new HashMap<>();
                if (isSleeper) {
                        List<Object[]> accRows = sleeperFinalResultRepository.sumFinalAcceptedByPoIssuedBetween(
                                        startDStr.isBlank() ? null : startDStr.trim(), endDStr.isBlank() ? null : endDStr.trim());
                        if (accRows != null) {
                                for (Object[] r : accRows) {
                                        if (r[0] == null || r[2] == null) continue;
                                        long q = ((Number) r[2]).longValue();
                                        if (q <= 0) continue;
                                        String key = r[0].toString().trim() + "_" + (r[1] != null ? r[1].toString() : "nos");
                                        sleeperAcceptedInPeriod.merge(key, q, Long::sum);
                                }
                        }
                        if (startDate != null || endDate != null) {
                                Set<String> listed = rawList.stream().map(r -> r[1] != null ? r[1].toString().trim() : "")
                                                .collect(Collectors.toSet());
                                Set<String> olderWithIcs = sleeperAcceptedInPeriod.keySet().stream()
                                                .map(k -> k.substring(0, k.lastIndexOf('_')))
                                                .filter(po -> !listed.contains(po))
                                                .collect(Collectors.toSet());
                                if (!olderWithIcs.isEmpty()) {
                                        // same vendor / zone filters, any PO date
                                        List<Object[]> anyDate = poItemRepository.fetchPoIssuedDetailsRaw(itemCatDescr, vCode, zCode, null, null);
                                        if (anyDate != null) {
                                                for (Object[] r : anyDate) {
                                                        if (r[1] != null && olderWithIcs.contains(r[1].toString().trim())) rawList.add(r);
                                                }
                                        }
                                }
                        }
                }
                if (rawList.isEmpty()) {
                        return Collections.emptyList();
                }

                // 1. Collect all unique PO numbers
                List<String> poNos = rawList.stream()
                                .map(r -> r[1] != null ? r[1].toString() : null)
                                .filter(Objects::nonNull)
                                .distinct()
                                .collect(Collectors.toList());

                // 2. Batch fetch accepted quantities across Railpad, ERC, Sleeper, and General Call
                Map<String, Long> acceptedQtyMap = new HashMap<>();

                if (!poNos.isEmpty()) {
                        // Railpad accepted quantities
                        if (isRailpad || (!isSleeper && !isErc)) {
                                List<Object[]> railpadRes = poItemRepository.findRailpadAcceptedQtyByPoNos(poNos);
                                if (railpadRes != null) {
                                        for (Object[] row : railpadRes) {
                                                if (row[0] != null && row[1] != null) {
                                                        acceptedQtyMap.put(row[0].toString(), ((Number) row[1]).longValue());
                                                }
                                        }
                                }
                        }

                        // ERC accepted quantities
                        if (isErc || (!isRailpad && !isSleeper)) {
                                List<Object[]> ercRes = poItemRepository.findErcAcceptedQtyByPoNos(poNos, vCode);
                                if (ercRes != null) {
                                        for (Object[] row : ercRes) {
                                                if (row[0] != null && row[1] != null) {
                                                        String po = row[0].toString().trim();
                                                        long qty = Math.max(((Number) row[1]).longValue(), 0L);
                                                        acceptedQtyMap.put(po, acceptedQtyMap.getOrDefault(po, 0L) + qty);
                                                }
                                        }
                                }
                        }

                        // Sleeper accepted quantities
                        if (!isSleeper && !isRailpad && !isErc) {
                                try {
                                        List<Object[]> sleeperRes = poItemRepository.findSleeperAcceptedQtyByPoNos(poNos);
                                        if (sleeperRes != null) {
                                                for (Object[] row : sleeperRes) {
                                                        if (row[0] != null && row[1] != null) {
                                                                String po = row[0].toString().trim();
                                                                long qty = ((Number) row[1]).longValue();
                                                                String rawUom = row.length > 2 && row[2] != null ? row[2].toString().trim().toLowerCase() : "";
                                                                String normUom = rawUom.startsWith("set") ? "set" : (rawUom.startsWith("no") ? "nos" : rawUom);
                                                                if (!normUom.isEmpty()) {
                                                                        acceptedQtyMap.put(po + "_" + normUom, acceptedQtyMap.getOrDefault(po + "_" + normUom, 0L) + qty);
                                                                }
                                                                acceptedQtyMap.put(po, acceptedQtyMap.getOrDefault(po, 0L) + qty);
                                                        }
                                                }
                                        }
                                } catch (Exception ex) {
                                        log.error("Error in findSleeperAcceptedQtyByPoNos: {}", ex.getMessage(), ex);
                                }
                                try {
                                        List<Object[]> genRes = poItemRepository.findGeneralAcceptedQtyByPoNos(poNos);
                                        if (genRes != null) {
                                                for (Object[] row : genRes) {
                                                        if (row[0] != null && row[1] != null) {
                                                                String po = row[0].toString().trim();
                                                                long qty = ((Number) row[1]).longValue();
                                                                if (!acceptedQtyMap.containsKey(po) || acceptedQtyMap.get(po) == 0L) {
                                                                        acceptedQtyMap.put(po, qty);
                                                                }
                                                        }
                                                }
                                        }
                                } catch (Exception ex) {
                                        log.error("Error in findGeneralAcceptedQtyByPoNos: {}", ex.getMessage(), ex);
                                }
                        }
                }

                if (isSleeper) acceptedQtyMap.putAll(sleeperAcceptedInPeriod);

                // Final ICs issued (sent to IBS) per PO, reported for ERC, Rail Pad and Sleeper
                Map<String, Long> icIssuedByPo = new HashMap<>();
                if ((isErc || isRailpad || isSleeper) && !poNos.isEmpty()) {
                        try {
                                List<Object[]> icRows = isErc
                                        ? workflowTransitionRepository.countFinalIcIssuedByPoNos(poNos)
                                        : isSleeper
                                        ? sleeperWorkflowRepository.countFinalIcIssuedBySleeperPoNos(poNos)
                                        : workflowTransitionRepository.countFinalIcIssuedByRailPadPoNos(poNos);
                                if (icRows != null) {
                                        for (Object[] r : icRows) {
                                                if (r[0] != null && r[1] != null) {
                                                        icIssuedByPo.put(r[0].toString().trim(), ((Number) r[1]).longValue());
                                                }
                                        }
                                }
                        } catch (Exception ex) {
                                log.error("Error in countFinalIcIssuedByPoNos: {}", ex.getMessage(), ex);
                        }
                }

                // Process ICs issued per PO, Rail Pad only
                Map<String, Long> processIcByPo = new HashMap<>();
                if (isRailpad && !poNos.isEmpty()) {
                        try {
                                for (Object[] r : workflowTransitionRepository.countProcessIcIssuedByRailPadPoNos(poNos)) {
                                        if (r[0] != null && r[1] != null) {
                                                processIcByPo.put(r[0].toString().trim(), ((Number) r[1]).longValue());
                                        }
                                }
                        } catch (Exception ex) {
                                log.error("Error in countProcessIcIssuedByRailPadPoNos: {}", ex.getMessage(), ex);
                        }
                }

                // 3. Construct DTOs in O(N) using the in-memory map
                List<PoIssuedDetailDto> list = new ArrayList<>();
                for (Object[] row : rawList) {
                        String rly = row[0] != null ? row[0].toString() : "";
                        String poNo = row[1] != null ? row[1].toString() : "";
                        java.time.LocalDateTime poDate = null;
                        if (row[2] != null) {
                                if (row[2] instanceof java.time.LocalDateTime) {
                                        poDate = (java.time.LocalDateTime) row[2];
                                } else if (row[2] instanceof java.sql.Timestamp) {
                                        poDate = ((java.sql.Timestamp) row[2]).toLocalDateTime();
                                }
                        }
                        String vendorDetails = row[3] != null ? row[3].toString() : "";
                        if (vendorDetails != null && vendorDetails.contains("~")) {
                                String[] parts = vendorDetails.split("~");
                                vendorDetails = parts.length > 0 && parts[0] != null ? parts[0].trim() : vendorDetails.trim();
                        }
                        long poQty = row[4] != null ? ((Number) row[4]).longValue() : 0L;
                        String uom = row[5] != null ? row[5].toString().trim() : "";
                        String rawUom = uom.toLowerCase();
                        String normUom = rawUom.startsWith("set") ? "set" : (rawUom.startsWith("no") ? "nos" : rawUom);

                        long acceptedQty = 0L;
                        if (acceptedQtyMap.containsKey(poNo + "_" + normUom)) {
                                acceptedQty = acceptedQtyMap.get(poNo + "_" + normUom);
                        } else if (!catLower.contains("sleeper")) {
                                acceptedQty = acceptedQtyMap.getOrDefault(poNo, 0L);
                        }

                        long balanceQty = Math.max(poQty - acceptedQty, 0L);
                        String pdfPath = (row.length > 6 && row[6] != null) ? row[6].toString() : null;

                        Long icIssuedCount = (isErc || isRailpad || isSleeper) ? icIssuedByPo.getOrDefault(poNo.trim(), 0L) : null;
                        PoIssuedDetailDto dto = new PoIssuedDetailDto(
                                        rly, poNo, poDate, vendorDetails, poQty, uom, acceptedQty, balanceQty, pdfPath,
                                        icIssuedCount);
                        if (isRailpad) dto.setProcessIcIssuedCount(processIcByPo.getOrDefault(poNo.trim(), 0L));
                        // ERC PO in MT: accepted qty is counted in clips (Nos), so convert to MT as on the IC (1.088 kg per clip)
                        if (isErc && (rawUom.equals("mt") || rawUom.equals("mts") || rawUom.equals("mts.") || rawUom.equals("metric ton"))) {
                                java.math.BigDecimal poMt = row[4] != null ? new java.math.BigDecimal(row[4].toString().trim()) : java.math.BigDecimal.ZERO;
                                java.math.BigDecimal accMt = java.math.BigDecimal.valueOf(acceptedQty)
                                                .multiply(new java.math.BigDecimal("1.088"))
                                                .divide(new java.math.BigDecimal("1000"), 3, java.math.RoundingMode.HALF_UP);
                                java.math.BigDecimal balMt = poMt.subtract(accMt).max(java.math.BigDecimal.ZERO).setScale(3, java.math.RoundingMode.HALF_UP);
                                dto.setPoQuantityMt(poMt.setScale(3, java.math.RoundingMode.HALF_UP).doubleValue());
                                dto.setAcceptedQtyMt(accMt.doubleValue());
                                dto.setBalanceQuantityMt(balMt.doubleValue());
                        }
                        list.add(dto);
                }
                return list;
        }

        @Override
        public PageResponseDTO<PoWiseInspectionTrackingDTO> getPoInspectionTracking(
                        int page,
                        int size,
                        LocalDate startDate,
                        LocalDate endDate) {

                Pageable pageable = PageRequest.of(page, size);

                Page<Object[]> poPage = inspectionCallRepository.fetchPoInspectionTracking(
                                startDate,
                                endDate,
                                pageable);

                AtomicInteger counter = new AtomicInteger(page * size + 1);

                List<PoWiseInspectionTrackingDTO> content = poPage.getContent()
                                .stream()
                                .map(row -> {

                                        PoWiseInspectionTrackingDTO dto = new PoWiseInspectionTrackingDTO();

                                        dto.setSno(counter.getAndIncrement());

                                        dto.setZonalRailway((String) row[0]);
                                        dto.setVendor((String) row[1]);
                                        dto.setErcType((String) row[2]);
                                        dto.setPoNumber((String) row[3]);

                                        if (row[4] instanceof java.sql.Timestamp ts) {
                                                dto.setPoDate(ts.toLocalDateTime().toLocalDate());
                                        } else if (row[4] instanceof java.sql.Date dt) {
                                                dto.setPoDate(dt.toLocalDate());
                                        }

                                        dto.setSpecification((String) row[5]);

                                        dto.setPoQty(
                                                        row[6] == null ? 0D : ((Number) row[6]).doubleValue());

                                        dto.setProcessInspectedQty(
                                                        row[7] == null ? 0D : ((Number) row[7]).doubleValue());

                                        dto.setProcessAcceptedQty(
                                                        row[8] == null ? 0D : ((Number) row[8]).doubleValue());

                                        dto.setOfferedForFinalInspectionQty(
                                                        row[9] == null ? 0D : ((Number) row[9]).doubleValue());

                                        dto.setFinalAcceptedQty(
                                                        row[10] == null ? 0D : ((Number) row[10]).doubleValue());

                                        dto.setNoOfIcIssued(
                                                        row[11] == null ? 0L : ((Number) row[11]).longValue());

                                        if (row[12] != null) {

                                                if (row[12] instanceof java.sql.Date dt) {
                                                        dto.setLastIcIssuedDate(dt.toLocalDate());
                                                } else if (row[12] instanceof java.sql.Timestamp ts) {
                                                        dto.setLastIcIssuedDate(
                                                                        ts.toLocalDateTime().toLocalDate());
                                                }
                                        }

                                        /* Raw Material Defects */

                                        dto.setChemicalCompositionRej(
                                                        row[13] == null ? 0L : ((Number) row[13]).longValue());

                                        dto.setDiameterBarRej(
                                                        row[14] == null ? 0L : ((Number) row[14]).longValue());

                                        dto.setGrainSizeRej(
                                                        row[15] == null ? 0L : ((Number) row[15]).longValue());

                                        dto.setInclusionRatingRej(
                                                        row[16] == null ? 0L : ((Number) row[16]).longValue());

                                        dto.setDepthOfDecarbRej(
                                                        row[17] == null ? 0L : ((Number) row[17]).longValue());

                                        dto.setHardnessRawRej(
                                                        row[18] == null ? 0L : ((Number) row[18]).longValue());

                                        dto.setShearingRej(
                                                        row[19] == null ? 0L : ((Number) row[19]).longValue());

                                        dto.setMpiRej(
                                                        row[20] == null ? 0L : ((Number) row[20]).longValue());

                                        dto.setTurningRej(
                                                        row[21] == null ? 0L : ((Number) row[21]).longValue());

                                        dto.setForgingRej(
                                                        row[22] == null ? 0L : ((Number) row[22]).longValue());

                                        dto.setQuenchingRej(
                                                        row[23] == null ? 0L : ((Number) row[23]).longValue());

                                        dto.setTemperingRej(
                                                        row[24] == null ? 0L : ((Number) row[24]).longValue());

                                        dto.setDimensionFinishedErcRej(
                                                        row[25] == null ? 0L : ((Number) row[25]).longValue());

                                        dto.setHardnessProcessRej(
                                                        row[26] == null ? 0L : ((Number) row[26]).longValue());

                                        dto.setDepthOfDecarburizationRej(
                                                        row[27] == null ? 0L : ((Number) row[27]).longValue());

                                        dto.setDimensionToleranceRej(
                                                        row[28] == null ? 0L : ((Number) row[28]).longValue());

                                        dto.setApplicationAndDeflectionTestRej(
                                                        row[29] == null ? 0L : ((Number) row[29]).longValue());

                                        dto.setToeLoadTestRej(
                                                        row[30] == null ? 0L : ((Number) row[30]).longValue());

                                        dto.setWeightRej(
                                                        row[31] == null ? 0L : ((Number) row[31]).longValue());

                                        dto.setVisualTestRej(
                                                        row[32] == null ? 0L : ((Number) row[32]).longValue());

                                        dto.setMicroStructureRej(
                                                        row[33] == null ? 0L : ((Number) row[33]).longValue());

                                        dto.setFreedomFromDefectsRej(
                                                        row[34] == null ? 0L : ((Number) row[34]).longValue());

                                        dto.setOtherRejections(
                                                        row[35] == null ? 0L : ((Number) row[35]).longValue());

                                        dto.setRemarks(
                                                        row[36] == null ? null : row[36].toString());

                                        dto.setUom(row.length > 37 && row[37] != null ? row[37].toString() : null);

                                        Long totalRejections =

                                                        dto.getChemicalCompositionRej()
                                                                        + dto.getDiameterBarRej()
                                                                        + dto.getGrainSizeRej()
                                                                        + dto.getInclusionRatingRej()
                                                                        + dto.getDepthOfDecarbRej()
                                                                        + dto.getHardnessRawRej()

                                                                        + dto.getShearingRej()
                                                                        + dto.getMpiRej()
                                                                        + dto.getTurningRej()
                                                                        + dto.getForgingRej()
                                                                        + dto.getQuenchingRej()
                                                                        + dto.getTemperingRej()
                                                                        + dto.getDimensionFinishedErcRej()
                                                                        + dto.getHardnessProcessRej()

                                                                        + dto.getDepthOfDecarburizationRej()
                                                                        + dto.getDimensionToleranceRej()
                                                                        + dto.getApplicationAndDeflectionTestRej()
                                                                        + dto.getToeLoadTestRej()
                                                                        + dto.getWeightRej()
                                                                        + dto.getVisualTestRej()
                                                                        + dto.getMicroStructureRej()
                                                                        + dto.getFreedomFromDefectsRej()
                                                                        + dto.getOtherRejections();

                                        dto.setTotalRejections(totalRejections);
                                        dto.setTotalRejectedNos(totalRejections);

                                        Double processInspectedQty = dto.getProcessInspectedQty() == null
                                                        ? 0D
                                                        : dto.getProcessInspectedQty();

                                        double rejectionPercentage = 0D;

                                        if (processInspectedQty > 0) {
                                                rejectionPercentage = (totalRejections * 100.0) / processInspectedQty;
                                        }

                                        dto.setRejectionPercentage(
                                                        Math.round(rejectionPercentage * 100.0) / 100.0);
                                        return dto;
                                })
                                .toList();

                PageResponseDTO<PoWiseInspectionTrackingDTO> response = new PageResponseDTO<>();

                response.setContent(content);
                response.setPage(page);
                response.setSize(size);
                response.setTotalElements(poPage.getTotalElements());
                response.setTotalPages(poPage.getTotalPages());

                return response;
        }

        @Override

        public List<PoWiseDefectsData> getPoWiseDefectsReport(

                        LocalDate startDate,

                        LocalDate endDate) {

                // =========================================================

                // FETCH POS

                // =========================================================

                List<PoHeader> poHeaders =

                                poHeaderRepository.findElasticRailClipsPoHeaders(

                                                startDate.atStartOfDay(),

                                                endDate.atTime(LocalTime.MAX)

                                );

                List<PoWiseDefectsData> finalResponse =

                                new ArrayList<>();

                // =========================================================

                // FETCH CALLS

                // =========================================================

                List<InspectionCall> allCalls =

                                inspectionCallRepository.findAll();

                List<String> callNos = allCalls.stream()

                                .map(InspectionCall::getIcNumber)

                                .filter(Objects::nonNull)

                                .toList();

                // =========================================================

                // PROCESS SUMMARY

                // =========================================================

                List<Object[]> processResults =

                                processLineFinalResultRepository

                                                .getProcessSummary(callNos);

                // =========================================================

                // RM QUERY RESULTS

                // =========================================================

                List<Object[]> visualResults =

                                rmVisualInspectionRepository

                                                .getVisualRejectedWeight(callNos);

                List<Object[]> heatResults =

                                rmHeatFinalResultRepository

                                                .getHeatSummary(callNos);

                List<String> inclusionCalls =

                                rmMaterialTestingRepository

                                                .getInclusionDefectCalls(callNos);

                List<String> grainCalls =

                                rmMaterialTestingRepository

                                                .getGrainSizeDefectCalls(callNos);

                List<String> decarbCalls =

                                rmMaterialTestingRepository

                                                .getDecarbDefectCalls(callNos);

                // =========================================================

                // FINAL DEFECTS

                // =========================================================

                List<Object[]> finalDefectResults =

                                finalInspectionLotResultsRepository

                                                .getFinalDefectSummary(callNos);

                List<Object[]> finalOfferedResults =

                                finalInspectionLotDetailsRepository

                                                .getFinalOfferedQty(callNos);

                // =========================================================

                // PO CALL MAP

                // =========================================================

                Map<String, List<InspectionCall>> poCallMap =

                                allCalls.stream()

                                                .collect(Collectors.groupingBy(

                                                                InspectionCall::getPoNo));

                // =========================================================

                // PROCESS MAP

                // =========================================================

                Map<String, ProcessSummaryDto> processMap =

                                processResults.stream()

                                                .collect(Collectors.toMap(

                                                                r -> (String) r[0],

                                                                r -> new ProcessSummaryDto(

                                                                                getInt(r[1]),

                                                                                getInt(r[2]),

                                                                                getInt(r[3]),

                                                                                getInt(r[4]),

                                                                                getInt(r[5]),

                                                                                getInt(r[6]),

                                                                                getInt(r[7]),

                                                                                getInt(r[8]),

                                                                                getInt(r[9]),

                                                                                getInt(r[10]),

                                                                                getInt(r[11]),

                                                                                getInt(r[12])

                                                                )

                                                ));

                // =========================================================

                // RM MAPS

                // =========================================================

                Map<String, BigDecimal> visualMap =

                                visualResults.stream()

                                                .collect(Collectors.toMap(

                                                                r -> (String) r[0],

                                                                r -> r[1] != null

                                                                                ? (BigDecimal) r[1]

                                                                                : BigDecimal.ZERO

                                                ));

                Map<String, BigDecimal> dimensionalMap =

                                heatResults.stream()

                                                .collect(Collectors.toMap(

                                                                r -> (String) r[0],

                                                                r -> r[1] != null

                                                                                ? (BigDecimal) r[1]

                                                                                : BigDecimal.ZERO

                                                ));

                Map<String, BigDecimal> offeredMap =

                                heatResults.stream()

                                                .collect(Collectors.toMap(

                                                                r -> (String) r[0],

                                                                r -> r[2] != null

                                                                                ? (BigDecimal) r[2]

                                                                                : BigDecimal.ZERO

                                                ));

                Set<String> inclusionSet =

                                new HashSet<>(inclusionCalls);

                Set<String> grainSet =

                                new HashSet<>(grainCalls);

                Set<String> decarbSet =

                                new HashSet<>(decarbCalls);

                // =========================================================

                // FINAL MAPS

                // =========================================================

                Map<String, Object[]> finalDefectMap =

                                finalDefectResults.stream()

                                                .collect(Collectors.toMap(

                                                                r -> (String) r[0],

                                                                r -> r

                                                ));

                Map<String, Integer> finalOfferedMap =

                                finalOfferedResults.stream()

                                                .collect(Collectors.toMap(

                                                                r -> (String) r[0],

                                                                r -> ((Number) r[1]).intValue()

                                                ));

                // =========================================================

                // PRECALCULATE CALLS

                // =========================================================

                Map<String, CallCalculationDto> callCalcMap =

                                new HashMap<>();

                for (InspectionCall call : allCalls) {

                        String callNo = call.getIcNumber();

                        BigDecimal factor =

                                        getFactor(call.getErcType());

                        CallCalculationDto calc =

                                        new CallCalculationDto();

                        calc.setPoNo(call.getPoNo());

                        // =====================================================

                        // PROCESS

                        // =====================================================

                        ProcessSummaryDto process =

                                        processMap.get(callNo);

                        if (process == null) {

                                process = new ProcessSummaryDto(

                                                0, 0,

                                                0, 0,

                                                0, 0,

                                                0, 0,

                                                0, 0,

                                                0, 0

                                );

                        }

                        calc.setProcessQty(process);

                        // =====================================================

                        // RM DEFECTS

                        // =====================================================

                        BigDecimal visual =

                                        visualMap.getOrDefault(

                                                        callNo,

                                                        BigDecimal.ZERO

                                        ).multiply(factor);

                        BigDecimal dimensional =

                                        dimensionalMap.getOrDefault(

                                                        callNo,

                                                        BigDecimal.ZERO

                                        ).multiply(factor);

                        BigDecimal offered =

                                        offeredMap.getOrDefault(

                                                        callNo,

                                                        BigDecimal.ZERO

                                        ).multiply(factor);

                        calc.setRmVmDefect(visual);

                        calc.setRmDimensionalDefect(dimensional);

                        calc.setRmInclusionDefect(

                                        inclusionSet.contains(callNo)

                                                        ? offered

                                                        : BigDecimal.ZERO

                        );

                        calc.setRmGrainSizeDefect(

                                        grainSet.contains(callNo)

                                                        ? offered

                                                        : BigDecimal.ZERO

                        );

                        calc.setRmDecarbDefect(

                                        decarbSet.contains(callNo)

                                                        ? offered

                                                        : BigDecimal.ZERO

                        );

                        // =====================================================

                        // FINAL DEFECTS

                        // =====================================================

                        Object[] finalDefect =

                                        finalDefectMap.get(callNo);

                        Integer finalOffered =

                                        finalOfferedMap.getOrDefault(

                                                        callNo,

                                                        0

                                        );

                        BigDecimal finalQty =

                                        BigDecimal.valueOf(finalOffered)

                                                        .multiply(factor);

                        if (finalDefect != null) {

                                calc.setFinalVisualDimDefect(

                                                ((Number) finalDefect[1]).intValue() == 1

                                                                ? finalQty

                                                                : BigDecimal.ZERO

                                );

                                calc.setFinalHardnessDefect(

                                                ((Number) finalDefect[2]).intValue() == 1

                                                                ? finalQty

                                                                : BigDecimal.ZERO

                                );

                                calc.setFinalInclusionDefect(

                                                ((Number) finalDefect[3]).intValue() == 1

                                                                ? finalQty

                                                                : BigDecimal.ZERO

                                );

                                calc.setFinalDeflectionDefect(

                                                ((Number) finalDefect[4]).intValue() == 1

                                                                ? finalQty

                                                                : BigDecimal.ZERO

                                );

                                calc.setFinalToeLoadDefect(

                                                ((Number) finalDefect[5]).intValue() == 1

                                                                ? finalQty

                                                                : BigDecimal.ZERO

                                );

                        }

                        callCalcMap.put(callNo, calc);

                }

                // =========================================================

                // MAIN LOOP

                // =========================================================

                for (PoHeader poHeader : poHeaders) {

                        PoWiseDefectsData dto =

                                        new PoWiseDefectsData();

                        dto.setZonalRailway(poHeader.getRlyShortName());

                        dto.setVendor(poHeader.getFirmDetails());

                        dto.setTypeOfErc(poHeader.getItemCatDescr());

                        dto.setPoNo(poHeader.getPoNo());

                        if (poHeader.getPoDate() != null) {

                                dto.setPoDate(

                                                poHeader.getPoDate()

                                                                .toLocalDate()

                                                                .toString());

                        }

                        // =====================================================

                        // PO QTY

                        // =====================================================

                        BigDecimal inspectedQty = BigDecimal.ZERO;

                        BigDecimal acceptedQty = BigDecimal.ZERO;

                        BigDecimal rejectedQty = BigDecimal.ZERO;

                        if (poHeader.getItems() != null) {

                                for (PoItem item : poHeader.getItems()) {

                                        Integer qty =

                                                        item.getQty() != null

                                                                        ? item.getQty()

                                                                        : 0;

                                        Integer cancelledQty =

                                                        item.getQtyCancelled() != null

                                                                        ? item.getQtyCancelled()

                                                                        : 0;

                                        inspectedQty =

                                                        inspectedQty.add(

                                                                        BigDecimal.valueOf(qty));

                                        acceptedQty =

                                                        acceptedQty.add(

                                                                        BigDecimal.valueOf(

                                                                                        qty - cancelledQty));

                                        rejectedQty =

                                                        rejectedQty.add(

                                                                        BigDecimal.valueOf(

                                                                                        cancelledQty));

                                }

                        }

                        dto.setQtyInspected(inspectedQty);

                        dto.setQtyAccpeted(acceptedQty);

                        dto.setTotalRejected(rejectedQty);

                        // =====================================================

                        // PROCESS QTY

                        // =====================================================

                        ProcessQtyDto processQty =

                                        new ProcessQtyDto();

                        BigDecimal rmVmDefect = BigDecimal.ZERO;

                        BigDecimal rmDimentionalDefect = BigDecimal.ZERO;

                        BigDecimal rmInclusionDefect = BigDecimal.ZERO;

                        BigDecimal rmGrainSizeDefect = BigDecimal.ZERO;

                        BigDecimal rmDecarbDefect = BigDecimal.ZERO;

                        BigDecimal finalVisualDimDefect = BigDecimal.ZERO;

                        BigDecimal finalHardnessDefect = BigDecimal.ZERO;

                        BigDecimal finalInclusionDefect = BigDecimal.ZERO;

                        BigDecimal finalDeflectionDefect = BigDecimal.ZERO;

                        BigDecimal finalToeLoadDefect = BigDecimal.ZERO;

                        // =====================================================

                        // CALLS

                        // =====================================================

                        List<InspectionCall> calls =

                                        poCallMap.getOrDefault(

                                                        poHeader.getPoNo(),

                                                        Collections.emptyList());

                        for (InspectionCall call : calls) {

                                CallCalculationDto calc =

                                                callCalcMap.get(call.getIcNumber());

                                if (calc == null) {

                                        continue;

                                }

                                ProcessSummaryDto p =

                                                calc.getProcessQty();

                                processQty.setShearingProductionQty(

                                                processQty.getShearingProductionQty()

                                                                + p.getShearingProductionQty());

                                processQty.setShearingRejectionQty(

                                                processQty.getShearingRejectionQty()

                                                                + p.getShearingRejectionQty());

                                processQty.setTurningProductionQty(

                                                processQty.getTurningProductionQty()

                                                                + p.getTurningProductionQty());

                                processQty.setTurningRejectionQty(

                                                processQty.getTurningRejectionQty()

                                                                + p.getTurningRejectionQty());

                                processQty.setMpiProductionQty(

                                                processQty.getMpiProductionQty()

                                                                + p.getMpiProductionQty());

                                processQty.setMpiRejectionQty(

                                                processQty.getMpiRejectionQty()

                                                                + p.getMpiRejectionQty());

                                processQty.setForgingProductionQty(

                                                processQty.getForgingProductionQty()

                                                                + p.getForgingProductionQty());

                                processQty.setForgingRejectionQty(

                                                processQty.getForgingRejectionQty()

                                                                + p.getForgingRejectionQty());

                                processQty.setQuenchingProductionQty(

                                                processQty.getQuenchingProductionQty()

                                                                + p.getQuenchingProductionQty());

                                processQty.setQuenchingRejectionQty(

                                                processQty.getQuenchingRejectionQty()

                                                                + p.getQuenchingRejectionQty());

                                processQty.setTemperingProductionQty(

                                                processQty.getTemperingProductionQty()

                                                                + p.getTemperingProductionQty());

                                processQty.setTemperingRejectionQty(

                                                processQty.getTemperingRejectionQty()

                                                                + p.getTemperingRejectionQty());

                                rmVmDefect =

                                                rmVmDefect.add(

                                                                calc.getRmVmDefect());

                                rmDimentionalDefect =

                                                rmDimentionalDefect.add(

                                                                calc.getRmDimensionalDefect());

                                rmInclusionDefect =

                                                rmInclusionDefect.add(

                                                                calc.getRmInclusionDefect());

                                rmGrainSizeDefect =

                                                rmGrainSizeDefect.add(

                                                                calc.getRmGrainSizeDefect());

                                rmDecarbDefect =

                                                rmDecarbDefect.add(

                                                                calc.getRmDecarbDefect());

                                finalVisualDimDefect =

                                                finalVisualDimDefect.add(

                                                                calc.getFinalVisualDimDefect());

                                finalHardnessDefect =

                                                finalHardnessDefect.add(

                                                                calc.getFinalHardnessDefect());

                                finalInclusionDefect =

                                                finalInclusionDefect.add(

                                                                calc.getFinalInclusionDefect());

                                finalDeflectionDefect =

                                                finalDeflectionDefect.add(

                                                                calc.getFinalDeflectionDefect());

                                finalToeLoadDefect =

                                                finalToeLoadDefect.add(

                                                                calc.getFinalToeLoadDefect());

                        }

                        // =====================================================

                        // SET DTO

                        // =====================================================

                        dto.setProcessQty(processQty);

                        dto.setRmVmDefect(rmVmDefect);

                        dto.setRmDimentionalDefect(rmDimentionalDefect);

                        dto.setRmInclusionDefect(rmInclusionDefect);

                        dto.setRmGrainSizeDefect(rmGrainSizeDefect);

                        dto.setRmDecarbDefect(rmDecarbDefect);

                        dto.setFinalVisualDimDefect(

                                        finalVisualDimDefect);

                        dto.setFinalHardnessDefect(

                                        finalHardnessDefect);

                        dto.setFinalInclusionDefect(

                                        finalInclusionDefect);

                        dto.setFinalDeflectionDefect(

                                        finalDeflectionDefect);

                        dto.setFinalToeLoadDefect(

                                        finalToeLoadDefect);

                        finalResponse.add(dto);
                        BigDecimal totalRmRejection = rmVmDefect
                                        .add(rmDimentionalDefect)
                                        .add(rmInclusionDefect)
                                        .add(rmGrainSizeDefect)
                                        .add(rmDecarbDefect);

                        BigDecimal totalProcessRejection = BigDecimal.valueOf(
                                        processQty.getShearingRejectionQty()
                                                        + processQty.getTurningRejectionQty()
                                                        + processQty.getMpiRejectionQty()
                                                        + processQty.getForgingRejectionQty()
                                                        + processQty.getQuenchingRejectionQty()
                                                        + processQty.getTemperingRejectionQty());

                        BigDecimal totalFinalRejection = finalVisualDimDefect
                                        .add(finalHardnessDefect)
                                        .add(finalInclusionDefect)
                                        .add(finalDeflectionDefect)
                                        .add(finalToeLoadDefect);

                        BigDecimal totalRejection = totalRmRejection
                                        .add(totalProcessRejection)
                                        .add(totalFinalRejection);

                        BigDecimal agePercentage = BigDecimal.ZERO;

                        if (inspectedQty.compareTo(BigDecimal.ZERO) > 0) {
                                agePercentage = totalRejection
                                                .multiply(BigDecimal.valueOf(100))
                                                .divide(inspectedQty, 2, RoundingMode.HALF_UP);
                        }

                        dto.setAgePercentage(agePercentage);

                }

                return finalResponse;

        }

        private BigDecimal getFactor(String ercType) {

                if (ercType == null || ercType.isBlank()) {

                        return BigDecimal.ZERO;

                }

                String type = ercType.toUpperCase();

                if (type.contains("III")) {

                        return BigDecimal.valueOf(1086.96);

                }

                if (type.contains("V")) {

                        return BigDecimal.valueOf(919.12);

                }

                return BigDecimal.ZERO;

        }

        private Integer getInt(Object value) {

                if (value == null) {

                        return 0;

                }

                return ((Number) value).intValue();

        }

        /*
         * 
         * @Override
         * 
         * public List<com.sarthi.dto.reports.InspectionCallDetailDto>
         * getInspectionCallStatusDetails(String stage, String status) {
         * 
         * List<Object[]> rawList =
         * workflowTransitionRepository.getInspectionCallStatusDetailsRaw(stage,
         * status);
         * 
         * List<com.sarthi.dto.reports.InspectionCallDetailDto> dtoList = new
         * java.util.ArrayList<>();
         * 
         * if (rawList != null) {
         * 
         * for (Object[] row : rawList) {
         * 
         * dtoList.add(com.sarthi.dto.reports.InspectionCallDetailDto.builder()
         * 
         * .inspectionCallNumber(row[0] != null ? row[0].toString() : "")
         * 
         * .vendor(row[1] != null ? row[1].toString() : "")
         * 
         * .callSubmissionDateTime(row[2] != null ? row[2].toString() : "")
         * 
         * .stageOfInspection(row[3] != null ? row[3].toString() : "")
         * 
         * .poSrNo(row[4] != null ? row[4].toString() : "")
         * 
         * .dpDate(row[5] != null ? row[5].toString() : "")
         * 
         * .status(row[6] != null ? row[6].toString() : "")
         * 
         * .build());
         * 
         * }
         * 
         * }
         * 
         * return dtoList;
         * 
         * }
         */
        public List<com.sarthi.dto.reports.InspectionCallDetailDto> getInspectionCallStatusDetails(
                        String stage,
                        String status,
                        String vendorPlantCode,
                        String zonalRailway,
                        String startDate,
                        String endDate) {

                List<Object[]> rawList = workflowTransitionRepository.getInspectionCallStatusDetailsRaw(
                                stage,
                                status,
                                vendorPlantCode == null ? "" : vendorPlantCode,
                                zonalRailway == null ? "" : zonalRailway,
                                (startDate == null || startDate.isEmpty()) ? null : startDate,
                                (endDate == null || endDate.isEmpty()) ? null : endDate + " 23:59:59");

                List<InspectionCallDetailDto> dtoList = new ArrayList<>();

                if (rawList != null) {

                        for (Object[] row : rawList) {

                                String icNum = row[0] != null ? row[0].toString() : "";
                                String rowStage = row[3] != null ? row[3].toString() : "";
                                Object rawQty = row.length > 8 && row[8] != null ? row[8] : null;
                                String ieName = row.length > 10 && row[10] != null ? row[10].toString() : "Not Assigned";
                                String ieContactNo = row.length > 11 && row[11] != null ? row[11].toString() : "";
                                String ieNameAndNumber = (ieName != null && !ieName.isEmpty() && !"Not Assigned".equalsIgnoreCase(ieName))
                                                ? (ieContactNo != null && !ieContactNo.isEmpty() ? ieName + " (" + ieContactNo + ")" : ieName)
                                                : "Not Assigned";

                                dtoList.add(
                                                InspectionCallDetailDto.builder()
                                                                .inspectionCallNumber(icNum)
                                                                .vendor(
                                                                                row[1] != null ? row[1].toString() : "")
                                                                .callSubmissionDateTime(
                                                                                formatSubmissionDateOnly(row[2]))
                                                                .stageOfInspection(rowStage)
                                                                .poSrNo(
                                                                                row[4] != null ? row[4].toString() : "")
                                                                .dpDate(
                                                                                row[5] != null ? row[5].toString() : "")
                                                                .mainStatus(
                                                                                row[6] != null ? row[6].toString() : "")
                                                                .subStatus(
                                                                                row[7] != null ? row[7].toString() : "")
                                                                .callQty(formatCallQtyWithUom(rawQty, icNum, rowStage))
                                                                .ieName(ieName)
                                                                .ieContactNo(ieContactNo)
                                                                .desiredInspectionDate(lastColumn(row))
                                                                .ieNameAndNumber(ieNameAndNumber)
                                                                .build());
                        }
                }

                return dtoList;
        }

        @Override
        public List<com.sarthi.dto.reports.InspectionCallDetailDto> getRailPadInspectionCallStatusDetails(
                        String status) {
                return getRailPadInspectionCallStatusDetails("ALL", status, "", "", "", "");
        }

        @Override
        public List<com.sarthi.dto.reports.InspectionCallDetailDto> getRailPadInspectionCallStatusDetails(
                        String stage, String status, String vendorPlantCode, String zonalRailway, String startDateStr,
                        String endDateStr) {

                java.time.LocalDateTime startDate = (startDateStr == null || startDateStr.isEmpty()) ? null
                                : java.time.LocalDate.parse(startDateStr).atStartOfDay();
                java.time.LocalDateTime endDate = (endDateStr == null || endDateStr.isEmpty()) ? null
                                : java.time.LocalDate.parse(endDateStr).atTime(23, 59, 59);

                List<Object[]> rawList = railWorkflowTransactionRepository
                                .getRailPadInspectionCallStatusDetailsFiltered(
                                                stage == null ? "ALL" : stage,
                                                status == null ? "ALL" : status,
                                                vendorPlantCode == null ? "" : vendorPlantCode,
                                                zonalRailway == null ? "" : zonalRailway,
                                                startDate, endDate);

                List<com.sarthi.dto.reports.InspectionCallDetailDto> dtoList = new java.util.ArrayList<>();
                java.util.Set<String> seenCallNumbers = new java.util.HashSet<>();

                if (rawList != null) {
                        for (Object[] row : rawList) {
                                String callNo = row[0] != null ? row[0].toString() : "";
                                if (callNo.isEmpty() || !seenCallNumbers.add(callNo)) {
                                        continue;
                                }
                                String rowStatus = row[6] != null ? row[6].toString() : "";
                                String padStage = row[3] != null ? row[3].toString() : "";
                                Object rawQty = row.length > 7 && row[7] != null ? row[7] : null;
                                String subStatus = row.length > 8 && row[8] != null ? row[8].toString() : rowStatus;
                                String railpadType = row.length > 9 && row[9] != null ? row[9].toString() : "";
                                String ieName = row.length > 11 && row[11] != null ? row[11].toString() : "Not Assigned";
                                String ieContactNo = row.length > 12 && row[12] != null ? row[12].toString() : "";
                                String ieNameAndNumber = (ieName != null && !ieName.isEmpty() && !"Not Assigned".equalsIgnoreCase(ieName))
                                                ? (ieContactNo != null && !ieContactNo.isEmpty() ? ieName + " (" + ieContactNo + ")" : ieName)
                                                : "Not Assigned";

                                dtoList.add(com.sarthi.dto.reports.InspectionCallDetailDto.builder()
                                                .inspectionCallNumber(callNo)
                                                .vendor(row[1] != null ? row[1].toString() : "")
                                                .callSubmissionDateTime(formatSubmissionDateOnly(row[2]))
                                                .stageOfInspection(padStage)
                                                .poSrNo(cleanPoSrNo(row[4] != null ? row[4].toString() : ""))
                                                .dpDate(row[5] != null ? row[5].toString() : "")
                                                .status(rowStatus)
                                                .mainStatus(rowStatus)
                                                .subStatus(subStatus)
                                                .railPadType(railpadType)
                                                .callQty(formatCallQtyWithUom(rawQty, callNo, padStage, railpadType))
                                                .ieName(ieName)
                                                .ieContactNo(ieContactNo)
                                                .desiredInspectionDate(lastColumn(row))
                                                .ieNameAndNumber(ieNameAndNumber)
                                                .build());
                        }
                }
                if (isPendingRequest(status)) dtoList.removeIf(reportsImpl::isWithdrawnCall);
                return dtoList;
        }

        @Override
        public List<com.sarthi.dto.reports.InspectionCallDetailDto> getSleeperInspectionCallStatusDetails(
                        String stage, String status, String vendorPlantCode, String zonalRailway, String startDateStr,
                        String endDateStr) {

                java.time.LocalDateTime startDate = (startDateStr == null || startDateStr.isEmpty()) ? null
                                : java.time.LocalDate.parse(startDateStr).atStartOfDay();
                java.time.LocalDateTime endDate = (endDateStr == null || endDateStr.isEmpty()) ? null
                                : java.time.LocalDate.parse(endDateStr).atTime(23, 59, 59);

                List<Object[]> rawList = sleeperWorkflowRepository
                                .getSleeperInspectionCallStatusDetailsFiltered(
                                                stage == null ? "ALL" : stage,
                                                status == null ? "ALL" : status,
                                                vendorPlantCode == null ? "" : vendorPlantCode,
                                                zonalRailway == null ? "" : zonalRailway,
                                                startDate, endDate);

                List<com.sarthi.dto.reports.InspectionCallDetailDto> dtoList = new java.util.ArrayList<>();
                if (rawList != null) {
                        for (Object[] row : rawList) {
                                String sCallNo = row[0] != null ? row[0].toString() : "";
                                String sStage = row[3] != null ? row[3].toString() : "Final Stage";
                                Object rawQty = row.length > 9 && row[9] != null ? row[9] : null;
                                String sIeName = row.length > 10 && row[10] != null ? row[10].toString() : "Not Assigned";
                                String sIeContactNo = row.length > 11 && row[11] != null ? row[11].toString() : "";
                                String sIeNameAndNumber = (sIeName != null && !sIeName.isEmpty() && !"Not Assigned".equalsIgnoreCase(sIeName))
                                                ? (sIeContactNo != null && !sIeContactNo.isEmpty() ? sIeName + " (" + sIeContactNo + ")" : sIeName)
                                                : "Not Assigned";

                                dtoList.add(com.sarthi.dto.reports.InspectionCallDetailDto.builder()
                                                .inspectionCallNumber(sCallNo)
                                                .vendor(row[1] != null ? row[1].toString() : "")
                                                .callSubmissionDateTime(formatSubmissionDateOnly(row[2]))
                                                .stageOfInspection(sStage)
                                                .callQty(formatCallQtyWithUom(rawQty, sCallNo, sStage))
                                                .poSrNo(cleanPoSrNo(row[4] != null ? row[4].toString() : ""))
                                                .dpDate(row[5] != null ? row[5].toString() : "")
                                                .status(row[6] != null ? row[6].toString() : "")
                                                .mainStatus(row[7] != null ? row[7].toString() : "")
                                                .subStatus(row[8] != null ? row[8].toString() : "")
                                                .ieName(sIeName)
                                                .ieContactNo(sIeContactNo)
                                                .desiredInspectionDate(lastColumn(row))
                                                .ieNameAndNumber(sIeNameAndNumber)
                                                .build());
                        }
                }
                if (isPendingRequest(status)) dtoList.removeIf(reportsImpl::isWithdrawnCall);

                return dtoList;
        }

        @Override

        public List<com.sarthi.dto.reports.SqcReportDto> getSqcReport() {

                // ERC MK-V specification limits for Turning Diameter

                final double USL = 20.84;

                final double LSL = 20.47;

                // Step 1: Get all company + unit + ic_number rows

                List<Object[]> rawRows = inspectionCallRepository.findCompanyUnitIcNumbers();

                // Step 2: Group ic_numbers by (companyName, unitAddress)

                // We'll use LinkedHashMap to maintain insertion order

                java.util.Map<String, java.util.Map<String, java.util.List<String>>> grouped = new java.util.LinkedHashMap<>();

                for (Object[] row : rawRows) {

                        String companyName = row[0] != null ? row[0].toString() : "";

                        String unitAddress = row[1] != null ? row[1].toString() : "";

                        String icNumber = row[2] != null ? row[2].toString() : "";

                        if (companyName.isBlank() || unitAddress.isBlank() || icNumber.isBlank())
                                continue;

                        grouped

                                        .computeIfAbsent(companyName, k -> new java.util.LinkedHashMap<>())

                                        .computeIfAbsent(unitAddress, k -> new java.util.ArrayList<>())

                                        .add(icNumber);

                }

                List<com.sarthi.dto.reports.SqcReportDto> result = new java.util.ArrayList<>();

                int slNo = 1;

                // Step 3: For each company unit, collect latest 30 dia values across all
                // ic_numbers

                for (java.util.Map.Entry<String, java.util.Map<String, java.util.List<String>>> companyEntry : grouped
                                .entrySet()) {

                        String companyName = companyEntry.getKey();

                        for (java.util.Map.Entry<String, java.util.List<String>> unitEntry : companyEntry.getValue()
                                        .entrySet()) {

                                String unitAddress = unitEntry.getKey();

                                List<String> icNumbers = unitEntry.getValue();

                                // Collect dia values (all records from the latest 30 days of the last record
                                // entered for this company unit)

                                List<Double> diaValues = new java.util.ArrayList<>();

                                List<Object[]> rows = processTurningDataRepository
                                                .findDiaByCompanyAndUnitForLatest30Days(companyName, unitAddress);

                                for (Object[] dRow : rows) {

                                        // dia_1

                                        if (dRow[0] != null) {

                                                double v = ((Number) dRow[0]).doubleValue();

                                                if (v > 0)
                                                        diaValues.add(v);

                                        }

                                        // dia_2

                                        if (dRow[1] != null) {

                                                double v = ((Number) dRow[1]).doubleValue();

                                                if (v > 0)
                                                        diaValues.add(v);

                                        }

                                        // dia_3

                                        if (dRow[2] != null) {

                                                double v = ((Number) dRow[2]).doubleValue();

                                                if (v > 0)
                                                        diaValues.add(v);

                                        }

                                }

                                double cp = 0.0;

                                double cpk = 0.0;

                                double sqcRating = 0.0;

                                double ucl = 0.0;

                                double lcl = 0.0;

                                int n = diaValues.size();

                                if (n >= 2) {

                                        double mean = diaValues.stream().mapToDouble(Double::doubleValue).sum() / n;

                                        // Compute moving ranges (absolute differences between successive measurements)

                                        java.util.List<Double> movingRanges = new java.util.ArrayList<>();

                                        for (int i = 1; i < diaValues.size(); i++) {

                                                movingRanges.add(Math.abs(diaValues.get(i) - diaValues.get(i - 1)));

                                        }

                                        double avgMovingRange = movingRanges.stream().mapToDouble(Double::doubleValue)
                                                        .sum() / movingRanges.size();

                                        // Estimate standard deviation using d2 constant for n=2 (1.128)

                                        double stdDev = avgMovingRange / 1.128;

                                        if (stdDev != 0) {

                                                cp = (USL - LSL) / (6.0 * stdDev);

                                                double cpu = (USL - mean) / (3.0 * stdDev);

                                                double cpl = (mean - LSL) / (3.0 * stdDev);

                                                cpk = Math.min(cpu, cpl);

                                                sqcRating = (0.5 * cpk) + (0.5 * cp);

                                                // UCL = mean + 3*stdDev, LCL = mean - 3*stdDev (Excel: E2 +/- 3*G2)

                                                ucl = Math.round((mean + 3.0 * stdDev) * 100000.0) / 100000.0;

                                                lcl = Math.round((mean - 3.0 * stdDev) * 100000.0) / 100000.0;

                                                // Round to 2 decimal places

                                                cp = Math.round(cp * 100.0) / 100.0;

                                                cpk = Math.round(cpk * 100.0) / 100.0;

                                                sqcRating = Math.round(sqcRating * 100.0) / 100.0;

                                        }

                                }

                                result.add(new com.sarthi.dto.reports.SqcReportDto(

                                                slNo++, companyName, unitAddress, cp, cpk, sqcRating, n,
                                                new java.util.ArrayList<>(diaValues), ucl, lcl));

                        }

                }

                return result;

        }

        /**
         * 
         * Returns total sum of quantity (Nos.) filtered by 'Rail Pads' category.
         * 
         */

        private Long getRailPadPoQuantityNos() {

                return poItemRepository.sumQtyByItemCatDescrAndUomNos("Rail Pads");

        }

        /**
         * 
         * Returns total sum of quantity (Set) filtered by 'Rail Pads' category.
         * 
         */

        private Long getRailPadPoQuantitySet() {

                return poItemRepository.sumQtyByItemCatDescrAndUomSet("Rail Pads");

        }

        @Override
        public RailPadFinalInspectionSummaryDto getRailPadFinalInspectionSummary() {
                return getRailPadFinalInspectionSummary(null, null, null, null);
        }

        @Override
        public RailPadFinalInspectionSummaryDto getRailPadFinalInspectionSummary(String vendorPlantCode,
                        String zonalRailway, String startDateStr, String endDateStr) {
                LocalDateTime start = (startDateStr != null && !startDateStr.trim().isEmpty())
                                ? LocalDate.parse(startDateStr).atStartOfDay()
                                : null;
                LocalDateTime end = (endDateStr != null && !endDateStr.trim().isEmpty())
                                ? LocalDate.parse(endDateStr).atTime(23, 59, 59)
                                : null;

                List<Object[]> results = railWorkflowTransactionRepository.getRailPadFinalInspectionSummary(
                                vendorPlantCode == null ? "" : vendorPlantCode,
                                zonalRailway == null ? "" : zonalRailway,
                                start, end);

                long acceptedQtyNos = 0L, acceptedQtySet = 0L, rejectedQtyNos = 0L, rejectedQtySet = 0L;
                if (results != null && !results.isEmpty() && results.get(0) != null) {
                        Object[] row = results.get(0);
                        acceptedQtyNos = row[0] != null ? ((Number) row[0]).longValue() : 0L;
                        acceptedQtySet = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                        rejectedQtyNos = row[2] != null ? ((Number) row[2]).longValue() : 0L;
                        rejectedQtySet = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                }

                return RailPadFinalInspectionSummaryDto.builder()
                                .acceptedQtyNos(acceptedQtyNos)
                                .acceptedQtySet(acceptedQtySet)
                                .rejectedQtyNos(rejectedQtyNos)
                                .rejectedQtySet(rejectedQtySet)
                                .build();
        }

        @Override

        public List<com.sarthi.dto.reports.RailPadShiftWiseProductionDto> getRailPadShiftWiseProductionReport(

                        String startDate, String endDate, String vendorCode, String plantId) {

                LocalDate start = (startDate != null && !startDate.isEmpty()) ? LocalDate.parse(startDate)
                                : LocalDate.now().minusDays(30);

                LocalDate end = (endDate != null && !endDate.isEmpty()) ? LocalDate.parse(endDate) : LocalDate.now();

                String vCode = (vendorCode == null || vendorCode.trim().isEmpty()
                                || "All Manufacturers".equalsIgnoreCase(vendorCode)) ? null : vendorCode.trim();

                String pId = (plantId == null || plantId.trim().isEmpty() || "All Places".equalsIgnoreCase(plantId))
                                ? null
                                : plantId.trim();

                List<Object[]> rows = railIEProductionVerificationRepository.getRailPadShiftWiseProductionReport(start,
                                end, vCode, pId);

                List<com.sarthi.dto.reports.RailPadShiftWiseProductionDto> result = new ArrayList<>();

                for (Object[] row : rows) {

                        com.sarthi.dto.reports.RailPadShiftWiseProductionDto dto = new com.sarthi.dto.reports.RailPadShiftWiseProductionDto();

                        if (row[0] != null) {

                                if (row[0] instanceof java.sql.Date) {

                                        dto.setDate(((java.sql.Date) row[0]).toLocalDate());

                                } else if (row[0] instanceof LocalDate) {

                                        dto.setDate((LocalDate) row[0]);

                                } else {

                                        dto.setDate(LocalDate.parse(row[0].toString()));

                                }

                        }

                        dto.setShift(row[1] != null ? row[1].toString() : "");

                        dto.setPoNo(row[2] != null ? row[2].toString() : "");

                        dto.setNoOfBatches(row[3] != null ? ((Number) row[3]).longValue() : 0L);

                        dto.setProducedQty(row[4] != null ? ((Number) row[4]).longValue() : 0L);

                        dto.setAcceptedQty(row[5] != null ? ((Number) row[5]).longValue() : 0L);

                        dto.setRejectedQty(row[6] != null ? ((Number) row[6]).longValue() : 0L);

                        dto.setVendorName(row[7] != null ? row[7].toString() : "");

                        dto.setVendorCode(row[8] != null ? row[8].toString() : "");

                        dto.setPlantId(row[9] != null ? row[9].toString() : "");

                        if (row.length > 10 && row[10] != null) {
                                dto.setPlantName(row[10].toString());
                        } else {
                                dto.setPlantName("");
                        }

                        result.add(dto);

                }

                return result;

        }

        @Override

        public List<java.util.Map<String, String>> getRailPadDistinctVendors() {

                List<Object[]> rows = poHeaderRepository.findDistinctRailPadVendors();

                List<java.util.Map<String, String>> result = new ArrayList<>();

                for (Object[] row : rows) {

                        java.util.Map<String, String> map = new HashMap<>();

                        map.put("vendorName", row[0] != null ? row[0].toString() : "");

                        map.put("vendorCode", row[1] != null ? row[1].toString() : "");

                        result.add(map);

                }

                return result;

        }

        @Override

        public List<String> getRailPadDistinctPlants(String vendorCode) {

                return railIEProductionVerificationRepository.findDistinctPlants(vendorCode);

        }

        @Override

        public List<com.sarthi.dto.reports.RailPadQualityReportDto> getRailPadQualityReport(String startDate,
                        String endDate) {

                LocalDate start = (startDate != null && !startDate.isEmpty()) ? LocalDate.parse(startDate)
                                : LocalDate.now().minusYears(1);

                LocalDate end = (endDate != null && !endDate.isEmpty()) ? LocalDate.parse(endDate) : LocalDate.now();

                List<PoHeader> railPadPoHeaders = poHeaderRepository.findRailPadPoHeadersWithItems();

                // Process inspection qty (Nos & Sets) from rail_process_inspection_result
                // row: [0] poNo, [1] inspectedNos, [2] acceptedNos, [3] inspectedSets, [4] acceptedSets

                List<Object[]> processQtyList = railProcessInspectionResultRepository
                                .findProcessQtyGroupedByPo(start, end);

                Map<String, Object[]> verificationStatsMap = new HashMap<>();

                for (Object[] row : processQtyList) {

                        if (row[0] != null) {

                                verificationStatsMap.put(row[0].toString().trim(), row);

                        }

                }

                // Fetch bulk final inspection stats

                // row: [0] poNo, [1] icNos (all lots), [2] icSets (one lot per call), [3] lastDate
                List<Object[]> finalStatsList = railFinalInspectionLotResultsRepository
                                .findFinalIcQtyByUomGroupedByPo(start, end);

                Map<String, Object[]> finalStatsMap = new HashMap<>();

                for (Object[] row : finalStatsList) {

                        if (row[0] != null) {

                                finalStatsMap.put(row[0].toString().trim(), row);

                        }

                }

                // Fetch bulk process rejections

                List<Object[]> rejectionsList = railIEProductionVerificationRepository
                                .findProcessRejectionsGroupedByPo(start, end);

                Map<String, List<Object[]>> rejectionsMap = new HashMap<>();

                for (Object[] row : rejectionsList) {

                        if (row[0] != null) {

                                String poNoKey = row[0].toString();

                                rejectionsMap.computeIfAbsent(poNoKey, k -> new ArrayList<>()).add(row);

                        }

                }

                // Process inspection batch rejections → per PO buckets of dropdown reasons
                Map<String, long[]> batchRejectionMap = new HashMap<>();

                for (Object[] row : railProcessInspectionResultRepository
                                .findProcessBatchRejectionsGroupedByPo(start, end)) {

                        if (row[0] == null) continue;
                        long[] buckets = batchRejectionMap.computeIfAbsent(row[0].toString().trim(),
                                        k -> new long[RAILPAD_PROCESS_BUCKETS]);
                        addRailPadBatchRejection(buckets,
                                        row[1] != null ? row[1].toString() : "",
                                        row[2] != null ? ((Number) row[2]).longValue() : 0L,
                                        row[3] != null ? ((Number) row[3]).longValue() : 1L);

                }

                // Latest final IC date and number of final ICs per PO (railpad_final_ic_edit)
                Map<String, String> lastIcDateMap = new HashMap<>();
                Map<String, Long> finalIcCountMap = new HashMap<>();

                for (Object[] row : railFinalInspectionLotResultsRepository
                                .findLatestFinalIcDateGroupedByPo(start, end)) {

                        if (row[0] == null) continue;
                        String poKey = row[0].toString().trim();
                        if (row[1] != null) {
                                lastIcDateMap.put(poKey, row[1].toString());
                        }
                        if (row.length > 2 && row[2] != null) {
                                finalIcCountMap.put(poKey, ((Number) row[2]).longValue());
                        }

                }

                // Number of process ICs per PO (railpad_process_ic_edit)
                Map<String, Long> processIcCountMap = new HashMap<>();

                for (Object[] row : railFinalInspectionLotResultsRepository
                                .findProcessIcCountGroupedByPo(start, end)) {

                        if (row[0] != null && row[1] != null) {
                                processIcCountMap.put(row[0].toString().trim(), ((Number) row[1]).longValue());
                        }

                }

                // Final (acceptance) test rejections per PO → testKey → not-ok count
                Map<String, Map<String, Long>> finalTestRejMap = new HashMap<>();

                for (Object[] row : railFinalInspectionLotResultsRepository
                                .findFinalTestRejectionsGroupedByPo(start, end)) {

                        if (row[0] == null || row[1] == null) continue;
                        finalTestRejMap.computeIfAbsent(row[0].toString().trim(), k -> new java.util.LinkedHashMap<>())
                                        .merge(row[1].toString(),
                                                        row[2] != null ? ((Number) row[2]).longValue() : 0L, Long::sum);

                }

                // Fetch product types declared by vendor

                List<Object[]> productTypesList = railProductionDeclarationRepository.findProductTypesGroupedByPo(start,
                                end);

                Map<String, String> productTypesMap = new HashMap<>();

                for (Object[] row : productTypesList) {

                        if (row[0] != null && row[1] != null) {

                                productTypesMap.put(row[0].toString(), row[1].toString());

                        }

                }

                List<com.sarthi.dto.reports.RailPadQualityReportDto> resultList = new ArrayList<>();

                int index = 1;

                for (PoHeader po : railPadPoHeaders) {
                        // Check if production has been declared
                        Object[] vStats = verificationStatsMap.get(po.getPoNo());
                        Object[] fStats = finalStatsMap.get(po.getPoNo());
                        List<Object[]> rList = rejectionsMap.get(po.getPoNo());

                        if (vStats == null && fStats == null && rList == null
                                        && !batchRejectionMap.containsKey(po.getPoNo())
                                        && !finalTestRejMap.containsKey(po.getPoNo())) {
                                continue;
                        }

                        com.sarthi.dto.reports.RailPadQualityReportDto dto = new com.sarthi.dto.reports.RailPadQualityReportDto();
                        dto.setSNo(index++);

                        dto.setZonalRailway(po.getRlyShortName() != null ? po.getRlyShortName() : "");

                        dto.setVendor(po.getFirmDetails() != null ? po.getFirmDetails() : "");

                        dto.setPoNo(po.getPoNo() != null ? po.getPoNo() : "");

                        dto.setPoDate(po.getPoDate() != null ? po.getPoDate().toLocalDate().toString() : "");

                        String type = productTypesMap.get(po.getPoNo());

                        if (type == null) {

                                type = "";

                        }

                        long orderedQty = 0;
                        String uom = "";
                        // PO items split by UOM: "Set" items vs Nos/pieces items
                        long setOrderedQty = 0, nosOrderedQty = 0;
                        String setUom = "", nosUom = "";

                        if (po.getItems() != null && !po.getItems().isEmpty()) {

                                if (type.isEmpty()) {

                                        type = po.getItems().get(0).getItemDesc() != null
                                                        ? po.getItems().get(0).getItemDesc()
                                                        : "";

                                }

                                uom = po.getItems().get(0).getUom() != null ? po.getItems().get(0).getUom() : "";

                                for (PoItem item : po.getItems()) {

                                        long q = item.getQty() != null ? item.getQty() : 0;
                                        orderedQty += q;
                                        String itemUom = item.getUom() != null ? item.getUom().trim() : "";
                                        if (itemUom.toLowerCase().startsWith("set")) {
                                                setOrderedQty += q;
                                                if (setUom.isEmpty()) setUom = itemUom;
                                        } else {
                                                nosOrderedQty += q;
                                                if (nosUom.isEmpty()) nosUom = itemUom;
                                        }

                                }

                        }

                        boolean splitByUom = setOrderedQty > 0 && nosOrderedQty > 0;

                        dto.setTypeOfRubberPad(type);

                        dto.setTotalPoQty(splitByUom ? nosOrderedQty : orderedQty);
                        dto.setUom(splitByUom ? nosUom : uom);

                        dto.setSpecification("IRS-T-55-2025");

                        // Process inspection qty (Nos & Sets)

                        Object[] verificationStats = verificationStatsMap.get(po.getPoNo());

                        long inspNos = 0, accNos = 0, inspSets = 0, accSets = 0;

                        if (verificationStats != null) {

                                inspNos = verificationStats[1] != null ? ((Number) verificationStats[1]).longValue() : 0L;
                                accNos = verificationStats[2] != null ? ((Number) verificationStats[2]).longValue() : 0L;
                                inspSets = verificationStats[3] != null ? ((Number) verificationStats[3]).longValue() : 0L;
                                accSets = verificationStats[4] != null ? ((Number) verificationStats[4]).longValue() : 0L;

                        }

                        // Set-only PO with sets recorded → show Sets only, hide related Nos (pieces)
                        if (!splitByUom && setOrderedQty > 0 && nosOrderedQty == 0 && inspSets > 0) {
                                inspNos = 0;
                                accNos = 0;
                        }

                        // qtyInspected/qtyAccepted kept = Nos for backward compatibility
                        dto.setQtyInspected(inspNos);
                        dto.setQtyAccepted(accNos);
                        dto.setQtyInspectedNos(inspNos);
                        dto.setQtyAcceptedNos(accNos);
                        if (!splitByUom) {
                                dto.setQtyInspectedSets(inspSets);
                                dto.setQtyAcceptedSets(accSets);
                        }

                        // Map bulk final inspection stats

                        Object[] finalStats = finalStatsMap.get(po.getPoNo());

                        long icNos = 0, icSets = 0;
                        String icLastDate = "";

                        if (finalStats != null) {

                                icNos = finalStats[1] != null ? ((Number) finalStats[1]).longValue() : 0L;
                                icSets = finalStats[2] != null ? ((Number) finalStats[2]).longValue() : 0L;
                        }

                        // Last Date of IC = latest railpad_final_ic_edit.created_at of the PO's calls
                        icLastDate = lastIcDateMap.getOrDefault(po.getPoNo(), "");

                        // icIssuedQty kept = Nos for backward compatibility
                        dto.setIcIssuedQty(icNos);
                        dto.setIcIssuedQtyNos(icNos);
                        if (!splitByUom) {
                                dto.setIcIssuedQtySets(icSets);
                        }
                        dto.setLastDateIcIssued(icLastDate);
                        dto.setProcessIcCount(processIcCountMap.getOrDefault(po.getPoNo(), 0L));
                        dto.setFinalIcCount(finalIcCountMap.getOrDefault(po.getPoNo(), 0L));

                        // Map bulk rejections and defects

                        long rm = 0, compounding = 0, mixing = 0, curing = 0, cutting = 0, rheometer = 0,
                                        visualFinishing = 0;

                        long hardness = 0, gravity = 0, rubber = 0, ash = 0, rebound = 0, dimension = 0, weight = 0,
                                        surface = 0, compression = 0, visualTest = 0, other = 0;

                        List<Object[]> rejections = rejectionsMap.get(po.getPoNo());

                        if (rejections != null) {

                                for (Object[] row : rejections) {

                                        String reason = row[1] != null ? row[1].toString().toLowerCase() : "";

                                        long qty = row[2] != null ? ((Number) row[2]).longValue() : 0;

                                        if (reason.contains("finishing") || reason.contains("visual check") ||
                                                        reason.contains("short moulding") || reason.contains("bubbles")
                                                        ||
                                                        reason.contains("blisters") || reason.contains("uneven edges")
                                                        ||
                                                        reason.contains("surface roughness")
                                                        || reason.contains("improper side cut")) {
                                                visualFinishing += qty;
                                        } else if (reason.contains("hardness")) {
                                                hardness += qty;
                                        } else if (reason.contains("gravity")) {
                                                gravity += qty;
                                        } else if (reason.contains("rubber")) {
                                                rubber += qty;
                                        } else if (reason.contains("ash")) {
                                                ash += qty;
                                        } else if (reason.contains("rebound") || reason.contains("resilience")) {
                                                rebound += qty;
                                        } else if (reason.contains("dimension")) {
                                                dimension += qty;
                                        } else if (reason.contains("weight")) {
                                                weight += qty;
                                        } else if (reason.contains("surface")) {
                                                surface += qty;
                                        } else if (reason.contains("compression")) {
                                                compression += qty;
                                        } else if (reason.contains("visual test")) {
                                                visualTest += qty;
                                        } else if (reason.contains("material") || reason.contains("raw")) {
                                                rm += qty;
                                        } else if (reason.contains("compounding")) {
                                                compounding += qty;
                                        } else if (reason.contains("mixing")) {
                                                mixing += qty;
                                        } else if (reason.contains("curing")) {
                                                curing += qty;
                                        } else if (reason.contains("cutting")) {
                                                cutting += qty;
                                        } else if (reason.contains("rheo")) {
                                                rheometer += qty;
                                        } else {
                                                other += qty;
                                        }

                                }

                        }

                        dto.setRawMaterialCheck(rm);

                        dto.setCompounding(compounding);

                        dto.setMixing(mixing);

                        dto.setCuring(curing);

                        dto.setCutting(cutting);

                        dto.setRheometer(rheometer);

                        dto.setVisualCheckFinishing(visualFinishing);

                        dto.setHardness(hardness);

                        dto.setSpecificGravity(gravity);

                        dto.setRubberContent(rubber);

                        dto.setAshContent(ash);

                        dto.setReboundResilience(rebound);

                        dto.setDimension(dimension);

                        dto.setWeight(weight);

                        dto.setSurfaceDefect(surface);

                        dto.setCompressionSet(compression);

                        dto.setVisualTest(visualTest);

                        dto.setOtherRejection(other);

                        // Process rejections from rail_process_inspection_batch (dropdown reasons, Nos)
                        long[] pb = batchRejectionMap.getOrDefault(po.getPoNo(), new long[RAILPAD_PROCESS_BUCKETS]);
                        dto.setShortMoulding(pb[0]);
                        dto.setBubblesBlisters(pb[1]);
                        dto.setSurfaceRoughness(pb[2]);
                        dto.setNylonCordExposure(pb[3]);
                        dto.setUnevenEdges(pb[4]);
                        dto.setUncleanCutSides(pb[5]);
                        dto.setBlowHoles(pb[6]);
                        dto.setPorosity(pb[7]);
                        dto.setImproperGrooves(pb[8]);
                        dto.setOtherProcessRejection(pb[9]);
                        long processRejTotal = 0;
                        for (long v : pb) processRejTotal += v;
                        dto.setTotalProcessRejection(processRejTotal);

                        // Final (acceptance) rejections from rail_final_* test tables
                        Map<String, Long> fr = finalTestRejMap.getOrDefault(po.getPoNo(), new java.util.LinkedHashMap<>());
                        dto.setFinalRejections(fr);
                        long finalRejTotal = 0;
                        for (Long v : fr.values()) finalRejTotal += v != null ? v : 0;
                        dto.setTotalFinalRejection(finalRejTotal);
                        // keep legacy acceptance fields in sync with final data
                        dto.setHardness(fr.getOrDefault("hardness", 0L));
                        dto.setSpecificGravity(fr.getOrDefault("specificGravity", 0L));
                        dto.setRubberContent(fr.getOrDefault("rubberContent", 0L));
                        dto.setAshContent(fr.getOrDefault("ashContent", 0L));
                        dto.setReboundResilience(fr.getOrDefault("reboundResilience", 0L));
                        dto.setDimension(fr.getOrDefault("dimension", 0L));
                        dto.setWeight(fr.getOrDefault("weight", 0L));
                        dto.setCompressionSet(fr.getOrDefault("compressionSet", 0L));
                        dto.setVisualTest(fr.getOrDefault("visualTest", 0L));
                        // surfaceDefect / otherRejection keep their existing values (no final-test source)

                        // Rejection Percentage = process batch rejections / process inspected (Nos)

                        long totalRejections = processRejTotal;

                        if (dto.getQtyInspected() > 0) {

                                double pct = (double) totalRejections * 100.0 / (double) dto.getQtyInspected();

                                dto.setRejectionPercent(Math.round(pct * 100.0) / 100.0);

                        } else if (!splitByUom && inspSets > 0) {

                                double pct = (double) (inspSets - accSets) * 100.0 / (double) inspSets;

                                dto.setRejectionPercent(Math.round(pct * 100.0) / 100.0);

                        } else {

                                dto.setRejectionPercent(0.0);

                        }

                        dto.setRemarks(totalRejections > 0 ? "Defects observed" : "Satisfactory");

                        resultList.add(dto);

                        // PO has both Set and Nos items → second row for Sets
                        if (splitByUom) {

                                com.sarthi.dto.reports.RailPadQualityReportDto setRow = new com.sarthi.dto.reports.RailPadQualityReportDto();
                                setRow.setSNo(index++);
                                setRow.setZonalRailway(dto.getZonalRailway());
                                setRow.setVendor(dto.getVendor());
                                setRow.setPoNo(dto.getPoNo());
                                setRow.setPoDate(dto.getPoDate());
                                setRow.setTypeOfRubberPad(dto.getTypeOfRubberPad());
                                setRow.setSpecification(dto.getSpecification());
                                setRow.setTotalPoQty(setOrderedQty);
                                setRow.setUom(setUom);
                                setRow.setQtyInspectedSets(inspSets);
                                setRow.setQtyAcceptedSets(accSets);
                                setRow.setIcIssuedQtySets(icSets);
                                setRow.setLastDateIcIssued(icLastDate);
                                double setPct = inspSets > 0 ? (double) (inspSets - accSets) * 100.0 / (double) inspSets : 0.0;
                                setRow.setRejectionPercent(Math.round(setPct * 100.0) / 100.0);
                                setRow.setRemarks(inspSets > accSets ? "Defects observed" : "Satisfactory");
                                resultList.add(setRow);

                        }

                }

                return resultList;

        }

        // Rail Pad process rejection buckets — shared with the RB process quality dashboard
        private static final int RAILPAD_PROCESS_BUCKETS = com.sarthi.SRailPad.util.RailPadRejectionBuckets.SIZE;

        private static void addRailPadBatchRejection(long[] buckets, String reasonText, long sumQty, long rowCount) {
                com.sarthi.SRailPad.util.RailPadRejectionBuckets.add(buckets, reasonText, sumQty, rowCount);
        }

        @Override

        public List<String> getAllCompanies() {

                return pincodePoIMappingRepository.getAllCompanies();

        }

        @Override
        public List<com.sarthi.dto.reports.IcAnnexuresReportDto> getDownloadIcAnnexuresReport(String product,
                        String vendorPlantCode, String zonalRailway, java.time.LocalDate startDate,
                        java.time.LocalDate endDate) {
                return getDownloadIcAnnexuresReportForCalls(product, vendorPlantCode, zonalRailway, startDate, endDate, null);
        }

        @Override
        public List<com.sarthi.dto.reports.IcAnnexuresReportDto> getDownloadIcAnnexuresReportForCalls(String product,
                        String vendorPlantCode, String zonalRailway, java.time.LocalDate startDate,
                        java.time.LocalDate endDate, java.util.Collection<String> callNos) {
                // callNos == null: every issued IC (old behaviour); otherwise only these calls (one page)
                int limitCalls = callNos == null ? 0 : 1;
                java.util.Collection<String> calls = (callNos == null || callNos.isEmpty())
                                ? java.util.List.of("__none__") : callNos;
                if (callNos != null && callNos.isEmpty()) {
                        return new java.util.ArrayList<>();
                }
                String filterProduct = (product != null) ? product.trim().toLowerCase() : "";
                boolean isRailPad = filterProduct.contains("pad") || "rail pad".equals(filterProduct) || "railpad".equals(filterProduct);
                boolean isSleeper = filterProduct.contains("sleeper") || "sleeper".equals(filterProduct);

                List<Object[]> rawList;
                if (isRailPad) {
                        rawList = railWorkflowTransactionRepository.findRailPadDownloadIcAnnexuresReportRaw(
                                        vendorPlantCode, zonalRailway, startDate, endDate, limitCalls, calls);
                } else if (isSleeper) {
                        rawList = sleeperWorkflowRepository.findSleeperDownloadIcAnnexuresReportRaw(
                                        vendorPlantCode, zonalRailway, startDate, endDate, limitCalls, calls);
                } else {
                        // ERC: the date range applies to the IC date shown in the list (when the IC was generated),
                        // so it is applied below instead of to the date the call was sent to IBS
                        rawList = workflowTransitionRepository.findDownloadIcAnnexuresReportRaw(
                                        vendorPlantCode, zonalRailway, null, null, limitCalls, calls);
                }

                List<com.sarthi.dto.reports.IcAnnexuresReportDto> resultList = new java.util.ArrayList<>();
                if (rawList == null) {
                        return resultList;
                }

                boolean filterByIcDate = !isRailPad && !isSleeper && (startDate != null || endDate != null);

                for (Object[] row : rawList) {
                        if (filterByIcDate) {
                                try {
                                        java.time.LocalDate icDate = java.time.LocalDate.parse(row[7].toString().substring(0, 10));
                                        if ((startDate != null && icDate.isBefore(startDate))
                                                        || (endDate != null && icDate.isAfter(endDate))) {
                                                continue;
                                        }
                                } catch (Exception ignored) {
                                        // an unreadable IC date is kept rather than hidden
                                }
                        }
                        String itemCatDescr = row[8] != null ? row[8].toString() : "";
                        String callSubmissionDateTime = row.length > 10 && row[10] != null ? formatSubmissionDateOnly(row[10]) : "-";
                        Object rawQty = row.length > 11 && row[11] != null ? row[11] : null;
                        String callNo = row[4] != null ? row[4].toString() : "";
                        String stage = row[6] != null ? row[6].toString() : "";
                        String railpadType = (isRailPad && row.length > 12 && row[12] != null) ? row[12].toString() : "";
                        String poUom = (!isRailPad && row.length > 12 && row[12] != null) ? row[12].toString() : "";

                        // A PO ordered in MT can still carry a piece count as the accepted quantity (e.g. 107340 on a
                        // 267.94 Mts. item). Such a quantity is in Nos, not MT, so keep it as Nos (raw material stays MT).
                        boolean pieceQtyOnMtPo = false;
                        if (!isRailPad && !isSleeper && rawQty != null) {
                                String u = poUom == null ? "" : poUom.trim().toLowerCase();
                                boolean mtPo = u.equals("mt") || u.equals("mts") || u.equals("mts.") || u.equals("metric ton")
                                                || u.equals("ton") || u.equals("tons");
                                String callUpper = callNo == null ? "" : callNo.toUpperCase();
                                boolean isRmCall = callUpper.startsWith("ER") || callUpper.contains("ER-") || callUpper.contains("ER/")
                                                || stage.toLowerCase().contains("rm");
                                try {
                                        pieceQtyOnMtPo = mtPo && !isRmCall && Double.parseDouble(rawQty.toString().trim()) > 500;
                                } catch (Exception ignored) {}
                        }

                        // Pieces on an MT PO are shown in MT (1.088 kg per clip), as printed on the IC
                        // e.g. 92,440 Nos -> 100.575 MT
                        String callQty = pieceQtyOnMtPo
                                        ? new java.math.BigDecimal(rawQty.toString().trim())
                                                        .multiply(new java.math.BigDecimal("1.088"))
                                                        .divide(new java.math.BigDecimal("1000"))
                                                        .setScale(3, java.math.RoundingMode.HALF_UP)
                                                        .stripTrailingZeros().toPlainString() + " MT"
                                        : formatCallQtyWithUom(rawQty, callNo, stage, railpadType, poUom);
                        String callQtySet = "-";
                        String callQtyNos = "-";

                        // Show each IC only in the unit it was issued in: MT/Set in the first column, Nos in the second.
                        // No cross-conversion, so the other column stays "-".
                        if (callQty != null && !"-".equals(callQty)) {
                                if (callQty.endsWith("MT") || callQty.endsWith("Set") || callQty.endsWith("Sets")) {
                                        callQtySet = callQty;
                                } else {
                                        callQtyNos = callQty;
                                }
                        }

                        com.sarthi.dto.reports.IcAnnexuresReportDto dto = com.sarthi.dto.reports.IcAnnexuresReportDto
                                        .builder()
                                        .vendorName(row[0] != null ? row[0].toString() : "")
                                        .railwayShortName(row[1] != null ? row[1].toString() : "")
                                        .poNumberOnly(row[2] != null ? row[2].toString() : "")
                                        .poSerialNumber(row[3] != null ? row[3].toString() : "")
                                        .callNumber(callNo)
                                        .icNumber(row[5] != null ? row[5].toString() : "")
                                        .stage(stage)
                                        .icIssuedDate(row[7] != null ? row[7].toString() : "")
                                        .itemCatDescr(itemCatDescr)
                                        .callSubmissionDateTime(callSubmissionDateTime)
                                        .callQty(callQty)
                                        .callQtySet(callQtySet)
                                        .callQtyNos(callQtyNos)
                                        .desiredInspectionDate(lastColumn(row))
                                        .build();

                        if (isRailPad || isSleeper) {
                                resultList.add(dto);
                        } else if (!filterProduct.isEmpty()) {
                                String catLower = itemCatDescr.toLowerCase();
                                if (filterProduct.contains("erc") || "erc".equals(filterProduct)) {
                                        if (catLower.contains("clip") || catLower.contains("erc")) {
                                                resultList.add(dto);
                                        }
                                } else {
                                        if (catLower.contains(filterProduct)) {
                                                resultList.add(dto);
                                        }
                                }
                        } else {
                                resultList.add(dto);
                        }
                }

                return resultList;
        }

        @Override
        public List<InspectionCallsReportDto> getInspectionCallsReport(
                        String startDate,
                        String endDate) {

                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");

                LocalDate start = (startDate != null && !startDate.isBlank())
                                ? LocalDate.parse(startDate, formatter)
                                : LocalDate.now().minusYears(1);

                LocalDate end = (endDate != null && !endDate.isBlank())
                                ? LocalDate.parse(endDate, formatter)
                                : LocalDate.now();

                LocalDateTime startDateTime = start.atStartOfDay();

                LocalDateTime endDateTime = end.atTime(23, 59, 59);

                List<Object[]> results = inspectionCallRepository.getInspectionCallsReport(
                                startDateTime,
                                endDateTime,
                                cmCallScopeService.cmUserIdFilter());

                List<InspectionCallsReportDto> response = new ArrayList<>();

                for (Object[] obj : results) {

                        InspectionCallsReportDto dto = new InspectionCallsReportDto();

                        dto.setCallNumber(
                                        obj[0] != null ? obj[0].toString() : null);

                        dto.setProductAndStageOfInspection(
                                        obj[1] != null ? obj[1].toString() : null);

                        dto.setPoNumber(
                                        obj[2] != null ? obj[2].toString() : null);

                        dto.setDeliveryDate(
                                        obj[3] != null
                                                        ? ((Timestamp) obj[3]).toLocalDateTime()
                                                        : null);

                        dto.setExpectedDeliveryDate(
                                        obj[4] != null
                                                        ? ((Timestamp) obj[4]).toLocalDateTime()
                                                        : null);

                        dto.setVendorName(
                                        obj[5] != null ? obj[5].toString() : null);

                        dto.setInspectionDesiredDate(
                                        obj[6] != null
                                                        ? ((Date) obj[6]).toLocalDate()
                                                        : null);

                        dto.setCallDate(
                                        obj[7] != null
                                                        ? ((Timestamp) obj[7]).toLocalDateTime()
                                                        : null);

                        dto.setIeName(
                                        obj[8] != null ? obj[8].toString() : null);

                        dto.setCmName(
                                        obj[9] != null ? obj[9].toString() : null);

                        dto.setRitesRio(
                                        obj[10] != null ? obj[10].toString() : null);

                        dto.setStatus(
                                        obj[11] != null ? obj[11].toString() : null);

                        response.add(dto);
                }

                return cmCallDocumentService.enrich(response);
        }

        @Override
        public List<InspectionCallsReportDto> getOverduePendingInspectionCallsReport(
                        String startDate,
                        String endDate) {

                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");

                LocalDate start = (startDate != null && !startDate.isBlank())
                                ? LocalDate.parse(startDate, formatter)
                                : LocalDate.now().minusYears(1);

                LocalDate end = (endDate != null && !endDate.isBlank())
                                ? LocalDate.parse(endDate, formatter)
                                : LocalDate.now();

                LocalDateTime startDateTime = start.atStartOfDay();

                LocalDateTime endDateTime = end.atTime(23, 59, 59);

                List<Object[]> results = inspectionCallRepository
                                .getOverduePendingInspectionCallsReport(
                                                startDateTime,
                                                endDateTime,
                                                cmCallScopeService.cmUserIdFilter());

                return cmCallDocumentService.enrich(results.stream().map(obj -> {

                        InspectionCallsReportDto dto = new InspectionCallsReportDto();

                        dto.setCallNumber(
                                        obj[0] != null ? obj[0].toString() : null);

                        dto.setProductAndStageOfInspection(
                                        obj[1] != null ? obj[1].toString() : null);

                        dto.setPoNumber(
                                        obj[2] != null ? obj[2].toString() : null);

                        dto.setDeliveryDate(
                                        obj[3] != null
                                                        ? ((Timestamp) obj[3]).toLocalDateTime()
                                                        : null);

                        dto.setExpectedDeliveryDate(
                                        obj[4] != null
                                                        ? ((Timestamp) obj[4]).toLocalDateTime()
                                                        : null);

                        dto.setVendorName(
                                        obj[5] != null ? obj[5].toString() : null);

                        dto.setInspectionDesiredDate(
                                        obj[6] != null
                                                        ? ((Date) obj[6]).toLocalDate()
                                                        : null);

                        dto.setCallDate(
                                        obj[7] != null
                                                        ? ((Timestamp) obj[7]).toLocalDateTime()
                                                        : null);

                        dto.setIeName(
                                        obj[8] != null ? obj[8].toString() : null);

                        dto.setCmName(
                                        obj[9] != null ? obj[9].toString() : null);

                        dto.setRitesRio(
                                        obj[10] != null ? obj[10].toString() : null);

                        dto.setStatus(
                                        obj[11] != null ? obj[11].toString() : null);

                        return dto;

                }).toList());
        }

        @Override
        public List<IeWiseCallStatusWorkloadSummaryDto> getIeWiseCallStatusWorkloadSummary(
                        String cmEmployeeCode) {

                List<Object[]> results = inspectionCallRepository
                                .getIeWiseCallStatusWorkloadSummary(
                                                cmEmployeeCode);

                return results.stream().map(obj -> {

                        IeWiseCallStatusWorkloadSummaryDto dto = new IeWiseCallStatusWorkloadSummaryDto();

                        dto.setIeId(
                                        obj[0] != null ? obj[0].toString() : null);

                        dto.setIeName(
                                        obj[1] != null ? obj[1].toString() : null);

                        dto.setNoOfCallsPending(
                                        obj[2] != null
                                                        ? ((Number) obj[2]).longValue()
                                                        : 0L);

                        dto.setNoOfCallsUnderInspection(
                                        obj[3] != null
                                                        ? ((Number) obj[3]).longValue()
                                                        : 0L);

                        dto.setNoOfCallsPendingForIc(
                                        obj[4] != null
                                                        ? ((Number) obj[4]).longValue()
                                                        : 0L);

                        dto.setNoOfCallsOverdue(
                                        obj[5] != null
                                                        ? ((Number) obj[5]).longValue()
                                                        : 0L);

                        return dto;

                }).toList();
        }

        @Override
        public List<IeOperationalSlaPerformanceSummaryDto> getIeOperationalSlaPerformanceSummary(
                        String cmEmployeeCode) {

                List<Object[]> results = inspectionCallRepository
                                .getIeOperationalSlaPerformanceSummary(
                                                cmEmployeeCode);

                return results.stream().map(obj -> {

                        IeOperationalSlaPerformanceSummaryDto dto = new IeOperationalSlaPerformanceSummaryDto();

                        dto.setIeId(
                                        obj[0] != null ? obj[0].toString() : null);

                        dto.setIeName(
                                        obj[1] != null ? obj[1].toString() : null);

                        dto.setTotalCalls(
                                        obj[2] != null
                                                        ? ((Number) obj[2]).longValue()
                                                        : 0L);

                        dto.setOverdueCallsAttended(
                                        obj[3] != null
                                                        ? ((Number) obj[3]).longValue()
                                                        : 0L);

                        dto.setCallsCancelled(
                                        obj[4] != null
                                                        ? ((Number) obj[4]).longValue()
                                                        : 0L);

                        dto.setCallsAccepted(
                                        obj[5] != null
                                                        ? ((Number) obj[5]).longValue()
                                                        : 0L);

                        dto.setCallsRejected(
                                        obj[6] != null
                                                        ? ((Number) obj[6]).longValue()
                                                        : 0L);

                        dto.setCallsPartiallyAcceptedRejected(
                                        obj[7] != null
                                                        ? ((Number) obj[7]).longValue()
                                                        : 0L);

                        dto.setCallsWithheld(
                                        obj[8] != null
                                                        ? ((Number) obj[8]).longValue()
                                                        : 0L);

                        dto.setIcIssued(
                                        obj[9] != null
                                                        ? ((Number) obj[9]).longValue()
                                                        : 0L);

                        return dto;

                }).toList();
        }

        @Override
        public List<RailPadPoLifeCycle1stLevelDto> getRailPadPo1stLevelStatus() {
                List<PoHeader> poHeaders = poHeaderRepository.findRailPadPoHeadersWithItems();
                // Sets / Nos from IC-issued calls per PO; [6] = final accepted Nos (pieces)
                Map<String, Object[]> setNosByPo = new HashMap<>();
                List<Object[]> acceptedQtyList = new ArrayList<>();
                for (Object[] row : railInspectionCallRepository.findLifecycleSetNosByPo()) {
                        if (row[0] == null) continue;
                        setNosByPo.put(row[0].toString().trim(), row);
                        acceptedQtyList.add(new Object[] { row[0], row[6] });
                }

                // Fetch railpad types from final inspection lot results, inspection calls, and
                // production declarations
                List<Object[]> typeList = railFinalInspectionLotResultsRepository.findDistinctRailpadTypesGroupByPo();
                List<Object[]> callTypeList = railInspectionCallRepository.findDistinctRailpadTypesGroupByPo();
                List<Object[]> prodTypeList = railProductionDeclarationRepository.findDistinctProductTypesGroupByPo();

                Map<String, Long> acceptedQtyMap = new HashMap<>();
                for (Object[] row : acceptedQtyList) {
                        if (row[0] != null && row[1] != null) {
                                acceptedQtyMap.put(row[0].toString().trim(), ((Number) row[1]).longValue());
                        }
                }

                // Combine all types into a set per PO to ensure we capture clean types
                Map<String, Set<String>> combinedTypes = new HashMap<>();

                for (Object[] row : typeList) {
                        if (row[0] != null && row[1] != null) {
                                String po = row[0].toString().trim();
                                String types = row[1].toString();
                                combinedTypes.computeIfAbsent(po, k -> new LinkedHashSet<>())
                                                .addAll(Arrays.asList(types.split(",\\s*")));
                        }
                }
                for (Object[] row : callTypeList) {
                        if (row[0] != null && row[1] != null) {
                                String po = row[0].toString().trim();
                                String types = row[1].toString();
                                combinedTypes.computeIfAbsent(po, k -> new LinkedHashSet<>())
                                                .addAll(Arrays.asList(types.split(",\\s*")));
                        }
                }
                for (Object[] row : prodTypeList) {
                        if (row[0] != null && row[1] != null) {
                                String po = row[0].toString().trim();
                                String types = row[1].toString();
                                combinedTypes.computeIfAbsent(po, k -> new LinkedHashSet<>())
                                                .addAll(Arrays.asList(types.split(",\\s*")));
                        }
                }

                Map<String, String> typeMap = new HashMap<>();
                for (Map.Entry<String, Set<String>> entry : combinedTypes.entrySet()) {
                        typeMap.put(entry.getKey(), String.join(", ", entry.getValue()));
                }

                List<RailPadPoLifeCycle1stLevelDto> list = new ArrayList<>();
                AtomicInteger counter = new AtomicInteger(1);

                for (PoHeader po : poHeaders) {
                        String poNo = po.getPoNo();
                        long poSets = 0L, poNos = 0L;
                        for (PoItem pi : po.getItems()) {
                                long q = pi.getQty() != null ? pi.getQty().longValue() : 0L;
                                if (isSetUom(pi.getUom())) poSets += q; else poNos += q;
                        }
                        long totalQty = poSets + poNos;
                        RailPadSetNosQty setNos = RailPadSetNosQty.of(poSets, poNos, setNosByPo.get(poNo.trim()));
                        // Set POs (GRSP / NCGRSP) compare in sets, Nos POs (CGRSP) in pieces
                        boolean setPo = poSets > 0 && poNos == 0;
                        long acceptedQty = setPo ? setNos.getFinalAcceptedSets()
                                        : acceptedQtyMap.getOrDefault(poNo.trim(), 0L);
                        long overallPoBalance = Math.max(totalQty - acceptedQty, 0L);

                        String vendorName = po.getFirmDetails() != null ? po.getFirmDetails()
                                        : (po.getVendorDetails() != null ? po.getVendorDetails().split("~")[0] : "");

                        String railPadType = typeMap.getOrDefault(poNo.trim(), "");
                        if (railPadType.isEmpty() && !po.getItems().isEmpty()) {
                                List<String> itemDescs = po.getItems().stream()
                                                .map(pi -> parseRailPadType(pi.getItemDesc()))
                                                .filter(Objects::nonNull)
                                                .filter(s -> !s.isEmpty())
                                                .distinct()
                                                .toList();
                                railPadType = String.join(", ", itemDescs);
                        }

                        RailPadPoLifeCycle1stLevelDto dto = new RailPadPoLifeCycle1stLevelDto(
                                        counter.getAndIncrement(),
                                        po.getRlyShortName(),
                                        poNo,
                                        po.getPoDate(),
                                        vendorName,
                                        po.getInspectingAgency(),
                                        totalQty,
                                        acceptedQty,
                                        overallPoBalance,
                                        railPadType);
                        dto.setUom(setPo ? "Set" : "Nos.");
                        dto.setSetNos(setNos);
                        list.add(dto);
                }
                return list;
        }

        @Override
        public List<RailPadPoLifeCycle2ndLevelDto> getRailPadPo2ndLevelStatus(String poNo) {
                Optional<PoHeader> poOpt = poHeaderRepository.findByPoNoWithItems(poNo);
                if (poOpt.isEmpty()) {
                        return new ArrayList<>();
                }
                PoHeader po = poOpt.get();
                List<PoItem> items = po.getItems();

                // 1. Process rejections: total pieces produced and rejected for the entire PO
                List<Object[]> processRejList = railIEProductionVerificationRepository
                                .findProcessRejectionSumsByPo(poNo);
                double processProduced = 0.0;
                double processRejected = 0.0;
                if (processRejList != null && !processRejList.isEmpty()) {
                        Object[] row = processRejList.get(0);
                        if (row[0] != null)
                                processProduced = ((Number) row[0]).doubleValue();
                        if (row[1] != null)
                                processRejected = ((Number) row[1]).doubleValue();
                }
                double processRejectionPercentage = 0.0;
                if (processProduced > 0) {
                        processRejectionPercentage = (processRejected * 100.0) / processProduced;
                        processRejectionPercentage = Math.round(processRejectionPercentage * 100.0) / 100.0;
                }

                List<RailPadPoLifeCycle2ndLevelDto> list = new ArrayList<>();
                AtomicInteger counter = new AtomicInteger(1);

                // Sets / Nos per item from IC-issued calls: one query for the whole PO
                Map<String, Object[]> setNosBySr = new HashMap<>();
                for (Object[] row : railInspectionCallRepository.findLifecycleSetNosByPoSr(poNo)) {
                        if (row[0] != null) setNosBySr.put(row[0].toString().trim(), row);
                }

                for (PoItem item : items) {
                        String poSr = item.getItemSrNo();

                        // 2. Fetch distinct rail pad type(s)
                        List<String> types = railFinalInspectionLotResultsRepository
                                        .findDistinctRailpadTypesByPoAndSr(poNo, poSr);
                        String railPadType = (types != null && !types.isEmpty()) ? String.join(", ", types)
                                        : parseRailPadType(item.getItemDesc());

                        // 3-4. Accepted & balance from IC-issued final calls (per-PO map, no per-item query):
                        // Set items in sets (issued final calls' no_of_sets), Nos items in accepted pieces
                        int poSrNoQty = item.getQty() != null ? item.getQty() : 0;
                        boolean setItem = isSetUom(item.getUom());
                        RailPadSetNosQty setNos = RailPadSetNosQty.of(setItem ? poSrNoQty : 0, setItem ? 0 : poSrNoQty,
                                        setNosBySr.get(poSr != null ? poSr.trim() : ""));
                        int acceptedQty = (int) (setItem ? setNos.getFinalAcceptedSets() : setNos.getFinalAcceptedNos());
                        int balanceQty = Math.max(poSrNoQty - acceptedQty, 0);

                        // 5. Distinct calls count
                        Long noOfIcsLong = railInspectionCallRepository.countCallsByPoAndSr(poNo, poSr);
                        int noOfIcs = noOfIcsLong != null ? noOfIcsLong.intValue() : 0;

                        // 6. Final rejection %: sum(rejected_qty) * 100 / sum(offered_qty) for that
                        // serial
                        List<Object[]> finalRejList = railFinalInspectionLotResultsRepository
                                        .findFinalRejectionSumsByPoAndSr(poNo, poSr);
                        double finalOffered = 0.0;
                        double finalRejected = 0.0;
                        if (finalRejList != null && !finalRejList.isEmpty()) {
                                Object[] row = finalRejList.get(0);
                                if (row[0] != null)
                                        finalOffered = ((Number) row[0]).doubleValue();
                                if (row[1] != null)
                                        finalRejected = ((Number) row[1]).doubleValue();
                        }
                        double finalRejectionPercentage = 0.0;
                        if (finalOffered > 0) {
                                finalRejectionPercentage = (finalRejected * 100.0) / finalOffered;
                                finalRejectionPercentage = Math.round(finalRejectionPercentage * 100.0) / 100.0;
                        }

                        // 7. Total rejection %
                        double totalRejectionPercentage = processRejectionPercentage + finalRejectionPercentage;
                        totalRejectionPercentage = Math.round(totalRejectionPercentage * 100.0) / 100.0;

                        RailPadPoLifeCycle2ndLevelDto dto = new RailPadPoLifeCycle2ndLevelDto(
                                        counter.getAndIncrement(),
                                        poSr,
                                        railPadType,
                                        item.getConsigneeDetail(),
                                        item.getDeliveryDate(),
                                        item.getExtendedDeliveryDate(),
                                        poSrNoQty,
                                        balanceQty,
                                        noOfIcs,
                                        processRejectionPercentage,
                                        finalRejectionPercentage,
                                        totalRejectionPercentage);
                        dto.setUom(item.getUom() != null ? item.getUom().trim() : null);
                        dto.setSetNos(setNos);
                        list.add(dto);
                }
                return list;
        }

        @Override
        public List<RailPadPoLifeCycle3rdLevelDto> getRailPadPo3rdLevelStatus(String poNo, String serialNo) {
                List<RailPadPoLifeCycle3rdLevelDto> list = new ArrayList<>();

                // Process calls (Level 3 on screen): rejection % = rejected Nos / manufactured Nos
                AtomicInteger processCounter = new AtomicInteger(1);
                for (Object[] row : railInspectionCallRepository.findProcessCallsByPoAndSr(poNo, serialNo)) {
                        double offered = row[3] != null ? ((Number) row[3]).doubleValue() : 0.0;
                        double accepted = row[4] != null ? ((Number) row[4]).doubleValue() : 0.0;
                        double manufactured = row[5] != null ? ((Number) row[5]).doubleValue() : 0.0;
                        double rejected = row[6] != null ? ((Number) row[6]).doubleValue() : 0.0;
                        double rejPct = manufactured > 0 ? Math.round(rejected * 10000.0 / manufactured) / 100.0 : 0.0;
                        list.add(new RailPadPoLifeCycle3rdLevelDto(processCounter.getAndIncrement(),
                                        row[0] != null ? row[0].toString() : "", offered, accepted, rejected, rejPct,
                                        "PROCESS", row[1] != null ? row[1].toString() : null,
                                        row[2] != null ? row[2].toString() : null));
                }

                // Final calls (Level 4 on screen)
                List<Object[]> rows = railFinalInspectionLotResultsRepository.findCallsDetailByPoAndSr(poNo, serialNo);
                AtomicInteger counter = new AtomicInteger(1);

                for (Object[] row : rows) {
                        String callNo = row[0] != null ? row[0].toString() : "";
                        double offered = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;
                        double accepted = row[2] != null ? ((Number) row[2]).doubleValue() : 0.0;
                        double rejected = row[3] != null ? ((Number) row[3]).doubleValue() : 0.0;

                        double rejectionPercentage = 0.0;
                        if (offered > 0) {
                                rejectionPercentage = (rejected * 100.0) / offered;
                                rejectionPercentage = Math.round(rejectionPercentage * 100.0) / 100.0;
                        }

                        RailPadPoLifeCycle3rdLevelDto dto = new RailPadPoLifeCycle3rdLevelDto(
                                        counter.getAndIncrement(),
                                        callNo,
                                        offered,
                                        accepted,
                                        rejected,
                                        rejectionPercentage);
                        dto.setStage("FINAL");
                        dto.setStatus(row.length > 4 && row[4] != null ? row[4].toString() : null);
                        list.add(dto);
                }
                return list;
        }

        @Override
        public com.sarthi.dto.summaryDtos.PageResponseDTO<com.sarthi.dto.reports.RailPadMprReportDto> getRailPadMprReport(
                        int page,
                        int size,
                        java.time.LocalDate startDate,
                        java.time.LocalDate endDate,
                        String rio,
                        String zone,
                        String vendor) {

                String zoneParam = (zone != null && !zone.trim().isEmpty() && !zone.equalsIgnoreCase("all"))
                                ? zone.trim()
                                : null;
                String vendorParam = (vendor != null && !vendor.trim().isEmpty() && !vendor.equalsIgnoreCase("all"))
                                ? vendor.trim()
                                : null;
                String rioParam = (rio != null && !rio.trim().isEmpty() && !rio.equalsIgnoreCase("all")) ? rio.trim()
                                : null;

                List<Object[]> rows = poHeaderRepository.fetchRailPadMonthlyProgress(startDate, endDate, rioParam,
                                zoneParam, vendorParam);
                List<com.sarthi.dto.reports.RailPadMprReportDto> allList = new ArrayList<>();

                for (Object[] row : rows) {
                        String rly = row[0] != null ? row[0].toString() : "";
                        String poNo = row[1] != null ? row[1].toString() : "";
                        String manufacturer = row[2] != null ? row[2].toString() : "";
                        Double poQty = row[3] != null ? ((Number) row[3]).doubleValue() : 0.0;
                        String uom = row[4] != null ? row[4].toString() : "Nos.";
                        Double dispatchedMonthly = row[5] != null ? ((Number) row[5]).doubleValue() : 0.0;
                        Double totalDispatched = row[6] != null ? ((Number) row[6]).doubleValue() : 0.0;
                        Double balance = poQty - totalDispatched;
                        if (balance < 0)
                                balance = 0.0;

                        allList.add(new com.sarthi.dto.reports.RailPadMprReportDto(
                                        rly, poNo, manufacturer, poQty, uom, dispatchedMonthly, totalDispatched,
                                        balance));
                }

                // In-memory pagination
                int totalElements = allList.size();
                int totalPages = (int) Math.ceil((double) totalElements / size);
                if (totalPages == 0)
                        totalPages = 1;

                int startIdx = page * size;
                int endIdx = Math.min(startIdx + size, totalElements);
                List<com.sarthi.dto.reports.RailPadMprReportDto> content = new ArrayList<>();
                if (startIdx < totalElements) {
                        content = allList.subList(startIdx, endIdx);
                }

                com.sarthi.dto.summaryDtos.PageResponseDTO<com.sarthi.dto.reports.RailPadMprReportDto> response = new com.sarthi.dto.summaryDtos.PageResponseDTO<>();
                response.setContent(content);
                response.setPage(page);
                response.setSize(size);
                response.setTotalElements(totalElements);
                response.setTotalPages(totalPages);
                response.setLast(page >= totalPages - 1);

                return response;
        }

        @Override
        public com.sarthi.dto.summaryDtos.PageResponseDTO<com.sarthi.dto.reports.RailPadMauReportDto> getRailPadMauReport(
                        int page,
                        int size,
                        java.time.LocalDate startDate,
                        java.time.LocalDate endDate,
                        String rio,
                        String zone,
                        String vendor) {

                String zoneParam = (zone != null && !zone.trim().isEmpty() && !zone.equalsIgnoreCase("all"))
                                ? zone.trim()
                                : null;
                String vendorParam = (vendor != null && !vendor.trim().isEmpty() && !vendor.equalsIgnoreCase("all"))
                                ? vendor.trim()
                                : null;
                String rioParam = (rio != null && !rio.trim().isEmpty() && !rio.equalsIgnoreCase("all")) ? rio.trim()
                                : null;

                List<Object[]> rows = railVendorPlantsRepository.fetchRailPadMonthlyAnalysis(startDate, endDate,
                                rioParam, zoneParam, vendorParam);
                List<com.sarthi.dto.reports.RailPadMauReportDto> allList = new ArrayList<>();

                for (Object[] row : rows) {
                        String plantName = row[0] != null ? row[0].toString() : "";
                        String rowRio = row[1] != null ? row[1].toString() : "N/A";
                        Long production = row[2] != null ? ((Number) row[2]).longValue() : 0L;
                        Long acceptance = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                        Long processRejection = row[4] != null ? ((Number) row[4]).longValue() : 0L;
                        Long finalRejection = row[5] != null ? ((Number) row[5]).longValue() : 0L;

                        double processRejPct = 0.0;
                        double finalRejPct = 0.0;
                        double totalRejPct = 0.0;

                        if (production > 0) {
                                processRejPct = Math.round(((double) processRejection / production * 100) * 100.0)
                                                / 100.0;
                                finalRejPct = Math.round(((double) finalRejection / production * 100) * 100.0) / 100.0;
                                totalRejPct = Math
                                                .round(((double) (finalRejection + processRejection) / production * 100)
                                                                * 100.0)
                                                / 100.0;
                        }

                        allList.add(new com.sarthi.dto.reports.RailPadMauReportDto(
                                        plantName, rowRio, production, acceptance, processRejection, processRejPct,
                                        finalRejection, finalRejPct, totalRejPct));
                }

                // In-memory pagination
                int totalElements = allList.size();
                int totalPages = (int) Math.ceil((double) totalElements / size);
                if (totalPages == 0)
                        totalPages = 1;

                int startIdx = page * size;
                int endIdx = Math.min(startIdx + size, totalElements);
                List<com.sarthi.dto.reports.RailPadMauReportDto> content = new ArrayList<>();
                if (startIdx < totalElements) {
                        content = allList.subList(startIdx, endIdx);
                }

                com.sarthi.dto.summaryDtos.PageResponseDTO<com.sarthi.dto.reports.RailPadMauReportDto> response = new com.sarthi.dto.summaryDtos.PageResponseDTO<>();
                response.setContent(content);
                response.setPage(page);
                response.setSize(size);
                response.setTotalElements(totalElements);
                response.setTotalPages(totalPages);
                response.setLast(page >= totalPages - 1);

                return response;
        }

        @Override
        public java.util.List<java.util.Map<String, String>> getRailPadClosedLoopManufacturers() {
                List<Object[]> rows = railPadPincodePoIMappingRepository.findDistinctManufacturers();
                java.util.Set<String> seen = new java.util.HashSet<>();
                List<java.util.Map<String, String>> list = new ArrayList<>();
                for (Object[] r : rows) {
                        String vCode = r[0] != null ? r[0].toString().trim() : "";
                        String cName = r[1] != null ? r[1].toString().trim() : "";
                        String pCode = r[2] != null ? r[2].toString().trim() : "";
                        String cleanVCode = vCode.replace(":", "").trim();
                        if (!cleanVCode.isEmpty() || !cName.isEmpty()) {
                                String key = !cleanVCode.isEmpty() ? cleanVCode : cName.toLowerCase();
                                if (!seen.contains(key)) {
                                        seen.add(key);
                                        java.util.Map<String, String> map = new java.util.HashMap<>();
                                        map.put("vendorCode", !cleanVCode.isEmpty() ? cleanVCode : vCode);
                                        map.put("companyName", !cName.isEmpty() ? cName : vCode);
                                        map.put("poiCode", pCode);
                                        list.add(map);
                                }
                        }
                }

                try {
                        List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> plants = railVendorPlantsRepository
                                        .findAll();
                        for (com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants p : plants) {
                                if (p.getVendorCode() != null && !p.getVendorCode().trim().isEmpty()) {
                                        String vCode = p.getVendorCode().trim();
                                        String cleanVCode = vCode.replace(":", "").trim();
                                        String cName = (p.getCompanyName() != null && !p.getCompanyName().trim().isEmpty())
                                                        ? p.getCompanyName().trim()
                                                        : ((p.getPlantName() != null && !p.getPlantName().trim().isEmpty()) ? p.getPlantName().trim() : vCode);
                                        String key = !cleanVCode.isEmpty() ? cleanVCode : cName.toLowerCase();
                                        if (!seen.contains(key)) {
                                                seen.add(key);
                                                java.util.Map<String, String> map = new java.util.HashMap<>();
                                                map.put("vendorCode", !cleanVCode.isEmpty() ? cleanVCode : vCode);
                                                map.put("companyName", cName);
                                                map.put("poiCode", "");
                                                list.add(map);
                                        }
                                }
                        }
                } catch (Exception e) {
                        // ignore
                }
                return list;
        }

        @Override
        public java.util.List<java.util.Map<String, String>> getRailPadClosedLoopPlants(String vendorCode) {
                if (vendorCode == null || vendorCode.trim().isEmpty()) {
                        return Collections.emptyList();
                }
                String cleanCode = vendorCode.replace(":", "").trim();
                String colonCode = ":" + cleanCode;

                List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> plants = railVendorPlantsRepository
                                .findByVendorCode(vendorCode);
                if (plants == null || plants.isEmpty()) {
                        plants = railVendorPlantsRepository.findByVendorCode(colonCode);
                }
                if (plants == null || plants.isEmpty()) {
                        plants = railVendorPlantsRepository.findByVendorCode(cleanCode);
                }

                List<java.util.Map<String, String>> list = new ArrayList<>();
                java.util.Set<String> seenPlantIds = new java.util.HashSet<>();

                if (plants != null) {
                        for (com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants p : plants) {
                                if (p.getPlantId() != null && !p.getPlantId().trim().isEmpty()) {
                                        String pid = p.getPlantId().trim();
                                        if (!seenPlantIds.contains(pid)) {
                                                seenPlantIds.add(pid);
                                                java.util.Map<String, String> map = new java.util.HashMap<>();
                                                map.put("plantId", pid);
                                                map.put("plantName", (p.getPlantName() != null && !p.getPlantName().trim().isEmpty())
                                                                ? p.getPlantName().trim()
                                                                : pid);
                                                list.add(map);
                                        }
                                }
                        }
                }

                if (list.isEmpty()) {
                        List<com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping> poiMappings = railPadPincodePoIMappingRepository
                                        .findByVendorCodeIn(java.util.Arrays.asList(vendorCode, cleanCode, colonCode));
                        if (poiMappings != null) {
                                for (com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping poi : poiMappings) {
                                        if (poi.getPoiCode() != null && !poi.getPoiCode().trim().isEmpty()) {
                                                String pCode = poi.getPoiCode().trim();
                                                if (!seenPlantIds.contains(pCode)) {
                                                        seenPlantIds.add(pCode);
                                                        java.util.Map<String, String> map = new java.util.HashMap<>();
                                                        map.put("plantId", pCode);
                                                        String pName = (poi.getUnitName() != null && !poi.getUnitName().trim().isEmpty())
                                                                        ? poi.getUnitName().trim()
                                                                        : ((poi.getCompanyName() != null && !poi.getCompanyName().trim().isEmpty())
                                                                                        ? poi.getCompanyName().trim()
                                                                                        : pCode);
                                                        map.put("plantName", pName);
                                                        list.add(map);
                                                }
                                        }
                                }
                        }
                }
                return list;
        }

        @Override
        public java.util.List<java.util.Map<String, Object>> getRailPadClosedLoopLots(String plantId, int year) {
                List<Object[]> rows = railInspectionLotRepository.findLotsByPlantAndYear(plantId, year);
                List<java.util.Map<String, Object>> list = new ArrayList<>();
                for (Object[] r : rows) {
                        java.util.Map<String, Object> map = new java.util.HashMap<>();
                        map.put("lotId", r[0] != null ? ((Number) r[0]).longValue() : 0L);
                        map.put("lotNo", r[1] != null ? r[1].toString() : "");
                        map.put("callNo", r[2] != null ? r[2].toString() : "");
                        list.add(map);
                }
                return list;
        }

        @Override
        public com.sarthi.dto.reports.RailPadLotClosedLoopDto getRailPadLotClosedLoopDetails(Long lotId) {
                Optional<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionLot> lotOpt = railInspectionLotRepository
                                .findById(lotId);
                if (lotOpt.isEmpty()) {
                        return null;
                }
                com.sarthi.SRailPad.entity.inspectionCall.RailInspectionLot lot = lotOpt.get();
                com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall call = lot.getInspectionCall();
                if (call == null) {
                        return null;
                }

                String callNo = call.getCallNo();
                String lotNo = lot.getLotNo();
                Integer lotSize = lot.getLotSize();

                Optional<com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults> finalResultOpt = railFinalInspectionLotResultsRepository
                                .findByCallNoAndLotNo(callNo, lotNo);

                String rlyPoSrNo = "";
                LocalDate dateOfInspection = null;
                Integer acceptedQty = 0;
                Integer rejectedQty = 0;
                String overallStatus = "PENDING";

                if (finalResultOpt.isPresent()) {
                        com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults finalRes = finalResultOpt
                                        .get();
                        rlyPoSrNo = finalRes.getRlyPoSrNo();
                        if (rlyPoSrNo != null && rlyPoSrNo.startsWith("N/A/")) {
                                if (call.getPoNo() != null) {
                                        String barePoNo = call.getPoNo().contains("/") ? call.getPoNo().split("/")[0]
                                                        : call.getPoNo();
                                        Optional<com.sarthi.entity.PoHeader> poOpt = poHeaderRepository
                                                        .findByPoNo(barePoNo);
                                        if (poOpt.isPresent()) {
                                                String rly = poOpt.get().getRlyShortName();
                                                if (rly == null || rly.trim().isEmpty()) {
                                                        rly = poOpt.get().getRlyCd();
                                                }
                                                if (rly != null && !rly.trim().isEmpty()) {
                                                        rlyPoSrNo = rly + rlyPoSrNo.substring(3);
                                                }
                                        }
                                }
                        }
                        dateOfInspection = finalRes.getDateOfInspection();
                        acceptedQty = finalRes.getAcceptedQty() != null ? finalRes.getAcceptedQty() : 0;
                        rejectedQty = finalRes.getRejectedQty() != null ? finalRes.getRejectedQty() : 0;
                        overallStatus = finalRes.getOverallStatus();
                } else {
                        String rlyShortName = "N/A";
                        if (call.getPoNo() != null) {
                                String barePoNo = call.getPoNo().contains("/") ? call.getPoNo().split("/")[0]
                                                : call.getPoNo();
                                Optional<com.sarthi.entity.PoHeader> poOpt = poHeaderRepository.findByPoNo(barePoNo);
                                if (poOpt.isPresent()) {
                                        rlyShortName = poOpt.get().getRlyShortName();
                                        if (rlyShortName == null || rlyShortName.trim().isEmpty()) {
                                                rlyShortName = poOpt.get().getRlyCd();
                                        }
                                }
                        }
                        if (rlyShortName == null || rlyShortName.trim().isEmpty()) {
                                rlyShortName = "N/A";
                        }
                        String poSr = call.getPoSr() != null ? call.getPoSr() : "N/A";
                        rlyPoSrNo = rlyShortName + "/" + call.getPoNo() + "/" + poSr;
                        dateOfInspection = null;
                }

                if (rlyPoSrNo != null && rlyPoSrNo.endsWith("/N/A")) {
                        rlyPoSrNo = rlyPoSrNo.substring(0, rlyPoSrNo.length() - 4);
                }

                List<Object[]> batchRows = railInspectionLotRepository.findBatchesByLotId(lotId);
                List<com.sarthi.dto.reports.RailPadLotClosedLoopDto.BatchDto> batchesList = new ArrayList<>();

                long totalProduction = 0L;
                long totalProcessRejection = 0L;
                LocalDate productionDate = null;

                for (Object[] r : batchRows) {
                        String batchNo = r[0] != null ? r[0].toString() : "";
                        LocalDate prodDate = r[1] != null
                                        ? (r[1] instanceof java.sql.Date ? ((java.sql.Date) r[1]).toLocalDate()
                                                        : (LocalDate) r[1])
                                        : null;
                        Integer qty = r[2] != null ? ((Number) r[2]).intValue() : 0;

                        batchesList.add(new com.sarthi.dto.reports.RailPadLotClosedLoopDto.BatchDto(
                                        batchNo, prodDate, qty));

                        if (prodDate != null) {
                                productionDate = prodDate;
                        }

                        List<Object[]> prodInfo = railInspectionLotRepository
                                        .findProductionByPlantAndBatch(call.getPlantId(), batchNo);
                        if (!prodInfo.isEmpty()) {
                                Object[] pRow = prodInfo.get(0);
                                totalProduction += pRow[0] != null ? ((Number) pRow[0]).longValue() : 0L;
                                if (pRow[1] != null && productionDate == null) {
                                        productionDate = pRow[1] instanceof java.sql.Date
                                                        ? ((java.sql.Date) pRow[1]).toLocalDate()
                                                        : (LocalDate) pRow[1];
                                }
                        }

                        List<Object[]> procRejInfo = railInspectionLotRepository
                                        .findProcessRejectionByPlantAndBatch(call.getPlantId(), batchNo);
                        if (!procRejInfo.isEmpty()) {
                                Object[] prRow = procRejInfo.get(0);
                                totalProcessRejection += prRow[0] != null ? ((Number) prRow[0]).longValue() : 0L;
                        }
                }

                List<com.sarthi.dto.reports.RailPadLotClosedLoopDto.StageDto> stagesList = new ArrayList<>();

                stagesList.add(new com.sarthi.dto.reports.RailPadLotClosedLoopDto.StageDto(
                                "Produced",
                                productionDate,
                                (int) totalProduction,
                                "Total declared production: " + totalProduction + " Nos."));

                stagesList.add(new com.sarthi.dto.reports.RailPadLotClosedLoopDto.StageDto(
                                "Rejection in Process",
                                productionDate,
                                (int) totalProcessRejection,
                                "Process inspection rejected: " + totalProcessRejection + " Nos."));

                stagesList.add(new com.sarthi.dto.reports.RailPadLotClosedLoopDto.StageDto(
                                "Final Inspection",
                                dateOfInspection,
                                lotSize,
                                overallStatus + " (Accepted: " + acceptedQty + ", Rejected: " + rejectedQty + ")"));

                return new com.sarthi.dto.reports.RailPadLotClosedLoopDto(
                                rlyPoSrNo, lotSize, dateOfInspection, acceptedQty, rejectedQty, overallStatus,
                                batchesList, stagesList);
        }

        /** Rail Pad PO item ordered in Sets (GRSP / NCGRSP) rather than Nos (CGRSP). */
        private static boolean isSetUom(String uom) {
                return uom != null && uom.trim().toLowerCase().startsWith("set");
        }

        private static String parseRailPadType(String desc) {
                if (desc == null || desc.isEmpty()) {
                        return "";
                }
                String lower = desc.toLowerCase();

                boolean is10mm = lower.contains("10 mm") || lower.contains("10mm") || lower.contains("10.00mm")
                                || lower.contains("10.00 mm");
                boolean is6mm = lower.contains("6 mm") || lower.contains("6mm") || lower.contains("6.00mm")
                                || lower.contains("6.00 mm") || lower.contains("6.2 mm") || lower.contains("6.2mm");
                boolean is12mm = lower.contains("12 mm") || lower.contains("12mm") || lower.contains("12.00mm");

                boolean isComposite = lower.contains("composite") || lower.contains("cgrsp");
                boolean isNylon = lower.contains("nylon") || lower.contains("ncrgrsp") || lower.contains("reinforced");

                if (is10mm) {
                        if (isComposite)
                                return "10.00mm CGRSP";
                        if (isNylon)
                                return "10.00mm NCRGRSP";
                        return "10.00mm GRSP";
                }
                if (is6mm) {
                        if (isComposite) {
                                if (lower.contains("6.2"))
                                        return "6.20mm CGRSP";
                                return "6.00mm CGRSP";
                        }
                        if (isNylon)
                                return "6.00mm NCRGRSP";
                        return "6.00mm GRSP";
                }
                if (is12mm) {
                        return "12.00mm GRSP";
                }

                if (lower.contains("rt-8746") || lower.contains("t-8746") || lower.contains("t-8747") || lower.contains("t-8528") || lower.contains("t-8998") || lower.contains("t-8694") || lower.contains("rt-8694")) {
                        return "10.00mm CGRSP";
                }
                if (lower.contains("t-6618") || lower.contains("t-8327")) {
                        return "6.20mm CGRSP";
                }
                if (lower.contains("t-4218") || lower.contains("t-4865") || lower.contains("t-6154")
                                || lower.contains("t-3902") || lower.contains("t-10263")) {
                        return "6.00mm NCRGRSP";
                }

                if (lower.contains("composite"))
                        return "CGRSP";
                if (lower.contains("nylon"))
                        return "NCRGRSP";
                if (lower.contains("grooved"))
                        return "GRSP";

                return desc.length() > 30 ? desc.substring(0, 30) + "..." : desc;
        }

        @Override
        public List<com.sarthi.dto.reports.RailPadVendorWiseQualityDto> getRailPadVendorWiseQualityReport(
                        String startDate, String endDate) {
                LocalDate start = (startDate != null && !startDate.isEmpty()) ? LocalDate.parse(startDate)
                                : LocalDate.now().minusDays(30);
                LocalDate end = (endDate != null && !endDate.isEmpty()) ? LocalDate.parse(endDate) : LocalDate.now();

                List<Object[]> rows = railIEProductionVerificationRepository.getRailPadVendorWiseQualityReport(start,
                                end);
                List<com.sarthi.dto.reports.RailPadVendorWiseQualityDto> result = new ArrayList<>();

                for (Object[] row : rows) {
                        String companyName = row[0] != null ? row[0].toString() : "";
                        String plantName = row[1] != null ? row[1].toString() : "";
                        long inspected = row[2] != null ? ((Number) row[2]).longValue() : 0L;
                        long accepted = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                        long rejected = row[4] != null ? ((Number) row[4]).longValue() : 0L;

                        String manufacture = companyName;
                        if (!plantName.isEmpty() && !companyName.contains(plantName)) {
                                manufacture = companyName + " - " + plantName;
                        } else if (!plantName.isEmpty()) {
                                manufacture = plantName;
                        }

                        String rejectionPercent = "0.00%";
                        if (inspected > 0) {
                                double pct = ((double) rejected / inspected) * 100.0;
                                rejectionPercent = String.format("%.2f%%", pct);
                        }

                        result.add(new com.sarthi.dto.reports.RailPadVendorWiseQualityDto(
                                        manufacture, inspected, accepted, rejected, rejectionPercent));
                }

                return result;
        }

        @Override
        public com.sarthi.dto.summaryDtos.PageResponseDTO<com.sarthi.dto.summaryDtos.ManufacturerInspectionSummaryDTO> getRailPadPerformanceReport(
                        int page,
                        int size,
                        java.time.LocalDate startDate,
                        java.time.LocalDate endDate,
                        String rio,
                        String zone,
                        String vendor) {

                String zoneParam = (zone != null && !zone.trim().isEmpty() && !zone.equalsIgnoreCase("all"))
                                ? zone.trim()
                                : null;
                String vendorParam = (vendor != null && !vendor.trim().isEmpty() && !vendor.equalsIgnoreCase("all"))
                                ? vendor.trim()
                                : null;
                String rioParam = (rio != null && !rio.trim().isEmpty() && !rio.equalsIgnoreCase("all")) ? rio.trim()
                                : null;

                List<Object[]> processRows = railIEProductionVerificationRepository.fetchProcessPerformance(startDate,
                                endDate, rioParam, zoneParam, vendorParam);
                List<Object[]> finalRows = railFinalInspectionLotResultsRepository.fetchFinalPerformance(startDate,
                                endDate, rioParam, zoneParam, vendorParam);

                List<com.sarthi.dto.summaryDtos.ManufacturerInspectionSummaryDTO> allList = new ArrayList<>();

                if (processRows != null) {
                        for (Object[] row : processRows) {
                                com.sarthi.dto.summaryDtos.ManufacturerInspectionSummaryDTO dto = new com.sarthi.dto.summaryDtos.ManufacturerInspectionSummaryDTO();
                                dto.setManufacturerName(row[0] != null ? row[0].toString() : "");
                                dto.setRio(row[1] != null ? row[1].toString() : "N/A");
                                dto.setUsername(row[2] != null ? row[2].toString() : "N/A");
                                dto.setStage(row[3] != null ? row[3].toString() : "PROCESS");
                                double inspected = row[4] != null ? ((Number) row[4]).doubleValue() : 0.0;
                                double accepted = row[5] != null ? ((Number) row[5]).doubleValue() : 0.0;
                                double rejected = row[6] != null ? ((Number) row[6]).doubleValue() : 0.0;
                                dto.setInspectedQty(inspected);
                                dto.setAcceptedQty(accepted);
                                dto.setRejectedQty(rejected);
                                if (inspected > 0) {
                                        dto.setRejectionPercentage((rejected * 100.0) / inspected);
                                } else {
                                        dto.setRejectionPercentage(0.0);
                                }
                                allList.add(dto);
                        }
                }

                if (finalRows != null) {
                        for (Object[] row : finalRows) {
                                com.sarthi.dto.summaryDtos.ManufacturerInspectionSummaryDTO dto = new com.sarthi.dto.summaryDtos.ManufacturerInspectionSummaryDTO();
                                dto.setManufacturerName(row[0] != null ? row[0].toString() : "");
                                dto.setRio(row[1] != null ? row[1].toString() : "N/A");
                                dto.setUsername(row[2] != null ? row[2].toString() : "N/A");
                                dto.setStage(row[3] != null ? row[3].toString() : "FINAL");
                                double inspected = row[4] != null ? ((Number) row[4]).doubleValue() : 0.0;
                                double accepted = row[5] != null ? ((Number) row[5]).doubleValue() : 0.0;
                                double rejected = row[6] != null ? ((Number) row[6]).doubleValue() : 0.0;
                                dto.setInspectedQty(inspected);
                                dto.setAcceptedQty(accepted);
                                dto.setRejectedQty(rejected);
                                if (inspected > 0) {
                                        dto.setRejectionPercentage((rejected * 100.0) / inspected);
                                } else {
                                        dto.setRejectionPercentage(0.0);
                                }
                                allList.add(dto);
                        }
                }

                // In-memory pagination
                int totalElements = allList.size();
                int totalPages = (int) Math.ceil((double) totalElements / size);
                if (totalPages == 0)
                        totalPages = 1;

                int startIdx = page * size;
                int endIdx = Math.min(startIdx + size, totalElements);
                List<com.sarthi.dto.summaryDtos.ManufacturerInspectionSummaryDTO> content = new ArrayList<>();
                if (startIdx < totalElements) {
                        content = allList.subList(startIdx, endIdx);
                }

                com.sarthi.dto.summaryDtos.PageResponseDTO<com.sarthi.dto.summaryDtos.ManufacturerInspectionSummaryDTO> response = new com.sarthi.dto.summaryDtos.PageResponseDTO<>();
                response.setContent(content);
                response.setPage(page);
                response.setSize(size);
                response.setTotalElements(totalElements);
                response.setTotalPages(totalPages);
                response.setLast(page >= totalPages - 1);

                return response;
        }

        @Override
        public TotalCallsSummaryDTO getTotalCallsSummary(String vendorPlantCode, String zonalRailway, String startDate,
                        String endDate) {

                String parsedStartDate = (startDate == null || startDate.isEmpty()) ? null : startDate;
                String parsedEndDate = (endDate == null || endDate.isEmpty()) ? null : endDate + " 23:59:59";
                String parsedVendor = vendorPlantCode == null ? "" : vendorPlantCode;
                String parsedZone = zonalRailway == null ? "" : zonalRailway;

                CompletableFuture<Long> cfUnder = CompletableFuture
                                .supplyAsync(() -> workflowTransitionRepository.getTotalUnderInspectionCallsWithFilters(
                                                parsedStartDate, parsedEndDate, parsedVendor, parsedZone));

                CompletableFuture<Long> cfPending = CompletableFuture.supplyAsync(
                                () -> workflowTransitionRepository.getTotalPendingCallsWithFilters(parsedStartDate,
                                                parsedEndDate, parsedVendor, parsedZone));

                CompletableFuture.allOf(cfUnder, cfPending).join();

                long under = cfUnder.join() != null ? cfUnder.join() : 0L;
                long pending = cfPending.join() != null ? cfPending.join() : 0L;
                long open = under + pending;

                return new TotalCallsSummaryDTO(open, under, pending);
        }

        @Override
        public List<InspectionCallDetailDto> getUnderInspectionCalls(String vendorPlantCode, String zonalRailway,
                        String startDate, String endDate) {
                String vCode = (vendorPlantCode == null || vendorPlantCode.trim().isEmpty()) ? null : vendorPlantCode;
                String zCode = (zonalRailway == null || zonalRailway.trim().isEmpty()) ? null : zonalRailway;
                String sDate = (startDate == null || startDate.trim().isEmpty()) ? null : startDate;
                String eDate = (endDate == null || endDate.trim().isEmpty()) ? null : endDate + " 23:59:59";

                List<Object[]> results = workflowTransitionRepository.getUnderInspectionCalls(vCode, zCode, sDate,
                                eDate);

                return results.stream()
                                .map(this::convertToInspectionCallDto)
                                .toList();
        }

        @Override
        public List<InspectionCallDetailDto> getPendingCalls(String vendorPlantCode, String zonalRailway,
                        String startDate, String endDate) {
                String vCode = (vendorPlantCode == null || vendorPlantCode.trim().isEmpty()) ? null : vendorPlantCode;
                String zCode = (zonalRailway == null || zonalRailway.trim().isEmpty()) ? null : zonalRailway;
                String sDate = (startDate == null || startDate.trim().isEmpty()) ? null : startDate;
                String eDate = (endDate == null || endDate.trim().isEmpty()) ? null : endDate + " 23:59:59";

                List<Object[]> results = workflowTransitionRepository.getPendingCalls(vCode, zCode, sDate, eDate);

                return results.stream()
                                .map(this::convertToInspectionCallDto)
                                .filter(d -> !isWithdrawnCall(d))
                                .toList();
        }

        @Override
        public List<InspectionCallDetailDto> getOpenCalls(String vendorPlantCode, String zonalRailway, String startDate,
                        String endDate) {
                String vCode = (vendorPlantCode == null || vendorPlantCode.trim().isEmpty()) ? null : vendorPlantCode;
                String zCode = (zonalRailway == null || zonalRailway.trim().isEmpty()) ? null : zonalRailway;
                String sDate = (startDate == null || startDate.trim().isEmpty()) ? null : startDate;
                String eDate = (endDate == null || endDate.trim().isEmpty()) ? null : endDate + " 23:59:59";

                List<Object[]> results = workflowTransitionRepository.getOpenCalls(vCode, zCode, sDate, eDate);

                return results.stream()
                                .map(this::convertToInspectionCallDto)
                                .toList();
        }

        /** A withdrawn call is closed by the vendor: it is never shown as Pending. */
        private static boolean isWithdrawnCall(InspectionCallDetailDto d) {
                for (String v : new String[]{d.getStatus(), d.getMainStatus(), d.getSubStatus()}) {
                        if (v != null && v.toUpperCase(java.util.Locale.ROOT).contains("WITHDRAW")) return true;
                }
                return false;
        }

        private static boolean isPendingRequest(String status) {
                return status != null && status.trim().equalsIgnoreCase("Pending");
        }

        /** Desired date of inspection (dd/mm/yyyy) – appended as the last column of the call / IC list queries. */
        private static String lastColumn(Object[] row) {
                Object v = row == null || row.length == 0 ? null : row[row.length - 1];
                return v == null || v.toString().isBlank() ? "-" : v.toString();
        }

        private InspectionCallDetailDto convertToInspectionCallDto(Object[] row) {

                String status = row[6] != null ? row[6].toString() : "";
                String callNumber = (String) row[0];
                String stage = determineStage(callNumber);
                Object rawQty = row.length > 7 && row[7] != null ? row[7] : null;
                String ieName = row.length > 8 && row[8] != null ? row[8].toString() : "Not Assigned";
                String ieContactNo = row.length > 9 && row[9] != null ? row[9].toString() : "";
                String ieNameAndNumber = (ieName != null && !ieName.isEmpty() && !"Not Assigned".equalsIgnoreCase(ieName))
                                ? (ieContactNo != null && !ieContactNo.isEmpty() ? ieName + " (" + ieContactNo + ")" : ieName)
                                : "Not Assigned";

                return InspectionCallDetailDto.builder()
                                .inspectionCallNumber(callNumber)
                                .vendor((String) row[1])
                                .callSubmissionDateTime(formatSubmissionDateOnly(row[2]))
                                .stageOfInspection(stage)
                                .callQty(formatCallQtyWithUom(rawQty, callNumber, stage))
                                .poSrNo((String) row[4])
                                .dpDate((String) row[5])
                                .desiredInspectionDate(lastColumn(row))
                                .status(status)
                                .mainStatus(getMainStatus(status))
                                .subStatus(getSubStatus(status))
                                .ieName(ieName)
                                .ieContactNo(ieContactNo)
                                .ieNameAndNumber(ieNameAndNumber)
                                .build();
        }

        private String determineStage(String inspectionCallNumber) {

                if (inspectionCallNumber == null) {
                        return "-";
                }

                if (inspectionCallNumber.startsWith("ER")) {
                        return "RM Stage";
                }

                if (inspectionCallNumber.startsWith("EP")) {
                        return "Process Stage";
                }

                if (inspectionCallNumber.startsWith("EF")) {
                        return "Final Stage";
                }

                return "-";
        }

        private String getMainStatus(String status) {

                return switch (status) {

                        case "Created",
                                        "VERIFIED",
                                        "RETURNED",
                                        "CALL_REGISTERED",
                                        "IE_SCHEDULED",
                                        "INITIATE_INSPECTION",
                                        "REQUEST_CORRECTION_TO_CM" ->
                                "Pending";

                        case "VERIFY_PO_DETAILS",
                                        "PAUSE_INSPECTION_RESUME_NEXT_DAY",
                                        "ENTER_SHIFT_DETAILS_AND_START_INSPECTION",
                                        "WITHHELD" ->
                                "Under Inspection";

                        default -> "Completed";
                };
        }

        private String getSubStatus(String status) {

                return switch (status) {

                        case "Created" -> "Call Raised";
                        case "VERIFIED", "CALL_REGISTERED" -> "Call Registered";
                        case "RETURNED" -> "Returned To Vendor";
                        case "IE_SCHEDULED" -> "Call Scheduled";
                        case "INITIATE_INSPECTION" -> "Call Initiated";
                        case "VERIFY_PO_DETAILS" -> "Inspection Started";
                        case "PAUSE_INSPECTION_RESUME_NEXT_DAY" -> "Paused For Next Schedule";
                        case "ENTER_SHIFT_DETAILS_AND_START_INSPECTION" -> "Under Inspection";
                        case "INSPECTION_COMPLETE_CONFIRM" -> "IC Issuance Pending";
                        case "GENERATE_IC", "DSC_SIGN_IC", "SEND_CALL_TO_IBS" -> "IC Issued";
                        case "CANCELLED" -> "Cancelled";
                        case "WITHHELD" -> "Withheld";

                        default -> status;
                };
        }

        @Override
        public String getRegionByCallNo(String callNo) {
                String requestId = callNo;
                if (callNo != null && callNo.contains("/")) {
                        String[] parts = callNo.split("/");
                        if (parts.length >= 2) {
                                requestId = parts[1];
                        }
                }
                // 1. Check rail_workflow_transaction for Railpad calls
                String rio = null;
                if (railWorkflowTransactionRepository != null) {
                        rio = railWorkflowTransactionRepository.findRioByCallNo(callNo);
                        if (rio == null && !callNo.equals(requestId)) {
                                rio = railWorkflowTransactionRepository.findRioByCallNo(requestId);
                        }
                }

                // 2. If not found, check workflow_transition (ERC / Sleeper / General)
                if (rio == null && workflowTransitionRepository != null) {
                        rio = workflowTransitionRepository.findRioByCallNoAndStatusCreated(requestId);
                        if (rio == null && !callNo.equals(requestId)) {
                                rio = workflowTransitionRepository.findRioByCallNoAndStatusCreated(callNo);
                        }
                }
                // 3. Any workflow row of the call with a RIO (e.g. diversion calls start at PENDING_CM_APPROVAL)
                if (rio == null && workflowTransitionRepository != null) {
                        rio = workflowTransitionRepository.findFirstRioByCallNo(requestId);
                        if (rio == null && !callNo.equals(requestId)) {
                                rio = workflowTransitionRepository.findFirstRioByCallNo(callNo);
                        }
                }
                // 4. First letter of the IC number: W/..., N/..., E/..., S/..., C/...
                if (rio == null && callNo != null && callNo.contains("/")) {
                        switch (callNo.trim().substring(0, 1).toUpperCase()) {
                                case "N": rio = "NRIO"; break;
                                case "W": rio = "WRIO"; break;
                                case "S": rio = "SRIO"; break;
                                case "E": rio = "ERIO"; break;
                                case "C": rio = "CRIO"; break;
                                default: break;
                        }
                }
                String regionName = "RITES LIMITED, NORTHERN REGION, DELHI";
                if (rio != null) {
                        switch (rio.toUpperCase()) {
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
                return regionName;
        }

        private String formatCallQtyWithUom(Object qty, String callNumber, String stage, String railpadType, String poUom) {
                if (qty == null) return "-";
                String s = qty.toString().trim();
                if (s.isEmpty() || "-".equals(s) || "0".equals(s)) return "-";
                if (s.endsWith("MT") || s.endsWith("Nos") || s.endsWith("Nos.") || s.endsWith("Set")) return s;

                double numVal = 0.0;
                boolean isParsed = false;
                try {
                        numVal = Double.parseDouble(s);
                        isParsed = true;
                        if (numVal == (long) numVal) {
                                s = String.valueOf((long) numVal);
                        } else {
                                s = String.valueOf(numVal);
                        }
                } catch (Exception ignored) {}

                if (callNumber != null) {
                        String upper = callNumber.toUpperCase();
                        if (upper.startsWith("RPP")) {
                                return s + " Nos";
                        }
                        if (upper.startsWith("RPF")) {
                                if (railpadType != null && railpadType.toUpperCase().contains("NCRGRSP")) {
                                        return s + " Set";
                                }
                                return s + " Nos";
                        }
                }

                boolean isSetPo = poUom != null && (poUom.equalsIgnoreCase("set") || poUom.equalsIgnoreCase("sets") || poUom.toLowerCase().contains("turnout") || poUom.toLowerCase().contains("set"));
                if (isSetPo) {
                        return s + " Set";
                }

                boolean isMtPo = poUom != null && (poUom.equalsIgnoreCase("mt") || poUom.equalsIgnoreCase("mts") || poUom.equalsIgnoreCase("metric ton") || poUom.equalsIgnoreCase("ton") || poUom.equalsIgnoreCase("tons"));

                boolean isRm = (callNumber != null && (callNumber.startsWith("ER") || callNumber.contains("ER-") || callNumber.contains("ER/")))
                                || (stage != null && stage.toLowerCase().contains("rm"));

                if (isRm) {
                        return s + " MT";
                }

                if (isMtPo) {
                        if (isParsed && numVal > 500) {
                                double mtVal = Math.round((numVal * 1.088 / 1000.0) * 1000.0) / 1000.0;
                                return mtVal + " MT";
                        }
                        return s + " MT";
                }

                return s + " Nos";
        }

        private String formatCallQtyWithUom(Object qty, String callNumber, String stage, String railpadType) {
                return formatCallQtyWithUom(qty, callNumber, stage, railpadType, null);
        }

        private String formatCallQtyWithUom(Object qty, String callNumber, String stage) {
                return formatCallQtyWithUom(qty, callNumber, stage, null, null);
        }

        private String cleanPoSrNo(String val) {
                if (val == null || val.isBlank() || "-".equals(val)) return "-";
                String[] parts = val.split("/");
                java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>();
                for (String p : parts) {
                        String trimmed = p.trim();
                        if (!trimmed.isEmpty() && !"N/A".equalsIgnoreCase(trimmed) && !"null".equalsIgnoreCase(trimmed)) {
                                set.add(trimmed);
                        }
                }
                return set.isEmpty() ? "-" : String.join("/", set);
        }

        private String formatSubmissionDateOnly(Object obj) {
                if (obj == null) return "-";
                String s = obj.toString().trim();
                if (s.isEmpty() || "-".equals(s) || "N/A".equalsIgnoreCase(s) || "null".equalsIgnoreCase(s)) return "-";
                String firstPart = s.split(" ")[0].split("T")[0];
                return firstPart.isEmpty() ? "-" : firstPart;
        }

        @Override
        public List<ProcessInspectionQualityTableDto> getProcessInspectionQualityTable(LocalDate startDate, LocalDate endDate) {
                LocalDateTime startDateTime = (startDate != null) ? startDate.atStartOfDay() : null;
                LocalDateTime endDateTime = (endDate != null) ? endDate.atTime(23, 59, 59) : null;

                List<Object[]> rows = processLineFinalResultRepository.fetchProcessInspectionQualityTable(startDateTime, endDateTime);
                List<ProcessInspectionQualityTableDto> list = new ArrayList<>();

                if (rows != null) {
                        for (Object[] row : rows) {
                                if (row == null || row[0] == null) continue;
                                String manufacturer = row[0].toString().trim();
                                if (manufacturer.isEmpty() || "null".equalsIgnoreCase(manufacturer)) continue;

                                long totalInspected = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                                long totalRejected = row[2] != null ? ((Number) row[2]).longValue() : 0L;
                                long shearingRejected = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                                long turningRejected = row[4] != null ? ((Number) row[4]).longValue() : 0L;
                                long mpiRejected = row[5] != null ? ((Number) row[5]).longValue() : 0L;
                                long forgingRejected = row[6] != null ? ((Number) row[6]).longValue() : 0L;
                                long quenchingRejected = row[7] != null ? ((Number) row[7]).longValue() : 0L;
                                long temperingRejected = row[8] != null ? ((Number) row[8]).longValue() : 0L;

                                long shearingMfg = row[9] != null ? ((Number) row[9]).longValue() : 0L;
                                long turningMfg = row[10] != null ? ((Number) row[10]).longValue() : 0L;
                                long mpiMfg = row[11] != null ? ((Number) row[11]).longValue() : 0L;
                                long forgingMfg = row[12] != null ? ((Number) row[12]).longValue() : 0L;
                                long quenchingMfg = row[13] != null ? ((Number) row[13]).longValue() : 0L;
                                long temperingMfg = row[14] != null ? ((Number) row[14]).longValue() : 0L;
                                long totalAccepted = row[15] != null ? ((Number) row[15]).longValue() : 0L;

                                double rejectionPercent = totalInspected > 0 ? Math.round((totalRejected * 100.0 / totalInspected) * 100.0) / 100.0 : 0.0;
                                // Every stage % uses Total Inspected as denominator so the stage %s add up to the total Rejection %.
                                java.util.function.LongFunction<Double> pctOf = r -> totalInspected > 0 ? Math.round((r * 100.0 / totalInspected) * 100.0) / 100.0 : 0.0;
                                double shearingRejPct = pctOf.apply(shearingRejected);
                                double turningRejPct = pctOf.apply(turningRejected);
                                double mpiRejPct = pctOf.apply(mpiRejected);
                                double forgingRejPct = pctOf.apply(forgingRejected);
                                double quenchingRejPct = pctOf.apply(quenchingRejected);
                                double temperingRejPct = pctOf.apply(temperingRejected);
                                // Rejections at stages not shown above (visual, dimension, hardness, testing & finishing...)
                                long otherRejected = Math.max(0L, totalRejected - (shearingRejected + turningRejected + mpiRejected
                                                + forgingRejected + quenchingRejected + temperingRejected));
                                // Absorb rounding so the displayed stage %s sum exactly to rejectionPercent
                                double otherRejPct = Math.max(0.0, Math.round((rejectionPercent - (shearingRejPct + turningRejPct + mpiRejPct
                                                + forgingRejPct + quenchingRejPct + temperingRejPct)) * 100.0) / 100.0);

                                list.add(ProcessInspectionQualityTableDto.builder()
                                                .manufacturerName(manufacturer)
                                                .totalInspected(totalInspected)
                                                .totalAccepted(totalAccepted)
                                                .totalRejected(totalRejected)
                                                .rejectionPercent(rejectionPercent)
                                                .shearingRejectionPercent(shearingRejPct)
                                                .turningRejectionPercent(turningRejPct)
                                                .mpiRejectionPercent(mpiRejPct)
                                                .forgingRejectionPercent(forgingRejPct)
                                                .quenchingRejectionPercent(quenchingRejPct)
                                                .temperingRejectionPercent(temperingRejPct)
                                                .shearingRejected(shearingRejected)
                                                .turningRejected(turningRejected)
                                                .mpiRejected(mpiRejected)
                                                .forgingRejected(forgingRejected)
                                                .quenchingRejected(quenchingRejected)
                                                .temperingRejected(temperingRejected)
                                                .otherRejected(otherRejected)
                                                .otherRejectionPercent(otherRejPct)
                                                .build());
                        }
                }
                return list;
        }

        @Override
        public List<ManufacturerPoDetailsDto> getManufacturerPoDetails(String companyName) {
                if (companyName == null || companyName.trim().isEmpty()) {
                        return Collections.emptyList();
                }
                List<Object[]> rows = inspectionCallRepository.getManufacturerPoDetails(companyName.trim());
                List<ManufacturerPoDetailsDto> list = new ArrayList<>();
                if (rows != null) {
                        for (Object[] row : rows) {
                                if (row == null || row[0] == null) continue;
                                String poNumber = row[0].toString();
                                String poDate = row[1] != null ? row[1].toString() : "-";
                                long poQuantity = row[2] != null ? ((Number) row[2]).longValue() : 0L;
                                long totalFinalInspected = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                                int openCalls = row[4] != null ? ((Number) row[4]).intValue() : 0;
                                long balanceQuantity = Math.max(0L, poQuantity - totalFinalInspected);

                                list.add(ManufacturerPoDetailsDto.builder()
                                                .poNumber(poNumber)
                                                .poDate(poDate)
                                                .poQuantity(poQuantity)
                                                .totalFinalInspected(totalFinalInspected)
                                                .openInspectionCalls(openCalls)
                                                .poBalanceQuantity(balanceQuantity)
                                                .build());
                        }
                }
                return list;
        }

        @Override
        public List<PoOpenCallDetailsDto> getPoOpenCalls(String poNo) {
                if (poNo == null || poNo.trim().isEmpty()) {
                        return Collections.emptyList();
                }
                List<Object[]> rows = inspectionCallRepository.getPoOpenCalls(poNo.trim());
                List<PoOpenCallDetailsDto> list = new ArrayList<>();
                if (rows != null) {
                        for (Object[] row : rows) {
                                if (row == null || row[0] == null) continue;
                                String callNo = row[0].toString();
                                String callDate = row[1] != null ? row[1].toString() : "-";
                                String desiredDate = row[2] != null ? row[2].toString() : "-";
                                long offeredQty = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                                String stage = row[4] != null ? row[4].toString() : "-";
                                String status = row[5] != null ? row[5].toString() : "-";
                                String placeOfInspection = row[6] != null ? row[6].toString() : "-";

                                list.add(PoOpenCallDetailsDto.builder()
                                                .callNo(callNo)
                                                .callDate(callDate)
                                                .desiredDate(desiredDate)
                                                .offeredQty(offeredQty)
                                                .stage(stage)
                                                .status(status)
                                                .placeOfInspection(placeOfInspection)
                                                .build());
                        }
                }
                return list;
        }

        private <T> Optional<T> findHourRecord(List<T> list, int hIndex, java.util.function.Function<T, Integer> hourGetter) {
                if (list == null || list.isEmpty()) return Optional.empty();
                boolean hasZero = list.stream().anyMatch(e -> {
                        Integer hi = hourGetter.apply(e);
                        return hi != null && hi == 0;
                });
                int target = hasZero ? hIndex : (hIndex + 1);
                return list.stream().filter(e -> {
                        Integer hi = hourGetter.apply(e);
                        return hi != null && hi == target;
                }).findFirst();
        }

        @Override
        public ProcessDefectHourlyResponseDto getProcessDefectHourlyDetails(Long finalResultId) {
                ProcessLineFinalResult p = processLineFinalResultRepository.findById(finalResultId)
                                .orElseThrow(() -> new RuntimeException("Process Line Final Result not found for ID: " + finalResultId));

                String callNo = p.getInspectionCallNo();
                String shift = p.getShift();
                String lineNo = p.getLineNo();
                String lotNo = p.getLotNumber();
                String createdBy = p.getCreatedBy();
                LocalDateTime createdAt = p.getCreatedAt() != null ? p.getCreatedAt() : LocalDateTime.now();
                LocalDateTime startDate = createdAt.minusMinutes(3);
                LocalDateTime endDate = createdAt.plusMinutes(3);

                // Fetch hourly data from all submodules within time window
                List<ProcessShearingData> shearingList = processShearingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessTurningData> turningList = processTurningDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessMpiData> mpiList = processMpiDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessForgingData> forgingList = processForgingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessQuenchingData> quenchingList = processQuenchingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessTemperingData> temperingList = processTemperingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessFinalCheckData> finalCheckList = processFinalCheckDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessTestingFinishingData> tfList = processTestingFinishingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                // Default shift hour labels
                List<String> defaultHourLabels = getDefaultShiftHourLabels(shift);

                // Build 8 hourly rows
                List<ProcessHourlyDefectRowDto> hourlyRows = new ArrayList<>();
                for (int i = 0; i < 8; i++) {
                        final int hIndex = i;
                        ProcessHourlyDefectRowDto row = new ProcessHourlyDefectRowDto();
                        row.setHourIndex(hIndex);
                        row.setHourLabel(i < defaultHourLabels.size() ? defaultHourLabels.get(i) : ("Hour " + (i + 1)));
                        row.setLotNo(lotNo);

                        // Shearing
                        findHourRecord(shearingList, hIndex, ProcessShearingData::getHourIndex).ifPresent(s -> {
                                if (s.getHourLabel() != null && !s.getHourLabel().trim().isEmpty()) row.setHourLabel(s.getHourLabel());
                                row.setNoProduction(Boolean.TRUE.equals(s.getNoProduction()));
                                row.setLengthCutBarRejected(s.getLengthCutBarRejected() != null ? s.getLengthCutBarRejected() : 0);
                                row.setImproperDiaRejected(s.getImproperDiaRejected() != null ? s.getImproperDiaRejected() : 0);
                                row.setSharpEdgesRejected(s.getSharpEdgesRejected() != null ? s.getSharpEdgesRejected() : 0);
                                row.setCrackedEdgesRejected(s.getCrackedEdgesRejected() != null ? s.getCrackedEdgesRejected() : 0);
                        });

                        // Turning
                        findHourRecord(turningList, hIndex, ProcessTurningData::getHourIndex).ifPresent(t -> {
                                if (t.getHourLabel() != null && !t.getHourLabel().trim().isEmpty() && (row.getHourLabel() == null || row.getHourLabel().startsWith("Hour "))) {
                                        row.setHourLabel(t.getHourLabel());
                                }
                                row.setParallelLengthRejected(t.getParallelLengthRejected() != null ? t.getParallelLengthRejected() : 0);
                                row.setFullTurningLengthRejected(t.getFullTurningLengthRejected() != null ? t.getFullTurningLengthRejected() : 0);
                                row.setTurningDiaRejected(t.getTurningDiaRejected() != null ? t.getTurningDiaRejected() : 0);
                        });

                        // MPI
                        findHourRecord(mpiList, hIndex, ProcessMpiData::getHourIndex).ifPresent(m -> {
                                if (m.getHourLabel() != null && !m.getHourLabel().trim().isEmpty() && (row.getHourLabel() == null || row.getHourLabel().startsWith("Hour "))) {
                                        row.setHourLabel(m.getHourLabel());
                                }
                                row.setMpiRejected(m.getMpiRejected() != null ? m.getMpiRejected() : 0);
                        });

                        // Forging
                        findHourRecord(forgingList, hIndex, ProcessForgingData::getHourIndex).ifPresent(f -> {
                                if (f.getHourLabel() != null && !f.getHourLabel().trim().isEmpty() && (row.getHourLabel() == null || row.getHourLabel().startsWith("Hour "))) {
                                        row.setHourLabel(f.getHourLabel());
                                }
                                row.setForgingTempRejected(f.getForgingTempRejected() != null ? f.getForgingTempRejected() : 0);
                                row.setForgingStabilisationRejectionRejected(f.getForgingStabilisationRejectionRejected() != null ? f.getForgingStabilisationRejectionRejected() : 0);
                                row.setImproperForgingRejected(f.getImproperForgingRejected() != null ? f.getImproperForgingRejected() : 0);
                                row.setForgingDefectRejected(f.getForgingDefectRejected() != null ? f.getForgingDefectRejected() : 0);
                                row.setForgingEmbossingRejected(f.getEmbossingDefectRejected() != null ? f.getEmbossingDefectRejected() : 0);
                        });

                        // Quenching
                        findHourRecord(quenchingList, hIndex, ProcessQuenchingData::getHourIndex).ifPresent(q -> {
                                if (q.getHourLabel() != null && !q.getHourLabel().trim().isEmpty() && (row.getHourLabel() == null || row.getHourLabel().startsWith("Hour "))) {
                                        row.setHourLabel(q.getHourLabel());
                                }
                                row.setQuenchingTemperatureRejected(q.getQuenchingTemperatureRejected() != null ? q.getQuenchingTemperatureRejected() : 0);
                                row.setQuenchingDurationRejected(q.getQuenchingDurationRejected() != null ? q.getQuenchingDurationRejected() : 0);
                                row.setQuenchingHardnessRejected(q.getQuenchingHardnessRejected() != null ? q.getQuenchingHardnessRejected() : 0);
                                row.setQuenchingBoxGaugeRejected(q.getBoxGaugeRejected() != null ? q.getBoxGaugeRejected() : 0);
                                row.setQuenchingFlatBearingAreaRejected(q.getFlatBearingAreaRejected() != null ? q.getFlatBearingAreaRejected() : 0);
                                row.setQuenchingFallingGaugeRejected(q.getFallingGaugeRejected() != null ? q.getFallingGaugeRejected() : 0);
                        });

                        // Tempering Base
                        findHourRecord(temperingList, hIndex, ProcessTemperingData::getHourIndex).ifPresent(temp -> {
                                row.setTemperingTemperatureRejected(temp.getTemperingTemperatureRejected() != null ? temp.getTemperingTemperatureRejected() : 0);
                                row.setTemperingDurationRejected(temp.getTemperingDurationRejected() != null ? temp.getTemperingDurationRejected() : 0);
                        });

                        // Final Check (Visual, Dims, Tempering Hardness)
                        findHourRecord(finalCheckList, hIndex, ProcessFinalCheckData::getHourIndex).ifPresent(fc -> {
                                row.setSurfaceDefectRejected(fc.getSurfaceDefectRejected() != null ? fc.getSurfaceDefectRejected() : 0);
                                row.setEmbossingDefectRejected(fc.getEmbossingDefectRejected() != null ? fc.getEmbossingDefectRejected() : 0);
                                row.setMarkingRejected(fc.getMarkingRejected() != null ? fc.getMarkingRejected() : 0);
                                row.setTemperingHardnessRejected(fc.getTemperingHardnessRejected() != null ? fc.getTemperingHardnessRejected() : 0);
                                row.setFinalBoxGaugeRejected(fc.getBoxGaugeRejected() != null ? fc.getBoxGaugeRejected() : 0);
                                row.setFinalFlatBearingAreaRejected(fc.getFlatBearingAreaRejected() != null ? fc.getFlatBearingAreaRejected() : 0);
                                row.setFinalFallingGaugeRejected(fc.getFallingGaugeRejected() != null ? fc.getFallingGaugeRejected() : 0);
                        });

                        // Testing & Finishing
                        findHourRecord(tfList, hIndex, ProcessTestingFinishingData::getHourIndex).ifPresent(tf -> {
                                row.setToeLoadRejected(tf.getToeLoadRejected() != null ? tf.getToeLoadRejected() : 0);
                                row.setWeightRejected(tf.getWeightRejected() != null ? tf.getWeightRejected() : 0);
                                row.setPaintIdentificationRejected(tf.getPaintIdentificationRejected() != null ? tf.getPaintIdentificationRejected() : 0);
                                row.setErcCoatingRejected(tf.getErcCoatingRejected() != null ? tf.getErcCoatingRejected() : 0);
                        });

                        hourlyRows.add(row);
                }

                ProcessDefectHourlyResponseDto response = new ProcessDefectHourlyResponseDto();
                response.setFinalResultId(p.getId());
                response.setCallNo(callNo);
                response.setShift(shift);
                response.setLineNo(lineNo);
                response.setLotNumber(lotNo);
                response.setCreatedBy(createdBy);
                response.setDateOfInspection(p.getDateOfInspection());
                response.setCreatedAt(p.getCreatedAt());

                // Resolve engineer display name
                if (createdBy != null && !createdBy.trim().isEmpty()) {
                        String cb = createdBy.trim();
                        UserMaster u = null;
                        try {
                                Integer uid = Integer.parseInt(cb);
                                u = userMasterRepository.findById(uid).orElse(null);
                        } catch (NumberFormatException ignored) {}

                        if (u == null) {
                                u = userMasterRepository.findFirstByEmployeeCode(cb)
                                                .or(() -> userMasterRepository.findFirstByUserName(cb))
                                                .orElse(null);
                        }

                        if (u != null) {
                                String name = (u.getFullName() != null && !u.getFullName().trim().isEmpty())
                                                ? u.getFullName().trim()
                                                : (u.getUsername() != null && !u.getUsername().trim().isEmpty() ? u.getUsername().trim() : "");
                                String empCode = (u.getEmployeeCode() != null && !u.getEmployeeCode().trim().isEmpty())
                                                ? u.getEmployeeCode().trim()
                                                : "";
                                if (!name.isEmpty() && !empCode.isEmpty()) {
                                        response.setEngineer(name + " (" + empCode + ")");
                                } else if (!name.isEmpty()) {
                                        response.setEngineer(name);
                                } else if (!empCode.isEmpty()) {
                                        response.setEngineer(empCode);
                                } else {
                                        response.setEngineer(cb);
                                }
                        } else {
                                response.setEngineer(cb);
                        }
                }

                response.setTotalManufactured(p.getTotalManufactured() != null ? p.getTotalManufactured() : 0);
                response.setTotalAccepted(p.getTotalAccepted() != null ? p.getTotalAccepted() : 0);
                response.setTotalRejected(p.getTotalRejected() != null ? p.getTotalRejected() : 0);

                response.setShearingManufactured(p.getShearingManufactured() != null ? p.getShearingManufactured() : 0);
                response.setShearingRejected(p.getShearingRejected() != null ? p.getShearingRejected() : 0);
                response.setTurningManufactured(p.getTurningManufactured() != null ? p.getTurningManufactured() : 0);
                response.setTurningRejected(p.getTurningRejected() != null ? p.getTurningRejected() : 0);
                response.setMpiManufactured(p.getMpiManufactured() != null ? p.getMpiManufactured() : 0);
                response.setMpiRejected(p.getMpiRejected() != null ? p.getMpiRejected() : 0);
                response.setForgingManufactured(p.getForgingManufactured() != null ? p.getForgingManufactured() : 0);
                response.setForgingRejected(p.getForgingRejected() != null ? p.getForgingRejected() : 0);
                response.setQuenchingManufactured(p.getQuenchingManufactured() != null ? p.getQuenchingManufactured() : 0);
                response.setQuenchingRejected(p.getQuenchingRejected() != null ? p.getQuenchingRejected() : 0);
                response.setTemperingManufactured(p.getTemperingManufactured() != null ? p.getTemperingManufactured() : 0);
                response.setTemperingRejected(p.getTemperingRejected() != null ? p.getTemperingRejected() : 0);

                response.setHourlyRows(hourlyRows);
                return response;
        }

        @Override
        public List<String> getAllProcessIcNumbers() {
                List<String> icNumbers = inspectionCallRepository.findAllProcessIcNumbers();
                return icNumbers != null ? icNumbers : new ArrayList<>();
        }

        @Override
        public void updateProcessDefectSummary(Long finalResultId, ProcessDefectSummaryUpdateRequest request) {
                updateProcessDefectSummary(finalResultId, request, false);
        }

        @Override
        public void updateProcessDefectSummary(Long finalResultId, ProcessDefectSummaryUpdateRequest request, boolean adminOverride) {
                ProcessLineFinalResult p = processLineFinalResultRepository.findById(finalResultId)
                                .orElseThrow(() -> new RuntimeException("Process Line Final Result not found for ID: " + finalResultId));

                LocalDate createdDate = p.getCreatedAt() != null ? p.getCreatedAt().toLocalDate() : p.getDateOfInspection();
                LocalDate today = LocalDate.now();
                LocalDate yesterday = today.minusDays(1);
                if (!adminOverride && createdDate != null && !createdDate.isEqual(today) && !createdDate.isEqual(yesterday)) {
                        throw new RuntimeException("Editing is disabled for records created before yesterday (Record date: " + createdDate + "). Only records created today or yesterday are allowed.");
                }

                String callNo = p.getInspectionCallNo();
                String shift = p.getShift();
                String lineNo = p.getLineNo();
                String lotNo = p.getLotNumber();
                String createdBy = p.getCreatedBy();
                String updatedBy = (request.getUpdatedBy() != null && !request.getUpdatedBy().trim().isEmpty()) ? request.getUpdatedBy().trim() : createdBy;

                if (!adminOverride && updatedBy != null && !updatedBy.trim().isEmpty() && createdBy != null && !createdBy.trim().isEmpty()) {
                        if (!isSameUser(updatedBy, createdBy)) {
                                throw new RuntimeException("Unauthorized: You can only edit your own shift records.");
                        }
                }
                LocalDateTime now = LocalDateTime.now();

                LocalDateTime createdAt = p.getCreatedAt() != null ? p.getCreatedAt() : now;
                LocalDateTime startDate = createdAt.minusMinutes(3);
                LocalDateTime endDate = createdAt.plusMinutes(3);

                // Fetch hourly entities to update
                List<ProcessShearingData> shearingList = processShearingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessTurningData> turningList = processTurningDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessMpiData> mpiList = processMpiDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessForgingData> forgingList = processForgingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessQuenchingData> quenchingList = processQuenchingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessTemperingData> temperingList = processTemperingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessFinalCheckData> finalCheckList = processFinalCheckDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                List<ProcessTestingFinishingData> tfList = processTestingFinishingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());

                // Update hourly records if provided in request
                if (request.getHourlyRows() != null && !request.getHourlyRows().isEmpty()) {
                        for (ProcessHourlyDefectRowDto hDto : request.getHourlyRows()) {
                                int hIndex = hDto.getHourIndex() != null ? hDto.getHourIndex() : 0;

                                // Shearing
                                findHourRecord(shearingList, hIndex, ProcessShearingData::getHourIndex).ifPresent(s -> {
                                        s.setLengthCutBarRejected(hDto.getLengthCutBarRejected());
                                        s.setImproperDiaRejected(hDto.getImproperDiaRejected());
                                        s.setSharpEdgesRejected(hDto.getSharpEdgesRejected());
                                        s.setCrackedEdgesRejected(hDto.getCrackedEdgesRejected());
                                        s.setUpdatedBy(updatedBy);
                                        s.setUpdatedAt(now);
                                        processShearingDataRepository.save(s);
                                });

                                // Turning
                                findHourRecord(turningList, hIndex, ProcessTurningData::getHourIndex).ifPresent(t -> {
                                        t.setParallelLengthRejected(hDto.getParallelLengthRejected());
                                        t.setFullTurningLengthRejected(hDto.getFullTurningLengthRejected());
                                        t.setTurningDiaRejected(hDto.getTurningDiaRejected());
                                        t.setUpdatedBy(updatedBy);
                                        t.setUpdatedAt(now);
                                        processTurningDataRepository.save(t);
                                });

                                // MPI
                                findHourRecord(mpiList, hIndex, ProcessMpiData::getHourIndex).ifPresent(m -> {
                                        m.setMpiRejected(hDto.getMpiRejected());
                                        m.setUpdatedBy(updatedBy);
                                        m.setUpdatedAt(now);
                                        processMpiDataRepository.save(m);
                                });

                                // Forging
                                findHourRecord(forgingList, hIndex, ProcessForgingData::getHourIndex).ifPresent(f -> {
                                        f.setForgingTempRejected(hDto.getForgingTempRejected());
                                        f.setForgingStabilisationRejectionRejected(hDto.getForgingStabilisationRejectionRejected());
                                        f.setImproperForgingRejected(hDto.getImproperForgingRejected());
                                        f.setForgingDefectRejected(hDto.getForgingDefectRejected());
                                        f.setEmbossingDefectRejected(hDto.getForgingEmbossingRejected());
                                        f.setUpdatedBy(updatedBy);
                                        f.setUpdatedAt(now);
                                        processForgingDataRepository.save(f);
                                });

                                // Quenching
                                findHourRecord(quenchingList, hIndex, ProcessQuenchingData::getHourIndex).ifPresent(q -> {
                                        q.setQuenchingTemperatureRejected(hDto.getQuenchingTemperatureRejected());
                                        q.setQuenchingDurationRejected(hDto.getQuenchingDurationRejected());
                                        q.setQuenchingHardnessRejected(hDto.getQuenchingHardnessRejected());
                                        q.setBoxGaugeRejected(hDto.getQuenchingBoxGaugeRejected());
                                        q.setFlatBearingAreaRejected(hDto.getQuenchingFlatBearingAreaRejected());
                                        q.setFallingGaugeRejected(hDto.getQuenchingFallingGaugeRejected());
                                        q.setUpdatedBy(updatedBy);
                                        q.setUpdatedAt(now);
                                        processQuenchingDataRepository.save(q);
                                });

                                // Tempering Base
                                findHourRecord(temperingList, hIndex, ProcessTemperingData::getHourIndex).ifPresent(temp -> {
                                        temp.setTemperingTemperatureRejected(hDto.getTemperingTemperatureRejected());
                                        temp.setTemperingDurationRejected(hDto.getTemperingDurationRejected());
                                        temp.setUpdatedBy(updatedBy);
                                        temp.setUpdatedAt(now);
                                        processTemperingDataRepository.save(temp);
                                });

                                // Final Check
                                findHourRecord(finalCheckList, hIndex, ProcessFinalCheckData::getHourIndex).ifPresent(fc -> {
                                        fc.setSurfaceDefectRejected(hDto.getSurfaceDefectRejected());
                                        fc.setEmbossingDefectRejected(hDto.getEmbossingDefectRejected());
                                        fc.setMarkingRejected(hDto.getMarkingRejected());
                                        fc.setTemperingHardnessRejected(hDto.getTemperingHardnessRejected());
                                        fc.setBoxGaugeRejected(hDto.getFinalBoxGaugeRejected());
                                        fc.setFlatBearingAreaRejected(hDto.getFinalFlatBearingAreaRejected());
                                        fc.setFallingGaugeRejected(hDto.getFinalFallingGaugeRejected());
                                        fc.setUpdatedBy(updatedBy);
                                        fc.setUpdatedAt(now);
                                        processFinalCheckDataRepository.save(fc);
                                });

                                // Testing & Finishing
                                findHourRecord(tfList, hIndex, ProcessTestingFinishingData::getHourIndex).ifPresent(tf -> {
                                        tf.setToeLoadRejected(hDto.getToeLoadRejected());
                                        tf.setWeightRejected(hDto.getWeightRejected());
                                        tf.setPaintIdentificationRejected(hDto.getPaintIdentificationRejected());
                                        tf.setErcCoatingRejected(hDto.getErcCoatingRejected());
                                        tf.setUpdatedBy(updatedBy);
                                        tf.setUpdatedAt(now);
                                        processTestingFinishingDataRepository.save(tf);
                                });
                        }
                }

                // Update metadata fields if provided
                String newShift = (request.getShift() != null && !request.getShift().trim().isEmpty()) ? request.getShift().trim().toUpperCase() : shift;
                String newLineNo = (request.getLineNo() != null && !request.getLineNo().trim().isEmpty()) ? request.getLineNo().trim() : lineNo;
                String newCreatedBy = createdBy;
                if (request.getEngineer() != null && !request.getEngineer().trim().isEmpty()) {
                        String engStr = request.getEngineer().trim();
                        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\(([^)]+)\\)").matcher(engStr);
                        String extractedCode = m.find() ? m.group(1).trim() : engStr;
                        UserMaster u = userMasterRepository.findFirstByEmployeeCode(extractedCode)
                                        .or(() -> userMasterRepository.findFirstByUserName(extractedCode))
                                        .orElse(null);
                        if (u != null) {
                                newCreatedBy = String.valueOf(u.getUserId());
                        } else if (request.getCreatedBy() != null && !request.getCreatedBy().trim().isEmpty()) {
                                newCreatedBy = request.getCreatedBy().trim();
                        }
                } else if (request.getCreatedBy() != null && !request.getCreatedBy().trim().isEmpty()) {
                        newCreatedBy = request.getCreatedBy().trim();
                }
                LocalDate newDate = request.getDateOfInspection() != null ? request.getDateOfInspection() : p.getDateOfInspection();

                boolean metadataChanged = !newShift.equalsIgnoreCase(shift) || !newLineNo.equalsIgnoreCase(lineNo) || !newCreatedBy.equalsIgnoreCase(createdBy);

                if (metadataChanged) {
                        for (ProcessShearingData s : shearingList) { s.setShift(newShift); s.setLineNo(newLineNo); s.setCreatedBy(newCreatedBy); s.setUpdatedBy(updatedBy); s.setUpdatedAt(now); }
                        processShearingDataRepository.saveAll(shearingList);
                        for (ProcessTurningData t : turningList) { t.setShift(newShift); t.setLineNo(newLineNo); t.setCreatedBy(newCreatedBy); t.setUpdatedBy(updatedBy); t.setUpdatedAt(now); }
                        processTurningDataRepository.saveAll(turningList);
                        for (ProcessMpiData m : mpiList) { m.setShift(newShift); m.setLineNo(newLineNo); m.setCreatedBy(newCreatedBy); m.setUpdatedBy(updatedBy); m.setUpdatedAt(now); }
                        processMpiDataRepository.saveAll(mpiList);
                        for (ProcessForgingData f : forgingList) { f.setShift(newShift); f.setLineNo(newLineNo); f.setCreatedBy(newCreatedBy); f.setUpdatedBy(updatedBy); f.setUpdatedAt(now); }
                        processForgingDataRepository.saveAll(forgingList);
                        for (ProcessQuenchingData q : quenchingList) { q.setShift(newShift); q.setLineNo(newLineNo); q.setCreatedBy(newCreatedBy); q.setUpdatedBy(updatedBy); q.setUpdatedAt(now); }
                        processQuenchingDataRepository.saveAll(quenchingList);
                        for (ProcessTemperingData temp : temperingList) { temp.setShift(newShift); temp.setLineNo(newLineNo); temp.setCreatedBy(newCreatedBy); temp.setUpdatedBy(updatedBy); temp.setUpdatedAt(now); }
                        processTemperingDataRepository.saveAll(temperingList);
                        for (ProcessFinalCheckData fc : finalCheckList) { fc.setShift(newShift); fc.setLineNo(newLineNo); fc.setCreatedBy(newCreatedBy); fc.setUpdatedBy(updatedBy); fc.setUpdatedAt(now); }
                        processFinalCheckDataRepository.saveAll(finalCheckList);
                        for (ProcessTestingFinishingData tf : tfList) { tf.setShift(newShift); tf.setLineNo(newLineNo); tf.setCreatedBy(newCreatedBy); tf.setUpdatedBy(updatedBy); tf.setUpdatedAt(now); }
                        processTestingFinishingDataRepository.saveAll(tfList);
                }

                // Stage-wise re-aggregation
                int shearingRej = request.getShearingRejected() != null ? request.getShearingRejected() : 0;
                int turningRej = request.getTurningRejected() != null ? request.getTurningRejected() : 0;
                int mpiRej = request.getMpiRejected() != null ? request.getMpiRejected() : 0;
                int forgingRej = request.getForgingRejected() != null ? request.getForgingRejected() : 0;
                int quenchingRej = request.getQuenchingRejected() != null ? request.getQuenchingRejected() : 0;
                int temperingRej = request.getTemperingRejected() != null ? request.getTemperingRejected() : 0;

                int calculatedTotalRejected = shearingRej + turningRej + mpiRej + forgingRej + quenchingRej + temperingRej;
                int finalTotalRejected = request.getTotalRejected() != null ? request.getTotalRejected() : calculatedTotalRejected;
                int finalTotalAccepted = request.getTotalAccepted() != null ? request.getTotalAccepted() : (p.getTotalAccepted() != null ? p.getTotalAccepted() : 0);

                // Update ProcessLineFinalResult
                p.setShift(newShift);
                p.setLineNo(newLineNo);
                p.setCreatedBy(newCreatedBy);
                p.setDateOfInspection(newDate);

                p.setShearingRejected(shearingRej);
                p.setTurningRejected(turningRej);
                p.setMpiRejected(mpiRej);
                p.setForgingRejected(forgingRej);
                p.setQuenchingRejected(quenchingRej);
                p.setTemperingRejected(temperingRej);
                p.setTotalRejected(finalTotalRejected);
                p.setTotalAccepted(finalTotalAccepted);

                if (request.getShearingManufactured() != null) {
                        p.setShearingManufactured(request.getShearingManufactured());
                        p.setShearingAccepted(Math.max(0, request.getShearingManufactured() - shearingRej));
                }
                if (request.getTurningManufactured() != null) {
                        p.setTurningManufactured(request.getTurningManufactured());
                        p.setTurningAccepted(Math.max(0, request.getTurningManufactured() - turningRej));
                }
                if (request.getMpiManufactured() != null) {
                        p.setMpiManufactured(request.getMpiManufactured());
                        p.setMpiAccepted(Math.max(0, request.getMpiManufactured() - mpiRej));
                }
                if (request.getForgingManufactured() != null) {
                        p.setForgingManufactured(request.getForgingManufactured());
                        p.setForgingAccepted(Math.max(0, request.getForgingManufactured() - forgingRej));
                }
                if (request.getQuenchingManufactured() != null) {
                        p.setQuenchingManufactured(request.getQuenchingManufactured());
                        p.setQuenchingAccepted(Math.max(0, request.getQuenchingManufactured() - quenchingRej));
                }
                if (request.getTemperingManufactured() != null) {
                        p.setTemperingManufactured(request.getTemperingManufactured());
                        p.setTemperingAccepted(Math.max(0, request.getTemperingManufactured() - temperingRej));
                }
                if (request.getTotalManufactured() != null) p.setTotalManufactured(request.getTotalManufactured());

                p.setUpdatedBy(updatedBy);
                p.setUpdatedAt(now);
                processLineFinalResultRepository.save(p);

                // Reconcile PROCESS_IE_QTY for old and new keys
                reconcileProcessIeQty(callNo, shift, lotNo, createdBy);
                if (metadataChanged) {
                        reconcileProcessIeQty(callNo, newShift, lotNo, newCreatedBy);
                }
        }

        private UserMaster resolveUserMaster(String key) {
                if (key == null || key.trim().isEmpty()) return null;
                String k = key.trim();
                UserMaster u = null;
                try {
                        Integer uid = Integer.parseInt(k);
                        u = userMasterRepository.findById(uid).orElse(null);
                } catch (NumberFormatException ignored) {}
                if (u == null) {
                        u = userMasterRepository.findFirstByEmployeeCode(k)
                                        .or(() -> userMasterRepository.findFirstByUserName(k))
                                        .orElse(null);
                }
                return u;
        }

        private boolean isSameUser(String userA, String userB) {
                if (userA == null || userB == null) return false;
                if (userA.trim().equalsIgnoreCase(userB.trim())) return true;
                UserMaster ua = resolveUserMaster(userA);
                UserMaster ub = resolveUserMaster(userB);
                if (ua != null && ub != null && ua.getUserId() != null) {
                        return ua.getUserId().equals(ub.getUserId());
                }
                return false;
        }

        @Override
        public void deleteProcessDefectSummary(Long finalResultId, String userId) {
                deleteProcessDefectSummary(finalResultId, userId, false);
        }

        @Override
        public void deleteProcessDefectSummary(Long finalResultId, String userId, boolean adminOverride) {
                ProcessLineFinalResult p = processLineFinalResultRepository.findById(finalResultId)
                                .orElseThrow(() -> new RuntimeException("Process Line Final Result not found for ID: " + finalResultId));

                LocalDate createdDate = p.getCreatedAt() != null ? p.getCreatedAt().toLocalDate() : p.getDateOfInspection();
                LocalDate today = LocalDate.now();
                LocalDate yesterday = today.minusDays(1);
                if (!adminOverride && createdDate != null && !createdDate.isEqual(today) && !createdDate.isEqual(yesterday)) {
                        throw new RuntimeException("Deleting is disabled for records created before yesterday (Record date: " + createdDate + "). Only records created today or yesterday are allowed.");
                }

                String callNo = p.getInspectionCallNo();
                String shift = p.getShift();
                String lineNo = p.getLineNo();
                String lotNo = p.getLotNumber();
                String createdBy = p.getCreatedBy();

                if (!adminOverride && userId != null && !userId.trim().isEmpty() && createdBy != null && !createdBy.trim().isEmpty()) {
                        if (!isSameUser(userId, createdBy)) {
                                throw new RuntimeException("Unauthorized: You can only delete your own shift records.");
                        }
                }

                LocalDateTime createdAt = p.getCreatedAt() != null ? p.getCreatedAt() : LocalDateTime.now();
                LocalDateTime startDate = createdAt.minusMinutes(3);
                LocalDateTime endDate = createdAt.plusMinutes(3);

                // 1. Delete associated submodule defect rows within time window
                List<ProcessShearingData> shearList = processShearingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());
                if (!shearList.isEmpty()) processShearingDataRepository.deleteAll(shearList);

                List<ProcessTurningData> turnList = processTurningDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());
                if (!turnList.isEmpty()) processTurningDataRepository.deleteAll(turnList);

                List<ProcessMpiData> mpiList = processMpiDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());
                if (!mpiList.isEmpty()) processMpiDataRepository.deleteAll(mpiList);

                List<ProcessForgingData> forgeList = processForgingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());
                if (!forgeList.isEmpty()) processForgingDataRepository.deleteAll(forgeList);

                List<ProcessQuenchingData> quenchList = processQuenchingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());
                if (!quenchList.isEmpty()) processQuenchingDataRepository.deleteAll(quenchList);

                List<ProcessTemperingData> tempList = processTemperingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());
                if (!tempList.isEmpty()) processTemperingDataRepository.deleteAll(tempList);

                List<ProcessFinalCheckData> fcList = processFinalCheckDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());
                if (!fcList.isEmpty()) processFinalCheckDataRepository.deleteAll(fcList);

                List<ProcessTestingFinishingData> tfList = processTestingFinishingDataRepository.findByInspectionCallNo(callNo).stream()
                                .filter(e -> (shift == null || shift.equalsIgnoreCase(e.getShift()))
                                                && (lotNo == null || e.getLotNo() == null || lotNo.trim().equalsIgnoreCase(e.getLotNo().trim()))
                                                && (lineNo == null || lineNo.equalsIgnoreCase(e.getLineNo()))
                                                && (createdBy == null || createdBy.equals(e.getCreatedBy()))
                                                && (e.getCreatedAt() != null && !e.getCreatedAt().isBefore(startDate) && !e.getCreatedAt().isAfter(endDate)))
                                .collect(Collectors.toList());
                if (!tfList.isEmpty()) processTestingFinishingDataRepository.deleteAll(tfList);

                // 2. Delete ProcessLineFinalResult entity
                processLineFinalResultRepository.delete(p);

                // 3. Reconcile or Delete from PROCESS_IE_QTY
                reconcileProcessIeQty(callNo, shift, lotNo, createdBy);
        }

        private void reconcileProcessIeQty(String callNo, String shift, String lotNo, String createdBy) {
                // Find all remaining ProcessLineFinalResult rows for this (callNo, shift, lotNo, createdBy)
                List<ProcessLineFinalResult> remaining = processLineFinalResultRepository.findByInspectionCallNo(callNo).stream()
                                .filter(r -> (shift == null || shift.equalsIgnoreCase(r.getShift()))
                                                && (lotNo == null || r.getLotNumber() == null || lotNo.trim().equalsIgnoreCase(r.getLotNumber().trim()))
                                                && (createdBy == null || createdBy.equals(r.getCreatedBy())))
                                .collect(Collectors.toList());

                // Find matching ProcessIeQty rows
                List<ProcessIeQty> ieQtys = processIeQtyRepository.findByRequestId(callNo).stream()
                                .filter(q -> (shift == null || shift.equalsIgnoreCase(q.getSwiftCode()))
                                                && (lotNo == null || q.getLotNumber() == null || lotNo.trim().equalsIgnoreCase(q.getLotNumber().trim())))
                                .collect(Collectors.toList());

                if (remaining.isEmpty()) {
                        // All lines deleted for this shift/lot -> delete from PROCESS_IE_QTY
                        if (!ieQtys.isEmpty()) {
                                processIeQtyRepository.deleteAll(ieQtys);
                        }
                } else {
                        // Re-aggregate from remaining lines
                        int totalAccepted = remaining.stream().mapToInt(r -> r.getTotalAccepted() != null ? r.getTotalAccepted() : 0).sum();
                        int totalRejected = remaining.stream().mapToInt(r -> r.getTotalRejected() != null ? r.getTotalRejected() : 0).sum();
                        int totalMfg = remaining.stream().mapToInt(r -> r.getTotalManufactured() != null ? r.getTotalManufactured() : 0).sum();

                        for (ProcessIeQty qty : ieQtys) {
                                qty.setInspectedQty(totalAccepted);
                                qty.setRejectedQty(BigDecimal.valueOf(totalRejected));
                                if (totalMfg > 0) qty.setManufactureQty(totalMfg);
                                processIeQtyRepository.save(qty);
                        }
                }
        }

        private List<String> getDefaultShiftHourLabels(String shift) {
                if ("B".equalsIgnoreCase(shift)) {
                        return Arrays.asList("14:00-15:00", "15:00-16:00", "16:00-17:00", "17:00-18:00", "18:00-19:00", "19:00-20:00", "20:00-21:00", "21:00-22:00");
                } else if ("C".equalsIgnoreCase(shift)) {
                        return Arrays.asList("22:00-23:00", "23:00-00:00", "00:00-01:00", "01:00-02:00", "02:00-03:00", "03:00-04:00", "04:00-05:00", "05:00-06:00");
                } else if ("G".equalsIgnoreCase(shift)) {
                        return Arrays.asList("09:00-10:00", "10:00-11:00", "11:00-12:00", "12:00-13:00", "13:00-14:00", "14:00-15:00", "15:00-16:00", "16:00-17:00");
                }
                return Arrays.asList("06:00-07:00", "07:00-08:00", "08:00-09:00", "09:00-10:00", "10:00-11:00", "11:00-12:00", "12:00-13:00", "13:00-14:00");
        }

        @Override
        public Long lookupProcessFinalResultId(String callNo, String shift, String lotNo, String lineNo) {
                if (callNo == null || callNo.trim().isEmpty()) return null;
                List<ProcessLineFinalResult> list = processLineFinalResultRepository.findByInspectionCallNo(callNo.trim());
                if (list == null || list.isEmpty()) return null;

                // 1. Try exact match on (shift, lotNumber, lineNo)
                for (ProcessLineFinalResult p : list) {
                        boolean matchShift = shift == null || shift.trim().isEmpty() || shift.trim().equalsIgnoreCase(p.getShift());
                        boolean matchLot = lotNo == null || lotNo.trim().isEmpty() || lotNo.trim().equalsIgnoreCase(p.getLotNumber());
                        boolean matchLine = lineNo == null || lineNo.trim().isEmpty() || lineNo.trim().equalsIgnoreCase(p.getLineNo());
                        if (matchShift && matchLot && matchLine) {
                                return p.getId();
                        }
                }

                // 2. Try match on (shift, lotNumber)
                for (ProcessLineFinalResult p : list) {
                        boolean matchShift = shift == null || shift.trim().isEmpty() || shift.trim().equalsIgnoreCase(p.getShift());
                        boolean matchLot = lotNo == null || lotNo.trim().isEmpty() || lotNo.trim().equalsIgnoreCase(p.getLotNumber());
                        if (matchShift && matchLot) {
                                return p.getId();
                        }
                }

                // 3. Fallback: match by shift alone
                for (ProcessLineFinalResult p : list) {
                        if (shift != null && !shift.trim().isEmpty() && shift.trim().equalsIgnoreCase(p.getShift())) {
                                return p.getId();
                        }
                }

                return list.get(0).getId();
        }
}

