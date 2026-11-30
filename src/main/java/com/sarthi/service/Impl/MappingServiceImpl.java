package com.sarthi.service.Impl;

import com.sarthi.dto.IePoiMappingDto;
import com.sarthi.dto.ProcessIeMappingRequestDto;
import com.sarthi.dto.IeMappingResponseDto;
import com.sarthi.entity.PoiProcessIeMapping;
import com.sarthi.entity.UserMaster;
import com.sarthi.entity.IeControllingManager;
import com.sarthi.entity.PincodePoIMapping;
import com.sarthi.repository.PoiProcessIeMappingRepository;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.repository.UserProductCmMappingRepository;
import com.sarthi.repository.IePincodePoiMappingRepository;
import com.sarthi.repository.IePoiMappingRepository;
import com.sarthi.repository.ieControllingManagerRepository;
import com.sarthi.repository.PincodePoIMappingRepository;
import com.sarthi.service.MappingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.sarthi.SRailPad.entity.raipadMapping.RailPoiIeMapping;
import com.sarthi.SRailPad.repository.RailPoiIeMappingRepository;
import com.sarthi.Sleeper.entity.SleeperPoiIeMapping;
import com.sarthi.Sleeper.repository.SleeperPoiIeMappingRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

import java.util.Date;


@Service
public class MappingServiceImpl implements MappingService {

    @Autowired
    private UserMasterRepository userMasterRepository;

    @Autowired
    private PoiProcessIeMappingRepository poiProcessIeMappingRepository;


    @Autowired
    private UserProductCmMappingRepository userProductCmMappingRepository;

    @Autowired
    private IePincodePoiMappingRepository iePincodePoiMappingRepository;

    @Autowired
    private IePoiMappingRepository iePoiMappingRepository;

    @Autowired
    private ieControllingManagerRepository ieControllingManagerRepository;

    @Autowired
    private PincodePoIMappingRepository pincodePoIMappingRepository;

    @Autowired
    private RailPoiIeMappingRepository railPoiIeMappingRepository;

    @Autowired
    private com.sarthi.SRailPad.repository.RailPadPincodePoIMappingRepository railPadPincodePoIMappingRepository;

    @Autowired
    private SleeperPoiIeMappingRepository sleeperPoiIeMappingRepository;

    @Autowired
    private com.sarthi.mapping.PlantRioValidator plantRioValidator;

    @Autowired
    private com.sarthi.mapping.service.CmHistoryRecorder cmHistoryRecorder;


