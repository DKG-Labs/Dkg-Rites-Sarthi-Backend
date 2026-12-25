package com.sarthi.SRailPad.itpobservation.controller;

import com.sarthi.SRailPad.itpobservation.dto.RailItpObservationDto;
import com.sarthi.SRailPad.itpobservation.service.RailItpObservationService;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** IE-edited Rail Pad (RPF) ITP observations: GET a call's edits, PUT to save (blank text resets a row). */
@RestController
@RequestMapping("/api/railpad-itp-observations")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class RailItpObservationController {

    private final RailItpObservationService service;

    @GetMapping("/{callNo}")
    public ResponseEntity<Object> getByCallNo(@PathVariable String callNo) {
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(service.getByCallNo(callNo)), HttpStatus.OK);
    }

    @PutMapping("/{callNo}")
    public ResponseEntity<Object> save(@PathVariable String callNo, @RequestBody List<RailItpObservationDto> observations) {
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(service.save(callNo, observations)), HttpStatus.OK);
    }
}
