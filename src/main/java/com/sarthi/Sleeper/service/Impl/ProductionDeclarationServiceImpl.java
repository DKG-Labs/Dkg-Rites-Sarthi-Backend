package com.sarthi.Sleeper.service.Impl;

import com.sarthi.Sleeper.dto.BatchWithIdProjection;
import com.sarthi.Sleeper.dto.BenchDetailsResponseDto;
import com.sarthi.Sleeper.dto.ProductionDeclaration.*;
import com.sarthi.Sleeper.entity.FinalInspection.WaterCubeStrengthTest;
import com.sarthi.Sleeper.entity.PlantProfile;
import com.sarthi.Sleeper.entity.ProductionDeclaration.*;
import com.sarthi.Sleeper.entity.SleeperWorkflowTransaction;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.WaterCubeStrengthTestRepository;
import com.sarthi.Sleeper.repository.ProductionDeclaration.ProductionBenchGroupRepository;
import com.sarthi.Sleeper.repository.ProductionDeclaration.ProductionDeclarationRepository;
import com.sarthi.Sleeper.repository.ProductionDeclaration.ProductionSleeperRepository;
import com.sarthi.Sleeper.repository.SleeperWorkflowRepository;
import com.sarthi.Sleeper.service.ProductionDeclarationService;
import com.sarthi.constant.AppConstant;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.util.CommonUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ProductionDeclarationServiceImpl implements ProductionDeclarationService {

    @Autowired
    private ProductionDeclarationRepository repository;
    @Autowired
    private SleeperWorkflowRepository sleeperWorkflowRepository;
    @Autowired
    private ProductionBenchGroupRepository productionBenchGroupRepository;
    @Autowired
    private ProductionSleeperRepository productionSleeperRepository;
    @Autowired
    private WaterCubeStrengthTestRepository waterCubeStrengthTestRepository;
    @Autowired
    private ProductionBatchIcLockService productionBatchIcLockService;

    /**
     * Resolves the creator of a production declaration. Prefers the authenticated user from the
     * security context; falls back to the request value only when it is a valid (positive) id.
     * Rejects the request otherwise, so a declaration is never saved with created_by = 0/null
     * (such declarations never appear in the IE's ET / Demoulding batch lists).
     */
    Long resolveCreatedBy(Long fromDto) {
        org.springframework.security.core.Authentication auth =
                org.springframework.security.core.context.SecurityContextHolder
                        .getContext().getAuthentication();

        if (auth != null && auth.getPrincipal() instanceof com.sarthi.entity.UserMaster user
                && user.getUserId() != null && user.getUserId() > 0) {
            return user.getUserId().longValue();
        }
        if (fromDto != null && fromDto > 0) {
            return fromDto;
        }
        throw new BusinessException(new ErrorDetails(
                AppConstant.ERROR_CODE_RESOURCE,
                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                AppConstant.ERROR_TYPE_VALIDATION,
                "Unable to identify the logged-in vendor. Please log in again and resubmit."));
    }

    @Override
    @Transactional
    public ProductionDeclarationResponseDto create(
            ProductionDeclarationRequestDto dto) {

        ProductionDeclaration entity = new ProductionDeclaration();

        entity.setPlantType(dto.getPlantType());
        entity.setProductionUnit(dto.getProductionUnit());
        LocalDate cDate = CommonUtils.convertStringToDateObject(dto.getCastingDate());

        entity.setCastingDate(cDate);
        entity.setShift(dto.getShift());
        entity.setBatchNumber(dto.getBatchNumber());
        entity.setMixDesignReference(dto.getMixDesignReference());
        LocalTime pTime = CommonUtils.convertStringToTimeObject(dto.getLbcTime());

        entity.setPlantId(dto.getPlantId());
        entity.setVendorCode(dto.getVendorCode());

        entity.setLbcTime(pTime);
        entity.setPoNo(dto.getPoNo());

        entity.setTotalCastedSleepers(dto.getTotalCastedSleepers());
        entity.setTotalSleeperTypes(dto.getTotalSleeperTypes());
        entity.setTotalRft(dto.getTotalRft());

        entity.setRemarks(dto.getRemarks());

        entity.setCreatedBy(resolveCreatedBy(dto.getCreatedBy()));
        entity.setCreatedDate(LocalDateTime.now());

        List<ProductionStressChamber> chamberList = new ArrayList<>();

        if (dto.getChambers() != null) {

            for (ProductionStressChamberRequestDto chamberDto : dto.getChambers()) {

                ProductionStressChamber chamber = new ProductionStressChamber();

                chamber.setChamberNo(chamberDto.getChamberNo());
                if (chamberDto.getLbcTime() != null && !chamberDto.getLbcTime().isEmpty()) {
                    chamber.setLbcTime(CommonUtils.convertStringToTimeObject(chamberDto.getLbcTime()));
                }
                chamber.setDeclaration(entity);

                List<ProductionBenchGroup> benchList = new ArrayList<>();

                for (ProductionBenchGroupRequestDto benchDto : chamberDto.getBenchGroups()) {

                    ProductionBenchGroup bench = new ProductionBenchGroup();

                    bench.setBenchNo(benchDto.getBenchNo());
                    bench.setSleeperType(benchDto.getSleeperType());
                    bench.setMouldPerBench(benchDto.getMouldPerBench());
                    bench.setRft(benchDto.getRft());
                    bench.setSleeperCategory(benchDto.getSleeperCategory());
                    bench.setTotalSleepers(benchDto.getTotalSleepers());

                    bench.setChamber(chamber);

                    List<ProductionSleeper> sleepers = new ArrayList<>();

                    for (String sleeperNo : benchDto.getSleepers()) {

                        ProductionSleeper sleeper = new ProductionSleeper();

                        sleeper.setSleeperNo(sleeperNo);
                        sleeper.setBenchGroup(bench);
                        sleeper.setSleeperType(benchDto.getSleeperType());

                        sleepers.add(sleeper);
                    }

                    bench.setSleepers(sleepers);

                    benchList.add(bench);
                }

                chamber.setBenchGroups(benchList);

                chamberList.add(chamber);
            }
        }

        entity.setChambers(chamberList);

        List<ProductionLongLineGang> gangList = new ArrayList<>();

        if (dto.getGangs() != null) {

           /* for (ProductionLongLineGangRequestDto gangDto : dto.getGangs()) {

                ProductionLongLineGang gang = new ProductionLongLineGang();

                gang.setMode(gangDto.getMode());
                gang.setGangFrom(gangDto.getGangFrom());
                gang.setGangTo(gangDto.getGangTo());
                gang.setGangNo(gangDto.getGangNo());
                gang.setSleeperType(gangDto.getSleeperType());
                gang.setMouldsPerGang(gangDto.getMouldsPerGang());

                gang.setDeclaration(entity);

                gangList.add(gang);
            } */
            for (ProductionLongLineGangRequestDto gangDto : dto.getGangs()) {

                ProductionLongLineGang gang = new ProductionLongLineGang();

                gang.setMode(gangDto.getMode());
                gang.setGangFrom(gangDto.getGangFrom());
                gang.setGangTo(gangDto.getGangTo());
                gang.setGangNo(gangDto.getGangNo());
                gang.setSleeperType(gangDto.getSleeperType());
                gang.setMouldsPerGang(gangDto.getMouldsPerGang());
                gang.setSleeperCategory(gangDto.getSleeperCategory());
                gang.setTotalSleepers(gangDto.getTotalSleepers());
                gang.setRft(gangDto.getRft());
                if (gangDto.getLbcTime() != null && !gangDto.getLbcTime().isEmpty()) {
                    gang.setLbcTime(CommonUtils.convertStringToTimeObject(gangDto.getLbcTime()));
                }

                gang.setDeclaration(entity);

                // ADD THIS (same like bench logic)
                List<ProductionSleeper> sleepers = new ArrayList<>();

                if (gangDto.getSleepers() != null) {

                    for (String sleeperNo : gangDto.getSleepers()) {

                        ProductionSleeper sleeper = new ProductionSleeper();

                        sleeper.setSleeperNo(sleeperNo);

                        sleeper.setGang(gang);
                        sleeper.setSleeperType(gangDto.getSleeperType());

                        sleepers.add(sleeper);
                    }
                }

                gang.setSleepers(sleepers);

                gangList.add(gang);
            }
        }

        entity.setGangs(gangList);

        repository.save(entity); invalidateSleeperTypeCache();

        return getById(entity.getId());
    }
/*
    @Override
    public ProductionDeclarationResponseDto update(
            Long id,
            ProductionDeclarationRequestDto dto) {

        ProductionDeclaration entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Record not found"));

        // ===== HEADER =====

        entity.setPlantType(dto.getPlantType());
        entity.setProductionUnit(dto.getProductionUnit());

        LocalDate cDate = CommonUtils.convertStringToDateObject(dto.getCastingDate());
        entity.setCastingDate(cDate);

        entity.setPlantType(dto.getPlantType());
        entity.setVendorCode(dto.getVendorCode());

        entity.setShift(dto.getShift());
        entity.setBatchNumber(dto.getBatchNumber());
        entity.setMixDesignReference(dto.getMixDesignReference());

        LocalTime pTime = CommonUtils.convertStringToTimeObject(dto.getLbcTime());
        entity.setLbcTime(pTime);

        entity.setTotalCastedSleepers(dto.getTotalCastedSleepers());
        entity.setTotalSleeperTypes(dto.getTotalSleeperTypes());
        entity.setTotalRft(dto.getTotalRft());

        entity.setRemarks(dto.getRemarks());
        entity.setUpdatedBy(dto.getUpdatedBy());
        entity.setUpdatedDate(LocalDateTime.now());

        // ===== STRESS CHAMBERS =====

        List<ProductionStressChamber> chamberList = new ArrayList<>();

        if (dto.getChambers() != null) {

            for (ProductionStressChamberRequestDto chamberDto : dto.getChambers()) {

                ProductionStressChamber chamber = new ProductionStressChamber();

                chamber.setChamberNo(chamberDto.getChamberNo());
                if (chamberDto.getLbcTime() != null && !chamberDto.getLbcTime().isEmpty()) {
                    chamber.setLbcTime(CommonUtils.convertStringToTimeObject(chamberDto.getLbcTime()));
                }
                chamber.setDeclaration(entity);

                List<ProductionBenchGroup> benchList = new ArrayList<>();

                if (chamberDto.getBenchGroups() != null) {

                    for (ProductionBenchGroupRequestDto benchDto : chamberDto.getBenchGroups()) {

                        ProductionBenchGroup bench = new ProductionBenchGroup();

                        bench.setBenchNo(benchDto.getBenchNo());
                        bench.setSleeperType(benchDto.getSleeperType());
                        bench.setMouldPerBench(benchDto.getMouldPerBench());
                        bench.setRft(benchDto.getRft());

                        bench.setChamber(chamber);

                        List<ProductionSleeper> sleepers = new ArrayList<>();

                        if (benchDto.getSleepers() != null) {

                            for (String sleeperNo : benchDto.getSleepers()) {

                                ProductionSleeper sleeper = new ProductionSleeper();

                                sleeper.setSleeperNo(sleeperNo);
                                sleeper.setBenchGroup(bench);

                                sleepers.add(sleeper);
                            }
                        }

                        bench.setSleepers(sleepers);
                        benchList.add(bench);
                    }
                }

                chamber.setBenchGroups(benchList);
                chamberList.add(chamber);
            }
        }

        entity.setChambers(chamberList);

        // ===== LONG LINE =====

        List<ProductionLongLineGang> gangList = new ArrayList<>();

        if (dto.getGangs() != null) {

            for (ProductionLongLineGangRequestDto gangDto : dto.getGangs()) {

                ProductionLongLineGang gang = new ProductionLongLineGang();

                gang.setMode(gangDto.getMode());
                gang.setGangFrom(gangDto.getGangFrom());
                gang.setGangTo(gangDto.getGangTo());
                gang.setGangNo(gangDto.getGangNo());
                gang.setSleeperType(gangDto.getSleeperType());
                gang.setMouldsPerGang(gangDto.getMouldsPerGang());

                gang.setDeclaration(entity);

                gangList.add(gang);
            }
        }

        entity.setGangs(gangList);

        repository.save(entity); invalidateSleeperTypeCache();

        return getById(entity.getId());
    }
*/

    /*
@Override
public ProductionDeclarationResponseDto update(Long id, ProductionDeclarationRequestDto dto) {

    ProductionDeclaration entity = repository.findById(id)
            .orElseThrow(() -> new RuntimeException("Record not found"));

    // ===== HEADER =====
    entity.setPlantType(dto.getPlantType());
    entity.setProductionUnit(dto.getProductionUnit());
    entity.setCastingDate(CommonUtils.convertStringToDateObject(dto.getCastingDate()));
    entity.setVendorCode(dto.getVendorCode());
    entity.setPlantId(dto.getPlantId());
    entity.setShift(dto.getShift());
    entity.setBatchNumber(dto.getBatchNumber());
    entity.setMixDesignReference(dto.getMixDesignReference());
    entity.setLbcTime(CommonUtils.convertStringToTimeObject(dto.getLbcTime()));
    entity.setTotalCastedSleepers(dto.getTotalCastedSleepers());
    entity.setTotalSleeperTypes(dto.getTotalSleeperTypes());
    entity.setTotalRft(dto.getTotalRft());
    entity.setRemarks(dto.getRemarks());
    entity.setUpdatedBy(dto.getUpdatedBy());
    entity.setUpdatedDate(LocalDateTime.now());


    entity.getChambers().clear();
    entity.getGangs().clear();

    // ===== REBUILD CHAMBERS =====
    if (dto.getChambers() != null) {

        for (ProductionStressChamberRequestDto chamberDto : dto.getChambers()) {

            ProductionStressChamber chamber = new ProductionStressChamber();
            chamber.setChamberNo(chamberDto.getChamberNo());
            chamber.setDeclaration(entity);

            List<ProductionBenchGroup> benchList = new ArrayList<>();

            if (chamberDto.getBenchGroups() != null) {

                for (ProductionBenchGroupRequestDto benchDto : chamberDto.getBenchGroups()) {

                    ProductionBenchGroup bench = new ProductionBenchGroup();
                    bench.setBenchNo(benchDto.getBenchNo());
                    bench.setSleeperType(benchDto.getSleeperType());
                    bench.setMouldPerBench(benchDto.getMouldPerBench());
                    bench.setRft(benchDto.getRft());
                    bench.setChamber(chamber);

                    List<ProductionSleeper> sleepers = new ArrayList<>();

                    if (benchDto.getSleepers() != null) {
                        for (String sleeperNo : benchDto.getSleepers()) {

                            ProductionSleeper sleeper = new ProductionSleeper();
                            sleeper.setSleeperNo(sleeperNo);
                            sleeper.setBenchGroup(bench);

                            sleepers.add(sleeper);
                        }
                    }

                    bench.setSleepers(sleepers);
                    benchList.add(bench);
                }
            }

            chamber.setBenchGroups(benchList);
            entity.getChambers().add(chamber);
        }
    }

    // ===== REBUILD GANGS =====
    if (dto.getGangs() != null) {

        for (ProductionLongLineGangRequestDto gangDto : dto.getGangs()) {

            ProductionLongLineGang gang = new ProductionLongLineGang();

            gang.setMode(gangDto.getMode());
            gang.setGangFrom(gangDto.getGangFrom());
            gang.setGangTo(gangDto.getGangTo());
            gang.setGangNo(gangDto.getGangNo());
            gang.setSleeperType(gangDto.getSleeperType());
            gang.setMouldsPerGang(gangDto.getMouldsPerGang());
            if (gangDto.getLbcTime() != null && !gangDto.getLbcTime().isEmpty()) {
                gang.setLbcTime(CommonUtils.convertStringToTimeObject(gangDto.getLbcTime()));
            }
            gang.setDeclaration(entity);

            List<ProductionSleeper> sleepers = new ArrayList<>();

            if (gangDto.getSleepers() != null) {
                for (String sleeperNo : gangDto.getSleepers()) {

                    ProductionSleeper sleeper = new ProductionSleeper();
                    sleeper.setSleeperNo(sleeperNo);
                    sleeper.setGang(gang);

                    sleepers.add(sleeper);
                }
            }

            gang.setSleepers(sleepers);
            entity.getGangs().add(gang);
        }
    }

    repository.save(entity); invalidateSleeperTypeCache();

    return getById(entity.getId());
}*/

    @Override
    @Transactional
    public ProductionDeclarationResponseDto update(Long id, ProductionDeclarationRequestDto dto) {

        ProductionDeclaration entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Record not found"));

        // Final IC batch lock: checked on the stored batch before anything is changed
        productionBatchIcLockService.assertEditable(entity);

        // ===== HEADER =====
        entity.setPlantType(dto.getPlantType());
        entity.setProductionUnit(dto.getProductionUnit());
        entity.setCastingDate(CommonUtils.convertStringToDateObject(dto.getCastingDate()));
        entity.setVendorCode(dto.getVendorCode());
        entity.setPlantId(dto.getPlantId());
        entity.setShift(dto.getShift());
        entity.setBatchNumber(dto.getBatchNumber());
        entity.setMixDesignReference(dto.getMixDesignReference());
        entity.setLbcTime(CommonUtils.convertStringToTimeObject(dto.getLbcTime()));
        entity.setPoNo(dto.getPoNo());
        entity.setTotalCastedSleepers(dto.getTotalCastedSleepers());
        entity.setTotalSleeperTypes(dto.getTotalSleeperTypes());
        entity.setTotalRft(dto.getTotalRft());
        entity.setRemarks(dto.getRemarks());
        entity.setUpdatedBy(dto.getUpdatedBy());
        entity.setUpdatedDate(LocalDateTime.now());

        // =========================================================
        // 🔥 CHAMBER MERGE
        // =========================================================

        Map<Long, ProductionStressChamber> chamberMap =
                entity.getChambers().stream()
                        .collect(Collectors.toMap(ProductionStressChamber::getId, c -> c));

        List<ProductionStressChamber> finalChambers = new ArrayList<>();

        for (ProductionStressChamberRequestDto chamberDto : dto.getChambers()) {

            ProductionStressChamber chamber;

            if (chamberDto.getId() != null && chamberMap.containsKey(chamberDto.getId())) {
                chamber = chamberMap.get(chamberDto.getId());
                chamberMap.remove(chamberDto.getId());
            } else {
                chamber = new ProductionStressChamber();
                chamber.setDeclaration(entity);
            }

            chamber.setChamberNo(chamberDto.getChamberNo());
            if (chamberDto.getLbcTime() != null && !chamberDto.getLbcTime().isEmpty()) {
                chamber.setLbcTime(CommonUtils.convertStringToTimeObject(chamberDto.getLbcTime()));
            }

            // ================= BENCH =================

            Map<Long, ProductionBenchGroup> benchMap =
                    chamber.getBenchGroups() == null ? new HashMap<>() :
                            chamber.getBenchGroups().stream()
                                    .collect(Collectors.toMap(ProductionBenchGroup::getId, b -> b));

            List<ProductionBenchGroup> finalBenches = new ArrayList<>();

            for (ProductionBenchGroupRequestDto benchDto : chamberDto.getBenchGroups()) {

                ProductionBenchGroup bench;

                if (benchDto.getId() != null && benchMap.containsKey(benchDto.getId())) {
                    bench = benchMap.get(benchDto.getId());
                    benchMap.remove(benchDto.getId());
                } else {
                    bench = new ProductionBenchGroup();
                    bench.setChamber(chamber);
                }

                bench.setBenchNo(benchDto.getBenchNo());
                bench.setSleeperType(benchDto.getSleeperType());
                bench.setMouldPerBench(benchDto.getMouldPerBench());
                bench.setRft(benchDto.getRft());
                bench.setSleeperCategory(benchDto.getSleeperCategory());
                bench.setTotalSleepers(benchDto.getTotalSleepers());

                // ================= SLEEPERS =================

                Map<Long, ProductionSleeper> sleeperMap =
                        bench.getSleepers() == null ? new HashMap<>() :
                                bench.getSleepers().stream()
                                        .collect(Collectors.toMap(ProductionSleeper::getId, s -> s));

                List<ProductionSleeper> finalSleepers = new ArrayList<>();

                for (ProductionSleeperResponseDto sDto : resolveSleeperDtos(benchDto.getSleeperList(), benchDto.getSleepers())) {

                    ProductionSleeper sleeper;

                    if (sDto.getId() != null && sleeperMap.containsKey(sDto.getId())) {
                        sleeper = sleeperMap.get(sDto.getId());
                        sleeperMap.remove(sDto.getId());
                    } else {
                        sleeper = new ProductionSleeper();
                        sleeper.setBenchGroup(bench);
                    }

                    sleeper.setSleeperNo(sDto.getSleeperNo());
                    sleeper.setSleeperType(benchDto.getSleeperType());

                    finalSleepers.add(sleeper);
                }

                // remove deleted sleepers
                sleeperMap.values().forEach(s -> bench.getSleepers().remove(s));

                // 🔥 IMPORTANT (do NOT replace list)
                if (bench.getSleepers() == null) bench.setSleepers(new ArrayList<>());
                bench.getSleepers().clear();
                bench.getSleepers().addAll(finalSleepers);

                finalBenches.add(bench);
            }

            // remove deleted benches
            benchMap.values().forEach(b -> chamber.getBenchGroups().remove(b));

            if (chamber.getBenchGroups() == null) chamber.setBenchGroups(new ArrayList<>());
            chamber.getBenchGroups().clear();
            chamber.getBenchGroups().addAll(finalBenches);

            finalChambers.add(chamber);
        }

        // remove deleted chambers
        chamberMap.values().forEach(c -> entity.getChambers().remove(c));

        entity.getChambers().clear();
        entity.getChambers().addAll(finalChambers);

        // =========================================================
        // 🔥 GANG MERGE
        // =========================================================

        Map<Long, ProductionLongLineGang> gangMap =
                entity.getGangs().stream()
                        .collect(Collectors.toMap(ProductionLongLineGang::getId, g -> g));

        List<ProductionLongLineGang> finalGangs = new ArrayList<>();

        for (ProductionLongLineGangRequestDto gangDto : dto.getGangs()) {

            ProductionLongLineGang gang;

            if (gangDto.getId() != null && gangMap.containsKey(gangDto.getId())) {
                gang = gangMap.get(gangDto.getId());
                gangMap.remove(gangDto.getId());
            } else {
                gang = new ProductionLongLineGang();
                gang.setDeclaration(entity);
            }

            gang.setMode(gangDto.getMode());
            gang.setGangFrom(gangDto.getGangFrom());
            gang.setGangTo(gangDto.getGangTo());
            gang.setGangNo(gangDto.getGangNo());
            gang.setSleeperType(gangDto.getSleeperType());
            gang.setMouldsPerGang(gangDto.getMouldsPerGang());
            gang.setSleeperCategory(gangDto.getSleeperCategory());
            gang.setTotalSleepers(gangDto.getTotalSleepers());
            gang.setRft(gangDto.getRft());
            if (gangDto.getLbcTime() != null && !gangDto.getLbcTime().isEmpty()) {
                gang.setLbcTime(CommonUtils.convertStringToTimeObject(gangDto.getLbcTime()));
            }

            // ================= SLEEPERS =================

            Map<Long, ProductionSleeper> sleeperMap =
                    gang.getSleepers() == null ? new HashMap<>() :
                            gang.getSleepers().stream()
                                    .collect(Collectors.toMap(ProductionSleeper::getId, s -> s));

            List<ProductionSleeper> finalSleepers = new ArrayList<>();

            for (ProductionSleeperResponseDto sDto : resolveSleeperDtos(gangDto.getSleeperList(), gangDto.getSleepers())) {

                ProductionSleeper sleeper;

                if (sDto.getId() != null && sleeperMap.containsKey(sDto.getId())) {
                    sleeper = sleeperMap.get(sDto.getId());
                    sleeperMap.remove(sDto.getId());
                } else {
                    sleeper = new ProductionSleeper();
                    sleeper.setGang(gang);
                }

                sleeper.setSleeperNo(sDto.getSleeperNo());
                sleeper.setSleeperType(gangDto.getSleeperType());

                finalSleepers.add(sleeper);
            }

            sleeperMap.values().forEach(s -> gang.getSleepers().remove(s));

            if (gang.getSleepers() == null) gang.setSleepers(new ArrayList<>());
            gang.getSleepers().clear();
            gang.getSleepers().addAll(finalSleepers);

            finalGangs.add(gang);
        }

        gangMap.values().forEach(g -> entity.getGangs().remove(g));

        entity.getGangs().clear();
        entity.getGangs().addAll(finalGangs);

        repository.save(entity); invalidateSleeperTypeCache();

        return getById(entity.getId());
    }

    /**
     * Keeps all entries from sleeperList (with their existing DB IDs) and appends any sleeper number
     * present in sleepers[] that sleeperList missed (e.g. from older clients that dropped new/renamed sleepers).
     */
    private List<ProductionSleeperResponseDto> resolveSleeperDtos(
            List<ProductionSleeperResponseDto> sleeperList,
            List<String> sleepers) {
        List<ProductionSleeperResponseDto> resolved = new ArrayList<>();
        Map<String, Integer> existingCounts = new HashMap<>();

        if (sleeperList != null) {
            for (ProductionSleeperResponseDto sDto : sleeperList) {
                if (sDto == null) continue;
                resolved.add(sDto);
                if (sDto.getSleeperNo() != null) {
                    existingCounts.merge(sDto.getSleeperNo(), 1, Integer::sum);
                }
            }
        }

        if (sleepers != null) {
            for (String sleeperNo : sleepers) {
                if (sleeperNo == null || sleeperNo.isBlank()) continue;
                int remaining = existingCounts.getOrDefault(sleeperNo, 0);
                if (remaining > 0) {
                    existingCounts.put(sleeperNo, remaining - 1);
                } else {
                    ProductionSleeperResponseDto added = new ProductionSleeperResponseDto();
                    added.setSleeperNo(sleeperNo);
                    resolved.add(added);
                }
            }
        }

        return resolved;
    }
    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public ProductionDeclarationResponseDto getById(Long id) {

        ProductionDeclaration entity = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Record not found"));

        ProductionDeclarationResponseDto response = new ProductionDeclarationResponseDto();

        response.setId(entity.getId());
        response.setPlantType(entity.getPlantType());
        response.setProductionUnit(entity.getProductionUnit());
        response.setCastingDate(CommonUtils.convertDateToString(entity.getCastingDate()));
        response.setShift(entity.getShift());
        response.setBatchNumber(entity.getBatchNumber());
        response.setMixDesignReference(entity.getMixDesignReference());
        response.setLbcTime(entity.getLbcTime());
        response.setPoNo(entity.getPoNo());

        response.setVendorCode(entity.getVendorCode());
        response.setPlantId(entity.getPlantId());

        response.setTotalCastedSleepers(entity.getTotalCastedSleepers());
        response.setTotalSleeperTypes(entity.getTotalSleeperTypes());
        response.setTotalRft(entity.getTotalRft());

        response.setRemarks(entity.getRemarks());

        response.setCreatedBy(entity.getCreatedBy());
        response.setCreatedDate(entity.getCreatedDate());
        response.setUpdatedBy(entity.getUpdatedBy());
        response.setUpdatedDate(entity.getUpdatedDate());

        String status = sleeperWorkflowRepository
                .findLatestStatusByRequestIdAndModuleId(String.valueOf(entity.getId()), 11L)
                .orElse("NOT_STARTED");
        if (status != null) {
            response.setStatus(status);
        }

        // Final IC batch lock state (used by the IE screen to hide Unlock)
        Optional<String> issuedIcCallNo = productionBatchIcLockService.findIssuedIcCallNo(entity);
        response.setLockedByIc(issuedIcCallNo.isPresent());
        response.setLockedByIcCallNo(issuedIcCallNo.orElse(null));

        applyLotStatus(response, entity);

        // ================= STRESS BENCH =================

        if (entity.getChambers() != null) {

            List<ProductionStressChamberResponseDto> chamberList = new ArrayList<>();

            for (ProductionStressChamber chamber : entity.getChambers()) {

                ProductionStressChamberResponseDto chamberDto = new ProductionStressChamberResponseDto();

                chamberDto.setId(chamber.getId());
                chamberDto.setChamberNo(chamber.getChamberNo());
                chamberDto.setLbcTime(chamber.getLbcTime());

                List<ProductionBenchGroupResponseDto> benchList = new ArrayList<>();

                if (chamber.getBenchGroups() != null) {

                    for (ProductionBenchGroup bench : chamber.getBenchGroups()) {

                        ProductionBenchGroupResponseDto benchDto = new ProductionBenchGroupResponseDto();

                        benchDto.setId(bench.getId());
                        benchDto.setBenchNo(bench.getBenchNo());
                        benchDto.setSleeperType(bench.getSleeperType());
                        benchDto.setMouldPerBench(bench.getMouldPerBench());
                        benchDto.setRft(bench.getRft());
                        benchDto.setSleeperCategory(bench.getSleeperCategory());
                        benchDto.setTotalSleepers(bench.getTotalSleepers());

                       /* List<String> sleeperNumbers = new ArrayList<>();

                        if (bench.getSleepers() != null) {

                            for (ProductionSleeper sleeper : bench.getSleepers()) {

                                sleeperNumbers.add(sleeper.getSleeperNo());
                            }
                        }

                        benchDto.setSleepers(sleeperNumbers);*/
                        List<ProductionSleeperResponseDto> sleeperList = new ArrayList<>();

                        for (ProductionSleeper sleeper : bench.getSleepers()) {

                            ProductionSleeperResponseDto sDto = new ProductionSleeperResponseDto();
                            sDto.setId(sleeper.getId());
                            sDto.setSleeperNo(sleeper.getSleeperNo());

                            sleeperList.add(sDto);
                        }

                        benchDto.setSleeperList(sleeperList);

                        benchList.add(benchDto);
                    }
                }

                chamberDto.setBenchGroups(benchList);

                chamberList.add(chamberDto);
            }

            response.setChambers(chamberList);
        }

        // ================= LONG LINE =================

            if (entity.getGangs() != null) {

                List<ProductionLongLineGangResponseDto> gangList = new ArrayList<>();

                for (ProductionLongLineGang gang : entity.getGangs()) {

                    ProductionLongLineGangResponseDto gangDto = new ProductionLongLineGangResponseDto();

                    gangDto.setId(gang.getId());
                    gangDto.setMode(gang.getMode());
                    gangDto.setGangFrom(gang.getGangFrom());
                    gangDto.setGangTo(gang.getGangTo());
                    gangDto.setGangNo(gang.getGangNo());
                    gangDto.setSleeperType(gang.getSleeperType());
                    gangDto.setMouldsPerGang(gang.getMouldsPerGang());
                    gangDto.setSleeperCategory(gang.getSleeperCategory());
                    gangDto.setTotalSleepers(gang.getTotalSleepers());
                    gangDto.setRft(gang.getRft());
                    gangDto.setLbcTime(gang.getLbcTime());


                  /*  List<String> sleeperNumbers = new ArrayList<>();

                    if (gang.getSleepers() != null) {

                        for (ProductionSleeper sleeper : gang.getSleepers()) {
                            sleeperNumbers.add(sleeper.getSleeperNo());
                        }
                    }

                   */

                    List<ProductionSleeperResponseDto> sleeperList = new ArrayList<>();

                    for (ProductionSleeper sleeper : gang.getSleepers()) {

                        ProductionSleeperResponseDto sDto = new ProductionSleeperResponseDto();
                        sDto.setId(sleeper.getId());
                        sDto.setSleeperNo(sleeper.getSleeperNo());

                        sleeperList.add(sDto);
                    }

                    gangDto.setSleeperList(sleeperList);
                  //  gangDto.setSleepers(sleeperNumbers);

                    gangList.add(gangDto);
                }

                response.setGangs(gangList);
            }


        return response;
    }

    @Override
    public void delete(Long id) {
        ProductionDeclaration entity = repository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                AppConstant.ERROR_TYPE_VALIDATION,
                                "Production not found")));

        // Final IC batch lock: a batch covered by an issued Final IC cannot be deleted
        productionBatchIcLockService.assertEditable(entity);

        repository.deleteById(entity.getId()); invalidateSleeperTypeCache();
        Long moduleId = 11L;

        SleeperWorkflowTransaction lastWorkflow =
                sleeperWorkflowRepository
                        .findTopByModuleIdAndRequestIdOrderByWorkflowTransitionIdDesc(
                                moduleId,
                                String.valueOf(entity.getId())
                        );

        SleeperWorkflowTransaction newWorkflow = new SleeperWorkflowTransaction();

        newWorkflow.setModuleId(moduleId);
        newWorkflow.setRequestId(String.valueOf(entity.getId()));

        newWorkflow.setAction("DELETE");
        newWorkflow.setStatus("DELETED");

        if (lastWorkflow != null) {
            newWorkflow.setWorkflowId(lastWorkflow.getWorkflowId());
            newWorkflow.setCurrentRole(lastWorkflow.getCurrentRole());
            newWorkflow.setNextRole(null);
            newWorkflow.setAssignedToUser(lastWorkflow.getAssignedToUser());
        }

        newWorkflow.setModifiedBy(Long.valueOf(entity.getCreatedBy()));
        newWorkflow.setCreatedDate(LocalDateTime.now());

        sleeperWorkflowRepository.save(newWorkflow);
    }