    @Transactional
    @Override
    public Object mapProcessIe(Long userId, ProcessIeMappingRequestDto dto, String createdBy) {

        UserMaster processIeUser = userMasterRepository.findById(userId.intValue())
                .orElseThrow(() -> new RuntimeException("Process IE user not found"));
        
        String employeeCode = processIeUser.getEmployeeCode();

        // All POIs of this save, in order. On edit the FIRST one is the mapping being edited
        // (the edit form pre-fills only that row); any further ones are plants added with "Add".
        List<String> pois = new ArrayList<>();
        if (dto.getIePoiMappings() != null) {
            for (IePoiMappingDto ieDto : dto.getIePoiMappings()) {
                if (ieDto.getPoiCodes() == null) continue;
                for (String poi : ieDto.getPoiCodes()) {
                    if (poi != null && !poi.trim().isEmpty()) pois.add(poi.trim());
                }
            }
        }
        if (pois.isEmpty()) {
            throw new IllegalArgumentException("Please select at least one POI.");
        }

        PoiProcessIeMapping editing = null;
        if (dto.getId() != null) {
            editing = poiProcessIeMappingRepository.findById(dto.getId())
                    .orElseThrow(() -> new IllegalArgumentException("The mapping being edited no longer exists. Please refresh and try again."));
        }

        // ---- 1. validate everything first; nothing is saved if any check fails ----
        Set<String> seen = new HashSet<>();
        List<String> alreadyMapped = new ArrayList<>();
        for (int i = 0; i < pois.size(); i++) {
            String poi = pois.get(i);
            if (!seen.add(poi)) {
                throw new IllegalArgumentException("POI " + poi + " is selected more than once.");
            }
            boolean isEditedRowUnchanged = (i == 0 && editing != null
                    && poi.equals(editing.getPoiCode()) && employeeCode.equals(editing.getEmployeeCode()));
            boolean samePlantAsBefore = (i == 0 && editing != null && poi.equals(editing.getPoiCode()));
            if (!samePlantAsBefore) {
                plantRioValidator.requireErcPlantRio(poi);
            }
            if (!isEditedRowUnchanged && poiProcessIeMappingRepository.existsByPoiCodeAndEmployeeCode(poi, employeeCode)) {
                alreadyMapped.add(poi);
            }
        }
        if (!alreadyMapped.isEmpty()) {
            throw new IllegalArgumentException("IE " + employeeCode + " is already mapped to POI " + String.join(", ", alreadyMapped)
                    + ". Duplicate mapping is not allowed.");
        }

        // ---- 2. save: edited row is updated, every other POI is added as a new mapping ----
        for (int i = 0; i < pois.size(); i++) {
            String poi = pois.get(i);
            if (i == 0 && editing != null) {
                editing.setEmployeeCode(employeeCode);
                editing.setPoiCode(poi);
                editing.setUpdatedBy(safeParseLong(createdBy));
                editing.setUpdatedDate(new Date());
                poiProcessIeMappingRepository.save(editing);
                continue;
            }
            PoiProcessIeMapping poiProcessMap = new PoiProcessIeMapping();
            poiProcessMap.setEmployeeCode(employeeCode);
            poiProcessMap.setPoiCode(poi);
            poiProcessMap.setCreatedBy(safeParseLong(createdBy));
            poiProcessMap.setCreatedDate(new Date());
            poiProcessIeMappingRepository.save(poiProcessMap);
        }
        return null;
    }

