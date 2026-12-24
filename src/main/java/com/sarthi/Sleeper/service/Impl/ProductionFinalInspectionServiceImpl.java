package com.sarthi.Sleeper.service.Impl;

import com.sarthi.Sleeper.dto.BadSleeperDto;
import com.sarthi.Sleeper.dto.BatchInspectionResponseDto;
import com.sarthi.Sleeper.dto.FinalInspectionDtos.*;
import com.sarthi.Sleeper.entity.DemouldingInspection;
import com.sarthi.Sleeper.entity.DemouldingDefectiveSleeper;
import com.sarthi.Sleeper.entity.EtSleeperDetails;
import com.sarthi.Sleeper.entity.FinalInspection.*;
import com.sarthi.Sleeper.entity.InspectionReasonMaster;
import com.sarthi.Sleeper.entity.MomentOfResistance;
import com.sarthi.Sleeper.entity.MomentOfResistanceTest;
import com.sarthi.Sleeper.entity.ProductionDeclaration.ProductionDeclaration;
import com.sarthi.Sleeper.entity.ProductionDeclaration.ProductionSleeper;
import com.sarthi.Sleeper.repository.*;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.*;
import com.sarthi.Sleeper.repository.ProductionDeclaration.ProductionBenchGroupRepository;
import com.sarthi.Sleeper.repository.ProductionDeclaration.ProductionDeclarationRepository;
import com.sarthi.Sleeper.repository.ProductionDeclaration.ProductionSleeperRepository;
import com.sarthi.Sleeper.service.ProductionFinalInspectionService;
import com.sarthi.entity.UserMaster;
import com.sarthi.repository.UserMasterRepository;

import java.util.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import java.sql.Statement;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

@Service
public class ProductionFinalInspectionServiceImpl implements ProductionFinalInspectionService {


    @Autowired
    private InspectionModuleRepository moduleRepository;

    @Autowired
    private UserMasterRepository userMasterRepository;

    @Autowired
    private InspectionTestHeaderRepository headerRepository;

    @Autowired
    private InspectionTestResultRepository resultRepository;

    @Autowired
    private InspectionParameterRepository parameterRepository;

    @Autowired
    private InspectionParameterResultRepository parameterResultRepository;
    @Autowired
    private ProductionDeclarationRepository productionDeclarationRepository;
    @Autowired
    private ProductionSleeperRepository productionSleeperRepository;
    @Autowired
    private SleeperWorkflowRepository sleeperWorkflowRepository;
    @Autowired
    private DemouldingDefectiveSleeperRepository demouldingDefectiveSleeperRepository;

    @Autowired
    private SteamCubeSampleDeclarationRepository steamCubeSampleDeclarationRepository;
    @Autowired
    private DemouldingInspectionRepository demouldingInspectionRepository;
    @Autowired
    private WaterCubeStrengthTestRepository waterCubeStrengthTestRepository;
    @Autowired
    private com.sarthi.Sleeper.service.WaterCubeLotService waterCubeLotService;
    @Autowired
    private MomentOfResistanceTestRepository momentOfResistanceTestRepository;
    @Autowired
    private MomentOfResistanceRepository momentOfResistanceRepository;

    @Autowired
    private EtSleeperDetailsRepository etSleeperDetailsRepository;

    @Autowired
    private SleeperInspectionCallRepository inspectionCallRepository;

    @Autowired
    private InspectionReasonMasterRepository reasonRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ProductionBatchIcLockService productionBatchIcLockService;


    /*  @Override
      public void saveInspection(InspectionSaveRequestDto dto) {

          InspectionModule module =
                  moduleRepository.findById(dto.getModuleId())
                          .orElseThrow();

          InspectionTestHeader header = new InspectionTestHeader();

          header.setBatchId(dto.getBatchId());
          header.setModule(module);
          header.setShift(dto.getShift());
          header.setCreatedBy(dto.getCreatedBy());
          header.setTestDate(LocalDate.now());
          header.setCreatedDate(LocalDateTime.now());

          headerRepository.save(header);

          for (SleeperInspectionDto sleeperDto : dto.getSleepers()) {

              InspectionTestResult result = new InspectionTestResult();

              result.setTestHeader(header);
              result.setSleeperId(sleeperDto.getSleeperId());
              result.setSleeperNo(sleeperDto.getSleeperNo());
              result.setResult(sleeperDto.getResult());
              result.setRejectionReason(sleeperDto.getRejectionReason());

              resultRepository.save(result);

              if (sleeperDto.getParameters() != null) {

                  for (ParameterInspectionDto paramDto : sleeperDto.getParameters()) {

                      InspectionParameter parameter =
                              parameterRepository.findById(paramDto.getParameterId())
                                      .orElseThrow();

                      InspectionParameterResult paramResult =
                              new InspectionParameterResult();

                      paramResult.setTestResult(result);
                      paramResult.setParameter(parameter);
                      paramResult.setParameterResult(paramDto.getResult());

                      parameterResultRepository.save(paramResult);
                  }
              }
          }
          checkAndUpdateModuleCompletion(dto.getBatchId(), dto.getModuleId());
      }*/
    /** Leaves out sleepers already covered by an issued Final IC: their accepted results stay as they are. */
    private void dropFrozenSleepers(InspectionSaveRequestDto dto) {
        if (dto.getSleepers() == null || dto.getSleepers().isEmpty()) return;
        Set<Long> frozen = productionBatchIcLockService.frozenSleeperIds(dto.getBatchId());
        if (frozen.isEmpty()) return;
        dto.setSleepers(dto.getSleepers().stream()
                .filter(sl -> sl.getSleeperId() == null || !frozen.contains(sl.getSleeperId()))
                .collect(Collectors.toList()));
    }

    @Transactional
    @Override
    public void saveInspection(InspectionSaveRequestDto dto) {
        // Final IC lock: sleepers already covered by an issued Final IC are frozen; the rest of a partly
        // offered batch can still be tested (a fully covered batch stays locked).
        productionBatchIcLockService.assertTestsEditable(dto.getBatchId(), dto.getSleepers() == null ? List.of()
                : dto.getSleepers().stream()
                        .filter(sl -> !"PENDING".equalsIgnoreCase(sl.getResult()))
                        .map(sl -> new Object[]{sl.getSleeperId(), sl.getSleeperNo()})
                        .toList());
        dropFrozenSleepers(dto);
        try {
            InspectionModule module = moduleRepository
                    .findById(dto.getModuleId())
                    .orElseThrow(() -> new IllegalArgumentException("Module not found: " + dto.getModuleId()));

            InspectionTestHeader header = new InspectionTestHeader();
            header.setBatchId(dto.getBatchId());
            header.setModule(module);
            header.setShift(dto.getShift());
            header.setCreatedBy(dto.getCreatedBy());
            header.setTestDate(LocalDate.now());
            header.setCreatedDate(LocalDateTime.now());
            header.setSleeperType(dto.getSleeperType());
            headerRepository.save(header);

            // Pre-fetch parameters to a map
            Map<Long, InspectionParameter> parameterMap = parameterRepository.findAll()
                    .stream()
                    .collect(Collectors.toMap(InspectionParameter::getId, p -> p));

            // Pre-fetch reasons to a map (Eliminate N+1 query)
            Map<Long, InspectionReasonMaster> reasonMap = reasonRepository.findAll()
                    .stream()
                    .collect(Collectors.toMap(InspectionReasonMaster::getId, r -> r));

            // Pre-fetch existing active records for the batch/module (Eliminate N+1 query)
            // Read only: these are managed entities, so changing them here would be flushed on commit and would
            // deactivate (and stamp this IE on) every earlier result of the batch, not just the sleepers being saved.
            // STEP 4 below deactivates exactly the incoming sleepers.
            List<InspectionTestResult> allExistingActive = resultRepository
                    .findByTestHeader_BatchIdAndModuleIdAndActiveTrue(dto.getBatchId(), dto.getModuleId());

            // Collections for bulk save
            List<InspectionTestResult> newResultsToSave = new ArrayList<>();
            List<InspectionParameterResult> newParameterResults = new ArrayList<>();

            // Process sleepers sequentially in memory
            for (SleeperInspectionDto sleeperDto : dto.getSleepers()) {
                if ("PENDING".equalsIgnoreCase(sleeperDto.getResult())) {
                    continue;
                }

                // Create new record
                InspectionTestResult result = new InspectionTestResult();
                result.setTestHeader(header);
                result.setSleeperId(sleeperDto.getSleeperId());
                result.setSleeperNo(sleeperDto.getSleeperNo());
                result.setResult(sleeperDto.getResult());
                result.setRejectionReason(sleeperDto.getRejectionReason());
                result.setModuleId(module.getId());
                result.setActive(true);
                newResultsToSave.add(result);

                // Process parameters
                if (sleeperDto.getParameters() != null) {
                    for (ParameterInspectionDto paramDto : sleeperDto.getParameters()) {
                        InspectionParameter parameter = parameterMap.get(paramDto.getParameterId());
                        if (parameter == null) continue; // Skip if parameter mapping fails

                        Long reasonId = null;
                        if (paramDto.getSubReasonId() != null) {
                            reasonId = paramDto.getSubReasonId();
                        } else if (paramDto.getMainReasonId() != null) {
                            reasonId = paramDto.getMainReasonId();
                        }

                        InspectionReasonMaster reason = null;
                        if (reasonId != null) {
                            reason = reasonMap.get(reasonId);
                            if (reason == null) {
                                throw new IllegalArgumentException("Reason not found for ID: " + reasonId);
                            }
                        }

                        InspectionParameterResult paramResult = new InspectionParameterResult();
                        paramResult.setTestResult(result);
                        paramResult.setParameter(parameter);
                        paramResult.setParameterResult(paramDto.getResult());
                        paramResult.setReasonMaster(reason);
                        
                        newParameterResults.add(paramResult);
                    }
                }
            }

            // STEP 4: Deactivate only incoming sleepers being updated so prior inspected sleepers remain active
            Set<Long> incomingIds = dto.getSleepers().stream()
                    .map(SleeperInspectionDto::getSleeperId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());

            Set<String> incomingNos = dto.getSleepers().stream()
                    .map(SleeperInspectionDto::getSleeperNo)
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .collect(Collectors.toSet());

            List<InspectionTestResult> toDeactivate = allExistingActive.stream()
                    .filter(r -> (r.getSleeperId() != null && incomingIds.contains(r.getSleeperId())) ||
                                 (r.getSleeperNo() != null && incomingNos.contains(r.getSleeperNo().trim())))
                    .toList();

            if (!toDeactivate.isEmpty()) {
                String ids = toDeactivate.stream()
                        .map(r -> String.valueOf(r.getId()))
                        .collect(Collectors.joining(","));
                String updateSql = "UPDATE inspection_test_result SET active = false, updated_by = ?, updated_date = ? WHERE id IN (" + ids + ")";
                jdbcTemplate.update(updateSql, dto.getCreatedBy(), LocalDateTime.now());
            }

            if (!newResultsToSave.isEmpty()) {
                StringBuilder sql = new StringBuilder("INSERT INTO inspection_test_result (test_header_id, sleeper_id, sleeper_no, result, rejection_reason, module_id, active) VALUES ");
                Object[] params = new Object[newResultsToSave.size() * 7];
                int pIdx = 0;
                for (int i = 0; i < newResultsToSave.size(); i++) {
                    if (i > 0) sql.append(", ");
                    sql.append("(?, ?, ?, ?, ?, ?, ?)");
                    InspectionTestResult r = newResultsToSave.get(i);
                    params[pIdx++] = r.getTestHeader().getId();
                    params[pIdx++] = r.getSleeperId();
                    params[pIdx++] = r.getSleeperNo();
                    params[pIdx++] = r.getResult();
                    params[pIdx++] = r.getRejectionReason();
                    params[pIdx++] = r.getModuleId();
                    params[pIdx++] = r.getActive();
                }

                KeyHolder keyHolder = new GeneratedKeyHolder();
                jdbcTemplate.update(connection -> {
                    PreparedStatement ps = connection.prepareStatement(sql.toString(), Statement.RETURN_GENERATED_KEYS);
                    for (int i = 0; i < params.length; i++) {
                        ps.setObject(i + 1, params[i]);
                    }
                    return ps;
                }, keyHolder);

                List<Map<String, Object>> keys = keyHolder.getKeyList();
                for (int i = 0; i < newResultsToSave.size(); i++) {
                    Map<String, Object> keyMap = keys.get(i);
                    Long generatedId = ((Number) keyMap.values().iterator().next()).longValue();
                    newResultsToSave.get(i).setId(generatedId);
                }
            }
            
            bulkInsertParameterResults(newParameterResults);

            checkAndUpdateModuleCompletion(dto.getBatchId(), dto.getModuleId(), dto.getSleeperType());

        } catch (Exception e) {
            throw new RuntimeException("Failed to save inspection data: " + e.getMessage(), e);
        }
    }

