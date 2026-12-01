package com.sarthi.service;

import com.sarthi.SRailPad.entity.RailWorkflowTransaction;
import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCallRepository;
import com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall;
import com.sarthi.Sleeper.entity.SleeperWorkflowTransaction;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperInspectionCallRepository;
import com.sarthi.dto.CallIeStatusSnapshotDto;
import com.sarthi.dto.reports.InspectionCallsReportDto;
import com.sarthi.entity.IeControllingManager;
import com.sarthi.entity.UserMaster;
import com.sarthi.entity.WorkflowTransition;
import com.sarthi.entity.rawmaterial.InspectionCall;
import com.sarthi.repository.RioUserRepository;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.repository.UserRoleMasterRepository;
import com.sarthi.repository.ieControllingManagerRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Proxy;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link CallIeStatusSnapshotService} and batch enrichment in {@link CmCallDocumentService}.
 * Uses lightweight dynamic proxies and an in-memory JdbcTemplate double (no DB/ByteBuddy required).
 */
class CallIeStatusSnapshotServiceTest {

    // -------------------------------------------------------------------------
    // In-memory test harness
    // -------------------------------------------------------------------------

    private static final class TestHarness {
        final Map<Integer, UserMaster> usersById = new HashMap<>();
        final Map<Integer, List<String>> rolesByUserId = new HashMap<>();
        final Map<String, String> ieProfileRioByEmp = new HashMap<>();
        final Map<String, IeControllingManager> legacyCmByIeEmp = new HashMap<>();

        final Map<String, InspectionCall> ercCallsByNo = new HashMap<>();
        final Map<String, SleeperInspectionCall> sleeperCallsByNo = new HashMap<>();
        final Map<String, RailInspectionCall> railCallsByNo = new HashMap<>();

        final Map<String, Integer> latestAssignedIeByCall = new HashMap<>();
        final Map<String, String> latestWorkflowRioByCall = new HashMap<>();
        final Map<String, String> ercPoiRioByPoi = new HashMap<>();
        final Map<String, String> sleeperPlantRioById = new HashMap<>();
        final Map<String, String> railPlantRioById = new HashMap<>();

        final List<CallIeStatusSnapshotDto> snapshotStore = new ArrayList<>();
        final AtomicLong seq = new AtomicLong(1L);

        final InMemoryJdbcTemplate jdbcTemplate = new InMemoryJdbcTemplate();
        final CallIeStatusSnapshotService service;

        TestHarness() {
            UserMasterRepository userRepo = proxy(UserMasterRepository.class, (p, m, a) -> {
                switch (m.getName()) {
                    case "findByUserId":
                        return Optional.ofNullable(usersById.get((Integer) a[0]));
                    case "findFirstByEmployeeCode": {
                        String code = (String) a[0];
                        return usersById.values().stream()
                                .filter(u -> code != null && code.equals(u.getEmployeeCode()))
                                .findFirst();
                    }
                    case "findFirstByUserName": {
                        String un = (String) a[0];
                        return usersById.values().stream()
                                .filter(u -> un != null && un.equals(u.getUsername()))
                                .findFirst();
                    }
                    default:
                        return null;
                }
            });

            UserRoleMasterRepository roleRepo = proxy(UserRoleMasterRepository.class, (p, m, a) -> {
                if ("findUserRolesByUserIds".equals(m.getName())) {
                    @SuppressWarnings("unchecked")
                    List<Integer> ids = (List<Integer>) a[0];
                    List<Object[]> rows = new ArrayList<>();
                    for (Integer id : ids) {
                        for (String role : rolesByUserId.getOrDefault(id, Collections.emptyList())) {
                            rows.add(new Object[]{id, role});
                        }
                    }
                    return rows;
                }
                return Collections.emptyList();
            });

            RioUserRepository rioUserRepo = proxy(RioUserRepository.class, (p, m, a) -> Optional.empty());

            ieControllingManagerRepository legacyCmRepo = proxy(ieControllingManagerRepository.class, (p, m, a) -> {
                if ("findByIeEmployeeCode".equals(m.getName())) {
                    return Optional.ofNullable(legacyCmByIeEmp.get((String) a[0]));
                }
                return Optional.empty();
            });

            InspectionCallRepository icRepo = proxy(InspectionCallRepository.class, (p, m, a) -> {
                if ("findByIcNumber".equals(m.getName())) {
                    return Optional.ofNullable(ercCallsByNo.get((String) a[0]));
                }
                return Optional.empty();
            });

            SleeperInspectionCallRepository sleeperRepo = proxy(SleeperInspectionCallRepository.class, (p, m, a) -> {
                if ("findByCallNo".equals(m.getName())) {
                    return Optional.ofNullable(sleeperCallsByNo.get((String) a[0]));
                }
                return Optional.empty();
            });

            RailInspectionCallRepository railRepo = proxy(RailInspectionCallRepository.class, (p, m, a) -> {
                if ("findByCallNo".equals(m.getName())) {
                    return Optional.ofNullable(railCallsByNo.get((String) a[0]));
                }
                return Optional.empty();
            });

            service = new CallIeStatusSnapshotService(
                    jdbcTemplate,
                    userRepo,
                    roleRepo,
                    rioUserRepo,
                    legacyCmRepo,
                    icRepo,
                    sleeperRepo,
                    railRepo);
            service.ensureTableExists();
        }

