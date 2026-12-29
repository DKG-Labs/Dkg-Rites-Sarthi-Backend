package com.sarthi.controller;

import com.sarthi.constant.AppConstant;
import com.sarthi.entity.UserMaster;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.UnauthorizedException;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.service.calibration.VendorCalibrationFileMigrationService;
import com.sarthi.util.APIResponse;
import com.sarthi.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Super Admin – one-time move of ERC / Sleeper calibration files from the DB to Azure Blob
 * (sarthi-calibration-docs, erc/ and sleeper/ folders). Start once after deploy; poll the status.
 */
@RestController
@RequestMapping("/api/super-admin/calibration-files")
@RequiredArgsConstructor
public class CalibrationFileMigrationController {

    private static final String SUPER_ADMIN = "Super Admin";

    private final VendorCalibrationFileMigrationService migrationService;
    private final UserMasterRepository userMasterRepository;

    @PostMapping("/move-to-blob")
    public ResponseEntity<APIResponse> start() {
        UserMaster user = requireSuperAdmin();
        boolean started = migrationService.tryStart(String.valueOf(user.getUserId()));
        if (started) migrationService.run();
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(started ? migrationService.status() : "A move is already running"));
    }

    @GetMapping("/move-to-blob/status")
    public ResponseEntity<APIResponse> status() {
        requireSuperAdmin();
        return ResponseEntity.ok(ResponseBuilder.getSuccessResponse(migrationService.status()));
    }

    private UserMaster requireSuperAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserMaster u && u.getUserId() != null) {
            List<String> roles = userMasterRepository.findRoleNamesByUserId(u.getUserId());
            if (roles != null && roles.stream().anyMatch(r -> r != null && SUPER_ADMIN.equals(r.trim()))) return u;
        }
        throw new UnauthorizedException(new ErrorDetails(AppConstant.UNAUTHORIZED_ACTION,
                AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION, "Only Super Admin can move calibration files"));
    }
}