    /**
     * Keeps only the batches whose live final-inspection testing meets the completion rule for all three modules,
     * computed exactly like the IE's batch list (getAllBatchTesting): distinct active tested sleepers of the module /
     * (declared sleepers - demoulding rejections); Visual 100%, Critical 10% (T-39) / 20% (T-45),
     * Non-Critical 1% (T-39) / 5% (T-45).
     */
    private List<Long> keepBatchesMeetingLiveTestRule(List<Long> batchIds, String sleeperType, String plantId) {
        if (batchIds == null || batchIds.isEmpty()) return batchIds;
        List<Long> ids = new ArrayList<>(new java.util.LinkedHashSet<>(batchIds));

        // Batch number (for demoulding rejections) and declared sleepers of each batch
        Map<Long, String> batchNoById = new java.util.HashMap<>();
        for (ProductionDeclaration d : productionDeclarationRepository.findByIdIn(ids)) {
            if (d != null && d.getId() != null && d.getBatchNumber() != null) batchNoById.put(d.getId(), d.getBatchNumber().trim());
        }
        Map<Long, Long> sleepersById = new java.util.HashMap<>();
        Map<Long, String> categoryById = new java.util.HashMap<>();
        Map<Long, Map<Long, Set<String>>> testedByModule = new java.util.HashMap<>();   // module -> batch -> sleepers
        for (int i = 0; i < ids.size(); i += 1000) {
            List<Long> chunk = ids.subList(i, Math.min(i + 1000, ids.size()));
            for (Object[] r : productionSleeperRepository.countSleepersByBatchIds(chunk)) {
                if (r != null && r[0] != null && r[1] != null) sleepersById.put(((Number) r[0]).longValue(), ((Number) r[1]).longValue());
            }
            for (Object[] r : headerRepository.getSleeperCategoryByPdIds(chunk)) {
                if (r != null && r[0] != null && r[1] != null) categoryById.put(((Number) r[0]).longValue(), r[1].toString());
            }
            for (long module = 1; module <= 3; module++) {
                Map<Long, Set<String>> byBatch = testedByModule.computeIfAbsent(module, k -> new java.util.HashMap<>());
                for (Object[] r : resultRepository.findTestedSleepersNative(chunk, module)) {
                    if (r == null || r[0] == null || r[1] == null) continue;
                    String key = r[1].toString().trim();
                    if (!key.isEmpty()) byBatch.computeIfAbsent(((Number) r[0]).longValue(), k -> new java.util.HashSet<>()).add(key);
                }
            }
            // Sleepers already offered in an issued Final IC count as visually checked: a batch offered in part
            // (e.g. under a reused batch number) only needs its remaining sleepers tested.
            Map<Long, Set<String>> visual = testedByModule.get(1L);
            List<Long> partly = chunk.stream()
                    .filter(id -> visual.getOrDefault(id, java.util.Collections.emptySet()).size() < sleepersById.getOrDefault(id, 0L))
                    .toList();
            productionBatchIcLockService.findIssuedIcSleeperNos(partly).forEach((pdId, nos) ->
                    visual.computeIfAbsent(pdId, k -> new java.util.HashSet<>()).addAll(nos));
        }
        Map<String, Long> demouldRejected = new java.util.HashMap<>();
        List<String> batchNos = new ArrayList<>(new java.util.HashSet<>(batchNoById.values()));
        for (int i = 0; i < batchNos.size(); i += 1000) {
            for (Object[] r : demouldingInspectionRepository.countDemouldingRejectedByBatchNos(
                    batchNos.subList(i, Math.min(i + 1000, batchNos.size())), plantId)) {
                if (r != null && r[0] != null && r[1] != null) demouldRejected.put(r[0].toString().trim(), ((Number) r[1]).longValue());
            }
        }

        List<Long> passing = new ArrayList<>();
        for (Long id : ids) {
            long total = sleepersById.getOrDefault(id, 0L);
            long valid = total - demouldRejected.getOrDefault(batchNoById.getOrDefault(id, ""), 0L);
            if (valid <= 0) valid = total;
            if (valid <= 0) continue;
            boolean turnout = isTurnoutOrT45(sleeperType, categoryById.get(id));
            double[] required = { 100.0, turnout ? 20.0 : 10.0, turnout ? 5.0 : 1.0 };
            boolean ok = true;
            for (int m = 1; m <= 3 && ok; m++) {
                long tested = testedByModule.get((long) m).getOrDefault(id, java.util.Collections.emptySet()).size();
                double pct = tested >= valid ? 100.0 : tested * 100.0 / valid;
                ok = pct >= required[m - 1];
            }
            if (ok) passing.add(id);
            else System.out.println("[completed-batches] batch " + id + " (" + batchNoById.get(id)
                    + ") not offered: final inspection testing below the required %");
        }
        return passing;
    }

    private boolean isTurnoutOrT45(String sleeperType, String sleeperCategory) {
        String combined = ((sleeperType != null ? sleeperType : "") + " " + (sleeperCategory != null ? sleeperCategory : "")).toLowerCase();
        return combined.contains("turnout") ||
                combined.contains("pnc") ||
                combined.contains("point") ||
                combined.contains("crossing") ||
                combined.contains("t-45") ||
                combined.contains("t45") ||
                combined.contains("irs-t-45") ||
                combined.contains("1 in 12") ||
                combined.contains("1 in 8.5");
    }

    private void checkAndUpdateModuleCompletion(Long batchId, Long moduleId, String sleeperT) {

        Long totalSleepers = 0L;
        ProductionDeclaration decl = productionDeclarationRepository.findBatchById(batchId);
        Long countInDb = productionSleeperRepository.countByBatchId(batchId);
        if (countInDb != null && countInDb > 0) {
            totalSleepers = countInDb;
        } else if (decl != null && decl.getTotalCastedSleepers() != null && decl.getTotalCastedSleepers() > 0) {
            totalSleepers = decl.getTotalCastedSleepers().longValue();
        } else {
            if (sleeperT != null && !sleeperT.isBlank()) {
                totalSleepers = productionSleeperRepository.countByBatchIdAndType(batchId, sleeperT);
            }
            if (totalSleepers == null || totalSleepers == 0L) {
                totalSleepers = countInDb != null ? countInDb : 0L;
            }
        }

        Long testedSleepers = resultRepository.countTestedSleepers(batchId, moduleId);
        if (testedSleepers == null) testedSleepers = 0L;
        // Visual check: sleepers already offered in an issued Final IC count as checked (they cannot be re-tested)
        if (Long.valueOf(1L).equals(moduleId)) {
            testedSleepers += productionBatchIcLockService.frozenSleeperIds(batchId).size();
        }

        String batchNo = decl != null ? decl.getBatchNumber() : productionDeclarationRepository.getBatchNoById(batchId);
        String plantId = decl != null ? decl.getPlantId() : null;

        Long demouldRejected =
                demouldingInspectionRepository.countDemouldingRejected(batchNo, plantId);
        if (demouldRejected == null) demouldRejected = 0L;

        double total = (totalSleepers != null ? totalSleepers : 0L);
        double validSleepers = total - demouldRejected;
        if (validSleepers <= 0) {
            validSleepers = total;
        }

        double testedPercentage = 0;

        if (validSleepers > 0 && testedSleepers > 0) {
            if (testedSleepers >= validSleepers || (testedSleepers + demouldRejected) >= total) {
                testedPercentage = 100.0;
            } else {
                testedPercentage = (testedSleepers * 100.0) / validSleepers;
            }
        }

        // Determine if sleeper is Turnout (IRS-T-45: 20% Critical, 5% Non-Critical) vs Line Sleeper (IRS-T-39: 10% Critical, 1% Non-Critical)
        String sType = sleeperT;
        String sCategory = null;
        if (sType == null || sType.isBlank()) {
            List<String> sTypes = productionSleeperRepository.getSleeperTypeByBatch(batchId);
            if (sTypes != null && !sTypes.isEmpty()) {
                sType = sTypes.get(0);
            }
        }
        final String finalSType = sType;
        if (decl != null) {
            if ("STRESS".equalsIgnoreCase(decl.getPlantType()) && decl.getChambers() != null) {
                sCategory = decl.getChambers().stream()
                        .filter(c -> c.getBenchGroups() != null)
                        .flatMap(c -> c.getBenchGroups().stream())
                        .filter(b -> finalSType != null && finalSType.equalsIgnoreCase(b.getSleeperType()))
                        .map(b -> b.getSleeperCategory())
                        .findFirst()
                        .orElse(null);
            } else if (decl.getGangs() != null) {
                sCategory = decl.getGangs().stream()
                        .filter(g -> finalSType != null && finalSType.equalsIgnoreCase(g.getSleeperType()))
                        .map(g -> g.getSleeperCategory())
                        .findFirst()
                        .orElse(null);
            }
        }
        boolean isTurnout = isTurnoutOrT45(sType, sCategory);

        boolean completed = false;

        // MODULE 1 → VISUAL (100% Mandatory)
        // Only mark completed when testedPercentage >= 100 (i.e., all valid sleepers have been inspected)
        if (moduleId == 1) {
            if (testedPercentage >= 100.0) {
                completed = true;
            }
        }

        // MODULE 2 → CRITICAL DIMENSION (10% standard T-39, 20% for Turnout T-45)
        if (moduleId == 2) {
            double requiredPercent = isTurnout ? 20.0 : 10.0;
            if (testedPercentage >= requiredPercent) {
                completed = true;
            }
        }

        // MODULE 3 → NON CRITICAL (1% standard T-39, 5% for Turnout T-45)
        if (moduleId == 3) {
            double requiredPercent = isTurnout ? 5.0 : 1.0;
            if (testedPercentage >= requiredPercent) {
                completed = true;
            }
        }

        updateModuleStatus(batchId, moduleId, completed);
    }

    private void updateModuleStatus(Long batchId, Long moduleId, boolean completed){
        String status = completed ? "Completed" : "In Progress";
        try {
            jdbcTemplate.update("UPDATE inspection_test_header SET status = ? WHERE batch_id = ? AND module_id = ?", status, batchId, moduleId);
        } catch (Exception ex) {
            InspectionTestHeader header =
                    headerRepository
                            .findTopByBatchIdAndModuleIdOrderByIdDesc(batchId, moduleId);

            if (header != null) {
                header.setStatus(status);
                headerRepository.save(header);
            }
        }
    }

