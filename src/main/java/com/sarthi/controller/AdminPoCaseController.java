package com.sarthi.controller;

import com.sarthi.entity.UserMaster;
import com.sarthi.service.AdminPoCaseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;

/**
 * Admin / Super Admin endpoints to view POs and add or edit Case Number(s).
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/po-case")
@RequiredArgsConstructor
public class AdminPoCaseController {

    private final AdminPoCaseService service;

    @GetMapping
    public ResponseEntity<Object> list(
            @RequestParam(required = false, defaultValue = "") String q,
            @RequestParam(required = false, defaultValue = "all") String filter,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        return guarded(user -> service.listPos(q, filter, page, size));
    }

    @GetMapping("/{poHeaderId}")
    public ResponseEntity<Object> details(@PathVariable Long poHeaderId) {
        return guarded(user -> service.getPoDetails(poHeaderId));
    }

    @PutMapping("/{poHeaderId}")
    public ResponseEntity<Object> updateCaseNo(
            @PathVariable Long poHeaderId,
            @RequestBody Map<String, Object> body) {
        String caseNo = body != null && body.get("caseNo") != null ? String.valueOf(body.get("caseNo")) : null;
        String remarks = body != null && body.get("remarks") != null ? String.valueOf(body.get("remarks")) : null;
        return guarded(user -> service.updateCaseNo(poHeaderId, caseNo, remarks, user));
    }

    private ResponseEntity<Object> guarded(Function<UserMaster, Object> action) {
        UserMaster user = currentUser();
        if (user == null) {
            return error(HttpStatus.UNAUTHORIZED, "Please log in again.");
        }
        if (!service.isSuperAdmin(user)) {
            return error(HttpStatus.FORBIDDEN, "Only Super Admin can manage PO Case Numbers.");
        }
        try {
            return ResponseEntity.ok(Map.of("success", true, "data", action.apply(user)));
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (NoSuchElementException e) {
            return error(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (Exception e) {
            log.error("PO Case Number operation failed", e);
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Please try again.");
        }
    }

    private static ResponseEntity<Object> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("success", false, "message", message == null ? "Error" : message));
    }

    private static UserMaster currentUser() {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof UserMaster u) {
                return u;
            }
        } catch (Exception ignored) { }
        return null;
    }
}
