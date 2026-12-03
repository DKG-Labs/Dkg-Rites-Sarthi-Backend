package com.sarthi.service;

import com.sarthi.SRailPad.entity.RailWorkflowTransaction;
import com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall;
import com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCallRepository;
import com.sarthi.Sleeper.entity.FinalInspection.SleeperInspectionCall;
import com.sarthi.Sleeper.entity.SleeperWorkflowTransaction;
import com.sarthi.Sleeper.repository.FinalInspectionRepository.SleeperInspectionCallRepository;
import com.sarthi.dto.CallIeStatusSnapshotDto;
import com.sarthi.entity.IeControllingManager;
import com.sarthi.entity.UserMaster;
import com.sarthi.entity.WorkflowTransition;
import com.sarthi.entity.rawmaterial.InspectionCall;
import com.sarthi.repository.RioUserRepository;
import com.sarthi.repository.UserMasterRepository;
import com.sarthi.repository.UserRoleMasterRepository;
import com.sarthi.repository.ieControllingManagerRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.util.RioUtil;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Captures and queries immutable historical snapshots of Call Region, assigned IE details
 * (Region &amp; Role), and the Controlling Manager (CM) assigned to that IE whenever an
 * inspection call is FINISHED across ERC, Sleeper, and Rail Pad modules.
 */
@Service
public class CallIeStatusSnapshotService {

    private static final Logger logger = LoggerFactory.getLogger(CallIeStatusSnapshotService.class);

    public static final String PRODUCT_ERC = "ERC";
    public static final String PRODUCT_SLEEPER = "SLEEPER";
    public static final String PRODUCT_RAILPAD = "RAILPAD";

    public static final String EVENT_FINISHED = "FINISHED";
    public static final String EVENT_PAUSED = "PAUSED";

    private static final long DEDUP_WORKFLOW_ATTACH_SECONDS = 60L;
    private static final long DEDUP_IDENTICAL_EVENT_SECONDS = 15L;
    private static final int DEFAULT_SEARCH_LIMIT = 200;
    private static final int MAX_SEARCH_LIMIT = 1000;

    private final JdbcTemplate jdbcTemplate;
    private final UserMasterRepository userMasterRepository;
    private final UserRoleMasterRepository userRoleMasterRepository;
    private final RioUserRepository rioUserRepository;
    private final ieControllingManagerRepository ieControllingManagerRepo;
    private final InspectionCallRepository inspectionCallRepository;
    private final SleeperInspectionCallRepository sleeperInspectionCallRepository;
    private final RailInspectionCallRepository railInspectionCallRepository;

    private volatile boolean tableEnsured = false;

    @Autowired
    public CallIeStatusSnapshotService(
            JdbcTemplate jdbcTemplate,
            UserMasterRepository userMasterRepository,
            UserRoleMasterRepository userRoleMasterRepository,
            RioUserRepository rioUserRepository,
            ieControllingManagerRepository ieControllingManagerRepo,
            InspectionCallRepository inspectionCallRepository,
            SleeperInspectionCallRepository sleeperInspectionCallRepository,
            RailInspectionCallRepository railInspectionCallRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.userMasterRepository = userMasterRepository;
        this.userRoleMasterRepository = userRoleMasterRepository;
        this.rioUserRepository = rioUserRepository;
        this.ieControllingManagerRepo = ieControllingManagerRepo;
        this.inspectionCallRepository = inspectionCallRepository;
        this.sleeperInspectionCallRepository = sleeperInspectionCallRepository;
        this.railInspectionCallRepository = railInspectionCallRepository;
    }

    /**
     * Ensures snapshot storage table exists outside active workflow transactions
     * so MySQL DDL implicit commits never disrupt workflow rollback boundaries.
     */
    @PostConstruct
    public void ensureTableExists() {
        if (tableEnsured || jdbcTemplate == null) {
            return;
        }
        try {
            jdbcTemplate.execute(
                    "CREATE TABLE IF NOT EXISTS call_ie_status_snapshot ("
                            + "id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                            + "product VARCHAR(32) NOT NULL,"
                            + "stage VARCHAR(64) NULL,"
                            + "call_no VARCHAR(100) NOT NULL,"
                            + "call_record_id BIGINT NULL,"
                            + "po_no VARCHAR(100) NULL,"
                            + "workflow_transition_id INT NULL,"
                            + "event_type VARCHAR(32) NOT NULL,"
                            + "event_action VARCHAR(100) NULL,"
                            + "event_status VARCHAR(100) NULL,"
                            + "event_date DATE NOT NULL,"
                            + "captured_at DATETIME NOT NULL,"
                            + "source VARCHAR(64) NOT NULL,"
                            + "call_rio VARCHAR(64) NULL,"
                            + "call_rio_raw VARCHAR(64) NULL,"
                            + "ie_user_id INT NULL,"
                            + "ie_employee_code VARCHAR(64) NULL,"
                            + "ie_username VARCHAR(100) NULL,"
                            + "ie_name VARCHAR(255) NULL,"
                            + "ie_display_name VARCHAR(255) NULL,"
                            + "ie_designation VARCHAR(150) NULL,"
                            + "ie_rio VARCHAR(64) NULL,"
                            + "ie_rio_raw VARCHAR(64) NULL,"
                            + "ie_role VARCHAR(500) NULL,"
                            + "ie_product_type VARCHAR(100) NULL,"
                            + "cm_user_id INT NULL,"
                            + "cm_employee_code VARCHAR(64) NULL,"
                            + "cm_name VARCHAR(255) NULL,"
                            + "cm_display_name VARCHAR(255) NULL,"
                            + "cm_rio VARCHAR(64) NULL,"
                            + "action_by_user_id INT NULL,"
                            + "remarks VARCHAR(1000) NULL"
                            + ")");
            ensureIndex("CREATE INDEX idx_call_ie_snap_call_captured ON call_ie_status_snapshot (call_no, captured_at, id)");
            ensureIndex("CREATE INDEX idx_call_ie_snap_prod_wf ON call_ie_status_snapshot (product, workflow_transition_id)");
            ensureIndex("CREATE INDEX idx_call_ie_snap_event_date ON call_ie_status_snapshot (event_date, event_type)");
            ensureIndex("CREATE INDEX idx_call_ie_snap_ie_user ON call_ie_status_snapshot (ie_user_id, event_date)");
            ensureIndex("CREATE INDEX idx_call_ie_snap_cm_user ON call_ie_status_snapshot (cm_user_id, event_date)");
            ensureIndex("CREATE INDEX idx_call_ie_snap_call_rio ON call_ie_status_snapshot (call_rio, event_date)");
            ensureIndex("CREATE INDEX idx_call_ie_snap_ie_rio ON call_ie_status_snapshot (ie_rio, event_date)");
            tableEnsured = true;
        } catch (Exception e) {
            logger.warn("Could not ensure call_ie_status_snapshot table: {}", e.getMessage());
        }
    }

