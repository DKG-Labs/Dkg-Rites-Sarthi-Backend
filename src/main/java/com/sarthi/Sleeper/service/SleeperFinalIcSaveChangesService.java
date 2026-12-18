package com.sarthi.Sleeper.service;

import com.sarthi.Sleeper.dto.FinalInspectionDtos.SleeperFinalIcSaveChangesDTO;
import com.sarthi.Sleeper.entity.FinalInspection.SleeperFinalIcSaveChanges;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperFinalIcSaveChangesRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class SleeperFinalIcSaveChangesService {

    private final SleeperFinalIcSaveChangesRepository sleeperFinalIcSaveChangesRepository;
    private final com.sarthi.bookset.BookSetUsageGuard bookSetGuard;

    @Transactional(readOnly = true)
    public SleeperFinalIcSaveChangesDTO getByIcNumber(String icNumber) {
        if (icNumber == null || icNumber.trim().isEmpty()) {
            return null;
        }
        return sleeperFinalIcSaveChangesRepository.findByIcNumber(icNumber.trim())
                .map(this::mapToDTO)
                .orElse(null);
    }

    @Transactional
    public SleeperFinalIcSaveChangesDTO saveOrUpdate(SleeperFinalIcSaveChangesDTO dto) {
        if (dto == null || dto.getIcNumber() == null || dto.getIcNumber().trim().isEmpty()) {
            throw new IllegalArgumentException("IC number is required");
        }

        String icNo = dto.getIcNumber().trim();
        SleeperFinalIcSaveChanges entity = sleeperFinalIcSaveChangesRepository.findByIcNumber(icNo)
                .orElse(new SleeperFinalIcSaveChanges());

        entity.setIcNumber(icNo);
        entity.setCertificateId(dto.getCertificateId());
        bookSetGuard.requireVerified(dto.getBookNo(), dto.getSetNo(), dto.getIcType());
        bookSetGuard.claim(dto.getBookNo(), dto.getSetNo(), dto.getIcNumber(), "SLEEPER_FINAL");
        entity.setBookNo(dto.getBookNo());
        entity.setSetNo(dto.getSetNo());
        entity.setOfferedInstallmentNo(dto.getOfferedInstallmentNo());
        entity.setPassedInstallmentNo(dto.getPassedInstallmentNo());
        entity.setConsignee(dto.getConsignee());
        entity.setCummQtyOfferedPrev(dto.getCummQtyOfferedPrev());
        entity.setQtyPrevPassed(dto.getQtyPrevPassed());
        entity.setQtyStillDue(dto.getQtyStillDue());
        entity.setMaNumberAndDate(dto.getMaNumberAndDate());
        entity.setBillPayingOfficer(dto.getBillPayingOfficer());
        entity.setPurchasingAuthority(dto.getPurchasingAuthority());
        entity.setDescription(dto.getDescription());
        entity.setManufacturer(dto.getManufacturer());
        entity.setTrRecDate(dto.getTrRecDate());
        entity.setNoOfVisits(dto.getNoOfVisits());
        if (entity.getId() == null || entity.getDateOfCall() == null || entity.getDateOfCall().isBlank()) {
            entity.setDateOfCall(dto.getDateOfCall());
        }
        entity.setDesiredDate(dto.getDesiredDate());
        entity.setDatesOfInspection(dto.getDatesOfInspection());
        entity.setSealingPattern(dto.getSealingPattern());
        entity.setReasonsForRejection(dto.getReasonsForRejection());
        entity.setFacsimileText(dto.getFacsimileText());
        entity.setInspectingEngineer(dto.getInspectingEngineer());
        entity.setStatus(dto.getStatus());

        if (entity.getId() == null) {
            entity.setCreatedBy(dto.getCreatedBy() != null ? dto.getCreatedBy() : "Inspecting Engineer");
        }
        entity.setUpdatedBy(dto.getUpdatedBy() != null ? dto.getUpdatedBy() : (dto.getCreatedBy() != null ? dto.getCreatedBy() : "Inspecting Engineer"));

        SleeperFinalIcSaveChanges saved = sleeperFinalIcSaveChangesRepository.save(entity);
        log.info("Saved SleeperFinalIcSaveChanges draft successfully for IC: {}", icNo);
        return mapToDTO(saved);
    }

    private SleeperFinalIcSaveChangesDTO mapToDTO(SleeperFinalIcSaveChanges entity) {
        return SleeperFinalIcSaveChangesDTO.builder()
                .icNumber(entity.getIcNumber())
                .certificateId(entity.getCertificateId())
                .bookNo(entity.getBookNo())
                .setNo(entity.getSetNo())
                .offeredInstallmentNo(entity.getOfferedInstallmentNo())
                .passedInstallmentNo(entity.getPassedInstallmentNo())
                .consignee(entity.getConsignee())
                .cummQtyOfferedPrev(entity.getCummQtyOfferedPrev())
                .qtyPrevPassed(entity.getQtyPrevPassed())
                .qtyStillDue(entity.getQtyStillDue())
                .maNumberAndDate(entity.getMaNumberAndDate())
                .billPayingOfficer(entity.getBillPayingOfficer())
                .purchasingAuthority(entity.getPurchasingAuthority())
                .description(entity.getDescription())
                .manufacturer(entity.getManufacturer())
                .trRecDate(entity.getTrRecDate())
                .noOfVisits(entity.getNoOfVisits())
                .dateOfCall(entity.getDateOfCall())
                .desiredDate(entity.getDesiredDate())
                .datesOfInspection(entity.getDatesOfInspection())
                .sealingPattern(entity.getSealingPattern())
                .reasonsForRejection(entity.getReasonsForRejection())
                .facsimileText(entity.getFacsimileText())
                .inspectingEngineer(entity.getInspectingEngineer())
                .status(entity.getStatus())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedBy(entity.getUpdatedBy())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
