package com.sarthi.ercmonthlyreport.controller;

import com.sarthi.ercmonthlyreport.service.MonthlyReportUploadService;
import com.sarthi.util.APIResponse;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** Railway Dashboard → Monthly Report → Year → Month: uploaded (modified) report versions. */
@RestController
@RequestMapping("/api/monthly-report/upload")
@RequiredArgsConstructor
public class MonthlyReportUploadController {

    private final MonthlyReportUploadService service;

    /** RITES Admin: upload a new version (PDF / PPT / PPTX, max 5 MB). */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse upload(@RequestParam String product, @RequestParam int year, @RequestParam int month,
                              @RequestPart("file") MultipartFile file,
                              @RequestParam(required = false) String remarks) {
        return ResponseBuilder.getSuccessResponse(service.upload(product, year, month, file, remarks));
    }

    /** Active version + history of the month. */
    @GetMapping
    public APIResponse month(@RequestParam String product, @RequestParam int year, @RequestParam int month) {
        return ResponseBuilder.getSuccessResponse(service.getMonth(product, year, month));
    }

    /** Months (1-12) of the year that have an upload. */
    @GetMapping("/status")
    public APIResponse status(@RequestParam String product, @RequestParam int year) {
        return ResponseBuilder.getSuccessResponse(service.uploadedMonths(product, year));
    }

    /** Stream one version; download=true → attachment, otherwise inline. */
    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> file(@PathVariable long id, @RequestParam String product,
                                       @RequestParam(defaultValue = "false") boolean download) {
        MonthlyReportUploadService.FileContent f = service.getFile(product, id);
        ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(f.fileName(), StandardCharsets.UTF_8).build();
        // A version's file never changes (a new upload is a new id): the browser may keep it privately for a day
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePrivate())
                .contentType(MediaType.parseMediaType(f.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(f.bytes());
    }

    /** RITES Admin: soft delete a version. */
    @DeleteMapping("/{id}")
    public APIResponse delete(@PathVariable long id, @RequestParam String product) {
        return ResponseBuilder.getSuccessResponse(service.delete(product, id));
    }
}
