package com.sarthi.mapping.controller;

import com.sarthi.mapping.dto.MappingDtos.DeactivateRequest;
import com.sarthi.mapping.dto.MappingDtos.SaveRequest;
import com.sarthi.mapping.service.MappingMgmtService;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin -> Mapping Management. Admin-only (checked in the service); errors handled centrally. */
@RestController
@RequestMapping("/api/mapping-mgmt")
@RequiredArgsConstructor
public class MappingMgmtController {

    private final MappingMgmtService service;

    @GetMapping("/summary")
    public ResponseEntity<Object> summary() {
        return ok(service.summary());
    }

    @GetMapping("/register")
    public ResponseEntity<Object> register(@RequestParam String category,
                                           @RequestParam(required = false) String product,
                                           @RequestParam(required = false) String status,
                                           @RequestParam(required = false) String rio,
                                           @RequestParam(required = false) String q,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return ok(service.register(category, product, status, rio, q, page, size));
    }

    @GetMapping("/conflicts")
    public ResponseEntity<Object> conflicts(@RequestParam(required = false) String category,
                                            @RequestParam(required = false) String product,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        return ok(service.conflicts(category, product, page, size));
    }

    @GetMapping("/anchors")
    public ResponseEntity<Object> anchors(@RequestParam String category,
                                          @RequestParam(required = false) String product,
                                          @RequestParam(defaultValue = "A") String side,
                                          @RequestParam(required = false) String q,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "50") int size) {
        return ok(service.anchors(category, product, side, q, page, size));
    }

    @GetMapping("/candidates")
    public ResponseEntity<Object> candidates(@RequestParam String category,
                                             @RequestParam(required = false) String product,
                                             @RequestParam(defaultValue = "A") String side,
                                             @RequestParam String anchorId) {
        return ok(service.candidates(category, product, side, anchorId));
    }

    @PostMapping("/save")
    public ResponseEntity<Object> save(@RequestBody SaveRequest request) {
        return ok(service.save(request));
    }

    @PostMapping("/deactivate")
    public ResponseEntity<Object> deactivate(@RequestBody DeactivateRequest request) {
        return ok(service.deactivate(request));
    }

    @GetMapping("/entity")
    public ResponseEntity<Object> entity(@RequestParam String type, @RequestParam String id,
                                         @RequestParam(required = false) String product) {
        return ok(service.entity(type, id, product));
    }

    @GetMapping("/entity-options")
    public ResponseEntity<Object> entityOptions(@RequestParam String type,
                                                @RequestParam(required = false) String product,
                                                @RequestParam(required = false) String q) {
        return ok(service.entityOptions(type, product, q));
    }

    @GetMapping("/audit")
    public ResponseEntity<Object> audit(@RequestParam(required = false) String category,
                                        @RequestParam(required = false) String entity,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return ok(service.audit(category, entity, page, size));
    }

    private static ResponseEntity<Object> ok(Object data) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(data));
    }
}