        UserMaster addUser(Integer id, String empCode, String fullName, String roleName, String rio, Integer cmId) {
            UserMaster u = new UserMaster();
            u.setUserId(id);
            u.setEmployeeCode(empCode);
            u.setUserName(empCode);
            u.setFullName(fullName);
            u.setRoleName(roleName);
            u.setDesignation("IE");
            u.setProductType("ERC");
            u.setRio(rio);
            u.setControllingManagerId(cmId);
            usersById.put(id, u);
            return u;
        }

        private class InMemoryJdbcTemplate extends JdbcTemplate {
            boolean ddlExecuted = false;

            @Override
            public void execute(String sql) throws DataAccessException {
                ddlExecuted = true;
            }

            @Override
            public int update(String sql, Object... args) throws DataAccessException {
                if (sql.startsWith("INSERT INTO call_ie_status_snapshot")) {
                    CallIeStatusSnapshotDto s = CallIeStatusSnapshotDto.builder()
                            .id(seq.getAndIncrement())
                            .product((String) args[0])
                            .stage((String) args[1])
                            .callNo((String) args[2])
                            .callRecordId((Long) args[3])
                            .poNo((String) args[4])
                            .workflowTransitionId((Integer) args[5])
                            .eventType((String) args[6])
                            .eventAction((String) args[7])
                            .eventStatus((String) args[8])
                            .eventDate(((Date) args[9]).toLocalDate())
                            .capturedAt(((Timestamp) args[10]).toLocalDateTime())
                            .source((String) args[11])
                            .callRio((String) args[12])
                            .callRioRaw((String) args[13])
                            .ieUserId((Integer) args[14])
                            .ieEmployeeCode((String) args[15])
                            .ieUsername((String) args[16])
                            .ieName((String) args[17])
                            .ieDisplayName((String) args[18])
                            .ieDesignation((String) args[19])
                            .ieRio((String) args[20])
                            .ieRioRaw((String) args[21])
                            .ieRole((String) args[22])
                            .ieProductType((String) args[23])
                            .cmUserId((Integer) args[24])
                            .cmEmployeeCode((String) args[25])
                            .cmName((String) args[26])
                            .cmDisplayName((String) args[27])
                            .cmRio((String) args[28])
                            .actionByUserId((Integer) args[29])
                            .remarks((String) args[30])
                            .build();
                    snapshotStore.add(s);
                    return 1;
                }
                if (sql.startsWith("UPDATE call_ie_status_snapshot SET")) {
                    Long id = (Long) args[27];
                    for (CallIeStatusSnapshotDto s : snapshotStore) {
                        if (id.equals(s.getId())) {
                            if (args[0] != null) s.setStage((String) args[0]);
                            if (args[1] != null) s.setCallRecordId((Long) args[1]);
                            if (args[2] != null) s.setPoNo((String) args[2]);
                            if (args[3] != null) s.setWorkflowTransitionId((Integer) args[3]);
                            if (args[4] != null) s.setEventAction((String) args[4]);
                            if (args[5] != null) s.setEventStatus((String) args[5]);
                            if (args[6] != null) s.setSource((String) args[6]);
                            if (args[7] != null) s.setCallRio((String) args[7]);
                            if (args[8] != null) s.setCallRioRaw((String) args[8]);
                            if (args[9] != null) s.setIeUserId((Integer) args[9]);
                            if (args[10] != null) s.setIeEmployeeCode((String) args[10]);
                            if (args[11] != null) s.setIeUsername((String) args[11]);
                            if (args[12] != null) s.setIeName((String) args[12]);
                            if (args[13] != null) s.setIeDisplayName((String) args[13]);
                            if (args[14] != null) s.setIeDesignation((String) args[14]);
                            if (args[15] != null) s.setIeRio((String) args[15]);
                            if (args[16] != null) s.setIeRioRaw((String) args[16]);
                            if (args[17] != null) s.setIeRole((String) args[17]);
                            if (args[18] != null) s.setIeProductType((String) args[18]);
                            if (args[19] != null) s.setCmUserId((Integer) args[19]);
                            if (args[20] != null) s.setCmEmployeeCode((String) args[20]);
                            if (args[21] != null) s.setCmName((String) args[21]);
                            if (args[22] != null) s.setCmDisplayName((String) args[22]);
                            if (args[23] != null) s.setCmRio((String) args[23]);
                            if (args[24] != null) s.setActionByUserId((Integer) args[24]);
                            if (args[25] != null) s.setRemarks((String) args[25]);
                            s.setCapturedAt(((Timestamp) args[26]).toLocalDateTime());
                            return 1;
                        }
                    }
                    return 0;
                }
                return 0;
            }