//    @Override
//    public List<ProductionDeclarationResponseDto> getAll() {
//
//        List<ProductionDeclarationResponseDto> list = new ArrayList<>();
//
//        for (ProductionDeclaration entity : repository.findAll()) {
//
//            list.add(getById(entity.getId()));
//        }
//
//        return list;
//    }
//@Override
//public List<ProductionDeclarationResponseDto> getAll() {
//
//    return repository.findAll()
//            .stream()
//            .map(this::mapToResponse)
//            .toList();
//}
    // ── Sleeper-type map cache ──────────────────────────────────────────────
    // findStressDeclarationSleeperTypes() reads every bench group (~640K rows) and was being
    // run by every list request in parallel (24 concurrent copies seen in prod, 7+ min each).
    // Cache it for a few minutes and let only ONE request rebuild it at a time; the cache is
    // cleared whenever a declaration is saved or deleted so new sleeper types show at once.
    private static final long SLEEPER_TYPE_CACHE_TTL_MS = 5 * 60 * 1000L;
    private volatile Map<Long, String> sleeperTypeCache;
    private volatile long sleeperTypeCacheLoadedAt;
    private final Object sleeperTypeCacheLock = new Object();

    private void invalidateSleeperTypeCache() {
        sleeperTypeCache = null;
        // Clear again once the save commits, so a request that reloaded the map between the save and
        // the commit (and so cached the old data) can't keep serving it for the full TTL.
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            sleeperTypeCache = null;
                        }
                    });
        }
    }

    private Map<Long, String> buildSleeperTypeMap() {
        Map<Long, String> cached = sleeperTypeCache;
        if (cached != null && System.currentTimeMillis() - sleeperTypeCacheLoadedAt < SLEEPER_TYPE_CACHE_TTL_MS) {
            return cached;
        }
        synchronized (sleeperTypeCacheLock) {
            cached = sleeperTypeCache;
            if (cached != null && System.currentTimeMillis() - sleeperTypeCacheLoadedAt < SLEEPER_TYPE_CACHE_TTL_MS) {
                return cached; // another request rebuilt it while we waited
            }
            Map<Long, String> fresh = Collections.unmodifiableMap(loadSleeperTypeMap());
            sleeperTypeCache = fresh;
            sleeperTypeCacheLoadedAt = System.currentTimeMillis();
            return fresh;
        }
    }

    private Map<Long, String> loadSleeperTypeMap() {
        return mergeSleeperTypes(repository.findStressDeclarationSleeperTypes(), repository.findLongLineDeclarationSleeperTypes());
    }

    private static final int IN_CHUNK = 1000;

    /**
     * Sleeper type per declaration, only for the declarations being listed (same rules as the full map, so the
     * listed rows get the same type). Avoids reading every bench group of every declaration for one page.
     */
    private Map<Long, String> sleeperTypeMapFor(java.util.Collection<ProductionDeclaration> entities) {
        List<Long> ids = entities.stream().map(ProductionDeclaration::getId).filter(java.util.Objects::nonNull).distinct().toList();
        List<Object[]> stress = new java.util.ArrayList<>();
        List<Object[]> longLine = new java.util.ArrayList<>();
        for (int i = 0; i < ids.size(); i += IN_CHUNK) {
            List<Long> chunk = ids.subList(i, Math.min(i + IN_CHUNK, ids.size()));
            stress.addAll(repository.findStressDeclarationSleeperTypesFor(chunk));
            longLine.addAll(repository.findLongLineDeclarationSleeperTypesFor(chunk));
        }
        return mergeSleeperTypes(stress, longLine);
    }

    /** Latest production-declaration workflow status (module 11) of the listed declarations only, keyed by id. */
    private Map<String, String> statusMapFor(java.util.Collection<ProductionDeclaration> entities) {
        List<String> ids = entities.stream().map(ProductionDeclaration::getId).filter(java.util.Objects::nonNull)
                .map(String::valueOf).distinct().toList();
        Map<String, String> statusMap = new HashMap<>();
        for (int i = 0; i < ids.size(); i += IN_CHUNK) {
            for (Object[] row : sleeperWorkflowRepository.findLatestStatusesFor(11L, ids.subList(i, Math.min(i + IN_CHUNK, ids.size())))) {
                statusMap.putIfAbsent(String.valueOf(row[0]), String.valueOf(row[1]));
            }
        }
        return statusMap;
    }

    // Bench-group (stress) types first, then long-line; a non-grade type (not "M-55…") replaces a grade-only one
    private static Map<Long, String> mergeSleeperTypes(List<Object[]> stressTypes, List<Object[]> longLineTypes) {
        Map<Long, String> sleeperTypeMap = new HashMap<>();
        addSleeperTypes(sleeperTypeMap, stressTypes);
        addSleeperTypes(sleeperTypeMap, longLineTypes);
        return sleeperTypeMap;
    }

    private static void addSleeperTypes(Map<Long, String> sleeperTypeMap, List<Object[]> rows) {
        if (rows == null) return;
        for (Object[] row : rows) {
            if (row == null || row.length < 2 || row[0] == null || row[1] == null) continue;
            Long id = ((Number) row[0]).longValue();
            String type = row[1].toString().trim();
            if (type.isEmpty()) continue;
            boolean isGrade = type.matches("^(?i)M\\s*-?\\s*\\d+.*");
            if (!sleeperTypeMap.containsKey(id) || (!isGrade && sleeperTypeMap.get(id).matches("^(?i)M\\s*-?\\s*\\d+.*"))) {
                sleeperTypeMap.put(id, type);
            }
        }
    }

    @Override
    public List<ProductionDeclarationResponseDto> getAll() {

        List<ProductionDeclaration> entities = repository.findAll();
        if (entities.isEmpty()) {
            return Collections.emptyList();
        }

        Map<String, String> statusMap = sleeperWorkflowRepository
                .findAllLatestStatuses(11L)
                .stream()
                .collect(Collectors.toMap(
                        obj -> String.valueOf(obj[0]),
                        obj -> String.valueOf(obj[1]),
                        (a, b) -> a
                ));

        Map<Long, String> sleeperTypeMap = buildSleeperTypeMap();

        return entities.stream()
                .map(entity -> mapToResponse(entity, statusMap, sleeperTypeMap))
                .toList();
    }

    @Override
    public List<ProductionDeclarationResponseDto> getAllLite(String plantId, Integer days) {
        return getAllLite(plantId, days, null, null);
    }

    // An explicit casting-date range (from/to) takes precedence over the last-N-days window
    @Override
    public List<ProductionDeclarationResponseDto> getAllLite(String plantId, Integer days,
            LocalDate from, LocalDate to) {

        String normPlant = null;
        if (plantId != null && !plantId.trim().isEmpty()) {
            normPlant = plantId.replace(":", "").replaceAll("\\s+", "").toLowerCase();
        }
        LocalDate fromDate = from != null ? from
                : (days != null && days > 0 && to == null) ? LocalDate.now().minusDays(days) : null;

        List<ProductionDeclaration> entities = repository.findForList(normPlant, fromDate, to);
        if (entities.isEmpty()) {
            return Collections.emptyList();
        }

        // Statuses and sleeper types of the listed declarations only (not of every declaration)
        Map<String, String> statusMap = statusMapFor(entities);
        Map<Long, String> sleeperTypeMap = sleeperTypeMapFor(entities);

        return entities.stream()
                .map(entity -> mapToResponse(entity, statusMap, sleeperTypeMap))
                .toList();
    }

    @Override
    public com.sarthi.Sleeper.dto.PagedResponse<ProductionDeclarationResponseDto> getPage(
            String plantId, Integer days, Integer page, Integer size) {

        String normPlant = null;
        if (plantId != null && !plantId.trim().isEmpty()) {
            normPlant = plantId.replace(":", "").replaceAll("\\s+", "").toLowerCase();
        }
        LocalDate fromDate = (days != null && days > 0) ? LocalDate.now().minusDays(days) : null;
        int p = com.sarthi.Sleeper.dto.PagedResponse.clampPage(page);
        int sz = com.sarthi.Sleeper.dto.PagedResponse.clampSize(size);

        org.springframework.data.domain.Page<ProductionDeclaration> result = repository
                .findPageForList(normPlant, fromDate, org.springframework.data.domain.PageRequest.of(p, sz));

        if (result.isEmpty()) {
            return new com.sarthi.Sleeper.dto.PagedResponse<>(
                    Collections.emptyList(), p, sz, result.getTotalElements());
        }

        // Statuses and sleeper types of this page only
        Map<String, String> statusMap = statusMapFor(result.getContent());
        Map<Long, String> sleeperTypeMap = sleeperTypeMapFor(result.getContent());

        List<ProductionDeclarationResponseDto> content = result.getContent().stream()
                .map(entity -> mapToResponse(entity, statusMap, sleeperTypeMap))
                .toList();

        return new com.sarthi.Sleeper.dto.PagedResponse<>(content, p, sz, result.getTotalElements());
    }

    /** Lot rejection (water cube test failed → batch returned to vendor), shown to the IE and the vendor. */
    private void applyLotStatus(ProductionDeclarationResponseDto response, ProductionDeclaration entity) {
        boolean rejected = entity.getLotStatus() == com.sarthi.Sleeper.entity.ProductionDeclaration.LotStatus.REJECTED;
        response.setLotRejected(rejected);
        response.setLotRejectionReason(rejected ? entity.getLotRejectionReason() : null);
        response.setLotRejectedAt(rejected ? entity.getLotRejectedAt() : null);
    }

    private ProductionDeclarationResponseDto mapToResponse(
            ProductionDeclaration entity,
            Map<String, String> statusMap,
            Map<Long, String> sleeperTypeMap) {

        ProductionDeclarationResponseDto response = new ProductionDeclarationResponseDto();

        response.setId(entity.getId());
        response.setPlantType(entity.getPlantType());
        response.setProductionUnit(entity.getProductionUnit());
        response.setCastingDate(CommonUtils.convertDateToString(entity.getCastingDate()));
        response.setShift(entity.getShift());
        response.setBatchNumber(entity.getBatchNumber());
        response.setMixDesignReference(entity.getMixDesignReference());
        response.setLbcTime(entity.getLbcTime());
        response.setPoNo(entity.getPoNo());
        response.setVendorCode(entity.getVendorCode());
        response.setPlantId(entity.getPlantId());
        response.setTotalCastedSleepers(entity.getTotalCastedSleepers());
        response.setTotalSleeperTypes(entity.getTotalSleeperTypes());
        response.setTotalRft(entity.getTotalRft());
        response.setRemarks(entity.getRemarks());
        response.setCreatedBy(entity.getCreatedBy());
        response.setCreatedDate(entity.getCreatedDate());
        response.setUpdatedBy(entity.getUpdatedBy());
        response.setUpdatedDate(entity.getUpdatedDate());

        String status = statusMap.getOrDefault(String.valueOf(entity.getId()), "NOT_STARTED");
        response.setStatus(status);

        String sleeperDrawing = sleeperTypeMap != null ? sleeperTypeMap.get(entity.getId()) : null;
        response.setSleeperType(sleeperDrawing);
        response.setDrawingNo(sleeperDrawing);

        applyLotStatus(response, entity);

        return response;
    }


    @Override
    public List<ProductionDeclarationResponseDto> getAllWithWaterCubeStatus() {

        List<ProductionDeclaration> entities = repository.findAll();
        if (entities.isEmpty()) {
            return Collections.emptyList();
        }

        // Existing status map
        Map<String, String> statusMap = sleeperWorkflowRepository
                .findAllLatestStatuses(11L)
                .stream()
                .collect(Collectors.toMap(
                        obj -> String.valueOf(obj[0]),
                        obj -> String.valueOf(obj[1]),
                        (a, b) -> a
                ));

        // Map water cube strength tests by productionDeclarationId
        Map<Long, com.sarthi.Sleeper.entity.FinalInspection.WaterCubeStrengthTest> waterCubeTestByProdIdMap = new java.util.HashMap<>();

        for (com.sarthi.Sleeper.entity.FinalInspection.WaterCubeStrengthTest t : waterCubeStrengthTestRepository.findAll()) {
            if (t.getWaterCubeSampleDeclaration() != null && t.getWaterCubeSampleDeclaration().getProductionDeclarationId() != null) {
                waterCubeTestByProdIdMap.put(t.getWaterCubeSampleDeclaration().getProductionDeclarationId(), t);
            }
        }

        Map<Long, String> sleeperTypeMap = buildSleeperTypeMap();

        return entities.stream()
                .map(entity -> mapToResponseWithWaterCube(entity, statusMap, waterCubeTestByProdIdMap, sleeperTypeMap))
                .toList();
    }

    @Override
    public List<ProductionDeclarationResponseDto> getAllWithWaterCubeStatusLite(String plantId, Integer days) {
        return getAllWithWaterCubeStatusLite(plantId, days, null, null);
    }

    // An explicit casting-date range (from/to) takes precedence over the last-N-days window
    @Override
    public List<ProductionDeclarationResponseDto> getAllWithWaterCubeStatusLite(String plantId, Integer days,
            LocalDate from, LocalDate to) {

        String normPlant = null;
        if (plantId != null && !plantId.trim().isEmpty()) {
            normPlant = plantId.replace(":", "").replaceAll("\\s+", "").toLowerCase();
        }
        LocalDate fromDate = from != null ? from
                : (days != null && days > 0 && to == null) ? LocalDate.now().minusDays(days) : null;

        List<ProductionDeclaration> entities = repository.findForList(normPlant, fromDate, to);
        if (entities.isEmpty()) {
            return Collections.emptyList();
        }

        // Statuses of the listed declarations only
        Map<String, String> statusMap = statusMapFor(entities);

        // productionDeclarationId -> its water cube conditions (a later test overrides an earlier one)
        Map<Long, WaterCubeStrengthTestRepository.WaterCubeConditionView> conditionByProdId = new java.util.HashMap<>();
        for (WaterCubeStrengthTestRepository.WaterCubeConditionView v : waterCubeStrengthTestRepository.findConditionViews()) {
            conditionByProdId.put(v.getProductionDeclarationId(), v);
        }

        Map<Long, String> sleeperTypeMap = sleeperTypeMapFor(entities);

        return entities.stream()
                .map(entity -> {
                    ProductionDeclarationResponseDto response = mapToResponse(entity, statusMap, sleeperTypeMap);
                    WaterCubeStrengthTestRepository.WaterCubeConditionView wc = conditionByProdId.get(entity.getId());
                    if (wc != null) {
                        boolean cond2 = Boolean.TRUE.equals(wc.getCondition2());
                        response.setWaterCubeTestStatus(true);
                        response.setCondition2(cond2);
                        response.setMrSamplesRequired(wc.getMrSamplesRequired() != null ? wc.getMrSamplesRequired() : (cond2 ? 2 : 1));
                    } else {
                        response.setWaterCubeTestStatus(false);
                        response.setCondition2(false);
                        response.setMrSamplesRequired(1);
                    }
                    return response;
                })
                .toList();
    }

    private String normalizeKey(String plantId, String batchNumber) {
        String p = (plantId != null) ? plantId.replace(":", "").replaceAll("\\s+", "").trim().toLowerCase() : "";
        String b = (batchNumber != null) ? batchNumber.trim().toLowerCase() : "";
        return p + "_" + b;
    }

    private ProductionDeclarationResponseDto mapToResponseWithWaterCube(
            ProductionDeclaration entity,
            Map<String, String> statusMap,
            Map<Long, com.sarthi.Sleeper.entity.FinalInspection.WaterCubeStrengthTest> waterCubeTestByProdIdMap,
            Map<Long, String> sleeperTypeMap) {

        ProductionDeclarationResponseDto response = new ProductionDeclarationResponseDto();

        response.setId(entity.getId());
        response.setPlantType(entity.getPlantType());
        response.setProductionUnit(entity.getProductionUnit());
        response.setCastingDate(CommonUtils.convertDateToString(entity.getCastingDate()));
        response.setShift(entity.getShift());
        response.setBatchNumber(entity.getBatchNumber());
        response.setMixDesignReference(entity.getMixDesignReference());
        response.setLbcTime(entity.getLbcTime());
        response.setPoNo(entity.getPoNo());
        response.setVendorCode(entity.getVendorCode());
        response.setPlantId(entity.getPlantId());
        response.setTotalCastedSleepers(entity.getTotalCastedSleepers());
        response.setTotalSleeperTypes(entity.getTotalSleeperTypes());
        response.setTotalRft(entity.getTotalRft());
        response.setRemarks(entity.getRemarks());
        response.setCreatedBy(entity.getCreatedBy());
        response.setCreatedDate(entity.getCreatedDate());
        response.setUpdatedBy(entity.getUpdatedBy());
        response.setUpdatedDate(entity.getUpdatedDate());

        String status = statusMap.getOrDefault(String.valueOf(entity.getId()), "NOT_STARTED");
        response.setStatus(status);

        String sleeperDrawing = sleeperTypeMap != null ? sleeperTypeMap.get(entity.getId()) : null;
        response.setSleeperType(sleeperDrawing);
        response.setDrawingNo(sleeperDrawing);

        com.sarthi.Sleeper.entity.FinalInspection.WaterCubeStrengthTest wcTest = waterCubeTestByProdIdMap.get(entity.getId());
        if (wcTest != null) {
            response.setWaterCubeTestStatus(true);
            response.setCondition2(Boolean.TRUE.equals(wcTest.getCondition2()));
            response.setMrSamplesRequired(wcTest.getMrSamplesRequired() != null ? wcTest.getMrSamplesRequired() : (Boolean.TRUE.equals(wcTest.getCondition2()) ? 2 : 1));
        } else {
            response.setWaterCubeTestStatus(false);
            response.setCondition2(false);
            response.setMrSamplesRequired(1);
        }

        applyLotStatus(response, entity);

        return response;
    }
   /* private ProductionDeclarationResponseDto mapToResponse(ProductionDeclaration entity) {

        ProductionDeclarationResponseDto response = new ProductionDeclarationResponseDto();

        response.setId(entity.getId());
        response.setPlantType(entity.getPlantType());
        response.setProductionUnit(entity.getProductionUnit());
        response.setCastingDate(CommonUtils.convertDateToString(entity.getCastingDate()));
        response.setShift(entity.getShift());
        response.setBatchNumber(entity.getBatchNumber());
        response.setMixDesignReference(entity.getMixDesignReference());
        response.setLbcTime(entity.getLbcTime());
        response.setVendorCode(entity.getVendorCode());

        response.setPlantId(entity.getPlantId());

        response.setTotalCastedSleepers(entity.getTotalCastedSleepers());
        response.setTotalSleeperTypes(entity.getTotalSleeperTypes());
        response.setTotalRft(entity.getTotalRft());

        response.setRemarks(entity.getRemarks());

        response.setCreatedBy(entity.getCreatedBy());
        response.setCreatedDate(entity.getCreatedDate());
        response.setUpdatedBy(entity.getUpdatedBy());
        response.setUpdatedDate(entity.getUpdatedDate());


        String status = sleeperWorkflowRepository
                .findLatestStatusByRequestIdAndModuleId(String.valueOf(entity.getId()), 11L)
                .orElse("NOT_STARTED");

        response.setStatus(status);
/*
        // ================= STRESS BENCH =================
        if (entity.getChambers() != null) {

            List<ProductionStressChamberResponseDto> chamberList = entity.getChambers().stream().map(chamber -> {

                ProductionStressChamberResponseDto chamberDto = new ProductionStressChamberResponseDto();
                chamberDto.setId(chamber.getId());
                chamberDto.setChamberNo(chamber.getChamberNo());
                chamberDto.setLbcTime(chamber.getLbcTime());

                if (chamber.getBenchGroups() != null) {

                    List<ProductionBenchGroupResponseDto> benchList = chamber.getBenchGroups().stream().map(bench -> {

                        ProductionBenchGroupResponseDto benchDto = new ProductionBenchGroupResponseDto();

                        benchDto.setId(bench.getId());
                        benchDto.setBenchNo(bench.getBenchNo());
                        benchDto.setSleeperType(bench.getSleeperType());
                        benchDto.setMouldPerBench(bench.getMouldPerBench());
                        benchDto.setRft(bench.getRft());

                        if (bench.getSleepers() != null) {
                            benchDto.setSleepers(
                                    bench.getSleepers().stream()
                                            .map(ProductionSleeper::getSleeperNo)
                                            .toList()
                            );
                        }

                        return benchDto;

                    }).toList();

                    chamberDto.setBenchGroups(benchList);
                }

                return chamberDto;

            }).toList();

            response.setChambers(chamberList);
        }

        // ================= LONG LINE =================
        if (entity.getGangs() != null) {

            List<ProductionLongLineGangResponseDto> gangList = entity.getGangs().stream().map(gang -> {

                ProductionLongLineGangResponseDto gangDto = new ProductionLongLineGangResponseDto();

                gangDto.setId(gang.getId());
                gangDto.setMode(gang.getMode());
                gangDto.setGangFrom(gang.getGangFrom());
                gangDto.setGangTo(gang.getGangTo());
                gangDto.setGangNo(gang.getGangNo());
                gangDto.setSleeperType(gang.getSleeperType());
                gangDto.setMouldsPerGang(gang.getMouldsPerGang());

                return gangDto;

            }).toList();

            response.setGangs(gangList);
        }*/
