package com.sarthi.controller;

import com.sarthi.Sleeper.entity.FinalInspection.SleeperPhotoInspectionRecord;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperPhotoInspectionRecordRepository;
import com.sarthi.entity.InspectionImage;
import com.sarthi.repository.InspectionImageRepository;
import com.sarthi.service.AzureBlobStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Controller to proxy inspection images from Azure Blob Storage.
 *
 * Azure Blob Storage has public access disabled, so the frontend cannot
 * fetch images directly from the blob URL. This controller acts as a
 * backend proxy: it downloads the image from Azure using the SDK
 * (which uses authenticated access) and streams the bytes to the client.
 *
 * Endpoint: GET /api/images/{imageName}
 */
@RestController
@RequestMapping("/api/images")
@CrossOrigin(origins = "*")
@Slf4j
public class InspectionImageController {

    @Autowired
    private AzureBlobStorageService azureBlobStorageService;

    @Autowired
    private InspectionImageRepository inspectionImageRepository;

    @Autowired(required = false)
    private SleeperPhotoInspectionRecordRepository sleeperPhotoInspectionRecordRepository;

    @Value("${azure.storage.images-container-name}")
    private String imagesContainerName;

    /**
     * Proxy endpoint to serve inspection images.
     * Downloads the image from Azure Blob Storage (using authenticated SDK access)
     * and returns it as an HTTP response so the browser can display it.
     *
     * @param imageName the blob file name (e.g. ER_03090004_abc123.jpg)
     * @return image bytes with correct content-type
     */
    @GetMapping("/{imageName:.+}")
    public ResponseEntity<byte[]> getImage(@PathVariable String imageName) {
        log.info("GET /api/images/{} - Fetching inspection image", imageName);
        try {
            byte[] imageBytes = null;
            java.util.List<String> nameCandidates = new java.util.ArrayList<>();
            nameCandidates.add(imageName);
            if (!imageName.toLowerCase().endsWith(".jpg") && !imageName.toLowerCase().endsWith(".jpeg") && !imageName.toLowerCase().endsWith(".png")) {
                nameCandidates.add(imageName + ".jpg");
                nameCandidates.add(imageName + ".jpeg");
                nameCandidates.add(imageName + ".png");
            }

            java.util.List<String> containers = new java.util.ArrayList<>();
            if (imagesContainerName != null && !imagesContainerName.trim().isEmpty()) {
                containers.add(imagesContainerName.trim());
            }
            if (!containers.contains("ercinspectionimages-uat")) {
                containers.add("ercinspectionimages-uat");
            }
            if (!containers.contains("sarthi-uploads")) {
                containers.add("sarthi-uploads");
            }
            if (!containers.contains("certificates")) {
                containers.add("certificates");
            }

            for (String cand : nameCandidates) {
                for (String cont : containers) {
                    try {
                        imageBytes = azureBlobStorageService.downloadFileFromContainer(cand, cont);
                        if (imageBytes != null && imageBytes.length > 0) {
                            log.info("Found image {} in container {} ({} bytes)", cand, cont, imageBytes.length);
                            break;
                        }
                    } catch (Exception ignored) {
                    }
                }
                if (imageBytes != null && imageBytes.length > 0) {
                    break;
                }
            }

            if (imageBytes == null || imageBytes.length == 0) {
                // Check local file storage fallback
                for (String cand : nameCandidates) {
                    java.io.File f = new java.io.File("uploads/inspection_images/" + cand);
                    if (f.exists()) {
                        imageBytes = java.nio.file.Files.readAllBytes(f.toPath());
                        log.info("Found local image file for {}: {} ({} bytes)", cand, f.getAbsolutePath(), imageBytes.length);
                        break;
                    }
                }
            }

            if (imageBytes == null || imageBytes.length == 0) {
                // Check if there is an inspection_images entry with full imageUrl
                java.util.List<InspectionImage> dbImgs = inspectionImageRepository.findByImageName(imageName);
                if (dbImgs == null || dbImgs.isEmpty()) {
                    dbImgs = inspectionImageRepository.findByImageNameContaining(imageName);
                }
                if (dbImgs != null && !dbImgs.isEmpty()) {
                    for (InspectionImage dbImg : dbImgs) {
                        if (dbImg.getImageUrl() != null && dbImg.getImageUrl().startsWith("http")) {
                            try {
                                java.net.URI uri = new java.net.URI(dbImg.getImageUrl());
                                String p = uri.getPath();
                                if (p.startsWith("/")) p = p.substring(1);
                                int slash = p.indexOf('/');
                                if (slash > 0) {
                                    String cName = p.substring(0, slash);
                                    String bName = p.substring(slash + 1);
                                    imageBytes = azureBlobStorageService.downloadFileFromContainer(bName, cName);
                                    if (imageBytes != null && imageBytes.length > 0) {
                                        log.info("Resolved image from db imageUrl {}: {} bytes", dbImg.getImageUrl(), imageBytes.length);
                                        break;
                                    }
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                }
            }

            if (imageBytes == null || imageBytes.length == 0) {
                log.warn("Image {} not found in any container or local storage", imageName);
                return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
            }

            String contentType = "image/jpeg";
            String lowerName = imageName.toLowerCase();
            if (lowerName.endsWith(".png")) {
                contentType = "image/png";
            } else if (lowerName.endsWith(".gif")) {
                contentType = "image/gif";
            } else if (lowerName.endsWith(".webp")) {
                contentType = "image/webp";
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(contentType));
            headers.setContentLength(imageBytes.length);
            headers.set(HttpHeaders.CACHE_CONTROL, "max-age=3600, public");

            log.info("Serving image {} ({} bytes)", imageName, imageBytes.length);
            return new ResponseEntity<>(imageBytes, headers, HttpStatus.OK);

        } catch (Exception e) {
            log.error("Failed to fetch image {}: {}", imageName, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    /**
     * Fetch all captured inspection images for a given call.
     */
    @GetMapping("/call/{callNo}")
    public ResponseEntity<java.util.List<com.sarthi.dto.ImageCaptureDto>> getImagesForCall(
            @PathVariable String callNo,
            @RequestParam(required = false) String typeOfCall) {
        log.info("GET /api/images/call/{} typeOfCall: {}", callNo, typeOfCall);
        try {
            String trimmedCallNo = callNo != null ? callNo.trim() : "";
            boolean isSleeper = (typeOfCall != null && typeOfCall.toUpperCase().contains("SLEEPER"))
                    || trimmedCallNo.toUpperCase().startsWith("SF");

            java.util.List<com.sarthi.dto.ImageCaptureDto> dtos = new java.util.ArrayList<>();

            if (isSleeper) {
                java.util.List<SleeperPhotoInspectionRecord> sleeperImages = null;
                if (sleeperPhotoInspectionRecordRepository != null) {
                    sleeperImages = sleeperPhotoInspectionRecordRepository.findByInspectionCallNo(trimmedCallNo);
                    if ((sleeperImages == null || sleeperImages.isEmpty()) && !trimmedCallNo.equals(callNo)) {
                        sleeperImages = sleeperPhotoInspectionRecordRepository.findByInspectionCallNo(callNo);
                    }
                }
                if (sleeperImages != null && !sleeperImages.isEmpty()) {
                    for (SleeperPhotoInspectionRecord img : sleeperImages) {
                        com.sarthi.dto.ImageCaptureDto dto = new com.sarthi.dto.ImageCaptureDto();
                        String proxyUrl = "/api/images/" + img.getImageName();
                        dto.setBase64Data(proxyUrl);
                        dto.setPreview(proxyUrl);
                        dto.setUrl(proxyUrl);
                        dto.setPhotoUrl(proxyUrl);
                        dto.setLatitude(img.getLatitude());
                        dto.setLongitude(img.getLongitude());
                        dto.setTimestamp(img.getCreatedAt() != null ? img.getCreatedAt().toString() : null);
                        dto.setRemarks(img.getRemarks());
                        dtos.add(dto);
                    }
                } else {
                    // Fallback to inspection_images table in case sleeper images were saved there
                    java.util.List<InspectionImage> fallbackImages = inspectionImageRepository.findByInspectionCallNo(trimmedCallNo);
                    if ((fallbackImages == null || fallbackImages.isEmpty()) && !trimmedCallNo.equals(callNo)) {
                        fallbackImages = inspectionImageRepository.findByInspectionCallNo(callNo);
                    }
                    if (fallbackImages != null) {
                        for (InspectionImage img : fallbackImages) {
                            com.sarthi.dto.ImageCaptureDto dto = new com.sarthi.dto.ImageCaptureDto();
                            String proxyUrl = "/api/images/" + img.getImageName();
                            dto.setBase64Data(proxyUrl);
                            dto.setPreview(proxyUrl);
                            dto.setUrl(proxyUrl);
                            dto.setPhotoUrl(proxyUrl);
                            dto.setLatitude(img.getLatitude());
                            dto.setLongitude(img.getLongitude());
                            dto.setTimestamp(img.getCreatedAt() != null ? img.getCreatedAt().toString() : null);
                            dto.setRemarks(img.getRemarks());
                            dtos.add(dto);
                        }
                    }
                }
            } else {
                java.util.List<InspectionImage> images = null;
                // If specific non-generic typeOfCall is provided (e.g. RM, PROCESS, FINAL, RAILPAD_PROCESS, RAILPAD_FINAL)
                if (typeOfCall != null && !typeOfCall.trim().isEmpty() 
                        && !typeOfCall.equalsIgnoreCase("ERC") 
                        && !typeOfCall.equalsIgnoreCase("RAILPAD")) {
                    images = inspectionImageRepository.findByInspectionCallNoAndTypeOfCall(trimmedCallNo, typeOfCall.trim());
                }

                // If no images found with specific typeOfCall, query by callNo across all types (RM, PROCESS, FINAL, RAILPAD_PROCESS, RAILPAD_FINAL, etc.)
                if (images == null || images.isEmpty()) {
                    images = inspectionImageRepository.findByInspectionCallNo(trimmedCallNo);
                }
                if ((images == null || images.isEmpty()) && !trimmedCallNo.equals(callNo)) {
                    images = inspectionImageRepository.findByInspectionCallNo(callNo);
                }

                // If still empty, check sleeperPhotoInspectionRecordRepository just in case
                if ((images == null || images.isEmpty()) && sleeperPhotoInspectionRecordRepository != null) {
                    java.util.List<SleeperPhotoInspectionRecord> sleeperImages = sleeperPhotoInspectionRecordRepository.findByInspectionCallNo(trimmedCallNo);
                    if (sleeperImages != null && !sleeperImages.isEmpty()) {
                        for (SleeperPhotoInspectionRecord img : sleeperImages) {
                            com.sarthi.dto.ImageCaptureDto dto = new com.sarthi.dto.ImageCaptureDto();
                            String proxyUrl = "/api/images/" + img.getImageName();
                            dto.setBase64Data(proxyUrl);
                            dto.setPreview(proxyUrl);
                            dto.setUrl(proxyUrl);
                            dto.setPhotoUrl(proxyUrl);
                            dto.setLatitude(img.getLatitude());
                            dto.setLongitude(img.getLongitude());
                            dto.setTimestamp(img.getCreatedAt() != null ? img.getCreatedAt().toString() : null);
                            dto.setRemarks(img.getRemarks());
                            dtos.add(dto);
                        }
                    }
                }

                if (images != null) {
                    for (InspectionImage img : images) {
                        com.sarthi.dto.ImageCaptureDto dto = new com.sarthi.dto.ImageCaptureDto();
                        String proxyUrl = "/api/images/" + img.getImageName();
                        dto.setBase64Data(proxyUrl);
                        dto.setPreview(proxyUrl);
                        dto.setUrl(proxyUrl);
                        dto.setPhotoUrl(proxyUrl);
                        dto.setLatitude(img.getLatitude());
                        dto.setLongitude(img.getLongitude());
                        dto.setTimestamp(img.getCreatedAt() != null ? img.getCreatedAt().toString() : null);
                        dto.setRemarks(img.getRemarks());
                        dtos.add(dto);
                    }
                }
            }
            log.info("Found {} images for call {}", dtos.size(), callNo);
            return ResponseEntity.ok(dtos);
        } catch (Exception e) {
            log.error("Failed to fetch images for call {}: {}", callNo, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Save captured images for a call (uploads new images to Azure Blob Storage, retains existing, deletes removed).
     */
    @PostMapping("/call/{callNo}")
    public ResponseEntity<java.util.Map<String, Object>> saveImagesForCall(
            @PathVariable String callNo,
            @RequestBody com.sarthi.dto.SaveImagesRequestDto request) {
        log.info("POST /api/images/call/{} type: {}", callNo, request.getTypeOfCall());
        try {
            String typeOfCall = request.getTypeOfCall() != null ? request.getTypeOfCall() : "RAILPAD";
            boolean isSleeper = (typeOfCall.toUpperCase().contains("SLEEPER") || (callNo != null && callNo.trim().toUpperCase().startsWith("SF"))) && sleeperPhotoInspectionRecordRepository != null;
            java.util.List<com.sarthi.dto.ImageCaptureDto> images = request.getCapturedImages() != null ? request.getCapturedImages() : java.util.Collections.emptyList();

            java.util.Set<String> existingImageNames = new java.util.HashSet<>();
            java.util.List<com.sarthi.dto.ImageCaptureDto> newImages = new java.util.ArrayList<>();

            for (com.sarthi.dto.ImageCaptureDto imageDto : images) {
                if (imageDto.getBase64Data() != null && !imageDto.getBase64Data().isEmpty()) {
                    if (imageDto.getBase64Data().startsWith("/api/images/")) {
                        String existingName = imageDto.getBase64Data().substring("/api/images/".length());
                        existingImageNames.add(existingName);
                    } else {
                        newImages.add(imageDto);
                    }
                }
            }

            if (isSleeper) {
                // Delete removed images in sleeper_photo_inspection_records
                java.util.List<SleeperPhotoInspectionRecord> currentDbImages = sleeperPhotoInspectionRecordRepository.findByInspectionCallNoAndTypeOfCall(callNo, typeOfCall);
                for (SleeperPhotoInspectionRecord dbImage : currentDbImages) {
                    if (!existingImageNames.contains(dbImage.getImageName())) {
                        sleeperPhotoInspectionRecordRepository.delete(dbImage);
                        log.info("Deleted removed sleeper image: {}", dbImage.getImageName());
                    }
                }

                // Keep the IE remark of images already uploaded up to date (editable until the IC)
                java.util.Map<String, String> keptRemarks = com.sarthi.util.ImageRemarks.byExistingName(images);
                for (SleeperPhotoInspectionRecord dbImage : currentDbImages) {
                    if (keptRemarks.containsKey(dbImage.getImageName())
                            && !java.util.Objects.equals(keptRemarks.get(dbImage.getImageName()), dbImage.getRemarks())) {
                        dbImage.setRemarks(keptRemarks.get(dbImage.getImageName()));
                        sleeperPhotoInspectionRecordRepository.save(dbImage);
                    }
                }

                // Upload and save new images into sleeper_photo_inspection_records
                for (com.sarthi.dto.ImageCaptureDto imageDto : newImages) {
                    String fileName = callNo.replaceAll("[^a-zA-Z0-9]", "_") + "_" + java.util.UUID.randomUUID().toString() + ".jpg";
                    String imageUrl = azureBlobStorageService.uploadBase64File(imageDto.getBase64Data(), fileName, imagesContainerName);

                    SleeperPhotoInspectionRecord imageEntity = new SleeperPhotoInspectionRecord();
                    imageEntity.setInspectionCallNo(callNo);
                    imageEntity.setTypeOfCall(typeOfCall);
                    imageEntity.setImageName(fileName);
                    imageEntity.setImageUrl(imageUrl);
                    imageEntity.setLatitude(imageDto.getLatitude());
                    imageEntity.setLongitude(imageDto.getLongitude());
                    imageEntity.setRemarks(com.sarthi.util.ImageRemarks.clean(imageDto.getRemarks()));
                    imageEntity.setShift(request.getShift());
                    imageEntity.setDateOfInspection(request.getDateOfInspection());
                    imageEntity.setCreatedBy(request.getUserId());
                    imageEntity.setUpdatedBy(request.getUserId());

                    sleeperPhotoInspectionRecordRepository.save(imageEntity);
                }
            } else {
                // Delete removed images in inspection_images
                java.util.List<InspectionImage> currentDbImages = inspectionImageRepository.findByInspectionCallNoAndTypeOfCall(callNo, typeOfCall);
                for (InspectionImage dbImage : currentDbImages) {
                    if (!existingImageNames.contains(dbImage.getImageName())) {
                        inspectionImageRepository.delete(dbImage);
                        log.info("Deleted removed image: {}", dbImage.getImageName());
                    }
                }

                // Keep the IE remark of images already uploaded up to date (editable until the IC)
                java.util.Map<String, String> keptRemarks = com.sarthi.util.ImageRemarks.byExistingName(images);
                for (InspectionImage dbImage : currentDbImages) {
                    if (keptRemarks.containsKey(dbImage.getImageName())
                            && !java.util.Objects.equals(keptRemarks.get(dbImage.getImageName()), dbImage.getRemarks())) {
                        dbImage.setRemarks(keptRemarks.get(dbImage.getImageName()));
                        inspectionImageRepository.save(dbImage);
                    }
                }

                // Upload and save new images in inspection_images
                for (com.sarthi.dto.ImageCaptureDto imageDto : newImages) {
                    String fileName = callNo.replaceAll("[^a-zA-Z0-9]", "_") + "_" + java.util.UUID.randomUUID().toString() + ".jpg";
                    String imageUrl = azureBlobStorageService.uploadBase64File(imageDto.getBase64Data(), fileName, imagesContainerName);

                    InspectionImage imageEntity = new InspectionImage();
                    imageEntity.setInspectionCallNo(callNo);
                    imageEntity.setTypeOfCall(typeOfCall);
                    imageEntity.setImageName(fileName);
                    imageEntity.setImageUrl(imageUrl);
                    imageEntity.setLatitude(imageDto.getLatitude());
                    imageEntity.setLongitude(imageDto.getLongitude());
                    imageEntity.setRemarks(com.sarthi.util.ImageRemarks.clean(imageDto.getRemarks()));
                    imageEntity.setShift(request.getShift());
                    imageEntity.setDateOfInspection(request.getDateOfInspection());
                    imageEntity.setCreatedBy(request.getUserId());
                    imageEntity.setUpdatedBy(request.getUserId());

                    inspectionImageRepository.save(imageEntity);
                }
            }

            java.util.Map<String, Object> resp = new java.util.HashMap<>();
            resp.put("success", true);
            resp.put("message", "Images saved successfully");
            resp.put("totalImages", existingImageNames.size() + newImages.size());
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            log.error("Failed to save images for call {}: {}", callNo, e.getMessage(), e);
            java.util.Map<String, Object> resp = new java.util.HashMap<>();
            resp.put("success", false);
            resp.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(resp);
        }
    }
}
