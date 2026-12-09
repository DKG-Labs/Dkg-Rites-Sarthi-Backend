package com.sarthi.Sleeper.service.Impl;


import com.sarthi.Sleeper.dto.SteamCubeDtos.SampleCubeDto;
import com.sarthi.Sleeper.dto.SteamCubeDtos.SampleOtherBenchDto;
import com.sarthi.Sleeper.dto.SteamCubeDtos.SteamCubeSampleDeclarationRequestDto;
import com.sarthi.Sleeper.dto.SteamCubeDtos.SteamCubeSampleDeclarationResponseDto;
import com.sarthi.Sleeper.entity.SampleCube;
import com.sarthi.Sleeper.entity.SampleOtherBench;
import com.sarthi.Sleeper.entity.SteamCubeSampleDeclaration;
import com.sarthi.Sleeper.repository.SampleCubeRepository;
import com.sarthi.Sleeper.repository.SampleOtherBenchRepository;
import com.sarthi.Sleeper.repository.SteamCubeSampleDeclarationRepository;
import com.sarthi.Sleeper.service.SteamCubeService;
import com.sarthi.Sleeper.util.SleeperShiftKey;
import com.sarthi.Sleeper.util.SleeperShiftWindow;
import com.sarthi.constant.AppConstant;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.util.CommonUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.stream.Collectors;

@Service
public class SteamCubeImpl implements SteamCubeService {
    @Autowired
    private SteamCubeSampleDeclarationRepository steamCubeSampleDeclarationRepository;

    @Autowired
    private SampleCubeRepository sampleCubeRepository;
    @Autowired
    private SampleOtherBenchRepository sampleOtherBenchRepository;
        @Override
        public SteamCubeSampleDeclarationResponseDto create(
                SteamCubeSampleDeclarationRequestDto dto) {

            SteamCubeSampleDeclaration entity =
                    new SteamCubeSampleDeclaration();


            entity.setShedNo(dto.getShedNo());
            entity.setLineNo(dto.getLineNo());

            entity.setStatus("Created");

            entity.setShift(dto.getShift());
            entity.setVendorCode(dto.getVendorCode());
            entity.setPlantId(dto.getPlantId());

            entity.setCreatedBy(dto.getCreatedBy());
            // Casting Date
            if (dto.getCastingDate() != null) {
                LocalDate cDate =
                        CommonUtils.convertStringToDateObject(
                                dto.getCastingDate());

                entity.setCastingDate(cDate);
            }

            if (dto.getDeclarationDate() != null) {
                LocalDate dDate =
                        CommonUtils.convertStringToDateObject(
                                dto.getDeclarationDate());

                entity.setDeclarationDate(dDate);
            }


            if (dto.getLbcTime() != null) {
                LocalTime time =
                        LocalTime.parse(dto.getLbcTime());

                entity.setLbcTime(time);
            }

            entity.setBatchNo(dto.getBatchNo());
            entity.setConcreteGrade(dto.getConcreteGrade());
            entity.setChamberNo(dto.getChamberNo());

            if (dto.getCubes() != null) {

                List<SampleCube> cubeList =
                        new ArrayList<>();

                for (SampleCubeDto c : dto.getCubes()) {

                    SampleCube cube = new SampleCube();
                    cube.setBenchNo(c.getBenchNo());

                    cube.setSample(entity);

                    cubeList.add(cube);
                }

                entity.setCubes(cubeList);
            }

            if (dto.getOtherBenches() != null) {

                List<SampleOtherBench> benchList =
                        new ArrayList<>();

                for (SampleOtherBenchDto b : dto.getOtherBenches()) {

                    SampleOtherBench bench =
                            new SampleOtherBench();

                    bench.setSleeperSequence(b.getSleeperSequence());
                    bench.setCubeCode(b.getCubeCode());
                    bench.setBenchNo(b.getBenchNo());

                    bench.setSample(entity);

                    benchList.add(bench);
                }

                entity.setOtherBenches(benchList);
            }

            entity.setCreatedAt(LocalDateTime.now());


            SteamCubeSampleDeclaration saved =
                    steamCubeSampleDeclarationRepository.save(entity);

            return mapToResponse(saved);
        }



