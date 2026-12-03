package com.sarthi.service.Impl;

import com.sarthi.Sleeper.dto.SleeperRemapSubmitDto;
import com.sarthi.Sleeper.entity.SleeperWorkflowTransaction;
import com.sarthi.Sleeper.repository.SleeperWorkflowRepository;
import com.sarthi.Sleeper.service.SleeperWorkflowService;
import com.sarthi.SRailPad.dto.RailpadRemapSubmitDto;
import com.sarthi.SRailPad.entity.RailWorkflowTransaction;
import com.sarthi.SRailPad.repository.RailWorkflowTransactionRepository;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCallRepository;
import com.sarthi.SRailPad.service.RailWorkflowService;
import com.sarthi.dto.RemapSubmitDto;
import com.sarthi.dto.cm.CmAvailableIeDto;
import com.sarthi.dto.cm.CmBulkAssignRequestDto;
import com.sarthi.dto.cm.CmBulkAssignResponseDto;
import com.sarthi.entity.UserMaster;
import com.sarthi.entity.WorkflowTransition;
import com.sarthi.repository.IeProfileRepository;
import com.sarthi.repository.RioUserRepository;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.repository.UserRoleMasterRepository;
import com.sarthi.repository.WorkflowTransitionRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.service.WorkflowService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link CmCallAssignmentServiceImpl} using lightweight dynamic proxies
 * so tests run fast with zero Spring context or ByteBuddy agent attach required.
 */