    private void ensureIndex(String ddl) {
        try {
            jdbcTemplate.execute(ddl);
        } catch (Exception ignored) {
            // Index already exists on MySQL 8+ or table created by migration script
        }
    }

    /**
     * Captures a historical IE/CM/Region/Role snapshot for an ERC workflow transition
     * when it represents an inspection FINISH action.
     */
    public void captureFromErcTransition(WorkflowTransition transition) {
        if (transition == null || isBlank(transition.getRequestId())) {
            return;
        }
        String eventType = classifyErcWorkflowEvent(
                transition.getAction(), transition.getStatus(), transition.getJobStatus());
        if (eventType == null) {
            return;
        }
        Integer candidateIe = transition.getAssignedToUser() != null
                ? transition.getAssignedToUser()
                : transition.getProcessIeUserId();
        Integer fallbackIe = transition.getProcessIeUserId() != null
                ? transition.getProcessIeUserId()
                : transition.getModifiedBy();

        captureSnapshotSafe(new CaptureRequest(
                PRODUCT_ERC,
                null,
                transition.getRequestId(),
                transition.getWorkflowTransitionId(),
                eventType,
                transition.getAction(),
                transition.getStatus(),
                transition.getRio(),
                candidateIe,
                fallbackIe,
                null,
                transition.getModifiedBy(),
                transition.getRemarks(),
                toLocalDateTime(transition.getCreatedDate()),
                "WORKFLOW_TRANSITION"));
    }

    /**
     * Captures a historical snapshot directly when ERC Raw Material or Process inspection
     * service finishes (handles callers that do not reach WorkflowService).
     */
    public void captureFromErcInspectionService(
            String callNo,
            String stage,
            String eventType,
            String actionByUserIdentifier,
            String source,
            String remarks) {
        if (isBlank(callNo) || isBlank(eventType)) {
            return;
        }
        captureSnapshotSafe(new CaptureRequest(
                PRODUCT_ERC,
                stage,
                callNo,
                null,
                eventType.toUpperCase(Locale.ROOT),
                eventType,
                eventType,
                null,
                null,
                null,
                actionByUserIdentifier,
                parseIntegerOrNull(actionByUserIdentifier),
                remarks,
                LocalDateTime.now(),
                source));
    }

    /**
     * Captures a historical snapshot for a Sleeper workflow transition when it represents
     * an inspection call FINISH event (ignoring batch declaration workflowId = 1).
     */
    public void captureFromSleeperTransition(SleeperWorkflowTransaction tx) {
        if (tx == null || isBlank(tx.getRequestId())) {
            return;
        }
        if (tx.getWorkflowId() != null && tx.getWorkflowId() == 1L) {
            return;
        }
        String eventType = classifyInspectionCallEvent(
                tx.getAction(), tx.getStatus(), tx.getJobStatus());
        if (eventType == null) {
            return;
        }
        Integer assignedIe = toInt(tx.getAssignedToUser());
        Integer actionBy = toInt(tx.getModifiedBy());
        captureSnapshotSafe(new CaptureRequest(
                PRODUCT_SLEEPER,
                null,
                tx.getRequestId(),
                tx.getWorkflowTransitionId(),
                eventType,
                tx.getAction(),
                tx.getStatus(),
                tx.getRio(),
                assignedIe,
                actionBy,
                null,
                actionBy,
                tx.getRemarks(),
                tx.getCreatedDate() != null ? tx.getCreatedDate() : LocalDateTime.now(),
                "SLEEPER_WORKFLOW"));
    }

    /**
     * Captures a historical snapshot for a Rail Pad workflow transition when it represents
     * an inspection call FINISH event (ignoring verification/declaration transitions).
     */
    public void captureFromRailTransition(RailWorkflowTransaction tx) {
        if (tx == null || isBlank(tx.getRequestId())) {
            return;
        }
        if (tx.getWorkflowId() != null && tx.getWorkflowId() == 1L) {
            return;
        }
        String eventType = classifyInspectionCallEvent(
                tx.getAction(), tx.getStatus(), tx.getJobStatus());
        if (eventType == null) {
            return;
        }
        Integer assignedIe = toInt(tx.getAssignedToUser());
        Integer actionBy = toInt(tx.getModifiedBy());
        captureSnapshotSafe(new CaptureRequest(
                PRODUCT_RAILPAD,
                null,
                tx.getRequestId(),
                tx.getWorkflowTransitionId(),
                eventType,
                tx.getAction(),
                tx.getStatus(),
                tx.getRio(),
                assignedIe,
                actionBy,
                null,
                actionBy,
                tx.getRemarks(),
                tx.getCreatedDate() != null ? tx.getCreatedDate() : LocalDateTime.now(),
                "RAILPAD_WORKFLOW"));
    }