            @Override
            public void query(String sql, org.springframework.jdbc.core.RowCallbackHandler rch) throws DataAccessException {
                // no-op for non-snapshot metadata lookups in unit tests
            }

            @Override
            public void query(String sql, org.springframework.jdbc.core.RowCallbackHandler rch, Object... args) throws DataAccessException {
                // no-op for non-snapshot metadata lookups in unit tests
            }

            @Override
            public <T> List<T> query(String sql, RowMapper<T> rowMapper, Object... args) throws DataAccessException {
                try {
                    if (sql.contains("FROM ie_profile")) {
                        String rio = ieProfileRioByEmp.get((String) args[0]);
                        return rio == null ? Collections.emptyList()
                                : Collections.singletonList(rowMapper.mapRow(singleColRs("rio", rio), 0));
                    }
                    if (sql.contains("FROM WORKFLOW_TRANSITION WHERE request_id = ? AND (assigned_to_user")
                            || sql.contains("FROM sleeper_workflow_transaction WHERE request_id = ? AND assigned_to_user")
                            || sql.contains("FROM rail_workflow_transaction WHERE request_id = ? AND assigned_to_user")) {
                        Integer ie = latestAssignedIeByCall.get((String) args[0]);
                        return ie == null ? Collections.emptyList()
                                : Collections.singletonList(rowMapper.mapRow(singleColRs("col", ie), 0));
                    }
                    if (sql.contains("SELECT rio FROM WORKFLOW_TRANSITION")
                            || sql.contains("SELECT rio FROM sleeper_workflow_transaction")
                            || sql.contains("SELECT rio FROM rail_workflow_transaction")) {
                        String rio = latestWorkflowRioByCall.get((String) args[0]);
                        return rio == null ? Collections.emptyList()
                                : Collections.singletonList(rowMapper.mapRow(singleColRs("rio", rio), 0));
                    }
                    if (sql.contains("FROM pincode_poi_mapping")) {
                        String rio = ercPoiRioByPoi.get((String) args[0]);
                        return rio == null ? Collections.emptyList()
                                : Collections.singletonList(rowMapper.mapRow(singleColRs("rio", rio), 0));
                    }
                    if (sql.contains("FROM vendor_plant")) {
                        String rio = sleeperPlantRioById.get((String) args[0]);
                        return rio == null ? Collections.emptyList()
                                : Collections.singletonList(rowMapper.mapRow(singleColRs("rio", rio), 0));
                    }
                    if (sql.contains("FROM rail_vendor_plant")) {
                        String rio = railPlantRioById.get((String) args[0]);
                        return rio == null ? Collections.emptyList()
                                : Collections.singletonList(rowMapper.mapRow(singleColRs("rio", rio), 0));
                    }
                    if (sql.startsWith("SELECT id FROM call_ie_status_snapshot WHERE product = ? AND workflow_transition_id = ?")) {
                        String prod = (String) args[0];
                        Integer wfId = (Integer) args[1];
                        List<T> res = new ArrayList<>();
                        for (CallIeStatusSnapshotDto d : snapshotStore) {
                            if (prod.equals(d.getProduct()) && wfId.equals(d.getWorkflowTransitionId())) {
                                res.add(rowMapper.mapRow(singleColRs("id", d.getId()), 0));
                                break;
                            }
                        }
                        return res;
                    }
                    if (sql.contains("FROM call_ie_status_snapshot ")) {
                        List<CallIeStatusSnapshotDto> matched = filterSnapshotStore(sql, args);
                        List<T> mapped = new ArrayList<>();
                        for (int i = 0; i < matched.size(); i++) {
                            mapped.add(rowMapper.mapRow(snapshotRs(matched.get(i)), i));
                        }
                        return mapped;
                    }
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return Collections.emptyList();
            }

            private List<CallIeStatusSnapshotDto> filterSnapshotStore(String sql, Object... args) {
                List<CallIeStatusSnapshotDto> list = new ArrayList<>(snapshotStore);
                list.sort(Comparator
                        .comparing(CallIeStatusSnapshotDto::getCapturedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(CallIeStatusSnapshotDto::getId, Comparator.nullsLast(Comparator.naturalOrder()))
                        .reversed());

                if (sql.contains("WHERE TRIM(call_no) = ?")) {
                    String cn = ((String) args[0]).trim();
                    return list.stream().filter(d -> cn.equals(d.getCallNo().trim())).collect(Collectors.toList());
                }
                if (sql.contains("WHERE product = ? AND TRIM(call_no) = ?")) {
                    String prod = (String) args[0];
                    String cn = ((String) args[1]).trim();
                    return list.stream()
                            .filter(d -> prod.equals(d.getProduct()) && cn.equals(d.getCallNo().trim()))
                            .limit(1)
                            .collect(Collectors.toList());
                }
                if (sql.contains("WHERE TRIM(call_no) IN (")) {
                    List<String> keys = Arrays.stream(args).map(String::valueOf).collect(Collectors.toList());
                    return list.stream().filter(d -> keys.contains(d.getCallNo().trim())).collect(Collectors.toList());
                }
                // Search query path
                int idx = 0;
                String prodFilter = null, eventFilter = null, callRioFilter = null, ieRioFilter = null;
                LocalDate fromDate = null, toDate = null;
                Integer ieIdFilter = null, cmIdFilter = null;
                if (sql.contains("AND UPPER(product) = ?")) prodFilter = (String) args[idx++];
                if (sql.contains("AND UPPER(event_type) = ?")) eventFilter = (String) args[idx++];
                if (sql.contains("AND event_date >= ?")) fromDate = ((Date) args[idx++]).toLocalDate();
                if (sql.contains("AND event_date <= ?")) toDate = ((Date) args[idx++]).toLocalDate();
                if (sql.contains("AND UPPER(call_rio) = ?")) callRioFilter = (String) args[idx++];
                if (sql.contains("AND UPPER(ie_rio) = ?")) ieRioFilter = (String) args[idx++];
                if (sql.contains("AND ie_user_id = ?")) ieIdFilter = (Integer) args[idx++];
                if (sql.contains("AND cm_user_id = ?")) cmIdFilter = (Integer) args[idx++];
                int limit = (Integer) args[idx];

                final String pf = prodFilter, ef = eventFilter, crf = callRioFilter, irf = ieRioFilter;
                final LocalDate fd = fromDate, td = toDate;
                final Integer iif = ieIdFilter, cif = cmIdFilter;

                return list.stream()
                        .filter(d -> pf == null || pf.equalsIgnoreCase(d.getProduct()))
                        .filter(d -> ef == null || ef.equalsIgnoreCase(d.getEventType()))
                        .filter(d -> fd == null || (d.getEventDate() != null && !d.getEventDate().isBefore(fd)))
                        .filter(d -> td == null || (d.getEventDate() != null && !d.getEventDate().isAfter(td)))
                        .filter(d -> crf == null || crf.equalsIgnoreCase(d.getCallRio()))
                        .filter(d -> irf == null || irf.equalsIgnoreCase(d.getIeRio()))
                        .filter(d -> iif == null || iif.equals(d.getIeUserId()))
                        .filter(d -> cif == null || cif.equals(d.getCmUserId()))
                        .limit(limit)
                        .collect(Collectors.toList());
            }
        }
    }

