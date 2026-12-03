package com.sarthi.controller;

import com.sarthi.dto.ChangePasswordRequest;
import com.sarthi.dto.SecuritySettingsRequest;
import com.sarthi.dto.UpdateProfileRequest;
import com.sarthi.dto.UserProfileResponse;
import com.sarthi.service.UserProfileService;
import com.sarthi.service.UserService;
import com.sarthi.util.APIResponse;
import com.sarthi.util.ResponseBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/profile")
@CrossOrigin(origins = "*", maxAge = 3600)
public class UserProfileController {

    private final UserProfileService userProfileService;
    private final UserService userService;

    @Autowired
    public UserProfileController(UserProfileService userProfileService, UserService userService) {
        this.userProfileService = userProfileService;
        this.userService = userService;
    }

    private String getAuthenticatedIdentifier() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new RuntimeException("User is not authenticated");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof com.sarthi.entity.UserMaster userMaster) {
            // The user id from the token is unique; USERNAME is the person's name and can repeat
            // (several "Ankit Kumar" accounts), which resolved another user's profile.
            if (userMaster.getUserId() != null) {
                return com.sarthi.service.Impl.UserProfileServiceImpl.USER_ID_PREFIX + userMaster.getUserId();
            }
            if (userMaster.getUsername() != null && !userMaster.getUsername().trim().isEmpty()) {
                return userMaster.getUsername().trim();
            }
            if (userMaster.getEmployeeCode() != null && !userMaster.getEmployeeCode().trim().isEmpty()) {
                return userMaster.getEmployeeCode().trim();
            }
            if (userMaster.getUserId() != null) {
                return String.valueOf(userMaster.getUserId());
            }
        }
        return authentication.getName();
    }

    @GetMapping
    public ResponseEntity<APIResponse> getUserProfile(@RequestParam(required = false) String empCode) {
        String identifier = (empCode != null && !empCode.trim().isEmpty()) ? empCode.trim() : getAuthenticatedIdentifier();
        UserProfileResponse profile = userProfileService.getUserProfile(identifier);
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(profile), HttpStatus.OK);
    }

    @PutMapping
    public ResponseEntity<APIResponse> updateProfile(@RequestBody UpdateProfileRequest request) {
        String identifier = getAuthenticatedIdentifier();
        UserProfileResponse updatedProfile = userProfileService.updateProfile(identifier, request);
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(updatedProfile), HttpStatus.OK);
    }

    @DeleteMapping("/account")
    public ResponseEntity<APIResponse> deactivateAccount() {
        String identifier = getAuthenticatedIdentifier();
        userProfileService.deactivateVendorAccount(identifier);
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse("Vendor account deactivated successfully."), HttpStatus.OK);
    }

    @GetMapping("/vendor-details")
    public ResponseEntity<APIResponse> getVendorDetails(@RequestParam String type) {
        UserProfileResponse profile = getCurrentVendorProfile(type);
        Object details = switch (normalizeVendorType(type)) {
            case "erc" -> userService.getErcVendorDetails(profile.getUserId());
            case "railpad" -> userService.getRailpadVendorDetails(profile.getUserId());
            case "sleeper" -> userService.getSleeperVendorDetails(profile.getUserId());
            default -> throw new IllegalArgumentException("Unsupported vendor type.");
        };
        clearPassword(details);
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(
                Map.of("vendorType", normalizeVendorType(type), "roleName", getVendorRoleName(profile, type),
                        "details", details)), HttpStatus.OK);
    }

    @PutMapping("/vendor-details/erc")
    public ResponseEntity<APIResponse> updateErcVendorDetails(
            @RequestBody com.sarthi.dto.ErcVendorCreationDto request) {
        UserProfileResponse profile = getCurrentVendorProfile("erc");
        com.sarthi.dto.ErcVendorCreationDto current =
                (com.sarthi.dto.ErcVendorCreationDto) userService.getErcVendorDetails(profile.getUserId());
        assertOwnedIds(
                current.getUnits() == null ? List.of() : current.getUnits().stream()
                        .map(com.sarthi.dto.ErcVendorUnitDto::getId).toList(),
                request.getUnits() == null ? List.of() : request.getUnits().stream()
                        .map(com.sarthi.dto.ErcVendorUnitDto::getId).toList());
        assertOwnedPoiCodes(current.getUnits(), request.getUnits());
        request.setUserId(profile.getUserId());
        request.setVendorCode(getVendorCode(profile));
        request.setStatus(profile.getUserStatus());
        request.setPassword(null);
        userService.createOrUpdateErcVendor(request);
        Object updated = userService.getErcVendorDetails(profile.getUserId());
        clearPassword(updated);
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(updated), HttpStatus.OK);
    }

    @PutMapping("/vendor-details/railpad")
    public ResponseEntity<APIResponse> updateRailpadVendorDetails(
            @RequestBody com.sarthi.dto.RailpadVendorCreationDto request) {
        UserProfileResponse profile = getCurrentVendorProfile("railpad");
        com.sarthi.dto.RailpadVendorCreationDto current =
                (com.sarthi.dto.RailpadVendorCreationDto) userService.getRailpadVendorDetails(profile.getUserId());
        assertOwnedIds(
                current.getUnitId() == null ? List.of() : List.of(current.getUnitId()),
                request.getUnitId() == null ? List.of() : List.of(request.getUnitId()));
        assertOwnedIds(current.getPlants() == null ? List.of() : current.getPlants().stream()
                        .map(com.sarthi.dto.RailVendorPlantDto::getId).toList(),
                request.getPlants() == null ? List.of() : request.getPlants().stream()
                        .map(com.sarthi.dto.RailVendorPlantDto::getId).toList());
        request.setUserId(profile.getUserId());
        request.setVendorCode(getVendorCode(profile));
        request.setStatus(profile.getUserStatus());
        request.setPassword(null);
        userService.createOrUpdateRailpadVendor(request);
        Object updated = userService.getRailpadVendorDetails(profile.getUserId());
        clearPassword(updated);
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(updated), HttpStatus.OK);
    }

    @PutMapping("/vendor-details/sleeper")
    public ResponseEntity<APIResponse> updateSleeperVendorDetails(
            @RequestBody com.sarthi.dto.SleeperVendorCreationDto request) {
        UserProfileResponse profile = getCurrentVendorProfile("sleeper");
        com.sarthi.dto.SleeperVendorCreationDto current =
                (com.sarthi.dto.SleeperVendorCreationDto) userService.getSleeperVendorDetails(profile.getUserId());
        assertOwnedIds(
                current.getUnitId() == null ? List.of() : List.of(current.getUnitId()),
                request.getUnitId() == null ? List.of() : List.of(request.getUnitId()));
        assertOwnedIds(current.getPlants() == null ? List.of() : current.getPlants().stream()
                        .map(com.sarthi.dto.SleeperVendorPlantDto::getId).toList(),
                request.getPlants() == null ? List.of() : request.getPlants().stream()
                        .map(com.sarthi.dto.SleeperVendorPlantDto::getId).toList());
        request.setUserId(profile.getUserId());
        request.setVendorCode(getVendorCode(profile));
        request.setStatus(profile.getUserStatus());
        request.setPassword(null);
        userService.createOrUpdateSleeperVendor(request);
        Object updated = userService.getSleeperVendorDetails(profile.getUserId());
        clearPassword(updated);
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(updated), HttpStatus.OK);
    }

    private UserProfileResponse getCurrentVendorProfile(String requestedType) {
        String type = normalizeVendorType(requestedType);
        UserProfileResponse profile = userProfileService.getUserProfile(getAuthenticatedIdentifier());
        String roles = profile.getAssignedRoles() != null && !profile.getAssignedRoles().isBlank()
                ? profile.getAssignedRoles() : profile.getActiveRole();
        boolean hasExpectedRole = roles != null && switch (type) {
            case "erc" -> hasRole(roles, "Vendor") || hasRole(roles, "ERC Vendor");
            case "railpad" -> hasRole(roles, "Rail Vendor") || hasRole(roles, "Railpad Vendor");
            case "sleeper" -> hasRole(roles, "Sleeper Vendor");
            default -> false;
        };
        if (!hasExpectedRole) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "This vendor profile does not match your account role.");
        }
        return profile;
    }

    private boolean hasRole(String roles, String expectedRole) {
        return java.util.Arrays.stream(roles.split(","))
                .map(String::trim)
                .anyMatch(role -> role.equalsIgnoreCase(expectedRole));
    }

    private String getVendorRoleName(UserProfileResponse profile, String type) {
        String assignedRoles = profile.getAssignedRoles();
        if (assignedRoles != null && !assignedRoles.isBlank()) {
            List<String> roles = java.util.Arrays.stream(assignedRoles.split(","))
                    .map(String::trim).toList();
            for (String role : roles) {
                if ((type.equals("erc") && (role.equalsIgnoreCase("Vendor") || role.equalsIgnoreCase("ERC Vendor")))
                        || (type.equals("railpad") && (role.equalsIgnoreCase("Rail Vendor") || role.equalsIgnoreCase("Railpad Vendor")))
                        || (type.equals("sleeper") && role.equalsIgnoreCase("Sleeper Vendor"))) {
                    return switch (type) {
                        case "erc" -> "ERC Vendor";
                        case "railpad" -> "Railpad Vendor";
                        case "sleeper" -> "Sleeper Vendor";
                        default -> role;
                    };
                }
            }
        }
        return switch (type) {
            case "erc" -> "ERC Vendor";
            case "railpad" -> "Railpad Vendor";
            case "sleeper" -> "Sleeper Vendor";
            default -> profile.getActiveRole();
        };
    }

    private String normalizeVendorType(String type) {
        if (type == null) {
            throw new IllegalArgumentException("Vendor type is required.");
        }
        String normalized = type.trim().toLowerCase();
        if (!Set.of("erc", "railpad", "sleeper").contains(normalized)) {
            throw new IllegalArgumentException("Unsupported vendor type.");
        }
        return normalized;
    }

    private String getVendorCode(UserProfileResponse profile) {
        String code = profile.getEmployeeCode();
        if (code == null || code.isBlank()) {
            code = profile.getLoginId();
        }
        if (code == null || code.isBlank()) {
            throw new IllegalStateException("Vendor code is missing from the authenticated profile.");
        }
        return code;
    }

    private void assertOwnedIds(List<Long> existingIds, List<Long> requestedIds) {
        Set<Long> ownedIds = existingIds.stream().filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        boolean containsForeignId = requestedIds.stream().filter(java.util.Objects::nonNull)
                .anyMatch(id -> !ownedIds.contains(id));
        if (containsForeignId) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Profile update contains a unit or plant that does not belong to this vendor.");
        }
    }

    private void assertOwnedPoiCodes(List<com.sarthi.dto.ErcVendorUnitDto> existingUnits,
                                    List<com.sarthi.dto.ErcVendorUnitDto> requestedUnits) {
        Set<String> ownedPoiCodes = (existingUnits == null ? List.<com.sarthi.dto.ErcVendorUnitDto>of() : existingUnits)
                .stream().map(com.sarthi.dto.ErcVendorUnitDto::getPoiCode)
                .filter(code -> code != null && !code.isBlank()).collect(Collectors.toSet());
        boolean containsForeignCode = (requestedUnits == null ? List.<com.sarthi.dto.ErcVendorUnitDto>of() : requestedUnits)
                .stream().map(com.sarthi.dto.ErcVendorUnitDto::getPoiCode)
                .anyMatch(code -> code != null && !code.isBlank() && !ownedPoiCodes.contains(code));
        if (containsForeignCode) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Profile update contains a unit that does not belong to this vendor.");
        }
    }

    private void clearPassword(Object details) {
        if (details instanceof com.sarthi.dto.ErcVendorCreationDto dto) {
            dto.setPassword(null);
        } else if (details instanceof com.sarthi.dto.RailpadVendorCreationDto dto) {
            dto.setPassword(null);
        } else if (details instanceof com.sarthi.dto.SleeperVendorCreationDto dto) {
            dto.setPassword(null);
        }
    }

    // Step 1: check the passwords, then SMS an OTP to the registered mobile
    @PostMapping("/change-password/request-otp")
    public ResponseEntity<APIResponse> requestChangePasswordOtp(@RequestBody ChangePasswordRequest request) {
        String identifier = getAuthenticatedIdentifier();
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse(
                userProfileService.requestChangePasswordOtp(identifier, request)), HttpStatus.OK);
    }

    // Step 2: change the password (requires transactionId + otp from step 1)
    @PostMapping("/change-password")
    public ResponseEntity<APIResponse> changePassword(@RequestBody ChangePasswordRequest request) {
        String identifier = getAuthenticatedIdentifier();
        userProfileService.changePassword(identifier, request);
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse("Password updated successfully."), HttpStatus.OK);
    }

    @PutMapping("/security-settings")
    public ResponseEntity<APIResponse> updateSecuritySettings(@RequestBody SecuritySettingsRequest request) {
        String identifier = getAuthenticatedIdentifier();
        userProfileService.updateSecuritySettings(identifier, request);
        return new ResponseEntity<>(ResponseBuilder.getSuccessResponse("Security settings updated successfully."), HttpStatus.OK);
    }
}