    @Override
    public List<IeMappingResponseDto> getAllMappings() {
        List<IeMappingResponseDto> responseList = new ArrayList<>();

        // Fetch all dependencies to avoid N+1 queries; only the user columns this list shows
        // (findAll() also loaded every profile photo and made this API take ~11 s)
        List<UserMaster> allUsers = loadUsersForMappingList();
        Map<Integer, UserMaster> userByIdMap = allUsers.stream()
                .filter(u -> u.getUserId() != null)
                .collect(Collectors.toMap(UserMaster::getUserId, u -> u, (a, b) -> a));
        Map<String, UserMaster> userByEmpCodeMap = allUsers.stream()
                .filter(u -> u.getEmployeeCode() != null && !u.getEmployeeCode().isEmpty())
                .collect(Collectors.toMap(UserMaster::getEmployeeCode, u -> u, (a, b) -> a));

        List<PincodePoIMapping> allPoiMappings = pincodePoIMappingRepository.findAll();
        Map<String, PincodePoIMapping> poiMap = allPoiMappings.stream()
                .filter(p -> p.getPoiCode() != null && !p.getPoiCode().isEmpty())
                .collect(Collectors.toMap(PincodePoIMapping::getPoiCode, p -> p, (a, b) -> a));

        List<IeControllingManager> allCm = ieControllingManagerRepository.findAll();
        Map<String, Integer> ieToCmUserIdMap = allCm.stream()
                .filter(c -> c.getIeEmployeeCode() != null)
                .collect(Collectors.toMap(IeControllingManager::getIeEmployeeCode, IeControllingManager::getCmUserId, (a, b) -> a));

        // 1. UserProductCmMapping (IE to CM)
        // "ieCode|cmCode" -> row, so the same IE->CM link from user_master (1b) is merged instead of shown twice
        Map<String, IeMappingResponseDto> cmRowByIeAndCm = new java.util.HashMap<>();
        // user_product_cm_mapping is no longer used: IE -> CM comes only from user_master.controlling_manager_id (1b).
        // Kept as an empty list so the code below (and old cm_/cmboth_ delete ids) stays valid.
        List<com.sarthi.entity.UserProductCmMapping> userProductCmMappings = java.util.Collections.emptyList();
        for (com.sarthi.entity.UserProductCmMapping m : userProductCmMappings) {
            IeMappingResponseDto dto = new IeMappingResponseDto();
            dto.setId("cm_" + m.getId());
            dto.setMappingType("IE to CM");
            dto.setStatus("Active");

            UserMaster ieUser = userByEmpCodeMap.get(m.getUserEmployeeCode());
            // Label from this row's product (ERC / SLEEPER / RAILPAD) + the IE's role, not a fixed "ERC IE"
            dto.setInspectingEngineer(ieLabelForProduct(m.getProductType(), ieUser != null ? ieUser.getRoleName() : null));
            if (ieUser != null) {
                dto.setIeName(ieUser.getFullName() != null ? ieUser.getFullName() : ieUser.getUsername());
                dto.setRio(ieUser.getRio() != null ? ieUser.getRio() : "-");
            } else {
                dto.setIeName(m.getUserEmployeeCode());
                dto.setRio("-");
            }

            UserMaster cmUser = userByEmpCodeMap.get(m.getCmEmployeeCode());
            if (cmUser != null) {
                dto.setCm(cmUser.getFullName() != null ? cmUser.getFullName() : cmUser.getUsername());
            } else {
                dto.setCm(m.getCmEmployeeCode());
            }

            dto.setPoiCode("-");
            dto.setPoiName("-");
            responseList.add(dto);
            cmRowByIeAndCm.putIfAbsent(linkKey(m.getUserEmployeeCode(), m.getCmEmployeeCode()), dto);
        }

        // 1b. controlling_manager_id based CM-IE mappings
        for (UserMaster u : allUsers) {
            if (u.getControllingManagerId() == null) continue;

            // Same IE->CM already listed from user_product_cm_mapping: keep ONE row, and make its
            // Delete remove the link from both tables (id "cmboth_<upcmId>_<ieUserId>")
            UserMaster linkedCm = userByIdMap.get(u.getControllingManagerId());
            IeMappingResponseDto existing = cmRowByIeAndCm.get(
                    linkKey(u.getEmployeeCode(), linkedCm != null ? linkedCm.getEmployeeCode() : null));
            if (existing != null && existing.getId() != null && existing.getId().startsWith("cm_")) {
                existing.setId("cmboth_" + existing.getId().substring(3) + "_" + u.getUserId());
                existing.setInspectingEngineer(ieRoleLabel(u.getRoleName(), u.getProductType()));
                continue;
            }

            IeMappingResponseDto dto = new IeMappingResponseDto();
            dto.setId("cmie_" + u.getUserId());
            dto.setMappingType("IE to CM");
            dto.setInspectingEngineer(ieRoleLabel(u.getRoleName(), u.getProductType()));
            dto.setStatus("Active");
            dto.setIeName(u.getFullName() != null ? u.getFullName() : u.getUsername());
            dto.setRio(u.getRio() != null ? u.getRio() : "-");
            UserMaster cm = userByIdMap.get(u.getControllingManagerId());
            dto.setCm(cm != null ? (cm.getFullName() != null ? cm.getFullName() : cm.getUsername()) : String.valueOf(u.getControllingManagerId()));
            dto.setPoiCode("-");
            dto.setPoiName("-");
            responseList.add(dto);
        }

        // 2. IePincodePoiMapping (IE to POI)
        List<com.sarthi.entity.IePincodePoiMapping> iePoiMappings = iePincodePoiMappingRepository.findAll();
        for (com.sarthi.entity.IePincodePoiMapping m : iePoiMappings) {
            IeMappingResponseDto dto = new IeMappingResponseDto();
            dto.setId("poi_" + m.getId());
            dto.setMappingType("IE to POI");
            dto.setInspectingEngineer("ERC IE");
            dto.setStatus("Active");
            dto.setPoiCode(m.getPoiCode() != null ? m.getPoiCode() : "-");

            UserMaster ieUser = userByEmpCodeMap.get(m.getEmployeeCode());
            if (ieUser != null) {
                dto.setIeName(ieUser.getFullName() != null ? ieUser.getFullName() : ieUser.getUsername());
                dto.setRio(ieUser.getRio() != null ? ieUser.getRio() : "-");
            } else {
                dto.setIeName(m.getEmployeeCode());
                dto.setRio("-");
            }

            Integer cmUserId = ieToCmUserIdMap.get(m.getEmployeeCode());
            if (cmUserId != null) {
                UserMaster cmUser = userByIdMap.get(cmUserId);
                if (cmUser != null) {
                    dto.setCm(cmUser.getFullName() != null ? cmUser.getFullName() : cmUser.getUsername());
                } else {
                    dto.setCm("CM ID: " + cmUserId);
                }
            } else {
                dto.setCm("-");
            }

            PincodePoIMapping poi = poiMap.get(m.getPoiCode());
            if (poi != null) {
                String name = poi.getCompanyName();
                if (poi.getUnitName() != null && !poi.getUnitName().isEmpty()) {
                    name += " - " + poi.getUnitName();
                }
                dto.setPoiName(name);
            } else {
                dto.setPoiName("-");
            }
            responseList.add(dto);
        }

        // 3. PoiProcessIeMapping (Process IE to POI)
        List<PoiProcessIeMapping> procPoiMappings = poiProcessIeMappingRepository.findAll();
        for (PoiProcessIeMapping m : procPoiMappings) {
            IeMappingResponseDto dto = new IeMappingResponseDto();
            dto.setId("proc_" + m.getId());
            dto.setMappingType("Process IE to POI");
            dto.setInspectingEngineer("ERC Process IE");
            dto.setStatus("Active");
            dto.setPoiCode(m.getPoiCode() != null ? m.getPoiCode() : "-");

            UserMaster ieUser = userByEmpCodeMap.get(m.getEmployeeCode());
            if (ieUser != null) {
                dto.setIeName(ieUser.getFullName() != null ? ieUser.getFullName() : ieUser.getUsername());
                dto.setRio(ieUser.getRio() != null ? ieUser.getRio() : "-");
            } else {
                dto.setIeName(m.getEmployeeCode());
                dto.setRio("-");
            }

            Integer cmUserId = ieToCmUserIdMap.get(m.getEmployeeCode());
            if (cmUserId != null) {
                UserMaster cmUser = userByIdMap.get(cmUserId);
                if (cmUser != null) {
                    dto.setCm(cmUser.getFullName() != null ? cmUser.getFullName() : cmUser.getUsername());
                } else {
                    dto.setCm("CM ID: " + cmUserId);
                }
            } else {
                dto.setCm("-");
            }

            PincodePoIMapping poi = poiMap.get(m.getPoiCode());
            if (poi != null) {
                String name = poi.getCompanyName();
                if (poi.getUnitName() != null && !poi.getUnitName().isEmpty()) {
                    name += " - " + poi.getUnitName();
                }
                dto.setPoiName(name);
            } else {
                dto.setPoiName("-");
            }
            responseList.add(dto);
        }

        // 4. IePoiMapping (IE to POI via User ID)
        List<com.sarthi.entity.IePoiMapping> iePoiMappingList = iePoiMappingRepository.findAll();
        for (com.sarthi.entity.IePoiMapping m : iePoiMappingList) {
            IeMappingResponseDto dto = new IeMappingResponseDto();
            dto.setId("iepoi_" + m.getId());
            dto.setMappingType("IE to POI");
            dto.setInspectingEngineer("ERC IE");
            dto.setStatus("Active");
            dto.setPoiCode(m.getPoiCode() != null ? m.getPoiCode() : "-");

            UserMaster ieUser = userByIdMap.get(m.getIeUserId() != null ? m.getIeUserId().intValue() : null);
            if (ieUser != null) {
                dto.setIeName(ieUser.getFullName() != null ? ieUser.getFullName() : ieUser.getUsername());
                dto.setRio(ieUser.getRio() != null ? ieUser.getRio() : "-");

                Integer cmUserId = ieToCmUserIdMap.get(ieUser.getEmployeeCode());
                if (cmUserId != null) {
                    UserMaster cmUser = userByIdMap.get(cmUserId);
                    if (cmUser != null) {
                        dto.setCm(cmUser.getFullName() != null ? cmUser.getFullName() : cmUser.getUsername());
                    } else {
                        dto.setCm("CM ID: " + cmUserId);
                    }
                } else {
                    dto.setCm("-");
                }
            } else {
                dto.setIeName("User ID: " + m.getIeUserId());
                dto.setRio("-");
                dto.setCm("-");
            }

            PincodePoIMapping poi = poiMap.get(m.getPoiCode());
            if (poi != null) {
                String name = poi.getCompanyName();
                if (poi.getUnitName() != null && !poi.getUnitName().isEmpty()) {
                    name += " - " + poi.getUnitName();
                }
                dto.setPoiName(name);
            } else {
                dto.setPoiName("-");
            }
            responseList.add(dto);
        }

        // 5. SleeperPoiIeMapping (Sleeper IE mappings)
        List<SleeperPoiIeMapping> sleeperPoiMappings = sleeperPoiIeMappingRepository.findAll();
        for (SleeperPoiIeMapping m : sleeperPoiMappings) {
            IeMappingResponseDto dto = new IeMappingResponseDto();
            dto.setId("sleeper_" + m.getId());
            boolean isProcess = m.getIeType() != null && m.getIeType().toUpperCase().contains("PROCESS");
            dto.setMappingType("Sleeper " + (m.getIeType() != null ? m.getIeType() : "IE") + " to POI");
            dto.setInspectingEngineer(isProcess ? "Sleeper Process IE" : "Sleeper Main IE");
            dto.setStatus("Active");
            dto.setPoiCode(m.getPoiCode() != null ? m.getPoiCode() : "-");

            UserMaster ieUser = userByIdMap.get(m.getIeUserId());
            if (ieUser != null) {
                dto.setIeName(ieUser.getFullName() != null ? ieUser.getFullName() : ieUser.getUsername());
                dto.setRio(ieUser.getRio() != null ? ieUser.getRio() : "-");
            } else {
                dto.setIeName("User ID: " + m.getIeUserId());
                dto.setRio("-");
            }
            dto.setCm("-");

            if (m.getPlantId() != null && !m.getPlantId().isEmpty()) {
                dto.setPoiName(m.getPlantId());
                String pId = m.getPlantId();
                dto.setVendorCode(pId.contains("/") ? pId.substring(0, pId.indexOf("/")) : pId);
            } else {
                PincodePoIMapping poi = poiMap.get(m.getPoiCode());
                if (poi != null) {
                    String name = poi.getCompanyName();
                    if (poi.getUnitName() != null && !poi.getUnitName().isEmpty()) {
                        name += " - " + poi.getUnitName();
                    }
                    dto.setPoiName(name);
                    dto.setVendorCode(poi.getVendorCode());
                } else {
                    dto.setPoiName("-");
                }
            }
            responseList.add(dto);
        }

        // 6. RailPoiIeMapping (Railpad IE mappings)
        List<RailPoiIeMapping> railPoiMappings = railPoiIeMappingRepository.findAll();
        List<com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping> allRailPois = railPadPincodePoIMappingRepository.findAll();
        Map<String, String> vendorToPoiMap = new HashMap<>();
        for (com.sarthi.SRailPad.entity.raipadMapping.RailPadPincodePoIMapping rpoi : allRailPois) {
            if (rpoi.getPoiCode() != null && !rpoi.getPoiCode().isBlank() && rpoi.getVendorCode() != null) {
                String clean = rpoi.getVendorCode().replace(":", "").trim();
                vendorToPoiMap.put(clean, rpoi.getPoiCode().trim());
                vendorToPoiMap.put(":" + clean, rpoi.getPoiCode().trim());
            }
        }

        for (RailPoiIeMapping m : railPoiMappings) {
            IeMappingResponseDto dto = new IeMappingResponseDto();
            dto.setId("rail_" + m.getId());
            boolean isProcess = m.getIeType() != null && m.getIeType().toUpperCase().contains("PROCESS");
            dto.setMappingType("Railpad " + (m.getIeType() != null ? m.getIeType() : "IE") + " to POI");
            dto.setInspectingEngineer(isProcess ? "Railpad Process IE" : "Railpad Main IE");
            dto.setStatus("Active");

            String poiCode = m.getPoiCode();
            if (poiCode == null || !poiCode.toUpperCase().startsWith("POI")) {
                if (m.getPlantId() != null) {
                    String pId = m.getPlantId().replace(":", "").trim();
                    String vCode = pId.contains("/") ? pId.substring(0, pId.indexOf("/")) : pId;
                    if (vendorToPoiMap.containsKey(vCode)) {
                        poiCode = vendorToPoiMap.get(vCode);
                    }
                }
            }
            dto.setPoiCode(poiCode != null ? poiCode : "-");

            UserMaster ieUser = userByIdMap.get(m.getIeUserId());
            if (ieUser != null) {
                dto.setIeName(ieUser.getFullName() != null ? ieUser.getFullName() : ieUser.getUsername());
                dto.setRio(ieUser.getRio() != null ? ieUser.getRio() : "-");
            } else {
                dto.setIeName("User ID: " + m.getIeUserId());
                dto.setRio("-");
            }
            dto.setCm("-");

            if (m.getPlantId() != null && !m.getPlantId().isEmpty()) {
                dto.setPoiName(m.getPlantId());
                String pId = m.getPlantId();
                dto.setVendorCode(pId.contains("/") ? pId.substring(0, pId.indexOf("/")) : pId);
            } else {
                PincodePoIMapping poi = poiCode != null ? poiMap.get(poiCode) : null;
                if (poi != null) {
                    String name = poi.getCompanyName();
                    if (poi.getUnitName() != null && !poi.getUnitName().isEmpty()) {
                        name += " - " + poi.getUnitName();
                    }
                    dto.setPoiName(name);
                    dto.setVendorCode(poi.getVendorCode());
                } else {
                    dto.setPoiName("-");
                }
            }
            responseList.add(dto);
        }

        return responseList;
    }