    // -------------------------------------------------------------------------
    // Tests
    // -------------------------------------------------------------------------

    @Test
    void capturesErcFinishSnapshotWithCallRegionIeRioRoleAndCm_andRemainsImmutableAfterUserChanges() {
        TestHarness h = new TestHarness();
        assertTrue(h.jdbcTemplate.ddlExecuted);

        h.addUser(201, "10298", "Sanjeet Kumar Singh", "Control Manager", "NRIO", null);
        UserMaster ie = h.addUser(101, "10723", "Brijveer Singh", "IE", "North", 201);
        h.rolesByUserId.put(101, Collections.singletonList("ERC Main IE"));

        InspectionCall call = new InspectionCall();
        call.setId(55L);
        call.setIcNumber("EF-26110604");
        call.setPoNo("PO-9988/NR/001");
        call.setTypeOfCall("Final");
        call.setPlaceOfInspection("POI-101");
        h.ercCallsByNo.put("EF-26110604", call);

        WorkflowTransition tx = new WorkflowTransition();
        tx.setWorkflowTransitionId(501);
        tx.setRequestId("EF-26110604");
        tx.setAction("INSPECTION_COMPLETE_CONFIRM");
        tx.setStatus("INSPECTION_COMPLETE_CONFIRM");
        tx.setJobStatus("WORKFLOW_COMPLETED");
        tx.setAssignedToUser(101);
        tx.setModifiedBy(101);
        tx.setRio("North");
        tx.setCreatedDate(dt(2026, 11, 27, 15, 30));

        h.service.captureFromErcTransition(tx);

        // Now mutate live UserMaster / Role records after completion day
        ie.setRio("South");
        ie.setControllingManagerId(999);
        h.rolesByUserId.put(101, Collections.singletonList("Sleeper Process IE"));
        h.addUser(999, "99999", "Changed CM Later", "Control Manager", "SRIO", null);

        List<CallIeStatusSnapshotDto> history = h.service.getSnapshotsByCallNo("EF-26110604");
        assertEquals(1, history.size());
        CallIeStatusSnapshotDto snap = history.get(0);
        assertEquals("ERC", snap.getProduct());
        assertEquals("Final", snap.getStage());
        assertEquals("EF-26110604", snap.getCallNo());
        assertEquals(55L, snap.getCallRecordId());
        assertEquals("PO-9988/NR/001", snap.getPoNo());
        assertEquals(501, snap.getWorkflowTransitionId());
        assertEquals("FINISHED", snap.getEventType());
        assertEquals(LocalDate.of(2026, 11, 27), snap.getEventDate());
        assertEquals("NRIO", snap.getCallRio());
        assertEquals("North", snap.getCallRioRaw());
        assertEquals(101, snap.getIeUserId());
        assertEquals("10723", snap.getIeEmployeeCode());
        assertEquals("10723 - Brijveer Singh", snap.getIeDisplayName());
        assertEquals("NRIO", snap.getIeRio());
        assertEquals("North", snap.getIeRioRaw());
        assertEquals("ERC Main IE", snap.getIeRole());
        assertEquals(201, snap.getCmUserId());
        assertEquals("10298", snap.getCmEmployeeCode());
        assertEquals("10298 - Sanjeet Kumar Singh", snap.getCmDisplayName());
        assertEquals("NRIO", snap.getCmRio());
    }