/*
        return response;
    }*/

    @Override
    public Page<ProductionDeclarationResponseDto> getAllProductions(int page, int size) {


        Pageable pageable = PageRequest.of(page, size, Sort.by("id").descending());

        Page<ProductionDeclaration> entityPage = repository.findAll(pageable);

        List<ProductionDeclaration> entities = entityPage.getContent();

        // Statuses of this page only, in one query per 1000 ids
        Map<String, String> statusMap = statusMapFor(entities);

        //  Map to DTO
        List<ProductionDeclarationResponseDto> responseList = entities.stream()
                .map(entity -> mapToResp(entity, statusMap))
                .toList();

        //  Return paginated response
        return new PageImpl<>(responseList, pageable, entityPage.getTotalElements());
    }
    private ProductionDeclarationResponseDto mapToResp(
            ProductionDeclaration entity,
            Map<String, String> statusMap) {

        ProductionDeclarationResponseDto response = new ProductionDeclarationResponseDto();

        response.setId(entity.getId());
        response.setPlantType(entity.getPlantType());
        response.setProductionUnit(entity.getProductionUnit());
        response.setCastingDate(CommonUtils.convertDateToString(entity.getCastingDate()));
        response.setShift(entity.getShift());
        response.setBatchNumber(entity.getBatchNumber());
        response.setMixDesignReference(entity.getMixDesignReference());
        response.setLbcTime(entity.getLbcTime());
        response.setVendorCode(entity.getVendorCode());
        response.setPlantId(entity.getPlantId());
        response.setTotalCastedSleepers(entity.getTotalCastedSleepers());
        response.setTotalSleeperTypes(entity.getTotalSleeperTypes());
        response.setTotalRft(entity.getTotalRft());
        response.setRemarks(entity.getRemarks());
        response.setCreatedBy(entity.getCreatedBy());
        response.setCreatedDate(entity.getCreatedDate());
        response.setUpdatedBy(entity.getUpdatedBy());
        response.setUpdatedDate(entity.getUpdatedDate());

        // STATUS
        String status = statusMap.getOrDefault(String.valueOf(entity.getId()), "NOT_STARTED");
        response.setStatus(status);

        // STRESS BENCH
        if (entity.getChambers() != null) {
            response.setChambers(
                    entity.getChambers().stream().map(chamber -> {

                        ProductionStressChamberResponseDto chamberDto =
                                new ProductionStressChamberResponseDto();

                        chamberDto.setId(chamber.getId());
                        chamberDto.setChamberNo(chamber.getChamberNo());

                        if (chamber.getBenchGroups() != null) {
                            chamberDto.setBenchGroups(
                                    chamber.getBenchGroups().stream().map(bench -> {

                                        ProductionBenchGroupResponseDto benchDto =
                                                new ProductionBenchGroupResponseDto();

                                        benchDto.setId(bench.getId());
                                        benchDto.setBenchNo(bench.getBenchNo());
                                        benchDto.setSleeperType(bench.getSleeperType());
                                        benchDto.setMouldPerBench(bench.getMouldPerBench());
                                        benchDto.setRft(bench.getRft());

//                                        if (bench.getSleepers() != null) {
//                                            benchDto.setSleepers(
//                                                    bench.getSleepers().stream()
//                                                            .map(ProductionSleeper::getSleeperNo)
//                                                            .toList()
//                                            );
//                                        }

                                        if (bench.getSleepers() != null) {
                                            benchDto.setSleeperList(
                                                    bench.getSleepers().stream()
                                                            .map(s -> {
                                                                ProductionSleeperResponseDto dto = new ProductionSleeperResponseDto();
                                                                dto.setId(s.getId());
                                                                dto.setSleeperNo(s.getSleeperNo());
                                                                return dto;
                                                            })
                                                            .toList()
                                            );
                                        }

                                        return benchDto;

                                    }).toList()
                            );
                        }

                        return chamberDto;

                    }).toList()
            );
        }

        // LONG LINE
        if (entity.getGangs() != null) {
            response.setGangs(
                    entity.getGangs().stream().map(gang -> {

                        ProductionLongLineGangResponseDto gangDto =
                                new ProductionLongLineGangResponseDto();

                        gangDto.setId(gang.getId());
                        gangDto.setMode(gang.getMode());
                        gangDto.setGangFrom(gang.getGangFrom());
                        gangDto.setGangTo(gang.getGangTo());
                        gangDto.setGangNo(gang.getGangNo());
                        gangDto.setSleeperType(gang.getSleeperType());
                        gangDto.setMouldsPerGang(gang.getMouldsPerGang());
                        gangDto.setLbcTime(gang.getLbcTime());

                        //ADD THIS (IMPORTANT)
//                        if (gang.getSleepers() != null) {
//                            gangDto.setSleepers(
//                                    gang.getSleepers().stream()
//                                            .map(ProductionSleeper::getSleeperNo)
//                                            .toList()
//                            );
//                        }

                        if (gang.getSleepers() != null) {
                            gangDto.setSleeperList(
                                    gang.getSleepers().stream()
                                            .map(s -> {
                                                ProductionSleeperResponseDto dto = new ProductionSleeperResponseDto();
                                                dto.setId(s.getId());
                                                dto.setSleeperNo(s.getSleeperNo());
                                                return dto;
                                            })
                                            .toList()
                            );
                        }

                        return gangDto;

                    }).toList()
            );
        }

        return response;
    }

    @Override
    public List<ProductionDeclarationResponseDto> getByUser(Long userId) {

        List<ProductionDeclaration> entities = repository.findByCreatedBy(userId);
        if (entities.isEmpty()) {
            return Collections.emptyList();
        }

        // Statuses and sleeper types of this user's declarations only
        Map<String, String> statusMap = statusMapFor(entities);
        Map<Long, String> sleeperTypeMap = sleeperTypeMapFor(entities);

        return entities.stream()
                .map(entity -> mapToResponse(entity, statusMap, sleeperTypeMap))
                .toList();
    }

    @Override
    public List<String> getVerifiedProductionDeclarations() {
        List<String> requestIds = sleeperWorkflowRepository.findCompletedRequestIdsByModuleId(11L);
        if (requestIds == null || requestIds.isEmpty()) {
            return new ArrayList<>();
        }

        List<Long> ids = requestIds.stream()
                .map(Long::valueOf)
                .toList();

        List<ProductionDeclaration> verifiedDeclarations = repository.findByIdIn(ids);

        return verifiedDeclarations.stream()
                .map(v -> v.getPlantType() + "/" + v.getCastingDate() + "/" + v.getBatchNumber() + "(" + v.getCreatedBy() + ")")
                .toList();
    }