    @Transactional
    @Override
    public void deleteMapping(String id) {
        if (id == null || id.isEmpty()) return;

        if (id.startsWith("cmboth_")) {
            // Merged row: the same IE->CM link exists in user_product_cm_mapping and user_master
            String[] parts = id.substring(7).split("_");
            userProductCmMappingRepository.deleteById(Long.parseLong(parts[0]));
            removeCmIeMapping(Integer.parseInt(parts[1]));
        } else if (id.startsWith("cmie_")) {
            Integer ieUserId = Integer.parseInt(id.substring(5));
            removeCmIeMapping(ieUserId);
        } else if (id.startsWith("cm_")) {
            Long rawId = Long.parseLong(id.substring(3));
            userProductCmMappingRepository.deleteById(rawId);
        } else if (id.startsWith("poi_")) {
            Long rawId = Long.parseLong(id.substring(4));
            iePincodePoiMappingRepository.deleteById(rawId);
        } else if (id.startsWith("proc_")) {
            Long rawId = Long.parseLong(id.substring(5));
            poiProcessIeMappingRepository.deleteById(rawId);
        } else if (id.startsWith("iepoi_")) {
            Long rawId = Long.parseLong(id.substring(6));
            iePoiMappingRepository.deleteById(rawId);
        } else if (id.startsWith("sleeper_")) {
            Long rawId = Long.parseLong(id.substring(8));
            sleeperPoiIeMappingRepository.deleteById(rawId);
        } else if (id.startsWith("rail_")) {
            Long rawId = Long.parseLong(id.substring(5));
            railPoiIeMappingRepository.deleteById(rawId);
        } else {
            try {
                Long rawId = Long.parseLong(id);
                poiProcessIeMappingRepository.deleteById(rawId);
            } catch (NumberFormatException e) {
                // Ignore or log
            }
        }
    }