    @Test
    void preservesChronologicalPauseThenReassignThenFinishHistory() {
        TestHarness h = new TestHarness();

        h.addUser(201, "10298", "CM One", "Control Manager", "NRIO", null);
        h.addUser(202, "10400", "CM Two", "Control Manager", "ERIO", null);
        h.addUser(101, "10723", "IE One", "ERC Process IE", "NRIO", 201);
        h.addUser(102, "11469", "IE Two", "ERC Process IE", "ERIO", 202);
        h.rolesByUserId.put(101, Collections.singletonList("ERC Process IE"));
        h.rolesByUserId.put(102, Arrays.asList("IE", "ERC Process IE"));

        InspectionCall call = new InspectionCall();
        call.setId(77L);
        call.setIcNumber("EP-26110010");
        call.setTypeOfCall("Process");
        h.ercCallsByNo.put("EP-26110010", call);

        WorkflowTransition day1Pause = new WorkflowTransition();
        day1Pause.setWorkflowTransitionId(601);
        day1Pause.setRequestId("EP-26110010");
        day1Pause.setAction("PAUSE_INSPECTION_RESUME_NEXT_DAY");
        day1Pause.setStatus("PAUSE_INSPECTION_RESUME_NEXT_DAY");
        day1Pause.setJobStatus("PAUSED");
        day1Pause.setProcessIeUserId(101);
        day1Pause.setAssignedToUser(101);
        day1Pause.setRio("NRIO");
        day1Pause.setCreatedDate(dt(2026, 11, 25, 16, 0));

        WorkflowTransition day2Pause = new WorkflowTransition();
        day2Pause.setWorkflowTransitionId(602);
        day2Pause.setRequestId("EP-26110010");
        day2Pause.setAction("PAUSE_INSPECTION_RESUME_NEXT_DAY");
        day2Pause.setStatus("PAUSE_INSPECTION_RESUME_NEXT_DAY");
        day2Pause.setJobStatus("PAUSED");
        day2Pause.setAssignedToUser(102);
        day2Pause.setRio("NRIO");
        day2Pause.setCreatedDate(dt(2026, 11, 26, 17, 0));

        WorkflowTransition day3Finish = new WorkflowTransition();
        day3Finish.setWorkflowTransitionId(603);
        day3Finish.setRequestId("EP-26110010");
        day3Finish.setAction("SUBMIT_INSPECTION_RESULTS");
        day3Finish.setStatus("INSPECTION_COMPLETE_CONFIRM");
        day3Finish.setJobStatus("WORKFLOW_COMPLETED");
        day3Finish.setAssignedToUser(102);
        day3Finish.setRio("NRIO");
        day3Finish.setCreatedDate(dt(2026, 11, 27, 12, 0));

        h.service.captureFromErcTransition(day1Pause);
        h.service.captureFromErcTransition(day2Pause);
        h.service.captureFromErcTransition(day3Finish);

        List<CallIeStatusSnapshotDto> history = h.service.getSnapshotsByCallNo("EP-26110010");
        assertEquals(3, history.size());

        // Newest first
        assertEquals("FINISHED", history.get(0).getEventType());
        assertEquals("11469 - IE Two", history.get(0).getIeDisplayName());
        assertEquals("IE, ERC Process IE", history.get(0).getIeRole());
        assertEquals("ERIO", history.get(0).getIeRio());
        assertEquals("10400 - CM Two", history.get(0).getCmDisplayName());

        assertEquals("PAUSED", history.get(1).getEventType());
        assertEquals(LocalDate.of(2026, 11, 26), history.get(1).getEventDate());
        assertEquals("11469 - IE Two", history.get(1).getIeDisplayName());

        assertEquals("PAUSED", history.get(2).getEventType());
        assertEquals(LocalDate.of(2026, 11, 25), history.get(2).getEventDate());
        assertEquals("10723 - IE One", history.get(2).getIeDisplayName());
        assertEquals("ERC Process IE", history.get(2).getIeRole());
        assertEquals("10298 - CM One", history.get(2).getCmDisplayName());
    }