    @Transactional
    @Override
    public void updateInspection(InspectionSaveRequestDto dto) {

        // Final IC lock: sleepers already covered by an issued Final IC are frozen (see saveInspection).
        productionBatchIcLockService.assertTestsEditable(dto.getBatchId(), dto.getSleepers() == null ? List.of()
                : dto.getSleepers().stream()
                        .map(sl -> new Object[]{sl.getSleeperId(), sl.getSleeperNo()})
                        .toList());
        dropFrozenSleepers(dto);

        InspectionModule module = moduleRepository
                .findById(dto.getModuleId())
                .orElseThrow();

        // Get existing header (no new header)
        InspectionTestHeader header =
                headerRepository.findTopByBatchIdAndModuleIdOrderByIdDesc(
                        dto.getBatchId(), dto.getModuleId()
                );

        if (header == null) {
            throw new RuntimeException("No existing inspection found for update");
        }

        //  Existing records for current module
        List<InspectionTestResult> existing =
                resultRepository.findByTestHeader_BatchIdAndModuleIdAndActiveTrue(
                        dto.getBatchId(), dto.getModuleId()
                );

        //  Incoming sleeperIds & sleeperNos
        Set<Long> incomingIds = dto.getSleepers().stream()
                .map(SleeperInspectionDto::getSleeperId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<String> incomingNos = dto.getSleepers().stream()
                .map(SleeperInspectionDto::getSleeperNo)
                .filter(Objects::nonNull)
                .map(String::trim)
                .collect(Collectors.toSet());

        //  Deactivate only updating sleepers (by sleeperId OR sleeperNo)
        List<InspectionTestResult> toDeactivate = existing.stream()
                .filter(r -> (r.getSleeperId() != null && incomingIds.contains(r.getSleeperId())) ||
                             (r.getSleeperNo() != null && incomingNos.contains(r.getSleeperNo().trim())))
                .toList();

        if (!toDeactivate.isEmpty()) {
            String ids = toDeactivate.stream()
                    .map(r -> String.valueOf(r.getId()))
                    .collect(Collectors.joining(","));
            String updateSql = "UPDATE inspection_test_result SET active = false, updated_by = ?, updated_date = ? WHERE id IN (" + ids + ")";
            jdbcTemplate.update(updateSql, dto.getCreatedBy(), LocalDateTime.now());
        }

        //  Parameter map
        Map<Long, InspectionParameter> parameterMap =
                parameterRepository.findAll()
                        .stream()
                        .collect(Collectors.toMap(InspectionParameter::getId, p -> p));

        //  Reason map
        Map<Long, InspectionReasonMaster> reasonMap =
                reasonRepository.findAll()
                        .stream()
                        .collect(Collectors.toMap(InspectionReasonMaster::getId, r -> r));

        List<InspectionParameterResult> parameterResults = new ArrayList<>();
        List<InspectionTestResult> newResultsToSave = new ArrayList<>();

        //  INSERT new records for non-pending sleepers
        for (SleeperInspectionDto sleeperDto : dto.getSleepers()) {

            // If sleeper is reset to PENDING (deselected), deactivating previous record is sufficient
            if ("PENDING".equalsIgnoreCase(sleeperDto.getResult())) {
                continue;
            }

            //  Create new record
            InspectionTestResult result = new InspectionTestResult();

            result.setTestHeader(header);
            result.setSleeperId(sleeperDto.getSleeperId());
            result.setSleeperNo(sleeperDto.getSleeperNo());
            result.setModuleId(module.getId());
            result.setResult(sleeperDto.getResult());
            result.setRejectionReason(sleeperDto.getRejectionReason());
            result.setActive(true);

            newResultsToSave.add(result);

            //  parameters
            if (sleeperDto.getParameters() != null) {

                for (ParameterInspectionDto paramDto : sleeperDto.getParameters()) {

                    InspectionParameter parameter =
                            parameterMap.get(paramDto.getParameterId());
                    if (parameter == null) continue;

                    Long reasonId = null;
                    if (paramDto.getSubReasonId() != null) {
                        reasonId = paramDto.getSubReasonId();
                    } else if (paramDto.getMainReasonId() != null) {
                        reasonId = paramDto.getMainReasonId();
                    }

                    InspectionReasonMaster reason = null;
                    if (reasonId != null) {
                        reason = reasonMap.get(reasonId);
                    }

                    InspectionParameterResult paramResult =
                            new InspectionParameterResult();

                    paramResult.setTestResult(result);
                    paramResult.setParameter(parameter);
                    paramResult.setParameterResult(paramDto.getResult());
                    paramResult.setReasonMaster(reason);

                    parameterResults.add(paramResult);
                }
            }
        }
        
        if (!newResultsToSave.isEmpty()) {
            StringBuilder sql = new StringBuilder("INSERT INTO inspection_test_result (test_header_id, sleeper_id, sleeper_no, result, rejection_reason, module_id, active) VALUES ");
            Object[] params = new Object[newResultsToSave.size() * 7];
            int pIdx = 0;
            for (int i = 0; i < newResultsToSave.size(); i++) {
                if (i > 0) sql.append(", ");
                sql.append("(?, ?, ?, ?, ?, ?, ?)");
                InspectionTestResult r = newResultsToSave.get(i);
                params[pIdx++] = r.getTestHeader().getId();
                params[pIdx++] = r.getSleeperId();
                params[pIdx++] = r.getSleeperNo();
                params[pIdx++] = r.getResult();
                params[pIdx++] = r.getRejectionReason();
                params[pIdx++] = r.getModuleId();
                params[pIdx++] = r.getActive();
            }

            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbcTemplate.update(connection -> {
                PreparedStatement ps = connection.prepareStatement(sql.toString(), Statement.RETURN_GENERATED_KEYS);
                for (int i = 0; i < params.length; i++) {
                    ps.setObject(i + 1, params[i]);
                }
                return ps;
            }, keyHolder);

            List<Map<String, Object>> keys = keyHolder.getKeyList();
            for (int i = 0; i < newResultsToSave.size(); i++) {
                Map<String, Object> keyMap = keys.get(i);
                Long generatedId = ((Number) keyMap.values().iterator().next()).longValue();
                newResultsToSave.get(i).setId(generatedId);
            }
        }

        bulkInsertParameterResults(parameterResults);

        //  Completion logic
        checkAndUpdateModuleCompletion(dto.getBatchId(), dto.getModuleId(), dto.getSleeperType());
    }

    private void bulkInsertParameterResults(List<InspectionParameterResult> parameterResults) {
        if (parameterResults == null || parameterResults.isEmpty()) {
            return;
        }

        int batchSize = 300; // Optimal chunk size to avoid packet limit
        for (int i = 0; i < parameterResults.size(); i += batchSize) {
            int end = Math.min(i + batchSize, parameterResults.size());
            List<InspectionParameterResult> chunk = parameterResults.subList(i, end);

            StringBuilder sql = new StringBuilder("INSERT INTO inspection_parameter_result (parameter_result, parameter_id, test_result_id, reason_master_id) VALUES ");
            Object[] params = new Object[chunk.size() * 4];
            int[] types = new int[chunk.size() * 4];

            int paramIndex = 0;
            for (int j = 0; j < chunk.size(); j++) {
                if (j > 0) sql.append(", ");
                sql.append("(?, ?, ?, ?)");

                InspectionParameterResult pr = chunk.get(j);
                
                params[paramIndex] = pr.getParameterResult();
                types[paramIndex++] = Types.VARCHAR;

                params[paramIndex] = pr.getParameter() != null ? pr.getParameter().getId() : null;
                types[paramIndex++] = Types.BIGINT;

                params[paramIndex] = pr.getTestResult() != null ? pr.getTestResult().getId() : null;
                types[paramIndex++] = Types.BIGINT;

                params[paramIndex] = pr.getReasonMaster() != null ? pr.getReasonMaster().getId() : null;
                types[paramIndex++] = Types.BIGINT;
            }

            jdbcTemplate.update(sql.toString(), params, types);
        }
    }
    /*
        @Override
        public List<BatchTestingListResponseDto> getAllBatchTesting(Long moduleId) {

            List<BatchTestingListResponseDto> list =
                    productionDeclarationRepository.getAllBatchTesting();

            List<BatchTestingListResponseDto> filteredList = new ArrayList<>();

            for (BatchTestingListResponseDto dto : list) {

                //  Check workflow completed
                Long isCompleted =
                       sleeperWorkflowRepository
                                .isWorkflowCompleted(dto.getBatchId());

                if (isCompleted!=1) {
                    continue; // skip this batch
                }

                Long testedCount =
                        resultRepository.countTestedSleepers(dto.getBatchId(),moduleId);

                double percent =
                        (testedCount * 100.0) / dto.getNoOfSleepers();

                dto.setTestedPercentage(percent);

                if (percent == 0)
                    dto.setTestingStatus("Pending");
                else if (percent == 100)
                    dto.setTestingStatus("Completed");
                else
                    dto.setTestingStatus("Under Inspection");

                filteredList.add(dto);
            }

            return filteredList;
        } */
    @Override
  //  public List<BatchTestingListResponseDto> getAllBatchTesting(Long moduleId) {
    public List<BatchTestingListResponseDto> getAllBatchTesting(
            Long moduleId,
            String plantId){
        List<BatchTestingListResponseDto> list = new ArrayList<>();

        // STRESS (existing)
        list.addAll(productionDeclarationRepository.getAllBatchTesting(plantId));

        // LONG_LINE (new)
        list.addAll(productionDeclarationRepository.getLongLineBatchTesting(plantId));

        if (list.isEmpty()) {
            return list;
        }

        List<String> allBatchIdsStr = list.stream()
                .map(d -> String.valueOf(d.getBatchId()))
                .distinct()
                .collect(Collectors.toList());
                
        Set<String> completedBatchIds = new java.util.HashSet<>();
        
        for (int i = 0; i < allBatchIdsStr.size(); i += 1000) {
            List<String> chunk = allBatchIdsStr.subList(i, Math.min(i + 1000, allBatchIdsStr.size()));
            completedBatchIds.addAll(sleeperWorkflowRepository.findCompletedWorkflowsByRequestIds(chunk));
        }

        // Lots rejected by a failed water cube test are returned to the vendor: not offered for inspection
        Set<Long> rejectedLotIds = waterCubeLotService.findRejectedIds(list.stream()
                .map(BatchTestingListResponseDto::getBatchId)
                .collect(Collectors.toSet()));

        List<BatchTestingListResponseDto> workflowsCompletedList = list.stream()
                .filter(dto -> completedBatchIds.contains(String.valueOf(dto.getBatchId())))
                .filter(dto -> !rejectedLotIds.contains(dto.getBatchId()))
                .collect(Collectors.toList());

        if (workflowsCompletedList.isEmpty()) {
            return workflowsCompletedList;
        }

        List<Long> batchIds = workflowsCompletedList.stream()
                .map(BatchTestingListResponseDto::getBatchId)
                .distinct()
                .collect(Collectors.toList());
                
        List<String> batchNumbers = workflowsCompletedList.stream()
                .map(BatchTestingListResponseDto::getBatchNumber)
                .filter(Objects::nonNull)
                .map(String::trim)
                .distinct()
                .collect(Collectors.toList());

        Map<Long, Set<String>> testedSleepersByBatch = new java.util.HashMap<>();
        for (int i = 0; i < batchIds.size(); i += 1000) {
            List<Long> chunk = batchIds.subList(i, Math.min(i + 1000, batchIds.size()));
            List<Object[]> rows = resultRepository.findTestedSleepersNative(chunk, moduleId);
            for (Object[] r : rows) {
                if (r == null || r[0] == null) continue;
                Long bId = ((Number) r[0]).longValue();
                String key = r[1] != null ? r[1].toString().trim() : "";
                if (key.isEmpty()) continue;
                String res = r[2] != null ? r[2].toString().trim() : "";
                Long modId = r[3] != null ? ((Number) r[3]).longValue() : null;

                if (moduleId == null || (modId != null && modId.equals(moduleId))) {
                    testedSleepersByBatch.computeIfAbsent(bId, k -> new java.util.HashSet<>()).add(key);
                }
            }
            // Visual check: sleepers already offered in an issued Final IC count as checked (see keepBatchesMeetingLiveTestRule)
            if (Long.valueOf(1L).equals(moduleId)) {
                productionBatchIcLockService.findIssuedIcSleeperNos(chunk).forEach((pdId, nos) ->
                        testedSleepersByBatch.computeIfAbsent(pdId, k -> new java.util.HashSet<>()).addAll(nos));
            }
        }

        Map<Long, LocalDate> latestTestingDates = new java.util.HashMap<>();
        Map<Long, String> latestHeaderStatuses = new java.util.HashMap<>();
        Map<Long, Long> actualDbSleeperCounts = new java.util.HashMap<>();

        for (int i = 0; i < batchIds.size(); i += 1000) {
            List<Long> chunk = batchIds.subList(i, Math.min(i + 1000, batchIds.size()));
            List<Object[]> dateResults = headerRepository.findLatestTestDatesAndStatusesByBatchIdsAndModuleId(chunk, moduleId);
            for (Object[] row : dateResults) {
                if (row[0] != null) {
                    Long bId = ((Number) row[0]).longValue();
                    if (row[1] != null) {
                        latestTestingDates.put(bId, (LocalDate) row[1]);
                    }
                    if (row.length > 2 && row[2] != null) {
                        latestHeaderStatuses.put(bId, row[2].toString().trim());
                    }
                }
            }

            List<Object[]> sleeperCountResults = productionSleeperRepository.countSleepersByBatchIds(chunk);
            for (Object[] row : sleeperCountResults) {
                if (row != null && row[0] != null && row[1] != null) {
                    actualDbSleeperCounts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
                }
            }
        }

        Map<String, Long> demouldRejectedCounts = new java.util.HashMap<>();
        for (int i = 0; i < batchNumbers.size(); i += 1000) {
            List<String> chunk = batchNumbers.subList(i, Math.min(i + 1000, batchNumbers.size()));
            List<Object[]> results = demouldingInspectionRepository.countDemouldingRejectedByBatchNos(chunk, plantId);
            for (Object[] row : results) {
                if (row[0] != null) {
                    demouldRejectedCounts.put(((String) row[0]).trim(), ((Number) row[1]).longValue());
                }
            }
        }

        // Batches of this plant whose final IC is issued (plant + batch id)
        Set<Long> icIssuedBatchIds = new java.util.HashSet<>();
        for (Object id : headerRepository.findIcIssuedBatchIdsByPlant(plantId)) {
            if (id instanceof Number n) icIssuedBatchIds.add(n.longValue());
        }

        List<BatchTestingListResponseDto> filteredList = new ArrayList<>();

        for (BatchTestingListResponseDto dto : workflowsCompletedList) {

            Set<String> testedSet = testedSleepersByBatch.getOrDefault(dto.getBatchId(), java.util.Collections.emptySet());
            Long testedCount = (long) testedSet.size();
            String bNo = dto.getBatchNumber() != null ? dto.getBatchNumber().trim() : "";
            Long demouldRejected = demouldRejectedCounts.getOrDefault(bNo, demouldRejectedCounts.getOrDefault(dto.getBatchNumber(), 0L));

            if (latestTestingDates.containsKey(dto.getBatchId())) {
                dto.setTestingDate(latestTestingDates.get(dto.getBatchId()));
            }

            Long dbCount = actualDbSleeperCounts.get(dto.getBatchId());
            if (dbCount != null && dbCount > 0) {
                dto.setNoOfSleepers(dbCount);
            }

            double totalSleepers = dto.getNoOfSleepers() != null ? dto.getNoOfSleepers() : 0.0;
            double denominator = totalSleepers - demouldRejected;
            if (denominator <= 0) {
                denominator = totalSleepers;
            }

            boolean isTurnout = isTurnoutOrT45(dto.getSleeperType(), dto.getSleeperCategory());
            boolean isHeaderCompleted = "Completed".equalsIgnoreCase(latestHeaderStatuses.get(dto.getBatchId()));

            double actualPercent = 0.0;

            if (testedCount > 0 && denominator > 0) {
                if (testedCount >= denominator) {
                    actualPercent = 100.0;
                } else {
                    actualPercent = (testedCount * 100.0) / denominator;
                }
            } else if (isHeaderCompleted) {
                // If header is marked completed but no individual row records exist
                if (moduleId == 1) {
                    actualPercent = 100.0;
                } else if (moduleId == 2) {
                    actualPercent = isTurnout ? 20.0 : 10.0;
                } else if (moduleId == 3) {
                    actualPercent = isTurnout ? 5.0 : 1.0;
                } else {
                    actualPercent = 0.0;
                }
            }

            boolean completed = (testedCount == 0) && isHeaderCompleted;

            // MODULE 1 → VISUAL (100% Mandatory)
            if (moduleId == 1) {
                if (actualPercent >= 100.0) {
                    completed = true;
                }
            }

            // MODULE 2 → CRITICAL DIMENSION (10% standard T-39, 20% for Turnout T-45)
            if (moduleId == 2) {
                double requiredPercent = isTurnout ? 20.0 : 10.0;
                if (actualPercent >= requiredPercent) {
                    completed = true;
                }
            }

            // MODULE 3 → NON CRITICAL (1% standard T-39, 5% for Turnout T-45)
            if (moduleId == 3) {
                double requiredPercent = isTurnout ? 5.0 : 1.0;
                if (actualPercent >= requiredPercent) {
                    completed = true;
                }
            }

            // Completed = testing rule met, or the batch's IC is already issued (inspection over).
            // The IC is matched by plant + batch no + cast date, which several castings can share,
            // so only trust it for castings that have testing in this module.
            // For %-rule modules (1/2/3) the IC never overrides an unmet rule: castings sharing batch no + cast date
            // (e.g. Mainline + Turnout) would otherwise be marked Completed by the other casting's IC.
            boolean hasPercentRule = moduleId != null && (moduleId == 1 || moduleId == 2 || moduleId == 3);
            if (icIssuedBatchIds.contains(dto.getBatchId()) && testedCount > 0 && !hasPercentRule) {
                completed = true;
            }

            if (actualPercent == 0 && !completed) {
                dto.setTestingStatus("Pending");
            } else if (completed) {
                dto.setTestingStatus("Completed");
            } else {
                dto.setTestingStatus("Under Inspection");
            }

            if (bNo.startsWith("B48") || bNo.startsWith("B49")) {
                System.out.println("FINAL_INSPECTION_DEBUG: bNo=" + bNo + ", batchId=" + dto.getBatchId() + ", modId=" + moduleId + ", testedCount=" + testedCount + ", denom=" + denominator + ", isHeaderCompleted=" + isHeaderCompleted + " -> actualPercent=" + actualPercent);
            }

            dto.setTestedPercentage(Math.round(Math.min(actualPercent, 100.0) * 100.0) / 100.0);

            filteredList.add(dto);
        }

        return filteredList;
    }

 /*   @Override
    public BatchInspectionDetailDto getBatchInspection(Long batchId) {

        ProductionDeclaration declaration =
                productionDeclarationRepository.findBatchById(batchId);

        List<ProductionSleeper> sleepers =
                productionSleeperRepository.getSleepersByBatch(batchId);

        // Fetch inspection results
        List<InspectionTestResult> results =
                resultRepository.findByBatchId(batchId);

        // Map sleeperId -> result
        Map<Long, String> resultMap = results.stream()
                .collect(Collectors.toMap(
                        InspectionTestResult::getSleeperId,
                        InspectionTestResult::getResult,
                        (a, b) -> b
                ));

        BatchInspectionDetailDto dto = new BatchInspectionDetailDto();

        dto.setBatchId(declaration.getId());
        dto.setBatchNumber(declaration.getBatchNumber());
        dto.setCastingDate(declaration.getCastingDate());
        dto.setTotalSleepers((long) sleepers.size());

        List<SleeperDto> sleeperDtos = sleepers.stream()
                .map(s -> {

                    SleeperDto sd = new SleeperDto();

                    sd.setSleeperId(s.getId());
                    sd.setSleeperNo(s.getSleeperNo());

                    String status = resultMap.get(s.getId());

                    if (status == null)
                        sd.setStatus("PENDING");
                    else
                        sd.setStatus(status);

                    return sd;

                }).toList();

        dto.setSleepers(sleeperDtos);

        return dto;
    } */

    /*
 @Override
 public BatchInspectionDetailDto getBatchInspection(Long batchId) {

     ProductionDeclaration declaration =
             productionDeclarationRepository.findBatchById(batchId);

     List<ProductionSleeper> sleepers =
             productionSleeperRepository.getSleepersByBatch(batchId);

     // Fetch inspection results
     List<InspectionTestResult> results =
             resultRepository.findByBatchId(batchId);

     // Map sleeperId -> result
     Map<Long, String> resultMap = results.stream()
             .collect(Collectors.toMap(
                     InspectionTestResult::getSleeperId,
                     InspectionTestResult::getResult,
                     (a, b) -> b
             ));

     Map<Long, Long> moduleMap = results.stream()
             .filter(r -> r.getSleeperId() != null && r.getModuleId() != null)
             .collect(Collectors.toMap(
                     InspectionTestResult::getSleeperId,
                     InspectionTestResult::getModuleId,
                     (a, b) -> b
             ));
     // Fetch rejected sleepers from demoulding (Optimized Set)


     Set<String> rejectedSet =
             demouldingDefectiveSleeperRepository
                     .findRejectedSleeperNos(declaration.getBatchNumber(), declaration.getPlantId());

     String sleeperType =
             productionSleeperRepository.getSleeperTypeByBatch(batchId);



     BatchInspectionDetailDto dto = new BatchInspectionDetailDto();

     dto.setBatchId(declaration.getId());
     dto.setBatchNumber(declaration.getBatchNumber());
     dto.setCastingDate(declaration.getCastingDate());
     dto.setTotalSleepers((long) sleepers.size());
     dto.setSleeperType(sleeperType);
     List<SleeperDto> sleeperDtos = sleepers.stream()
             .map(s -> {

                 SleeperDto sd = new SleeperDto();

                 sd.setSleeperId(s.getId());
                 sd.setSleeperNo(s.getSleeperNo());



                 if (rejectedSet.contains(s.getSleeperNo())) {
                     sd.setStatus("REJECTED");
                     sd.setModuleId(4L);
                 } else {
                     // Existing logic
                     String status = resultMap.get(s.getId());
                     sd.setStatus(status != null ? status : "PENDING");
                     sd.setModuleId(moduleMap.get(s.getId()));
                 }

                 return sd;

             }).toList();

     dto.setSleepers(sleeperDtos);

     return dto;
 }*/

    /**
     * Per sleeper id, the reason of its earliest (lowest id) REJECTED result that has a reason. Every module saves its
     * own row and a later module only carries an earlier rejection forward, so the first rejection holds the reason.
     */
    static Map<Long, String> firstRejectionReasonBySleeperId(List<InspectionTestResult> results) {
        return firstRejectionReason(results, InspectionTestResult::getSleeperId);
    }

    /** As {@link #firstRejectionReasonBySleeperId}, keyed by the trimmed sleeper number. */
    static Map<String, String> firstRejectionReasonBySleeperNo(List<InspectionTestResult> results) {
        return firstRejectionReason(results,
                r -> r.getSleeperNo() == null || r.getSleeperNo().isBlank() ? null : r.getSleeperNo().trim());
    }

    private static <K> Map<K, String> firstRejectionReason(List<InspectionTestResult> results,
                                                           java.util.function.Function<InspectionTestResult, K> key) {
        Map<K, InspectionTestResult> first = new HashMap<>();
        if (results != null) {
            for (InspectionTestResult r : results) {
                if (r == null || !"REJECTED".equalsIgnoreCase(r.getResult())) continue;
                if (r.getRejectionReason() == null || r.getRejectionReason().isBlank()) continue;
                K k = key.apply(r);
                if (k == null) continue;
                InspectionTestResult current = first.get(k);
                if (current == null || isEarlier(r, current)) first.put(k, r);
            }
        }
        Map<K, String> reasons = new HashMap<>();
        first.forEach((k, r) -> reasons.put(k, r.getRejectionReason().trim()));
        return reasons;
    }

    private static boolean isEarlier(InspectionTestResult a, InspectionTestResult b) {
        long idA = a.getId() != null ? a.getId() : Long.MAX_VALUE;
        long idB = b.getId() != null ? b.getId() : Long.MAX_VALUE;
        return idA < idB;
    }

    @Override
//    public BatchInspectionDetailDto getBatchInspection(Long batchId, Long moduleId) {
    public BatchInspectionDetailDto getBatchInspection(Long batchId, Long moduleId, String sleeperType){

        ProductionDeclaration declaration =
                productionDeclarationRepository.findBatchById(batchId);

        //  List<ProductionSleeper> sleepers = productionSleeperRepository.getSleepersByBatch(batchId);
        List<ProductionSleeper> sleepers;

      /*  if ("STRESS".equalsIgnoreCase(declaration.getPlantType())) {

            sleepers = productionSleeperRepository.getSleepersByBatch(batchId);

        } else { // LONG_LINE

            sleepers = productionSleeperRepository.getSleepersFromGang(batchId);
        }*/
        if ("STRESS".equalsIgnoreCase(declaration.getPlantType())) {
            sleepers = productionSleeperRepository
                    .getSleepersByBatchAndType(batchId, sleeperType);
            if (sleepers == null || sleepers.isEmpty() || (declaration.getTotalCastedSleepers() != null && sleepers.size() < declaration.getTotalCastedSleepers())) {
                List<ProductionSleeper> allBatchSleepers = productionSleeperRepository.getSleepersByBatch(batchId);
                if (allBatchSleepers != null && (sleepers == null || allBatchSleepers.size() > sleepers.size())) {
                    sleepers = allBatchSleepers;
                }
            }
        } else {
            sleepers = productionSleeperRepository
                    .getSleepersFromGangAndType(batchId, sleeperType);
            if (sleepers == null || sleepers.isEmpty() || (declaration.getTotalCastedSleepers() != null && sleepers.size() < declaration.getTotalCastedSleepers())) {
                List<ProductionSleeper> allGangSleepers = productionSleeperRepository.getSleepersFromGang(batchId);
                if (allGangSleepers != null && (sleepers == null || allGangSleepers.size() > sleepers.size())) {
                    sleepers = allGangSleepers;
                }
            }
        }

        // Fetch ALL inspection results
        //   List<InspectionTestResult> results =resultRepository.findByBatchId(batchId);

        //ONLY ACTIVE RECORDS
        List<InspectionTestResult> results =
                resultRepository.findByTestHeader_BatchIdAndActiveTrue(batchId);

        // Existing map (by sleeperId and sleeperNo)
        Map<Long, String> resultMap = results.stream()
                .filter(r -> r.getSleeperId() != null)
                .collect(Collectors.toMap(
                        InspectionTestResult::getSleeperId,
                        InspectionTestResult::getResult,
                        (a, b) -> b
                ));

        Map<String, String> resultMapByNo = results.stream()
                .filter(r -> r.getSleeperNo() != null && !r.getSleeperNo().isBlank())
                .collect(Collectors.toMap(
                        r -> r.getSleeperNo().trim(),
                        InspectionTestResult::getResult,
                        (a, b) -> b
                ));

        // Existing module map
        Map<Long, Long> moduleMap = results.stream()
                .filter(r -> r.getSleeperId() != null && r.getModuleId() != null)
                .collect(Collectors.toMap(
                        InspectionTestResult::getSleeperId,
                        InspectionTestResult::getModuleId,
                        (a, b) -> b
                ));

        Map<String, Long> moduleMapByNo = results.stream()
                .filter(r -> r.getSleeperNo() != null && !r.getSleeperNo().isBlank() && r.getModuleId() != null)
                .collect(Collectors.toMap(
                        r -> r.getSleeperNo().trim(),
                        InspectionTestResult::getModuleId,
                        (a, b) -> b
                ));

        // Rejected map (by sleeperId and sleeperNo)
        Map<Long, Long> rejectedMap = results.stream()
                .filter(r -> "REJECTED".equalsIgnoreCase(r.getResult()))
                .filter(r -> r.getSleeperId() != null && r.getModuleId() != null)
                .collect(Collectors.toMap(
                        InspectionTestResult::getSleeperId,
                        InspectionTestResult::getModuleId,
                        (a, b) -> b
                ));

        Map<String, Long> rejectedMapByNo = results.stream()
                .filter(r -> "REJECTED".equalsIgnoreCase(r.getResult()))
                .filter(r -> r.getSleeperNo() != null && !r.getSleeperNo().isBlank() && r.getModuleId() != null)
                .collect(Collectors.toMap(
                        r -> r.getSleeperNo().trim(),
                        InspectionTestResult::getModuleId,
                        (a, b) -> b
                ));

        // Reason of the first rejection, so a form that re-saves a sleeper rejected in another module sends it back
        Map<Long, String> rejectedReasonMap = firstRejectionReasonBySleeperId(results);
        Map<String, String> rejectedReasonMapByNo = firstRejectionReasonBySleeperNo(results);

        // ONLY ACTIVE RECORDS FOR MODULE
        List<InspectionTestResult> moduleResults =
                resultRepository.findByTestHeader_BatchIdAndModuleIdAndActiveTrue(batchId, moduleId);

        Map<Long, InspectionTestResult> moduleResultMap = moduleResults.stream()
                .filter(r -> r.getSleeperId() != null)
                .collect(Collectors.toMap(
                        InspectionTestResult::getSleeperId,
                        r -> r,
                        (a, b) -> b
                ));

        Map<String, InspectionTestResult> moduleResultMapByNo = moduleResults.stream()
                .filter(r -> r.getSleeperNo() != null && !r.getSleeperNo().isBlank())
                .collect(Collectors.toMap(
                        r -> r.getSleeperNo().trim(),
                        r -> r,
                        (a, b) -> b
                ));

        // Demoulding rejected
        Set<String> rejectedSet =
                demouldingDefectiveSleeperRepository
                        .findRejectedSleeperNos(declaration.getBatchNumber(), declaration.getPlantId());

        BatchInspectionDetailDto dto = new BatchInspectionDetailDto();

        dto.setBatchId(declaration.getId());
        dto.setBatchNumber(declaration.getBatchNumber());
        dto.setCastingDate(declaration.getCastingDate());
        dto.setSleeperType(sleeperType);
        dto.setTotalSleepers((long) sleepers.size());

        String category = null;
        if ("STRESS".equalsIgnoreCase(declaration.getPlantType()) && declaration.getChambers() != null) {
            category = declaration.getChambers().stream()
                    .filter(c -> c.getBenchGroups() != null)
                    .flatMap(c -> c.getBenchGroups().stream())
                    .filter(b -> sleeperType != null && sleeperType.equalsIgnoreCase(b.getSleeperType()))
                    .map(b -> b.getSleeperCategory())
                    .findFirst()
                    .orElse(null);
        } else if (declaration.getGangs() != null) {
            category = declaration.getGangs().stream()
                    .filter(g -> sleeperType != null && sleeperType.equalsIgnoreCase(g.getSleeperType()))
                    .map(g -> g.getSleeperCategory())
                    .findFirst()
                    .orElse(null);
        }
        dto.setSleeperCategory(category);

        List<SleeperDto> sleeperDtos = sleepers.stream()
                .map(s -> {

                    SleeperDto sd = new SleeperDto();

                    sd.setSleeperId(s.getId());
                    sd.setSleeperNo(s.getSleeperNo());

                    String sNo = s.getSleeperNo() != null ? s.getSleeperNo().trim() : "";

                    // LOT rejection (water cube test failed): every sleeper of the batch is rejected
                    if (waterCubeLotService.isRejected(declaration)) {

                        sd.setStatus(com.sarthi.Sleeper.entity.ProductionDeclaration.LotStatus.REJECTED.name());
                        sd.setModuleId(null);
                        sd.setRejectionReason(declaration.getLotRejectionReason());

                    }
                    // DEMOULDING rejection
                    else if (rejectedSet.contains(s.getSleeperNo()) || (!sNo.isEmpty() && rejectedSet.contains(sNo))) {

                        sd.setStatus("REJECTED");
                        sd.setModuleId(4L);

                    }
                    // REJECTED in ANY inspection module
                    else if (s.getId() != null && rejectedMap.containsKey(s.getId())) {

                        sd.setStatus("REJECTED");
                        sd.setModuleId(rejectedMap.get(s.getId()));
                        sd.setRejectionReason(rejectedReasonMap.get(s.getId()));

                    }
                    else if (s.getId() == null && !sNo.isEmpty() && rejectedMapByNo.containsKey(sNo)) {

                        sd.setStatus("REJECTED");
                        sd.setModuleId(rejectedMapByNo.get(sNo));
                        sd.setRejectionReason(rejectedReasonMapByNo.get(sNo));

                    }
                    // Selected module result
                    else {

                        InspectionTestResult result = null;
                        if (s.getId() != null) {
                            result = moduleResultMap.get(s.getId());
                        } else if (!sNo.isEmpty()) {
                            result = moduleResultMapByNo.get(sNo);
                        }

                        if (result != null) {
                            sd.setStatus(result.getResult());
                            sd.setModuleId(result.getModuleId());
                        } else {
                            sd.setStatus("PENDING");
                            sd.setModuleId(moduleId);
                        }
                    }

                    return sd;

                }).toList();

        dto.setSleepers(sleeperDtos);

        return dto;
    }


    @Override
    public List<BatchInspectionResponseDto> getCompletedBatches(String sleeperType, String userId) {
        return getCompletedBatches(sleeperType, userId, null);
    }

    @Override
    public List<BatchInspectionResponseDto> getCompletedBatches(String sleeperType, String userId, String excludeCallNo) {
        return getCompletedBatches(sleeperType, userId, excludeCallNo, null);
    }

    @Override
    public List<BatchInspectionResponseDto> getCompletedBatches(String sleeperType, String userId, String excludeCallNo, String plantId) {

        // TEMP timing diagnostics for slow completed-batches API
        final long cbStart = System.currentTimeMillis();
        final long[] cbLast = {cbStart};
        final java.util.function.Consumer<String> cbMark = step -> {
            long now = System.currentTimeMillis();
            System.out.println("[completed-batches TIMING] " + step + ": +" + (now - cbLast[0]) + " ms (total " + (now - cbStart) + " ms)");
            cbLast[0] = now;
        };

        String parsedUserId = userId != null ? userId.replace(":", "").trim() : "";
        String vendorCodeStr = userId != null ? userId.trim() : "";
        Long vendorId = 0L;

        Optional<UserMaster> userOpt = userMasterRepository.findFirstByUserName(userId);
        if (userOpt.isEmpty() && !parsedUserId.isEmpty()) {
            userOpt = userMasterRepository.findFirstByUserName(parsedUserId);
        }

        if (userOpt.isPresent()) {
            vendorId = userOpt.get().getUserId().longValue();
        } else {
            try {
                vendorId = Long.parseLong(parsedUserId);
            } catch (Exception ignored) {}
        }
        cbMark.accept("user lookup (vendorId=" + vendorId + ")");

        List<Long> batchIds = new ArrayList<>(headerRepository.findCompletedBatchIdsBySleeperTypeAndVendor(
                sleeperType, vendorId, vendorCodeStr, parsedUserId));
        cbMark.accept("completed batch ids (" + batchIds.size() + ")");

        // The saved "Completed" flag of a module is not trusted on its own: a batch is offered only when its live
        // tested % meets the rule for all three modules (Visual 100%, Critical 10/20%, Non-Critical 1/5%).
        batchIds = keepBatchesMeetingLiveTestRule(batchIds, sleeperType, plantId);
        cbMark.accept("live test rule check (" + batchIds.size() + " pass)");

        // Lots rejected after a failed test are offered with every sleeper as rejected, even without final inspection
        for (Long rejectedId : productionDeclarationRepository.findIdsByLotStatusAndSleeperTypeAndVendor(
                com.sarthi.Sleeper.entity.ProductionDeclaration.LotStatus.REJECTED,
                sleeperType, vendorId, vendorCodeStr, parsedUserId)) {
            if (rejectedId != null && !batchIds.contains(rejectedId)) {
                batchIds.add(rejectedId);
            }
        }

        // In edit mode (excludeCallNo provided), ensure batches of this call are included!
        List<String> callBatchNos = new ArrayList<>();
        if (excludeCallNo != null && !excludeCallNo.isBlank()) {
            callBatchNos = inspectionCallRepository.findBatchNosByCallNo(excludeCallNo.trim());
            if (callBatchNos != null && !callBatchNos.isEmpty()) {
                List<ProductionDeclaration> callDeclarations = productionDeclarationRepository.findAllByBatchNumbers(callBatchNos);
                if (callDeclarations != null) {
                    for (ProductionDeclaration d : callDeclarations) {
                        if (d != null && d.getId() != null && !batchIds.contains(d.getId())) {
                            batchIds.add(d.getId());
                        }
                    }
                }
            }
        }

        if (batchIds.isEmpty()) {
            return Collections.emptyList();
        }

        // ── Bulk Upfront Fetch 1: Declarations ───────────────────────────────
        List<ProductionDeclaration> declarations = productionDeclarationRepository.findByIdIn(batchIds);
        if (declarations == null || declarations.isEmpty()) {
            return Collections.emptyList();
        }

        // Filter by plantId if specified
        if (plantId != null && !plantId.isBlank()) {
            String cleanTargetPlant = plantId.replaceAll("[^0-9a-zA-Z]", "").toLowerCase();
            declarations = declarations.stream().filter(d -> {
                if (d.getPlantId() == null || d.getPlantId().isBlank()) return true;
                String dPid = d.getPlantId().replaceAll("[^0-9a-zA-Z]", "").toLowerCase();
                return dPid.equals(cleanTargetPlant) || dPid.contains(cleanTargetPlant) || cleanTargetPlant.contains(dPid);
            }).collect(Collectors.toList());
            batchIds = declarations.stream().map(ProductionDeclaration::getId).collect(Collectors.toList());
        }

        if (declarations.isEmpty() || batchIds.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, ProductionDeclaration> declMap = declarations.stream()
                .collect(Collectors.toMap(ProductionDeclaration::getId, d -> d, (a, b) -> a));

        Set<String> batchNumbers = declarations.stream()
                .map(ProductionDeclaration::getBatchNumber)
                .filter(Objects::nonNull)
                .map(String::trim)
                .collect(Collectors.toSet());

        if (batchNumbers.isEmpty()) {
            return Collections.emptyList();
        }

        // ── Bulk Upfront Fetch 2: Raised Sleeper & Batch IDs ─────────────────
        Set<Long> raisedSleeperIds = new HashSet<>();
        Set<String> raisedBadSleeperKeys = new HashSet<>();

        String targetSleeperType = (sleeperType != null && !sleeperType.isBlank()) ? sleeperType.trim() : null;
        Long targetVendorId = (vendorId != null && vendorId > 0) ? vendorId : null;

        // Sleeper IDs are globally unique, so a sleeper raised in ANY active call must count as already offered —
        // regardless of how that call's sleeper type was written or which vendor login/plant raised it.
        // (Filtering by type/createdBy let previously raised sleepers re-appear as "eligible".)
        // raisedSleeperIds is filled further down (after test results and production sleepers are
        // loaded), restricted to the sleeper ids this response can actually look up.
        final String trimmedExcludeCallNo = (excludeCallNo != null && !excludeCallNo.isBlank()) ? excludeCallNo.trim() : null;
        if (trimmedExcludeCallNo != null) {
            raisedBadSleeperKeys.addAll(inspectionCallRepository.findAllRaisedBadSleeperKeysExcludingCall(null, targetVendorId, trimmedExcludeCallNo));
        } else {
            raisedBadSleeperKeys.addAll(inspectionCallRepository.findAllRaisedBadSleeperKeys(null, targetVendorId));
        }
        cbMark.accept("declarations + raised bad-sleeper keys (" + raisedBadSleeperKeys.size() + ")");

        // ── Expand batch numbers in-memory to leverage DB index on batch_number ──
        Set<String> expandedBatchNumbers = new HashSet<>();
        for (String b : batchNumbers) {
            if (b == null || b.isBlank()) continue;
            String clean = b.trim();
            expandedBatchNumbers.add(clean);
            // Spacing variants of the same batch ("SG-98" / "SG - 98"), so its tests and sibling declarations are found
            String noSpace = clean.replaceAll("\\s+", "");
            expandedBatchNumbers.add(noSpace);
            if (noSpace.contains("-")) expandedBatchNumbers.add(noSpace.replace("-", " - "));
            String stripped = clean.replaceAll("(?i)^[wb\\-_\\s]+", "").trim();
            if (!stripped.isEmpty()) {
                expandedBatchNumbers.add(stripped);
                expandedBatchNumbers.add("B-" + stripped);
                expandedBatchNumbers.add("b-" + stripped);
                expandedBatchNumbers.add("W-" + stripped);
                expandedBatchNumbers.add("w-" + stripped);
            }
        }
        // Some tables store the batch number with a trailing space (e.g. 'NR 131 '), and on a collation that does not
        // ignore trailing spaces an IN lookup on the trimmed value misses it, so look up the padded value too
        for (String b : new HashSet<>(expandedBatchNumbers)) {
            expandedBatchNumbers.add(b + " ");
        }

        // ── Bulk Upfront Fetch 3: Inspection Test Results for all batches ────
        List<InspectionTestResult> allResults = resultRepository.findAllResultsByBatchIds(batchIds);
        Map<Long, List<InspectionTestResult>> resultsByBatchId = (allResults != null)
                ? allResults.stream()
                .filter(r -> r.getTestHeader() != null && r.getTestHeader().getBatchId() != null)
                .collect(Collectors.groupingBy(r -> r.getTestHeader().getBatchId()))
                : Collections.emptyMap();

        // ── Bulk Upfront Fetch 4: ET Sleeper Details for all batch numbers ───
        cbMark.accept("test results (" + (allResults != null ? allResults.size() : 0) + ")");
        List<EtSleeperDetails> allEtDetails = etSleeperDetailsRepository.findByEt_BatchNumberIn(expandedBatchNumbers);
        cbMark.accept("ET details (" + (allEtDetails != null ? allEtDetails.size() : 0) + ")");
        Map<String, Set<Long>> etSleeperIdsByBatchNo = (allEtDetails != null)
                ? allEtDetails.stream()
                .filter(e -> e.getEt() != null && e.getEt().getBatchNumber() != null && e.getSleeperId() != null)
                .collect(Collectors.groupingBy(
                        e -> e.getEt().getBatchNumber().trim(),
                        Collectors.mapping(EtSleeperDetails::getSleeperId, Collectors.toSet())
                ))
                : Collections.emptyMap();

        // ── Bulk Upfront Fetch 5: Demoulding Inspections with Defects ────────
        String plantIdParam = declarations.stream()
                .map(ProductionDeclaration::getPlantId)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);

        List<DemouldingInspection> allDemouldings = demouldingInspectionRepository.findByBatchNoInWithDefects(
                expandedBatchNumbers, targetSleeperType, vendorCodeStr, parsedUserId, plantIdParam);
        Map<String, List<DemouldingInspection>> demouldingsByBatchNo = (allDemouldings != null)
                ? allDemouldings.stream()
                .filter(d -> d.getBatchNo() != null)
                .collect(Collectors.groupingBy(d -> d.getBatchNo().trim()))
                : Collections.emptyMap();

        // ── Bulk Upfront Fetch 6: Production Sleepers for all batches ────────
        cbMark.accept("demoulding (" + (allDemouldings != null ? allDemouldings.size() : 0) + ")");
        List<Object[]> allProdSleeperRows = productionSleeperRepository.getSleepersWithBatchIdByBatchIds(batchIds);
        cbMark.accept("production sleepers (" + (allProdSleeperRows != null ? allProdSleeperRows.size() : 0) + ")");
        Map<Long, List<ProductionSleeper>> prodSleepersByBatchId = new HashMap<>();
        if (allProdSleeperRows != null) {
            for (Object[] row : allProdSleeperRows) {
                if (row != null && row.length >= 2 && row[0] instanceof ProductionSleeper && row[1] != null) {
                    ProductionSleeper ps = (ProductionSleeper) row[0];
                    Long bId = (row[1] instanceof Number)
                            ? ((Number) row[1]).longValue()
                            : Long.parseLong(row[1].toString().trim());
                    prodSleepersByBatchId.computeIfAbsent(bId, k -> new ArrayList<>()).add(ps);
                }
            }
        }

        // ── Raised sleeper ids, only for sleepers in this response ──────────
        // Every raisedSleeperIds.contains(...) check below uses an id taken from either a test
        // result (allResults) or a production sleeper (allProdSleeperRows), so these are the only
        // ids we need. Same answers as loading every raised id, without reading ~1.25M rows.
        Set<Long> candidateSleeperIds = new HashSet<>();
        if (allResults != null) {
            for (InspectionTestResult r : allResults) {
                if (r.getSleeperId() != null && r.getSleeperId() > 0) candidateSleeperIds.add(r.getSleeperId());
            }
        }
        for (List<ProductionSleeper> list : prodSleepersByBatchId.values()) {
            for (ProductionSleeper ps : list) {
                if (ps.getId() != null && ps.getId() > 0) candidateSleeperIds.add(ps.getId());
            }
        }
        if (!candidateSleeperIds.isEmpty()) {
            List<Long> candidates = new ArrayList<>(candidateSleeperIds);
            for (int i = 0; i < candidates.size(); i += 1000) {
                List<Long> chunk = candidates.subList(i, Math.min(i + 1000, candidates.size()));
                raisedSleeperIds.addAll(inspectionCallRepository.findRaisedGoodSleeperIdsIn(chunk, trimmedExcludeCallNo));
                raisedSleeperIds.addAll(inspectionCallRepository.findRaisedBadSleeperIdsIn(chunk, trimmedExcludeCallNo));
            }
        }
        cbMark.accept("raised sleepers (" + raisedSleeperIds.size() + " of " + candidateSleeperIds.size() + " candidates)");

        // ── Bulk Upfront Fetch 7: MOR Tests and Declarations ─────────────────
        List<MomentOfResistanceTest> allMorTests = momentOfResistanceTestRepository.findByBatchNumbersIn(expandedBatchNumbers);
        // Every declaration sharing these batch numbers (one per drawing), used to work out which casting day an MR
        // test belongs to: the casting date typed on the MR form is often the test date or "N/A".
        List<ProductionDeclaration> sameBatchDeclarations = productionDeclarationRepository.findAllByBatchNumbers(expandedBatchNumbers);
        Map<String, List<MomentOfResistanceTest>> morTestsByBatchNo = (allMorTests != null)
                ? allMorTests.stream()
                .filter(m -> m.getBatchNumber() != null)
                .collect(Collectors.groupingBy(m -> m.getBatchNumber().trim()))
                : Collections.emptyMap();

        List<MomentOfResistance> allMorDeclarations = momentOfResistanceRepository.findByBatchNumbersIn(expandedBatchNumbers);
        Map<String, List<MomentOfResistance>> morDeclarationsByBatchNo = (allMorDeclarations != null)
                ? allMorDeclarations.stream()
                .filter(m -> m.getBatchNumber() != null)
                .collect(Collectors.groupingBy(m -> m.getBatchNumber().trim()))
                : Collections.emptyMap();

        // ── Bulk Upfront Fetch 8: Water Cube Tests ───────────────────────────
        List<WaterCubeStrengthTest> allWaterCubeTests = waterCubeStrengthTestRepository.findByBatchNumbersIn(expandedBatchNumbers);
        cbMark.accept("MOR + water cube");

        List<BatchInspectionResponseDto> responseList = new ArrayList<>();

        // ── In-Memory Processing Loop (ZERO DB QUERIES INSIDE) ───────────────
        for (Long batchId : batchIds) {

            ProductionDeclaration declaration = declMap.get(batchId);
            if (declaration == null || declaration.getBatchNumber() == null) {
                continue;
            }

            String currentBatchNo = declaration.getBatchNumber().trim();

            // A rejected lot (failed water cube / MR test) is offered only as rejected: every sleeper is a bad sleeper,
            // none is good, and the lab-test gate does not apply (the lot already failed)
            if (waterCubeLotService.isRejected(declaration)) {
                responseList.add(buildRejectedLotResponse(declaration, batchId, currentBatchNo,
                        prodSleepersByBatchId.getOrDefault(batchId, Collections.emptyList()),
                        sleeperType, raisedSleeperIds, raisedBadSleeperKeys));
                System.out.println("BATCH_LOT_REJECTED: batchNo=" + currentBatchNo + " offered with all sleepers as rejected");
                continue;
            }

            String declPlant = declaration.getPlantId() != null ? declaration.getPlantId().trim() : "";
            String declVendor = declaration.getVendorCode() != null ? declaration.getVendorCode().trim() : "";
            LocalDate declCastDate = declaration.getCastingDate();

            boolean isCallBatch = false;
            if (callBatchNos != null && !callBatchNos.isEmpty()) {
                final String bNo = currentBatchNo;
                isCallBatch = callBatchNos.stream().anyMatch(cb -> cb != null && cb.trim().equalsIgnoreCase(bNo));
            }

            // Lab test verification using in-memory pre-fetched sets & entity filters
            boolean passedWaterCube = isWaterCubeLabPassedForDeclaration(declaration, allWaterCubeTests, parsedUserId);
            boolean passedMOR = isMorLabPassedForDeclaration(declaration, allMorTests, parsedUserId, targetSleeperType, sameBatchDeclarations);

            System.out.println("BATCH_CHECK: batchNo=" + currentBatchNo + ", passedWaterCube=" + passedWaterCube + ", passedMOR=" + passedMOR + ", isCallBatch=" + isCallBatch);

            if (!isCallBatch && (!passedWaterCube || !passedMOR)) {
                System.out.println("BATCH_SKIPPED: batchNo=" + currentBatchNo + " skipped due to lab tests!");
                continue;
            }

            List<InspectionTestResult> results = resultsByBatchId.getOrDefault(batchId, Collections.emptyList());
            Map<Long, List<InspectionTestResult>> grouped = results.stream()
                    .collect(Collectors.groupingBy(InspectionTestResult::getSleeperId));

            List<SleeperDto> goodSleepers = new ArrayList<>();
            List<BadSleeperDto> badSleepers = new ArrayList<>();

            Set<Long> etSleeperIds = (allEtDetails != null)
                    ? allEtDetails.stream()
                    .filter(e -> e.getEt() != null && e.getEt().getBatchNumber() != null && e.getSleeperId() != null)
                    .filter(e -> isBatchMatch(e.getEt().getBatchNumber(), currentBatchNo))
                    .filter(e -> isPlantMatch(declPlant, e.getEt().getPlantId()))
                    .filter(e -> isVendorMatch(declVendor, e.getEt().getVendorCode(), parsedUserId))
                    .filter(e -> isSleeperTypeMatch(targetSleeperType, e.getEt().getSleeperType()))
                    .filter(e -> isCastingLocalDateMatch(declCastDate, e.getEt().getDateOfCasting()))
                    .map(EtSleeperDetails::getSleeperId)
                    .collect(Collectors.toSet())
                    : Collections.emptySet();

            for (Map.Entry<Long, List<InspectionTestResult>> entry : grouped.entrySet()) {
                List<InspectionTestResult> sleeperResults = entry.getValue();

                boolean isRejected = sleeperResults.stream()
                        .anyMatch(r -> "REJECTED".equalsIgnoreCase(r.getResult()));

                InspectionTestResult first = sleeperResults.get(0);

                if (isRejected) {
                    BadSleeperDto bad = new BadSleeperDto();
                    bad.setSleeperId(first.getSleeperId());
                    bad.setSleeperNo(first.getSleeperNo());

                    String badKey = (first.getSleeperNo() != null)
                            ? (currentBatchNo + "_" + first.getSleeperNo().trim()) : "";

                    boolean isRaised = (first.getSleeperId() != null && first.getSleeperId() > 0 && raisedSleeperIds.contains(first.getSleeperId()))
                            || (!badKey.isEmpty() && raisedBadSleeperKeys.contains(badKey));

                    bad.setCallRaised(isRaised);

                    Optional<InspectionTestResult> rejOpt = sleeperResults.stream()
                            .filter(r -> "REJECTED".equalsIgnoreCase(r.getResult()))
                            .findFirst();

                    if (rejOpt.isPresent()) {
                        InspectionTestResult r = rejOpt.get();
                        bad.setReason(r.getRejectionReason());
                        Long modId = r.getModuleId();
                        if (modId == null && r.getTestHeader() != null && r.getTestHeader().getModule() != null) {
                            modId = r.getTestHeader().getModule().getId();
                        }
                        bad.setModuleId(modId);
                        if (modId != null) {
                            if (modId == 1L) bad.setModuleName("Visual");
                            else if (modId == 2L) bad.setModuleName("Critical Dim");
                            else if (modId == 3L) bad.setModuleName("Non-Critical Dim");
                            else bad.setModuleName("Module " + modId);
                        } else {
                            bad.setModuleName("Inspection");
                        }
                    }

                    badSleepers.add(bad);

                } else {
                    SleeperDto dto = new SleeperDto();
                    dto.setSleeperId(first.getSleeperId());
                    dto.setSleeperNo(first.getSleeperNo());
                    dto.setCallRaised(first.getSleeperId() != null && first.getSleeperId() > 0 && raisedSleeperIds.contains(first.getSleeperId()));

                    if (etSleeperIds.contains(first.getSleeperId())) {
                        dto.setModuleId(5L);   // ET sleeper
                    }

                    goodSleepers.add(dto);
                }
            }

            // Production sleepers from pre-fetched map
            List<ProductionSleeper> allProdSleepers = prodSleepersByBatchId.getOrDefault(batchId, Collections.emptyList());

            // Process Demoulding Defective Sleepers from pre-fetched map
            List<DemouldingInspection> demouldings = demouldingsByBatchNo.getOrDefault(currentBatchNo, Collections.emptyList());
            // Same batch no. can be declared several times with different sleeper types: match on this declaration's own types
            Set<String> declSleeperTypes = allProdSleepers.stream()
                    .map(ProductionSleeper::getSleeperType)
                    .filter(t -> t != null && !t.isBlank())
                    .map(String::trim)
                    .collect(Collectors.toSet());
            for (DemouldingInspection di : demouldings) {
                // Sleeper type match check
                if (!declSleeperTypes.isEmpty()) {
                    if (declSleeperTypes.stream().noneMatch(t -> isSleeperTypeMatch(t, di.getSleeperType()))) {
                        continue;
                    }
                } else if (!isSleeperTypeMatch(targetSleeperType, di.getSleeperType())) {
                    continue;
                }

                // Vendor / Plant match check
                if (!isPlantMatch(declPlant, di.getPlantId())) {
                    continue;
                }
                if (!isVendorMatch(declVendor, di.getVendorCode(), parsedUserId)) {
                    continue;
                }
                if (!isCastingLocalDateMatch(declCastDate, di.getCastingDate())) {
                    continue;
                }

                if (di.getDefectiveSleepers() != null) {
                    for (DemouldingDefectiveSleeper dds : di.getDefectiveSleepers()) {
                        String visReason = dds.getVisualReason() != null ? dds.getVisualReason().trim() : "";
                        String dimReason = dds.getDimReason() != null ? dds.getDimReason().trim() : "";
                        
                        // Only count as defective if visual or dimensional defect reason exists
                        if (visReason.isEmpty() && dimReason.isEmpty()) {
                            continue;
                        }

                        String resolvedNo = dds.getSleeperNo() != null ? dds.getSleeperNo().trim() : "";
                        if (resolvedNo.isBlank()) {
                            String bNo = dds.getBenchGangNo() != null ? dds.getBenchGangNo().trim() : "";
                            String sNo = dds.getSequenceNo() != null ? dds.getSequenceNo().trim() : "";
                            resolvedNo = bNo + sNo;
                        }
                        final String rawSleeperNo = resolvedNo;

                        if (!rawSleeperNo.isBlank()) {
                            // Match against production sleepers
                            Optional<ProductionSleeper> prodMatch = allProdSleepers.stream()
                                    .filter(p -> isSleeperMatch(p.getSleeperNo(), rawSleeperNo, currentBatchNo))
                                    .findFirst();

                            // Match against already-tested good sleepers
                            Optional<SleeperDto> goodMatch = goodSleepers.stream()
                                    .filter(g -> isSleeperMatch(g.getSleeperNo(), rawSleeperNo, currentBatchNo))
                                    .findFirst();

                            // If it does not match any real sleeper in this batch (e.g. only bench/gang number without sleeper letter), ignore it
                            if (prodMatch.isEmpty() && goodMatch.isEmpty()) {
                                continue;
                            }

                            String actualSleeperNo = prodMatch.isPresent() && prodMatch.get().getSleeperNo() != null
                                    ? prodMatch.get().getSleeperNo()
                                    : (goodMatch.isPresent() && goodMatch.get().getSleeperNo() != null
                                            ? goodMatch.get().getSleeperNo()
                                            : rawSleeperNo);

                            boolean alreadyInBad = badSleepers.stream().anyMatch(b ->
                                    isSleeperMatch(b.getSleeperNo(), actualSleeperNo, currentBatchNo));
                            if (!alreadyInBad) {
                                BadSleeperDto bad = new BadSleeperDto();
                                bad.setReason(!visReason.isEmpty() ? visReason : dimReason);
                                bad.setModuleId(4L);
                                bad.setModuleName("Demoulding");

                                if (prodMatch.isPresent()) {
                                    ProductionSleeper matchedPs = prodMatch.get();
                                    bad.setSleeperId(matchedPs.getId());
                                    bad.setSleeperNo(matchedPs.getSleeperNo() != null ? matchedPs.getSleeperNo() : rawSleeperNo);
                                } else {
                                    bad.setSleeperId(goodMatch.get().getSleeperId());
                                    bad.setSleeperNo(goodMatch.get().getSleeperNo() != null ? goodMatch.get().getSleeperNo() : rawSleeperNo);
                                }

                                // Remove from goodSleepers if present
                                if (goodMatch.isPresent()) {
                                    goodSleepers.remove(goodMatch.get());
                                } else {
                                    goodSleepers.removeIf(g -> (bad.getSleeperId() != null && bad.getSleeperId() != 0L && g.getSleeperId() != null && g.getSleeperId() != 0L)
                                            ? Objects.equals(g.getSleeperId(), bad.getSleeperId())
                                            : isSleeperMatch(g.getSleeperNo(), bad.getSleeperNo(), currentBatchNo));
                                }

                                String badKey = (bad.getSleeperNo() != null)
                                        ? (currentBatchNo + "_" + bad.getSleeperNo().trim()) : "";

                                boolean isRaised = (bad.getSleeperId() != null && bad.getSleeperId() > 0 && raisedSleeperIds.contains(bad.getSleeperId()))
                                        || (!badKey.isEmpty() && raisedBadSleeperKeys.contains(badKey));
                                bad.setCallRaised(isRaised);

                                badSleepers.add(bad);
                            }
                        }
                    }
                }
            }

            // Process MOR Tested / Rejected Sleepers
            List<MomentOfResistanceTest> batchMorTests = morTestsByBatchNo.getOrDefault(currentBatchNo, Collections.emptyList());
            for (MomentOfResistanceTest mor : batchMorTests) {
                if (mor.getSleeperNo() == null || mor.getSleeperNo().isBlank()) {
                    continue;
                }
                // Verify plant, vendor, and sleeperType match
                if (!isPlantMatch(declPlant, mor.getPlantId())) {
                    continue;
                }
                if (!isVendorMatch(declVendor, mor.getVendorCode(), parsedUserId)) {
                    continue;
                }
                if (!isSleeperTypeMatch(targetSleeperType, mor.getSleeperType())) {
                    continue;
                }
                if (!isOnOrAfterCasting(declaration, mor.getCreatedDate())) {
                    continue;
                }

                String testRes = mor.getTestResult() != null ? mor.getTestResult().trim() : "";
                boolean isPass = testRes.equalsIgnoreCase("Pass") || testRes.equalsIgnoreCase("OK") || testRes.equalsIgnoreCase("Completed");
                if (!isPass) {
                    String rawSleeperNo = mor.getSleeperNo().trim();
                    Optional<ProductionSleeper> prodMatch = allProdSleepers.stream()
                            .filter(p -> isSleeperMatch(p.getSleeperNo(), rawSleeperNo, currentBatchNo))
                            .findFirst();
                    Optional<SleeperDto> goodMatch = goodSleepers.stream()
                            .filter(g -> isSleeperMatch(g.getSleeperNo(), rawSleeperNo, currentBatchNo))
                            .findFirst();

                    // If it does not match any real sleeper in this batch, ignore it
                    if (prodMatch.isEmpty() && goodMatch.isEmpty()) {
                        continue;
                    }

                    String actualSleeperNo = prodMatch.isPresent() && prodMatch.get().getSleeperNo() != null
                            ? prodMatch.get().getSleeperNo()
                            : (goodMatch.isPresent() && goodMatch.get().getSleeperNo() != null
                                    ? goodMatch.get().getSleeperNo()
                                    : rawSleeperNo);

                    boolean alreadyInBad = badSleepers.stream().anyMatch(b ->
                            isSleeperMatch(b.getSleeperNo(), actualSleeperNo, currentBatchNo));

                    if (!alreadyInBad) {
                        BadSleeperDto bad = new BadSleeperDto();
                        bad.setReason("MOR Test - " + (testRes.isEmpty() ? "Failed" : testRes));
                        bad.setModuleId(6L);
                        bad.setModuleName("MOR Lab Test");

                        if (prodMatch.isPresent()) {
                            ProductionSleeper matchedPs = prodMatch.get();
                            bad.setSleeperId(matchedPs.getId());
                            bad.setSleeperNo(matchedPs.getSleeperNo() != null ? matchedPs.getSleeperNo() : rawSleeperNo);
                        } else if (goodMatch.isPresent()) {
                            bad.setSleeperId(goodMatch.get().getSleeperId());
                            bad.setSleeperNo(goodMatch.get().getSleeperNo() != null ? goodMatch.get().getSleeperNo() : rawSleeperNo);
                        } else {
                            bad.setSleeperNo(rawSleeperNo);
                        }

                        if (goodMatch.isPresent()) {
                            goodSleepers.remove(goodMatch.get());
                        } else {
                            goodSleepers.removeIf(g -> (bad.getSleeperId() != null && bad.getSleeperId() != 0L && g.getSleeperId() != null && g.getSleeperId() != 0L)
                                    ? Objects.equals(g.getSleeperId(), bad.getSleeperId())
                                    : isSleeperMatch(g.getSleeperNo(), bad.getSleeperNo(), currentBatchNo));
                        }

                        String badKey = (bad.getSleeperNo() != null)
                                ? (currentBatchNo + "_" + bad.getSleeperNo().trim()) : "";

                        boolean isRaised = (bad.getSleeperId() != null && bad.getSleeperId() > 0 && raisedSleeperIds.contains(bad.getSleeperId()))
                                || (!badKey.isEmpty() && raisedBadSleeperKeys.contains(badKey));
                        bad.setCallRaised(isRaised);

                        badSleepers.add(bad);
                    }
                }
            }

            List<MomentOfResistance> batchMorDeclarations = morDeclarationsByBatchNo.getOrDefault(currentBatchNo, Collections.emptyList());
            for (MomentOfResistance mor : batchMorDeclarations) {
                if (mor.getSleeperNo() == null || mor.getSleeperNo().isBlank()) {
                    continue;
                }
                // Verify plant, vendor, sleeperType
                if (!isPlantMatch(declPlant, mor.getPlantId())) {
                    continue;
                }
                if (!isVendorMatch(declVendor, mor.getVendorCode(), parsedUserId)) {
                    continue;
                }
                if (!isSleeperTypeMatch(targetSleeperType, mor.getSleeperType())) {
                    continue;
                }
                if (!isOnOrAfterCasting(declaration, mor.getCreatedDate())) {
                    continue;
                }

                String testRes = mor.getTestResult() != null ? mor.getTestResult().trim() : "";
                boolean isRejected = testRes.equalsIgnoreCase("Retest") || testRes.equalsIgnoreCase("Fail") || testRes.equalsIgnoreCase("Rejected");
                if (isRejected) {
                    String rawSleeperNo = mor.getSleeperNo().trim();
                    Optional<ProductionSleeper> prodMatch = allProdSleepers.stream()
                            .filter(p -> isSleeperMatch(p.getSleeperNo(), rawSleeperNo, currentBatchNo))
                            .findFirst();
                    Optional<SleeperDto> goodMatch = goodSleepers.stream()
                            .filter(g -> isSleeperMatch(g.getSleeperNo(), rawSleeperNo, currentBatchNo))
                            .findFirst();

                    // If it does not match any real sleeper in this batch, ignore it
                    if (prodMatch.isEmpty() && goodMatch.isEmpty()) {
                        continue;
                    }

                    String actualSleeperNo = prodMatch.isPresent() && prodMatch.get().getSleeperNo() != null
                            ? prodMatch.get().getSleeperNo()
                            : (goodMatch.isPresent() && goodMatch.get().getSleeperNo() != null
                                    ? goodMatch.get().getSleeperNo()
                                    : rawSleeperNo);

                    boolean alreadyInBad = badSleepers.stream().anyMatch(b ->
                            isSleeperMatch(b.getSleeperNo(), actualSleeperNo, currentBatchNo));

                    if (!alreadyInBad) {
                        BadSleeperDto bad = new BadSleeperDto();
                        bad.setReason("MOR Test - " + (testRes.isEmpty() ? "Failed" : testRes));
                        bad.setModuleId(6L);
                        bad.setModuleName("MOR Lab Test");

                        if (prodMatch.isPresent()) {
                            ProductionSleeper matchedPs = prodMatch.get();
                            bad.setSleeperId(matchedPs.getId());
                            bad.setSleeperNo(matchedPs.getSleeperNo() != null ? matchedPs.getSleeperNo() : rawSleeperNo);
                        } else if (goodMatch.isPresent()) {
                            bad.setSleeperId(goodMatch.get().getSleeperId());
                            bad.setSleeperNo(goodMatch.get().getSleeperNo() != null ? goodMatch.get().getSleeperNo() : rawSleeperNo);
                        } else {
                            bad.setSleeperNo(rawSleeperNo);
                        }

                        if (goodMatch.isPresent()) {
                            goodSleepers.remove(goodMatch.get());
                        } else {
                            goodSleepers.removeIf(g -> (bad.getSleeperId() != null && bad.getSleeperId() != 0L && g.getSleeperId() != null && g.getSleeperId() != 0L)
                                    ? Objects.equals(g.getSleeperId(), bad.getSleeperId())
                                    : isSleeperMatch(g.getSleeperNo(), bad.getSleeperNo(), currentBatchNo));
                        }

                        String badKey = (bad.getSleeperNo() != null)
                                ? (currentBatchNo + "_" + bad.getSleeperNo().trim()) : "";

                        boolean isRaised = (bad.getSleeperId() != null && bad.getSleeperId() > 0 && raisedSleeperIds.contains(bad.getSleeperId()))
                                || (!badKey.isEmpty() && raisedBadSleeperKeys.contains(badKey));
                        bad.setCallRaised(isRaised);

                        badSleepers.add(bad);
                    }
                }
            }

            // Uninspected Sleeper Recovery using in-memory list
            Set<Long> accountedBadIds = badSleepers.stream()
                    .map(BadSleeperDto::getSleeperId)
                    .filter(id -> id != null && id != 0L)
                    .collect(Collectors.toSet());

            Set<Long> accountedGoodIds = goodSleepers.stream()
                    .map(SleeperDto::getSleeperId)
                    .filter(id -> id != null && id != 0L)
                    .collect(Collectors.toSet());

            for (ProductionSleeper ps : allProdSleepers) {
                // If this sleeper is associated with a benchGroup or gang that has a different sleeperType, skip it
                String psType = null;
                if (ps.getBenchGroup() != null && ps.getBenchGroup().getSleeperType() != null) {
                    psType = ps.getBenchGroup().getSleeperType().trim();
                } else if (ps.getGang() != null && ps.getGang().getSleeperType() != null) {
                    psType = ps.getGang().getSleeperType().trim();
                }

                if (sleeperType != null && !sleeperType.isBlank() && psType != null && !psType.isBlank()) {
                    if (!psType.equalsIgnoreCase(sleeperType.trim())) {
                        continue;
                    }
                }

                boolean isBad = (ps.getId() != null && accountedBadIds.contains(ps.getId()))
                        || badSleepers.stream().anyMatch(b -> (b.getSleeperId() != null && b.getSleeperId() != 0L && ps.getId() != null && ps.getId() != 0L)
                                ? Objects.equals(b.getSleeperId(), ps.getId())
                                : isSleeperMatch(b.getSleeperNo(), ps.getSleeperNo(), currentBatchNo));

                if (isBad) {
                    continue;
                }

                boolean isAlreadyGood = (ps.getId() != null && accountedGoodIds.contains(ps.getId()))
                        || goodSleepers.stream().anyMatch(g -> (g.getSleeperId() != null && g.getSleeperId() != 0L && ps.getId() != null && ps.getId() != 0L)
                                ? Objects.equals(g.getSleeperId(), ps.getId())
                                : isSleeperMatch(g.getSleeperNo(), ps.getSleeperNo(), currentBatchNo));

                if (!isAlreadyGood) {
                    SleeperDto dto = new SleeperDto();
                    dto.setSleeperId(ps.getId());
                    dto.setSleeperNo(ps.getSleeperNo() != null ? ps.getSleeperNo() : "");
                    dto.setCallRaised(ps.getId() != null && ps.getId() > 0 && raisedSleeperIds.contains(ps.getId()));
                    if (etSleeperIds.contains(ps.getId())) {
                        dto.setModuleId(5L);
                    }
                    goodSleepers.add(dto);
                }
            }

            // Ensure bad sleepers are strictly excluded from goodSleepers
            goodSleepers.removeIf(g -> badSleepers.stream().anyMatch(b ->
                    (b.getSleeperId() != null && b.getSleeperId() != 0L && g.getSleeperId() != null && g.getSleeperId() != 0L)
                            ? Objects.equals(b.getSleeperId(), g.getSleeperId())
                            : isSleeperMatch(b.getSleeperNo(), g.getSleeperNo(), currentBatchNo)
            ));

            BatchInspectionResponseDto response = new BatchInspectionResponseDto();
            response.setBatchId(batchId);
            response.setBatchNumber(currentBatchNo);
            response.setCastDate(
                    declaration.getCastingDate() != null
                            ? declaration.getCastingDate().toString()
                            : ""
            );

            // Total casted for this declaration = its own declared sleepers. The header total can carry the count of
            // another declaration that shares the batch number (different sleeper type), so it is used only when the
            // declaration has no sleeper rows.
            long effectiveTotalCasted = !allProdSleepers.isEmpty()
                    ? (long) allProdSleepers.size()
                    : (declaration.getTotalCastedSleepers() != null && declaration.getTotalCastedSleepers() > 0
                        ? declaration.getTotalCastedSleepers()
                        : (long) grouped.size());

            // Strict invariant: goodSleepers + badSleepers cannot exceed effectiveTotalCasted.
            // Only real declared sleepers are listed: no placeholder numbers are made up for a shortfall.
            if (effectiveTotalCasted > 0 && (goodSleepers.size() + badSleepers.size()) > effectiveTotalCasted) {
                int maxGoodAllowed = Math.max(0, (int) effectiveTotalCasted - badSleepers.size());
                if (goodSleepers.size() > maxGoodAllowed) {
                    goodSleepers = new ArrayList<>(goodSleepers.subList(0, maxGoodAllowed));
                }
            }

            response.setTotalSleepers(effectiveTotalCasted > 0 ? effectiveTotalCasted : (long) (goodSleepers.size() + badSleepers.size()));
            response.setGoodCount((long) goodSleepers.size());
            response.setBadCount((long) badSleepers.size());
            response.setGoodSleepers(goodSleepers);
            response.setBadSleepers(badSleepers);
            response.setPlantId(declaration.getPlantId());

            responseList.add(response);
        }

        cbMark.accept("loop done (" + responseList.size() + " batches returned)");
        return responseList;
    }

    /**
     * Raise-call entry for a rejected lot: every production sleeper of the requested sleeper type is a bad sleeper
     * (reason = the lot's stored rejection reason) and none is good. "Already offered" is decided exactly as for any
     * other bad sleeper, so a sleeper already carried by a call is not offered twice.
     */
    private BatchInspectionResponseDto buildRejectedLotResponse(ProductionDeclaration declaration, Long batchId,
                                                                String currentBatchNo, List<ProductionSleeper> prodSleepers,
                                                                String sleeperType, Set<Long> raisedSleeperIds,
                                                                Set<String> raisedBadSleeperKeys) {
        List<BadSleeperDto> badSleepers = new ArrayList<>();
        Set<Long> seenIds = new HashSet<>();
        for (ProductionSleeper ps : prodSleepers) {
            // Same sleeper-type rule as the uninspected-sleeper recovery in getCompletedBatches
            String psType = null;
            if (ps.getBenchGroup() != null && ps.getBenchGroup().getSleeperType() != null) {
                psType = ps.getBenchGroup().getSleeperType().trim();
            } else if (ps.getGang() != null && ps.getGang().getSleeperType() != null) {
                psType = ps.getGang().getSleeperType().trim();
            }
            if (sleeperType != null && !sleeperType.isBlank() && psType != null && !psType.isBlank()
                    && !psType.equalsIgnoreCase(sleeperType.trim())) {
                continue;
            }
            if (ps.getId() != null && !seenIds.add(ps.getId())) {
                continue;
            }

            BadSleeperDto bad = new BadSleeperDto();
            bad.setSleeperId(ps.getId());
            bad.setSleeperNo(ps.getSleeperNo());
            bad.setReason(declaration.getLotRejectionReason());
            bad.setModuleName("Lot Rejected");

            String badKey = ps.getSleeperNo() != null ? (currentBatchNo + "_" + ps.getSleeperNo().trim()) : "";
            boolean isRaised = (ps.getId() != null && ps.getId() > 0 && raisedSleeperIds.contains(ps.getId()))
                    || (!badKey.isEmpty() && raisedBadSleeperKeys.contains(badKey));
            bad.setCallRaised(isRaised);

            badSleepers.add(bad);
        }

        BatchInspectionResponseDto response = new BatchInspectionResponseDto();
        response.setBatchId(batchId);
        response.setBatchNumber(currentBatchNo);
        response.setCastDate(declaration.getCastingDate() != null ? declaration.getCastingDate().toString() : "");
        response.setTotalSleepers((long) badSleepers.size());
        response.setGoodCount(0L);
        response.setBadCount((long) badSleepers.size());
        response.setGoodSleepers(new ArrayList<>());
        response.setBadSleepers(badSleepers);
        response.setPlantId(declaration.getPlantId());
        response.setLotRejected(true);
        response.setLotRejectionReason(declaration.getLotRejectionReason());
        return response;
    }

    private boolean isBatchLabPassed(String batchNo, Set<String> passedBatchNos) {
        if (batchNo == null || passedBatchNos == null) return false;
        String b = batchNo.trim();
        for (String passed : passedBatchNos) {
            if (passed == null) continue;
            String p = passed.trim();
            if (p.equalsIgnoreCase(b)) return true;
            String cleanP = p.replaceAll("(?i)^[wb\\-_\\s]+", "").trim();
            String cleanB = b.replaceAll("(?i)^[wb\\-_\\s]+", "").trim();
            if (!cleanP.isEmpty() && cleanP.equalsIgnoreCase(cleanB)) return true;
        }
        return false;
    }

    private boolean isPlantMatch(String plant1, String plant2) {
        if (plant1 == null || plant1.isBlank() || plant2 == null || plant2.isBlank()) {
            return true;
        }
        String clean1 = plant1.replaceAll("[^0-9a-zA-Z]", "").toLowerCase();
        String clean2 = plant2.replaceAll("[^0-9a-zA-Z]", "").toLowerCase();
        if (clean1.isEmpty() || clean2.isEmpty()) return true;
        return clean1.equals(clean2) || clean1.contains(clean2) || clean2.contains(clean1);
    }

    private boolean isVendorMatch(String vendor1, String vendor2, String parsedUserId) {
        if (vendor1 == null || vendor1.isBlank() || vendor2 == null || vendor2.isBlank()) {
            return true;
        }
        String clean1 = vendor1.replaceAll("[^0-9a-zA-Z]", "").toLowerCase();
        String clean2 = vendor2.replaceAll("[^0-9a-zA-Z]", "").toLowerCase();
        if (clean1.isEmpty() || clean2.isEmpty()) return true;
        if (clean1.equals(clean2) || clean1.contains(clean2) || clean2.contains(clean1)) return true;
        if (parsedUserId != null && !parsedUserId.isBlank()) {
            String cleanUser = parsedUserId.replaceAll("[^0-9a-zA-Z]", "").toLowerCase();
            if (!cleanUser.isEmpty() && (clean1.contains(cleanUser) || clean2.contains(cleanUser))) return true;
        }
        return false;
    }

    private boolean isSleeperTypeMatch(String type1, String type2) {
        if (type1 == null || type1.isBlank() || type2 == null || type2.isBlank()) {
            return true;
        }
        String clean1 = type1.replaceAll("[^0-9a-zA-Z]", "").toLowerCase();
        String clean2 = type2.replaceAll("[^0-9a-zA-Z]", "").toLowerCase();
        if (clean1.equals(clean2) || clean1.contains(clean2) || clean2.contains(clean1)) return true;
        // Concrete mix grade like M60, M55, M-60
        if (clean1.startsWith("m") && clean1.length() <= 4) return true;
        if (clean2.startsWith("m") && clean2.length() <= 4) return true;
        return false;
    }

    private boolean isCastingDateMatch(LocalDate dDate, String testDateStr) {
        if (dDate == null || testDateStr == null || testDateStr.isBlank()) {
            return true;
        }
        String cleanTest = testDateStr.trim();
        if (cleanTest.contains(dDate.toString())) {
            return true;
        }
        String digits = cleanTest.replaceAll("[^0-9]", "");
        String ymd = String.format("%04d%02d%02d", dDate.getYear(), dDate.getMonthValue(), dDate.getDayOfMonth());
        String dmy = String.format("%02d%02d%04d", dDate.getDayOfMonth(), dDate.getMonthValue(), dDate.getYear());
        String mdy = String.format("%02d%02d%04d", dDate.getMonthValue(), dDate.getDayOfMonth(), dDate.getYear());
        return digits.equals(ymd) || digits.equals(dmy) || digits.equals(mdy) || digits.contains(ymd) || digits.contains(dmy);
    }

    // Unlike isCastingDateMatch, an unknown date is NOT a match: used where the date must corroborate the row
    private boolean isCastingDateKnownMatch(LocalDate dDate, String testDateStr) {
        if (dDate == null || testDateStr == null || testDateStr.isBlank()) return false;
        return isCastingDateMatch(dDate, testDateStr);
    }

    private boolean isCastingLocalDateMatch(LocalDate dDate, LocalDate testDate) {
        if (dDate == null || testDate == null) return true;
        return dDate.equals(testDate);
    }

    private boolean isBatchMatch(String b1, String b2) {
        if (b1 == null || b2 == null) return false;
        String s1 = b1.trim().toUpperCase();
        String s2 = b2.trim().toUpperCase();
        if (s1.equals(s2)) return true;
        String clean1 = s1.replaceAll("^[WB\\-_\\s]+", "").trim();
        String clean2 = s2.replaceAll("^[WB\\-_\\s]+", "").trim();
        if (!clean1.isEmpty() && clean1.equals(clean2)) return true;
        // Same batch typed with different spacing, e.g. "SG - 98" and "SG-98"
        String nospace1 = s1.replaceAll("\\s+", "");
        String nospace2 = s2.replaceAll("\\s+", "");
        return !nospace1.isEmpty() && nospace1.equals(nospace2);
    }

    // Batch numbers are reused for later lots: a MOR row entered before this lot was cast belongs to an older lot
    private boolean isOnOrAfterCasting(ProductionDeclaration declaration, java.time.LocalDateTime enteredAt) {
        if (declaration == null || declaration.getCastingDate() == null || enteredAt == null) return true;
        return !enteredAt.toLocalDate().isBefore(declaration.getCastingDate());
    }

    /**
     * Casting day an MR test belongs to: the latest casting date, on or before the day the test was entered, among the
     * declarations of the same plant and batch number. A batch number declared for several drawings on one day is one
     * concrete batch, so an MR test on any of those drawings covers all of them.
     */
    private LocalDate mrTestCastingDay(MomentOfResistanceTest m, List<ProductionDeclaration> sameBatchDeclarations) {
        if (m == null || m.getCreatedDate() == null || sameBatchDeclarations == null) return null;
        LocalDate entered = m.getCreatedDate().toLocalDate();
        LocalDate best = null;
        for (ProductionDeclaration d : sameBatchDeclarations) {
            if (d == null || d.getCastingDate() == null || d.getBatchNumber() == null) continue;
            if (!isBatchMatch(d.getBatchNumber(), m.getBatchNumber())) continue;
            if (!isPlantMatch(d.getPlantId(), m.getPlantId())) continue;
            if (d.getCastingDate().isAfter(entered)) continue;
            if (best == null || d.getCastingDate().isAfter(best)) best = d.getCastingDate();
        }
        return best;
    }

    private boolean isMorLabPassedForDeclaration(ProductionDeclaration declaration, List<MomentOfResistanceTest> allMorTests, String parsedUserId, String targetSleeperType, List<ProductionDeclaration> sameBatchDeclarations) {
        if (declaration == null || declaration.getBatchNumber() == null) return false;
        String bNo = declaration.getBatchNumber().trim();
        String declPlant = declaration.getPlantId();
        String declVendor = declaration.getVendorCode();

        if (allMorTests != null && !allMorTests.isEmpty()) {
            List<MomentOfResistanceTest> matchingTests = allMorTests.stream()
                    .filter(m -> m != null && m.getBatchNumber() != null && isBatchMatch(m.getBatchNumber(), bNo))
                    .filter(m -> isPlantMatch(declPlant, m.getPlantId()))
                    .filter(m -> isVendorMatch(declVendor, m.getVendorCode(), parsedUserId))
                    .filter(m -> isOnOrAfterCasting(declaration, m.getCreatedDate()))
                    // The sleeper type on a MOR row is typed in by hand and is sometimes wrong, while a batch number is
                    // reused across sleeper types. Accept the row if its type matches OR its casting date is this
                    // declaration's own casting date; a reused batch number on another date still does not match.
                    .filter(m -> isSleeperTypeMatch(targetSleeperType, m.getSleeperType())
                            || isCastingDateKnownMatch(declaration.getCastingDate(), m.getCastingDate())
                            || (declaration.getCastingDate() != null
                                && declaration.getCastingDate().equals(mrTestCastingDay(m, sameBatchDeclarations))))
                    .collect(Collectors.toList());

            if (!matchingTests.isEmpty()) {
                return matchingTests.stream().anyMatch(m -> {
                    String res = m.getTestResult() != null ? m.getTestResult().trim().toUpperCase() : "";
                    return res.startsWith("PASS") || res.equals("OK") || res.equals("COMPLETED");
                });
            }
        }
        return false;
    }

    private boolean isWaterCubeLabPassedForDeclaration(ProductionDeclaration declaration, List<WaterCubeStrengthTest> allWaterCubeTests, String parsedUserId) {
        if (declaration == null || declaration.getBatchNumber() == null) return false;
        // A lot rejected by a failed water cube test never passes, whatever later records say
        if (waterCubeLotService.isRejected(declaration)) return false;
        String bNo = declaration.getBatchNumber().trim();
        String declPlant = declaration.getPlantId();
        String declVendor = declaration.getVendorCode();

        if (allWaterCubeTests != null && !allWaterCubeTests.isEmpty()) {
            // The latest test decides (an older PASS must not outweigh a newer FAIL)
            Optional<WaterCubeStrengthTest> latestTest = allWaterCubeTests.stream()
                    .filter(w -> w != null && w.getBatchNumber() != null && isBatchMatch(w.getBatchNumber(), bNo))
                    .filter(w -> isPlantMatch(declPlant, w.getPlantId()))
                    .filter(w -> isVendorMatch(declVendor, w.getVendorCode(), parsedUserId))
                    .max(Comparator.comparing(WaterCubeStrengthTest::getId, Comparator.nullsFirst(Comparator.naturalOrder())));

            if (latestTest.isPresent()) {
                return waterCubeLotService.isPassResult(latestTest.get().getFinalTestResult());
            }
        }
        return false;
    }

    private boolean isSleeperMatch(String no1, String no2, String batchNo) {
        if (no1 == null || no2 == null) return false;
        String s1 = no1.trim().toUpperCase();
        String s2 = no2.trim().toUpperCase();
        if (s1.isEmpty() || s2.isEmpty()) return false;
        if (s1.equals(s2)) return true;

        String bPrefix = (batchNo != null) ? batchNo.trim().toUpperCase() : "";
        String stripped1 = s1;
        String stripped2 = s2;
        if (!bPrefix.isEmpty()) {
            if (stripped1.startsWith(bPrefix + "/") || stripped1.startsWith(bPrefix + "-") || stripped1.startsWith(bPrefix + "_")) {
                stripped1 = stripped1.substring(bPrefix.length() + 1).trim();
            }
            if (stripped2.startsWith(bPrefix + "/") || stripped2.startsWith(bPrefix + "-") || stripped2.startsWith(bPrefix + "_")) {
                stripped2 = stripped2.substring(bPrefix.length() + 1).trim();
            }
        }
        if (!stripped1.isEmpty() && stripped1.equals(stripped2)) return true;

        if (s1.endsWith("/" + s2) || s1.endsWith("-" + s2) || s1.endsWith("_" + s2)) return true;
        if (s2.endsWith("/" + s1) || s2.endsWith("-" + s1) || s2.endsWith("_" + s1)) return true;

        // Numeric match only if BOTH are purely numeric (e.g. "01" and "1", never "1A" and "1Z")
        if (stripped1.matches("\\d+") && stripped2.matches("\\d+")) {
            try {
                return Long.parseLong(stripped1) == Long.parseLong(stripped2);
            } catch (Exception ignored) {}
        }

        return false;
    }

    @Override
    public List<String> getDistinctSleeperTypes(String userId) {
        String parsedUserId = userId != null ? userId.replace(":", "").trim() : "";
        String vendorCodeStr = userId != null ? userId.trim() : "";
        Long vendorId = 0L;

        Optional<UserMaster> userOpt = userMasterRepository.findFirstByUserName(userId);
        if (userOpt.isEmpty() && !parsedUserId.isEmpty()) {
            userOpt = userMasterRepository.findFirstByUserName(parsedUserId);
        }

        if (userOpt.isPresent()) {
            vendorId = userOpt.get().getUserId().longValue();
        } else {
            try {
                vendorId = Long.parseLong(parsedUserId);
            } catch (Exception ignored) {}
        }

        List<String> types = headerRepository.findDistinctSleeperTypesByVendor(vendorId, vendorCodeStr, parsedUserId);
        if (types == null || types.isEmpty()) {
            types = headerRepository.findDistinctSleeperTypesByUserId(vendorId);
        }
        return types != null ? types : Collections.emptyList();
    }


    @Override
    // REMOVE moduleId (no longer needed)
    public BatchInspectionDetailDto getBatchaForET(Long batchId){

         ProductionDeclaration declaration =
                productionDeclarationRepository.findBatchById(batchId);

        //  List<ProductionSleeper> sleepers = productionSleeperRepository.getSleepersByBatch(batchId);
        List<ProductionSleeper> sleepers;

        if ("STRESS".equalsIgnoreCase(declaration.getPlantType())) {

            sleepers = productionSleeperRepository.getSleepersByBatch(batchId);

        } else { // LONG_LINE

            sleepers = productionSleeperRepository.getSleepersFromGang(batchId);
        }

        // Fetch ALL inspection results
        //   List<InspectionTestResult> results =resultRepository.findByBatchId(batchId);

        //ONLY ACTIVE RECORDS
        List<InspectionTestResult> results =
                resultRepository.findByTestHeader_BatchIdAndActiveTrue(batchId);

        Map<Long, String> resultMap = results.stream()
                .collect(Collectors.toMap(
                        InspectionTestResult::getSleeperId,
                        InspectionTestResult::getResult,
                        (a, b) -> b
                ));

        // Existing module map (NO CHANGE)
        Map<Long, Long> moduleMap = results.stream()
                .filter(r -> r.getSleeperId() != null && r.getModuleId() != null)
                .collect(Collectors.toMap(
                        InspectionTestResult::getSleeperId,
                        InspectionTestResult::getModuleId,
                        (a, b) -> b
                ));

        //  rejected map (store moduleId)
        Map<Long, Long> rejectedMap = results.stream()
                .filter(r -> "REJECTED".equalsIgnoreCase(r.getResult()))
                .filter(r -> r.getSleeperId() != null && r.getModuleId() != null)
                .collect(Collectors.toMap(
                        InspectionTestResult::getSleeperId,
                        InspectionTestResult::getModuleId,
                        (a, b) -> b
                ));

        //   fetch only selected module results
        //   List<InspectionTestResult> moduleResults =resultRepository.findByTestHeader_BatchIdAndModuleId(batchId, moduleId);

        // ONLY ACTIVE RECORDS FOR MODULE
      //  List<InspectionTestResult> moduleResults = resultRepository.findByTestHeader_BatchIdAndModuleIdAndActiveTrue(batchId, moduleId);
        List<InspectionTestResult> moduleResults =
                resultRepository.findByTestHeader_BatchIdAndModuleIdInAndActiveTrue(
                        batchId, List.of(1L, 2L, 3L)
                );

     /*   Map<Long, InspectionTestResult> moduleResultMap = moduleResults.stream()
                .collect(Collectors.toMap(
                        InspectionTestResult::getSleeperId,
                        r -> r,
                        (a, b) -> b
                ));*/

        Map<Long, List<InspectionTestResult>> moduleResultMap =
                moduleResults.stream()
                        .collect(Collectors.groupingBy(InspectionTestResult::getSleeperId));

        // Demoulding rejected
        Set<String> rejectedSet =
                demouldingDefectiveSleeperRepository
                        .findRejectedSleeperNos(declaration.getBatchNumber(), declaration.getPlantId());

        //  String sleeperType = productionSleeperRepository.getSleeperTypeByBatch(batchId);
        List<String> sleeperTypes;

        if ("STRESS".equalsIgnoreCase(declaration.getPlantType())) {

            sleeperTypes = productionSleeperRepository.getSleeperTypeByBatch(batchId);

        } else {

            sleeperTypes = productionSleeperRepository.getLongLineSleeperType(batchId);
        }
        String sleeperType = String.join(", ", sleeperTypes);
        BatchInspectionDetailDto dto = new BatchInspectionDetailDto();

        dto.setBatchId(declaration.getId());
        dto.setBatchNumber(declaration.getBatchNumber());
        dto.setCastingDate(declaration.getCastingDate());
        dto.setTotalSleepers((long) sleepers.size());
        dto.setSleeperType(sleeperType);

        List<SleeperDto> sleeperDtos = sleepers.stream()
                .map(s -> {

                    SleeperDto sd = new SleeperDto();

                    sd.setSleeperId(s.getId());
                    sd.setSleeperNo(s.getSleeperNo());

                    // LOT rejection (water cube test failed): every sleeper of the batch is rejected
                    if (waterCubeLotService.isRejected(declaration)) {

                        sd.setStatus(com.sarthi.Sleeper.entity.ProductionDeclaration.LotStatus.REJECTED.name());
                        sd.setModuleId(null);
                        sd.setRejectionReason(declaration.getLotRejectionReason());

                    }
                    //  DEMOULDING rejection
                    else if (rejectedSet.contains(s.getSleeperNo())) {

                        sd.setStatus("REJECTED");
                        sd.setModuleId(4L);

                    }
                    // REJECTED in ANY inspection module
                    else if (rejectedMap.containsKey(s.getId())) {

                        sd.setStatus("REJECTED");
                        sd.setModuleId(rejectedMap.get(s.getId()));

                    }
                    // Selected module result
                    else {

                        List<InspectionTestResult> resultsList = moduleResultMap.get(s.getId());

                        if (resultsList != null) {


                            InspectionTestResult selected = resultsList.stream()
                                    .sorted(Comparator.comparing(InspectionTestResult::getModuleId).reversed())
                                    .findFirst()
                                    .orElse(null);

                            if (selected != null) {
                                sd.setStatus(selected.getResult());
                                sd.setModuleId(selected.getModuleId());
                            }

                        } else {
                            sd.setStatus("PENDING");
                            sd.setModuleId(null); // CHANGE: no moduleId now
                        }
                    }

                    return sd;

                }).toList();

        dto.setSleepers(sleeperDtos);

        return dto;
    }


}