//    @Override
//    public List<String> getBatchNumbers(Long vendorId, LocalDate castingDate) {
//        return repository.findBatchNumbers(vendorId, castingDate);
//    }
@Override
public List<String> getBatchNumbers(Long vendorId,
                                    LocalDate castingDate,
                                    String plantId,
                                    String productionUnit) {

    return repository.findValidBatchNumbers(
            vendorId, castingDate, plantId, productionUnit
    );
}
  /*  @Override
    public List<String> getBenchNumbers(String batchNo) {
        //return repository.findBenchNumbers(batchNo);


            List<Object[]> results = repository.findBenchAndGangRaw(batchNo);

            Set<String> finalSet = new LinkedHashSet<>();

            for (Object[] row : results) {

                String bench = row[0] != null ? String.valueOf(row[0]) : null;

                Integer gangFrom = row[1] != null ? ((Number) row[1]).intValue() : null;
                Integer gangTo = row[2] != null ? ((Number) row[2]).intValue() : null;

                // STRESS
                if (bench != null) {
                    finalSet.add(bench);
                }

                // LONG_LINE
                else if (gangFrom != null && gangTo != null) {
                    for (int i = gangFrom; i <= gangTo; i++) {
                        finalSet.add(String.valueOf(i));
                    }
                }
            }

            return new ArrayList<>(finalSet);
        }*/
  @Override
  public List<String> getBenchNumbers(String batchNo, String productionUnit, java.time.LocalDate castingDate) {

      Set<String> finalSet = new LinkedHashSet<>();

      //  Bench Numbers (STRESS)
      List<String> benches = repository.findBenchNumbers(batchNo, productionUnit, castingDate);
      finalSet.addAll(benches);

      //  Gang Ranges (LONG LINE)
      List<Object[]> gangResults = repository.findGangRanges(batchNo, productionUnit, castingDate);

     /* for (Object[] row : gangResults) {

          Integer gangFrom = row[0] != null ? ((Number) row[0]).intValue() : null;
          Integer gangTo = row[1] != null ? ((Number) row[1]).intValue() : null;

          if (gangFrom != null && gangTo != null) {
              for (int i = gangFrom; i <= gangTo; i++) {
                  finalSet.add(String.valueOf(i));
              }
          }
      }
      */
      for (Object[] row : gangResults) {

          String mode = row[0] != null ? row[0].toString() : null;
          String gangFromStr = row[1] != null ? row[1].toString() : null;
          String gangToStr = row[2] != null ? row[2].toString() : null;
          String gangNoStr = row[3] != null ? row[3].toString() : null;

          if ("RANGE".equalsIgnoreCase(mode)) {

              if (gangFromStr != null && gangToStr != null) {
                  try {
                      int from = Integer.parseInt(gangFromStr);
                      int to = Integer.parseInt(gangToStr);
                      for (int i = from; i <= to; i++) {
                          finalSet.add(String.valueOf(i));
                      }
                  } catch (NumberFormatException e) {
                      finalSet.add(gangFromStr);
                      finalSet.add(gangToStr);
                  }
              }

          } else if ("SINGLE".equalsIgnoreCase(mode)) {

              if (gangNoStr != null) {
                  finalSet.add(gangNoStr);
              }
          }
      }

      return new ArrayList<>(finalSet);
  }

