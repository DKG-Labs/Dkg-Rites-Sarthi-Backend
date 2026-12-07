package com.sarthi.processcall.service;

import com.sarthi.SRailPad.dto.RailWithdrawRequestDto;
import com.sarthi.SRailPad.service.inspectionCall.RailInspectionCallService;
import com.sarthi.dto.WorkflowDtos.TransitionActionReqDto;
import com.sarthi.processcall.dto.OverdueProcessCallDto;
import com.sarthi.processcall.entity.ProcessCallAutoWithdrawLog;
import com.sarthi.processcall.repository.ProcessCallAutoWithdrawLogRepository;
import com.sarthi.processcall.repository.ProcessCallQueryRepository;
import com.sarthi.service.WorkflowService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static com.sarthi.processcall.ProcessCallConstants.AUTO_WITHDRAW_AFTER_DAYS;
import static com.sarthi.processcall.ProcessCallConstants.PRODUCT_ERC;
import static com.sarthi.processcall.ProcessCallConstants.PRODUCT_RAIL_PAD;
import static com.sarthi.processcall.ProcessCallConstants.RESULT_FAILED;
import static com.sarthi.processcall.ProcessCallConstants.RESULT_WITHDRAWN;
import static com.sarthi.processcall.ProcessCallConstants.autoWithdrawRemark;

/**
 * Daily auto-withdraw of ERC EP / Rail Pad RPP process calls raised more than 3 days ago that are not yet
 * under inspection. Uses the same withdraw services as the vendor's manual withdraw, so quantities and
 * inventory are reinstated exactly the same way. One transaction per call; every call is logged.
 */