    @Override
    public SteamCubeSampleDeclarationResponseDto update(
            Long id,
            SteamCubeSampleDeclarationRequestDto dto) {

        SteamCubeSampleDeclaration entity =
                steamCubeSampleDeclarationRepository.findById(id)
                        .orElseThrow(() -> new BusinessException(
                                new ErrorDetails(
                                        AppConstant.ERROR_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                        AppConstant.ERROR_TYPE_VALIDATION,
                                        "Steam Cube Sample not found")));


        entity.setShedNo(dto.getShedNo());
        entity.setLineNo(dto.getLineNo());

        entity.setCreatedBy(dto.getCreatedBy());


        entity.setStatus("Updated");

        entity.setShift(dto.getShift());
        entity.setVendorCode(dto.getVendorCode());
        entity.setPlantId(dto.getPlantId());

        // Casting Date
        if (dto.getCastingDate() != null) {
            LocalDate cDate =
                    CommonUtils.convertStringToDateObject(
                            dto.getCastingDate());

            entity.setCastingDate(cDate);
        }

        if (dto.getDeclarationDate() != null) {
            LocalDate dDate =
                    CommonUtils.convertStringToDateObject(
                            dto.getDeclarationDate());

            entity.setDeclarationDate(dDate);
        }


        if (dto.getLbcTime() != null) {
            LocalTime time =
                    LocalTime.parse(dto.getLbcTime());

            entity.setLbcTime(time);
        }

        entity.setBatchNo(dto.getBatchNo());
        entity.setConcreteGrade(dto.getConcreteGrade());
        entity.setChamberNo(dto.getChamberNo());


        if (entity.getCubes() == null) {
            entity.setCubes(new ArrayList<>());
        }

        entity.getCubes().clear();

        if (dto.getCubes() != null) {

            for (SampleCubeDto c : dto.getCubes()) {

                SampleCube cube = new SampleCube();

                cube.setBenchNo(c.getBenchNo());

                cube.setSample(entity);

                entity.getCubes().add(cube);
            }
        }


        if (entity.getOtherBenches() == null) {
            entity.setOtherBenches(new ArrayList<>());
        }

        entity.getOtherBenches().clear();

        if (dto.getOtherBenches() != null) {

            for (SampleOtherBenchDto b : dto.getOtherBenches()) {

                SampleOtherBench bench =
                        new SampleOtherBench();

                bench.setBenchNo(b.getBenchNo());

                bench.setSleeperSequence(b.getSleeperSequence());
                bench.setCubeCode(b.getCubeCode());

                bench.setSample(entity);

                entity.getOtherBenches().add(bench);
            }
        }


        SteamCubeSampleDeclaration updated =
                steamCubeSampleDeclarationRepository.save(entity);

        return mapToResponse(updated);
    }

    @Override
        public SteamCubeSampleDeclarationResponseDto getById(Long id) {

            SteamCubeSampleDeclaration entity =
                    steamCubeSampleDeclarationRepository.findById(id)
                            .orElseThrow(() -> new BusinessException(
                                    new ErrorDetails(
                                            AppConstant.ERROR_CODE_RESOURCE,
                                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                            AppConstant.ERROR_TYPE_VALIDATION,
                                            "Steam Cube Sample not found")));

            return mapToResponse(entity);
        }

        @Override
        public List<SteamCubeSampleDeclarationResponseDto> getAll() {

            return steamCubeSampleDeclarationRepository.findAll()
                    .stream()
                    .map(this::mapToResponse)
                    .toList();
        }
        @Override
        public void delete(Long id) {

            SteamCubeSampleDeclaration entity =
                    steamCubeSampleDeclarationRepository.findById(id)
                            .orElseThrow(() -> new BusinessException(
                                    new ErrorDetails(
                                            AppConstant.ERROR_CODE_RESOURCE,
                                            AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                            AppConstant.ERROR_TYPE_VALIDATION,
                                            "Steam Cube Sample not found")));

            steamCubeSampleDeclarationRepository.delete(entity);
        }

    private SteamCubeSampleDeclarationResponseDto mapToResponse(
            SteamCubeSampleDeclaration entity) {

        SteamCubeSampleDeclarationResponseDto dto =
                new SteamCubeSampleDeclarationResponseDto();


        dto.setId(entity.getId());
        dto.setShedNo(entity.getShedNo());
        dto.setLineNo(entity.getLineNo());

        dto.setStatus(entity.getStatus());

        dto.setCreatedBy(entity.getCreatedBy());

        dto.setShift(entity.getShift());
        dto.setVendorCode(entity.getVendorCode());
        dto.setPlantId(entity.getPlantId());
        // Casting Date
        if (entity.getCastingDate() != null) {
            dto.setCastingDate(
                    CommonUtils.convertDateToString(
                            entity.getCastingDate()));
        }

        if (entity.getDeclarationDate() != null) {
            dto.setDeclarationDate(
                    CommonUtils.convertDateToString(
                            entity.getDeclarationDate()));
        }

        // LBC Time
        if (entity.getLbcTime() != null) {
            dto.setLbcTime(
                    entity.getLbcTime().toString());
        }

        dto.setBatchNo(entity.getBatchNo());
        dto.setConcreteGrade(entity.getConcreteGrade());
        dto.setChamberNo(entity.getChamberNo());


        if (entity.getCubes() != null) {

            List<SampleCubeDto> cubeDtos =
                    new ArrayList<>();

            for (SampleCube c : entity.getCubes()) {

                SampleCubeDto cdto =
                        new SampleCubeDto();

                cdto.setBenchNo(c.getBenchNo());



                cubeDtos.add(cdto);
            }

            dto.setCubes(cubeDtos);
        }


        if (entity.getOtherBenches() != null) {

            List<SampleOtherBenchDto> benchDtos =
                    new ArrayList<>();

            for (SampleOtherBench b : entity.getOtherBenches()) {

                SampleOtherBenchDto bdto =
                        new SampleOtherBenchDto();

                bdto.setBenchNo(b.getBenchNo());

                bdto.setSleeperSequence(b.getSleeperSequence());
                bdto.setCubeCode(b.getCubeCode());

                benchDtos.add(bdto);
            }

            dto.setOtherBenches(benchDtos);
        }

        return dto;
    }

