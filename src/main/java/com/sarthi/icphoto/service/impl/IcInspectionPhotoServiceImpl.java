package com.sarthi.icphoto.service.impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import com.sarthi.icphoto.dto.IcInspectionPhotoDto;
import com.sarthi.icphoto.entity.IcInspectionPhoto;
import com.sarthi.icphoto.repository.IcInspectionPhotoRepository;
import com.sarthi.icphoto.service.IcInspectionPhotoService;
import com.sarthi.service.AzureBlobStorageService;
import com.sarthi.util.ImageRemarks;
import com.sarthi.util.InspectingEngineerGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class IcInspectionPhotoServiceImpl implements IcInspectionPhotoService {

    private static final Set<String> PRODUCTS = Set.of("ERC", "RAILPAD", "SLEEPER");
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final IcInspectionPhotoRepository repository;
    private final AzureBlobStorageService azureBlobStorageService;
    private final InspectingEngineerGuard ieGuard;

    @Value("${azure.storage.images-container-name}")
    private String imagesContainerName;

    @Override
    @Transactional(readOnly = true)
    public IcInspectionPhotoDto getByIcNumber(String icNumber) {
        return repository.findByIcNumber(requireText(icNumber, "IC number")).map(this::toDto).orElse(null);
    }

    @Override
    @Transactional
    public IcInspectionPhotoDto save(IcInspectionPhotoDto request) {
        if (request == null) throw invalid("Photo details are required");
        String icNumber = requireText(request.getIcNumber(), "IC number");
        String product = requireText(request.getProduct(), "Product").toUpperCase();
        if (!PRODUCTS.contains(product)) throw invalid("Product must be ERC, RAILPAD or SLEEPER");
        String remarks = ImageRemarks.clean(request.getRemarks());
        if (remarks == null) throw invalid("Remark for the inspection image is required");
        String user = ieGuard.requireIe("upload the IC inspection image");

        IcInspectionPhoto photo = repository.findByIcNumber(icNumber).orElse(null);
        boolean newImage = request.getBase64Data() != null && request.getBase64Data().startsWith("data:image");
        if (photo == null && !newImage) throw invalid("Please capture or upload the inspection image");

        LocalDateTime now = LocalDateTime.now(IST);
        if (photo == null) {
            photo = IcInspectionPhoto.builder().icNumber(icNumber).createdAt(now).build();
        }
        if (newImage) {
            String fileName = "IC_" + icNumber.replaceAll("[^a-zA-Z0-9]", "_") + "_" + UUID.randomUUID() + ".jpg";
            photo.setImageUrl(azureBlobStorageService.uploadBase64File(request.getBase64Data(), fileName, imagesContainerName));
            photo.setImageName(fileName);
        }
        photo.setProduct(product);
        photo.setCallNo(request.getCallNo());
        photo.setRemarks(remarks);
        photo.setLatitude(request.getLatitude());
        photo.setLongitude(request.getLongitude());
        photo.setCapturedAt(request.getCapturedAt());
        photo.setUploadedBy(user);
        photo.setUpdatedAt(now);
        log.info("IC inspection photo saved by {} for IC {} ({})", user, icNumber, product);
        return toDto(repository.save(photo));
    }

    private IcInspectionPhotoDto toDto(IcInspectionPhoto p) {
        return IcInspectionPhotoDto.builder()
                .icNumber(p.getIcNumber()).product(p.getProduct()).callNo(p.getCallNo())
                .imageUrl("/api/images/" + p.getImageName())
                .remarks(p.getRemarks()).latitude(p.getLatitude()).longitude(p.getLongitude())
                .capturedAt(p.getCapturedAt()).uploadedBy(p.getUploadedBy())
                .updatedAt(p.getUpdatedAt() == null ? null : p.getUpdatedAt().format(SHOWN))
                .build();
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) throw invalid(label + " is required");
        return value.trim();
    }

    private static InvalidInputException invalid(String message) {
        return new InvalidInputException(new ErrorDetails(AppConstant.INVALID_INPUT, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION, message));
    }
}