    @Test
    void capturesSleeperPauseAndFinish_andSkipsBatchDeclarationVerifyWorkflow1() {
        TestHarness h = new TestHarness();

        h.addUser(301, "10500", "Sleeper CM", "Control Manager", "WRIO", null);
        h.addUser(151, "10888", "Sleeper IE", "Sleeper Main IE", null, 301);
        h.ieProfileRioByEmp.put("10888", "West");
        h.rolesByUserId.put(151, Collections.singletonList("Sleeper Main IE"));

        SleeperInspectionCall sc = new SleeperInspectionCall();
        sc.setId(88L);
        sc.setCallNo("SF-26110022");
        sc.setPoNo("PO-SL-100");
        sc.setPlantId("PLANT-SL-01");
        h.sleeperCallsByNo.put("SF-26110022", sc);
        h.sleeperPlantRioById.put("PLANT-SL-01", "South");

        // WorkflowId=1 production batch VERIFY transition -> must be ignored
        SleeperWorkflowTransaction batchVerify = new SleeperWorkflowTransaction();
        batchVerify.setWorkflowTransitionId(701);
        batchVerify.setWorkflowId(1L);
        batchVerify.setRequestId("BATCH-99");
        batchVerify.setAction("VERIFY");
        batchVerify.setStatus("COMPLETED");
        h.service.captureFromSleeperTransition(batchVerify);
        assertEquals(0, h.snapshotStore.size());

        // WorkflowId=2 PAUSE -> captured, using vendor_plant fallback RIO ("South" -> "SRIO")
        SleeperWorkflowTransaction pauseTx = new SleeperWorkflowTransaction();
        pauseTx.setWorkflowTransitionId(702);
        pauseTx.setWorkflowId(2L);
        pauseTx.setRequestId("SF-26110022");
        pauseTx.setAction("PAUSE");
        pauseTx.setStatus("IN_PROGRESS");
        pauseTx.setJobStatus("PAUSED");
        pauseTx.setAssignedToUser(151L);
        pauseTx.setCreatedDate(LocalDateTime.of(2026, 11, 26, 18, 0));
        h.service.captureFromSleeperTransition(pauseTx);

        // WorkflowId=2 FINISH -> captured
        SleeperWorkflowTransaction finishTx = new SleeperWorkflowTransaction();
        finishTx.setWorkflowTransitionId(703);
        finishTx.setWorkflowId(2L);
        finishTx.setRequestId("SF-26110022");
        finishTx.setAction("FINISH");
        finishTx.setStatus("COMPLETED");
        finishTx.setJobStatus("COMPLETED");
        finishTx.setAssignedToUser(151L);
        finishTx.setCreatedDate(LocalDateTime.of(2026, 11, 27, 13, 0));
        h.service.captureFromSleeperTransition(finishTx);

        List<CallIeStatusSnapshotDto> snaps = h.service.getSnapshotsByCallNo("SF-26110022");
        assertEquals(2, snaps.size());
        assertEquals("SLEEPER", snaps.get(0).getProduct());
        assertEquals("FINISHED", snaps.get(0).getEventType());
        assertEquals("SRIO", snaps.get(0).getCallRio());
        assertEquals("WRIO", snaps.get(0).getIeRio());
        assertEquals("Sleeper Main IE", snaps.get(0).getIeRole());
        assertEquals("10500 - Sleeper CM", snaps.get(0).getCmDisplayName());
        assertEquals("PAUSED", snaps.get(1).getEventType());
    }

