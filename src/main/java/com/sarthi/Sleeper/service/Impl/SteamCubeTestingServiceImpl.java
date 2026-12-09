package com.sarthi.Sleeper.service.Impl;

import com.sarthi.Sleeper.dto.SteamCubeTestingDtos.SteamCubeTestingDetailsDto;
import com.sarthi.Sleeper.dto.SteamCubeTestingDtos.SteamCubeTestingRequestDto;
import com.sarthi.Sleeper.dto.SteamCubeTestingDtos.SteamCubeTestingResponseDto;
import com.sarthi.Sleeper.entity.SteamCubeSampleDeclaration;
import com.sarthi.Sleeper.entity.SteamCubeT.SteamCubeTesting;
import com.sarthi.Sleeper.entity.SteamCubeT.SteamCubeTestingDetails;
import com.sarthi.Sleeper.repository.SteamCubeSampleDeclarationRepository;
import com.sarthi.Sleeper.repository.SteamCubeTestingDetailsRepository;
import com.sarthi.Sleeper.repository.SteamCubeTestingRepository;
import com.sarthi.Sleeper.service.SteamCubeTestingService;
import com.sarthi.Sleeper.util.SleeperShiftKey;
import com.sarthi.Sleeper.util.SleeperShiftWindow;
import com.sarthi.util.CommonUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SteamCubeTestingServiceImpl implements SteamCubeTestingService {

    @Autowired
    private SteamCubeTestingRepository steamCubeTestingRepository;
    @Autowired
    private SteamCubeSampleDeclarationRepository steamCubeSampleDeclarationRepository;

    @Autowired
    private SteamCubeTestingDetailsRepository steamCubeTestingDetailsRepository;

    @Override
    public SteamCubeTestingResponseDto create(
            SteamCubeTestingRequestDto dto) {

        SteamCubeTesting entity = new SteamCubeTesting();

       Optional<SteamCubeSampleDeclaration> steam = steamCubeSampleDeclarationRepository.findById(dto.getSteamCubeId());

       SteamCubeSampleDeclaration s = null;
        if(steam.isPresent()){
            s= steam.get();
        }
        s.setStatus("COMPLETED");

        entity.setLocation(dto.getLocation());
        entity.setBatchNo(dto.getBatchNo());
        entity.setConcreteGrade(dto.getConcreteGrade());

        entity.setChamberNo(dto.getChamberNo());
        entity.setSampleId(dto.getSteamCubeId());
        entity.setShift(dto.getShift());
        entity.setPlantId(dto.getPlantId());
        entity.setVendorCode(dto.getVendorCode());

        if (dto.getDateOfCasting() != null) {
            entity.setDateOfCasting(
                    CommonUtils.convertStringToDateObject(dto.getDateOfCasting()));
        }

        if (dto.getLbcTime() != null) {
            entity.setLbcTime(LocalTime.parse(dto.getLbcTime()));
        }

        entity.setCreatedBy(dto.getCreatedBy());
        entity.setCreatedDate(LocalDateTime.now());

        entity.setAvgStrength(dto.getAvgStrength());
        entity.setResult(dto.getResult());

        // CHILD
        List<SteamCubeTestingDetails> detailsList = new ArrayList<>();

        if (dto.getCubeDetails() != null) {
            for (SteamCubeTestingDetailsDto d : dto.getCubeDetails()) {

                SteamCubeTestingDetails child = new SteamCubeTestingDetails();

                child.setCubeNo(d.getCubeNo());

                if (d.getDateOfTesting() != null) {
                    child.setDateOfTesting(
                            CommonUtils.convertStringToDateObject(d.getDateOfTesting()));
                }

                if (d.getTime() != null) {
                    child.setTime(LocalTime.parse(d.getTime()));
                }

                child.setAgeHours(d.getAgeHours());
                child.setWeightKgs(d.getWeightKgs());
                child.setLoadKn(d.getLoadKn());
                child.setStrength(d.getStrength());

                child.setSteamCubeTesting(entity);

                detailsList.add(child);
            }
        }

        entity.setCubeDetails(detailsList);

        steamCubeSampleDeclarationRepository.save(s);
        return mapToResponse(steamCubeTestingRepository.save(entity));
    }

    @Override
    public SteamCubeTestingResponseDto update(
            Long id,
            SteamCubeTestingRequestDto dto) {

        SteamCubeTesting entity = steamCubeTestingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Steam Cube Testing not found"));


        entity.setLocation(dto.getLocation());
        entity.setBatchNo(dto.getBatchNo());
        entity.setConcreteGrade(dto.getConcreteGrade());
        entity.setSampleId(dto.getSteamCubeId());

        entity.setChamberNo(dto.getChamberNo());
        entity.setShift(dto.getShift());
        entity.setPlantId(dto.getPlantId());
        entity.setVendorCode(dto.getVendorCode());

        if (dto.getDateOfCasting() != null) {
            entity.setDateOfCasting(
                    CommonUtils.convertStringToDateObject(dto.getDateOfCasting()));
        }

        if (dto.getLbcTime() != null) {
            entity.setLbcTime(LocalTime.parse(dto.getLbcTime()));
        }

        entity.setAvgStrength(dto.getAvgStrength());
        entity.setResult(dto.getResult());

        // ===== CHILD FIX =====

        // existing children
        List<SteamCubeTestingDetails> existingList =
                entity.getCubeDetails() != null ? entity.getCubeDetails() : new ArrayList<>();

        Map<Long, SteamCubeTestingDetails> existingMap = new HashMap<>();
        for (SteamCubeTestingDetails e : existingList) {
            existingMap.put(e.getId(), e);
        }

        List<SteamCubeTestingDetails> newList = new ArrayList<>();

        if (dto.getCubeDetails() != null) {
            for (SteamCubeTestingDetailsDto d : dto.getCubeDetails()) {

                SteamCubeTestingDetails child;

                if (d.getId() != null && existingMap.containsKey(d.getId())) {
                    child = existingMap.get(d.getId());
                } else {

                    child = new SteamCubeTestingDetails();
                    child.setSteamCubeTesting(entity);
                }

                child.setCubeNo(d.getCubeNo());
                child.setAgeHours(d.getAgeHours());
                child.setWeightKgs(d.getWeightKgs());
                child.setLoadKn(d.getLoadKn());
                child.setStrength(d.getStrength());

                // optional fields
                if (d.getDateOfTesting() != null) {
                    child.setDateOfTesting(
                            CommonUtils.convertStringToDateObject(d.getDateOfTesting()));
                }

                if (d.getTime() != null) {
                    child.setTime(LocalTime.parse(d.getTime()));
                }

                newList.add(child);
            }
        }


        entity.getCubeDetails().clear();
        entity.getCubeDetails().addAll(newList);

        return mapToResponse(steamCubeTestingRepository.save(entity));
    }

    @Override
    public SteamCubeTestingResponseDto getById(Long id) {

        SteamCubeTesting entity = steamCubeTestingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Steam Cube Testing not found"));

        return mapToResponse(entity);
    }

    @Override
    public List<SteamCubeTestingResponseDto> getAll() {

        return steamCubeTestingRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }


    @Override
    public void delete(Long id) {

        SteamCubeTesting entity = steamCubeTestingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Steam Cube Testing not found"));

        Optional<SteamCubeSampleDeclaration> steam = steamCubeSampleDeclarationRepository.findById(entity.getSampleId());

        SteamCubeSampleDeclaration s = null;
        if(steam.isPresent()){
            s= steam.get();
        }
        s.setStatus("Deleted");
        steamCubeSampleDeclarationRepository.save(s);

        steamCubeTestingRepository.delete(entity);
    }


    @Override
    public List<SteamCubeTestingResponseDto> getByDate(
            String plantId,
            String vendorCode,
            String shift,
            int createdBy,
            String date) {

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");

        LocalDate selectedDate = LocalDate.parse(date, formatter);

        LocalDateTime startOfDay = selectedDate.atStartOfDay();
        LocalDateTime endOfDay = selectedDate.atTime(23, 59, 59);


        List<SteamCubeTesting> list = steamCubeTestingRepository.findByDate(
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
                .map(SteamCubeTesting::getId)
                .toList();

        List<SteamCubeTestingDetails> detailsList =
                steamCubeTestingDetailsRepository.findBySteamIds(ids);

        Map<Long, List<SteamCubeTestingDetails>> detailsMap =
                detailsList.stream()
                        .collect(Collectors.groupingBy(
                                d -> d.getSteamCubeTesting().getId()
                        ));

        for (SteamCubeTesting s : list) {
            s.setCubeDetails(
                    detailsMap.getOrDefault(s.getId(), new ArrayList<>())
            );
        }

        return list.stream()
                .map(this::mapToResponse)
                .toList();
    }

    private SteamCubeTestingResponseDto mapToResponse(
            SteamCubeTesting entity) {

        SteamCubeTestingResponseDto dto =
                new SteamCubeTestingResponseDto();

        dto.setId(entity.getId());
        dto.setLocation(entity.getLocation());
        dto.setBatchNo(entity.getBatchNo());
        dto.setConcreteGrade(entity.getConcreteGrade());

        dto.setChamberNo(entity.getChamberNo());

        dto.setShift(entity.getShift());
        dto.setPlantId(entity.getPlantId());
        dto.setVendorCode(entity.getVendorCode());

        if (entity.getDateOfCasting() != null) {
            dto.setDateOfCasting(
                    CommonUtils.convertDateToString(entity.getDateOfCasting()));
        }

        if (entity.getLbcTime() != null) {
            dto.setLbcTime(entity.getLbcTime().toString());
        }

        dto.setAvgStrength(entity.getAvgStrength());
        dto.setResult(entity.getResult());

        // CHILD
        List<SteamCubeTestingDetailsDto> list = new ArrayList<>();

        if (entity.getCubeDetails() != null) {

            for (SteamCubeTestingDetails d : entity.getCubeDetails()) {

                SteamCubeTestingDetailsDto cd =
                        new SteamCubeTestingDetailsDto();

                cd.setCubeNo(d.getCubeNo());

                if (d.getDateOfTesting() != null) {
                    cd.setDateOfTesting(
                            CommonUtils.convertDateToString(d.getDateOfTesting()));
                }

                if (d.getTime() != null) {
                    cd.setTime(d.getTime().toString());
                }

                cd.setAgeHours(d.getAgeHours());
                cd.setWeightKgs(d.getWeightKgs());
                cd.setLoadKn(d.getLoadKn());
                cd.setStrength(d.getStrength());

                list.add(cd);
            }
        }

        dto.setCubeDetails(list);

        return dto;
    }

    // Process annexure: unlike getByDate (day window for every shift), shift C uses the night window
    // like the other process stages, as decided for the annexure
    @Override
    public Map<SleeperShiftKey, List<SteamCubeTestingResponseDto>> getShiftAnnexureRecords(
            String plantId,
            String vendorCode,
            List<String> shifts,
            LocalDate fromDate,
            LocalDate toDate) {

        SleeperShiftWindow.Window range = SleeperShiftWindow.rangeOf(fromDate, toDate);
        List<SteamCubeTesting> list = steamCubeTestingRepository.findForShiftAnnexure(
                plantId, vendorCode, range.start(), range.end());

        SortedMap<SleeperShiftKey, List<SteamCubeTesting>> buckets = SleeperShiftWindow.bucket(
                list, SteamCubeTesting::getShift, SteamCubeTesting::getCreatedDate, shifts, fromDate, toDate);
        if (buckets.isEmpty()) {
            return Collections.emptyMap();
        }

        attachChildrenForShiftAnnexure(buckets.values().stream().flatMap(List::stream).toList());
        return SleeperShiftWindow.mapBuckets(buckets, this::mapToResponse);
    }

    // Same child loading as getByDate; separate so the live testing-screen method stays untouched
    private void attachChildrenForShiftAnnexure(List<SteamCubeTesting> list) {
        List<Long> ids = list.stream()
                .map(SteamCubeTesting::getId)
                .toList();

        Map<Long, List<SteamCubeTestingDetails>> detailsMap = steamCubeTestingDetailsRepository.findBySteamIds(ids)
                .stream()
                .collect(Collectors.groupingBy(d -> d.getSteamCubeTesting().getId()));

        for (SteamCubeTesting s : list) {
            s.setCubeDetails(detailsMap.getOrDefault(s.getId(), new ArrayList<>()));
        }
    }
}