//    @Override
//    public List<String> getSleeperTypes(String batchNo, Integer benchNo) {
//        return productionBenchGroupRepository.findSleeperTypes(batchNo, benchNo);
//    }
    @Override
    public List<String> getSleeperTypes(String batchNo, String benchNo, String productionUnit) {

        List<ProductionDeclaration> declarations;
        if (productionUnit != null && !productionUnit.isEmpty()) {
            declarations = repository.findAllByBatchNumberAndProductionUnit(batchNo, productionUnit);
        } else {
            declarations = repository.findAllByBatchNumber(batchNo);
        }

        Set<String> sleeperTypes = new LinkedHashSet<>();
        int benchInt = -1;
        if (benchNo != null) {
            try { benchInt = Integer.parseInt(benchNo.trim()); } catch (Exception e) {}
        }

        if (declarations != null) {
            for (ProductionDeclaration declaration : declarations) {
                if ("STRESS".equalsIgnoreCase(declaration.getPlantType())) {
                    if (declaration.getChambers() != null) {
                        for (ProductionStressChamber chamber : declaration.getChambers()) {
                            if (chamber.getBenchGroups() != null) {
                                for (ProductionBenchGroup bench : chamber.getBenchGroups()) {
                                    if (benchNo != null && benchNo.equalsIgnoreCase(bench.getBenchNo()) && bench.getSleeperType() != null) {
                                        sleeperTypes.add(bench.getSleeperType());
                                    }
                                }
                            }
                        }
                    }
                } else { // LONG_LINE
                    if (declaration.getGangs() != null) {
                        for (ProductionLongLineGang gang : declaration.getGangs()) {
                            boolean matchesBench = false;
                            int gangFromInt = -1;
                            int gangToInt = -1;
                            if (gang.getGangFrom() != null) {
                                try { gangFromInt = Integer.parseInt(gang.getGangFrom()); } catch (Exception e) {}
                            }
                            if (gang.getGangTo() != null) {
                                try { gangToInt = Integer.parseInt(gang.getGangTo()); } catch (Exception e) {}
                            }

                            if (gang.getGangFrom() != null && gang.getGangTo() != null) {
                                if (gang.getGangFrom().equalsIgnoreCase(benchNo) || gang.getGangTo().equalsIgnoreCase(benchNo) || (benchInt >= 0 && gangFromInt >= 0 && gangToInt >= gangFromInt && benchInt >= gangFromInt && benchInt <= gangToInt)) {
                                    matchesBench = true;
                                }
                            } else if (gang.getGangNo() != null && gang.getGangNo().equalsIgnoreCase(benchNo)) {
                                matchesBench = true;
                            }
                            if (matchesBench && gang.getSleeperType() != null) {
                                sleeperTypes.add(gang.getSleeperType());
                            }
                        }
                    }
                }
            }
        }

        return new ArrayList<>(sleeperTypes);
    }