    @Test
    void capturesRailPadFinishWithLegacyCmFallbackAndMultiRole() {
        TestHarness h = new TestHarness();

        h.addUser(401, "10900", "Rail Legacy CM", "Control Manager", "CRIO", null);
        // IE has null controllingManagerId -> must fall back to ie_controlling_manager
        h.addUser(161, "11222", "Rail IE", "IE", "Central", null);
        h.rolesByUserId.put(161, Arrays.asList("IE", "Rail Process IE"));

        IeControllingManager mapping = new IeControllingManager();
        mapping.setIeEmployeeCode("11222");
        mapping.setCmUserId(401);
        h.legacyCmByIeEmp.put("11222", mapping);

        RailInspectionCall rc = new RailInspectionCall();
        rc.setId(99L);
        rc.setCallNo("RPP-26110055");
        rc.setPoNo("PO-RP-200");
        rc.setCallType("Process Inspection");
        rc.setPlantId("RP-PLANT-1");
        h.railCallsByNo.put("RPP-26110055", rc);
        h.railPlantRioById.put("RP-PLANT-1", "ERIO");

        // VERIFY transition on workflowId=2 must still be ignored
        RailWorkflowTransaction verifyTx = new RailWorkflowTransaction();
        verifyTx.setWorkflowTransitionId(801);
        verifyTx.setWorkflowId(2L);
        verifyTx.setRequestId("RPP-26110055");
        verifyTx.setAction("VERIFY_CALL");
        verifyTx.setStatus("VERIFIED");
        h.service.captureFromRailTransition(verifyTx);
        assertEquals(0, h.snapshotStore.size());

        RailWorkflowTransaction finishTx = new RailWorkflowTransaction();
        finishTx.setWorkflowTransitionId(802);
        finishTx.setWorkflowId(2L);
        finishTx.setRequestId("RPP-26110055");
        finishTx.setAction("FINISH");
        finishTx.setStatus("COMPLETED");
        finishTx.setJobStatus("COMPLETED");
        finishTx.setAssignedToUser(161L);
        finishTx.setCreatedDate(LocalDateTime.of(2026, 11, 27, 14, 15));
        h.service.captureFromRailTransition(finishTx);

        List<CallIeStatusSnapshotDto> snaps = h.service.getSnapshotsByCallNo("RPP-26110055");
        assertEquals(1, snaps.size());
        CallIeStatusSnapshotDto snap = snaps.get(0);
        assertEquals("RAILPAD", snap.getProduct());
        assertEquals("Process Inspection", snap.getStage());
        assertEquals("ERIO", snap.getCallRio());
        assertEquals("CRIO", snap.getIeRio());
        assertEquals("IE, Rail Process IE", snap.getIeRole());
        assertEquals(401, snap.getCmUserId());
        assertEquals("10900 - Rail Legacy CM", snap.getCmDisplayName());
        assertEquals("CRIO", snap.getCmRio());
    }

    @Test
    void deduplicatesRmServicePreSaveWithImmediateWorkflowTransition() {
        TestHarness h = new TestHarness();

        h.addUser(201, "10298", "RM CM", "Control Manager", "NRIO", null);
        h.addUser(101, "10723", "RM IE", "ERC Main IE", "NRIO", 201);
        h.rolesByUserId.put(101, Collections.singletonList("ERC Main IE"));

        InspectionCall call = new InspectionCall();
        call.setId(66L);
        call.setIcNumber("ER-26110088");
        call.setTypeOfCall("Raw Material");
        call.setPlaceOfInspection("POI-55");
        h.ercCallsByNo.put("ER-26110088", call);
        h.latestAssignedIeByCall.put("ER-26110088", 101);
        h.ercPoiRioByPoi.put("POI-55", "NRIO");

        // Step 1: Direct RM finish saves pre-transition snapshot (workflowTransitionId = null)
        h.service.captureFromErcInspectionService(
                "ER-26110088", "Raw Material", CallIeStatusSnapshotService.EVENT_FINISHED, "10723", "RM_INSPECTION", null);
        assertEquals(1, h.snapshotStore.size());
        assertNull(h.snapshotStore.get(0).getWorkflowTransitionId());

        // Step 2: Workflow transition arrives moments later on the same click -> consolidates onto same row
        WorkflowTransition finishTx = new WorkflowTransition();
        finishTx.setWorkflowTransitionId(901);
        finishTx.setRequestId("ER-26110088");
        finishTx.setAction("INSPECTION_COMPLETE_CONFIRM");
        finishTx.setStatus("INSPECTION_COMPLETE_CONFIRM");
        finishTx.setJobStatus("WORKFLOW_COMPLETED");
        finishTx.setAssignedToUser(101);
        finishTx.setRio("NRIO");
        finishTx.setCreatedDate(java.util.Date.from(
                LocalDateTime.now().plusSeconds(1).atZone(java.time.ZoneId.systemDefault()).toInstant()));

        h.service.captureFromErcTransition(finishTx);
        assertEquals(1, h.snapshotStore.size());
        assertEquals(901, h.snapshotStore.get(0).getWorkflowTransitionId());
        assertEquals("INSPECTION_COMPLETE_CONFIRM", h.snapshotStore.get(0).getEventAction());
        assertEquals("10298 - RM CM", h.snapshotStore.get(0).getCmDisplayName());
    }

