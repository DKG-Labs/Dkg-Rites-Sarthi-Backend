package com.sarthi.SRailPad.annexure.controller;

import com.sarthi.SRailPad.annexure.service.RailpadAnnexureService;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * RPF (Rail Pad final call) annexures I–VIII — one GET per annexure, like the ERC /api/annexures.
 * Optional icNumber selects the IC header; the call no. is used when it is not given.
 */
@RestController
@RequestMapping("/api/railpad-annexures")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class RailpadAnnexureController {

    private final RailpadAnnexureService service;

    @GetMapping("/polymer-content/{callNo}")
    public ResponseEntity<Object> getPolymerContent(@PathVariable String callNo, @RequestParam(required = false) String icNumber) {
        log.info("Rail Pad Annexure-I (polymer content) for call {}", callNo);
        return ok(service.getPolymerContent(callNo, icNumber));
    }

    @GetMapping("/composition/{callNo}")
    public ResponseEntity<Object> getComposition(@PathVariable String callNo, @RequestParam(required = false) String icNumber) {
        log.info("Rail Pad Annexure-II (composition) for call {}", callNo);
        return ok(service.getComposition(callNo, icNumber));
    }

    @GetMapping("/visual/{callNo}")
    public ResponseEntity<Object> getVisual(@PathVariable String callNo, @RequestParam(required = false) String icNumber) {
        log.info("Rail Pad Annexure-III (visual) for call {}", callNo);
        return ok(service.getVisual(callNo, icNumber));
    }

    @GetMapping("/dimension/{callNo}")
    public ResponseEntity<Object> getDimension(@PathVariable String callNo, @RequestParam(required = false) String icNumber) {
        log.info("Rail Pad Annexure-IV (dimension) for call {}", callNo);
        return ok(service.getDimension(callNo, icNumber));
    }

    @GetMapping("/physical/{callNo}")
    public ResponseEntity<Object> getPhysical(@PathVariable String callNo, @RequestParam(required = false) String icNumber) {
        log.info("Rail Pad Annexure-V (physical properties) for call {}", callNo);
        return ok(service.getPhysical(callNo, icNumber));
    }

    @GetMapping("/resilience/{callNo}")
    public ResponseEntity<Object> getResilience(@PathVariable String callNo, @RequestParam(required = false) String icNumber) {
        log.info("Rail Pad Annexure-VI (resilience) for call {}", callNo);
        return ok(service.getResilience(callNo, icNumber));
    }

    @GetMapping("/adhesion/{callNo}")
    public ResponseEntity<Object> getAdhesion(@PathVariable String callNo, @RequestParam(required = false) String icNumber) {
        log.info("Rail Pad Annexure-VII (adhesion) for call {}", callNo);
        return ok(service.getAdhesion(callNo, icNumber));
    }

    @GetMapping("/nylon-cord-weight/{callNo}")
    public ResponseEntity<Object> getNylonCordWeight(@PathVariable String callNo, @RequestParam(required = false) String icNumber) {
        log.info("Rail Pad Annexure-VIII (nylon cord / weight) for call {}", callNo);
        return ok(service.getNylonCordWeight(callNo, icNumber));
    }

    @GetMapping("/itp/{callNo}")
    public ResponseEntity<Object> getItp(@PathVariable String callNo, @RequestParam(required = false) String icNumber) {
        log.info("Rail Pad ITP for call {}", callNo);
        return ok(service.getItp(callNo, icNumber));
    }

    /** IE names for process record created_by ids (Daily Report Annexure-A footer), max 50 ids. */
    @GetMapping("/user-names")
    public ResponseEntity<Object> getUserNames(@RequestParam java.util.List<Integer> ids) {
        return ok(service.getUserNames(ids));
    }

    private static ResponseEntity<Object> ok(Object data) {
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(data), HttpStatus.OK);
    }
}
