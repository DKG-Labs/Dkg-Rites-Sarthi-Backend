package com.sarthi.admin.callmonitor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

/** Admin – All Calls: status, workflow transaction history and billing/payment. Read-only. */
@Slf4j
@RestController
@RequestMapping("/api/admin/call-monitor")
@RequiredArgsConstructor
public class CallMonitorController {

    private final CallMonitorService service;
    private final com.sarthi.service.Impl.IbsServiceImpl ibsService;

    /** Filters (all optional): fromDate, toDate (yyyy-MM-dd), product, callType, rio, vendor, ie, status, outcome, q, overdue, billed. */
    @GetMapping("/list")
    public ResponseEntity<Object> list(@RequestParam Map<String, String> filters,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "50") int size,
                                       @RequestParam(required = false) String sortBy,
                                       @RequestParam(defaultValue = "desc") String sortDir) {
        return guarded(() -> service.list(scope(), filters, page, size, sortBy, sortDir));
    }

    @GetMapping("/summary")
    public ResponseEntity<Object> summary(@RequestParam Map<String, String> filters) {
        return guarded(() -> service.summary(scope(), filters));
    }

    @GetMapping("/filters")
    public ResponseEntity<Object> filters() {
        return guarded(() -> service.filterOptions(scope()));
    }

    @GetMapping("/details")
    public ResponseEntity<Object> details(@RequestParam String callNo) {
        return guarded(() -> service.details(scope(), callNo));
    }

    @PostMapping("/refresh")
    public ResponseEntity<Object> refresh() {
        return guarded(() -> {
            service.refresh();
            return "Refreshed";
        });
    }

    /** Fetch billing status of one call live from the IBS Billing API, save it, and return the latest status. */
    @PostMapping("/refresh-billing")
    public ResponseEntity<Object> refreshBilling(@RequestParam String callNo) {
        return guarded(() -> {
            service.details(scope(), callNo);   // enforces access scope / call exists
            String status = ibsService.refreshBillingForCall(callNo);
            if (status == null) throw new NoSuchElementException("Call not yet sent to IBS – billing not available");
            service.refresh();
            return Map.of("callNo", callNo, "billingStatus", status);
        });
    }

    private ResponseEntity<Object> guarded(Supplier<Object> action) {
        try {
            return ResponseEntity.ok(Map.of("success", true, "data", action.get()));
        } catch (SecurityException e) {
            return error(HttpStatus.FORBIDDEN, e.getMessage());
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (NoSuchElementException e) {
            return error(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (Exception e) {
            log.error("Call monitor failed", e);
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Could not load call data. Please try again.");
        }
    }

    /** Access scope of the logged-in user (from the JWT), per SRS §6. */
    private CallMonitorService.Scope scope() {
        Object p = null;
        try {
            var a = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (a != null) p = a.getPrincipal();
        } catch (Exception ignored) { }
        return service.scopeFor(p instanceof com.sarthi.entity.UserMaster u ? u : null);
    }

    private static ResponseEntity<Object> error(HttpStatus s, String m) {
        return ResponseEntity.status(s).body(Map.of("success", false, "message", m == null ? "Error" : m));
    }
}
