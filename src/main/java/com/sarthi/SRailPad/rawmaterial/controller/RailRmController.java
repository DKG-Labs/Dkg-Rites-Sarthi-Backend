package com.sarthi.SRailPad.rawmaterial.controller;

import com.sarthi.SRailPad.rawmaterial.entity.RailRmTransaction;
import com.sarthi.SRailPad.rawmaterial.service.RailRmService;
import com.sarthi.constant.AppConstant;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import com.sarthi.service.AzureBlobStorageService;
import com.sarthi.util.APIResponse;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.UUID;

/** Rail Pad Raw Material: Incoming / Consumption / Ledger (Vendor entry, Process IE verification). */
@RestController
@RequestMapping("/api/railpad/raw-material")
@RequiredArgsConstructor
public class RailRmController {

    private static final String DOC_CONTAINER = "sarthi-railpad-rm-docs";
    private static final long MAX_DOC_BYTES = 5L * 1024 * 1024;

    private final RailRmService service;
    private final AzureBlobStorageService storage;

    private static ResponseEntity<APIResponse> ok(Object o) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(o));
    }

    @GetMapping("/entries")
    public ResponseEntity<APIResponse> list(@RequestParam(required = false) String txnType,
                                            @RequestParam(required = false) String category,
                                            @RequestParam(required = false) String vendorCode,
                                            @RequestParam(required = false) String plantId,
                                            @RequestParam(required = false) String status) {
        return ok(service.list(txnType, category, vendorCode, plantId, status));
    }

    @PostMapping("/entries")
    public ResponseEntity<APIResponse> create(@RequestBody RailRmTransaction body, @RequestParam(required = false) String user) {
        return ok(service.create(body, user));
    }

    @PutMapping("/entries/{id}")
    public ResponseEntity<APIResponse> update(@PathVariable Long id, @RequestBody RailRmTransaction body,
                                              @RequestParam(required = false) String user) {
        return ok(service.update(id, body, user));
    }

    @DeleteMapping("/entries/{id}")
    public ResponseEntity<APIResponse> delete(@PathVariable Long id, @RequestParam(required = false) String user) {
        service.delete(id, user);
        return ok(null);
    }

    /** body: { action: VERIFY | RETURN_TO_VENDOR, remarks, user } */
    @PostMapping("/entries/{id}/action")
    public ResponseEntity<APIResponse> action(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return ok(service.action(id, body.get("action"), body.get("remarks"), body.get("user")));
    }

    @GetMapping("/summary")
    public ResponseEntity<APIResponse> summary(@RequestParam(required = false) String vendorCode,
                                               @RequestParam(required = false) String plantId) {
        return ok(service.summary(vendorCode, plantId));
    }

    @GetMapping("/ledger")
    public ResponseEntity<APIResponse> ledger(@RequestParam String category,
                                              @RequestParam(required = false) String vendorCode,
                                              @RequestParam(required = false) String plantId,
                                              @RequestParam(required = false) String subType) {
        return ok(service.ledger(category, vendorCode, plantId, subType));
    }

    @PostMapping("/upload-doc")
    public ResponseEntity<APIResponse> upload(@RequestParam("file") MultipartFile file) throws Exception {
        if (file == null || file.isEmpty()) throw invalid("Choose a PDF document");
        String name = file.getOriginalFilename() == null ? "rm_doc.pdf" : file.getOriginalFilename();
        if (!name.toLowerCase().endsWith(".pdf")) throw invalid("Document must be a PDF");
        if (file.getSize() > MAX_DOC_BYTES) throw invalid("Document must be 5 MB or smaller");
        String blobName = "railpad/rm/" + UUID.randomUUID() + "_" + name.replaceAll("[^a-zA-Z0-9._\\-]", "_");
        String url = storage.uploadFileBytes(file.getBytes(), blobName, DOC_CONTAINER);
        return ok(Map.of("url", url, "blobName", blobName));
    }

    @GetMapping("/doc/{id}")
    public ResponseEntity<byte[]> doc(@PathVariable Long id) {
        String url = service.get(id).getDocumentUrl();
        if (url == null || url.isBlank()) return ResponseEntity.notFound().build();
        int i = url.indexOf(DOC_CONTAINER + "/");
        String blob = i >= 0 ? url.substring(i + DOC_CONTAINER.length() + 1) : url;
        byte[] bytes = storage.downloadFileFromContainer(
                java.net.URLDecoder.decode(blob, java.nio.charset.StandardCharsets.UTF_8), DOC_CONTAINER);
        if (bytes == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"rm-entry-" + id + ".pdf\"")
                .body(bytes);
    }

    private static InvalidInputException invalid(String msg) {
        return new InvalidInputException(new ErrorDetails(AppConstant.INVALID_INPUT,
                AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION, msg));
    }
}
