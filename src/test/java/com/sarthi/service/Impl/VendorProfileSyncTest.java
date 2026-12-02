package com.sarthi.service.Impl;

import com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping;
import com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants;
import com.sarthi.SRailPad.repository.RailPadPincodePoIMappingRepository;
import com.sarthi.SRailPad.repository.RailVendorPlantsRepository;
import com.sarthi.Sleeper.entity.SleeperPincodePoIMapping;
import com.sarthi.Sleeper.entity.VendorPlant;
import com.sarthi.Sleeper.repository.SleeperPincodePoIMappingRepository;
import com.sarthi.Sleeper.repository.VendorPlantRepository;
import com.sarthi.dto.ErcVendorCreationDto;
import com.sarthi.dto.ErcVendorUnitDto;
import com.sarthi.dto.RailpadVendorCreationDto;
import com.sarthi.dto.SleeperVendorCreationDto;
import com.sarthi.dto.UserProfileResponse;
import com.sarthi.entity.IBS.SarthiIbsPoiMapping;
import com.sarthi.entity.IEFieldsMapping;
import com.sarthi.entity.PincodePoIMapping;
import com.sarthi.entity.RoleMaster;
import com.sarthi.entity.UserMaster;
import com.sarthi.entity.VendorMaster;
import com.sarthi.repository.IeFieldsMappingRepository;
import com.sarthi.repository.PincodePoIMappingRepository;
import com.sarthi.repository.RoleMasterRepository;
import com.sarthi.repository.SarthiIbsPoiMappingRepository;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.repository.UserProfileAuditRepository;
import com.sarthi.repository.UserRoleMasterRepository;
import com.sarthi.repository.VendorMasterRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@Timeout(value = 15, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class VendorProfileSyncTest {

    private final UserMasterRepository userMasterRepository = mock(UserMasterRepository.class);
    private final UserRoleMasterRepository userRoleMasterRepository = mock(UserRoleMasterRepository.class);
    private final RoleMasterRepository roleMasterRepository = mock(RoleMasterRepository.class);
    private final PincodePoIMappingRepository pincodePoIMappingRepository = mock(PincodePoIMappingRepository.class);
    private final VendorMasterRepository vendorMasterRepository = mock(VendorMasterRepository.class);
    private final IeFieldsMappingRepository ieFieldsMappingRepository = mock(IeFieldsMappingRepository.class);
    private final SleeperPincodePoIMappingRepository sleeperPincodePoIMappingRepository = mock(SleeperPincodePoIMappingRepository.class);
    private final VendorPlantRepository vendorPlantRepository = mock(VendorPlantRepository.class);
    private final RailPadPincodePoIMappingRepository railPadPincodePoIMappingRepository = mock(RailPadPincodePoIMappingRepository.class);
    private final RailVendorPlantsRepository railVendorPlantsRepository = mock(RailVendorPlantsRepository.class);
    private final SarthiIbsPoiMappingRepository sarthiIbsPoiMappingRepository = mock(SarthiIbsPoiMappingRepository.class);
    private final UserProfileAuditRepository userProfileAuditRepository = mock(UserProfileAuditRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

    private UserServiceImpl userService;
    private UserProfileServiceImpl userProfileService;

    @BeforeEach
    void setup() {
        userService = new UserServiceImpl();
        ReflectionTestUtils.setField(userService, "userMasterRepository", userMasterRepository);
        ReflectionTestUtils.setField(userService, "userRoleMasterRepository", userRoleMasterRepository);
        ReflectionTestUtils.setField(userService, "roleMasterRepository", roleMasterRepository);
        ReflectionTestUtils.setField(userService, "pincodePoIMappingRepository", pincodePoIMappingRepository);
        ReflectionTestUtils.setField(userService, "vendorMasterRepository", vendorMasterRepository);
        ReflectionTestUtils.setField(userService, "ieFieldsMappingRepository", ieFieldsMappingRepository);
        ReflectionTestUtils.setField(userService, "sleeperPincodePoIMappingRepository", sleeperPincodePoIMappingRepository);
        ReflectionTestUtils.setField(userService, "vendorPlantRepository", vendorPlantRepository);
        ReflectionTestUtils.setField(userService, "railPadPincodePoIMappingRepository", railPadPincodePoIMappingRepository);
        ReflectionTestUtils.setField(userService, "railVendorPlantsRepository", railVendorPlantsRepository);
        ReflectionTestUtils.setField(userService, "sarthiIbsPoiMappingRepository", sarthiIbsPoiMappingRepository);

        userProfileService = new UserProfileServiceImpl(
                userMasterRepository,
                userProfileAuditRepository,
                passwordEncoder,
                userRoleMasterRepository,
                roleMasterRepository
        );
        ReflectionTestUtils.setField(userProfileService, "vendorMasterRepository", vendorMasterRepository);
        ReflectionTestUtils.setField(userProfileService, "pincodePoIMappingRepository", pincodePoIMappingRepository);
        ReflectionTestUtils.setField(userProfileService, "vendorPlantRepository", vendorPlantRepository);
        ReflectionTestUtils.setField(userProfileService, "railVendorPlantsRepository", railVendorPlantsRepository);
        ReflectionTestUtils.setField(userProfileService, "ieFieldsMappingRepository", ieFieldsMappingRepository);
    }

    @Test
    void adminUpdateErcVendorSyncsMobileRioRemovedUnitsAndOtherVendorTables() {
        UserMaster existingUser = new UserMaster();
        existingUser.setUserId(101);
        existingUser.setUserName(":V001");
        existingUser.setEmployeeCode(":V001");

        RoleMaster roleMaster = new RoleMaster();
        roleMaster.setRoleId(1);
        roleMaster.setRoleName("Vendor");

        VendorMaster existingVm = new VendorMaster();
        existingVm.setId(5L);
        existingVm.setVendorCode(":V001");
        existingVm.setVendorName("Old Name");

        PincodePoIMapping keptUnit = new PincodePoIMapping();
        keptUnit.setId(11L);
        keptUnit.setVendorCode(":V001");
        keptUnit.setPoiCode("POI11");
        keptUnit.setUnitName("Unit 1");

        PincodePoIMapping droppedUnit = new PincodePoIMapping();
        droppedUnit.setId(12L);
        droppedUnit.setVendorCode(":V001");
        droppedUnit.setPoiCode("POI12");
        droppedUnit.setUnitName("Old Unit 2");

        IEFieldsMapping existingIeMap = new IEFieldsMapping();
        existingIeMap.setId(21L);
        existingIeMap.setPinCode("110001");
        existingIeMap.setProduct("ERC");
        existingIeMap.setRio("WRIO");

        SarthiIbsPoiMapping existingIbs = new SarthiIbsPoiMapping();
        existingIbs.setId(31L);
        existingIbs.setPoiCode("POI11");
        existingIbs.setProductType(null);

        VendorPlant crossSleeperPlant = new VendorPlant();
        crossSleeperPlant.setId(41L);
        crossSleeperPlant.setVendorCode(":V001");
        crossSleeperPlant.setCompanyName("Old Name");

        when(userMasterRepository.findById(101)).thenReturn(Optional.of(existingUser));
        when(userMasterRepository.save(any(UserMaster.class))).thenAnswer(inv -> inv.getArgument(0));
        when(roleMasterRepository.findByRoleName("Vendor")).thenReturn(Optional.of(roleMaster));
        when(userRoleMasterRepository.existsByUserIdAndRoleId(101, 1)).thenReturn(true);
        when(userMasterRepository.findRoleNamesByUserId(101)).thenReturn(List.of("Vendor"));
        when(vendorMasterRepository.findByVendorCode(":V001")).thenReturn(Optional.of(existingVm));
        when(pincodePoIMappingRepository.findById(11L)).thenReturn(Optional.of(keptUnit));
        when(pincodePoIMappingRepository.save(any(PincodePoIMapping.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pincodePoIMappingRepository.findByVendorCodeWithColonHandling(":V001")).thenReturn(List.of(keptUnit, droppedUnit));
        when(sarthiIbsPoiMappingRepository.findBestMatch(any(), any())).thenCallRealMethod();
        when(sarthiIbsPoiMappingRepository.findFlexibleMatch("POI11", "erc")).thenReturn(List.of());
        when(sarthiIbsPoiMappingRepository.findFlexibleMatch("POI11", null)).thenReturn(List.of(existingIbs));
        when(ieFieldsMappingRepository.findFirstByPinCodeAndProduct("110001", "ERC")).thenReturn(Optional.of(existingIeMap));
        when(vendorPlantRepository.findByVendorId(101L)).thenReturn(List.of(crossSleeperPlant));

        ErcVendorUnitDto unitDto = new ErcVendorUnitDto();
        unitDto.setId(11L);
        unitDto.setUnitName("Unit 1 Updated");
        unitDto.setPinCode("110001");
        unitDto.setContactPerson("Rajesh");
        unitDto.setContactPersonNumber("9876543210");
        unitDto.setIbsVendorCode("IBS-99");
        unitDto.setRio("NRIO");
        unitDto.setStatus("");

        ErcVendorCreationDto request = new ErcVendorCreationDto();
        request.setUserId(101);
        request.setVendorCode(":V001");
        request.setCompanyName("New Company Pvt Ltd");
        request.setEmail("updated@vendor.com");
        request.setVendorAddress("New HQ Address");
        request.setCreatedBy("superadmin");
        request.setUnits(List.of(unitDto));

        userService.createOrUpdateErcVendor(request);

        assertEquals("9876543210", existingUser.getMobileNumber());
        assertEquals("superadmin", existingUser.getUpdatedBy());
        assertNotNull(existingUser.getUpdatedDate());
        assertEquals("New Company Pvt Ltd", existingVm.getVendorName());
        assertEquals("New HQ Address", existingVm.getVendorDetails());
        assertEquals("Active", keptUnit.getStatus());
        assertEquals("NRIO", existingIeMap.getRio());
        verify(ieFieldsMappingRepository).save(existingIeMap);
        verify(pincodePoIMappingRepository).deleteAll(argThat(iterable -> {
            List<PincodePoIMapping> list = (List<PincodePoIMapping>) iterable;
            return list.size() == 1 && list.get(0).getId().equals(12L);
        }));
        assertEquals("IBS-99", existingIbs.getIbsVendorCode());
        assertEquals("New Company Pvt Ltd", crossSleeperPlant.getCompanyName());
        verify(vendorPlantRepository).save(crossSleeperPlant);
    }

    @Test
    void getSleeperAndRailpadDetailsIncludeMobileAndFallbackProfileEnrichesPhoneAndRegion() {
        UserMaster sleeperUser = new UserMaster();
        sleeperUser.setUserId(202);
        sleeperUser.setUserName(":S202");
        sleeperUser.setEmployeeCode(":S202");
        sleeperUser.setFullName("Sleeper Co");
        sleeperUser.setRoleName("Sleeper Vendor");

        VendorPlant plant = new VendorPlant();
        plant.setId(71L);
        plant.setPlantName("Sleeper Plant A");
        plant.setPlantId("SPL-1");
        plant.setRio("CRIO");
        plant.setContactPersonNumber("9123456789");

        when(userMasterRepository.findById(202)).thenReturn(Optional.of(sleeperUser));
        when(vendorMasterRepository.findByVendorCode(":S202")).thenReturn(Optional.empty());
        when(vendorMasterRepository.findByVendorCode("S202")).thenReturn(Optional.empty());
        when(sleeperPincodePoIMappingRepository.findByVendorCode("202")).thenReturn(new SleeperPincodePoIMapping());
        when(vendorPlantRepository.findByVendorId(202L)).thenReturn(List.of(plant));
        when(sarthiIbsPoiMappingRepository.findBestMatch("SPL-1", "sleeper")).thenReturn(Optional.empty());
        when(sarthiIbsPoiMappingRepository.findBestMatch("SPL-1", null)).thenReturn(Optional.empty());

        SleeperVendorCreationDto sleeperDetails = (SleeperVendorCreationDto) userService.getSleeperVendorDetails(202);
        assertEquals("9123456789", sleeperDetails.getMobileNumber());

        when(userMasterRepository.findFirstByUserName(":S202")).thenReturn(Optional.of(sleeperUser));
        when(userRoleMasterRepository.findByUserId(202)).thenReturn(List.of());
        UserProfileResponse profile = userProfileService.getUserProfile(":S202");
        assertEquals("9123456789", profile.getRegisteredMobileNumber());
        assertEquals("CRIO", profile.getRegion());

        UserMaster railUser = new UserMaster();
        railUser.setUserId(303);
        railUser.setUserName(":R303");
        railUser.setEmployeeCode(":R303");
        railUser.setFullName("Rail Co");

        RailVendorPlants railPlant = new RailVendorPlants();
        railPlant.setId(81L);
        railPlant.setPlantName("Rail Plant 1");
        railPlant.setPlantId("RPL-1");
        railPlant.setContactPersonNumber("9988776655");

        when(userMasterRepository.findById(303)).thenReturn(Optional.of(railUser));
        when(vendorMasterRepository.findByVendorCode(":R303")).thenReturn(Optional.empty());
        when(vendorMasterRepository.findByVendorCode("R303")).thenReturn(Optional.empty());
        when(railPadPincodePoIMappingRepository.findByVendorCode(":R303")).thenReturn(Optional.of(new RailPadPincodePoIMapping()));
        when(railVendorPlantsRepository.findByVendorId(303L)).thenReturn(List.of(railPlant));
        when(sarthiIbsPoiMappingRepository.findBestMatch("RPL-1", "railpad")).thenReturn(Optional.empty());
        when(sarthiIbsPoiMappingRepository.findBestMatch("RPL-1", null)).thenReturn(Optional.empty());

        RailpadVendorCreationDto railDetails = (RailpadVendorCreationDto) userService.getRailpadVendorDetails(303);
        assertEquals("9988776655", railDetails.getMobileNumber());
    }
}
