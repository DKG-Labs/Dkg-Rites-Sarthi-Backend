package com.sarthi.SRailPad.calibration.controller;

import com.sarthi.SRailPad.calibration.dto.RailCalibrationDtos.FileContentDto;
import com.sarthi.SRailPad.calibration.dto.RailCalibrationDtos.RegisterDto;
import com.sarthi.SRailPad.calibration.service.RailCalibrationService;
import com.sarthi.util.APIResponse;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Rail Pad plant calibration register (Mandatory Documents / Instruments / Gauges), kept per plant in the
 * rail_calibration_* tables; files in Azure Blob (sarthi-calibration-docs, railpad/ folder). The vendor uploads
 * and saves their plant's register; IEs read it. Identity comes from the login token.
 * Plant id is a query param everywhere: ids can contain ':' and '/' (e.g. ":41647/Kargi").
 */
@RestController
@RequestMapping("/api/railpad/calibration")
@RequiredArgsConstructor
public class RailCalibrationController {

    private final RailCalibrationService service;

    /** responseData is null when the plant has no register yet. */
    @GetMapping
    public ResponseEntity<APIResponse> getByPlant(@RequestParam String plantId) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.getByPlant(plantId)));
    }

    @PutMapping
    public ResponseEntity<APIResponse> save(@RequestBody RegisterDto request) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.save(request)));
    }

    /** kind = combined (PDF / ZIP, 10 MB) or item (PDF, 2 MB); returns { path, fileName } to put in the register. */
    @PostMapping("/upload")
    public ResponseEntity<APIResponse> upload(@RequestParam String plantId,
                                              @RequestParam(defaultValue = "item") String kind,
                                              @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.upload(plantId, file, "combined".equalsIgnoreCase(kind))));
    }

    /** Streams a file of the plant's saved register (inline, so PDFs open in the browser). */
    @GetMapping("/file")
    public ResponseEntity<byte[]> file(@RequestParam String plantId, @RequestParam String path) {
        FileContentDto file = service.getFile(plantId, path);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(file.fileName()).build().toString())
                .body(file.bytes());
    }
}
