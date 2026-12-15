package com.sarthi.superadmin.inventory;

import com.sarthi.entity.UserMaster;
import com.sarthi.exception.BusinessException;
import com.sarthi.superadmin.SuperAdminTxnService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

/** Super Admin – edit any vendor's ERC inventory (TC + its heats). User always comes from the JWT. */
@Slf4j
@RestController
@RequestMapping("/api/super-admin/inventory")
@RequiredArgsConstructor
public class InventoryAdminController {

    private final InventoryAdminService service;
    private final SuperAdminTxnService superAdminTxnService;   // reuses the Super Admin role check

    @GetMapping("/vendors")
    public ResponseEntity<Object> vendors(@RequestParam(required = false) String q) {
        return guarded(() -> service.vendors(q));
    }

    @GetMapping("/tcs")
    public ResponseEntity<Object> tcs(@RequestParam String vendorCode,
                                      @RequestParam(required = false) String q,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "30") int size) {
        return guarded(() -> service.tcs(vendorCode, q, page, size));
    }

    @GetMapping("/tc")
    public ResponseEntity<Object> tc(@RequestParam String vendorCode, @RequestParam String tcNumber) {
        return guarded(() -> service.tc(vendorCode, tcNumber));
    }

    /** Body: { vendorCode, tcNumber, tc: {...}, tcFileBase64?, heats: [{ id, heatNumber, ... }], removeHeatIds: [], remarks } */
    @PutMapping("/tc")
    public ResponseEntity<Object> update(@RequestBody Map<String, Object> body) {
        return guarded(() -> service.update(body, currentUser()));
    }

    /** Body: { vendorCode, tcNumber, remarks } – deletes the TC with all its heats. */
    @PostMapping("/tc/delete")
    public ResponseEntity<Object> delete(@RequestBody Map<String, Object> body) {
        return guarded(() -> service.deleteTc((String) body.get("vendorCode"), (String) body.get("tcNumber"),
                (String) body.get("remarks"), currentUser()));
    }

    @GetMapping("/history")
    public ResponseEntity<Object> history(@RequestParam String vendorCode, @RequestParam String tcNumber) {
        return guarded(() -> service.history(vendorCode, tcNumber));
    }

    private ResponseEntity<Object> guarded(Supplier<Object> action) {
        UserMaster user = currentUser();
        if (user == null) return error(HttpStatus.UNAUTHORIZED, "Please log in again.");
        if (!superAdminTxnService.isSuperAdmin(user)) return error(HttpStatus.FORBIDDEN, "Only Super Admin can use this screen.");
        try {
            return ResponseEntity.ok(Map.of("success", true, "data", action.get()));
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (BusinessException e) {          // TC document checks
            return error(HttpStatus.BAD_REQUEST, e.getErrorDetails() != null ? e.getErrorDetails().getMessage() : "Invalid request.");
        } catch (NoSuchElementException e) {
            return error(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (IllegalStateException e) {
            return error(HttpStatus.CONFLICT, e.getMessage());
        } catch (Exception e) {
            log.error("Inventory admin change failed", e);
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Nothing was changed.");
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