@Slf4j
@Service
public class ProcessCallAutoWithdrawService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final String SYSTEM = "SYSTEM";

    private final ProcessCallQueryRepository queryRepository;
    private final ProcessCallAutoWithdrawLogRepository logRepository;
    private final WorkflowService workflowService;
    private final RailInspectionCallService railInspectionCallService;
    private final TransactionTemplate newTx;

    public ProcessCallAutoWithdrawService(ProcessCallQueryRepository queryRepository,
                                          ProcessCallAutoWithdrawLogRepository logRepository,
                                          WorkflowService workflowService,
                                          RailInspectionCallService railInspectionCallService,
                                          PlatformTransactionManager transactionManager) {
        this.queryRepository = queryRepository;
        this.logRepository = logRepository;
        this.workflowService = workflowService;
        this.railInspectionCallService = railInspectionCallService;
        this.newTx = new TransactionTemplate(transactionManager);
        this.newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** Calls the next run would withdraw (dry run – nothing changes). */
    public List<OverdueProcessCallDto> findOverdue() {
        // created_at is written with the server clock (LocalDateTime.now()), so compare on the same clock
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cutoff = now.minusDays(AUTO_WITHDRAW_AFTER_DAYS);
        List<OverdueProcessCallDto> list = new ArrayList<>();
        for (Object[] r : queryRepository.findErcProcessCallsRaisedBefore(cutoff)) {
            if (!ProcessCallStatusRules.isErcAutoWithdrawable(r)) continue;
            LocalDateTime created = toDateTime(r[5]);
            list.add(new OverdueProcessCallDto(PRODUCT_ERC, str(r[0]), str(r[1]), str(r[2]), str(r[3]), str(r[4]),
                    created, ageDays(created, now), ProcessCallStatusRules.ercStatus(r),
                    r[9] instanceof Number n ? n.intValue() : null));
        }
        for (Object[] r : queryRepository.findRailProcessCallsRaisedBefore(cutoff)) {
            if (!ProcessCallStatusRules.isRailAutoWithdrawable(r)) continue;
            LocalDateTime created = toDateTime(r[5]);
            list.add(new OverdueProcessCallDto(PRODUCT_RAIL_PAD, str(r[0]), str(r[1]), str(r[2]), str(r[3]), str(r[4]),
                    created, ageDays(created, now), ProcessCallStatusRules.railStatus(r), null));
        }
        list.sort(Comparator.comparing(OverdueProcessCallDto::callDate, Comparator.nullsLast(Comparator.naturalOrder())));
        return list;
    }

    /**
     * Daily run. Runs once per date across app instances (process_call_auto_withdraw_run row).
     * Returns {withdrawn, failed}, or null when today's run was already claimed.
     */
    public Map<String, Integer> runDaily() {
        LocalDate today = LocalDate.now(IST);
        Integer claimed = newTx.execute(s -> logRepository.claimRun(today));
        if (claimed == null || claimed == 0) {
            log.info("Process call auto-withdraw for {} already ran – skipped", today);
            return null;
        }
        int withdrawn = 0;
        int failed = 0;
        for (OverdueProcessCallDto call : findOverdue()) {
            String error = withdraw(call);
            saveLog(today, call, error);
            if (error == null) withdrawn++; else failed++;
        }
        int w = withdrawn;
        int f = failed;
        newTx.executeWithoutResult(s -> logRepository.finishRun(today, w, f));
        log.info("Process call auto-withdraw {}: withdrawn={}, failed={}", today, w, f);
        return Map.of("withdrawn", w, "failed", f);
    }

    public Page<ProcessCallAutoWithdrawLog> getLogs(LocalDate from, LocalDate to, int page, int size) {
        return logRepository.findByRunDateBetweenOrderByIdDesc(from, to, PageRequest.of(page, Math.min(size, 200)));
    }

    /** Withdraws one call in its own transaction; returns null on success, else the error text. */
    private String withdraw(OverdueProcessCallDto call) {
        String remark = autoWithdrawRemark(call.callDate() != null ? call.callDate().format(DATE) : "-");
        try {
            newTx.executeWithoutResult(s -> {
                if (PRODUCT_ERC.equals(call.product())) {
                    TransitionActionReqDto req = new TransitionActionReqDto();
                    req.setWorkflowTransitionId(call.ercWorkflowTransitionId());
                    req.setRequestId(call.callNo());
                    req.setAction("WITHDRAW");
                    req.setRemarks(remark);
                    workflowService.withdrawCall(req);
                } else {
                    RailWithdrawRequestDto req = new RailWithdrawRequestDto();
                    req.setCallNo(call.callNo());
                    req.setRequestId(call.callNo());
                    req.setWithdrawnBy(SYSTEM);
                    req.setActionBy(SYSTEM);
                    req.setRemarks(remark);
                    railInspectionCallService.withdrawCall(req);
                }
            });
            log.info("Auto-withdrawn {} process call {} (raised {}, status {})",
                    call.product(), call.callNo(), call.callDate(), call.status());
            return null;
        } catch (Exception e) {
            log.error("Auto-withdraw failed for {} call {}: {}", call.product(), call.callNo(), e.getMessage(), e);
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            return msg.length() > 990 ? msg.substring(0, 990) : msg;
        }
    }

    private void saveLog(LocalDate runDate, OverdueProcessCallDto call, String error) {
        ProcessCallAutoWithdrawLog row = new ProcessCallAutoWithdrawLog();
        row.setRunDate(runDate);
        row.setProduct(call.product());
        row.setCallNo(call.callNo());
        row.setPoNo(call.poNo());
        row.setPoSr(call.poSr());
        row.setVendorCode(call.vendorCode());
        row.setUnitOrPlant(call.unitOrPlant());
        row.setCallDate(call.callDate());
        row.setAgeDays(call.ageDays());
        row.setStatusAtCheck(call.status());
        row.setResult(error == null ? RESULT_WITHDRAWN : RESULT_FAILED);
        row.setMessage(error == null ? autoWithdrawRemark(call.callDate() != null ? call.callDate().format(DATE) : "-") : error);
        row.setCreatedAt(LocalDateTime.now(IST));
        try {
            newTx.executeWithoutResult(s -> logRepository.save(row));
        } catch (Exception e) {
            log.error("Could not save auto-withdraw log for {}: {}", call.callNo(), e.getMessage());
        }
    }

    private static int ageDays(LocalDateTime created, LocalDateTime now) {
        return created == null ? 0 : (int) ChronoUnit.DAYS.between(created.toLocalDate(), now.toLocalDate());
    }

    private static LocalDateTime toDateTime(Object o) {
        if (o instanceof Timestamp ts) return ts.toLocalDateTime();
        if (o instanceof LocalDateTime ldt) return ldt;
        if (o instanceof java.util.Date d) return new Timestamp(d.getTime()).toLocalDateTime();
        return null;
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString().trim();
    }
}
