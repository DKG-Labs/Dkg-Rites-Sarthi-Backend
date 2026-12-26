package com.sarthi.icphoto.controller;

import com.sarthi.icphoto.dto.IcInspectionPhotoDto;
import com.sarthi.icphoto.service.IcInspectionPhotoService;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** IC inspection photo (one per IC, all products). IC numbers contain '/', so they travel as a query parameter. */
@RestController
@RequestMapping("/api/ic-photo")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class IcInspectionPhotoController {

    private final IcInspectionPhotoService service;

    @GetMapping
    public ResponseEntity<Object> get(@RequestParam String icNumber) {
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(service.getByIcNumber(icNumber)), HttpStatus.OK);
    }

    @PostMapping
    public ResponseEntity<Object> save(@RequestBody IcInspectionPhotoDto request) {
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(service.save(request)), HttpStatus.OK);
    }
}
