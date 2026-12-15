package com.sarthi.superadmin.caseletter;

import com.sarthi.entity.UserMaster;
import com.sarthi.superadmin.SuperAdminTxnService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

/**
 * Super Admin – update a call's case letter by uploading the document directly. User always comes from the JWT.
 * The call dropdown reuses GET /api/super-admin/transactions/calls.
 */
@Slf4j
@RestController
@RequestMapping("/api/super-admin/case-letter")
@RequiredArgsConstructor
public class CaseLetterAdminController {

    private final CaseLetterAdminService service;
    private final SuperAdminTxnService superAdminTxnService;   // reuses the Super Admin role check

    @GetMapping("/{callNo}")
    public ResponseEntity<Object> details(@PathVariable String callNo) {
        return guarded(() -> service.details(callNo));
    }

    /** multipart: files (one or more PDFs, merged in order), remarks */
    @PostMapping(value = "/{callNo}/replace", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Object> replace(@PathVariable String callNo,
                                          @RequestParam("files") List<MultipartFile> files,
                                          @RequestParam("remarks") String remarks) {
        return guarded(() -> service.replace(callNo, files, remarks, currentUser()));
    }

    @GetMapping("/{callNo}/version/{docId}")
    public ResponseEntity<?> version(@PathVariable String callNo, @PathVariable Long docId) {
        UserMaster user = currentUser();
        if (user == null) return error(HttpStatus.UNAUTHORIZED, "Please log in again.");
        if (!superAdminTxnService.isSuperAdmin(user)) return error(HttpStatus.FORBIDDEN, "Only Super Admin can use this screen.");
        try {
            byte[] pdf = service.version(callNo, docId);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"Case_Letter_" + docId + ".pdf\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdf);
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (NoSuchElementException e) {
            return error(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (Exception e) {
            log.error("Case letter version view failed", e);
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Could not open the case letter.");
        }
    }

    private ResponseEntity<Object> guarded(Supplier<Object> action) {
        UserMaster user = currentUser();
        if (user == null) return error(HttpStatus.UNAUTHORIZED, "Please log in again.");
        if (!superAdminTxnService.isSuperAdmin(user)) return error(HttpStatus.FORBIDDEN, "Only Super Admin can use this screen.");
        try {
            return ResponseEntity.ok(Map.of("success", true, "data", action.get()));
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (NoSuchElementException e) {
            return error(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (Exception e) {
            log.error("Case letter update failed", e);
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. The case letter was not changed.");
        }
    }

    private static ResponseEntity<Object> error(HttpStatus s, String m) {
        return ResponseEntity.status(s).body(Map.of("success", false, "message", m == null ? "Error" : m));
    }

    private static UserMaster currentUser() {
        try {
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            if (a != null && a.getPrincipal() instanceof UserMaster u) return u;
        } catch (Exception ignored) { }
        return null;
    }
}
