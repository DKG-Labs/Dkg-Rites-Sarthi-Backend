package com.sarthi.callvalue.controller;

import com.sarthi.callvalue.service.CallValueService;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Call value rule – read-only info for the Call Desk (value incl. GST + mapped IEs with Regular flag). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/call-value")
public class CallValueController {

    private final CallValueService callValueService;

    /** product = ERC | SLEEPER | RAIL_PAD */
    @GetMapping("/info")
    public ResponseEntity<Object> getInfo(@RequestParam String product, @RequestParam String callNo) {
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(
                callValueService.getCallValueInfo(product.trim().toUpperCase(), callNo)));
    }
}
