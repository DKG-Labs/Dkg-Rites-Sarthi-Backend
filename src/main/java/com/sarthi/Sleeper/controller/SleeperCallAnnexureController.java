package com.sarthi.Sleeper.controller;

import com.sarthi.Sleeper.service.Impl.SleeperCallAnnexureService;
import com.sarthi.util.ResponseBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** ITP & annexure data (RM Annexures A-H, Final Annexures 1-4) for one Sleeper inspection call. */
@RestController
@RequestMapping("/api/sleeper-call-annexure")
public class SleeperCallAnnexureController {

    private final SleeperCallAnnexureService service;

    public SleeperCallAnnexureController(SleeperCallAnnexureService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<Object> get(@RequestParam(required = false) String callNo) {
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(service.getCallAnnexures(callNo)), HttpStatus.OK);
    }
}