    @Test
    void enrichesCmCallDocumentDtosWithLatestSnapshotAndSearchesByFilter() {
        TestHarness h = new TestHarness();

        h.addUser(201, "10298", "CM One", "Control Manager", "ERIO", null);
        h.addUser(101, "10723", "IE One", "ERC Main IE", "ERIO", 201);
        h.rolesByUserId.put(101, Collections.singletonList("ERC Main IE"));

        WorkflowTransition tx = new WorkflowTransition();
        tx.setWorkflowTransitionId(950);
        tx.setRequestId("EF-26119999");
        tx.setAction("INSPECTION_COMPLETE_CONFIRM");
        tx.setStatus("INSPECTION_COMPLETE_CONFIRM");
        tx.setJobStatus("WORKFLOW_COMPLETED");
        tx.setAssignedToUser(101);
        tx.setRio("East");
        tx.setCreatedDate(dt(2026, 11, 27, 10, 0));
        h.service.captureFromErcTransition(tx);

        List<CallIeStatusSnapshotDto> filtered = h.service.searchSnapshots(
                "ERC", "FINISHED", LocalDate.of(2026, 11, 27), LocalDate.of(2026, 11, 27),
                "ERIO", "East", 101, 201, 50);
        assertEquals(1, filtered.size());

        VendorPoService vendorPoService = proxy(VendorPoService.class, (p, m, a) -> null);
        CmCallDocumentService docService = new CmCallDocumentService(h.jdbcTemplate, vendorPoService);
        ReflectionTestUtils.setField(docService, "callIeStatusSnapshotService", h.service);

        InspectionCallsReportDto dto = new InspectionCallsReportDto();
        dto.setCallNumber("EF-26119999");
        docService.enrich(Collections.singletonList(dto));

        assertNotNull(dto.getLatestIeSnapshot());
        assertEquals("ERC Main IE", dto.getLatestIeSnapshot().getIeRole());
        assertEquals("10723 - IE One", dto.getIeName());
        assertEquals("10298 - CM One", dto.getCmName());
        assertEquals("ERIO", dto.getRitesRio());
    }

    // -------------------------------------------------------------------------
    // JDBC ResultSet & Repository proxy helpers
    // -------------------------------------------------------------------------

    private static java.util.Date dt(int year, int month, int day, int hour, int minute) {
        return java.util.Date.from(
                LocalDateTime.of(year, month, day, hour, minute)
                        .atZone(java.time.ZoneId.systemDefault())
                        .toInstant());
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> iface, java.lang.reflect.InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, handler);
    }

    private static ResultSet singleColRs(String colName, Object value) {
        return mapRs(Collections.singletonMap(colName.toLowerCase(Locale.ROOT), value));
    }

    private static ResultSet snapshotRs(CallIeStatusSnapshotDto d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("product", d.getProduct());
        m.put("stage", d.getStage());
        m.put("call_no", d.getCallNo());
        m.put("call_record_id", d.getCallRecordId());
        m.put("po_no", d.getPoNo());
        m.put("workflow_transition_id", d.getWorkflowTransitionId());
        m.put("event_type", d.getEventType());
        m.put("event_action", d.getEventAction());
        m.put("event_status", d.getEventStatus());
        m.put("event_date", d.getEventDate() != null ? Date.valueOf(d.getEventDate()) : null);
        m.put("captured_at", d.getCapturedAt() != null ? Timestamp.valueOf(d.getCapturedAt()) : null);
        m.put("source", d.getSource());
        m.put("call_rio", d.getCallRio());
        m.put("call_rio_raw", d.getCallRioRaw());
        m.put("ie_user_id", d.getIeUserId());
        m.put("ie_employee_code", d.getIeEmployeeCode());
        m.put("ie_username", d.getIeUsername());
        m.put("ie_name", d.getIeName());
        m.put("ie_display_name", d.getIeDisplayName());
        m.put("ie_designation", d.getIeDesignation());
        m.put("ie_rio", d.getIeRio());
        m.put("ie_rio_raw", d.getIeRioRaw());
        m.put("ie_role", d.getIeRole());
        m.put("ie_product_type", d.getIeProductType());
        m.put("cm_user_id", d.getCmUserId());
        m.put("cm_employee_code", d.getCmEmployeeCode());
        m.put("cm_name", d.getCmName());
        m.put("cm_display_name", d.getCmDisplayName());
        m.put("cm_rio", d.getCmRio());
        m.put("action_by_user_id", d.getActionByUserId());
        m.put("remarks", d.getRemarks());
        return mapRs(m);
    }

    private static ResultSet mapRs(Map<String, Object> values) {
        List<Object> ordered = new ArrayList<>(values.values());
        return proxy(ResultSet.class, (proxy, method, args) -> {
            String name = method.getName();
            if ("getObject".equals(name)) {
                Object key = args[0];
                return key instanceof Integer
                        ? ordered.get(((Integer) key) - 1)
                        : values.get(((String) key).toLowerCase(Locale.ROOT));
            }
            Object raw = args != null && args.length > 0
                    ? (args[0] instanceof Integer
                    ? ordered.get(((Integer) args[0]) - 1)
                    : values.get(String.valueOf(args[0]).toLowerCase(Locale.ROOT)))
                    : null;
            if ("getString".equals(name)) {
                return raw != null ? String.valueOf(raw) : null;
            }
            if ("getLong".equals(name)) {
                return raw instanceof Number ? ((Number) raw).longValue() : 0L;
            }
            if ("getInt".equals(name)) {
                return raw instanceof Number ? ((Number) raw).intValue() : 0;
            }
            if ("getDate".equals(name)) {
                return (Date) raw;
            }
            if ("getTimestamp".equals(name)) {
                return (Timestamp) raw;
            }
            return null;
        });
    }
}
