package com.sarthi.service.Impl;

import com.sarthi.dto.ChangePasswordRequest;
import com.sarthi.dto.SecuritySettingsRequest;
import com.sarthi.dto.UpdateProfileRequest;
import com.sarthi.dto.UserProfileResponse;
import com.sarthi.entity.UserMaster;
import com.sarthi.entity.UserProfileAuditLog;
import com.sarthi.entity.UserRoleMaster;
import com.sarthi.entity.RoleMaster;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.repository.IeProfileRepository;
import com.sarthi.repository.RioUserRepository;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.repository.UserProfileAuditRepository;
import com.sarthi.repository.UserRoleMasterRepository;
import com.sarthi.repository.RoleMasterRepository;
import com.sarthi.service.UserProfileService;
import com.sarthi.util.RioUtil;
import com.sarthi.constant.AppConstant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserProfileServiceImpl implements UserProfileService {

    /** Prefix of the identifier that carries the logged-in user's unique user id (USERNAME can repeat). */
    public static final String USER_ID_PREFIX = "uid:";

    private final UserMasterRepository userMasterRepository;
    private final UserProfileAuditRepository userProfileAuditRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserRoleMasterRepository userRoleMasterRepository;
    private final RoleMasterRepository roleMasterRepository;

    // OTP for password change: reuses the login OTP service (SMS + login_otp table, same rules as login)
    @Autowired
    private OtpService otpService;
    @Autowired
    private com.sarthi.repository.mfa.LoginOtpRepository loginOtpRepository;
    @Autowired(required = false)
    private IeProfileRepository ieProfileRepository;
    @Autowired(required = false)
    private RioUserRepository rioUserRepository;
    @Autowired(required = false)
    private com.sarthi.repository.VendorMasterRepository vendorMasterRepository;
    @Autowired(required = false)
    private com.sarthi.repository.PincodePoIMappingRepository pincodePoIMappingRepository;
    @Autowired(required = false)
    private com.sarthi.Sleeper.repository.VendorPlantRepository vendorPlantRepository;
    @Autowired(required = false)
    private com.sarthi.SRailPad.repository.RailVendorPlantsRepository railVendorPlantsRepository;
    @Autowired(required = false)
    private com.sarthi.repository.IeFieldsMappingRepository ieFieldsMappingRepository;

    @Autowired
    public UserProfileServiceImpl(UserMasterRepository userMasterRepository,
                                  UserProfileAuditRepository userProfileAuditRepository,
                                  PasswordEncoder passwordEncoder,
                                  UserRoleMasterRepository userRoleMasterRepository,
                                  RoleMasterRepository roleMasterRepository) {
        this.userMasterRepository = userMasterRepository;
        this.userProfileAuditRepository = userProfileAuditRepository;
        this.passwordEncoder = passwordEncoder;
        this.userRoleMasterRepository = userRoleMasterRepository;
        this.roleMasterRepository = roleMasterRepository;
    }

    /** Audit name: the identifier passed in, or the user's employee code / name when it is the internal user-id form. */
    private static String updatedByOf(UserMaster user, String identifier) {
        if (identifier == null || !identifier.startsWith(USER_ID_PREFIX)) return identifier;
        if (user.getEmployeeCode() != null && !user.getEmployeeCode().isBlank()) return user.getEmployeeCode();
        return user.getUsername() != null ? user.getUsername() : String.valueOf(user.getUserId());
    }

    private UserMaster getUserByUsernameOrEmpCode(String identifier) {
        if (identifier == null || identifier.trim().isEmpty()) {
            throw new BusinessException(new ErrorDetails(
                    404, 404, "ERROR", "User identifier cannot be empty"));
        }

        String trimmed = identifier.trim();

        // Logged-in user, identified by the unique user id from the token (see UserProfileController)
        if (trimmed.startsWith(USER_ID_PREFIX)) {
            try {
                Integer uid = Integer.valueOf(trimmed.substring(USER_ID_PREFIX.length()));
                return userMasterRepository.findByUserId(uid)
                        .orElseThrow(() -> new BusinessException(new ErrorDetails(
                                404, 404, "ERROR", "User profile not found for user id " + uid)));
            } catch (NumberFormatException e) {
                throw new BusinessException(new ErrorDetails(404, 404, "ERROR", "Invalid user id"));
            }
        }

        // Prefer the login name used by authentication so a repeated employee code cannot resolve
        // another account.
        java.util.Optional<UserMaster> userByUsername = userMasterRepository.findFirstByUserName(trimmed);
        if (userByUsername.isPresent()) {
            return userByUsername.get();
        }

        // Try numeric userId before employee-code fallback.
        try {
            Integer uid = Integer.valueOf(trimmed);
            java.util.Optional<UserMaster> userById = userMasterRepository.findByUserId(uid);
            if (userById.isPresent()) {
                return userById.get();
            }
        } catch (NumberFormatException ignored) {
            // Not a numeric userId, proceed to employee-code lookup.
        }

        // Fallback for callers that identify users by employee code.
        return userMasterRepository.findFirstByEmployeeCode(trimmed)
                .orElseThrow(() -> new BusinessException(new ErrorDetails(
                        404, 404, "ERROR", "User profile not found for " + identifier)));
    }

    @Override
    public UserProfileResponse getUserProfile(String username) {
        UserMaster user = getUserByUsernameOrEmpCode(username);

        UserProfileResponse response = new UserProfileResponse();
        response.setUserId(user.getUserId());
        response.setLoginId(user.getUsername());
        response.setFullName(user.getFullName());
        response.setEmployeeNumber(user.getEmployeeCode());
        response.setShortName(user.getShortName());
        response.setDesignation(user.getDesignation());
        response.setDiscipline(user.getDiscipline());
        response.setDepartment(user.getDiscipline() != null ? user.getDiscipline() : user.getProductType());
        response.setOrganization("RITES"); // Or map from entity if available
        String resolvedRio = RioUtil.resolveSingleUserRio(user, ieProfileRepository, rioUserRepository);
        response.setRegion(resolvedRio != null ? resolvedRio : user.getRio());
        response.setOfficeLocation(user.getZonalRly());
        response.setRegisteredMobileNumber(user.getMobileNumber());
        response.setAlternateMobileNumber(user.getAlternateMobileNumber());
        response.setEmailAddress(user.getEmail());
        response.setProfilePhotoPath(user.getProfilePhotoPath());
        // Fetch assigned roles from UserRoleMaster
        List<UserRoleMaster> userRoles = userRoleMasterRepository.findByUserId(user.getUserId());
        String assignedRoles = userRoles.stream()
                .map(ur -> roleMasterRepository.findByRoleId(ur.getRoleId())
                        .map(RoleMaster::getRoleName)
                        .orElse(""))
                .map(this::normalizeProfileRoleNames)
                .filter(name -> !name.isEmpty())
                .collect(Collectors.joining(", "));
        
        response.setAssignedRoles(assignedRoles.isEmpty()
                ? normalizeProfileRoleNames(user.getRoleName())
                : assignedRoles);
        response.setActiveRole(normalizeProfileRoleNames(user.getRoleName())); // In future, determine active role from context
        response.setUserStatus(user.getStatus() != null ? user.getStatus() : AppConstant.USER_STATUS);
        response.setAccountCreationDate(user.getCreatedDate() != null ? user.getCreatedDate().toString() : "");
        response.setLastLoginDate(user.getLastLoginDate() != null ? user.getLastLoginDate().toString() : "");
        response.setNotificationPreferences(user.getNotificationPreferences());
        response.setLoginSecurityEnabled(user.getLoginSecurityEnabled());
        
        response.setDateOfBirth(user.getDateOfBirth());
        response.setEmployeeCode(user.getEmployeeCode());
        response.setRitesEmployeeCode(user.getRitesEmployeeCode() != null ? String.valueOf(user.getRitesEmployeeCode()) : "");
        response.setEmploymentType(user.getEmploymentType());
        response.setProductType(user.getProductType());
        response.setZonalRailway(user.getZonalRly());

        enrichVendorProfileFallbacks(user, response);
        
        return response;
    }

    private void enrichVendorProfileFallbacks(UserMaster user, UserProfileResponse response) {
        String rolesCombined = ((response.getAssignedRoles() != null ? response.getAssignedRoles() : "") + " "
                + (response.getActiveRole() != null ? response.getActiveRole() : "")).toLowerCase();
        if (!rolesCombined.contains("vendor")) {
            return;
        }

        String codeHint = user.getEmployeeCode() != null && !user.getEmployeeCode().isBlank()
                ? user.getEmployeeCode().trim()
                : (user.getUsername() != null ? user.getUsername().trim() : "");
        String rawCode = codeHint.replaceFirst("^:", "");
        String colonCode = rawCode.isEmpty() ? "" : ":" + rawCode;

        if ((response.getFullName() == null || response.getFullName().isBlank() || response.getFullName().startsWith(":"))
                && vendorMasterRepository != null && !rawCode.isEmpty()) {
            vendorMasterRepository.findByVendorCode(colonCode)
                    .or(() -> vendorMasterRepository.findByVendorCode(rawCode))
                    .map(com.sarthi.entity.VendorMaster::getVendorName)
                    .filter(name -> name != null && !name.isBlank())
                    .ifPresent(response::setFullName);
        }

        if ((response.getRegisteredMobileNumber() == null || response.getRegisteredMobileNumber().isBlank())
                && !rawCode.isEmpty()) {
            String fallbackPhone = findFallbackVendorPhone(user.getUserId(), colonCode, rawCode);
            if (fallbackPhone != null && !fallbackPhone.isBlank()) {
                response.setRegisteredMobileNumber(fallbackPhone);
            }
        }

        if ((response.getRegion() == null || response.getRegion().isBlank()) && !rawCode.isEmpty()) {
            String fallbackRio = findFallbackVendorRegion(user.getUserId(), colonCode, rawCode);
            if (fallbackRio != null && !fallbackRio.isBlank()) {
                response.setRegion(fallbackRio);
            }
        }
    }

    private String findFallbackVendorPhone(Integer userId, String colonCode, String rawCode) {
        if (pincodePoIMappingRepository != null) {
            String phone = pincodePoIMappingRepository.findByVendorCodeWithColonHandling(colonCode).stream()
                    .map(com.sarthi.entity.PincodePoIMapping::getContactPersonNumber)
                    .filter(p -> p != null && !p.isBlank())
                    .findFirst().orElse(null);
            if (phone != null) return phone;
        }
        if (railVendorPlantsRepository != null) {
            java.util.List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> rvp = userId != null
                    ? railVendorPlantsRepository.findByVendorId(userId.longValue())
                    : java.util.List.of();
            if (rvp == null || rvp.isEmpty()) {
                rvp = railVendorPlantsRepository.findByVendorCode(colonCode);
            }
            if (rvp == null || rvp.isEmpty()) {
                rvp = railVendorPlantsRepository.findByVendorCode(rawCode);
            }
            if (rvp != null) {
                String phone = rvp.stream()
                        .map(com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants::getContactPersonNumber)
                        .filter(p -> p != null && !p.isBlank())
                        .findFirst().orElse(null);
                if (phone != null) return phone;
            }
        }
        if (vendorPlantRepository != null) {
            java.util.List<com.sarthi.Sleeper.entity.VendorPlant> vp = userId != null
                    ? vendorPlantRepository.findByVendorId(userId.longValue())
                    : java.util.List.of();
            if (vp == null || vp.isEmpty()) {
                vp = vendorPlantRepository.findByVendorCode(colonCode);
            }
            if (vp == null || vp.isEmpty()) {
                vp = vendorPlantRepository.findByVendorCode(rawCode);
            }
            if (vp != null) {
                return vp.stream()
                        .map(com.sarthi.Sleeper.entity.VendorPlant::getContactPersonNumber)
                        .filter(p -> p != null && !p.isBlank())
                        .findFirst().orElse(null);
            }
        }
        return null;
    }

    private String findFallbackVendorRegion(Integer userId, String colonCode, String rawCode) {
        java.util.LinkedHashSet<String> rios = new java.util.LinkedHashSet<>();
        if (pincodePoIMappingRepository != null && ieFieldsMappingRepository != null) {
            pincodePoIMappingRepository.findByVendorCodeWithColonHandling(colonCode).forEach(u -> {
                if (u.getPinCode() != null && !u.getPinCode().isBlank()) {
                    ieFieldsMappingRepository.findFirstByPinCodeAndProduct(u.getPinCode().trim(), "ERC")
                            .map(com.sarthi.entity.IEFieldsMapping::getRio)
                            .filter(r -> r != null && !r.isBlank())
                            .ifPresent(r -> rios.add(r.trim()));
                }
            });
        }
        if (railVendorPlantsRepository != null) {
            java.util.List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> rvp = userId != null
                    ? railVendorPlantsRepository.findByVendorId(userId.longValue())
                    : java.util.List.of();
            if (rvp == null || rvp.isEmpty()) {
                rvp = railVendorPlantsRepository.findByVendorCode(colonCode);
            }
            if (rvp != null) {
                rvp.stream().map(com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants::getRio)
                        .filter(r -> r != null && !r.isBlank()).forEach(r -> rios.add(r.trim()));
            }
        }
        if (vendorPlantRepository != null) {
            java.util.List<com.sarthi.Sleeper.entity.VendorPlant> vp = userId != null
                    ? vendorPlantRepository.findByVendorId(userId.longValue())
                    : java.util.List.of();
            if (vp == null || vp.isEmpty()) {
                vp = vendorPlantRepository.findByVendorCode(colonCode);
            }
            if (vp != null) {
                vp.stream().map(com.sarthi.Sleeper.entity.VendorPlant::getRio)
                        .filter(r -> r != null && !r.isBlank()).forEach(r -> rios.add(r.trim()));
            }
        }
        return String.join(", ", rios);
    }

    private String normalizeProfileRoleNames(String roleNames) {
        if (roleNames == null || roleNames.trim().isEmpty()) {
            return "";
        }
        return java.util.Arrays.stream(roleNames.split(","))
                .map(String::trim)
                .map(role -> role.equalsIgnoreCase("Rail Vendor")
                        || role.equalsIgnoreCase("Rail Pad Vendor")
                        || role.equalsIgnoreCase("Railpad Vendor")
                        ? "Railpad Vendor"
                        : role)
                .collect(Collectors.joining(", "));
    }

    @Override
    public UserProfileResponse updateProfile(String username, UpdateProfileRequest request) {
        UserMaster user = getUserByUsernameOrEmpCode(username);

        java.util.List<String> modifiedFieldsList = new java.util.ArrayList<>();
        java.util.Map<String, String> oldValuesMap = new java.util.HashMap<>();
        java.util.Map<String, String> newValuesMap = new java.util.HashMap<>();

        if (request.getMobileNumber() != null && !request.getMobileNumber().trim().isEmpty()) {
            if (!java.util.Objects.equals(user.getMobileNumber(), request.getMobileNumber())) {
                modifiedFieldsList.add("Mobile");
                oldValuesMap.put("Mobile", String.valueOf(user.getMobileNumber()));
                newValuesMap.put("Mobile", String.valueOf(request.getMobileNumber()));
                user.setMobileNumber(request.getMobileNumber());
            }
        }
        
        if (!java.util.Objects.equals(user.getAlternateMobileNumber(), request.getAlternateMobileNumber())) {
            modifiedFieldsList.add("AltMobile");
            oldValuesMap.put("AltMobile", String.valueOf(user.getAlternateMobileNumber()));
            newValuesMap.put("AltMobile", String.valueOf(request.getAlternateMobileNumber()));
            user.setAlternateMobileNumber(request.getAlternateMobileNumber());
        }
        
        if (request.getEmailAddress() != null && !request.getEmailAddress().trim().isEmpty()) {
            if (!java.util.Objects.equals(user.getEmail(), request.getEmailAddress())) {
                modifiedFieldsList.add("Email");
                oldValuesMap.put("Email", String.valueOf(user.getEmail()));
                newValuesMap.put("Email", String.valueOf(request.getEmailAddress()));
                user.setEmail(request.getEmailAddress());
            }
        }
        
        if (request.getDesignation() != null) {
            if (!java.util.Objects.equals(user.getDesignation(), request.getDesignation())) {
                modifiedFieldsList.add("Designation");
                oldValuesMap.put("Designation", String.valueOf(user.getDesignation()));
                newValuesMap.put("Designation", String.valueOf(request.getDesignation()));
                user.setDesignation(request.getDesignation());
            }
        }
        
        if (!java.util.Objects.equals(user.getNotificationPreferences(), request.getNotificationPreferences())) {
            modifiedFieldsList.add("NotificationPref");
            oldValuesMap.put("NotificationPref", String.valueOf(user.getNotificationPreferences()));
            newValuesMap.put("NotificationPref", String.valueOf(request.getNotificationPreferences()));
            user.setNotificationPreferences(request.getNotificationPreferences());
        }
        
        if (request.getProfilePhotoPath() != null) {
            if (!java.util.Objects.equals(user.getProfilePhotoPath(), request.getProfilePhotoPath())) {
                modifiedFieldsList.add("ProfilePhoto");
                oldValuesMap.put("ProfilePhoto", user.getProfilePhotoPath() != null ? "[OLD IMAGE DATA]" : "[NONE]");
                newValuesMap.put("ProfilePhoto", "[NEW IMAGE DATA]");
                user.setProfilePhotoPath(request.getProfilePhotoPath());
            }
        }

        if (!modifiedFieldsList.isEmpty()) {
            user.setUpdatedBy(updatedByOf(user, username));
            user.setUpdatedDate(LocalDateTime.now());
            userMasterRepository.save(user);

            String modifiedFieldsStr = String.join(", ", modifiedFieldsList);
            logAudit(user.getUserId(), "UPDATE_PROFILE", modifiedFieldsStr, oldValuesMap.toString(), newValuesMap.toString());
        }

        return getUserProfile(username);
    }

    @Override
    @Transactional
    public void deactivateVendorAccount(String username) {
        UserMaster user = getUserByUsernameOrEmpCode(username);
        boolean isVendor = user.getRoleName() != null
                && java.util.Arrays.stream(user.getRoleName().split(","))
                .map(String::trim)
                .anyMatch(role -> role.equalsIgnoreCase("Vendor")
                        || role.equalsIgnoreCase("Rail Vendor")
                        || role.equalsIgnoreCase("Railpad Vendor")
                        || role.equalsIgnoreCase("Sleeper Vendor"));
        if (!isVendor) {
            throw new BusinessException(new ErrorDetails(403, 403, "ERROR", "Only vendor accounts can be deactivated from this profile."));
        }

        String previousStatus = user.getStatus() == null ? AppConstant.USER_STATUS : user.getStatus();
        user.setStatus(AppConstant.USER_STATUS_INACTIVE);
        user.setUpdatedBy(updatedByOf(user, username));
        user.setUpdatedDate(LocalDateTime.now());
        userMasterRepository.save(user);
        logAudit(user.getUserId(), "DEACTIVATE_ACCOUNT", "Account Status", previousStatus, AppConstant.USER_STATUS_INACTIVE);
    }

    @Override
    public OtpService.OtpResult requestChangePasswordOtp(String username, ChangePasswordRequest request) {
        UserMaster user = getUserByUsernameOrEmpCode(username);
        // only send an OTP for a request that would otherwise succeed
        validatePasswordChange(user, request);
        return otpService.generateAndSendOtp(user);
    }

    @Override
    public void changePassword(String username, ChangePasswordRequest request) {
        UserMaster user = getUserByUsernameOrEmpCode(username);
        validatePasswordChange(user, request);
        verifyPasswordChangeOtp(user, request);

        // Save as encrypted password
        user.setPassword(com.sarthi.util.PasswordEncryptionUtil.encrypt(request.getNewPassword()));
        user.setUpdatedBy(updatedByOf(user, username));
        user.setUpdatedDate(LocalDateTime.now());

        userMasterRepository.save(user);

        logAudit(user.getUserId(), "CHANGE_PASSWORD", "Password", "*****", "*****");
    }

    /** OTP check — same rules as login: this user's OTP, unused, within 10 min, max 5 wrong attempts. */
    private void verifyPasswordChangeOtp(UserMaster user, ChangePasswordRequest request) {
        if (request.getTransactionId() == null || request.getTransactionId().trim().isEmpty()
                || request.getOtp() == null || request.getOtp().trim().isEmpty()) {
            throw new BusinessException(new ErrorDetails(400, 400, "ERROR", "Please request an OTP and enter it to change your password."));
        }
        Long otpId;
        try {
            otpId = Long.parseLong(request.getTransactionId().trim());
        } catch (NumberFormatException e) {
            throw new BusinessException(new ErrorDetails(400, 400, "ERROR", "Invalid OTP request. Please request a new OTP."));
        }
        com.sarthi.entity.mfa.LoginOtp loginOtp = loginOtpRepository.findById(otpId)
                .orElseThrow(() -> new BusinessException(new ErrorDetails(400, 400, "ERROR", "Invalid or expired OTP. Please request a new OTP.")));

        if (user.getUserId() == null || !Long.valueOf(user.getUserId()).equals(loginOtp.getUserId())) {
            throw new BusinessException(new ErrorDetails(400, 400, "ERROR", "Invalid OTP request. Please request a new OTP."));
        }
        if (Boolean.TRUE.equals(loginOtp.getUsed())) {
            throw new BusinessException(new ErrorDetails(400, 400, "ERROR", "This OTP has already been used. Please request a new OTP."));
        }
        if (LocalDateTime.now().isAfter(loginOtp.getExpiresAt())) {
            throw new BusinessException(new ErrorDetails(400, 400, "ERROR", "OTP has expired. Please request a new OTP."));
        }
        int attempts = loginOtp.getAttemptCount() == null ? 0 : loginOtp.getAttemptCount();
        if (attempts >= 5) {
            throw new BusinessException(new ErrorDetails(400, 400, "ERROR", "Maximum OTP attempts exceeded. Please request a new OTP."));
        }
        if (!loginOtp.getOtp().equals(request.getOtp().trim())) {
            loginOtp.setAttemptCount(attempts + 1);
            loginOtpRepository.save(loginOtp);
            int left = 5 - (attempts + 1);
            throw new BusinessException(new ErrorDetails(400, 400, "ERROR",
                    left > 0 ? "Incorrect OTP. " + left + " attempt(s) left." : "Incorrect OTP. Maximum attempts reached, please request a new OTP."));
        }
        loginOtp.setUsed(true);
        loginOtpRepository.save(loginOtp);
    }

    /** Current password, confirmation and strength rules (shared by the OTP request and the final change). */
    private void validatePasswordChange(UserMaster user, ChangePasswordRequest request) {
        if (request.getCurrentPassword() == null || request.getNewPassword() == null || request.getConfirmPassword() == null) {
            throw new BusinessException(new ErrorDetails(400, 400, "ERROR", "Current, new and confirm password are required."));
        }
        // System currently uses plain text passwords for login, so we must match that behavior.
        // Fallback to passwordEncoder in case the system migrates to encoded passwords in the future.
        boolean isCurrentPasswordCorrect = com.sarthi.util.PasswordEncryptionUtil.matches(request.getCurrentPassword(), user.getPassword()) || 
                                           passwordEncoder.matches(request.getCurrentPassword(), user.getPassword());

        if (!isCurrentPasswordCorrect) {
            throw new BusinessException(new ErrorDetails(400, 400, "ERROR", "Current password is incorrect."));
        }

        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException(new ErrorDetails(400, 400, "ERROR", "New password and confirm password do not match."));
        }

        if (com.sarthi.util.PasswordEncryptionUtil.matches(request.getNewPassword(), user.getPassword()) || passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new BusinessException(new ErrorDetails(400, 400, "ERROR", "New password cannot match the current password."));
        }

        String passwordRegex = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$";
        if (!request.getNewPassword().matches(passwordRegex)) {
            throw new BusinessException(new ErrorDetails(400, 400, "ERROR", "Password must be at least 8 characters, contain one uppercase, one lowercase, one number, and one special character (@$!%*?&)."));
        }
    }

    @Override
    public void updateSecuritySettings(String username, SecuritySettingsRequest request) {
        UserMaster user = getUserByUsernameOrEmpCode(username);

        String oldValue = String.valueOf(user.getLoginSecurityEnabled());
        user.setLoginSecurityEnabled(request.getLoginSecurityEnabled());
        user.setUpdatedBy(updatedByOf(user, username));
        user.setUpdatedDate(LocalDateTime.now());

        userMasterRepository.save(user);

        logAudit(user.getUserId(), "UPDATE_SECURITY_SETTINGS", "Login Security Enabled", oldValue, String.valueOf(request.getLoginSecurityEnabled()));
    }

    private void logAudit(Integer userId, String action, String modifiedFields, String oldValues, String newValues) {
        UserProfileAuditLog auditLog = new UserProfileAuditLog();
        auditLog.setUserId(userId);
        auditLog.setAction(action);
        auditLog.setModifiedFields(modifiedFields);
        auditLog.setOldValues(oldValues);
        auditLog.setNewValues(newValues);
        auditLog.setTimestamp(LocalDateTime.now());
        
        String ipAddress = "unknown";
        try {
            org.springframework.web.context.request.RequestAttributes attribs = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
            if (attribs instanceof org.springframework.web.context.request.ServletRequestAttributes) {
                jakarta.servlet.http.HttpServletRequest req = ((org.springframework.web.context.request.ServletRequestAttributes) attribs).getRequest();
                ipAddress = req.getHeader("X-Forwarded-For");
                if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
                    ipAddress = req.getRemoteAddr();
                }
            }
        } catch (Exception e) {
            // keep "unknown"
        }
        
        auditLog.setIpAddress(ipAddress); 
        
        userProfileAuditRepository.save(auditLog);
    }
}
