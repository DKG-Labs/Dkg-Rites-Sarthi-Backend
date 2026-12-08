package com.sarthi.railpaddrawing.controller;

import com.sarthi.railpaddrawing.service.RailPadDrawingService;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rail Pad drawing masters for every Rail Pad screen (vendor production / calls, IE process / final inspection).
 * Read-only here; Admin / Super Admin edits come in the admin controller (stage 5).
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/railpad/drawings")
public class RailPadDrawingController {

    private final RailPadDrawingService service;

    /** Pad types, GRSP / CGRSP drawings, NCRGRSP drawings with parts, production sub drawing list. */
    @GetMapping
    public ResponseEntity<Object> getAll() {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.getAll()));
    }
}
