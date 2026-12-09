package com.sarthi.Sleeper.controller;

import com.sarthi.Sleeper.service.SleeperShiftAnnexureService;
import com.sarthi.util.ResponseBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Process annexure sheets for the Process IE's Annexure Daily Report. */
@RestController
@RequestMapping("/api/sleeper-shift-annexure")
public class SleeperShiftAnnexureController {

    private final SleeperShiftAnnexureService sleeperShiftAnnexureService;

    public SleeperShiftAnnexureController(SleeperShiftAnnexureService sleeperShiftAnnexureService) {
        this.sleeperShiftAnnexureService = sleeperShiftAnnexureService;
    }

    // Parameters are optional here so that a missing one comes back from the service as a 400 validation
    // message instead of the generic 500 the global handler gives a missing-parameter exception
    @GetMapping("/sheets")
    public ResponseEntity<Object> getSheets(
            @RequestParam(required = false) String plantId,
            @RequestParam(required = false) String vendorCode,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(required = false) String shifts) {

        return new ResponseEntity<>(
                ResponseBuilder.getSuccessResponse(
                        sleeperShiftAnnexureService.getSheets(plantId, vendorCode, fromDate, toDate, shifts)),
                HttpStatus.OK);
    }
}
