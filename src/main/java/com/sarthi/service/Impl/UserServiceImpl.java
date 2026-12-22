package com.sarthi.service.Impl;

import com.sarthi.config.SecurityConfig;
import com.sarthi.constant.AppConstant;
import com.sarthi.dto.*;
import com.sarthi.dto.MFA.MfaLoginResponseDto;
import com.sarthi.dto.MFA.VerifyOtpRequestDto;
import com.sarthi.dto.WorkflowDtos.ProductCmDto;
import com.sarthi.dto.WorkflowDtos.userRequestDto;
import com.sarthi.entity.*;
import com.sarthi.entity.PoiProcessIeMapping;
import com.sarthi.entity.ProcessIeUsers;
import com.sarthi.entity.mfa.LoginOtp;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.repository.*;
import com.sarthi.SRailPad.repository.RailWorkflowTransactionRepository;
import com.sarthi.repository.mfa.LoginOtpRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.service.JwtService;
import com.sarthi.service.UserService;
import com.sarthi.util.RioUtil;
import com.sarthi.entity.IBS.SarthiIbsPoiMapping;
import com.sarthi.entity.UserProfileAuditLog;
import com.sarthi.repository.UserProfileAuditRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;
import java.time.LocalDateTime;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserMasterRepository userMasterRepository;
    @Autowired
    private UserRoleMasterRepository userRoleMasterRepository;
    @Autowired
    private RoleMasterRepository roleMasterRepository;
    @Autowired
    private ClusterRioUserRepository clusterRioUserRepository;
    @Autowired
    private RegionClusterRepository regionClusterRepository;
    @Autowired
    private ClusterPrimaryIeRepository clusterPrimaryIeRepository;
    @Autowired
    private ClusterSecondaryIeRepository clusterSecondaryIeRepository;
    @Autowired
    private ClusterCmUserRepository clusterCmUserRepository;
    @Autowired
    private ProcessIeMasterRepository processIeMasterRepository;
    @Autowired
    private ProcessIeMappingRepository processIeMappingRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private RegionSbuHeadRepository regionSbuHeadRepository;
    @Autowired
    private IeProfileRepository ieProfileRepository;
    @Autowired
    private IePincodePoiMappingRepository iePincodePoiMappingRepository;
    @Autowired
    private ieControllingManagerRepository ieControllingManagerRepository;
    @Autowired
    private RioUserRepository rioUserRepository;
    @Autowired
    private ProcessIeUsersRepository processIeUsersRepository;
    @Autowired
    private IePoiMappingRepository iePoiMappingRepository;
    @Autowired
    private PincodePoIMappingRepository pincodePoIMappingRepository;
    @Autowired
    private InspectionCallRepository inspectionCallRepository;
    @Autowired
    private UserProductCmMappingRepository userProductCmMappingRepository;

    @Autowired
    private PoiProcessIeMappingRepository poiProcessIeMappingRepository;

    @Autowired
    private VendorMasterRepository vendorMasterRepository;

    @Autowired
    private EmployeeCodeSequenceRepository employeeCodeSequenceRepository;

    private static final String RAILWAY_BOARD_ROLE = "RAILWAY BOARD";
    private static final String RB_ROLE_CODE = "IR";
    private static final String RB_ZONE_CODE = "RB";

    /**
     * Next Railway Board employee code IRRB + 2 digits, from employee_code_sequence (IR / RB).
     * Continues after the highest IRRB code already in user_master (IRRB01 exists in prod → IRRB02).
     */
    private String nextRailwayBoardEmployeeCode() {
        String prefix = RB_ROLE_CODE + RB_ZONE_CODE;
        EmployeeCodeSequence seq = employeeCodeSequenceRepository
                .findByRoleCodeAndZoneCode(RB_ROLE_CODE, RB_ZONE_CODE)
                .orElseGet(() -> {
                    EmployeeCodeSequence s = new EmployeeCodeSequence();
                    s.setRoleCode(RB_ROLE_CODE);
                    s.setZoneCode(RB_ZONE_CODE);
                    s.setLastNumber(0);
                    return s;
                });
        Integer maxUsed = userMasterRepository.findMaxGeneratedCodeNumber(prefix);
        int last = Math.max(seq.getLastNumber() != null ? seq.getLastNumber() : 0, maxUsed != null ? maxUsed : 0);
        int next = last + 1;
        seq.setLastNumber(next);
        employeeCodeSequenceRepository.save(seq);
        return prefix + String.format("%02d", next);
    }

    @Autowired
    private RailWorkflowTransactionRepository railWorkflowTransactionRepository;

    @Autowired
    private com.sarthi.SRailPad.repository.RailPoiIeMappingRepository railPoiIeMappingRepository;
    @Autowired
    private OtpService otpService;
    @Autowired
    private LoginOtpRepository loginOtpRepository;
    @Autowired
    private IeFieldsMappingRepository ieFieldsMappingRepository;
    @Autowired
    private com.sarthi.mapping.PlantRioValidator plantRioValidator;
    @Autowired
    private com.sarthi.mapping.service.CmHistoryRecorder cmHistoryRecorder;

    /** ie_pincode_poi_mapping rows are ERC; product may be blank on older callers. */
    private static boolean isErcProduct(String product) {
        return product == null || product.isBlank() || product.trim().toUpperCase().contains("ERC");
    }
    @Autowired
    private com.sarthi.Sleeper.repository.SleeperPincodePoIMappingRepository sleeperPincodePoIMappingRepository;
    @Autowired
    private com.sarthi.Sleeper.repository.VendorPlantRepository vendorPlantRepository;
    @Autowired
    private com.sarthi.SRailPad.repository.RailPadPincodePoIMappingRepository railPadPincodePoIMappingRepository;
    @Autowired
    private com.sarthi.SRailPad.repository.RailVendorPlantsRepository railVendorPlantsRepository;
    @Autowired
    private com.sarthi.repository.WorkflowTransitionRepository workflowTransitionRepository;
    @Autowired
    private com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCallRepository railInspectionCallRepository;
    @Autowired
    private com.sarthi.repository.SarthiIbsPoiMappingRepository sarthiIbsPoiMappingRepository;



    /** MPA user ID: M + mmyy of date of birth + 2-digit serial, continuous within that mmyy (M039501, M039502, ...). */
    private synchronized String nextMpaEmployeeCode(String dateOfBirth) {
        java.time.LocalDate dob;
        try {
            dob = java.time.LocalDate.parse(dateOfBirth == null ? "" : dateOfBirth.trim().substring(0, Math.min(10, dateOfBirth.trim().length())));
        } catch (Exception e) {
            throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                    AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION,
                    "Date of Birth is required to generate the MPA user ID."));
        }
        String mmyy = String.format("%02d%02d", dob.getMonthValue(), dob.getYear() % 100);
        Long max = userMasterRepository.findMaxMpaSerial(mmyy);
        return "M" + mmyy + String.format("%02d", (max == null ? 0 : max) + 1);
    }

    @Transactional
    @Override
    public UserDto createUser(userRequestDto userDto) {

        // Save user
        UserMaster userMaster;
        if (userDto.getUserId() != null) {
            userMaster = userMasterRepository.findById(userDto.getUserId()).orElse(new UserMaster());
        } else {
            userMaster = new UserMaster();
            userMaster.setCreatedDate(LocalDateTime.now());
        }

        boolean isVendorUser = userDto.getRoleNames() != null && userDto.getRoleNames().stream()
                .anyMatch(r -> r.contains("Vendor") || r.equalsIgnoreCase("Vendor"));

        if (isVendorUser) {
            String vCode = userDto.getEmployeeCode() != null && !userDto.getEmployeeCode().trim().isEmpty()
                    ? userDto.getEmployeeCode().trim()
                    : (userDto.getUserName() != null ? userDto.getUserName().trim() : "");
            if (!vCode.isEmpty()) {
                String formattedVCode = vCode.startsWith(":") ? vCode : ":" + vCode;
                userMaster.setUserName(formattedVCode);
                userMaster.setEmployeeCode(formattedVCode);
                userMaster.setShortName(formattedVCode);
            } else {
                userMaster.setUserName(userDto.getUserName());
                userMaster.setEmployeeCode(userDto.getEmployeeCode());
                userMaster.setShortName(userDto.getShortName());
            }
        } else {
            userMaster.setUserName(userDto.getUserName());
            if (userDto.getUserId() != null) {
                if (userDto.getEmployeeCode() != null && !userDto.getEmployeeCode().trim().isEmpty()) {
                    userMaster.setEmployeeCode(userDto.getEmployeeCode());
                }
            } else if ("MPA".equalsIgnoreCase(userDto.getEmploymentType())) {
                userMaster.setEmployeeCode(nextMpaEmployeeCode(userDto.getDateOfBirth()));
            } else {
                userMaster.setEmployeeCode(userDto.getEmployeeCode());
            }
            userMaster.setShortName(userDto.getShortName());
        }

        userMaster.setMobileNumber(userDto.getMobileNumber());
        userMaster.setAlternateMobileNumber(userDto.getAlternateMobileNumber());
        userMaster.setNotificationPreferences(userDto.getNotificationPreferences());
        if (userDto.getPassword() != null && !userDto.getPassword().isEmpty()) {
            userMaster.setPassword(com.sarthi.util.PasswordEncryptionUtil.encrypt(userDto.getPassword()));
        }
        userMaster.setEmail(userDto.getEmail());
        userMaster.setCreatedBy(userDto.getCreatedBy());
        userMaster.setEmployeeId(userDto.getEmployeeId());

        userMaster.setRitesEmployeeCode(userDto.getRitesEmployeeCode());
        userMaster.setEmploymentType(userDto.getEmploymentType());
        userMaster.setCompanyCode("MPA".equalsIgnoreCase(userDto.getEmploymentType())
                ? (userDto.getCompanyCode() == null || userDto.getCompanyCode().isBlank() ? userMaster.getCompanyCode() : userDto.getCompanyCode().trim())
                : userMaster.getEmployeeCode());
        userMaster.setFullName(userDto.getFullName());
        userMaster.setDesignation(userDto.getDesignation());
        userMaster.setDiscipline(userDto.getDiscipline());
        userMaster.setZonalRly(userDto.getZonalRly());
        if ("Inactive".equalsIgnoreCase(userDto.getStatus())){
            userMaster.setStatus(AppConstant.USER_STATUS_INACTIVE);
        }else{
            userMaster.setStatus(AppConstant.USER_STATUS);
        }

        userMaster.setDateOfBirth(userDto.getDateOfBirth());
        userMaster.setRio(userDto.getRio());
        // Only replace the photo when a new one is sent; an empty value keeps the stored photo
        // (user lists no longer carry photos, so the edit form may not have it)
        if (userDto.getProfilePhotoPath() != null && !userDto.getProfilePhotoPath().isBlank()) {
            userMaster.setProfilePhotoPath(userDto.getProfilePhotoPath());
        }

        String rolesAsString = String.join(",", userDto.getRoleNames());
        userMaster.setRoleName(rolesAsString);
        if (userDto.getUserId() != null) {
            userMaster.setUpdatedBy(userDto.getCreatedBy() != null && !userDto.getCreatedBy().isBlank() ? userDto.getCreatedBy().trim() : "Admin");
            userMaster.setUpdatedDate(LocalDateTime.now());
        }

        userMasterRepository.save(userMaster);

        if (isVendorUser) {
            String rawVCode = userMaster.getEmployeeCode() != null
                    ? userMaster.getEmployeeCode().trim().replaceAll("^:", "")
                    : (userMaster.getUsername() != null ? userMaster.getUsername().trim().replaceAll("^:", "") : "");
            if (!rawVCode.isEmpty()) {
                String formattedCode = ":" + rawVCode;
                VendorMaster vendorMaster = findVendorMasterByCodeVariants(rawVCode).orElse(new VendorMaster());
                vendorMaster.setVendorCode(formattedCode);
                if (userDto.getFullName() != null && !userDto.getFullName().trim().isEmpty()) {
                    vendorMaster.setVendorName(userDto.getFullName().trim());
                }
                if (vendorMaster.getId() == null) {
                    vendorMaster.setCreatedDate(LocalDateTime.now());
                }
                vendorMasterRepository.save(vendorMaster);
                if (userDto.getFullName() != null && !userDto.getFullName().trim().isEmpty()) {
                    syncVendorCompanyNameAcrossTables(userMaster.getUserId(), formattedCode, rawVCode, userDto.getFullName().trim());
                }
            }
        }
 
        // If update, clear old roles to prevent duplicates
        if (userDto.getUserId() != null) {
            userRoleMasterRepository.deleteByUserId(userMaster.getUserId());
        }
 
        // Role-based logic
        for (String roleName : userDto.getRoleNames()) {

            RoleMaster role = roleMasterRepository.findByRoleName(roleName)
                    .orElseThrow(() -> new BusinessException(
                            new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "Role not found: " + roleName)));

            UserRoleMaster userRole = new UserRoleMaster();
            userRole.setUserId(userMaster.getUserId());
            userRole.setRoleId(role.getRoleId());
            userRole.setReadPermission(true);
            userRole.setWritePermission(true);
            userRole.setCreatedBy(userDto.getCreatedBy());
            userRole.setCreatedDate(new Date());



            // Save RIO mapping
            if (roleName.equalsIgnoreCase("RIO Help Desk")) {

                // ClusterRioUser map = new ClusterRioUser();
                // map.setClusterName(userDto.getClusterName());
                // map.setRioUserId(userMaster.getUserId());
                // clusterRioUserRepository.save(map);

                RioUser rio = new RioUser();
                rio.setRio(userDto.getRio());
                rio.setEmployeeCode(userDto.getEmployeeCode());

                rioUserRepository.save(rio);
            }

            if (userDto.getProductCmMappings() != null) {

                // user_product_cm_mapping is no longer used: the chosen CM is stored on the IE itself
                // (user_master.controlling_manager_id), the same field Admin -> IE Mapping uses.
                final UserMaster savedUser = userMaster;
                for (ProductCmDto dto : userDto.getProductCmMappings()) {
                    if (dto == null || dto.getCmEmployeeCode() == null || dto.getCmEmployeeCode().isBlank()) continue;
                    userMasterRepository.findFirstByEmployeeCode(dto.getCmEmployeeCode().trim())
                            .ifPresent(cm -> {
                                cmHistoryRecorder.record(savedUser.getUserId(), savedUser.getControllingManagerId(), cm.getUserId(),
                                        com.sarthi.mapping.service.CmHistoryRecorder.SOURCE_USER_FORM, null);
                                savedUser.setControllingManagerId(cm.getUserId());
                                userMasterRepository.save(savedUser);
                            });
                }
            }

            // Save SBU Head mapping (1 region = 1 SBU Head)
            if (roleName.equalsIgnoreCase("SBU Head")) {

                // The user form sends the region as "rio"; older callers send "regionName"
                String sbuRegion = (userDto.getRegionName() != null && !userDto.getRegionName().trim().isEmpty())
                        ? userDto.getRegionName().trim()
                        : (userDto.getRio() != null ? userDto.getRio().trim() : null);
                if (sbuRegion == null || sbuRegion.isEmpty()) {
                    throw new BusinessException(
                            new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "Please select the RIO for the SBU Head."));
                }

                // 1 region = 1 SBU Head: block only if ANOTHER user is still the active SBU Head of this region
                Optional<RegionSbuHead> existing = regionSbuHeadRepository.findByRegionName(sbuRegion);
                if (existing.isPresent()) {
                    RegionSbuHead row = existing.get();
                    Integer holder = row.getSbuHeadUserId();
                    if (holder != null && !holder.equals(userMaster.getUserId())) {
                        Optional<UserMaster> holderUser = userMasterRepository.findById(holder);
                        if (isActiveSbuHeadOf(holderUser.orElse(null), sbuRegion)) {
                            throw new BusinessException(
                                    new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                            AppConstant.ERROR_TYPE_CODE_VALIDATION,
                                            AppConstant.ERROR_TYPE_VALIDATION,
                                            "SBU Head already exists for region: " + sbuRegion
                                                    + " (" + holderUser.map(UserMaster::getFullName).orElse("user " + holder) + ")"));
                        }
                    }
                    // Free, stale (holder no longer SBU Head of this region / inactive / deleted) or the same user
                    if (!userMaster.getUserId().equals(holder)) {
                        row.setSbuHeadUserId(userMaster.getUserId());
                        regionSbuHeadRepository.save(row);
                    }
                } else {
                    RegionSbuHead sbu = new RegionSbuHead();
                    sbu.setRegionName(sbuRegion);
                    sbu.setSbuHeadUserId(userMaster.getUserId());
                    regionSbuHeadRepository.save(sbu);
                }
            }
            if (roleName.equalsIgnoreCase(RAILWAY_BOARD_ROLE)) {
                // Same as Zonal Railway: own generated employee code IRRB01, IRRB02, … (no code entered by admin)
                boolean hasExistingCode = userMaster.getEmployeeCode() != null && !userMaster.getEmployeeCode().trim().isEmpty();
                if (userDto.getUserId() == null || !hasExistingCode) {
                    userMaster.setEmployeeCode(nextRailwayBoardEmployeeCode());
                    userMasterRepository.save(userMaster);
                }
            }
            if (roleName.equalsIgnoreCase("ZONAL RAILWAY")) {

                boolean hasExistingCode = (userMaster.getEmployeeCode() != null && !userMaster.getEmployeeCode().trim().isEmpty());
                boolean isUpdate = (userDto.getUserId() != null);

                // Only generate a new sequence-based employee code on new user creation
                // or if the user doesn't already have an employee code assigned
                if (!isUpdate || !hasExistingCode) {
                    String roleCode = "ZR";
                    String zoneCode = userDto.getZonalRly(); // CR

                    if (zoneCode != null && !zoneCode.trim().isEmpty()) {
                        EmployeeCodeSequence seq =
                                employeeCodeSequenceRepository
                                        .findByRoleCodeAndZoneCode(roleCode, zoneCode)
                                        .orElse(null);

                        int nextNumber = 1;

                        if (seq == null) {

                            seq = new EmployeeCodeSequence();
                            seq.setRoleCode(roleCode);
                            seq.setZoneCode(zoneCode);
                            seq.setLastNumber(1);

                        } else {

                            nextNumber = seq.getLastNumber() + 1;
                            seq.setLastNumber(nextNumber);
                        }

                        employeeCodeSequenceRepository.save(seq);

                        String employeeCode =
                                roleCode +
                                        zoneCode +
                                        String.format("%02d", nextNumber);

                        userMaster.setEmployeeCode(employeeCode);
                        userMasterRepository.save(userMaster);
                    }
                }
            }