    // [0] USERID, [1] EMPLOYEE_CODE, [2] FULL_NAME, [3] USERNAME, [4] role_name, [5] product_type, [6] Region, [7] controlling_manager_id
    private List<UserMaster> loadUsersForMappingList() {
        List<UserMaster> users = new ArrayList<>();
        for (Object[] r : userMasterRepository.findAllForMappingList()) {
            UserMaster u = new UserMaster();
            u.setUserId(r[0] == null ? null : ((Number) r[0]).intValue());
            u.setEmployeeCode(r[1] == null ? null : r[1].toString());
            u.setFullName(r[2] == null ? null : r[2].toString());
            u.setUserName(r[3] == null ? null : r[3].toString());
            u.setRoleName(r[4] == null ? null : r[4].toString());
            u.setProductType(r[5] == null ? null : r[5].toString());
            u.setRio(r[6] == null ? null : r[6].toString());
            u.setControllingManagerId(r[7] == null ? null : ((Number) r[7]).intValue());
            users.add(u);
        }
        return users;
    }

    private Long safeParseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 1L; // Default to system/admin ID if not a number
        }
    }

    @Override
    @Transactional
    public String saveCmIeMapping(Integer cmUserId, List<Integer> ieUserIds) {
        List<UserMaster> ies = userMasterRepository.findByUserIdIn(ieUserIds);
        cmHistoryRecorder.recordAll(ies, cmUserId, com.sarthi.mapping.service.CmHistoryRecorder.SOURCE_ADMIN_MAPPING);
        for (UserMaster ie : ies) {
            ie.setControllingManagerId(cmUserId);
        }
        userMasterRepository.saveAll(ies);
        return "Mapped " + ies.size() + " IE(s) to CM successfully.";
    }

    @Override
    @Transactional
    public String removeCmIeMapping(Integer ieUserId) {
        UserMaster ie = userMasterRepository.findByUserId(ieUserId)
                .orElseThrow(() -> new RuntimeException("IE user not found: " + ieUserId));
        cmHistoryRecorder.record(ie.getUserId(), ie.getControllingManagerId(), null,
                com.sarthi.mapping.service.CmHistoryRecorder.SOURCE_ADMIN_MAPPING, null);
        ie.setControllingManagerId(null);
        userMasterRepository.save(ie);
        return "IE removed from CM mapping successfully.";
    }

    /** Role name -> display label; same mapping as the User Management list (UserList.jsx ROLE_LABELS). */
    private static final Map<String, String> IE_ROLE_LABELS = Map.of(
            "ie", "ERC IE",
            "process ie", "ERC Process IE",
            "main ie", "Sleeper Main IE",
            "rail main ie", "Railpad Main IE",
            "rail process ie", "Railpad Process IE");

    /**
     * Label for an IE in the mapping list, from the role name only (product_type is not filled in):
     * "Main IE" -> "Sleeper Main IE", "IE" -> "ERC IE", "Process IE" -> "ERC Process IE", etc.
     * Other roles ("Sleeper Process IE") are shown as they are; multi-role values are labelled one by one.
     * productType is ignored (kept in the signature for the callers).
     */
    private static String ieRoleLabel(String roleName, String productType) {
        if (roleName == null || roleName.isBlank()) return "IE";
        return java.util.Arrays.stream(roleName.split(","))
                .map(String::trim)
                .filter(r -> !r.isEmpty())
                .map(r -> IE_ROLE_LABELS.getOrDefault(r.toLowerCase(), r))
                .distinct()
                .collect(java.util.stream.Collectors.joining(", "));
    }

    /** Key for one IE->CM link (case/space-insensitive employee codes). */
    private static String linkKey(String ieEmployeeCode, String cmEmployeeCode) {
        String ie = ieEmployeeCode == null ? "" : ieEmployeeCode.trim().toLowerCase();
        String cm = cmEmployeeCode == null ? "" : cmEmployeeCode.trim().toLowerCase();
        return ie + "|" + cm;
    }

    /**
     * Display label for a user_product_cm_mapping row: product decides ERC / Sleeper / Railpad,
     * the IE's role decides Process vs Main. Unknown product falls back to the old "ERC IE".
     */
    private static String ieLabelForProduct(String productType, String ieRoleName) {
        String product = productType == null ? "" : productType.trim().toUpperCase();
        String role = ieRoleName == null ? "" : ieRoleName.toLowerCase();
        if (product.startsWith("SLEEPER")) {
            if (role.contains("sleeper process")) return "Sleeper Process IE";
            if (role.contains("sleeper main")) return "Sleeper Main IE";
            return "Sleeper IE";
        }
        if (product.startsWith("RAIL")) {
            return role.contains("rail process") ? "Railpad Process IE" : "Railpad Main IE";
        }
        if (product.startsWith("ERC") || product.isEmpty()) {
            return role.contains("process ie") && !role.contains("sleeper") && !role.contains("rail")
                    ? "ERC Process IE" : "ERC IE";
        }
        return productType.trim() + " IE";
    }
}
