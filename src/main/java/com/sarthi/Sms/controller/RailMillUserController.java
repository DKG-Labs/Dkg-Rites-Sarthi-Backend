package com.sarthi.Sms.controller;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sarthi.Sms.service.UserLookupService;
import com.sarthi.Sms.util.SmsResponseBuilder;

@RestController
@RequestMapping("/sms/users")
public class RailMillUserController {

    private final UserLookupService userLookupService;

    public RailMillUserController(@Qualifier("railmillUserLookupService") UserLookupService userLookupService) {
        this.userLookupService = userLookupService;
    }

    /** RITES IE dropdown on rail-mill start-duty forms: active R Main IE / R Process IE users. */
    @GetMapping("/rail-ie")
    public ResponseEntity<Object> getRailIeUsers() {
        return ResponseEntity.ok(SmsResponseBuilder.getSuccessResponse(userLookupService.getRailIeUsersForDropdown()));
    }
}