//
//            if (roleName.equalsIgnoreCase("Process IE")) {
//
//                if (userDto.getIePoiMappings() != null && !userDto.getIePoiMappings().isEmpty()) {
//
//                    for (IePoiMappingDto ieDto : userDto.getIePoiMappings()) {
//
//                        // Save Process IE → IE mapping
//                        ProcessIeUsers map = new ProcessIeUsers();
//                        map.setProcessUserId(userMaster.getUserId().longValue());
//                        map.setIeUserId(ieDto.getIeUserId());
//                        map.setCreatedBy(Long.valueOf(userDto.getCreatedBy()));
//                        map.setCreatedDate(new Date());
//
//                        processIeUsersRepository.save(map);
//
//                        // Save IE → multiple POIs (NEW TABLE)
//                        if (ieDto.getPoiCodes() != null && !ieDto.getPoiCodes().isEmpty()) {
//
//                            for (String poi : ieDto.getPoiCodes()) {
//
//                                IePoiMapping poiMap = new IePoiMapping();
//                                poiMap.setIeUserId(ieDto.getIeUserId());
//                                poiMap.setPoiCode(poi);
//                                poiMap.setCreatedBy(Long.valueOf(userDto.getCreatedBy()));
//                                poiMap.setCreatedDate(new Date());
//
//                                iePoiMappingRepository.save(poiMap);
//                            }
//                        }
//                    }
//                }
//            }

            boolean isIeRole = userDto.getRoleNames().stream()
                    .anyMatch(r -> r.equalsIgnoreCase("IE")
                            || r.equalsIgnoreCase("IE Secondary"));

            if (isIeRole) {

                // ---------- IE PROFILE ----------
                IeProfile ieProfile = new IeProfile();
                ieProfile.setEmployeeCode(userMaster.getEmployeeCode());
                ieProfile.setRio(userDto.getRio());
                ieProfile.setCurrentCityOfPosting(userDto.getCurrentCityOfPosting());
                ieProfile.setMetalStampNo(userDto.getMetalStampNo());
                ieProfileRepository.save(ieProfile);

                // ---------- IE PIN + POI ----------
                if (userDto.getIePinPoiList() != null) {
                    for (IePinPoiDto dto : userDto.getIePinPoiList()) {
                        if (isErcProduct(dto.getProduct())) plantRioValidator.requireErcPlantRio(dto.getPoiCode());
                        String reqIeType = dto.getIeType() != null ? dto.getIeType().trim() : "Primary";
                        boolean isPrimary = reqIeType.equalsIgnoreCase("Primary") || reqIeType.equalsIgnoreCase("MAIN_IE") || reqIeType.equalsIgnoreCase("MAIN IE");
                        if (isPrimary && dto.getPoiCode() != null && !dto.getPoiCode().isBlank()) {
                            List<IePincodePoiMapping> existing = iePincodePoiMappingRepository.findPrimaryMappingsByPoiCode(dto.getPoiCode());
                            if (existing != null && !existing.isEmpty()) {
                                for (IePincodePoiMapping m : existing) {
                                    if (m.getEmployeeCode() != null && !m.getEmployeeCode().equalsIgnoreCase(userMaster.getEmployeeCode())) {
                                        throw new RuntimeException("POI " + dto.getPoiCode() + " is already mapped to IE (" + m.getEmployeeCode() + ") for RM/Final. Only one IE can be mapped.");
                                    }
                                }
                            }
                        }

                        IePincodePoiMapping m = new IePincodePoiMapping();
                        m.setEmployeeCode(userMaster.getEmployeeCode());
                        m.setProduct(dto.getProduct());
                        m.setPinCode(dto.getPinCode());
                        m.setPoiCode(dto.getPoiCode());
                        m.setIeType(dto.getIeType()); // PRIMARY / SECONDARY

                        iePincodePoiMappingRepository.save(m);
                    }
                }

                // ---------- IE → CONTROLLING MANAGER ----------
                if (userDto.getControllingManagerUserId() != null) {
                    IeControllingManager cm = new IeControllingManager();
                    cm.setIeEmployeeCode(userMaster.getEmployeeCode());
                    cm.setCmUserId(userDto.getControllingManagerUserId());
                    ieControllingManagerRepository.save(cm);
                }
            }

            userRoleMasterRepository.save(userRole);

        }

        return mapToResponseDTO(userMaster);
    }

    private UserDto mapToResponseDTO(UserMaster userMaster) {
        return mapToResponseDTOWithContext(userMaster, null, null, null, null, null, null);
    }

    private String resolveLoginRio(UserMaster user) {
        if (user == null) {
            return null;
        }
        if (user.getEmployeeCode() != null && !user.getEmployeeCode().trim().isEmpty()) {
            String byRioUser = rioUserRepository
                    .findFirstByEmployeeCode(user.getEmployeeCode())
                    .map(RioUser::getRio)
                    .filter(r -> !r.trim().isEmpty())
                    .map(String::trim)
                    .orElse(null);
            if (byRioUser != null) {
                return byRioUser;
            }
        }
        if (user.getRio() != null && !user.getRio().trim().isEmpty()) {
            return user.getRio().trim();
        }
        if (user.getEmployeeCode() != null && !user.getEmployeeCode().trim().isEmpty()) {
            return ieProfileRepository
                    .findFirstByEmployeeCode(user.getEmployeeCode().trim())
                    .map(IeProfile::getRio)
                    .filter(r -> !r.trim().isEmpty())
                    .map(String::trim)
                    .orElse(null);
        }
        return null;
    }

    private UserDto mapToResponseDTOWithContext(
            UserMaster userMaster,
            Map<String, String> vendorCodeToName,
            Map<String, String> rioUserMap,
            Map<String, List<PincodePoIMapping>> vendorCodeToPpm,
            Map<String, String> ieFieldsRioMap,
            Map<Integer, List<String>> userRolesMap) {
        return mapToResponseDTOWithContext(userMaster, vendorCodeToName, rioUserMap, vendorCodeToPpm, ieFieldsRioMap, userRolesMap, null);
    }

    private UserDto mapToResponseDTOWithContext(
            UserMaster userMaster,
            Map<String, String> vendorCodeToName,
            Map<String, String> rioUserMap,
            Map<String, List<PincodePoIMapping>> vendorCodeToPpm,
            Map<String, String> ieFieldsRioMap,
            Map<Integer, List<String>> userRolesMap,
            Map<String, String> ieProfileRioMap) {

        UserDto userDto = new UserDto();
        userDto.setUserId(userMaster.getUserId());
        userDto.setUserName(userMaster.getUsername());
        userDto.setPassword(com.sarthi.util.PasswordEncryptionUtil.decrypt(userMaster.getPassword()));
        userDto.setMobileNumber(userMaster.getMobileNumber());
        userDto.setCreatedDate(userMaster.getCreatedDate());
        userDto.setCreatedBy(userMaster.getCreatedBy());

        // Resolve all roles from user_role_master
        List<String> rolesFromMaster = null;
        if (userRolesMap != null) {
            rolesFromMaster = userRolesMap.get(userMaster.getUserId());
        } else if (userMaster.getUserId() != null) {
            try {
                rolesFromMaster = userMasterRepository.findRoleNamesByUserId(userMaster.getUserId());
            } catch (Exception ignored) {}
        }

        if (rolesFromMaster != null && !rolesFromMaster.isEmpty()) {
            userDto.setRoleNames(rolesFromMaster);
            userDto.setRoleName(String.join(", ", rolesFromMaster));
        } else if (userMaster.getRoleName() != null && !userMaster.getRoleName().trim().isEmpty()) {
            userDto.setRoleName(userMaster.getRoleName());
            userDto.setRoleNames(Arrays.stream(userMaster.getRoleName().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList()));
        } else {
            userDto.setRoleNames(Collections.emptyList());
            userDto.setRoleName("");
        }

        // 1. Resolve employeeCode
        String allRoles = userDto.getRoleName();
        boolean isVendor = allRoles != null && 
                (allRoles.contains("Vendor") || allRoles.equalsIgnoreCase("Vendor"));

        String empCode = userMaster.getEmployeeCode();
        if (empCode == null || empCode.trim().isEmpty()) {
            if (userMaster.getUsername() != null && !userMaster.getUsername().trim().isEmpty()) {
                empCode = userMaster.getUsername().trim();
            } else if (userMaster.getEmail() != null && userMaster.getEmail().contains("@")) {
                empCode = userMaster.getEmail().substring(0, userMaster.getEmail().indexOf("@")).trim();
            }
        }
        if (isVendor && empCode != null && !empCode.trim().isEmpty()) {
            if (!empCode.startsWith(":")) {
                empCode = ":" + empCode.trim();
            }
        }
        userDto.setEmployeeCode(empCode);

        // 2. Resolve fullName
        String fullName = userMaster.getFullName();

        if ((fullName == null || fullName.trim().isEmpty()) && empCode != null && !empCode.trim().isEmpty()) {
            if (isVendor) {
                if (vendorCodeToName != null) {
                    fullName = vendorCodeToName.get(empCode);
                    if (fullName == null) {
                        fullName = vendorCodeToName.get(":" + empCode);
                    }
                } else {
                    String vCodeCol = ":" + empCode;
                    Optional<VendorMaster> vmOpt = vendorMasterRepository.findByVendorCode(vCodeCol);
                    if (vmOpt.isEmpty()) {
                        vmOpt = vendorMasterRepository.findByVendorCode(empCode);
                    }
                    if (vmOpt.isPresent() && vmOpt.get().getVendorName() != null && !vmOpt.get().getVendorName().trim().isEmpty()) {
                        fullName = vmOpt.get().getVendorName().trim();
                    }
                }

                if ((fullName == null || fullName.trim().isEmpty())) {
                    List<PincodePoIMapping> mappings = null;
                    if (vendorCodeToPpm != null) {
                        mappings = vendorCodeToPpm.get(empCode);
                        if (mappings == null) mappings = vendorCodeToPpm.get(":" + empCode);
                    } else {
                        mappings = pincodePoIMappingRepository.findByVendorCode(":" + empCode);
                        if (mappings.isEmpty()) {
                            mappings = pincodePoIMappingRepository.findByVendorCode(empCode);
                        }
                    }
                    if (mappings != null && !mappings.isEmpty() && mappings.get(0).getCompanyName() != null) {
                        fullName = mappings.get(0).getCompanyName().trim();
                    }
                }
            }
        }
        if (fullName == null || fullName.trim().isEmpty()) {
            fullName = userMaster.getUsername() != null ? userMaster.getUsername().replaceAll("^:", "") : empCode;
        }
        userDto.setFullName(fullName);

        // 3. Resolve RIO (Region)
        String rio = userMaster.getRio();
        if ((rio == null || rio.trim().isEmpty())) {
            if (empCode != null && empCode.startsWith("ZR")) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("^ZR([A-Z]+)\\d+$").matcher(empCode);
                if (m.find()) {
                    rio = m.group(1);
                }
            } else if (isVendor && empCode != null && !empCode.trim().isEmpty()) {
                List<PincodePoIMapping> mappings = null;
                if (vendorCodeToPpm != null) {
                    mappings = vendorCodeToPpm.get(empCode);
                    if (mappings == null) mappings = vendorCodeToPpm.get(":" + empCode);
                } else {
                    mappings = pincodePoIMappingRepository.findByVendorCode(":" + empCode);
                    if (mappings.isEmpty()) {
                        mappings = pincodePoIMappingRepository.findByVendorCode(empCode);
                    }
                }
                if (mappings != null && !mappings.isEmpty()) {
                    Set<String> rios = new LinkedHashSet<>();
                    for (PincodePoIMapping ppm : mappings) {
                        if (ppm.getPinCode() != null && !ppm.getPinCode().trim().isEmpty()) {
                            String r = null;
                            if (ieFieldsRioMap != null) {
                                r = ieFieldsRioMap.get(ppm.getPinCode().trim());
                            } else {
                                Optional<IEFieldsMapping> ieOpt = ieFieldsMappingRepository.findFirstByPinCodeAndProduct(ppm.getPinCode().trim(), "ERC");
                                if (ieOpt.isPresent()) r = ieOpt.get().getRio();
                            }
                            if (r != null && !r.trim().isEmpty()) {
                                rios.add(r.trim());
                            } else if (ppm.getState() != null && !ppm.getState().trim().isEmpty()) {
                                rios.add(deriveRioFromState(ppm.getState().trim()));
                            }
                        }
                    }
                    if (!rios.isEmpty()) {
                        rio = String.join(", ", rios);
                    }
                }
            } else if (empCode != null && !empCode.trim().isEmpty()) {
                String cleanEmpCode = empCode.trim();
                if (rioUserMap != null) {
                    rio = rioUserMap.get(cleanEmpCode);
                } else {
                    Optional<RioUser> rioUserOpt = rioUserRepository.findFirstByEmployeeCode(cleanEmpCode);
                    if (rioUserOpt.isPresent() && rioUserOpt.get().getRio() != null) {
                        rio = rioUserOpt.get().getRio();
                    }
                }
                if (rio == null || rio.trim().isEmpty()) {
                    if (ieProfileRioMap != null) {
                        rio = ieProfileRioMap.get(cleanEmpCode);
                    } else {
                        Optional<IeProfile> ieOpt = ieProfileRepository.findFirstByEmployeeCode(cleanEmpCode);
                        if (ieOpt.isPresent() && ieOpt.get().getRio() != null) {
                            rio = ieOpt.get().getRio();
                        }
                    }
                }
            }
        }
        userDto.setRio(rio);

        // Add additional fields
        userDto.setDesignation(userMaster.getDesignation());
        userDto.setDiscipline(userMaster.getDiscipline());
        userDto.setEmploymentType(userMaster.getEmploymentType());
        userDto.setCompanyCode(userMaster.getCompanyCode());
        userDto.setDateOfBirth(userMaster.getDateOfBirth());
        userDto.setEmail(userMaster.getEmail());
        userDto.setAlternateMobileNumber(userMaster.getAlternateMobileNumber());
        userDto.setNotificationPreferences(userMaster.getNotificationPreferences());
        userDto.setShortName(userMaster.getShortName() != null ? userMaster.getShortName() : empCode);
        userDto.setProductType(userMaster.getProductType());
        userDto.setProfilePhotoPath(userMaster.getProfilePhotoPath());
        userDto.setStatus(userMaster.getStatus() != null ? userMaster.getStatus() : AppConstant.USER_STATUS);
        userDto.setControllingManagerId(userMaster.getControllingManagerId());

        return userDto;
    }

    @Override
    public LoginResponseDto login(LoginRequestDto loginRequestDto) {

        UserMaster user = userMasterRepository.findByUserId(loginRequestDto.getUserId())
                .orElseThrow(() -> new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_INVALID,
                                AppConstant.ERROR_TYPE_CODE_INVALID,
                                AppConstant.ERROR_TYPE_INVALID,
                                "Invalid login credentials.")));

        if (!com.sarthi.util.PasswordEncryptionUtil.matches(loginRequestDto.getPassword(), user.getPassword())) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "Invalid login credentials."));
        }
        List<UserRoleMaster> userRoles = userRoleMasterRepository.findByUserId(user.getUserId());

        List<String> roleNames = userRoles.stream()
                .map(userRole -> roleMasterRepository.findByRoleId(userRole.getRoleId())
                        .map(RoleMaster::getRoleName)
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();

        // ================= RIO =================
        String rio = resolveLoginRio(user);

        String token = jwtService.generateToken(user);

        String vendorName = null;
        if (roleNames.contains("Vendor")
                || roleNames.contains("Sleeper Vendor")
                || roleNames.contains("Rail Vendor")
                || (user.getRoleName() != null && user.getRoleName().toUpperCase().contains("VENDOR"))) {
            String codeHint = user.getEmployeeCode() != null && !user.getEmployeeCode().isBlank()
                    ? user.getEmployeeCode()
                    : user.getUsername();
            vendorName = resolveVendorCompanyName(user, codeHint);
        }

        user.setLastLoginDate(LocalDateTime.now());
        userMasterRepository.save(user);

        return new LoginResponseDto(
                user.getUserId(),
                user.getUsername(),
                vendorName,
                roleNames,
                token,
                rio,
                user.getShortName(), // Include shortName for IC number generation
                user.getEmployeeCode()
        );
    }