//    @Override
//    public List<String> getSleepers(String batchNo, Integer benchNo, String sleeperType) {
//        return productionSleeperRepository.findSleepers(batchNo, benchNo, sleeperType);
//    }

    @Override
    public List<String> getSleepers(String batchNo, String benchNo, String sleeperType, String productionUnit) {

        List<ProductionDeclaration> declarations;
        if (productionUnit != null && !productionUnit.isEmpty()) {
            declarations = repository.findAllByBatchNumberAndProductionUnit(batchNo, productionUnit);
        } else {
            declarations = repository.findAllByBatchNumber(batchNo);
        }

        if (declarations == null || declarations.isEmpty()) {
            return new ArrayList<>();
        }

        List<String> sleepers = new ArrayList<>();
        int benchInt = -1;
        if (benchNo != null && !benchNo.trim().isEmpty()) {
            try { benchInt = Integer.parseInt(benchNo.trim()); } catch (Exception e) {}
        }

        boolean filterBench = (benchNo != null && !benchNo.trim().isEmpty());
        boolean filterType = (sleeperType != null && !sleeperType.trim().isEmpty());

        for (ProductionDeclaration declaration : declarations) {
            if ("STRESS".equalsIgnoreCase(declaration.getPlantType())) {
                if (declaration.getChambers() != null) {
                    for (ProductionStressChamber chamber : declaration.getChambers()) {
                        if (chamber.getBenchGroups() != null) {
                            for (ProductionBenchGroup bench : chamber.getBenchGroups()) {
                                boolean matchesBench = !filterBench || (bench.getBenchNo() != null && bench.getBenchNo().equalsIgnoreCase(benchNo.trim()));
                                boolean matchesType = !filterType || (bench.getSleeperType() != null && bench.getSleeperType().equalsIgnoreCase(sleeperType.trim()));
                                if (matchesBench && matchesType) {
                                    if (bench.getSleepers() != null) {
                                        for (ProductionSleeper sleeper : bench.getSleepers()) {
                                            if (sleeper.getSleeperNo() != null) {
                                                sleepers.add(sleeper.getSleeperNo());
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else { // LONG_LINE
                if (declaration.getGangs() != null) {
                    for (ProductionLongLineGang gang : declaration.getGangs()) {
                        boolean matchesBench = false;
                        if (!filterBench) {
                            matchesBench = true;
                        } else {
                            int gangFromInt = -1;
                            int gangToInt = -1;
                            if (gang.getGangFrom() != null) {
                                try { gangFromInt = Integer.parseInt(gang.getGangFrom()); } catch (Exception e) {}
                            }
                            if (gang.getGangTo() != null) {
                                try { gangToInt = Integer.parseInt(gang.getGangTo()); } catch (Exception e) {}
                            }

                            if (gang.getGangFrom() != null && gang.getGangTo() != null) {
                                if (gang.getGangFrom().equalsIgnoreCase(benchNo) || gang.getGangTo().equalsIgnoreCase(benchNo) || (benchInt >= 0 && gangFromInt >= 0 && gangToInt >= gangFromInt && benchInt >= gangFromInt && benchInt <= gangToInt)) {
                                    matchesBench = true;
                                }
                            } else if (gang.getGangNo() != null && gang.getGangNo().equalsIgnoreCase(benchNo)) {
                                matchesBench = true;
                            }
                        }

                        boolean matchesType = !filterType || (gang.getSleeperType() != null && gang.getSleeperType().equalsIgnoreCase(sleeperType.trim()));

                        if (matchesBench && matchesType) {
                            if (gang.getSleepers() != null) {
                                for (ProductionSleeper sleeper : gang.getSleepers()) {
                                    if (sleeper.getSleeperNo() != null) {
                                        sleepers.add(sleeper.getSleeperNo());
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        return sleepers;
    }


    @Override
    public List<Map<String, Object>> getBatchWithId(
            Long vendorId,
            LocalDate castingDate,
            String plantId,
            String productionUnit) {

        List<BatchWithIdProjection> list =
                repository.findBatchWithId(
                        vendorId, castingDate, plantId, productionUnit
                );

        List<Map<String, Object>> result = new ArrayList<>();

        for (BatchWithIdProjection p : list) {
            Map<String, Object> map = new HashMap<>();
            map.put("batchNumber", p.getBatchNumber());
            map.put("id", p.getId());
            result.add(map);
        }

        return result;
    }

}
