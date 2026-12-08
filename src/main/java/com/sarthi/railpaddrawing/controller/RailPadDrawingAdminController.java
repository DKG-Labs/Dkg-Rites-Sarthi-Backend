package com.sarthi.railpaddrawing.controller;

import com.sarthi.railpaddrawing.RailPadDrawingFamily;
import com.sarthi.railpaddrawing.dto.RailPadDrawingSaveRequest;
import com.sarthi.railpaddrawing.service.RailPadDrawingAdminService;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Admin / Super Admin: Rail Pad drawing masters. {family} = PAD_TYPE, GRSP, CGRSP, NCRGRSP, NCRGRSP_PART.
 * The role is checked in the service from the login (JWT), never from the request.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/railpad-drawings")
public class RailPadDrawingAdminController {

    private final RailPadDrawingAdminService service;

    @PostMapping("/{family}")
    public ResponseEntity<Object> add(@PathVariable RailPadDrawingFamily family, @RequestBody RailPadDrawingSaveRequest request) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(Map.of("id", service.save(family, null, request))));
    }

    @PutMapping("/{family}/{id}")
    public ResponseEntity<Object> edit(@PathVariable RailPadDrawingFamily family, @PathVariable long id,
                                       @RequestBody RailPadDrawingSaveRequest request) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(Map.of("id", service.save(family, id, request))));
    }

    @PatchMapping("/{family}/{id}/active")
    public ResponseEntity<Object> setActive(@PathVariable RailPadDrawingFamily family, @PathVariable long id,
                                            @RequestParam boolean active) {
        service.setActive(family, id, active);
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(Map.of("id", id, "active", active)));
    }

    @GetMapping("/history")
    public ResponseEntity<Object> history(@RequestParam(required = false) String family,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(service.history(family, page, size)));
    }
}