/*
    @Override
    public LoginResponseDto loginBasedOnType(LoginRequestBasedTypeDto loginDto) {

        UserMaster user;

        String loginType = loginDto.getLoginType();
        String loginId = loginDto.getLoginId();

        // ================= IE LOGIN =================
        if ("IE".equalsIgnoreCase(loginType)) {
            user = userMasterRepository.findFirstByEmployeeCode(loginId).orElse(null);
            if (user == null) {
                throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "Invalid login credentials."));
            }
        }

        // ================= VENDOR LOGIN =================
        else if ("VENDOR".equalsIgnoreCase(loginType)) {
            final String vendorCodeWithColon = loginId.startsWith(":") ? loginId : ":" + loginId;
            final String vendorCodeWithoutColon = loginId.replaceAll("^:", "");

            user = userMasterRepository.findFirstByUserName(loginId)
                    .orElseGet(() -> userMasterRepository.findFirstByUserName(vendorCodeWithColon)
                    .orElseGet(() -> userMasterRepository.findFirstByUserName(vendorCodeWithoutColon)
                    .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(vendorCodeWithColon)
                    .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(vendorCodeWithoutColon)
                    .orElseThrow(() -> new BusinessException(
                            new ErrorDetails(
                                    AppConstant.ERROR_CODE_INVALID,
                                    AppConstant.ERROR_TYPE_CODE_INVALID,
                                    AppConstant.ERROR_TYPE_INVALID,
                                    "Invalid Vendor credentials.")))))));
        }

        // ================= INVALID TYPE =================
        else {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "Invalid login type."));
        }

        // ================= STATUS CHECK =================
        if ("INACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "Your account is inactive. Please contact the administrator."));
        }

        // ================= PASSWORD CHECK =================
        if (!loginDto.getPassword().equals(user.getPassword())) {

            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "Invalid login credentials."));
        }
        List<UserRoleMaster> userRoles = userRoleMasterRepository.findByUserId(user.getUserId());

        List<String> roleNames = userRoles.stream()
                .map(userRole -> roleMasterRepository.findByRoleId(userRole.getRoleId())
                        .map(RoleMaster::getRoleName)
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();
        // ================= RIO =================
        String rio = resolveLoginRio(user);

        // ================= TOKEN =================
        String token = jwtService.generateToken(user);

        String vendorName = null;
        if (roleNames.contains("Vendor")
                || roleNames.contains("Sleeper Vendor")
                || roleNames.contains("Rail Vendor")
                || (user.getRoleName() != null && user.getRoleName().toUpperCase().contains("VENDOR"))) {
            String codeHint = user.getEmployeeCode() != null && !user.getEmployeeCode().isBlank()
                    ? user.getEmployeeCode()
                    : user.getUsername();
            vendorName = resolveVendorCompanyName(user, codeHint);
        }

        user.setLastLoginDate(LocalDateTime.now());
        userMasterRepository.save(user);

        return new LoginResponseDto(
                user.getUserId(),
                user.getUsername(),
                vendorName,
                roleNames,
                token,
                rio,
                user.getShortName(),
                user.getEmployeeCode());
    }
*/

    @Override
    public Object loginBasedOnType(LoginRequestBasedTypeDto loginDto) {

        UserMaster user;

        String loginType = loginDto != null && loginDto.getLoginType() != null
                ? loginDto.getLoginType().trim()
                : "";
        String cleanLoginId = loginDto != null && loginDto.getLoginId() != null
                ? loginDto.getLoginId().trim()
                : "";

        if (cleanLoginId.isEmpty() || loginDto.getPassword() == null || loginDto.getPassword().isEmpty()) {
            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "Invalid login credentials."
                    )
            );
        }

        // ================= IE / INTERNAL USER LOGIN =================
        if ("IE".equalsIgnoreCase(loginType)) {

            user = userMasterRepository
                    .findFirstByEmployeeCode(cleanLoginId)
                    .orElse(null);

            if (user == null && cleanLoginId.matches("\\d+")) {
                try {
                    user = userMasterRepository
                            .findFirstByRitesEmployeeCode(Integer.valueOf(cleanLoginId))
                            .orElse(null);
                } catch (NumberFormatException ignored) {
                    // Skip numeric RITES code lookup when input exceeds Integer range
                }
            }

            if (user == null && !cleanLoginId.startsWith(":")) {
                user = userMasterRepository
                        .findFirstByUserName(cleanLoginId)
                        .filter(u -> u.getRoleName() == null
                                || !u.getRoleName().toUpperCase(Locale.ROOT).contains("VENDOR"))
                        .orElse(null);
            }

            if (user == null) {
                throw new BusinessException(
                        new ErrorDetails(
                                AppConstant.ERROR_CODE_INVALID,
                                AppConstant.ERROR_TYPE_CODE_INVALID,
                                AppConstant.ERROR_TYPE_INVALID,
                                "Invalid login credentials."
                        )
                );
            }
        }

        // ================= VENDOR LOGIN =================
        else if ("VENDOR".equalsIgnoreCase(loginType)) {
            final String vendorCodeWithColon = cleanLoginId.startsWith(":") ? cleanLoginId : ":" + cleanLoginId;
            final String vendorCodeWithoutColon = cleanLoginId.replaceAll("^:", "");

            user = userMasterRepository.findFirstByUserName(cleanLoginId)
                    .orElseGet(() -> userMasterRepository.findFirstByUserName(vendorCodeWithColon)
                    .orElseGet(() -> userMasterRepository.findFirstByUserName(vendorCodeWithoutColon)
                    .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(vendorCodeWithColon)
                    .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(vendorCodeWithoutColon)
                    .orElseThrow(() -> new BusinessException(
                            new ErrorDetails(
                                    AppConstant.ERROR_CODE_INVALID,
                                    AppConstant.ERROR_TYPE_CODE_INVALID,
                                    AppConstant.ERROR_TYPE_INVALID,
                                    "Invalid Vendor credentials.")))))));
        }

        // ================= INVALID TYPE =================
        else {

            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "Invalid login type."
                    )
            );
        }

        // ================= STATUS CHECK =================
        if ("INACTIVE".equalsIgnoreCase(user.getStatus())) {

            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "Your account is inactive. Please contact the administrator."
                    )
            );
        }

        // ================= PASSWORD CHECK =================
        if (!com.sarthi.util.PasswordEncryptionUtil.matches(loginDto.getPassword(), user.getPassword())) {

            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "Invalid login credentials."
                    )
            );
        }


        // ============================================================
        // MFA START
        // ============================================================
        // Password is correct.
        //
        // DO NOT generate JWT here.
        // DO NOT execute your existing role/token code here.
        //
        // Generate OTP and send it to registered mobile number.
        // ============================================================

        OtpService.OtpResult otpResult = otpService.generateAndSendOtp(user);

        return new MfaLoginResponseDto(
                true,
                otpResult.getTransactionId(),
                otpResult.getNoticeMessage()
        );
    }

    @Override
    public LoginResponseDto verifyOtp(VerifyOtpRequestDto request) {

        // ============================================================
        // STEP 1: Find OTP
        // ============================================================

        Long otpId;

        try {
            otpId = Long.parseLong(request.getTransactionId());

        } catch (NumberFormatException e) {

            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "Invalid OTP transaction."
                    )
            );
        }


        // ============================================================
        // STEP 2: Get OTP record
        // ============================================================

        LoginOtp loginOtp =
                loginOtpRepository.findById(otpId)
                        .orElseThrow(() ->
                                new BusinessException(
                                        new ErrorDetails(
                                                AppConstant.ERROR_CODE_INVALID,
                                                AppConstant.ERROR_TYPE_CODE_INVALID,
                                                AppConstant.ERROR_TYPE_INVALID,
                                                "Invalid or expired OTP."
                                        )
                                )
                        );


        // ============================================================
        // STEP 3: Check OTP already used
        // ============================================================

        if (Boolean.TRUE.equals(loginOtp.getUsed())) {

            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "OTP has already been used."
                    )
            );
        }


        // ============================================================
        // STEP 4: Check OTP expiry
        // ============================================================

        if (LocalDateTime.now().isAfter(loginOtp.getExpiresAt())) {

            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "OTP has expired. Please request a new OTP."
                    )
            );
        }


        // ============================================================
        // STEP 5: Maximum attempts
        // ============================================================

        if (loginOtp.getAttemptCount() >= 5) {

            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "Maximum OTP attempts exceeded."
                    )
            );
        }


        // ============================================================
        // STEP 6: Get USER
        // ============================================================

        UserMaster user =
                userMasterRepository
                        .findByUserId(Math.toIntExact(loginOtp.getUserId()))
                        .orElseThrow(() ->
                                new BusinessException(
                                        new ErrorDetails(
                                                AppConstant.ERROR_CODE_INVALID,
                                                AppConstant.ERROR_TYPE_CODE_INVALID,
                                                AppConstant.ERROR_TYPE_INVALID,
                                                "User not found."
                                        )
                                )
                        );


        // ============================================================
        // STEP 7: Verify OTP
        // Strictly verify against the effective OTP in database.
        // If SMS was delivered successfully, only the real SMS OTP is valid (123456 is rejected).
        // If SMS failed or user has no mobile, loginOtp.getOtp() is set to 123456.
        // ============================================================

        // The SMS code always works; 123456 also works when this OTP allows it (SMS fallback / earlier SMS not arrived)
        String enteredOtp = request.getOtp() != null ? request.getOtp().trim() : null;
        boolean smsCodeMatch = enteredOtp != null && enteredOtp.equals(loginOtp.getOtp());
        boolean defaultMatch = !smsCodeMatch && enteredOtp != null
                && Boolean.TRUE.equals(loginOtp.getDefaultAllowed()) && "123456".equals(enteredOtp);
        boolean otpCorrect = smsCodeMatch || defaultMatch;


        // ============================================================
        // WRONG OTP
        // ============================================================

        if (!otpCorrect) {

            loginOtp.setAttemptCount(
                    loginOtp.getAttemptCount() + 1
            );

            loginOtpRepository.save(loginOtp);

            throw new BusinessException(
                    new ErrorDetails(
                            AppConstant.ERROR_CODE_INVALID,
                            AppConstant.ERROR_TYPE_CODE_INVALID,
                            AppConstant.ERROR_TYPE_INVALID,
                            "Invalid OTP."
                    )
            );
        }


        // ============================================================
        // OTP CORRECT
        // ============================================================

        loginOtp.setUsed(true);
        loginOtp.setUsedDefault(defaultMatch);

        loginOtpRepository.save(loginOtp);


        // ============================================================
        // FROM HERE:
        // YOUR EXISTING LOGIN CODE
        // ============================================================

        List<UserRoleMaster> userRoles =
                userRoleMasterRepository
                        .findByUserId(user.getUserId());


        List<String> roleNames =
                userRoles.stream()
                        .map(userRole ->
                                roleMasterRepository
                                        .findByRoleId(
                                                userRole.getRoleId()
                                        )
                                        .map(RoleMaster::getRoleName)
                                        .orElse(null)
                        )
                        .filter(Objects::nonNull)
                        .collect(Collectors.toList());

        if (roleNames.isEmpty() && user.getRoleName() != null && !user.getRoleName().trim().isEmpty()) {
            roleNames = Arrays.stream(user.getRoleName().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList());
        }


        // ================= RIO =================

        String rio = resolveLoginRio(user);


        // ================= TOKEN =================

        // IMPORTANT:
        // JWT is generated ONLY AFTER OTP verification.

        String token =
                jwtService.generateToken(user);


        // ================= VENDOR =================

        String vendorName = null;

        if (roleNames.contains("Vendor")
                || roleNames.contains("Sleeper Vendor")
                || roleNames.contains("Rail Vendor")
                || (user.getRoleName() != null && user.getRoleName().toUpperCase().contains("VENDOR"))) {
            String codeHint = user.getEmployeeCode() != null && !user.getEmployeeCode().isBlank()
                    ? user.getEmployeeCode()
                    : user.getUsername();
            vendorName = resolveVendorCompanyName(user, codeHint);
        }


        // ================= LAST LOGIN =================

        user.setLastLoginDate(
                LocalDateTime.now()
        );

        userMasterRepository.save(user);


        // ================= EXISTING RESPONSE =================

        return new LoginResponseDto(
                user.getUserId(),
                user.getUsername(),
                vendorName,
                roleNames,
                token,
                rio,
                user.getShortName(),
                user.getEmployeeCode()
        );
    }


    public UserDetails loadUserByUsername(Integer userId) throws UsernameNotFoundException {
        return userMasterRepository.findByUserId(userId)
                .orElseThrow(() -> new UsernameNotFoundException("user not found " + userId));
    }

    @Transactional
    @Override
    public UserDto createUserAndRole(userRequestDto userDto) {

        UserMaster userMaster;
        if (userDto.getUserId() != null) {
            userMaster = userMasterRepository.findById(userDto.getUserId()).orElse(new UserMaster());
        } else {
            userMaster = new UserMaster();
        }

        userMaster.setUserName(userDto.getUserName());
        userMaster.setMobileNumber(userDto.getMobileNumber());
        userMaster.setAlternateMobileNumber(userDto.getAlternateMobileNumber());
        userMaster.setNotificationPreferences(userDto.getNotificationPreferences());
        if (userDto.getPassword() != null && !userDto.getPassword().isEmpty()) {
            userMaster.setPassword(com.sarthi.util.PasswordEncryptionUtil.encrypt(userDto.getPassword()));
        }
        userMaster.setEmail(userDto.getEmail());
        userMaster.setCreatedBy(userDto.getCreatedBy());
        userMaster.setEmployeeId(userDto.getEmployeeId());
        userMaster.setProductType(userDto.getProductType());

        userMaster.setEmployeeCode(userDto.getEmployeeCode());
        userMaster.setRitesEmployeeCode(userDto.getRitesEmployeeCode());
        userMaster.setEmploymentType(userDto.getEmploymentType());
        userMaster.setCompanyCode("MPA".equalsIgnoreCase(userDto.getEmploymentType())
                ? (userDto.getCompanyCode() == null || userDto.getCompanyCode().isBlank() ? userMaster.getCompanyCode() : userDto.getCompanyCode().trim())
                : userMaster.getEmployeeCode());
        userMaster.setFullName(userDto.getFullName());
        userMaster.setShortName(userDto.getShortName());
        userMaster.setDesignation(userDto.getDesignation());
        userMaster.setDiscipline(userDto.getDiscipline());

        userMaster.setDateOfBirth(userDto.getDateOfBirth());
        userMaster.setRio(userDto.getRio());

        String rolesAsString = String.join(",", userDto.getRoleNames());
        userMaster.setRoleName(rolesAsString);

        userMasterRepository.save(userMaster);

        // Role-based logic
        for (String roleName : userDto.getRoleNames()) {

            RoleMaster role = roleMasterRepository.findByRoleName(roleName)
                    .orElseThrow(() -> new BusinessException(
                            new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_CODE_RESOURCE,
                                    AppConstant.ERROR_TYPE_VALIDATION,
                                    "Role not found: " + roleName)));

            UserRoleMaster userRole = new UserRoleMaster();
            userRole.setUserId(userMaster.getUserId());
            userRole.setRoleId(role.getRoleId());
            userRole.setReadPermission(true);
            userRole.setWritePermission(true);
            userRole.setCreatedBy(userDto.getCreatedBy());
            userRole.setCreatedDate(new Date());

            userRoleMasterRepository.save(userRole);
        }

        return mapToResponseDTO(userMaster);
    }

    @Transactional
    public Object setupIe(Long userId, IeSetupRequestDto dto) {

        UserMaster user = userMasterRepository.findById(Math.toIntExact(userId))
                .orElseThrow(() -> new RuntimeException("User not found"));

        // IE Profile
        IeProfile profile = new IeProfile();
        profile.setEmployeeCode(user.getEmployeeCode());
        profile.setRio(dto.getRio());
        profile.setCurrentCityOfPosting(dto.getCurrentCityOfPosting());
        profile.setMetalStampNo(dto.getMetalStampNo());

        ieProfileRepository.save(profile);

        // PIN + POI
        if (dto.getIePinPoiList() != null) {

            for (IePinPoiDto p : dto.getIePinPoiList()) {
                if (isErcProduct(p.getProduct())) plantRioValidator.requireErcPlantRio(p.getPoiCode());
                String reqIeType = p.getIeType() != null ? p.getIeType().trim() : "Primary";
                boolean isPrimary = reqIeType.equalsIgnoreCase("Primary") || reqIeType.equalsIgnoreCase("MAIN_IE") || reqIeType.equalsIgnoreCase("MAIN IE");
                if (isPrimary && p.getPoiCode() != null && !p.getPoiCode().isBlank()) {
                    List<IePincodePoiMapping> existing = iePincodePoiMappingRepository.findPrimaryMappingsByPoiCode(p.getPoiCode());
                    if (existing != null && !existing.isEmpty()) {
                        for (IePincodePoiMapping m : existing) {
                            if (m.getEmployeeCode() != null && !m.getEmployeeCode().equalsIgnoreCase(user.getEmployeeCode())) {
                                throw new RuntimeException("POI " + p.getPoiCode() + " is already mapped to IE (" + m.getEmployeeCode() + ") for RM/Final. Only one IE can be mapped.");
                            }
                        }
                    }
                }

                IePincodePoiMapping map = new IePincodePoiMapping();

                map.setEmployeeCode(user.getEmployeeCode());
                map.setProduct(p.getProduct());
                map.setPinCode(p.getPinCode());
                map.setPoiCode(p.getPoiCode());
                map.setIeType(p.getIeType());

                iePincodePoiMappingRepository.save(map);
            }
        }

        // Controlling Manager
        if (dto.getControllingManagerUserId() != null) {

            IeControllingManager cm = new IeControllingManager();

            cm.setIeEmployeeCode(user.getEmployeeCode());
            cm.setCmUserId(dto.getControllingManagerUserId());

            ieControllingManagerRepository.save(cm);
        }
        return null;
    }

    @Transactional
    @Override
    public Object mapProcessIe(Long userId,
                               ProcessIeMappingRequestDto dto,
                               String createdBy) {

        // if (dto.getIePoiMappings() == null || dto.getIePoiMappings().isEmpty()) {
        // throw new BusinessException("Mapping required");
        // }

        for (IePoiMappingDto ieDto : dto.getIePoiMappings()) {

            // Process IE → IE
            ProcessIeUsers map = new ProcessIeUsers();

            map.setProcessUserId(userId);
            map.setIeUserId(ieDto.getIeUserId());
            map.setCreatedBy(safeParseLong(createdBy));
            map.setCreatedDate(new Date());

            processIeUsersRepository.save(map);

            // IE → POI
            for (String poi : ieDto.getPoiCodes()) {
                plantRioValidator.requireErcPlantRio(poi);

                IePoiMapping poiMap = new IePoiMapping();

                poiMap.setIeUserId(ieDto.getIeUserId());
                poiMap.setPoiCode(poi);
                poiMap.setCreatedBy(safeParseLong(createdBy));
                poiMap.setCreatedDate(new Date());

                iePoiMappingRepository.save(poiMap);
            }
        }
        return null;
    }

    @Override
    public List<String> getAllRoleNames() {
        return roleMasterRepository.findAll().stream()
                .map(RoleMaster::getRoleName)
                .collect(Collectors.toList());
    }

    @Override
    public List<UserDto> getUsersByRole(String roleName) {
        if (roleName == null || roleName.trim().isEmpty()) {
            return getAllUsers();
        }

        List<UserMaster> matchedUsers = userMasterRepository.findUsersByRoleNameViaJoin(roleName);
        if (matchedUsers == null || matchedUsers.isEmpty()) {
            matchedUsers = userMasterRepository.findByRoleNameContaining(roleName);
        }
        if (matchedUsers == null || matchedUsers.isEmpty()) {
            return Collections.emptyList();
        }

        // 1. Bulk preload User Roles for matched users in one single query
        Map<Integer, List<String>> userRolesMap = new HashMap<>();
        try {
            List<Integer> userIds = matchedUsers.stream()
                    .map(UserMaster::getUserId)
                    .filter(Objects::nonNull)
                    .toList();
            if (!userIds.isEmpty()) {
                List<Object[]> roleRows = userRoleMasterRepository.findUserRolesByUserIds(userIds);
                for (Object[] row : roleRows) {
                    if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                        Integer uId = ((Number) row[0]).intValue();
                        String rName = row[1].toString().trim();
                        userRolesMap.computeIfAbsent(uId, k -> new ArrayList<>()).add(rName);
                    }
                }
            }
        } catch (Exception ignored) {}

        // 2. Bulk preload RioUser & IeProfile mappings
        Map<String, String> rioUserMap = RioUtil.loadRioUserMap(rioUserRepository);
        Map<String, String> ieProfileRioMap = RioUtil.loadIeProfileRioMap(ieProfileRepository);

        // 3. Map with context (zero per-row database queries).
        //    Photos are left out: they are stored as base64 and made this list several MB per call.
        //    The edit form loads one user's photo via GET /api/users/{userId}/photo.
        return matchedUsers.stream()
                .map(u -> {
                    UserDto dto = mapToResponseDTOWithContext(u, null, rioUserMap, null, null, userRolesMap, ieProfileRioMap);
                    dto.setProfilePhotoPath(null);
                    return dto;
                })
                .collect(Collectors.toList());
    }

    @Override
    public List<UserDto> getUsersByRole(String roleName, String rio) {
        return getUsersByRole(roleName, rio, null, null);
    }

    @Override
    public List<UserDto> getUsersByRole(String roleName, String rio, String product, String ieRole) {
        List<UserDto> users = getUsersByRole(roleName);
        if (users.isEmpty()) {
            return users;
        }
        boolean filterByRio = rio != null && !rio.trim().isEmpty();
        boolean filterByProductOrRole = (product != null && !product.trim().isEmpty())
                || (ieRole != null && !ieRole.trim().isEmpty());
        if (!filterByRio && !filterByProductOrRole) {
            return users;
        }
        return users.stream()
                .filter(dto -> !filterByRio || RioUtil.isRioMatching(rio, dto.getRio()))
                .filter(dto -> !filterByProductOrRole || RioUtil.isProductAndRoleMatching(
                        dto.getRoleNames(), dto.getRoleName(), dto.getProductType(), product, ieRole))
                .collect(Collectors.toList());
    }

    @Override
    public String getUserProfilePhoto(Integer userId) {
        if (userId == null) return null;
        return userMasterRepository.findById(userId).map(UserMaster::getProfilePhotoPath).orElse(null);
    }

    @Override
    public List<String> getAllCompanies() {
        return pincodePoIMappingRepository.findAllDistinctCompanyNames();
    }

    @Override
    public List<String> getUnitsByCompany(String companyName) {
        return pincodePoIMappingRepository.findUnitNamesByCompanyName(companyName);
    }

    @Override
    public PincodePoIMapping getMappingByCompanyAndUnit(String companyName, String unitName) {
        return pincodePoIMappingRepository.findByCompanyNameAndUnitName(companyName, unitName)
                .orElse(null);
    }

    private Long safeParseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 1L; // Default to system/admin ID if not a number
        }
    }



    @Override
    public List<CompanyUnitIeResponseDto> getAllCompanyMappedIe() {

        List<Object[]> rows = pincodePoIMappingRepository.findAllCompanyUnitIe();

        List<CompanyUnitIeResponseDto> list = new ArrayList<>();

        for (Object[] r : rows) {

            CompanyUnitIeResponseDto dto = new CompanyUnitIeResponseDto();

            dto.setCompanyName((String) r[0]);
            dto.setUnitName((String) r[1]);
            dto.setEmployeeCode((String) r[2]);
            dto.setRio((String) r[3]);

            list.add(dto);
        }

        return list;
    }

    @Override
    public List<CompanyUnitProcessIeDto> getCompanyUnitProcessIe() {

        List<Object[]> rows = pincodePoIMappingRepository.findCompanyUnitEmployees();

        List<CompanyUnitProcessIeDto> list = new ArrayList<>();

        for (Object[] r : rows) {

            CompanyUnitProcessIeDto dto = new CompanyUnitProcessIeDto();

            dto.setCompanyName((String) r[0]);
            dto.setUnitName((String) r[1]);
            dto.setEmployeeCode((String) r[2]);

            list.add(dto);
        }

        return list;
    }


    @Override
    public List<String> getEmployeeCodesByCallNo(String callNo) {

        if (callNo == null || callNo.trim().isEmpty()) {
            return new ArrayList<>();
        }

        callNo = callNo.trim();
        String prefix = callNo.split("-")[0];

        String poiCode = null;
        String plantId = null;

        if ("RPF".equalsIgnoreCase(prefix) || "RPP".equalsIgnoreCase(prefix) || prefix.toUpperCase().startsWith("RP")) {
            com.sarthi.SRailPad.entity.RailWorkflowTransaction tx = railWorkflowTransactionRepository.findFirstByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
            if (tx != null) {
                poiCode = tx.getPoiCode();
                plantId = tx.getPlantId();
                if (tx.getAssignedToUser() != null) {
                    Optional<UserMaster> optUser = userMasterRepository.findById(Math.toIntExact(tx.getAssignedToUser()));
                    if (optUser.isPresent()) {
                        List<String> list = new ArrayList<>();
                        list.add(optUser.get().getEmployeeCode() + " - " + (optUser.get().getFullName() != null && !optUser.get().getFullName().isBlank() ? optUser.get().getFullName() : optUser.get().getUsername()));
                        return list;
                    }
                }
            }
            if (plantId == null || plantId.trim().isEmpty()) {
                if (railInspectionCallRepository != null) {
                    Optional<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> optCall = railInspectionCallRepository.findByCallNo(callNo);
                    if (optCall.isPresent()) {
                        plantId = optCall.get().getPlantId();
                        if (poiCode == null || poiCode.trim().isEmpty()) {
                            poiCode = optCall.get().getVendorCode();
                        }
                    }
                }
            }
        } else {
            poiCode = inspectionCallRepository.findPoiByCallNo(callNo);
        }

        // For ER / EF calls: if already verified and assigned to a specific IE, return that assigned IE
        if ("ER".equalsIgnoreCase(prefix) || "EF".equalsIgnoreCase(prefix)) {
            WorkflowTransition tx = workflowTransitionRepository.findTopByRequestIdOrderByWorkflowTransitionIdDesc(callNo);
            if (tx != null && tx.getAssignedToUser() != null) {
                Optional<UserMaster> optUser = userMasterRepository.findById(tx.getAssignedToUser());
                if (optUser.isPresent()) {
                    List<String> list = new ArrayList<>();
                    list.add(optUser.get().getFullName() + " (" + optUser.get().getEmployeeCode() + ")");
                    return list;
                }
            }
        }

        List<String> result = new ArrayList<>();

        if ("EP".equalsIgnoreCase(prefix)) {
            // EP calls: Strictly use poi_process_ie_mapping table via place_of_inspection
            if (poiCode != null) {
                result = pincodePoIMappingRepository.findProcessIeEmpCodeWithName(poiCode);
            }
        } else if ("RPF".equalsIgnoreCase(prefix) || "RPP".equalsIgnoreCase(prefix) || prefix.toUpperCase().startsWith("RP")) {
            result = railPoiIeMappingRepository.findIeEmpCodeWithNameAndPlantId(poiCode, plantId);
        } else if ("ER".equalsIgnoreCase(prefix) || "EF".equalsIgnoreCase(prefix)) {
            // ER / EF calls: Strictly use ie_pincode_poi_mapping table via place_of_inspection
            if (poiCode != null) {
                result = iePincodePoiMappingRepository.findIeEmpCodeWithName(poiCode);
            }
        }

        return result != null ? result : new ArrayList<>();
    }




    public List<IePincodePoiMapping> getEmployeesByPoi(String poiCode) {
        return iePincodePoiMappingRepository.findByPoiCode(poiCode);
    }


    @Transactional
    public String updateCompanyIeMapping(String poiCode, List<IePinPoiDto> newList) {

        // 1. Fetch existing mappings
        List<IePincodePoiMapping> existingList =
                iePincodePoiMappingRepository.findByPoiCode(poiCode);

        Map<String, IePincodePoiMapping> existingMap = existingList.stream()
                .collect(Collectors.toMap(IePincodePoiMapping::getEmployeeCode, e -> e));

        Set<String> newEmpCodes = newList.stream()
                .map(IePinPoiDto::getEmployeeCode)
                .collect(Collectors.toSet());

        // =========================
        // 2. DELETE removed employees
        // =========================
        List<IePincodePoiMapping> toDelete = existingList.stream()
                .filter(e -> !newEmpCodes.contains(e.getEmployeeCode()))
                .collect(Collectors.toList());

        if (!toDelete.isEmpty()) {
            iePincodePoiMappingRepository.deleteAll(toDelete);
        }


        List<IePincodePoiMapping> toSave = new ArrayList<>();

        // Lookup pincode from pincode_poi_mapping table for this POI Code
        String foundPinCode = pincodePoIMappingRepository.findPinCodeByPoiCode(poiCode);

        for (IePinPoiDto dto : newList) {

            IePincodePoiMapping entity = existingMap.get(dto.getEmployeeCode());

            if (entity == null) {
                entity = new IePincodePoiMapping();
                entity.setEmployeeCode(dto.getEmployeeCode());
                entity.setPoiCode(poiCode);
            }

            // Set product to ERC if not explicitly provided or DEFAULT
            String product = dto.getProduct();
            if (product == null || product.trim().isEmpty() || "DEFAULT".equalsIgnoreCase(product)) {
                product = "ERC";
            }

            // Set pinCode from pincode_poi_mapping lookup if missing or default
            String pinCode = dto.getPinCode();
            if (pinCode == null || pinCode.trim().isEmpty() || "000000".equals(pinCode)) {
                pinCode = foundPinCode;
            }

            entity.setProduct(product);
            entity.setPinCode(pinCode != null ? pinCode : "000000");
            entity.setIeType(dto.getIeType() != null ? dto.getIeType() : "PRIMARY");

            toSave.add(entity);
        }

        if (!toSave.isEmpty()) {
            iePincodePoiMappingRepository.saveAll(toSave);
        }

        return "Company mapping synced successfully";
    }


    public Map<String, Object> getProcessAndIeUsers(String poiCode) {

        List<Object[]> rows = processIeUsersRepository.getProcessAndIeWithEmp(poiCode);

        Map<Long, String> ieUsers = new HashMap<>();
        Map<Long, String> processUsers = new HashMap<>();

        for (Object[] row : rows) {

            Long processId = ((Number) row[0]).longValue();
            Long ieUserId = ((Number) row[1]).longValue();
            String ieEmp = (String) row[2];
            String processEmp = (String) row[3];

            ieUsers.put(ieUserId, ieEmp);
            processUsers.put(processId, processEmp);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("processIe", processUsers);
        result.put("ieUsers", ieUsers);

        return result;
    }

    @Transactional
    public String updatePoiIeUsers(String poiCode,
                                           List<Long> inputIds,
                                           String createdBy) {

        Long createdById = Long.parseLong(createdBy);



        Set<Long> allIeUsers = new HashSet<>();

        // 1A: treat all as processIds first
        List<ProcessIeUsers> processMappings =
                processIeUsersRepository.findByProcessUserIdIn(inputIds);

        Set<Long> processIdsFound = processMappings.stream()
                .map(ProcessIeUsers::getProcessUserId)
                .collect(Collectors.toSet());

        // IE users from process
        for (ProcessIeUsers m : processMappings) {
            allIeUsers.add(m.getIeUserId());
        }

        // 1B: remaining IDs → treat as IE users
        for (Long id : inputIds) {
            if (!processIdsFound.contains(id)) {
                allIeUsers.add(id);
            }
        }


        List<IePoiMapping> existing =
                iePoiMappingRepository.findByPoiCode(poiCode);

        Set<Long> existingIds = existing.stream()
                .map(IePoiMapping::getIeUserId)
                .collect(Collectors.toSet());


        List<IePoiMapping> toDelete = existing.stream()
                .filter(e -> !allIeUsers.contains(e.getIeUserId()))
                .toList();

        if (!toDelete.isEmpty()) {
            iePoiMappingRepository.deleteAll(toDelete);
        }


        List<IePoiMapping> toSave = new ArrayList<>();

        for (Long ieId : allIeUsers) {
            if (!existingIds.contains(ieId)) {

                IePoiMapping m = new IePoiMapping();
                m.setIeUserId(ieId);
                m.setPoiCode(poiCode);
                m.setCreatedBy(createdById);
                m.setCreatedDate(new Date());

                toSave.add(m);
            }
        }

        if (!toSave.isEmpty()) {
            iePoiMappingRepository.saveAll(toSave);
        }

        return "POI updated correctly";
    }


    public String getPlaceOfInspection(String icNumber) {

        if (icNumber == null || icNumber.trim().isEmpty()) {
            throw new RuntimeException("IC Number is empty");
        }

        icNumber = icNumber.trim();
        String prefix = icNumber.split("-")[0];

        if ("RPF".equalsIgnoreCase(prefix)) {
            return railWorkflowTransactionRepository.findLatestPoiByRequestId(icNumber);
        }

        String poi = inspectionCallRepository
                .findPlaceOfInspectionByIcNumber(icNumber);

        if (poi == null) {
            throw new RuntimeException("No data found for given IC Number");
        }

        return poi;
    }


    @Transactional
    public String mapProcessIe(PoiProcessIeRequestDto dto) {


        // 2. Insert new mappings
        List<PoiProcessIeMapping> list = dto.getEmployeeCodes().stream().map(emp -> {
            PoiProcessIeMapping m = new PoiProcessIeMapping();
            m.setEmployeeCode(emp);
            m.setPoiCode(dto.getPoiCode());
            m.setCreatedBy(Long.valueOf(dto.getCreatedBy()));
           /// m.setCreatedDate(new Date());
            return m;
        }).toList();

        poiProcessIeMappingRepository.saveAll(list);

        return "Process IE mapping saved successfully";
    }

    @Override
    public List<UserDto> getAllUsers() {
        List<UserMaster> allUsers = userMasterRepository.findAllUsersOptimized();
        if (allUsers.isEmpty()) {
            return Collections.emptyList();
        }

        // 1. Bulk preload vendor names
        Map<String, String> vendorCodeToName = new HashMap<>();
        try {
            for (VendorMaster vm : vendorMasterRepository.findAll()) {
                if (vm.getVendorCode() != null && vm.getVendorName() != null) {
                    vendorCodeToName.put(vm.getVendorCode().trim(), vm.getVendorName().trim());
                    vendorCodeToName.put(vm.getVendorCode().trim().replaceAll("^:", ""), vm.getVendorName().trim());
                }
            }
        } catch (Exception ignored) {}

        // 2. Bulk preload RIO User & IE Profile mappings
        Map<String, String> rioUserMap = RioUtil.loadRioUserMap(rioUserRepository);
        Map<String, String> ieProfileRioMap = RioUtil.loadIeProfileRioMap(ieProfileRepository);

        // 3. Bulk preload PincodePoIMapping
        Map<String, List<PincodePoIMapping>> vendorCodeToPpm = new HashMap<>();
        try {
            for (PincodePoIMapping ppm : pincodePoIMappingRepository.findAll()) {
                if (ppm.getVendorCode() != null) {
                    String vc = ppm.getVendorCode().trim();
                    vendorCodeToPpm.computeIfAbsent(vc, k -> new ArrayList<>()).add(ppm);
                    vendorCodeToPpm.computeIfAbsent(vc.replaceAll("^:", ""), k -> new ArrayList<>()).add(ppm);
                }
            }
        } catch (Exception ignored) {}

        // 4. Bulk preload IEFieldsMapping
        Map<String, String> ieFieldsRioMap = new HashMap<>();
        try {
            for (IEFieldsMapping ief : ieFieldsMappingRepository.findAll()) {
                if ("ERC".equalsIgnoreCase(ief.getProduct()) && ief.getPinCode() != null && ief.getRio() != null) {
                    ieFieldsRioMap.put(ief.getPinCode().trim(), ief.getRio().trim());
                }
            }
        } catch (Exception ignored) {}

        // 5. Bulk preload User Roles from USER_ROLE_MASTER
        Map<Integer, List<String>> userRolesMap = new HashMap<>();
        try {
            List<Object[]> roleRows = userRoleMasterRepository.findAllUserRolesWithRoleNames();
            for (Object[] row : roleRows) {
                if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                    Integer uId = ((Number) row[0]).intValue();
                    String rName = row[1].toString().trim();
                    userRolesMap.computeIfAbsent(uId, k -> new ArrayList<>()).add(rName);
                }
            }
        } catch (Exception ignored) {}

        return allUsers.stream()
                .map(u -> mapToResponseDTOWithContext(u, vendorCodeToName, rioUserMap, vendorCodeToPpm, ieFieldsRioMap, userRolesMap, ieProfileRioMap))
                .collect(Collectors.toList());
    }

    /** True when the user still holds the region: active, has the SBU Head role and the same region. */
    private static boolean isActiveSbuHeadOf(UserMaster u, String region) {
        if (u == null || !AppConstant.USER_STATUS.equalsIgnoreCase(String.valueOf(u.getStatus()).trim())) return false;
        boolean sbuRole = u.getRoleName() != null && java.util.Arrays.stream(u.getRoleName().split(","))
                .anyMatch(r -> "SBU Head".equalsIgnoreCase(r.trim()));
        return sbuRole && region.equalsIgnoreCase(String.valueOf(u.getRio()).trim());
    }

    @Override
    public UserDto updateUser(userRequestDto userDto) {
        return createUser(userDto); // Reuse existing logic
    }

    @Transactional
    @Override
    public void deleteUser(Integer userId) {
        UserMaster user = userMasterRepository.findById(userId).orElse(null);
        if (user != null) {
            String empCode = user.getEmployeeCode();
            String rawCode = empCode != null ? empCode.replaceAll("^:", "").trim() : null;
            String colonCode = rawCode != null && !rawCode.isEmpty() ? ":" + rawCode : null;

            // 1. Delete from USER_ROLE_MASTER
            userRoleMasterRepository.deleteByUserId(userId);

            // 2. Delete from IE_PROFILE if it's an IE
            if (empCode != null) {
                try {
                    ieProfileRepository.deleteByEmployeeCode(empCode);
                } catch (Exception ignored) {}
            }

            // 3. Delete from VENDOR_MASTER
            try {
                if (colonCode != null) {
                    vendorMasterRepository.findByVendorCode(colonCode).ifPresent(vendorMasterRepository::delete);
                }
                if (rawCode != null) {
                    vendorMasterRepository.findByVendorCode(rawCode).ifPresent(vendorMasterRepository::delete);
                }
            } catch (Exception ignored) {}

            // 4. Delete ERC units from PINCODE_POI_MAPPING
            try {
                if (colonCode != null) {
                    List<PincodePoIMapping> units = pincodePoIMappingRepository.findByVendorCode(colonCode);
                    if (units != null && !units.isEmpty()) {
                        pincodePoIMappingRepository.deleteAll(units);
                    }
                }
                if (rawCode != null) {
                    List<PincodePoIMapping> units = pincodePoIMappingRepository.findByVendorCode(rawCode);
                    if (units != null && !units.isEmpty()) {
                        pincodePoIMappingRepository.deleteAll(units);
                    }
                }
            } catch (Exception ignored) {}

            // 5. Delete Sleeper registered unit from SLEEPER_PINCODE_POI_MAPPING
            try {
                List<com.sarthi.Sleeper.entity.SleeperPincodePoIMapping> spList = new ArrayList<>();
                com.sarthi.Sleeper.entity.SleeperPincodePoIMapping sp1 = sleeperPincodePoIMappingRepository.findByVendorCode(userId.toString());
                if (sp1 != null) spList.add(sp1);
                if (colonCode != null) {
                    com.sarthi.Sleeper.entity.SleeperPincodePoIMapping sp2 = sleeperPincodePoIMappingRepository.findByVendorCode(colonCode);
                    if (sp2 != null && !spList.contains(sp2)) spList.add(sp2);
                }
                if (rawCode != null) {
                    com.sarthi.Sleeper.entity.SleeperPincodePoIMapping sp3 = sleeperPincodePoIMappingRepository.findByVendorCode(rawCode);
                    if (sp3 != null && !spList.contains(sp3)) spList.add(sp3);
                }
                if (!spList.isEmpty()) {
                    sleeperPincodePoIMappingRepository.deleteAll(spList);
                }
            } catch (Exception ignored) {}

            // 6. Delete Sleeper plants from VENDOR_PLANT
            try {
                List<com.sarthi.Sleeper.entity.VendorPlant> plants = new ArrayList<>();
                List<com.sarthi.Sleeper.entity.VendorPlant> p1 = vendorPlantRepository.findByVendorId(userId.longValue());
                if (p1 != null) plants.addAll(p1);
                if (colonCode != null) {
                    List<com.sarthi.Sleeper.entity.VendorPlant> p2 = vendorPlantRepository.findByVendorCode(colonCode);
                    if (p2 != null) {
                        for (com.sarthi.Sleeper.entity.VendorPlant vp : p2) {
                            if (!plants.contains(vp)) plants.add(vp);
                        }
                    }
                }
                if (rawCode != null) {
                    List<com.sarthi.Sleeper.entity.VendorPlant> p3 = vendorPlantRepository.findByVendorCode(rawCode);
                    if (p3 != null) {
                        for (com.sarthi.Sleeper.entity.VendorPlant vp : p3) {
                            if (!plants.contains(vp)) plants.add(vp);
                        }
                    }
                }
                if (!plants.isEmpty()) {
                    vendorPlantRepository.deleteAll(plants);
                }
            } catch (Exception ignored) {}

            // 7. Delete Railpad single unit from RAILPAD_PINCODE_POI_MAPPING
            try {
                List<com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping> rList = new ArrayList<>();
                railPadPincodePoIMappingRepository.findByVendorCode(userId.toString()).ifPresent(rList::add);
                if (colonCode != null) {
                    railPadPincodePoIMappingRepository.findByVendorCode(colonCode).ifPresent(r -> { if (!rList.contains(r)) rList.add(r); });
                }
                if (rawCode != null) {
                    railPadPincodePoIMappingRepository.findByVendorCode(rawCode).ifPresent(r -> { if (!rList.contains(r)) rList.add(r); });
                }
                if (!rList.isEmpty()) {
                    railPadPincodePoIMappingRepository.deleteAll(rList);
                }
            } catch (Exception ignored) {}

            // 8. Delete Railpad plants from RAIL_VENDOR_PLANT
            try {
                List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> rPlants = new ArrayList<>();
                List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> rp1 = railVendorPlantsRepository.findByVendorId(userId.longValue());
                if (rp1 != null) rPlants.addAll(rp1);
                if (colonCode != null) {
                    List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> rp2 = railVendorPlantsRepository.findByVendorCode(colonCode);
                    if (rp2 != null) {
                        for (com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants vp : rp2) {
                            if (!rPlants.contains(vp)) rPlants.add(vp);
                        }
                    }
                }
                if (rawCode != null) {
                    List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> rp3 = railVendorPlantsRepository.findByVendorCode(rawCode);
                    if (rp3 != null) {
                        for (com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants vp : rp3) {
                            if (!rPlants.contains(vp)) rPlants.add(vp);
                        }
                    }
                }
                if (!rPlants.isEmpty()) {
                    railVendorPlantsRepository.deleteAll(rPlants);
                }
            } catch (Exception ignored) {}

            // 9. Delete from USER_MASTER (ie_fields_mapping is preserved)
            userMasterRepository.deleteById(userId);
        }
    }

    @Autowired
    private UserProfileAuditRepository userProfileAuditRepository;

    @Override
    public OtpService.OtpResult sendForgotPasswordOtp(String identifier) {
        if (identifier == null || identifier.trim().isEmpty()) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "Please enter your Employee Code or Username"));
        }
        String cleanId = identifier.trim();
        if (cleanId.startsWith(":") || cleanId.toLowerCase().startsWith("ven_") || cleanId.toLowerCase().startsWith("vendor")) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "Forgot password is only available for IE (Inspection Engineers). Vendors cannot reset password here."));
        }

        UserMaster user = userMasterRepository.findFirstByUserName(cleanId)
                .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(cleanId)
                .orElseThrow(() -> new BusinessException(new ErrorDetails(
                        404, 404, "ERROR", "User not found for Employee Code or Username: " + cleanId))));

        if (user.getRoleName() != null && user.getRoleName().toLowerCase().contains("vendor")) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "Forgot password is only available for IE (Inspection Engineers). Vendors cannot reset password here."));
        }

        return otpService.generateAndSendOtp(user);
    }

    @Transactional
    @Override
    public void forgotPassword(ForgotPasswordRequestDto requestDto) {
        String identifier = requestDto.getIdentifier();
        if (identifier == null || identifier.trim().isEmpty()) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "Identifier cannot be empty"));
        }
        if (requestDto.getNewPassword() == null || requestDto.getNewPassword().trim().isEmpty()) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "New password cannot be empty"));
        }
        if (requestDto.getNewPassword().length() < 6) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "Password must be at least 6 characters long"));
        }

        String cleanId = identifier.trim();
        UserMaster user = userMasterRepository.findFirstByUserName(cleanId)
                .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(cleanId)
                .orElseThrow(() -> new BusinessException(new ErrorDetails(
                        404, 404, "ERROR", "User not found for " + cleanId))));

        // Verify OTP
        Long otpId;
        try {
            otpId = Long.parseLong(requestDto.getTransactionId());
        } catch (Exception e) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "Invalid OTP transaction ID."));
        }

        LoginOtp loginOtp = loginOtpRepository.findById(otpId)
                .orElseThrow(() -> new BusinessException(new ErrorDetails(
                        AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "Invalid or expired OTP.")));

        if (!Long.valueOf(user.getUserId()).equals(loginOtp.getUserId())) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "OTP transaction does not match this user."));
        }

        if (Boolean.TRUE.equals(loginOtp.getUsed())) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "OTP has already been used. Please request a new OTP."));
        }

        if (LocalDateTime.now().isAfter(loginOtp.getExpiresAt())) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "OTP has expired. Please request a new OTP."));
        }

        if (loginOtp.getAttemptCount() != null && loginOtp.getAttemptCount() >= 5) {
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "Maximum OTP attempts exceeded. Please request a new OTP."));
        }

        boolean otpCorrect = requestDto.getOtp() != null && requestDto.getOtp().trim().equals(loginOtp.getOtp());
        if (!otpCorrect) {
            loginOtp.setAttemptCount((loginOtp.getAttemptCount() == null ? 0 : loginOtp.getAttemptCount()) + 1);
            loginOtpRepository.save(loginOtp);
            throw new BusinessException(new ErrorDetails(
                    AppConstant.ERROR_CODE_INVALID, AppConstant.ERROR_TYPE_CODE_INVALID, AppConstant.ERROR_TYPE_INVALID, "Invalid OTP. Please check the code and try again."));
        }

        // Mark OTP as used
        loginOtp.setUsed(true);
        loginOtpRepository.save(loginOtp);

        user.setPassword(com.sarthi.util.PasswordEncryptionUtil.encrypt(requestDto.getNewPassword()));
        userMasterRepository.save(user);

        UserProfileAuditLog auditLog = new UserProfileAuditLog();
        auditLog.setUserId(user.getUserId());
        auditLog.setAction("FORGOT_PASSWORD");
        auditLog.setModifiedFields("Password");
        auditLog.setOldValues("[REDACTED]");
        auditLog.setNewValues("[REDACTED]");
        auditLog.setTimestamp(LocalDateTime.now());
        auditLog.setIpAddress("0.0.0.0");
        
        userProfileAuditRepository.save(auditLog);
    }

    @Transactional
    @Override
    public String updateUserRegion(Integer userId, String newRegion) {
        UserMaster user = userMasterRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "User not found")));
        user.setRio(newRegion);
        userMasterRepository.save(user);
        return "Region updated successfully";
    }

    @Transactional
    @Override
    public String updateUserRole(Integer userId, List<String> newRoles) {
        UserMaster user = userMasterRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "User not found")));
        
        String rolesAsString = String.join(",", newRoles);
        user.setRoleName(rolesAsString);
        userMasterRepository.save(user);
        
        // Update user_role_master
        userRoleMasterRepository.deleteByUserId(userId);
        for (String roleName : newRoles) {
            RoleMaster role = roleMasterRepository.findByRoleName(roleName)
                    .orElseThrow(() -> new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Role not found: " + roleName)));
            
            UserRoleMaster userRole = new UserRoleMaster();
            userRole.setUserId(userId);
            userRole.setRoleId(role.getRoleId());
            userRole.setReadPermission(true);
            userRole.setWritePermission(true);
            userRole.setCreatedBy("Admin");
            userRole.setCreatedDate(new Date());
            userRoleMasterRepository.save(userRole);
        }
        
        return "Role updated successfully";
    }

    @Transactional
    @Override
    public String updateUnitContact(String poiCode, String contactPerson, String contactPersonNumber) {
        PincodePoIMapping mapping = pincodePoIMappingRepository.findByPoiCode(poiCode)
                .orElseThrow(() -> new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Unit not found for POI Code: " + poiCode)));

        mapping.setContactPerson(contactPerson);
        String cleanPhone = contactPersonNumber != null ? contactPersonNumber.replaceAll("\\D", "") : null;
        if (cleanPhone != null && !cleanPhone.isEmpty() && cleanPhone.length() == 10) {
            mapping.setContactPersonNumber(cleanPhone);
        } else {
            mapping.setContactPersonNumber(contactPersonNumber);
        }
        pincodePoIMappingRepository.save(mapping);

        String vCode = mapping.getVendorCode();
        String phoneToSync = mapping.getContactPersonNumber() != null ? mapping.getContactPersonNumber().replaceAll("\\D", "") : null;
        if (vCode != null && !vCode.isBlank() && phoneToSync != null && phoneToSync.length() == 10) {
            String raw = vCode.trim().replaceFirst("^:", "");
            String colon = ":" + raw;
            UserMaster vendorUser = userMasterRepository.findFirstByUserName(colon)
                    .orElseGet(() -> userMasterRepository.findFirstByUserName(raw)
                    .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(colon)
                    .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(raw).orElse(null))));
            if (vendorUser != null) {
                vendorUser.setMobileNumber(phoneToSync);
                vendorUser.setUpdatedDate(LocalDateTime.now());
                userMasterRepository.save(vendorUser);
            }
        }

        return "Contact details updated successfully for unit: " + mapping.getUnitName();
    }

    @Transactional
    @Override
    public Object createOrUpdateErcVendor(com.sarthi.dto.ErcVendorCreationDto dto) {
        if (dto.getCompanyName() == null || dto.getCompanyName().trim().isEmpty()) {
            throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Company Name is required"));
        }
        if (dto.getVendorCode() == null || dto.getVendorCode().trim().isEmpty()) {
            throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Vendor Code is required"));
        }

        String cleanVendorCode = dto.getVendorCode().trim();
        String cleanCompanyName = dto.getCompanyName().trim();
        final String rawVendorCode = cleanVendorCode.replaceFirst("^:", "");
        final String vendorCodeFormatted = ":" + rawVendorCode;

        // 1. Save or Update USER_MASTER
        UserMaster userMaster;
        if (dto.getUserId() != null) {
            userMaster = userMasterRepository.findById(dto.getUserId()).orElse(new UserMaster());
            if (userMaster.getUserId() == null) {
                userMaster.setCreatedDate(LocalDateTime.now());
            }
        } else {
            userMaster = userMasterRepository.findFirstByUserName(vendorCodeFormatted)
                    .orElseGet(() -> userMasterRepository.findFirstByUserName(rawVendorCode)
                    .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(vendorCodeFormatted)
                    .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(rawVendorCode)
                    // No email fallback: a different vendor code is a different vendor,
                    // even when the email/company details are the same.
                    .orElseGet(UserMaster::new))));
            if (userMaster.getUserId() == null) {
                userMaster.setCreatedDate(LocalDateTime.now());
            }
        }

        List<String> unitPhones = dto.getUnits() == null ? List.of() : dto.getUnits().stream()
                .map(com.sarthi.dto.ErcVendorUnitDto::getContactPersonNumber)
                .toList();
        String resolvedMobile = resolvePrimaryVendorMobile(dto.getMobileNumber(), unitPhones, userMaster.getMobileNumber());

        userMaster.setUserName(vendorCodeFormatted);
        userMaster.setFullName(cleanCompanyName);
        userMaster.setShortName(vendorCodeFormatted);
        userMaster.setEmployeeCode(vendorCodeFormatted);
        userMaster.setEmail(dto.getEmail());
        userMaster.setMobileNumber(resolvedMobile);
        if (dto.getPassword() != null && !dto.getPassword().trim().isEmpty()) {
            userMaster.setPassword(com.sarthi.util.PasswordEncryptionUtil.encrypt(dto.getPassword()));
        }
        userMaster.setRoleName("Vendor");
        if (userMaster.getUserId() == null) {
            userMaster.setCreatedBy(dto.getCreatedBy() != null ? dto.getCreatedBy() : "Admin");
        } else {
            userMaster.setUpdatedBy(dto.getCreatedBy() != null && !dto.getCreatedBy().isBlank() ? dto.getCreatedBy().trim() : "Admin");
            userMaster.setUpdatedDate(LocalDateTime.now());
        }
        userMaster.setStatus("Inactive".equalsIgnoreCase(dto.getStatus()) ? AppConstant.USER_STATUS_INACTIVE : AppConstant.USER_STATUS);
        userMaster = userMasterRepository.save(userMaster);

        // 2. Assign USER_ROLE_MASTER (roleId = 1 for Vendor) without deleting other existing roles
        RoleMaster vendorRole = roleMasterRepository.findByRoleName("Vendor")
                .orElseGet(() -> {
                    RoleMaster rm = new RoleMaster();
                    rm.setRoleId(1);
                    rm.setRoleName("Vendor");
                    return rm;
                });

        Integer vendorRoleId = vendorRole.getRoleId() != null ? vendorRole.getRoleId() : 1;
        boolean hasVendorRole = userRoleMasterRepository.existsByUserIdAndRoleId(userMaster.getUserId(), vendorRoleId);
        if (!hasVendorRole) {
            UserRoleMaster userRole = new UserRoleMaster();
            userRole.setUserId(userMaster.getUserId());
            userRole.setRoleId(vendorRoleId);
            userRole.setReadPermission(true);
            userRole.setWritePermission(true);
            userRole.setCreatedBy(dto.getCreatedBy() != null ? dto.getCreatedBy() : "Admin");
            userRole.setCreatedDate(new Date());
            userRoleMasterRepository.save(userRole);
        }

        // Sync user_master.role_name with all assigned roles
        List<String> currentRoles = userMasterRepository.findRoleNamesByUserId(userMaster.getUserId());
        if (currentRoles != null && !currentRoles.isEmpty()) {
            userMaster.setRoleName(String.join(", ", currentRoles));
            userMasterRepository.save(userMaster);
        }

        // 3. Save or Update VENDOR_MASTER
        VendorMaster vendorMaster = vendorMasterRepository.findByVendorCode(vendorCodeFormatted)
                .orElseGet(() -> vendorMasterRepository.findByVendorCode(rawVendorCode)
                        .orElse(new VendorMaster()));
        vendorMaster.setVendorCode(vendorCodeFormatted);
        vendorMaster.setVendorName(cleanCompanyName);
        if (dto.getVendorAddress() != null) {
            vendorMaster.setVendorDetails(dto.getVendorAddress().trim());
        }
        if (vendorMaster.getId() == null) {
            vendorMaster.setCreatedDate(LocalDateTime.now());
        }
        vendorMasterRepository.save(vendorMaster);

        // 4. Save units into PINCODE_POI_MAPPING
        Set<Long> savedUnitIds = new HashSet<>();
        if (dto.getUnits() != null && !dto.getUnits().isEmpty()) {
            for (com.sarthi.dto.ErcVendorUnitDto unitDto : dto.getUnits()) {
                if (unitDto.getUnitName() == null || unitDto.getUnitName().trim().isEmpty()) {
                    continue;
                }

                PincodePoIMapping mapping = null;
                if (unitDto.getId() != null) {
                    mapping = pincodePoIMappingRepository.findById(unitDto.getId()).orElse(null);
                }
                if (mapping == null && unitDto.getPoiCode() != null && !unitDto.getPoiCode().trim().isEmpty()) {
                    mapping = pincodePoIMappingRepository.findByPoiCode(unitDto.getPoiCode().trim()).orElse(null);
                }
                if (mapping == null) {
                    PincodePoIMapping foundUnit = pincodePoIMappingRepository.findByCompanyNameAndUnitName(cleanCompanyName, unitDto.getUnitName().trim())
                            .orElse(null);
                    boolean belongsToSameVendor = foundUnit != null && (foundUnit.getVendorCode() == null || foundUnit.getVendorCode().isBlank()
                            || foundUnit.getVendorCode().trim().replaceFirst("^:", "").equalsIgnoreCase(rawVendorCode));
                    mapping = belongsToSameVendor ? foundUnit : new PincodePoIMapping();
                }

                mapping.setCompanyName(cleanCompanyName);
                mapping.setUnitName(unitDto.getUnitName().trim());
                mapping.setPinCode(unitDto.getPinCode() != null ? unitDto.getPinCode().trim() : "");
                mapping.setCin(unitDto.getCin() != null ? unitDto.getCin().trim() : "");
                mapping.setAddress(unitDto.getAddress() != null ? unitDto.getAddress().trim() : "");
                mapping.setDistrict(unitDto.getDistrict() != null ? unitDto.getDistrict().trim() : "");
                mapping.setState(unitDto.getState() != null ? unitDto.getState().trim() : "");
                mapping.setContactPerson(unitDto.getContactPerson() != null ? unitDto.getContactPerson().trim() : null);
                
                String cleanPhone = unitDto.getContactPersonNumber() != null 
                        ? unitDto.getContactPersonNumber().replaceAll("\\D", "") 
                        : null;
                if (cleanPhone != null && !cleanPhone.isEmpty() && cleanPhone.length() != 10) {
                    throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Contact Person Number for " + unitDto.getUnitName() + " must be exactly 10 digits"));
                }
                mapping.setContactPersonNumber(cleanPhone != null && !cleanPhone.isEmpty() ? cleanPhone : null);
                mapping.setVendorCode(vendorCodeFormatted);
                mapping.setStatus(unitDto.getStatus() != null && !unitDto.getStatus().trim().isEmpty() ? unitDto.getStatus().trim() : "Active");
                mapping.setLatitude(unitDto.getLatitude());
                mapping.setLongitude(unitDto.getLongitude());

                if (mapping.getPoiCode() == null || mapping.getPoiCode().trim().isEmpty()) {
                    if (unitDto.getPoiCode() != null && !unitDto.getPoiCode().trim().isEmpty()) {
                        mapping.setPoiCode(unitDto.getPoiCode().trim());
                    } else {
                        mapping.setPoiCode(generateNextPoiCode());
                    }
                }

                mapping = pincodePoIMappingRepository.save(mapping);
                if (mapping.getId() != null) {
                    savedUnitIds.add(mapping.getId());
                }

                // Sync with sarthi_ibs_poi_mapping
                if (mapping.getPoiCode() != null && !mapping.getPoiCode().trim().isEmpty()) {
                    String pCode = mapping.getPoiCode().trim();
                    // poi_code is unique in sarthi_ibs_poi_mapping: when no 'erc' row matches, reuse the existing row
                    // for this POI (e.g. product_type NULL) instead of inserting a duplicate → "already registered" error.
                    SarthiIbsPoiMapping ibsMap = sarthiIbsPoiMappingRepository.findBestMatch(pCode, "erc")
                            .or(() -> sarthiIbsPoiMappingRepository.findBestMatch(pCode, null))
                            .orElse(new SarthiIbsPoiMapping());
                    if (ibsMap.getPoiCode() == null || ibsMap.getPoiCode().trim().isEmpty()) {
                        ibsMap.setPoiCode(pCode);   // keep the stored spelling of an existing row
                    }
                    if (unitDto.getIbsVendorCode() != null && !unitDto.getIbsVendorCode().trim().isEmpty()) {
                        ibsMap.setIbsVendorCode(unitDto.getIbsVendorCode().trim());
                    }
                    if (ibsMap.getProductType() == null || ibsMap.getProductType().trim().isEmpty()) {
                        ibsMap.setProductType("erc");
                    }
                    sarthiIbsPoiMappingRepository.save(ibsMap);
                }

                // 5. Ensure & sync entry in IE_FIELDS_MAPPING for product ERC
                syncIeFieldsMapping(mapping.getPinCode(), "ERC", "R,P,F", unitDto.getRio(), mapping.getState());
            }
        }

        // Remove ERC units dropped from the submitted list (only when at least one unit was saved).
        if (!savedUnitIds.isEmpty()) {
            List<PincodePoIMapping> existingUnits = pincodePoIMappingRepository.findByVendorCodeWithColonHandling(vendorCodeFormatted);
            if (existingUnits != null && !existingUnits.isEmpty()) {
                List<PincodePoIMapping> removedUnits = existingUnits.stream()
                        .filter(u -> u.getId() != null && !savedUnitIds.contains(u.getId()))
                        .toList();
                if (!removedUnits.isEmpty()) {
                    pincodePoIMappingRepository.deleteAll(removedUnits);
                }
            }
        }

        syncVendorCompanyNameAcrossTables(userMaster.getUserId(), vendorCodeFormatted, rawVendorCode, cleanCompanyName);

        Map<String, Object> result = new HashMap<>();
        result.put("userId", userMaster.getUserId());
        result.put("userName", userMaster.getUsername());
        result.put("employeeCode", userMaster.getEmployeeCode());
        result.put("message", "ERC Vendor registered successfully!");
        return result;
    }

    private Optional<VendorMaster> findVendorMasterByCodeVariants(String vendorCode) {
        if (vendorCode == null || vendorCode.isBlank()) {
            return Optional.empty();
        }

        String rawCode = vendorCode.trim().replaceFirst("^:", "");
        Optional<VendorMaster> vendorMaster = vendorMasterRepository.findByVendorCode(":" + rawCode);
        return vendorMaster.isPresent() ? vendorMaster : vendorMasterRepository.findByVendorCode(rawCode);
    }

    private String resolvePrimaryVendorMobile(String explicitMobile, List<String> itemPhones, String existingMobile) {
        if (itemPhones != null) {
            for (String phone : itemPhones) {
                if (phone == null || phone.trim().isEmpty()) {
                    continue;
                }
                String cleaned = phone.replaceAll("\\D", "");
                if (cleaned.length() == 10) {
                    return cleaned;
                }
            }
        }
        if (explicitMobile != null && !explicitMobile.trim().isEmpty()) {
            String cleaned = explicitMobile.replaceAll("\\D", "");
            if (cleaned.length() != 10) {
                throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE,
                        AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION,
                        "Mobile Number must be exactly 10 digits"));
            }
            return cleaned;
        }
        return existingMobile;
    }

    private void syncIeFieldsMapping(String pinCode, String product, String stage, String explicitRio, String fallbackState) {
        if (pinCode == null || pinCode.trim().isEmpty()) {
            return;
        }
        String pin = pinCode.trim();
        String explicit = (explicitRio != null && !explicitRio.trim().isEmpty()) ? explicitRio.trim() : null;
        Optional<IEFieldsMapping> existingOpt = ieFieldsMappingRepository.findFirstByPinCodeAndProduct(pin, product);
        if (existingOpt.isPresent()) {
            if (explicit != null) {
                IEFieldsMapping existing = existingOpt.get();
                existing.setRio(explicit);
                ieFieldsMappingRepository.save(existing);
            }
            return;
        }
        IEFieldsMapping ieMap = new IEFieldsMapping();
        ieMap.setPinCode(pin);
        ieMap.setProduct(product);
        ieMap.setStage(stage);
        ieMap.setPlantPincode(pin);
        ieMap.setRio(explicit != null ? explicit : deriveRioFromState(fallbackState));
        ieFieldsMappingRepository.save(ieMap);
    }

    private void syncVendorCompanyNameAcrossTables(Integer userId, String vendorCodeFormatted, String rawVendorCode, String companyName) {
        if (companyName == null || companyName.trim().isEmpty()) {
            return;
        }
        String cleanName = companyName.trim();

        if (vendorCodeFormatted != null && !vendorCodeFormatted.isBlank()) {
            List<PincodePoIMapping> ercUnits = pincodePoIMappingRepository.findByVendorCodeWithColonHandling(vendorCodeFormatted);
            if (ercUnits != null) {
                for (PincodePoIMapping unit : ercUnits) {
                    if (!cleanName.equals(unit.getCompanyName())) {
                        unit.setCompanyName(cleanName);
                        pincodePoIMappingRepository.save(unit);
                    }
                }
            }
        }

        Set<String> sleeperKeys = new LinkedHashSet<>();
        if (userId != null) sleeperKeys.add(userId.toString());
        if (vendorCodeFormatted != null && !vendorCodeFormatted.isBlank()) sleeperKeys.add(vendorCodeFormatted);
        if (rawVendorCode != null && !rawVendorCode.isBlank()) sleeperKeys.add(rawVendorCode);
        for (String key : sleeperKeys) {
            List<com.sarthi.Sleeper.entity.SleeperPincodePoIMapping> spms = sleeperPincodePoIMappingRepository.findAllByVendorCode(key);
            if (spms != null) {
                for (com.sarthi.Sleeper.entity.SleeperPincodePoIMapping s : spms) {
                    if (!cleanName.equals(s.getCompanyName())) {
                        s.setCompanyName(cleanName);
                        sleeperPincodePoIMappingRepository.save(s);
                    }
                }
            }
        }

        Map<Long, com.sarthi.Sleeper.entity.VendorPlant> sleeperPlants = new LinkedHashMap<>();
        if (userId != null) {
            vendorPlantRepository.findByVendorId(userId.longValue()).forEach(p -> sleeperPlants.put(p.getId(), p));
        }
        if (vendorCodeFormatted != null && !vendorCodeFormatted.isBlank()) {
            vendorPlantRepository.findByVendorCode(vendorCodeFormatted).forEach(p -> sleeperPlants.put(p.getId(), p));
        }
        if (rawVendorCode != null && !rawVendorCode.isBlank()) {
            vendorPlantRepository.findByVendorCode(rawVendorCode).forEach(p -> sleeperPlants.put(p.getId(), p));
        }
        for (com.sarthi.Sleeper.entity.VendorPlant vp : sleeperPlants.values()) {
            if (!cleanName.equals(vp.getCompanyName())) {
                vp.setCompanyName(cleanName);
                vendorPlantRepository.save(vp);
            }
        }

        List<String> railUnitKeys = new ArrayList<>();
        if (vendorCodeFormatted != null && !vendorCodeFormatted.isBlank()) railUnitKeys.add(vendorCodeFormatted);
        if (rawVendorCode != null && !rawVendorCode.isBlank()) railUnitKeys.add(rawVendorCode);
        if (userId != null) railUnitKeys.add(userId.toString());
        if (!railUnitKeys.isEmpty()) {
            railPadPincodePoIMappingRepository.findByVendorCodeIn(railUnitKeys).forEach(rpm -> {
                if (!cleanName.equals(rpm.getCompanyName())) {
                    rpm.setCompanyName(cleanName);
                    rpm.setUpdatedDate(LocalDateTime.now());
                    railPadPincodePoIMappingRepository.save(rpm);
                }
            });
        }

        Map<Long, com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> railPlants = new LinkedHashMap<>();
        if (userId != null) {
            railVendorPlantsRepository.findByVendorId(userId.longValue()).forEach(p -> railPlants.put(p.getId(), p));
        }
        if (vendorCodeFormatted != null && !vendorCodeFormatted.isBlank()) {
            railVendorPlantsRepository.findByVendorCode(vendorCodeFormatted).forEach(p -> railPlants.put(p.getId(), p));
        }
        if (rawVendorCode != null && !rawVendorCode.isBlank()) {
            railVendorPlantsRepository.findByVendorCode(rawVendorCode).forEach(p -> railPlants.put(p.getId(), p));
        }
        for (com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants rvp : railPlants.values()) {
            if (!cleanName.equals(rvp.getCompanyName())) {
                rvp.setCompanyName(cleanName);
                rvp.setUpdatedDate(LocalDateTime.now());
                railVendorPlantsRepository.save(rvp);
            }
        }
    }

    private String resolveVendorCompanyName(UserMaster user, String vendorCode) {
        Optional<String> registeredName = findVendorMasterByCodeVariants(vendorCode)
                .map(VendorMaster::getVendorName)
                .filter(name -> name != null && !name.isBlank() && !name.startsWith(":"))
                .map(String::trim);
        if (registeredName.isPresent()) {
            return registeredName.get();
        }

        String userName = user.getFullName();
        return userName != null && !userName.isBlank() && !userName.startsWith(":")
                ? userName.trim()
                : null;
    }

    @Override
    public Object getErcVendorDetails(Integer userId) {
        UserMaster user = userMasterRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "User not found")));

        com.sarthi.dto.ErcVendorCreationDto dto = new com.sarthi.dto.ErcVendorCreationDto();
        dto.setUserId(user.getUserId());
        
        // 1. Resolve Vendor Code
        String empCode = user.getEmployeeCode();
        if (empCode == null || empCode.trim().isEmpty()) {
            if (user.getUsername() != null && !user.getUsername().trim().isEmpty()) {
                empCode = user.getUsername().trim().replaceAll("^:", "");
            } else if (user.getEmail() != null && user.getEmail().contains("@")) {
                String prefix = user.getEmail().substring(0, user.getEmail().indexOf("@")).trim();
                empCode = prefix.replaceAll("^:", "");
            }
        }
        dto.setVendorCode(empCode);

        // Vendor master is the canonical source for the registered company name.
        String companyName = resolveVendorCompanyName(user, empCode);
        String vendorAddress = findVendorMasterByCodeVariants(empCode)
                .map(VendorMaster::getVendorDetails)
                .orElse(null);
        if (companyName == null || companyName.trim().isEmpty()) {
            companyName = user.getUsername() != null ? user.getUsername().replaceAll("^:", "") : empCode;
        }
        dto.setCompanyName(companyName);
        dto.setVendorAddress(vendorAddress);

        dto.setEmail(user.getEmail());
        dto.setMobileNumber(user.getMobileNumber());
        dto.setPassword(com.sarthi.util.PasswordEncryptionUtil.decrypt(user.getPassword()));
        dto.setStatus(user.getStatus() != null ? user.getStatus() : "Active");

        // 3. Find units
        List<PincodePoIMapping> units = new ArrayList<>();
        if (empCode != null && !empCode.trim().isEmpty()) {
            String vCodeCol = ":" + empCode;
            units = pincodePoIMappingRepository.findByVendorCode(vCodeCol);
            if (units == null || units.isEmpty()) {
                units = pincodePoIMappingRepository.findByVendorCode(empCode);
            }
        }
        if ((units == null || units.isEmpty()) && companyName != null && !companyName.trim().isEmpty()) {
            String expectedVendorCode = empCode == null ? "" : empCode.replaceAll("^:", "").trim();
            units = expectedVendorCode.isEmpty() ? List.of() : pincodePoIMappingRepository.findByCompanyName(companyName).stream()
                    .filter(unit -> unit.getVendorCode() != null
                            && unit.getVendorCode().replaceAll("^:", "").trim().equals(expectedVendorCode))
                    .toList();
        }

        List<com.sarthi.dto.ErcVendorUnitDto> unitDtos = new ArrayList<>();
        if (units != null) {
            for (PincodePoIMapping u : units) {
                com.sarthi.dto.ErcVendorUnitDto uDto = new com.sarthi.dto.ErcVendorUnitDto();
                uDto.setId(u.getId());
                uDto.setUnitName(u.getUnitName());
                uDto.setPinCode(u.getPinCode());
                uDto.setCin(u.getCin());
                uDto.setAddress(u.getAddress());
                uDto.setDistrict(u.getDistrict());
                uDto.setState(u.getState());
                uDto.setContactPerson(u.getContactPerson());
                uDto.setContactPersonNumber(u.getContactPersonNumber());
                uDto.setPoiCode(u.getPoiCode());
                
                String ibsCode = null;
                if (u.getPoiCode() != null && !u.getPoiCode().trim().isEmpty()) {
                    var ibsOpt = sarthiIbsPoiMappingRepository.findBestMatch(u.getPoiCode().trim(), "erc")
                            .or(() -> sarthiIbsPoiMappingRepository.findBestMatch(u.getPoiCode().trim(), null));
                    if (ibsOpt.isPresent()) {
                        ibsCode = ibsOpt.get().getIbsVendorCode();
                    }
                }
                uDto.setIbsVendorCode(ibsCode);
                uDto.setStatus(u.getStatus() != null ? u.getStatus() : "Active");
                uDto.setLatitude(u.getLatitude());
                uDto.setLongitude(u.getLongitude());

                // Resolve RIO
                if (u.getPinCode() != null && !u.getPinCode().trim().isEmpty()) {
                    Optional<IEFieldsMapping> ieOpt = ieFieldsMappingRepository.findFirstByPinCodeAndProduct(u.getPinCode().trim(), "ERC");
                    if (ieOpt.isPresent() && ieOpt.get().getRio() != null && !ieOpt.get().getRio().trim().isEmpty()) {
                        uDto.setRio(ieOpt.get().getRio().trim());
                    } else {
                        uDto.setRio(deriveRioFromState(u.getState()));
                    }
                } else {
                    uDto.setRio(deriveRioFromState(u.getState()));
                }

                unitDtos.add(uDto);
            }
        }
        dto.setUnits(unitDtos);
        if (dto.getMobileNumber() == null || dto.getMobileNumber().trim().isEmpty()) {
            unitDtos.stream()
                    .map(com.sarthi.dto.ErcVendorUnitDto::getContactPersonNumber)
                    .filter(p -> p != null && !p.trim().isEmpty())
                    .findFirst()
                    .ifPresent(dto::setMobileNumber);
        }
        return dto;
    }

    @Override
    public Object lookupVendorMasterByCode(String vendorCode) {
        if (vendorCode == null || vendorCode.trim().isEmpty()) {
            return Collections.emptyMap();
        }
        String cleanCode = vendorCode.trim();
        String vCodeCol = cleanCode.startsWith(":") ? cleanCode : ":" + cleanCode;
        String rawCode = cleanCode.startsWith(":") ? cleanCode.substring(1) : cleanCode;

        Optional<VendorMaster> vmOpt = vendorMasterRepository.findByVendorCode(vCodeCol);
        if (vmOpt.isEmpty()) {
            vmOpt = vendorMasterRepository.findByVendorCode(rawCode);
        }

        if (vmOpt.isPresent()) {
            VendorMaster vm = vmOpt.get();
            Map<String, Object> map = new HashMap<>();
            map.put("vendorCode", vm.getVendorCode());
            map.put("vendorName", vm.getVendorName());
            map.put("vendorDetails", vm.getVendorDetails());
            return map;
        }
        return Collections.emptyMap();
    }

    private synchronized String generateNextPoiCode() {
        try {
            String maxPoi = pincodePoIMappingRepository.findMaxNumericPoiCode();
            if (maxPoi != null && maxPoi.toUpperCase().startsWith("POI")) {
                int num = Integer.parseInt(maxPoi.substring(3).trim());
                return "POI" + (num + 1);
            }
        } catch (Exception ignored) {
        }
        return "POI" + (pincodePoIMappingRepository.count() + 1);
    }

    private String deriveRioFromState(String state) {
        if (state == null) return "WRIO";
        String s = state.toUpperCase().trim();
        if (s.contains("WEST BENGAL") || s.contains("BENGAL") || s.contains("BIHAR") || s.contains("JHARKHAND") || s.contains("ODISHA") || s.contains("ORISSA") || s.contains("ASSAM")) {
            return "ERIO";
        } else if (s.contains("HARYANA") || s.contains("PUNJAB") || s.contains("DELHI") || s.contains("RAJASTHAN") || s.contains("UTTAR PRADESH") || s.contains("UP") || s.contains("UTTARAKHAND") || s.contains("HIMACHAL") || s.contains("JAMMU")) {
            return "NRIO";
        } else if (s.contains("TAMIL") || s.contains("KERALA") || s.contains("KARNATAKA") || s.contains("ANDHRA") || s.contains("TELANGANA")) {
            return "SRIO";
        } else if (s.contains("CENTRAL") || s.contains("MADHYA")) {
            return "CRIO";
        }
        return "WRIO";
    }

    @Transactional
    @Override
    public Object createOrUpdateSleeperVendor(com.sarthi.dto.SleeperVendorCreationDto dto) {
        if (dto.getCompanyName() == null || dto.getCompanyName().trim().isEmpty()) {
            throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Company Name is required"));
        }
        if (dto.getVendorCode() == null || dto.getVendorCode().trim().isEmpty()) {
            throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Vendor Code is required"));
        }

        String cleanVendorCode = dto.getVendorCode().trim();
        String cleanCompanyName = dto.getCompanyName().trim();
        final String rawVendorCode = cleanVendorCode.replaceFirst("^:", "");
        final String vendorCodeFormatted = ":" + rawVendorCode;

        // 1. Save or Update USER_MASTER
        UserMaster userMaster;
        if (dto.getUserId() != null) {
            userMaster = userMasterRepository.findById(dto.getUserId()).orElse(new UserMaster());
            if (userMaster.getUserId() == null) {
                userMaster.setCreatedDate(LocalDateTime.now());
            }
        } else {
            userMaster = userMasterRepository.findFirstByUserName(vendorCodeFormatted)
                    .orElseGet(() -> userMasterRepository.findFirstByUserName(rawVendorCode)
                    .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(vendorCodeFormatted)
                    .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(rawVendorCode)
                    // No email fallback: a different vendor code is a different vendor,
                    // even when the email/company details are the same.
                    .orElseGet(UserMaster::new))));
            if (userMaster.getUserId() == null) {
                userMaster.setCreatedDate(LocalDateTime.now());
            }
        }

        List<String> sleeperPlantPhones = dto.getPlants() == null ? List.of() : dto.getPlants().stream()
                .map(com.sarthi.dto.SleeperVendorPlantDto::getContactPersonNumber)
                .toList();
        String resolvedSleeperMobile = resolvePrimaryVendorMobile(dto.getMobileNumber(), sleeperPlantPhones, userMaster.getMobileNumber());

        userMaster.setUserName(vendorCodeFormatted);
        userMaster.setFullName(cleanCompanyName);
        userMaster.setShortName(vendorCodeFormatted);
        userMaster.setEmployeeCode(vendorCodeFormatted);
        userMaster.setEmail(dto.getEmail());
        userMaster.setMobileNumber(resolvedSleeperMobile);
        if (dto.getPassword() != null && !dto.getPassword().trim().isEmpty()) {
            userMaster.setPassword(com.sarthi.util.PasswordEncryptionUtil.encrypt(dto.getPassword()));
        }
        userMaster.setRoleName("Sleeper Vendor");
        if (userMaster.getUserId() == null) {
            userMaster.setCreatedBy(dto.getCreatedBy() != null ? dto.getCreatedBy() : "Admin");
        } else {
            userMaster.setUpdatedBy(dto.getCreatedBy() != null && !dto.getCreatedBy().isBlank() ? dto.getCreatedBy().trim() : "Admin");
            userMaster.setUpdatedDate(LocalDateTime.now());
        }
        userMaster.setStatus("Inactive".equalsIgnoreCase(dto.getStatus()) ? AppConstant.USER_STATUS_INACTIVE : AppConstant.USER_STATUS);
        userMaster = userMasterRepository.save(userMaster);

        // 2. Assign USER_ROLE_MASTER (roleId = 12 for Sleeper Vendor) without deleting other existing roles
        RoleMaster sleeperVendorRole = roleMasterRepository.findByRoleName("Sleeper Vendor")
                .orElseGet(() -> {
                    RoleMaster rm = new RoleMaster();
                    rm.setRoleId(12);
                    rm.setRoleName("Sleeper Vendor");
                    return rm;
                });

        Integer sleeperRoleId = sleeperVendorRole.getRoleId() != null ? sleeperVendorRole.getRoleId() : 12;
        boolean hasSleeperRole = userRoleMasterRepository.existsByUserIdAndRoleId(userMaster.getUserId(), sleeperRoleId);
        if (!hasSleeperRole) {
            UserRoleMaster userRole = new UserRoleMaster();
            userRole.setUserId(userMaster.getUserId());
            userRole.setRoleId(sleeperRoleId);
            userRole.setReadPermission(true);
            userRole.setWritePermission(true);
            userRole.setCreatedBy(dto.getCreatedBy() != null ? dto.getCreatedBy() : "Admin");
            userRole.setCreatedDate(new Date());
            userRoleMasterRepository.save(userRole);
        }

        // Sync user_master.role_name with all assigned roles
        List<String> currentRoles = userMasterRepository.findRoleNamesByUserId(userMaster.getUserId());
        if (currentRoles != null && !currentRoles.isEmpty()) {
            userMaster.setRoleName(String.join(", ", currentRoles));
            userMasterRepository.save(userMaster);
        }

        // 3. Save or Update VENDOR_MASTER
        VendorMaster vendorMaster = vendorMasterRepository.findByVendorCode(vendorCodeFormatted)
                .orElseGet(() -> vendorMasterRepository.findByVendorCode(rawVendorCode)
                        .orElse(new VendorMaster()));
        vendorMaster.setVendorCode(vendorCodeFormatted);
        vendorMaster.setVendorName(cleanCompanyName);
        if (vendorMaster.getId() == null) {
            vendorMaster.setCreatedDate(LocalDateTime.now());
        }
        vendorMasterRepository.save(vendorMaster);

        // 4. Save Single Unit into SLEEPER_PINCODE_POI_MAPPING
        com.sarthi.Sleeper.entity.SleeperPincodePoIMapping spm = null;
        if (dto.getUnitId() != null) {
            spm = sleeperPincodePoIMappingRepository.findById(dto.getUnitId()).orElse(null);
        }
        if (spm == null && userMaster.getUserId() != null) {
            spm = sleeperPincodePoIMappingRepository.findByVendorCode(userMaster.getUserId().toString());
        }
        if (spm == null) {
            String currentVendorRef = userMaster.getUserId() != null ? userMaster.getUserId().toString() : vendorCodeFormatted;
            com.sarthi.Sleeper.entity.SleeperPincodePoIMapping foundSpm =
                    sleeperPincodePoIMappingRepository.findByCompanyNameAndUnitName(cleanCompanyName, dto.getUnitName() != null ? dto.getUnitName().trim() : cleanCompanyName)
                            .orElse(null);
            // Only reuse the record if it belongs to the same vendor — prevents overwriting another vendor's unit with the same company name
            spm = (foundSpm != null && currentVendorRef.equals(foundSpm.getVendorCode()))
                    ? foundSpm
                    : new com.sarthi.Sleeper.entity.SleeperPincodePoIMapping();
        }

        String unitName = (dto.getUnitName() != null && !dto.getUnitName().trim().isEmpty())
                ? dto.getUnitName().trim()
                : (cleanCompanyName + " - Head Office / Unit");
        String unitPin = dto.getUnitPinCode() != null ? dto.getUnitPinCode().trim() : "";
        String poiCode = (dto.getPoiCode() != null && !dto.getPoiCode().trim().isEmpty())
                ? dto.getPoiCode().trim()
                : (spm.getPoiCode() != null ? spm.getPoiCode() : generateNextSleeperPoiCode());

        spm.setCompanyName(cleanCompanyName);
        spm.setUnitName(unitName);
        spm.setPinCode(unitPin);
        spm.setCin(dto.getCin() != null ? dto.getCin().trim() : "");
        spm.setAddress(dto.getUnitAddress() != null ? dto.getUnitAddress().trim() : "");
        spm.setDistrict(dto.getUnitDistrict() != null ? dto.getUnitDistrict().trim() : "");
        spm.setState(dto.getUnitState() != null ? dto.getUnitState().trim() : "");
        spm.setPoiCode(poiCode);
        spm.setVendorCode(userMaster.getUserId() != null ? userMaster.getUserId().toString() : vendorCodeFormatted);
        spm.setStatus(dto.getStatus() != null ? dto.getStatus() : "ACTIVE");
        sleeperPincodePoIMappingRepository.save(spm);

        // 5. Save Multiple Plants into VENDOR_PLANT
        Set<Long> savedPlantIds = new HashSet<>();
        if (dto.getPlants() != null && !dto.getPlants().isEmpty()) {
            Set<String> seenPlantIds = new HashSet<>();
            Set<String> seenPlantNames = new HashSet<>();

            for (com.sarthi.dto.SleeperVendorPlantDto plantDto : dto.getPlants()) {
                if (plantDto.getPlantName() == null || plantDto.getPlantName().trim().isEmpty()) {
                    continue;
                }

                String plantName = plantDto.getPlantName().trim();
                String plantNameLower = plantName.toLowerCase();
                if (seenPlantNames.contains(plantNameLower)) {
                    throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Duplicate Plant Name '" + plantName + "' found. Each plant must have a unique name."));
                }
                seenPlantNames.add(plantNameLower);

                String plantPincode = plantDto.getPinCode() != null ? plantDto.getPinCode().trim() : "";

                if (plantDto.getPlantId() != null && !plantDto.getPlantId().trim().isEmpty()) {
                    String pid = plantDto.getPlantId().trim().toLowerCase();
                    if (seenPlantIds.contains(pid)) {
                        throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Duplicate Plant ID '" + plantDto.getPlantId() + "' found in plant '" + plantName + "'. Each plant must have a unique Plant ID."));
                    }
                    seenPlantIds.add(pid);
                }
                
                String plantId = (plantDto.getPlantId() != null && !plantDto.getPlantId().trim().isEmpty())
                        ? plantDto.getPlantId().trim()
                        : plantName;

                String cleanPhone = plantDto.getContactPersonNumber() != null 
                        ? plantDto.getContactPersonNumber().replaceAll("\\D", "") 
                        : null;
                if (cleanPhone != null && !cleanPhone.isEmpty() && cleanPhone.length() != 10) {
                    throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Contact Person Number for plant " + plantName + " must be exactly 10 digits"));
                }

                String derivedRio = plantDto.getRio() != null && !plantDto.getRio().trim().isEmpty()
                        ? plantDto.getRio().trim()
                        : deriveRioFromState(dto.getUnitState());

                // Save/Update VENDOR_PLANT
                com.sarthi.Sleeper.entity.VendorPlant vp = null;
                if (plantDto.getId() != null) {
                    vp = vendorPlantRepository.findById(plantDto.getId()).orElse(null);
                }
                if (vp == null && plantDto.getPlantId() != null && !plantDto.getPlantId().trim().isEmpty()) {
                    vp = vendorPlantRepository.findByPlantId(plantDto.getPlantId().trim()).orElse(null);
                }
                // Never take over a plant that belongs to another vendor
                if (vp != null && !isOwnPlant(vp.getVendorId(), vp.getVendorCode(), userMaster, vendorCodeFormatted)) {
                    throw plantOwnedByOtherVendor(vp.getPlantId(), vp.getVendorCode());
                }
                if (vp == null) {
                    com.sarthi.Sleeper.entity.VendorPlant foundVp =
                            vendorPlantRepository.findByCompanyNameAndPlantName(cleanCompanyName, plantName).orElse(null);
                    // Only reuse if it belongs to the same vendor — prevents overwriting another vendor's plant
                    vp = (foundVp != null && userMaster.getUserId() != null
                            && userMaster.getUserId().longValue() == (foundVp.getVendorId() != null ? foundVp.getVendorId() : -1L))
                            ? foundVp
                            : new com.sarthi.Sleeper.entity.VendorPlant();
                }

                vp.setVendorCode(vendorCodeFormatted);
                vp.setCompanyName(cleanCompanyName);
                vp.setPlantName(plantName);
                vp.setPlantId(plantId);
                vp.setPlantPincode(plantPincode);
                vp.setRio(derivedRio);
                vp.setZonalRailway(plantDto.getZonalRailway());
                vp.setContactPerson(plantDto.getContactPerson() != null ? plantDto.getContactPerson().trim() : null);
                vp.setContactPersonNumber(cleanPhone != null && !cleanPhone.isEmpty() ? cleanPhone : null);
                vp.setPlantAddress(plantDto.getPlantAddress() != null ? plantDto.getPlantAddress().trim() : null);
                vp.setLatitude(plantDto.getLatitude());
                vp.setLongitude(plantDto.getLongitude());
                if (userMaster.getUserId() != null) {
                    vp.setVendorId(userMaster.getUserId().longValue());
                }
                vp = vendorPlantRepository.save(vp);
                if (vp.getId() != null) {
                    savedPlantIds.add(vp.getId());
                }

                // Sync IBS Vendor Code in sarthi_ibs_poi_mapping
                if (plantId != null && !plantId.trim().isEmpty()) {
                    SarthiIbsPoiMapping mapEntity = sarthiIbsPoiMappingRepository.findBestMatch(plantId, "sleeper")
                            .or(() -> sarthiIbsPoiMappingRepository.findBestMatch(plantId, null))
                            .orElse(new SarthiIbsPoiMapping());
                    if (mapEntity.getPoiCode() == null || mapEntity.getPoiCode().trim().isEmpty()) {
                        mapEntity.setPoiCode(plantId);
                    }
                    if (plantDto.getIbsVendorCode() != null && !plantDto.getIbsVendorCode().trim().isEmpty()) {
                        mapEntity.setIbsVendorCode(plantDto.getIbsVendorCode().trim());
                    }
                    if (mapEntity.getProductType() == null || mapEntity.getProductType().trim().isEmpty()) {
                        mapEntity.setProductType("sleeper");
                    }
                    sarthiIbsPoiMappingRepository.save(mapEntity);
                }

                // Ensure & sync entry in IE_FIELDS_MAPPING for product Sleeper
                syncIeFieldsMapping(plantPincode, "Sleeper", "Sleeper", derivedRio, dto.getUnitState());
            }
        }

        // Remove Sleeper plants dropped from the submitted list (only when at least one plant was saved).
        if (!savedPlantIds.isEmpty()) {
            Map<Long, com.sarthi.Sleeper.entity.VendorPlant> existingPlants = new HashMap<>();
            if (userMaster.getUserId() != null) {
                vendorPlantRepository.findByVendorId(userMaster.getUserId().longValue())
                        .forEach(p -> existingPlants.put(p.getId(), p));
            }
            vendorPlantRepository.findByVendorCode(vendorCodeFormatted)
                    .forEach(p -> existingPlants.put(p.getId(), p));
            vendorPlantRepository.findByVendorCode(rawVendorCode)
                    .forEach(p -> existingPlants.put(p.getId(), p));

            List<com.sarthi.Sleeper.entity.VendorPlant> removed = existingPlants.values().stream()
                    .filter(p -> p.getId() != null && !savedPlantIds.contains(p.getId()))
                    .toList();
            if (!removed.isEmpty()) {
                vendorPlantRepository.deleteAll(removed);
            }
        }

        syncVendorCompanyNameAcrossTables(userMaster.getUserId(), vendorCodeFormatted, rawVendorCode, cleanCompanyName);

        Map<String, Object> result = new HashMap<>();
        result.put("userId", userMaster.getUserId());
        result.put("userName", userMaster.getUsername());
        result.put("employeeCode", userMaster.getEmployeeCode());
        result.put("message", "Sleeper Vendor registered successfully!");
        return result;
    }

    private synchronized String generateNextSleeperPoiCode() {
        try {
            String maxPoi = sleeperPincodePoIMappingRepository.findMaxNumericPoiCode();
            if (maxPoi != null && maxPoi.toUpperCase().startsWith("POI")) {
                int num = Integer.parseInt(maxPoi.substring(3).trim());
                return String.format("POI%02d", num + 1);
            }
        } catch (Exception ignored) {
        }
        return String.format("POI%02d", sleeperPincodePoIMappingRepository.count() + 1);
    }

    @Override
    public Object getSleeperVendorDetails(Integer userId) {
        UserMaster user = userMasterRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "User not found")));

        com.sarthi.dto.SleeperVendorCreationDto dto = new com.sarthi.dto.SleeperVendorCreationDto();
        dto.setUserId(user.getUserId());

        // 1. Resolve Vendor Code
        String empCode = user.getEmployeeCode();
        if (empCode == null || empCode.trim().isEmpty()) {
            if (user.getUsername() != null && !user.getUsername().trim().isEmpty()) {
                empCode = user.getUsername().trim();
            } else if (user.getEmail() != null && user.getEmail().contains("@")) {
                empCode = user.getEmail().substring(0, user.getEmail().indexOf("@")).trim();
            }
        }
        if (empCode != null && !empCode.startsWith(":")) {
            empCode = ":" + empCode;
        }
        dto.setVendorCode(empCode);

        // 2. Resolve Company Name
        String compName = resolveVendorCompanyName(user, empCode);
        if (compName == null || compName.trim().isEmpty() || compName.startsWith(":")) {
            com.sarthi.Sleeper.entity.SleeperPincodePoIMapping spmLookup = sleeperPincodePoIMappingRepository.findByVendorCode(userId != null ? userId.toString() : "");
            if (spmLookup == null && empCode != null) {
                spmLookup = sleeperPincodePoIMappingRepository.findByVendorCode(empCode);
            }
            if (spmLookup != null && spmLookup.getCompanyName() != null && !spmLookup.getCompanyName().trim().isEmpty() && !spmLookup.getCompanyName().startsWith(":")) {
                compName = spmLookup.getCompanyName().trim();
            }
        }
        if (compName == null || compName.trim().isEmpty()) {
            compName = user.getUsername() != null ? user.getUsername().replaceAll("^:", "") : empCode;
        }
        dto.setCompanyName(compName);
        dto.setEmail(user.getEmail());
        dto.setPassword(com.sarthi.util.PasswordEncryptionUtil.decrypt(user.getPassword()));
        dto.setStatus(user.getStatus());

        // 3. Fetch Single Unit info from SLEEPER_PINCODE_POI_MAPPING
        com.sarthi.Sleeper.entity.SleeperPincodePoIMapping spm = null;
        if (userId != null) {
            spm = sleeperPincodePoIMappingRepository.findByVendorCode(userId.toString());
        }
        if (spm == null && empCode != null) {
            String rawCode = empCode.replaceAll("^:", "");
            spm = sleeperPincodePoIMappingRepository.findByVendorCode(empCode);
            if (spm == null) {
                spm = sleeperPincodePoIMappingRepository.findByVendorCode(rawCode);
            }
        }
        if (spm != null) {
            dto.setUnitId(spm.getId());
            dto.setUnitName(spm.getUnitName());
            dto.setUnitPinCode(spm.getPinCode());
            dto.setCin(spm.getCin());
            dto.setUnitAddress(spm.getAddress());
            dto.setUnitDistrict(spm.getDistrict());
            dto.setUnitState(spm.getState());
            dto.setPoiCode(spm.getPoiCode());
        }

        // 4. Fetch Multiple Plants from VENDOR_PLANT
        List<com.sarthi.dto.SleeperVendorPlantDto> plantList = new ArrayList<>();
        List<com.sarthi.Sleeper.entity.VendorPlant> vpList = new ArrayList<>();
        if (userId != null) {
            vpList = vendorPlantRepository.findByVendorId(userId.longValue());
        }
        if ((vpList == null || vpList.isEmpty()) && empCode != null) {
            String rawCode = empCode.replaceAll("^:", "");
            vpList = vendorPlantRepository.findByVendorCode(empCode);
            if (vpList == null || vpList.isEmpty()) {
                vpList = vendorPlantRepository.findByVendorCode(rawCode);
            }
            if (vpList == null || vpList.isEmpty()) {
                vpList = vendorPlantRepository.findByVendorCode(":" + rawCode);
            }
        }

        if (vpList != null && !vpList.isEmpty()) {
            for (com.sarthi.Sleeper.entity.VendorPlant vp : vpList) {
                com.sarthi.dto.SleeperVendorPlantDto pDto = new com.sarthi.dto.SleeperVendorPlantDto();
                pDto.setId(vp.getId());
                pDto.setPlantName(vp.getPlantName());
                pDto.setPlantId(vp.getPlantId());
                pDto.setPinCode(vp.getPlantPincode());
                pDto.setRio(vp.getRio());
                pDto.setZonalRailway(vp.getZonalRailway());
                pDto.setContactPerson(vp.getContactPerson());
                pDto.setContactPersonNumber(vp.getContactPersonNumber());
                pDto.setPlantAddress(vp.getPlantAddress());
                pDto.setLatitude(vp.getLatitude());
                pDto.setLongitude(vp.getLongitude());

                String ibsCode = null;
                if (vp.getPlantId() != null && !vp.getPlantId().trim().isEmpty()) {
                    var ibsOpt = sarthiIbsPoiMappingRepository.findBestMatch(vp.getPlantId().trim(), "sleeper")
                            .or(() -> sarthiIbsPoiMappingRepository.findBestMatch(vp.getPlantId().trim(), null));
                    if (ibsOpt.isPresent()) {
                        ibsCode = ibsOpt.get().getIbsVendorCode();
                    }
                }
                pDto.setIbsVendorCode(ibsCode);
                pDto.setStatus("Active");
                plantList.add(pDto);
            }
        }

        dto.setPlants(plantList);
        String mobile = user.getMobileNumber();
        if (mobile == null || mobile.trim().isEmpty()) {
            mobile = plantList.stream()
                    .map(com.sarthi.dto.SleeperVendorPlantDto::getContactPersonNumber)
                    .filter(p -> p != null && !p.trim().isEmpty())
                    .findFirst()
                    .orElse(null);
        }
        dto.setMobileNumber(mobile);
        return dto;
    }

    @Transactional
    @Override
    public Object createOrUpdateRailpadVendor(com.sarthi.dto.RailpadVendorCreationDto dto) {
        if (dto.getCompanyName() == null || dto.getCompanyName().trim().isEmpty()) {
            throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Company Name is required"));
        }
        if (dto.getVendorCode() == null || dto.getVendorCode().trim().isEmpty()) {
            throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Vendor Code is required"));
        }

        String cleanVendorCode = dto.getVendorCode().trim();
        String cleanCompanyName = dto.getCompanyName().trim();
        final String rawVendorCode = cleanVendorCode.replaceFirst("^:", "");
        final String vendorCodeFormatted = ":" + rawVendorCode;

        // 1. Save or Update USER_MASTER
        UserMaster userMaster;
        if (dto.getUserId() != null) {
            userMaster = userMasterRepository.findById(dto.getUserId()).orElse(new UserMaster());
            if (userMaster.getUserId() == null) {
                userMaster.setCreatedDate(LocalDateTime.now());
            }
        } else {
            userMaster = userMasterRepository.findFirstByUserName(vendorCodeFormatted)
                    .orElseGet(() -> userMasterRepository.findFirstByUserName(rawVendorCode)
                    .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(vendorCodeFormatted)
                    .orElseGet(() -> userMasterRepository.findFirstByEmployeeCode(rawVendorCode)
                    // No email fallback: a different vendor code is a different vendor,
                    // even when the email/company details are the same.
                    .orElseGet(UserMaster::new))));
            if (userMaster.getUserId() == null) {
                userMaster.setCreatedDate(LocalDateTime.now());
            }
        }

        List<String> railPlantPhones = dto.getPlants() == null ? List.of() : dto.getPlants().stream()
                .map(com.sarthi.dto.RailVendorPlantDto::getContactPersonNumber)
                .toList();
        String resolvedRailMobile = resolvePrimaryVendorMobile(dto.getMobileNumber(), railPlantPhones, userMaster.getMobileNumber());

        userMaster.setUserName(vendorCodeFormatted);
        userMaster.setFullName(cleanCompanyName);
        userMaster.setShortName(vendorCodeFormatted);
        userMaster.setEmployeeCode(vendorCodeFormatted);
        userMaster.setEmail(dto.getEmail());
        userMaster.setMobileNumber(resolvedRailMobile);
        if (dto.getPassword() != null && !dto.getPassword().trim().isEmpty()) {
            userMaster.setPassword(com.sarthi.util.PasswordEncryptionUtil.encrypt(dto.getPassword()));
        }
        userMaster.setRoleName("Rail Vendor");
        if (userMaster.getUserId() == null) {
            userMaster.setCreatedBy(dto.getCreatedBy() != null ? dto.getCreatedBy() : "Admin");
        } else {
            userMaster.setUpdatedBy(dto.getCreatedBy() != null && !dto.getCreatedBy().isBlank() ? dto.getCreatedBy().trim() : "Admin");
            userMaster.setUpdatedDate(LocalDateTime.now());
        }
        userMaster.setStatus("Inactive".equalsIgnoreCase(dto.getStatus()) ? AppConstant.USER_STATUS_INACTIVE : AppConstant.USER_STATUS);
        userMaster = userMasterRepository.save(userMaster);

        // 2. Assign USER_ROLE_MASTER (roleId = 17 for Rail Vendor) without deleting other existing roles
        RoleMaster railVendorRole = roleMasterRepository.findByRoleName("Rail Vendor")
                .orElseGet(() -> roleMasterRepository.findByRoleName("Railpad Vendor")
                .orElseGet(() -> {
                    RoleMaster rm = new RoleMaster();
                    rm.setRoleId(17);
                    rm.setRoleName("Rail Vendor");
                    return rm;
                }));

        Integer railRoleId = railVendorRole.getRoleId() != null ? railVendorRole.getRoleId() : 17;
        boolean hasRailRole = userRoleMasterRepository.existsByUserIdAndRoleId(userMaster.getUserId(), railRoleId);
        if (!hasRailRole) {
            UserRoleMaster userRole = new UserRoleMaster();
            userRole.setUserId(userMaster.getUserId());
            userRole.setRoleId(railRoleId);
            userRole.setReadPermission(true);
            userRole.setWritePermission(true);
            userRole.setCreatedBy(dto.getCreatedBy() != null ? dto.getCreatedBy() : "Admin");
            userRole.setCreatedDate(new Date());
            userRoleMasterRepository.save(userRole);
        }

        // Sync user_master.role_name with all assigned roles
        List<String> currentRoles = userMasterRepository.findRoleNamesByUserId(userMaster.getUserId());
        if (currentRoles != null && !currentRoles.isEmpty()) {
            userMaster.setRoleName(String.join(", ", currentRoles));
            userMasterRepository.save(userMaster);
        }

        // 3. Save or Update VENDOR_MASTER
        VendorMaster vendorMaster = vendorMasterRepository.findByVendorCode(vendorCodeFormatted)
                .orElseGet(() -> vendorMasterRepository.findByVendorCode(rawVendorCode)
                        .orElse(new VendorMaster()));
        vendorMaster.setVendorCode(vendorCodeFormatted);
        vendorMaster.setVendorName(cleanCompanyName);
        if (vendorMaster.getId() == null) {
            vendorMaster.setCreatedDate(LocalDateTime.now());
        }
        vendorMasterRepository.save(vendorMaster);

        // 4. Save Single Unit into RAILPAD_PINCODE_POI_MAPPING
        com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping rpm = null;
        if (dto.getUnitId() != null) {
            rpm = railPadPincodePoIMappingRepository.findById(dto.getUnitId()).orElse(null);
        }
        if (rpm == null && vendorCodeFormatted != null) {
            rpm = railPadPincodePoIMappingRepository.findByVendorCode(vendorCodeFormatted).orElse(null);
            if (rpm == null) {
                rpm = railPadPincodePoIMappingRepository.findByVendorCode(cleanVendorCode).orElse(null);
            }
        }
        if (rpm == null && userMaster.getUserId() != null) {
            rpm = railPadPincodePoIMappingRepository.findByVendorCode(userMaster.getUserId().toString()).orElse(null);
        }
        if (rpm == null) {
            com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping foundRpm =
                    railPadPincodePoIMappingRepository.findByCompanyNameAndUnitName(cleanCompanyName, dto.getUnitName() != null ? dto.getUnitName().trim() : cleanCompanyName)
                            .orElse(null);
            // Only reuse if it belongs to the same vendor — prevents overwriting another vendor's unit
            rpm = (foundRpm != null && (vendorCodeFormatted.equals(foundRpm.getVendorCode()) || cleanVendorCode.equals(foundRpm.getVendorCode())))
                    ? foundRpm
                    : new com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping();
        }

        String unitName = (dto.getUnitName() != null && !dto.getUnitName().trim().isEmpty())
                ? dto.getUnitName().trim()
                : (cleanCompanyName + " - Head Office / Unit");
        String unitPin = dto.getUnitPinCode() != null ? dto.getUnitPinCode().trim() : "";
        String poiCode = (dto.getPoiCode() != null && !dto.getPoiCode().trim().isEmpty())
                ? dto.getPoiCode().trim()
                : (rpm.getPoiCode() != null ? rpm.getPoiCode() : generateNextRailpadPoiCode());

        rpm.setCompanyName(cleanCompanyName);
        rpm.setUnitName(unitName);
        rpm.setPinCode(unitPin);
        rpm.setCin(dto.getCin() != null ? dto.getCin().trim() : "");
        rpm.setAddress(dto.getUnitAddress() != null ? dto.getUnitAddress().trim() : "");
        rpm.setDistrict(dto.getUnitDistrict() != null ? dto.getUnitDistrict().trim() : "");
        rpm.setState(dto.getUnitState() != null ? dto.getUnitState().trim() : "");
        rpm.setPoiCode(poiCode);
        rpm.setVendorCode(vendorCodeFormatted);
        rpm.setStatus(dto.getStatus() != null ? dto.getStatus() : "ACTIVE");
        if (rpm.getId() == null) {
            rpm.setCreatedDate(LocalDateTime.now());
        }
        rpm.setUpdatedDate(LocalDateTime.now());
        railPadPincodePoIMappingRepository.save(rpm);

        // 5. Save Multiple Plants into RAIL_VENDOR_PLANT
        Set<Long> savedPlantIds = new HashSet<>();
        if (dto.getPlants() != null && !dto.getPlants().isEmpty()) {
            Set<String> seenPlantIds = new HashSet<>();
            Set<String> seenPlantNames = new HashSet<>();

            for (com.sarthi.dto.RailVendorPlantDto plantDto : dto.getPlants()) {
                if (plantDto.getPlantName() == null || plantDto.getPlantName().trim().isEmpty()) {
                    continue;
                }

                String plantName = plantDto.getPlantName().trim();
                String plantNameLower = plantName.toLowerCase();
                if (seenPlantNames.contains(plantNameLower)) {
                    throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Duplicate Plant Name '" + plantName + "' found. Each plant must have a unique name."));
                }
                seenPlantNames.add(plantNameLower);

                String plantPincode = plantDto.getPinCode() != null ? plantDto.getPinCode().trim() : "";

                if (plantDto.getPlantId() != null && !plantDto.getPlantId().trim().isEmpty()) {
                    String pid = plantDto.getPlantId().trim().toLowerCase();
                    if (seenPlantIds.contains(pid)) {
                        throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Duplicate Plant ID '" + plantDto.getPlantId() + "' found in plant '" + plantName + "'. Each plant must have a unique Plant ID."));
                    }
                    seenPlantIds.add(pid);
                }

                String plantId = (plantDto.getPlantId() != null && !plantDto.getPlantId().trim().isEmpty())
                        ? plantDto.getPlantId().trim()
                        : plantName;

                String cleanPhone = plantDto.getContactPersonNumber() != null 
                        ? plantDto.getContactPersonNumber().replaceAll("\\D", "") 
                        : null;
                if (cleanPhone != null && !cleanPhone.isEmpty() && cleanPhone.length() != 10) {
                    throw new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "Contact Person Number for plant " + plantName + " must be exactly 10 digits"));
                }

                String derivedRio = plantDto.getRio() != null && !plantDto.getRio().trim().isEmpty()
                        ? plantDto.getRio().trim()
                        : deriveRioFromState(dto.getUnitState());

                // Save/Update RAIL_VENDOR_PLANT
                com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants vp = null;
                if (plantDto.getId() != null) {
                    vp = railVendorPlantsRepository.findById(plantDto.getId()).orElse(null);
                }
                if (vp == null && plantDto.getPlantId() != null && !plantDto.getPlantId().trim().isEmpty()) {
                    vp = railVendorPlantsRepository.findByPlantId(plantDto.getPlantId().trim()).orElse(null);
                }
                // Never take over a plant that belongs to another vendor
                if (vp != null && !isOwnPlant(vp.getVendorId(), vp.getVendorCode(), userMaster, vendorCodeFormatted)) {
                    throw plantOwnedByOtherVendor(vp.getPlantId(), vp.getVendorCode());
                }
                if (vp == null) {
                    com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants foundRvp =
                            railVendorPlantsRepository.findByCompanyNameAndPlantName(cleanCompanyName, plantName).orElse(null);
                    // Only reuse if it belongs to the same vendor — prevents overwriting another vendor's plant
                    vp = (foundRvp != null && (vendorCodeFormatted.equals(foundRvp.getVendorCode()) || cleanVendorCode.equals(foundRvp.getVendorCode())))
                            ? foundRvp
                            : new com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants();
                }

                vp.setVendorCode(vendorCodeFormatted);
                vp.setCompanyName(cleanCompanyName);
                vp.setPlantName(plantName);
                vp.setPlantId(plantId);
                vp.setPlantPincode(plantPincode);
                vp.setRio(derivedRio);
                vp.setZonalRailway(plantDto.getZonalRailway());
                vp.setContactPerson(plantDto.getContactPerson() != null ? plantDto.getContactPerson().trim() : null);
                vp.setContactPersonNumber(cleanPhone != null && !cleanPhone.isEmpty() ? cleanPhone : null);
                vp.setPlantAddress(plantDto.getPlantAddress() != null ? plantDto.getPlantAddress().trim() : null);
                vp.setLatitude(plantDto.getLatitude());
                vp.setLongitude(plantDto.getLongitude());
                vp.setStatus(plantDto.getStatus() != null && !plantDto.getStatus().trim().isEmpty() ? plantDto.getStatus().trim() : "Active");
                if (userMaster.getUserId() != null) {
                    vp.setVendorId(userMaster.getUserId().longValue());
                }
                if (vp.getId() == null) {
                    vp.setCreatedDate(LocalDateTime.now());
                }
                vp.setUpdatedDate(LocalDateTime.now());
                vp = railVendorPlantsRepository.save(vp);
                savedPlantIds.add(vp.getId());

                // Sync IBS Vendor Code in sarthi_ibs_poi_mapping, keyed by the Rail Pad POI code (e.g. POI02) because
                // call raising and the IBS API look it up by POI code; the plant ID is only a fallback.
                String ibsKey = (poiCode != null && !poiCode.trim().isEmpty()) ? poiCode.trim() : plantId;
                if (ibsKey != null && !ibsKey.trim().isEmpty()
                        && plantDto.getIbsVendorCode() != null && !plantDto.getIbsVendorCode().trim().isEmpty()) {
                    SarthiIbsPoiMapping mapEntity = sarthiIbsPoiMappingRepository.findBestMatch(ibsKey, "railpad")
                            .or(() -> sarthiIbsPoiMappingRepository.findBestMatch(ibsKey, null))
                            .orElse(new SarthiIbsPoiMapping());
                    if (mapEntity.getPoiCode() == null || mapEntity.getPoiCode().trim().isEmpty()) {
                        mapEntity.setPoiCode(ibsKey);
                    }
                    mapEntity.setIbsVendorCode(plantDto.getIbsVendorCode().trim());
                    if (mapEntity.getProductType() == null || mapEntity.getProductType().trim().isEmpty()) {
                        mapEntity.setProductType("railpad");
                    }
                    sarthiIbsPoiMappingRepository.save(mapEntity);
                }

                // Ensure & sync entry in IE_FIELDS_MAPPING for product Rail Pad
                syncIeFieldsMapping(plantPincode, "Rail Pad", "Rail Pad", derivedRio, dto.getUnitState());
            }
        }

        // 6. Remove plants that belong to this vendor but were dropped from the submitted list.
        // Skipped when no plants were saved, so an empty/missing list never wipes everything.
        if (!savedPlantIds.isEmpty()) {
            Map<Long, com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> existingPlants = new HashMap<>();
            if (userMaster.getUserId() != null) {
                railVendorPlantsRepository.findByVendorId(userMaster.getUserId().longValue())
                        .forEach(p -> existingPlants.put(p.getId(), p));
            }
            railVendorPlantsRepository.findByVendorCode(vendorCodeFormatted)
                    .forEach(p -> existingPlants.put(p.getId(), p));
            railVendorPlantsRepository.findByVendorCode(rawVendorCode)
                    .forEach(p -> existingPlants.put(p.getId(), p));

            List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> removed = existingPlants.values().stream()
                    .filter(p -> !savedPlantIds.contains(p.getId()))
                    .toList();
            if (!removed.isEmpty()) {
                railVendorPlantsRepository.deleteAll(removed);
            }
        }

        syncVendorCompanyNameAcrossTables(userMaster.getUserId(), vendorCodeFormatted, rawVendorCode, cleanCompanyName);

        Map<String, Object> result = new HashMap<>();
        result.put("userId", userMaster.getUserId());
        result.put("userName", userMaster.getUsername());
        result.put("employeeCode", userMaster.getEmployeeCode());
        result.put("message", "Railpad Vendor registered successfully!");
        return result;
    }

    /** True when an existing plant row belongs to the vendor being saved (by user id, or by vendor code for older rows). */
    private boolean isOwnPlant(Long plantVendorId, String plantVendorCode, UserMaster userMaster, String vendorCodeFormatted) {
        if (plantVendorId != null && userMaster.getUserId() != null) {
            return plantVendorId == userMaster.getUserId().longValue();
        }
        if (plantVendorCode == null || plantVendorCode.isBlank()) {
            return true; // orphan row with no owner, safe to claim
        }
        String code = plantVendorCode.trim().replaceAll("^:", "");
        return code.equals(vendorCodeFormatted.replaceAll("^:", ""));
    }

    private BusinessException plantOwnedByOtherVendor(String plantId, String ownerVendorCode) {
        return new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION,
                "Plant ID '" + plantId + "' is already registered to vendor " + ownerVendorCode + ". Please use a different Plant ID."));
    }

    private synchronized String generateNextRailpadPoiCode() {
        try {
            String maxPoi = railPadPincodePoIMappingRepository.findMaxNumericPoiCode();
            if (maxPoi != null && maxPoi.toUpperCase().startsWith("POI")) {
                int num = Integer.parseInt(maxPoi.substring(3).trim());
                return String.format("POI%02d", num + 1);
            }
        } catch (Exception ignored) {
        }
        return String.format("POI%02d", railPadPincodePoIMappingRepository.count() + 1);
    }

    @Override
    public Object getRailpadVendorDetails(Integer userId) {
        UserMaster user = userMasterRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_RESOURCE, AppConstant.ERROR_TYPE_CODE_RESOURCE, AppConstant.ERROR_TYPE_VALIDATION, "User not found")));

        com.sarthi.dto.RailpadVendorCreationDto dto = new com.sarthi.dto.RailpadVendorCreationDto();
        dto.setUserId(user.getUserId());

        // 1. Resolve Vendor Code
        String empCode = user.getEmployeeCode();
        if (empCode == null || empCode.trim().isEmpty()) {
            if (user.getUsername() != null && !user.getUsername().trim().isEmpty()) {
                empCode = user.getUsername().trim();
            } else if (user.getEmail() != null && user.getEmail().contains("@")) {
                empCode = user.getEmail().substring(0, user.getEmail().indexOf("@")).trim();
            }
        }
        if (empCode != null && !empCode.startsWith(":")) {
            empCode = ":" + empCode;
        }
        dto.setVendorCode(empCode);

        // 2. Resolve Company Name
        String compName = resolveVendorCompanyName(user, empCode);
        if (compName == null || compName.trim().isEmpty() || compName.startsWith(":")) {
            Optional<com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping> rpmLookup = railPadPincodePoIMappingRepository.findByVendorCode(userId != null ? userId.toString() : "");
            if (rpmLookup.isEmpty() && empCode != null) {
                rpmLookup = railPadPincodePoIMappingRepository.findByVendorCode(empCode);
            }
            if (rpmLookup.isPresent() && rpmLookup.get().getCompanyName() != null && !rpmLookup.get().getCompanyName().trim().isEmpty() && !rpmLookup.get().getCompanyName().startsWith(":")) {
                compName = rpmLookup.get().getCompanyName().trim();
            }
        }
        if (compName == null || compName.trim().isEmpty()) {
            compName = user.getUsername() != null ? user.getUsername().replaceAll("^:", "") : empCode;
        }
        dto.setCompanyName(compName);
        dto.setEmail(user.getEmail());
        dto.setPassword(com.sarthi.util.PasswordEncryptionUtil.decrypt(user.getPassword()));
        dto.setStatus(user.getStatus());

        // 3. Fetch Single Unit info from RAILPAD_PINCODE_POI_MAPPING
        com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping rpm = null;
        if (empCode != null && !empCode.trim().isEmpty()) {
            String rawCode = empCode.replaceAll("^:", "");
            rpm = railPadPincodePoIMappingRepository.findByVendorCode(empCode).orElse(null);
            if (rpm == null) {
                rpm = railPadPincodePoIMappingRepository.findByVendorCode(rawCode).orElse(null);
            }
        }
        if (rpm == null && userId != null) {
            rpm = railPadPincodePoIMappingRepository.findByVendorCode(userId.toString()).orElse(null);
        }
        if (rpm == null && compName != null && !compName.trim().isEmpty()) {
            List<com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping> byComp = railPadPincodePoIMappingRepository.findByCompanyName(compName.trim());
            if (byComp != null && !byComp.isEmpty()) {
                // Only reuse a record that belongs to THIS vendor — prevents loading another vendor's unit with the same company name
                final String finalEmpCode = empCode;
                final Integer finalUserId = userId;
                rpm = byComp.stream()
                        .filter(r -> {
                            String vc = r.getVendorCode();
                            if (vc == null) return false;
                            if (finalEmpCode != null && (finalEmpCode.equals(vc) || finalEmpCode.replaceAll("^:", "").equals(vc))) return true;
                            return finalUserId != null && finalUserId.toString().equals(vc);
                        })
                        .findFirst()
                        .orElse(null);
            }
        }
        if (rpm != null) {
            dto.setUnitId(rpm.getId());
            dto.setUnitName(rpm.getUnitName());
            dto.setUnitPinCode(rpm.getPinCode());
            dto.setCin(rpm.getCin());
            dto.setUnitAddress(rpm.getAddress());
            dto.setUnitDistrict(rpm.getDistrict());
            dto.setUnitState(rpm.getState());
            dto.setPoiCode(rpm.getPoiCode());
        }

        // 4. Fetch Multiple Plants from RAIL_VENDOR_PLANT
        List<com.sarthi.dto.RailVendorPlantDto> plantList = new ArrayList<>();
        List<com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants> vpList = new ArrayList<>();
        if (userId != null) {
            vpList = railVendorPlantsRepository.findByVendorId(userId.longValue());
        }
        if ((vpList == null || vpList.isEmpty()) && empCode != null) {
            String rawCode = empCode.replaceAll("^:", "");
            vpList = railVendorPlantsRepository.findByVendorCode(empCode);
            if (vpList == null || vpList.isEmpty()) {
                vpList = railVendorPlantsRepository.findByVendorCode(rawCode);
            }
            if (vpList == null || vpList.isEmpty()) {
                vpList = railVendorPlantsRepository.findByVendorCode(":" + rawCode);
            }
        }

        if (vpList != null && !vpList.isEmpty()) {
            for (com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants vp : vpList) {
                com.sarthi.dto.RailVendorPlantDto pDto = new com.sarthi.dto.RailVendorPlantDto();
                pDto.setId(vp.getId());
                pDto.setPlantName(vp.getPlantName());
                pDto.setPlantId(vp.getPlantId());
                pDto.setPinCode(vp.getPlantPincode());
                pDto.setRio(vp.getRio());
                pDto.setZonalRailway(vp.getZonalRailway());
                pDto.setContactPerson(vp.getContactPerson());
                pDto.setContactPersonNumber(vp.getContactPersonNumber());
                pDto.setPlantAddress(vp.getPlantAddress());
                pDto.setLatitude(vp.getLatitude());
                pDto.setLongitude(vp.getLongitude());

                // Rail Pad IBS code is keyed by POI code; older rows saved under the plant ID are the fallback
                String ibsCode = null;
                if (rpm != null && rpm.getPoiCode() != null && !rpm.getPoiCode().trim().isEmpty()) {
                    final String rpmPoiCode = rpm.getPoiCode().trim();
                    var ibsOpt = sarthiIbsPoiMappingRepository.findBestMatch(rpmPoiCode, "railpad")
                            .or(() -> sarthiIbsPoiMappingRepository.findBestMatch(rpmPoiCode, null));
                    if (ibsOpt.isPresent()) {
                        ibsCode = ibsOpt.get().getIbsVendorCode();
                    }
                }
                if ((ibsCode == null || ibsCode.trim().isEmpty()) && vp.getPlantId() != null && !vp.getPlantId().trim().isEmpty()) {
                    final String fallbackPlantId = vp.getPlantId().trim();
                    var ibsOpt = sarthiIbsPoiMappingRepository.findBestMatch(fallbackPlantId, "railpad")
                            .or(() -> sarthiIbsPoiMappingRepository.findBestMatch(fallbackPlantId, null));
                    if (ibsOpt.isPresent()) {
                        ibsCode = ibsOpt.get().getIbsVendorCode();
                    }
                }
                pDto.setIbsVendorCode(ibsCode);
                pDto.setStatus(vp.getStatus() != null && !vp.getStatus().trim().isEmpty() ? vp.getStatus().trim() : "Active");
                plantList.add(pDto);
            }
        }

        dto.setPlants(plantList);
        String mobile = user.getMobileNumber();
        if (mobile == null || mobile.trim().isEmpty()) {
            mobile = plantList.stream()
                    .map(com.sarthi.dto.RailVendorPlantDto::getContactPersonNumber)
                    .filter(p -> p != null && !p.trim().isEmpty())
                    .findFirst()
                    .orElse(null);
        }
        dto.setMobileNumber(mobile);
        return dto;
    }

    @Transactional
    @Override
    public Map<String, Object> migrateAllPlainTextPasswords() {
        List<UserMaster> allUsers = userMasterRepository.findAll();
        int totalUsers = allUsers.size();
        int migratedCount = 0;
        int alreadyEncryptedCount = 0;

        for (UserMaster u : allUsers) {
            String pwd = u.getPassword();
            if (pwd != null && !pwd.trim().isEmpty()) {
                if (!com.sarthi.util.PasswordEncryptionUtil.isEncrypted(pwd)) {
                    u.setPassword(com.sarthi.util.PasswordEncryptionUtil.encrypt(pwd));
                    userMasterRepository.save(u);
                    migratedCount++;
                } else {
                    alreadyEncryptedCount++;
                }
            }
        }

        Map<String, Object> res = new HashMap<>();
        res.put("totalUsers", totalUsers);
        res.put("migratedCount", migratedCount);
        res.put("alreadyEncryptedCount", alreadyEncryptedCount);
        res.put("message", "Password migration completed successfully.");
        return res;
    }

    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void autoMigratePasswordsOnStartup() {
        try {
            migrateAllPlainTextPasswords();
        } catch (Exception e) {
            System.err.println("Notice: Password auto-migration on startup encountered an issue: " + e.getMessage());
        }
    }

    @Override
    public List<Map<String, Object>> getControllingManagers() {
        return userMasterRepository.findByRoleNameContaining("Control Manager").stream()
                .map(u -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("userId", u.getUserId());
                    m.put("fullName", u.getFullName() != null ? u.getFullName() : u.getUsername());
                    m.put("employeeCode", u.getEmployeeCode());
                    m.put("rio", u.getRio());
                    return m;
                }).collect(java.util.stream.Collectors.toList());
    }

    @Override
    public List<Map<String, Object>> getIesByCm(Integer cmUserId) {
        return userMasterRepository.findByControllingManagerId(cmUserId).stream()
                .map(u -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("userId", u.getUserId());
                    m.put("fullName", u.getFullName() != null ? u.getFullName() : u.getUsername());
                    m.put("employeeCode", u.getEmployeeCode());
                    m.put("rio", u.getRio());
                    m.put("roleName", u.getRoleName());
                    return m;
                }).collect(java.util.stream.Collectors.toList());
    }

    @Override
    public List<Map<String, Object>> getIesByRio(String rio) {
        // role_name may hold several roles ("Sleeper Process IE, Sleeper Main IE"), so match each role, not the whole string
        java.util.Set<String> ieRoles = java.util.Set.of("ie", "process ie", "main ie", "sleeper ie", "sleeper process ie",
                "sleeper main ie", "rail main ie", "rail process ie");
        return userMasterRepository.findByRio(rio).stream()
                .filter(u -> u.getRoleName() != null && java.util.Arrays.stream(u.getRoleName().split(","))
                        .map(r -> r.trim().toLowerCase())
                        .anyMatch(ieRoles::contains))
                .map(u -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("userId", u.getUserId());
                    m.put("fullName", u.getFullName() != null ? u.getFullName() : u.getUsername());
                    m.put("employeeCode", u.getEmployeeCode());
                    m.put("rio", u.getRio());
                    m.put("roleName", u.getRoleName());
                    m.put("controllingManagerId", u.getControllingManagerId());
                    return m;
                }).collect(java.util.stream.Collectors.toList());
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public String saveCmIeMapping(Integer cmUserId, List<Integer> ieUserIds) {
        List<com.sarthi.entity.UserMaster> ies = userMasterRepository.findByUserIdIn(ieUserIds);
        cmHistoryRecorder.recordAll(ies, cmUserId, com.sarthi.mapping.service.CmHistoryRecorder.SOURCE_ADMIN_MAPPING);
        for (com.sarthi.entity.UserMaster ie : ies) {
            ie.setControllingManagerId(cmUserId);
        }
        userMasterRepository.saveAll(ies);
        return "Mapped " + ies.size() + " IE(s) to CM successfully.";
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public String removeCmIeMapping(Integer ieUserId) {
        com.sarthi.entity.UserMaster ie = userMasterRepository.findByUserId(ieUserId)
                .orElseThrow(() -> new RuntimeException("IE user not found: " + ieUserId));
        cmHistoryRecorder.record(ie.getUserId(), ie.getControllingManagerId(), null, com.sarthi.mapping.service.CmHistoryRecorder.SOURCE_ADMIN_MAPPING, null);
        ie.setControllingManagerId(null);
        userMasterRepository.save(ie);
        return "IE removed from CM mapping successfully.";
    }
}