class CmCallAssignmentServiceImplTest {

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Integer userId, String roleName) {
        UserMaster caller = new UserMaster();
        caller.setUserId(userId);
        caller.setRoleName(roleName);
        caller.setEmployeeCode("CM" + userId);
        caller.setFullName("Test CM");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(caller, null, caller.getAuthorities()));
    }

    private UserMaster makeIe(Integer id, String code, String name, String roleName, String productType, String rio, Integer cmId) {
        UserMaster u = new UserMaster();
        u.setUserId(id);
        u.setEmployeeCode(code);
        u.setFullName(name);
        u.setRoleName(roleName);
        u.setProductType(productType);
        u.setRio(rio);
        u.setControllingManagerId(cmId);
        u.setStatus("ACTIVE");
        return u;
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> iface, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, handler);
    }

    private static PlatformTransactionManager noopTxManager() {
        return new PlatformTransactionManager() {
            @Override
            public TransactionStatus getTransaction(TransactionDefinition definition) {
                return new SimpleTransactionStatus();
            }

            @Override
            public void commit(TransactionStatus status) {
            }

            @Override
            public void rollback(TransactionStatus status) {
            }
        };
    }

    @Test
    void nonManagerCallerIsRejected() {
        authenticateAs(99, "IE");
        CmCallAssignmentServiceImpl service = new CmCallAssignmentServiceImpl(
                proxy(UserMasterRepository.class, (p, m, a) -> List.of()),
                proxy(UserRoleMasterRepository.class, (p, m, a) -> List.of()),
                proxy(IeProfileRepository.class, (p, m, a) -> List.of()),
                proxy(RioUserRepository.class, (p, m, a) -> List.of()),
                proxy(WorkflowService.class, (p, m, a) -> null),
                proxy(WorkflowTransitionRepository.class, (p, m, a) -> null),
                proxy(InspectionCallRepository.class, (p, m, a) -> null),
                proxy(SleeperWorkflowService.class, (p, m, a) -> null),
                proxy(SleeperWorkflowRepository.class, (p, m, a) -> List.of()),
                proxy(RailWorkflowService.class, (p, m, a) -> null),
                proxy(RailWorkflowTransactionRepository.class, (p, m, a) -> List.of()),
                proxy(RailInspectionCallRepository.class, (p, m, a) -> Optional.empty()),
                noopTxManager()
        );

        CmBulkAssignRequestDto req = new CmBulkAssignRequestDto();
        req.setCallNumbers(List.of("EF-26110604"));
        req.setTargetUserId(10);

        assertThrows(AccessDeniedException.class, () -> service.bulkAssignCalls(req));
        assertThrows(AccessDeniedException.class, () -> service.getAvailableIes("ERC", "Final", null, false));
    }

    @Test
    void availableIesPrioritizesTeamAndFiltersProductRole() {
        authenticateAs(500, "Control Manager");
        UserMaster myErcMain = makeIe(1, "101", "Team ERC Main", "IE", "ERC", "SR", 500);
        UserMaster otherErcMain = makeIe(2, "102", "Other ERC Main", "ERC Main IE", "ERC", "SR", 600);
        UserMaster ercProc = makeIe(3, "103", "ERC Process", "Process IE", "ERC", "SR", 500);
        UserMaster sleeperMain = makeIe(4, "104", "Sleeper Main", "Sleeper Main IE", "Sleeper", "SR", 500);

        CmCallAssignmentServiceImpl service = new CmCallAssignmentServiceImpl(
                proxy(UserMasterRepository.class, (p, m, a) ->
                        "findAllUsersOptimized".equals(m.getName()) ? List.of(otherErcMain, ercProc, sleeperMain, myErcMain) : List.of()),
                proxy(UserRoleMasterRepository.class, (p, m, a) -> List.of()),
                proxy(IeProfileRepository.class, (p, m, a) -> List.of()),
                proxy(RioUserRepository.class, (p, m, a) -> List.of()),
                proxy(WorkflowService.class, (p, m, a) -> null),
                proxy(WorkflowTransitionRepository.class, (p, m, a) -> null),
                proxy(InspectionCallRepository.class, (p, m, a) -> null),
                proxy(SleeperWorkflowService.class, (p, m, a) -> null),
                proxy(SleeperWorkflowRepository.class, (p, m, a) -> List.of()),
                proxy(RailWorkflowService.class, (p, m, a) -> null),
                proxy(RailWorkflowTransactionRepository.class, (p, m, a) -> List.of()),
                proxy(RailInspectionCallRepository.class, (p, m, a) -> Optional.empty()),
                noopTxManager()
        );

        List<CmAvailableIeDto> list = service.getAvailableIes("ERC", "Final", null, false);
        assertEquals(2, list.size());
        assertEquals("101", list.get(0).getEmployeeCode());
        assertTrue(list.get(0).isUnderMyTeam());
        assertEquals("102", list.get(1).getEmployeeCode());
        assertFalse(list.get(1).isUnderMyTeam());

        List<CmAvailableIeDto> teamOnly = service.getAvailableIes("ERC", "Final", null, true);
        assertEquals(1, teamOnly.size());
        assertEquals("101", teamOnly.get(0).getEmployeeCode());
    }

    @Test
    void bulkAssignHandlesErcSleeperRailpadAndGuardsInvalidOrTerminalCalls() {
        authenticateAs(500, "Controlling Manager");

        UserMaster oldIe = makeIe(10, "10723", "Brijveer Singh", "ERC IE", "ERC", "SR", 500);
        UserMaster newErcIe = makeIe(20, "10724", "Rajesh Kumar", "ERC IE", "ERC", "SR", 500);
        UserMaster sleeperIe = makeIe(30, "3001", "Sleeper IE", "Sleeper Main IE", "Sleeper", "NR", 500);
        UserMaster railIe = makeIe(40, "4001", "Rail IE", "Rail Main IE", "Rail Pad", "WR", 500);

        Map<Integer, UserMaster> users = new HashMap<>();
        users.put(10, oldIe);
        users.put(20, newErcIe);
        users.put(30, sleeperIe);
        users.put(40, railIe);

        WorkflowTransition ercActive = new WorkflowTransition();
        ercActive.setRequestId("EF-26110604");
        ercActive.setStatus("INITIATE_INSPECTION");
        ercActive.setAssignedToUser(10);

        WorkflowTransition ercDone = new WorkflowTransition();
        ercDone.setRequestId("EF-26110001");
        ercDone.setStatus("SEND_CALL_TO_IBS");
        ercDone.setAssignedToUser(10);

        SleeperWorkflowTransaction sleeperTx = new SleeperWorkflowTransaction();
        sleeperTx.setRequestId("SF-1001");
        sleeperTx.setAction("VERIFY");
        sleeperTx.setStatus("PENDING");
        sleeperTx.setPlantId("PLT-1");
        sleeperTx.setAssignedToUser(9L);

        RailWorkflowTransaction railPending = new RailWorkflowTransaction();
        railPending.setRequestId("RPF-1001");
        railPending.setAction("CREATED");
        railPending.setStatus("CREATED");
        railPending.setPlantId(":PLT-R1");
        railPending.setAssignedToUser(null);

        List<RemapSubmitDto> ercCalls = new ArrayList<>();
        List<SleeperRemapSubmitDto> sleeperCalls = new ArrayList<>();
        List<RailpadRemapSubmitDto> railPendingCalls = new ArrayList<>();
        List<RailpadRemapSubmitDto> railActiveCalls = new ArrayList<>();

        CmCallAssignmentServiceImpl service = new CmCallAssignmentServiceImpl(
                proxy(UserMasterRepository.class, (p, m, a) -> {
                    if ("findByUserId".equals(m.getName())) {
                        return Optional.ofNullable(users.get((Integer) a[0]));
                    }
                    return List.of();
                }),
                proxy(UserRoleMasterRepository.class, (p, m, a) -> List.of()),
                proxy(IeProfileRepository.class, (p, m, a) -> List.of()),
                proxy(RioUserRepository.class, (p, m, a) -> List.of()),
                proxy(WorkflowService.class, (p, m, a) -> {
                    if ("submitRemap".equals(m.getName())) {
                        ercCalls.add((RemapSubmitDto) a[0]);
                    }
                    return null;
                }),
                proxy(WorkflowTransitionRepository.class, (p, m, a) -> {
                    if ("findTopByRequestIdOrderByWorkflowTransitionIdDesc".equals(m.getName())) {
                        String callNo = (String) a[0];
                        if ("EF-26110604".equals(callNo)) return ercActive;
                        if ("EF-26110001".equals(callNo)) return ercDone;
                    }
                    return null;
                }),
                proxy(InspectionCallRepository.class, (p, m, a) ->
                        "findPoiByCallNo".equals(m.getName()) ? "POI-1" : null),
                proxy(SleeperWorkflowService.class, (p, m, a) -> {
                    if ("submitSleeperRemap".equals(m.getName())) {
                        sleeperCalls.add((SleeperRemapSubmitDto) a[0]);
                    }
                    return null;
                }),
                proxy(SleeperWorkflowRepository.class, (p, m, a) -> {
                    if ("findByRequestIdOrderByWorkflowTransitionIdDesc".equals(m.getName()) && "SF-1001".equals(a[0])) {
                        return List.of(sleeperTx);
                    }
                    return List.of();
                }),
                proxy(RailWorkflowService.class, (p, m, a) -> {
                    if ("submitRailpadPendingRemap".equals(m.getName())) {
                        railPendingCalls.add((RailpadRemapSubmitDto) a[0]);
                    } else if ("submitRailpadRemap".equals(m.getName())) {
                        railActiveCalls.add((RailpadRemapSubmitDto) a[0]);
                    }
                    return null;
                }),
                proxy(RailWorkflowTransactionRepository.class, (p, m, a) -> {
                    if ("findByRequestIdOrderByWorkflowTransitionIdDesc".equals(m.getName()) && "RPF-1001".equals(a[0])) {
                        return List.of(railPending);
                    }
                    return List.of();
                }),
                proxy(RailInspectionCallRepository.class, (p, m, a) -> Optional.empty()),
                noopTxManager()
        );

        // 1. ERC: 1 valid + 1 terminal completed call
        CmBulkAssignRequestDto ercReq = new CmBulkAssignRequestDto();
        ercReq.setCallNumbers(List.of("EF-26110604", "EF-26110001"));
        ercReq.setTargetUserId(20);
        CmBulkAssignResponseDto ercResp = service.bulkAssignCalls(ercReq);
        assertEquals(2, ercResp.getTotalRequested());
        assertEquals(1, ercResp.getSuccessCount());
        assertEquals(1, ercResp.getFailureCount());
        assertEquals(1, ercCalls.size());
        assertEquals("10723", ercCalls.get(0).getPreviousEmpCode());
        assertEquals("10724", ercCalls.get(0).getNewEmpCode());
        assertEquals("EF", ercCalls.get(0).getStage());

        // 2. Sleeper valid + Railpad mismatched IE role
        CmBulkAssignRequestDto mixedReq = new CmBulkAssignRequestDto();
        mixedReq.setCallNumbers(List.of("SF-1001", "RPF-1001"));
        mixedReq.setTargetUserId(30);
        CmBulkAssignResponseDto mixedResp = service.bulkAssignCalls(mixedReq);
        assertEquals(1, mixedResp.getSuccessCount());
        assertEquals(1, mixedResp.getFailureCount());
        assertEquals(1, sleeperCalls.size());
        assertEquals(Boolean.FALSE, sleeperCalls.get(0).getUpdatePlantMapping());
        assertEquals(0, railPendingCalls.size());

        // 3. Railpad pending call with Rail Main IE
        CmBulkAssignRequestDto railReq = new CmBulkAssignRequestDto();
        railReq.setCallNumbers(List.of("RPF-1001"));
        railReq.setTargetUserId(40);
        CmBulkAssignResponseDto railResp = service.bulkAssignCalls(railReq);
        assertEquals(1, railResp.getSuccessCount());
        assertEquals(1, railPendingCalls.size());
        assertEquals(0, railActiveCalls.size());
    }

    @Test
    void availableIesEnforcesCallRioForMultiRioAdminAndOwnRioForPureCm() {
        UserMaster erIe = makeIe(1, "101", "ER IE", "IE", "ERC", "ERIO", 10298);
        UserMaster nrIe = makeIe(2, "102", "NR IE", "IE", "ERC", "NRIO", 11055);
        UserMaster srIe = makeIe(3, "103", "SR IE", "IE", "ERC", "SRIO", 10327);

        WorkflowTransition erCallWf = new WorkflowTransition();
        erCallWf.setRequestId("ER-26111101");
        erCallWf.setRio("ERIO");
        erCallWf.setAssignedToUser(1);

        CmCallAssignmentServiceImpl service = new CmCallAssignmentServiceImpl(
                proxy(UserMasterRepository.class, (p, m, a) -> {
                    if ("findAllUsersOptimized".equals(m.getName())) return List.of(erIe, nrIe, srIe);
                    if ("findByUserId".equals(m.getName())) return Optional.ofNullable(Map.of(1, erIe, 2, nrIe, 3, srIe).get(a[0]));
                    return List.of();
                }),
                proxy(UserRoleMasterRepository.class, (p, m, a) -> List.of()),
                proxy(IeProfileRepository.class, (p, m, a) -> List.of()),
                proxy(RioUserRepository.class, (p, m, a) -> List.of()),
                proxy(WorkflowService.class, (p, m, a) -> null),
                proxy(WorkflowTransitionRepository.class, (p, m, a) -> {
                    if ("findFirstByRequestIdAndRioIsNotNullOrderByWorkflowTransitionIdDesc".equals(m.getName())
                            && "ER-26111101".equals(a[0])) {
                        return erCallWf;
                    }
                    return null;
                }),
                proxy(InspectionCallRepository.class, (p, m, a) -> null),
                proxy(SleeperWorkflowService.class, (p, m, a) -> null),
                proxy(SleeperWorkflowRepository.class, (p, m, a) -> List.of()),
                proxy(RailWorkflowService.class, (p, m, a) -> null),
                proxy(RailWorkflowTransactionRepository.class, (p, m, a) -> List.of()),
                proxy(RailInspectionCallRepository.class, (p, m, a) -> Optional.empty()),
                noopTxManager()
        );

        // Multi-RIO manager (profile NRIO) inspecting an ERIO call gets strictly ERIO IEs
        UserMaster adminCm = makeIe(927, "K1234", "Makam Jaya Kishore", "Admin, Control Manager, SBU Head", null, "NRIO", null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(adminCm, null, adminCm.getAuthorities()));

        List<CmAvailableIeDto> byExplicitRio = service.getAvailableIes("ERC", "Final", "ERIO", false, null);
        assertEquals(1, byExplicitRio.size());
        assertEquals("101", byExplicitRio.get(0).getEmployeeCode());

        List<CmAvailableIeDto> byCallLookup = service.getAvailableIes("ERC", "Final", null, false, List.of("ER-26111101"));
        assertEquals(1, byCallLookup.size());
        assertEquals("101", byCallLookup.get(0).getEmployeeCode());

        // Pure CM (SRIO) gets strictly SRIO IEs even without explicit rio param
        UserMaster pureCm = makeIe(1535, "10327", "K S Pandian", "Control Manager", null, "SRIO", null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(pureCm, null, pureCm.getAuthorities()));

        List<CmAvailableIeDto> pureCmIes = service.getAvailableIes("ERC", "Final", null, false, null);
        assertEquals(1, pureCmIes.size());
        assertEquals("103", pureCmIes.get(0).getEmployeeCode());
    }

    @Test
    void railpadProcessCallsWithRpOrRppPrefixRequireRailProcessIe() {
        authenticateAs(500, "Controlling Manager");
        UserMaster railMain = makeIe(40, "4001", "Rail Main", "Rail Main IE", "Rail Pad", "WRIO", 500);
        UserMaster railProc = makeIe(41, "4002", "Rail Proc", "Rail Process IE", "Rail Pad", "WRIO", 500);

        RailWorkflowTransaction rpTx = new RailWorkflowTransaction();
        rpTx.setRequestId("RP-261101");
        rpTx.setAction("VERIFY");
        rpTx.setStatus("PENDING");
        rpTx.setPlantId(":PLT-R1");
        rpTx.setAssignedToUser(null);

        List<RailpadRemapSubmitDto> railActiveCalls = new ArrayList<>();
        CmCallAssignmentServiceImpl service = new CmCallAssignmentServiceImpl(
                proxy(UserMasterRepository.class, (p, m, a) -> {
                    if ("findByUserId".equals(m.getName())) {
                        return Optional.ofNullable(Map.of(40, railMain, 41, railProc).get(a[0]));
                    }
                    return List.of();
                }),
                proxy(UserRoleMasterRepository.class, (p, m, a) -> List.of()),
                proxy(IeProfileRepository.class, (p, m, a) -> List.of()),
                proxy(RioUserRepository.class, (p, m, a) -> List.of()),
                proxy(WorkflowService.class, (p, m, a) -> null),
                proxy(WorkflowTransitionRepository.class, (p, m, a) -> null),
                proxy(InspectionCallRepository.class, (p, m, a) -> null),
                proxy(SleeperWorkflowService.class, (p, m, a) -> null),
                proxy(SleeperWorkflowRepository.class, (p, m, a) -> List.of()),
                proxy(RailWorkflowService.class, (p, m, a) -> {
                    if ("submitRailpadRemap".equals(m.getName())) railActiveCalls.add((RailpadRemapSubmitDto) a[0]);
                    return null;
                }),
                proxy(RailWorkflowTransactionRepository.class, (p, m, a) -> {
                    if ("findByRequestIdOrderByWorkflowTransitionIdDesc".equals(m.getName()) && "RP-261101".equals(a[0])) {
                        return List.of(rpTx);
                    }
                    return List.of();
                }),
                proxy(RailInspectionCallRepository.class, (p, m, a) -> Optional.empty()),
                noopTxManager()
        );

        // Rail Main IE must be rejected for RP- Process call
        CmBulkAssignRequestDto wrongReq = new CmBulkAssignRequestDto();
        wrongReq.setCallNumbers(List.of("RP-261101"));
        wrongReq.setTargetUserId(40);
        CmBulkAssignResponseDto wrongResp = service.bulkAssignCalls(wrongReq);
        assertEquals(0, wrongResp.getSuccessCount());
        assertEquals(1, wrongResp.getFailureCount());

        // Rail Process IE succeeds for RP- Process call
        CmBulkAssignRequestDto okReq = new CmBulkAssignRequestDto();
        okReq.setCallNumbers(List.of("RP-261101"));
        okReq.setTargetUserId(41);
        CmBulkAssignResponseDto okResp = service.bulkAssignCalls(okReq);
        assertEquals(1, okResp.getSuccessCount());
        assertEquals(1, railActiveCalls.size());
    }

    @Test
    void rejectsCrossRioAssignmentAndMixedRioCallLookupsAndAcceptsMultiRoleUsers() {
        authenticateAs(927, "Admin, Control Manager, SBU Head");
        UserMaster erIe = makeIe(1, "101", "ER IE", "IE", "ERC", "ERIO", 10298);
        UserMaster srMultiRoleIe = makeIe(2, "9134", "ADI RAMAKRISHNA REDDY", "IE,Rail Main IE", null, "SRIO", 10327);

        WorkflowTransition erWf = new WorkflowTransition();
        erWf.setRequestId("ER-26111101");
        erWf.setRio("ERIO");
        erWf.setStatus("INITIATE_INSPECTION");
        erWf.setAssignedToUser(1);

        WorkflowTransition srWf = new WorkflowTransition();
        srWf.setRequestId("EF-26111102");
        srWf.setRio("SRIO");
        srWf.setStatus("INITIATE_INSPECTION");
        srWf.setAssignedToUser(2);

        List<RemapSubmitDto> remaps = new ArrayList<>();
        CmCallAssignmentServiceImpl service = new CmCallAssignmentServiceImpl(
                proxy(UserMasterRepository.class, (p, m, a) -> {
                    if ("findAllUsersOptimized".equals(m.getName())) return List.of(erIe, srMultiRoleIe);
                    if ("findByUserId".equals(m.getName())) return Optional.ofNullable(Map.of(1, erIe, 2, srMultiRoleIe).get(a[0]));
                    return List.of();
                }),
                proxy(UserRoleMasterRepository.class, (p, m, a) -> List.of()),
                proxy(IeProfileRepository.class, (p, m, a) -> List.of()),
                proxy(RioUserRepository.class, (p, m, a) -> List.of()),
                proxy(WorkflowService.class, (p, m, a) -> {
                    if ("submitRemap".equals(m.getName())) remaps.add((RemapSubmitDto) a[0]);
                    return null;
                }),
                proxy(WorkflowTransitionRepository.class, (p, m, a) -> {
                    String mName = m.getName();
                    if ("findFirstByRequestIdAndRioIsNotNullOrderByWorkflowTransitionIdDesc".equals(mName)
                            || "findTopByRequestIdOrderByWorkflowTransitionIdDesc".equals(mName)) {
                        if ("ER-26111101".equals(a[0])) return erWf;
                        if ("EF-26111102".equals(a[0])) return srWf;
                    }
                    return null;
                }),
                proxy(InspectionCallRepository.class, (p, m, a) -> "findPoiByCallNo".equals(m.getName()) ? "POI-1" : null),
                proxy(SleeperWorkflowService.class, (p, m, a) -> null),
                proxy(SleeperWorkflowRepository.class, (p, m, a) -> List.of()),
                proxy(RailWorkflowService.class, (p, m, a) -> null),
                proxy(RailWorkflowTransactionRepository.class, (p, m, a) -> List.of()),
                proxy(RailInspectionCallRepository.class, (p, m, a) -> Optional.empty()),
                noopTxManager()
        );

        // Multi-role SRIO user appears in SRIO ERC Main IE list, NOT in ERIO
        List<CmAvailableIeDto> srioErcIes = service.getAvailableIes("ERC", "Final", "SRIO", false, null);
        assertEquals(1, srioErcIes.size());
        assertEquals("9134", srioErcIes.get(0).getEmployeeCode());

        List<CmAvailableIeDto> erioErcIes = service.getAvailableIes("ERC", "Final", "ERIO", false, null);
        assertEquals(1, erioErcIes.size());
        assertEquals("101", erioErcIes.get(0).getEmployeeCode());

        // Mixed-RIO callNumbers lookup throws instead of silently picking a different RIO
        assertThrows(IllegalArgumentException.class,
                () -> service.getAvailableIes("ERC", "Final", null, false, List.of("ER-26111101", "EF-26111102")));

        // Cross-RIO bulk assignment (assigning SRIO IE to ERIO call) is rejected
        CmBulkAssignRequestDto crossRioReq = new CmBulkAssignRequestDto();
        crossRioReq.setCallNumbers(List.of("ER-26111101"));
        crossRioReq.setTargetUserId(2);
        CmBulkAssignResponseDto crossResp = service.bulkAssignCalls(crossRioReq);
        assertEquals(0, crossResp.getSuccessCount());
        assertEquals(1, crossResp.getFailureCount());
        assertTrue(crossResp.getResults().get(0).getMessage().contains("ERIO"));
        assertTrue(crossResp.getResults().get(0).getMessage().contains("SRIO"));
        assertEquals(0, remaps.size());
    }

    @Test
    void rioHelpDeskCallerCanBulkAssignWithinOwnRioButNotAcrossRio() {
        UserMaster caller = new UserMaster();
        caller.setUserId(1024);
        caller.setEmployeeCode("1024");
        caller.setRoleName("RIO Help Desk");
        caller.setRio("WRIO");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(caller, null, caller.getAuthorities()));

        UserMaster wrIe = makeIe(11, "201", "WR IE", "IE", "ERC", "WRIO", 500);
        UserMaster nrIe = makeIe(12, "202", "NR IE", "IE", "ERC", "NRIO", 501);

        WorkflowTransition wrCall = new WorkflowTransition();
        wrCall.setRequestId("ER-26111001");
        wrCall.setRio("WRIO");
        wrCall.setStatus("INITIATE_INSPECTION");
        wrCall.setAssignedToUser(10);

        List<RemapSubmitDto> remaps = new ArrayList<>();
        CmCallAssignmentServiceImpl service = new CmCallAssignmentServiceImpl(
                proxy(UserMasterRepository.class, (p, m, a) -> {
                    if ("findAllUsersOptimized".equals(m.getName())) return List.of(wrIe, nrIe);
                    if ("findByUserId".equals(m.getName())) return Optional.ofNullable(Map.of(11, wrIe, 12, nrIe).get(a[0]));
                    return List.of();
                }),
                proxy(UserRoleMasterRepository.class, (p, m, a) -> List.of()),
                proxy(IeProfileRepository.class, (p, m, a) -> List.of()),
                proxy(RioUserRepository.class, (p, m, a) -> List.of()),
                proxy(WorkflowService.class, (p, m, a) -> {
                    if ("submitRemap".equals(m.getName())) remaps.add((RemapSubmitDto) a[0]);
                    return null;
                }),
                proxy(WorkflowTransitionRepository.class, (p, m, a) -> {
                    if ("findFirstByRequestIdAndRioIsNotNullOrderByWorkflowTransitionIdDesc".equals(m.getName())
                            || "findTopByRequestIdOrderByWorkflowTransitionIdDesc".equals(m.getName())) {
                        return "ER-26111001".equals(a[0]) ? wrCall : null;
                    }
                    return null;
                }),
                proxy(InspectionCallRepository.class, (p, m, a) -> "findPoiByCallNo".equals(m.getName()) ? "POI-9" : null),
                proxy(SleeperWorkflowService.class, (p, m, a) -> null),
                proxy(SleeperWorkflowRepository.class, (p, m, a) -> List.of()),
                proxy(RailWorkflowService.class, (p, m, a) -> null),
                proxy(RailWorkflowTransactionRepository.class, (p, m, a) -> List.of()),
                proxy(RailInspectionCallRepository.class, (p, m, a) -> Optional.empty()),
                noopTxManager()
        );

        List<CmAvailableIeDto> available = service.getAvailableIes("ERC", "Raw Material", null, false, null);
        assertEquals(1, available.size());
        assertEquals("201", available.get(0).getEmployeeCode());

        CmBulkAssignRequestDto validReq = new CmBulkAssignRequestDto();
        validReq.setCallNumbers(List.of("ER-26111001"));
        validReq.setTargetUserId(11);
        CmBulkAssignResponseDto resp = service.bulkAssignCalls(validReq);
        assertEquals(1, resp.getSuccessCount());
        assertEquals(1, remaps.size());

        CmBulkAssignRequestDto crossRioReq = new CmBulkAssignRequestDto();
        crossRioReq.setCallNumbers(List.of("ER-26111001"));
        crossRioReq.setTargetUserId(12);
        assertThrows(IllegalArgumentException.class, () -> service.bulkAssignCalls(crossRioReq));
    }
}
