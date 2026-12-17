package com.sarthi.controller;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@RestController
@RequestMapping("/api/ibs-validation")
@CrossOrigin(origins = "*", maxAge = 3600)
@lombok.RequiredArgsConstructor
public class IbsValidationController {

    private final com.sarthi.bookset.BookSetUsageGuard bookSetGuard;

    @PostMapping("/validate-book-set")
    public ResponseEntity<?> validateBookSet(@RequestBody Map<String, Object> payload) {
        // Block a Book No + Set No already used on a different IC (any user), before asking IBS.
        Object ic = payload.remove("IC_NO");
        var conflict = bookSetGuard.findConflict(
                payload.get("BK_NO") == null ? null : String.valueOf(payload.get("BK_NO")),
                payload.get("SET_NO") == null ? null : String.valueOf(payload.get("SET_NO")),
                ic == null ? null : String.valueOf(ic));
        if (conflict.isPresent()) {
            return ResponseEntity.ok(Map.of(
                    "resultFlag", 0,
                    "message", bookSetGuard.conflictMessage(conflict.get())));
        }

        RestTemplate restTemplate = new RestTemplate();
        String url = "https://ritesinsp.com/IBS2MobileAPI/api/BookSetValidation/validate";
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);
        
        try {
            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);
            // Only an explicit IBS approval is remembered; saves / IC generation require it
            if (response.getStatusCode().is2xxSuccessful() && isIbsApproved(response.getBody())) {
                bookSetGuard.recordVerified(
                        payload.get("BK_NO") == null ? null : String.valueOf(payload.get("BK_NO")),
                        payload.get("SET_NO") == null ? null : String.valueOf(payload.get("SET_NO")),
                        ic == null ? null : String.valueOf(ic),
                        payload.get("EMP_NO") == null ? null : String.valueOf(payload.get("EMP_NO")));
            }
            return ResponseEntity.status(response.getStatusCode())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(response.getBody());
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"resultFlag\": 0, \"message\": \"Error connecting to RITES API: " + e.getMessage() + "\"}");
        }
    }

    /** Same success test the IC screens use: resultFlag 1, status SUCCESS or valid true. Unreadable body = not approved. */
    private static boolean isIbsApproved(String body) {
        if (body == null || body.isBlank()) return false;
        try {
            var node = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body);
            return node.path("resultFlag").asInt(0) == 1
                    || "SUCCESS".equalsIgnoreCase(node.path("status").asText(""))
                    || node.path("valid").asBoolean(false);
        } catch (Exception e) {
            return false;
        }
    }
}
