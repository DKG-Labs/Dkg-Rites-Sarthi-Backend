package com.sarthi.rejectioncharge.controller;

import com.sarthi.rejectioncharge.dto.RejectionTestChargeDto;
import com.sarthi.rejectioncharge.service.RejectionTestChargeService;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** IE test charges for fully rejected calls (all products); used in the IBS rejection charge. */
@RestController
@RequestMapping("/api/rejection-test-charges")
@RequiredArgsConstructor
public class RejectionTestChargeController {

    private final RejectionTestChargeService service;

    @GetMapping
    public ResponseEntity<Object> get(@RequestParam String callNumber) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.get(callNumber)));
    }

    @PostMapping
    public ResponseEntity<Object> save(@RequestBody RejectionTestChargeDto dto) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.save(dto)));
    }
}
