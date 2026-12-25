package com.sarthi.itpobservation.controller;

import com.sarthi.itpobservation.dto.ItpObservationSaveRequest;
import com.sarthi.itpobservation.service.ItpObservationService;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** IE-edited ERC ITP observations: GET a call's edits, PUT to save, DELETE to reset one row. Stage: ER / EF. */
@RestController
@RequestMapping("/api/itp-observations")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class ItpObservationController {

    private final ItpObservationService service;

    @GetMapping("/{callNo}")
    public ResponseEntity<Object> getByCallNo(@PathVariable String callNo, @RequestParam String stage) {
        return ok(service.getByCallNo(callNo, stage));
    }

    @PutMapping("/{callNo}")
    public ResponseEntity<Object> save(@PathVariable String callNo, @RequestBody ItpObservationSaveRequest request) {
        return ok(service.save(callNo, request));
    }

    @DeleteMapping("/{callNo}/{rowKey}")
    public ResponseEntity<Object> reset(@PathVariable String callNo, @PathVariable String rowKey, @RequestParam String stage) {
        service.reset(callNo, stage, rowKey);
        return ok(null);
    }

    private static ResponseEntity<Object> ok(Object data) {
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(data), HttpStatus.OK);
    }
}