    @Override
    public List<SteamCubeSampleDeclarationResponseDto> getRecordsByDate(
            String plantId,
            String vendorCode,
            String shift,
            int createdBy,
            String date) {

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");

        LocalDate selectedDate = LocalDate.parse(date, formatter);

        LocalDateTime startOfDay;
        LocalDateTime endOfDay;

        // DB stores LocalDateTime.now() in UTC (serverTimezone=UTC)
        // Shift C IST: 10 PM → 9 AM next day = UTC 16:30 → 03:30 next day
        if ("C".equalsIgnoreCase(shift)) {
            startOfDay = selectedDate.atTime(16, 30, 0);
            endOfDay = selectedDate.plusDays(1).atTime(3, 30, 0);
        } else {
            startOfDay = selectedDate.atStartOfDay();
            endOfDay = selectedDate.atTime(23, 59, 59);
        }

        List<SteamCubeSampleDeclaration> list =
                steamCubeSampleDeclarationRepository.findByDate(
                        plantId.trim(),
                        vendorCode.trim(),
                        shift.trim(),
                        createdBy,
                        startOfDay,
                        endOfDay
                );

        if (list.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> ids = list.stream()
                .map(SteamCubeSampleDeclaration::getId)
                .toList();

        List<SampleCube> cubes =
                sampleCubeRepository.findBySampleIds(ids);

        List<SampleOtherBench> benches =
                sampleOtherBenchRepository.findBySampleIds(ids);

        Map<Long, List<SampleCube>> cubeMap =
                cubes.stream()
                        .collect(Collectors.groupingBy(
                                c -> c.getSample().getId()
                        ));

        Map<Long, List<SampleOtherBench>> benchMap =
                benches.stream()
                        .collect(Collectors.groupingBy(
                                b -> b.getSample().getId()
                        ));


        for (SteamCubeSampleDeclaration s : list) {

            s.setCubes(
                    cubeMap.getOrDefault(s.getId(), new ArrayList<>())
            );

            s.setOtherBenches(
                    benchMap.getOrDefault(s.getId(), new ArrayList<>())
            );
        }

        return list.stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public Map<SleeperShiftKey, List<SteamCubeSampleDeclarationResponseDto>> getShiftAnnexureRecords(
            String plantId,
            String vendorCode,
            List<String> shifts,
            LocalDate fromDate,
            LocalDate toDate) {

        SleeperShiftWindow.Window range = SleeperShiftWindow.rangeOf(fromDate, toDate);
        List<SteamCubeSampleDeclaration> list = steamCubeSampleDeclarationRepository.findForShiftAnnexure(
                plantId, vendorCode, range.start(), range.end());

        SortedMap<SleeperShiftKey, List<SteamCubeSampleDeclaration>> buckets = SleeperShiftWindow.bucket(
                list, SteamCubeSampleDeclaration::getShift, SteamCubeSampleDeclaration::getCreatedAt,
                shifts, fromDate, toDate);
        if (buckets.isEmpty()) {
            return Collections.emptyMap();
        }

        attachChildrenForShiftAnnexure(buckets.values().stream().flatMap(List::stream).toList());
        return SleeperShiftWindow.mapBuckets(buckets, this::mapToResponse);
    }

    // Same child loading as getRecordsByDate; separate so the live duty-screen method stays untouched
    private void attachChildrenForShiftAnnexure(List<SteamCubeSampleDeclaration> list) {
        List<Long> ids = list.stream()
                .map(SteamCubeSampleDeclaration::getId)
                .toList();

        Map<Long, List<SampleCube>> cubeMap = sampleCubeRepository.findBySampleIds(ids).stream()
                .collect(Collectors.groupingBy(c -> c.getSample().getId()));
        Map<Long, List<SampleOtherBench>> benchMap = sampleOtherBenchRepository.findBySampleIds(ids).stream()
                .collect(Collectors.groupingBy(b -> b.getSample().getId()));

        for (SteamCubeSampleDeclaration s : list) {
            s.setCubes(cubeMap.getOrDefault(s.getId(), new ArrayList<>()));
            s.setOtherBenches(benchMap.getOrDefault(s.getId(), new ArrayList<>()));
        }
    }

}