    /**
     * Returns full chronological snapshot history (newest first) for a call number.
     */
    public List<CallIeStatusSnapshotDto> getSnapshotsByCallNo(String callNo) {
        if (jdbcTemplate == null || isBlank(callNo)) {
            return Collections.emptyList();
        }
        try {
            return jdbcTemplate.query(
                    BASE_SELECT_SQL + "WHERE TRIM(call_no) = ? ORDER BY captured_at DESC, id DESC",
                    SNAPSHOT_ROW_MAPPER,
                    callNo.trim());
        } catch (Exception e) {
            logger.warn("Failed to query IE snapshots for call {}: {}", callNo, e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * Searches historical IE/CM/Region/Role snapshots by optional filters.
     */
    public List<CallIeStatusSnapshotDto> searchSnapshots(
            String product,
            String eventType,
            LocalDate fromDate,
            LocalDate toDate,
            String callRio,
            String ieRio,
            Integer ieUserId,
            Integer cmUserId,
            Integer limit) {
        if (jdbcTemplate == null) {
            return Collections.emptyList();
        }
        StringBuilder sql = new StringBuilder(BASE_SELECT_SQL).append("WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (!isBlank(product)) {
            sql.append("AND UPPER(product) = ? ");
            params.add(product.trim().toUpperCase(Locale.ROOT));
        }
        if (!isBlank(eventType)) {
            sql.append("AND UPPER(event_type) = ? ");
            params.add(eventType.trim().toUpperCase(Locale.ROOT));
        }
        if (fromDate != null) {
            sql.append("AND event_date >= ? ");
            params.add(Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append("AND event_date <= ? ");
            params.add(Date.valueOf(toDate));
        }
        if (!isBlank(callRio)) {
            sql.append("AND UPPER(call_rio) = ? ");
            params.add(normalizeFilterRio(callRio));
        }
        if (!isBlank(ieRio)) {
            sql.append("AND UPPER(ie_rio) = ? ");
            params.add(normalizeFilterRio(ieRio));
        }
        if (ieUserId != null) {
            sql.append("AND ie_user_id = ? ");
            params.add(ieUserId);
        }
        if (cmUserId != null) {
            sql.append("AND cm_user_id = ? ");
            params.add(cmUserId);
        }
        int effectiveLimit = limit == null ? DEFAULT_SEARCH_LIMIT : Math.max(1, Math.min(limit, MAX_SEARCH_LIMIT));
        sql.append("ORDER BY captured_at DESC, id DESC LIMIT ?");
        params.add(effectiveLimit);

        try {
            return jdbcTemplate.query(sql.toString(), SNAPSHOT_ROW_MAPPER, params.toArray());
        } catch (Exception e) {
            logger.warn("Failed to search IE snapshots: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * Batch-loads the latest historical snapshot for each call number (keyed by trimmed call number).
     */
    public Map<String, CallIeStatusSnapshotDto> loadLatestSnapshotsByCallNos(Collection<String> callNos) {
        if (jdbcTemplate == null || callNos == null || callNos.isEmpty()) {
            return Collections.emptyMap();
        }
        List<String> cleanCallNos = callNos.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.toList());
        if (cleanCallNos.isEmpty()) {
            return Collections.emptyMap();
        }
        String placeholders = cleanCallNos.stream().map(c -> "?").collect(Collectors.joining(","));
        String sql = BASE_SELECT_SQL
                + "WHERE TRIM(call_no) IN (" + placeholders + ") "
                + "ORDER BY captured_at DESC, id DESC";
        try {
            List<CallIeStatusSnapshotDto> rows = jdbcTemplate.query(sql, SNAPSHOT_ROW_MAPPER, cleanCallNos.toArray());
            Map<String, CallIeStatusSnapshotDto> latest = new LinkedHashMap<>();
            for (CallIeStatusSnapshotDto row : rows) {
                if (row.getCallNo() != null) {
                    latest.putIfAbsent(row.getCallNo().trim(), row);
                }
            }
            return latest;
        } catch (Exception e) {
            logger.debug("Snapshot batch lookup skipped: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    // -------------------------------------------------------------------------
    // Core capture pipeline
    // -------------------------------------------------------------------------

    private void captureSnapshotSafe(CaptureRequest req) {
        if (req == null || jdbcTemplate == null || !EVENT_FINISHED.equalsIgnoreCase(req.eventType)) {
            return;
        }
        try {
            captureSnapshot(req);
        } catch (Exception e) {
            logger.warn("Non-fatal error capturing IE status snapshot for call {} ({}): {}",
                    req.callNo, req.eventType, e.getMessage());
        }
    }

    private void captureSnapshot(CaptureRequest req) {
        String callNo = req.callNo.trim();
        CallMetadata callMeta = resolveCallMetadata(req.product, callNo, req.stage);

        UserMaster ieUser = resolveAssignedIeUser(req, callMeta.assignedIeUserId);
        ResolvedUserProfile ieProfile = buildIeProfile(ieUser);
        ResolvedCmProfile cmProfile = resolveAssignedCm(ieUser);

        String callRioRaw = resolveCallRioRaw(req.product, callNo, req.transitionRio, callMeta, ieProfile.rioRaw);
        String callRio = RioUtil.toDisplayRioName(callRioRaw);

        LocalDateTime capturedAt = req.capturedAt != null ? req.capturedAt : LocalDateTime.now();
        LocalDate eventDate = capturedAt.toLocalDate();

        CallIeStatusSnapshotDto snapshot = CallIeStatusSnapshotDto.builder()
                .product(req.product)
                .stage(callMeta.stage)
                .callNo(callNo)
                .callRecordId(callMeta.callRecordId)
                .poNo(callMeta.poNo)
                .workflowTransitionId(req.workflowTransitionId)
                .eventType(req.eventType)
                .eventAction(truncate(req.eventAction, 100))
                .eventStatus(truncate(req.eventStatus, 100))
                .eventDate(eventDate)
                .capturedAt(capturedAt)
                .source(req.source)
                .callRio(callRio)
                .callRioRaw(truncate(callRioRaw, 64))
                .ieUserId(ieUser != null ? ieUser.getUserId() : req.primaryIeUserId)
                .ieEmployeeCode(ieProfile.employeeCode)
                .ieUsername(ieProfile.username)
                .ieName(ieProfile.name)
                .ieDisplayName(ieProfile.displayName)
                .ieDesignation(ieProfile.designation)
                .ieRio(ieProfile.rio)
                .ieRioRaw(ieProfile.rioRaw)
                .ieRole(ieProfile.role)
                .ieProductType(ieProfile.productType)
                .cmUserId(cmProfile.userId)
                .cmEmployeeCode(cmProfile.employeeCode)
                .cmName(cmProfile.name)
                .cmDisplayName(cmProfile.displayName)
                .cmRio(cmProfile.rio)
                .actionByUserId(req.actionByUserId)
                .remarks(truncate(req.remarks, 1000))
                .build();

        Long existingUpdateId = findReusableSnapshotId(snapshot);
        if (existingUpdateId != null) {
            updateSnapshot(existingUpdateId, snapshot);
        } else {
            insertSnapshot(snapshot);
        }
    }

    /**
     * Prevents duplicate noise from multi-endpoint saves on a single user click
     * (e.g. RM/Process finish + workflow transition, or multi-lot Process loop),
     * while preserving separate rows whenever day, event type, IE, CM, region, or role changes.
     */
    private Long findReusableSnapshotId(CallIeStatusSnapshotDto candidate) {
        if (candidate.getWorkflowTransitionId() != null) {
            List<Long> sameTransition = queryLongList(
                    "SELECT id FROM call_ie_status_snapshot WHERE product = ? AND workflow_transition_id = ? LIMIT 1",
                    candidate.getProduct(), candidate.getWorkflowTransitionId());
            if (!sameTransition.isEmpty()) {
                return sameTransition.get(0);
            }
        }

        List<CallIeStatusSnapshotDto> recentList = jdbcTemplate.query(
                BASE_SELECT_SQL + "WHERE product = ? AND TRIM(call_no) = ? ORDER BY captured_at DESC, id DESC LIMIT 1",
                SNAPSHOT_ROW_MAPPER,
                candidate.getProduct(), candidate.getCallNo());
        if (recentList.isEmpty()) {
            return null;
        }
        CallIeStatusSnapshotDto latest = recentList.get(0);
        if (latest.getCapturedAt() == null || !Objects.equals(latest.getEventType(), candidate.getEventType())) {
            return null;
        }
        long ageSeconds = Math.abs(Duration.between(latest.getCapturedAt(), candidate.getCapturedAt()).getSeconds());

        // Case A: Pre-transition save (RM/Process service) followed shortly by workflow transition
        if (latest.getWorkflowTransitionId() == null
                && candidate.getWorkflowTransitionId() != null
                && ageSeconds <= DEDUP_WORKFLOW_ATTACH_SECONDS) {
            return latest.getId();
        }
        // Case B: Repeated identical transition from multi-lot UI submit within seconds
        if (ageSeconds <= DEDUP_IDENTICAL_EVENT_SECONDS
                && Objects.equals(latest.getEventDate(), candidate.getEventDate())
                && Objects.equals(latest.getIeUserId(), candidate.getIeUserId())
                && Objects.equals(latest.getCmUserId(), candidate.getCmUserId())
                && Objects.equals(latest.getCallRio(), candidate.getCallRio())
                && Objects.equals(latest.getIeRio(), candidate.getIeRio())
                && Objects.equals(latest.getIeRole(), candidate.getIeRole())) {
            // If direct inspection service is called right after workflow save, keep existing transitionId
            if (candidate.getWorkflowTransitionId() == null && latest.getWorkflowTransitionId() != null) {
                candidate.setWorkflowTransitionId(latest.getWorkflowTransitionId());
                candidate.setEventAction(latest.getEventAction());
                candidate.setEventStatus(latest.getEventStatus());
            }
            return latest.getId();
        }
        return null;
    }

    private void insertSnapshot(CallIeStatusSnapshotDto s) {
        jdbcTemplate.update(
                "INSERT INTO call_ie_status_snapshot ("
                        + "product, stage, call_no, call_record_id, po_no, workflow_transition_id, "
                        + "event_type, event_action, event_status, event_date, captured_at, source, "
                        + "call_rio, call_rio_raw, "
                        + "ie_user_id, ie_employee_code, ie_username, ie_name, ie_display_name, ie_designation, "
                        + "ie_rio, ie_rio_raw, ie_role, ie_product_type, "
                        + "cm_user_id, cm_employee_code, cm_name, cm_display_name, cm_rio, "
                        + "action_by_user_id, remarks"
                        + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                s.getProduct(), s.getStage(), s.getCallNo(), s.getCallRecordId(), s.getPoNo(), s.getWorkflowTransitionId(),
                s.getEventType(), s.getEventAction(), s.getEventStatus(),
                Date.valueOf(s.getEventDate()), Timestamp.valueOf(s.getCapturedAt()), s.getSource(),
                s.getCallRio(), s.getCallRioRaw(),
                s.getIeUserId(), s.getIeEmployeeCode(), s.getIeUsername(), s.getIeName(), s.getIeDisplayName(),
                s.getIeDesignation(), s.getIeRio(), s.getIeRioRaw(), s.getIeRole(), s.getIeProductType(),
                s.getCmUserId(), s.getCmEmployeeCode(), s.getCmName(), s.getCmDisplayName(), s.getCmRio(),
                s.getActionByUserId(), s.getRemarks());
    }

    private void updateSnapshot(Long id, CallIeStatusSnapshotDto s) {
        jdbcTemplate.update(
                "UPDATE call_ie_status_snapshot SET "
                        + "stage = COALESCE(?, stage), call_record_id = COALESCE(?, call_record_id), po_no = COALESCE(?, po_no), "
                        + "workflow_transition_id = COALESCE(?, workflow_transition_id), "
                        + "event_action = COALESCE(?, event_action), event_status = COALESCE(?, event_status), "
                        + "source = COALESCE(?, source), "
                        + "call_rio = COALESCE(?, call_rio), call_rio_raw = COALESCE(?, call_rio_raw), "
                        + "ie_user_id = COALESCE(?, ie_user_id), ie_employee_code = COALESCE(?, ie_employee_code), "
                        + "ie_username = COALESCE(?, ie_username), ie_name = COALESCE(?, ie_name), "
                        + "ie_display_name = COALESCE(?, ie_display_name), ie_designation = COALESCE(?, ie_designation), "
                        + "ie_rio = COALESCE(?, ie_rio), ie_rio_raw = COALESCE(?, ie_rio_raw), "
                        + "ie_role = COALESCE(?, ie_role), ie_product_type = COALESCE(?, ie_product_type), "
                        + "cm_user_id = COALESCE(?, cm_user_id), cm_employee_code = COALESCE(?, cm_employee_code), "
                        + "cm_name = COALESCE(?, cm_name), cm_display_name = COALESCE(?, cm_display_name), "
                        + "cm_rio = COALESCE(?, cm_rio), action_by_user_id = COALESCE(?, action_by_user_id), "
                        + "remarks = COALESCE(?, remarks), captured_at = ? "
                        + "WHERE id = ?",
                s.getStage(), s.getCallRecordId(), s.getPoNo(),
                s.getWorkflowTransitionId(), s.getEventAction(), s.getEventStatus(), s.getSource(),
                s.getCallRio(), s.getCallRioRaw(),
                s.getIeUserId(), s.getIeEmployeeCode(), s.getIeUsername(), s.getIeName(), s.getIeDisplayName(),
                s.getIeDesignation(), s.getIeRio(), s.getIeRioRaw(), s.getIeRole(), s.getIeProductType(),
                s.getCmUserId(), s.getCmEmployeeCode(), s.getCmName(), s.getCmDisplayName(), s.getCmRio(),
                s.getActionByUserId(), s.getRemarks(), Timestamp.valueOf(s.getCapturedAt()), id);
    }

    // -------------------------------------------------------------------------
    // Event classification
    // -------------------------------------------------------------------------

    static String classifyErcWorkflowEvent(String action, String status, String jobStatus) {
        String act = upper(action);
        String st = upper(status);
        String job = upper(jobStatus);
        if (isNonInspectionTransitionAction(act)) {
            return null;
        }
        if (isPausedSignal(act, st, job)) {
            return EVENT_PAUSED;
        }
        if ("INSPECTION_COMPLETE_CONFIRM".equals(act) || "INSPECTION_COMPLETE_CONFIRM".equals(st)
                || "COMPLETE_INSPECTION".equals(act) || "COMPLETE_INSPECTION".equals(st)
                || "SUBMIT_INSPECTION_RESULTS".equals(act) || "SUBMIT_INSPECTION_RESULTS".equals(st)
                || "FINISH".equals(act) || "INSPECTION_COMPLETED".equals(st)) {
            return EVENT_FINISHED;
        }
        return null;
    }

    static String classifyInspectionCallEvent(String action, String status, String jobStatus) {
        String act = upper(action);
        String st = upper(status);
        String job = upper(jobStatus);
        if (isNonInspectionTransitionAction(act)) {
            return null;
        }
        if (isPausedSignal(act, st, job)) {
            return EVENT_PAUSED;
        }
        if ("FINISH".equals(act) || "COMPLETE_INSPECTION".equals(act)
                || "INSPECTION_COMPLETE_CONFIRM".equals(act)
                || "SUBMIT_INSPECTION_RESULTS".equals(act)
                || "COMPLETED".equals(job)
                || "COMPLETED".equals(st)
                || "INSPECTION_COMPLETED".equals(st)) {
            return EVENT_FINISHED;
        }
        return null;
    }

    private static boolean isNonInspectionTransitionAction(String act) {
        return act.startsWith("VERIFY")
                || act.startsWith("CREATE")
                || act.startsWith("INITIATE")
                || act.startsWith("CANCEL")
                || act.startsWith("RETURN")
                || act.startsWith("REQUEST_DIVERSION");
    }

    private static boolean isPausedSignal(String act, String st, String job) {
        return "PAUSED".equals(job)
                || "PAUSE".equals(act) || "PAUSE".equals(st)
                || act.contains("PAUSE_INSPECTION") || st.contains("PAUSE_INSPECTION")
                || act.contains("PARTIAL_INSPECTION") || st.contains("PARTIAL_INSPECTION")
                || "INSPECTION_PAUSED".equals(act) || "INSPECTION_PAUSED".equals(st);
    }

    // -------------------------------------------------------------------------
    // Metadata & Identity resolution
    // -------------------------------------------------------------------------

    private CallMetadata resolveCallMetadata(String product, String callNo, String requestedStage) {
        CallMetadata meta = new CallMetadata();
        meta.stage = trimToNull(requestedStage);

        if (PRODUCT_ERC.equals(product)) {
            Optional<InspectionCall> icOpt = inspectionCallRepository != null
                    ? inspectionCallRepository.findByIcNumber(callNo)
                    : Optional.empty();
            if (icOpt.isPresent()) {
                InspectionCall ic = icOpt.get();
                meta.callRecordId = ic.getId();
                meta.poNo = trimToNull(ic.getPoNo());
                if (meta.stage == null) {
                    meta.stage = trimToNull(ic.getTypeOfCall());
                }
                meta.poiOrPlantId = trimToNull(ic.getPlaceOfInspection());
            } else {
                meta.stage = meta.stage != null ? meta.stage : inferStageFromCallNo(callNo);
            }
            meta.assignedIeUserId = findLatestAssignedIeFromTable(
                    "SELECT COALESCE(assigned_to_user, process_ie_user_id) FROM WORKFLOW_TRANSITION "
                            + "WHERE request_id = ? AND (assigned_to_user IS NOT NULL OR process_ie_user_id IS NOT NULL) "
                            + "ORDER BY workflow_transition_id DESC LIMIT 1",
                    callNo);
        } else if (PRODUCT_SLEEPER.equals(product)) {
            Optional<SleeperInspectionCall> sicOpt = sleeperInspectionCallRepository != null
                    ? sleeperInspectionCallRepository.findByCallNo(callNo)
                    : Optional.empty();
            if (sicOpt.isPresent()) {
                SleeperInspectionCall sic = sicOpt.get();
                meta.callRecordId = sic.getId();
                meta.poNo = trimToNull(sic.getPoNo());
                meta.poiOrPlantId = trimToNull(sic.getPlantId());
                meta.vendorCode = sic.getCreatedBy() != null ? String.valueOf(sic.getCreatedBy()) : null;
            }
            if (meta.stage == null) {
                meta.stage = inferStageFromCallNo(callNo);
            }
            meta.assignedIeUserId = findLatestAssignedIeFromTable(
                    "SELECT assigned_to_user FROM sleeper_workflow_transaction "
                            + "WHERE request_id = ? AND assigned_to_user IS NOT NULL "
                            + "ORDER BY workflow_transition_id DESC LIMIT 1",
                    callNo);
        } else if (PRODUCT_RAILPAD.equals(product)) {
            Optional<RailInspectionCall> ricOpt = railInspectionCallRepository != null
                    ? railInspectionCallRepository.findByCallNo(callNo)
                    : Optional.empty();
            if (ricOpt.isPresent()) {
                RailInspectionCall ric = ricOpt.get();
                meta.callRecordId = ric.getId();
                meta.poNo = trimToNull(ric.getPoNo());
                if (meta.stage == null) {
                    meta.stage = trimToNull(ric.getCallType());
                }
                meta.poiOrPlantId = trimToNull(ric.getPlantId());
                meta.vendorCode = trimToNull(ric.getVendorCode());
            }
            if (meta.stage == null) {
                meta.stage = inferStageFromCallNo(callNo);
            }
            meta.assignedIeUserId = findLatestAssignedIeFromTable(
                    "SELECT assigned_to_user FROM rail_workflow_transaction "
                            + "WHERE request_id = ? AND assigned_to_user IS NOT NULL "
                            + "ORDER BY workflow_transition_id DESC LIMIT 1",
                    callNo);
        }
        return meta;
    }

    private UserMaster resolveAssignedIeUser(CaptureRequest req, Integer callAssignedIeId) {
        if (req.primaryIeUserId != null) {
            UserMaster u = findUserById(req.primaryIeUserId);
            if (u != null) {
                return u;
            }
        }
        if (callAssignedIeId != null) {
            UserMaster u = findUserById(callAssignedIeId);
            if (u != null) {
                return u;
            }
        }
        if (req.fallbackIeUserId != null) {
            UserMaster u = findUserById(req.fallbackIeUserId);
            if (u != null) {
                return u;
            }
        }
        if (!isBlank(req.actionByUserIdentifier)) {
            return findUserByIdentifier(req.actionByUserIdentifier);
        }
        return null;
    }

    private ResolvedUserProfile buildIeProfile(UserMaster ieUser) {
        ResolvedUserProfile profile = new ResolvedUserProfile();
        if (ieUser == null) {
            return profile;
        }
        profile.employeeCode = trimToNull(ieUser.getEmployeeCode());
        profile.username = trimToNull(ieUser.getUsername());
        profile.name = trimToNull(ieUser.getFullName());
        profile.displayName = formatDisplayName(profile.employeeCode, profile.name, profile.username);
        profile.designation = trimToNull(ieUser.getDesignation());
        profile.productType = trimToNull(ieUser.getProductType());

        profile.rioRaw = RioUtil.resolveSingleUserRio(ieUser, jdbcTemplate, rioUserRepository);
        profile.rio = RioUtil.toDisplayRioName(profile.rioRaw);
        profile.role = resolveEffectiveRoleString(ieUser);
        return profile;
    }

    private String resolveEffectiveRoleString(UserMaster user) {
        if (user == null) {
            return null;
        }
        List<String> roles = new ArrayList<>();
        if (userRoleMasterRepository != null) {
            try {
                Map<Integer, List<String>> roleMap = RioUtil.loadUserRolesMap(
                        userRoleMasterRepository, Collections.singletonList(user));
                roles = RioUtil.resolveEffectiveRoles(user, roleMap);
            } catch (Exception ignored) {
                roles = new ArrayList<>();
            }
        }
        if ((roles == null || roles.isEmpty()) && jdbcTemplate != null && user.getUserId() != null) {
            try {
                roles = jdbcTemplate.query(
                        "SELECT rm.rolename FROM user_role_master urm "
                                + "JOIN role_master rm ON rm.roleid = urm.roleid WHERE urm.userid = ?",
                        (rs, rowNum) -> rs.getString(1),
                        user.getUserId());
            } catch (Exception ignored) {
                roles = new ArrayList<>();
            }
        }
        if ((roles == null || roles.isEmpty()) && !isBlank(user.getRoleName())) {
            return user.getRoleName().trim();
        }
        if (roles == null || roles.isEmpty()) {
            return null;
        }
        String joined = roles.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(r -> !r.isEmpty())
                .distinct()
                .collect(Collectors.joining(", "));
        return isBlank(joined) ? trimToNull(user.getRoleName()) : joined;
    }

    private ResolvedCmProfile resolveAssignedCm(UserMaster ieUser) {
        ResolvedCmProfile cm = new ResolvedCmProfile();
        if (ieUser == null) {
            return cm;
        }
        UserMaster cmUser = null;
        // 1. Authoritative link: user_master.controlling_manager_id
        if (ieUser.getControllingManagerId() != null) {
            cmUser = findUserById(ieUser.getControllingManagerId());
        }
        // 2. Legacy/fallback link: ie_controlling_manager table (stores cm_user_id)
        String ieEmpCode = trimToNull(ieUser.getEmployeeCode());
        Integer fallbackCmUserId = null;
        String legacyCmEmpCode = null;
        if (cmUser == null && ieEmpCode != null && ieControllingManagerRepo != null) {
            try {
                Optional<IeControllingManager> mapping = ieControllingManagerRepo.findByIeEmployeeCode(ieEmpCode);
                if (mapping.isPresent()) {
                    fallbackCmUserId = mapping.get().getCmUserId();
                    if (fallbackCmUserId != null) {
                        cmUser = findUserById(fallbackCmUserId);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        // 3. Fallback link: user_product_cm_mapping table
        if (cmUser == null && ieEmpCode != null && jdbcTemplate != null) {
            String mappedCmEmp = queryFirstString(
                    "SELECT cm_employee_code FROM user_product_cm_mapping WHERE user_employee_code = ? LIMIT 1",
                    ieEmpCode);
            if (!isBlank(mappedCmEmp)) {
                legacyCmEmpCode = mappedCmEmp.trim();
                cmUser = findUserByEmployeeCode(legacyCmEmpCode);
            }
        }

        if (cmUser != null) {
            cm.userId = cmUser.getUserId();
            cm.employeeCode = trimToNull(cmUser.getEmployeeCode());
            cm.name = trimToNull(cmUser.getFullName());
            cm.displayName = formatDisplayName(cm.employeeCode, cm.name, cmUser.getUsername());
            cm.rio = RioUtil.toDisplayRioName(RioUtil.resolveSingleUserRio(cmUser, jdbcTemplate, rioUserRepository));
        } else if (fallbackCmUserId != null || legacyCmEmpCode != null) {
            cm.userId = fallbackCmUserId;
            cm.employeeCode = legacyCmEmpCode;
            cm.displayName = formatDisplayName(legacyCmEmpCode, null,
                    fallbackCmUserId != null ? String.valueOf(fallbackCmUserId) : null);
        }
        return cm;
    }

    private String resolveCallRioRaw(
            String product,
            String callNo,
            String transitionRio,
            CallMetadata callMeta,
            String fallbackIeRioRaw) {
        if (!isBlank(transitionRio)) {
            return transitionRio.trim();
        }
        if (jdbcTemplate != null) {
            if (PRODUCT_ERC.equals(product)) {
                String wfRio = queryFirstString(
                        "SELECT rio FROM WORKFLOW_TRANSITION WHERE request_id = ? AND rio IS NOT NULL AND TRIM(rio) <> '' "
                                + "ORDER BY workflow_transition_id DESC LIMIT 1",
                        callNo);
                if (!isBlank(wfRio)) {
                    return wfRio.trim();
                }
                if (!isBlank(callMeta.poiOrPlantId)) {
                    String poiRio = queryFirstString(
                            "SELECT ifm.rio FROM pincode_poi_mapping ppm "
                                    + "JOIN ie_fields_mapping ifm ON CONVERT(ifm.pin_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(ppm.pin_code USING utf8mb4) COLLATE utf8mb4_unicode_ci "
                                    + "WHERE ifm.product = 'ERC' AND (ppm.poi_code = ? OR TRIM(LEADING ':' FROM ppm.poi_code) = TRIM(LEADING ':' FROM ?)) "
                                    + "AND ifm.rio IS NOT NULL AND TRIM(ifm.rio) <> '' LIMIT 1",
                            callMeta.poiOrPlantId, callMeta.poiOrPlantId);
                    if (!isBlank(poiRio)) {
                        return poiRio.trim();
                    }
                }
            } else if (PRODUCT_SLEEPER.equals(product)) {
                String wfRio = queryFirstString(
                        "SELECT rio FROM sleeper_workflow_transaction WHERE request_id = ? AND rio IS NOT NULL AND TRIM(rio) <> '' "
                                + "ORDER BY workflow_transition_id DESC LIMIT 1",
                        callNo);
                if (!isBlank(wfRio)) {
                    return wfRio.trim();
                }
                if (!isBlank(callMeta.poiOrPlantId)) {
                    String plantRio = queryFirstString(
                            "SELECT rio FROM vendor_plant WHERE (plant_id = ? OR vendor_code = ?) "
                                    + "AND rio IS NOT NULL AND TRIM(rio) <> '' LIMIT 1",
                            callMeta.poiOrPlantId, callMeta.poiOrPlantId);
                    if (!isBlank(plantRio)) {
                        return plantRio.trim();
                    }
                }
                if (!isBlank(callMeta.vendorCode)) {
                    String pinRio = queryFirstString(
                            "SELECT ifm.rio FROM sleeper_pincode_poi_mapping spm "
                                    + "JOIN ie_fields_mapping ifm ON CONVERT(ifm.pin_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(spm.pin_code USING utf8mb4) COLLATE utf8mb4_unicode_ci "
                                    + "WHERE ifm.product = 'Sleeper' AND CONVERT(spm.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(? USING utf8mb4) COLLATE utf8mb4_unicode_ci "
                                    + "AND ifm.rio IS NOT NULL AND TRIM(ifm.rio) <> '' LIMIT 1",
                            callMeta.vendorCode);
                    if (!isBlank(pinRio)) {
                        return pinRio.trim();
                    }
                }
            } else if (PRODUCT_RAILPAD.equals(product)) {
                String wfRio = queryFirstString(
                        "SELECT rio FROM rail_workflow_transaction WHERE request_id = ? AND rio IS NOT NULL AND TRIM(rio) <> '' "
                                + "ORDER BY workflow_transition_id DESC LIMIT 1",
                        callNo);
                if (!isBlank(wfRio)) {
                    return wfRio.trim();
                }
                if (!isBlank(callMeta.poiOrPlantId)) {
                    String plantRio = queryFirstString(
                            "SELECT rio FROM rail_vendor_plant WHERE plant_id = ? AND rio IS NOT NULL AND TRIM(rio) <> '' LIMIT 1",
                            callMeta.poiOrPlantId);
                    if (!isBlank(plantRio)) {
                        return plantRio.trim();
                    }
                }
                if (!isBlank(callMeta.vendorCode)) {
                    String vendorRio = queryFirstString(
                            "SELECT rio FROM rail_vendor_plant WHERE vendor_code = ? AND rio IS NOT NULL AND TRIM(rio) <> '' LIMIT 1",
                            callMeta.vendorCode);
                    if (!isBlank(vendorRio)) {
                        return vendorRio.trim();
                    }
                    String pinRio = queryFirstString(
                            "SELECT ifm.rio FROM railpad_pincode_poi_mapping rpm "
                                    + "JOIN ie_fields_mapping ifm ON CONVERT(ifm.pin_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(rpm.pin_code USING utf8mb4) COLLATE utf8mb4_unicode_ci "
                                    + "WHERE ifm.product = 'Rail Pad' AND CONVERT(rpm.vendor_code USING utf8mb4) COLLATE utf8mb4_unicode_ci = CONVERT(? USING utf8mb4) COLLATE utf8mb4_unicode_ci "
                                    + "AND ifm.rio IS NOT NULL AND TRIM(ifm.rio) <> '' LIMIT 1",
                            callMeta.vendorCode);
                    if (!isBlank(pinRio)) {
                        return pinRio.trim();
                    }
                }
            }
        }
        return trimToNull(fallbackIeRioRaw);
    }

    // -------------------------------------------------------------------------
    // User & SQL helpers
    // -------------------------------------------------------------------------

    private UserMaster findUserById(Integer userId) {
        if (userId == null || userMasterRepository == null) {
            return null;
        }
        try {
            return userMasterRepository.findByUserId(userId).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    private UserMaster findUserByEmployeeCode(String employeeCode) {
        if (isBlank(employeeCode) || userMasterRepository == null) {
            return null;
        }
        try {
            return userMasterRepository.findFirstByEmployeeCode(employeeCode.trim()).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    private UserMaster findUserByIdentifier(String identifier) {
        if (isBlank(identifier) || userMasterRepository == null) {
            return null;
        }
        String trimmed = identifier.trim();
        Integer numericId = parseIntegerOrNull(trimmed);
        if (numericId != null) {
            UserMaster byId = findUserById(numericId);
            if (byId != null) {
                return byId;
            }
        }
        UserMaster byEmp = findUserByEmployeeCode(trimmed);
        if (byEmp != null) {
            return byEmp;
        }
        try {
            return userMasterRepository.findFirstByUserName(trimmed).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    private Integer findLatestAssignedIeFromTable(String sql, String callNo) {
        if (jdbcTemplate == null || isBlank(callNo)) {
            return null;
        }
        try {
            List<Integer> rows = jdbcTemplate.query(sql, (rs, rowNum) -> {
                Number n = (Number) rs.getObject(1);
                return n != null ? n.intValue() : null;
            }, callNo);
            for (Integer id : rows) {
                if (id != null && id > 0) {
                    return id;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private String queryFirstString(String sql, Object... args) {
        if (jdbcTemplate == null) {
            return null;
        }
        try {
            List<String> rows = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getString(1), args);
            for (String row : rows) {
                if (!isBlank(row)) {
                    return row;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private List<Long> queryLongList(String sql, Object... args) {
        try {
            return jdbcTemplate.query(sql, (rs, rowNum) -> rs.getLong(1), args);
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private static String inferStageFromCallNo(String callNo) {
        if (isBlank(callNo)) {
            return null;
        }
        String upper = callNo.trim().toUpperCase(Locale.ROOT);
        if (upper.startsWith("ER-")) return "Raw Material";
        if (upper.startsWith("EP-")) return "Process";
        if (upper.startsWith("EF-")) return "Final";
        if (upper.startsWith("SR-")) return "Raw Material";
        if (upper.startsWith("SP-")) return "Process";
        if (upper.startsWith("SF-")) return "Final";
        if (upper.startsWith("RPF-") || upper.startsWith("RF-")) return "Final";
        if (upper.startsWith("RPP-") || upper.startsWith("RP-")) return "Process";
        return null;
    }

    private static String normalizeFilterRio(String rio) {
        String display = RioUtil.toDisplayRioName(rio);
        return (display != null ? display : rio.trim()).toUpperCase(Locale.ROOT);
    }

    private static String formatDisplayName(String empCode, String fullName, String fallbackUsername) {
        if (!isBlank(empCode) && !isBlank(fullName)) {
            return empCode.trim() + " - " + fullName.trim();
        }
        if (!isBlank(fullName)) return fullName.trim();
        if (!isBlank(empCode)) return empCode.trim();
        return trimToNull(fallbackUsername);
    }

    private static LocalDateTime toLocalDateTime(java.util.Date date) {
        if (date == null) {
            return LocalDateTime.now();
        }
        return java.time.Instant.ofEpochMilli(date.getTime())
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDateTime();
    }

    private static Integer toInt(Long value) {
        return value != null ? value.intValue() : null;
    }

    private static Integer parseIntegerOrNull(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }

    private static String truncate(String value, int maxLen) {
        String trimmed = trimToNull(value);
        if (trimmed == null || trimmed.length() <= maxLen) {
            return trimmed;
        }
        return trimmed.substring(0, maxLen);
    }

    private static final String BASE_SELECT_SQL =
            "SELECT id, product, stage, call_no, call_record_id, po_no, workflow_transition_id, "
                    + "event_type, event_action, event_status, event_date, captured_at, source, "
                    + "call_rio, call_rio_raw, "
                    + "ie_user_id, ie_employee_code, ie_username, ie_name, ie_display_name, ie_designation, "
                    + "ie_rio, ie_rio_raw, ie_role, ie_product_type, "
                    + "cm_user_id, cm_employee_code, cm_name, cm_display_name, cm_rio, "
                    + "action_by_user_id, remarks "
                    + "FROM call_ie_status_snapshot ";

    private static Long getLongOrNull(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        Object val = rs.getObject(column);
        return val instanceof Number ? ((Number) val).longValue() : null;
    }

    private static Integer getIntOrNull(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        Object val = rs.getObject(column);
        return val instanceof Number ? ((Number) val).intValue() : null;
    }

    private static final org.springframework.jdbc.core.RowMapper<CallIeStatusSnapshotDto> SNAPSHOT_ROW_MAPPER =
            (rs, rowNum) -> {
                Date sqlDate = rs.getDate("event_date");
                Timestamp sqlTs = rs.getTimestamp("captured_at");
                return CallIeStatusSnapshotDto.builder()
                        .id(rs.getLong("id"))
                        .product(rs.getString("product"))
                        .stage(rs.getString("stage"))
                        .callNo(rs.getString("call_no"))
                        .callRecordId(getLongOrNull(rs, "call_record_id"))
                        .poNo(rs.getString("po_no"))
                        .workflowTransitionId(getIntOrNull(rs, "workflow_transition_id"))
                        .eventType(rs.getString("event_type"))
                        .eventAction(rs.getString("event_action"))
                        .eventStatus(rs.getString("event_status"))
                        .eventDate(sqlDate != null ? sqlDate.toLocalDate() : null)
                        .capturedAt(sqlTs != null ? sqlTs.toLocalDateTime() : null)
                        .source(rs.getString("source"))
                        .callRio(rs.getString("call_rio"))
                        .callRioRaw(rs.getString("call_rio_raw"))
                        .ieUserId(getIntOrNull(rs, "ie_user_id"))
                        .ieEmployeeCode(rs.getString("ie_employee_code"))
                        .ieUsername(rs.getString("ie_username"))
                        .ieName(rs.getString("ie_name"))
                        .ieDisplayName(rs.getString("ie_display_name"))
                        .ieDesignation(rs.getString("ie_designation"))
                        .ieRio(rs.getString("ie_rio"))
                        .ieRioRaw(rs.getString("ie_rio_raw"))
                        .ieRole(rs.getString("ie_role"))
                        .ieProductType(rs.getString("ie_product_type"))
                        .cmUserId(getIntOrNull(rs, "cm_user_id"))
                        .cmEmployeeCode(rs.getString("cm_employee_code"))
                        .cmName(rs.getString("cm_name"))
                        .cmDisplayName(rs.getString("cm_display_name"))
                        .cmRio(rs.getString("cm_rio"))
                        .actionByUserId(getIntOrNull(rs, "action_by_user_id"))
                        .remarks(rs.getString("remarks"))
                        .build();
            };

    private static final class CaptureRequest {
        final String product;
        final String stage;
        final String callNo;
        final Integer workflowTransitionId;
        final String eventType;
        final String eventAction;
        final String eventStatus;
        final String transitionRio;
        final Integer primaryIeUserId;
        final Integer fallbackIeUserId;
        final String actionByUserIdentifier;
        final Integer actionByUserId;
        final String remarks;
        final LocalDateTime capturedAt;
        final String source;

        CaptureRequest(
                String product,
                String stage,
                String callNo,
                Integer workflowTransitionId,
                String eventType,
                String eventAction,
                String eventStatus,
                String transitionRio,
                Integer primaryIeUserId,
                Integer fallbackIeUserId,
                String actionByUserIdentifier,
                Integer actionByUserId,
                String remarks,
                LocalDateTime capturedAt,
                String source) {
            this.product = product;
            this.stage = stage;
            this.callNo = callNo;
            this.workflowTransitionId = workflowTransitionId;
            this.eventType = eventType;
            this.eventAction = eventAction;
            this.eventStatus = eventStatus;
            this.transitionRio = transitionRio;
            this.primaryIeUserId = primaryIeUserId;
            this.fallbackIeUserId = fallbackIeUserId;
            this.actionByUserIdentifier = actionByUserIdentifier;
            this.actionByUserId = actionByUserId;
            this.remarks = remarks;
            this.capturedAt = capturedAt;
            this.source = source;
        }
    }

    private static final class CallMetadata {
        Long callRecordId;
        String stage;
        String poNo;
        String poiOrPlantId;
        String vendorCode;
        Integer assignedIeUserId;
    }

    private static final class ResolvedUserProfile {
        String employeeCode;
        String username;
        String name;
        String displayName;
        String designation;
        String productType;
        String rio;
        String rioRaw;
        String role;
    }

    private static final class ResolvedCmProfile {
        Integer userId;
        String employeeCode;
        String name;
        String displayName;
        String rio;
    }
}
