package com.sarthi.service.Impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.dto.IcDtos.InspectionCallRequestDto;
import com.sarthi.entity.WorkflowTransition;
import com.sarthi.entity.rawmaterial.InspectionCall;
import com.sarthi.exception.BusinessException;
import com.sarthi.repository.WorkflowTransitionRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit and concurrency tests for {@link ErcCallDuplicateValidator}.
 */
class ErcCallDuplicateValidatorTest {

    private static class InMemoryCallStore {
        final List<InspectionCall> committedCalls = new CopyOnWriteArrayList<>();
        final Map<String, WorkflowTransition> latestTransitions = new ConcurrentHashMap<>();
        final ThreadLocal<List<InspectionCall>> uncommittedCalls = ThreadLocal.withInitial(ArrayList::new);
        final AtomicBoolean txCommittedBeforeUnlock = new AtomicBoolean(true);

        InspectionCallRepository callRepoProxy() {
            return (InspectionCallRepository) Proxy.newProxyInstance(
                    InspectionCallRepository.class.getClassLoader(),
                    new Class<?>[]{InspectionCallRepository.class},
                    (proxy, method, args) -> {
                        if ("findByVendorIdInOrderByCreatedAtDesc".equals(method.getName())) {
                            @SuppressWarnings("unchecked")
                            Collection<String> vendorIds = (Collection<String>) args[0];
                            List<InspectionCall> result = new ArrayList<>();
                            for (InspectionCall c : committedCalls) {
                                if (c.getVendorId() != null && vendorIds.contains(c.getVendorId())) {
                                    result.add(c);
                                }
                            }
                            return result;
                        }
                        throw new UnsupportedOperationException("Unexpected call: " + method.getName());
                    });
        }

        WorkflowTransitionRepository workflowRepoProxy() {
            return (WorkflowTransitionRepository) Proxy.newProxyInstance(
                    WorkflowTransitionRepository.class.getClassLoader(),
                    new Class<?>[]{WorkflowTransitionRepository.class},
                    (proxy, method, args) -> {
                        if ("findLatestByRequestIds".equals(method.getName())) {
                            @SuppressWarnings("unchecked")
                            List<String> requestIds = (List<String>) args[0];
                            List<WorkflowTransition> result = new ArrayList<>();
                            for (String id : requestIds) {
                                WorkflowTransition wt = latestTransitions.get(id);
                                if (wt != null) {
                                    result.add(wt);
                                }
                            }
                            return result;
                        }
                        throw new UnsupportedOperationException("Unexpected call: " + method.getName());
                    });
        }

        PlatformTransactionManager txManager() {
            return new PlatformTransactionManager() {
                @Override
                public TransactionStatus getTransaction(TransactionDefinition definition) throws TransactionException {
                    uncommittedCalls.get().clear();
                    return new SimpleTransactionStatus();
                }

                @Override
                public void commit(TransactionStatus status) throws TransactionException {
                    List<InspectionCall> pending = uncommittedCalls.get();
                    committedCalls.addAll(pending);
                    pending.clear();
                }

                @Override
                public void rollback(TransactionStatus status) throws TransactionException {
                    uncommittedCalls.get().clear();
                }
            };
        }
    }

    private InspectionCallRequestDto makeRequest(
            String vendorId,
            String companyName,
            String unitName,
            String poi,
            String poNo,
            String poSerialNo,
            String stage) {
        InspectionCallRequestDto dto = new InspectionCallRequestDto();
        dto.setVendorId(vendorId);
        dto.setCompanyName(companyName);
        dto.setUnitName(unitName);
        dto.setPlaceOfInspection(poi);
        dto.setPoNo(poNo);
        dto.setPoSerialNo(poSerialNo);
        dto.setTypeOfCall(stage);
        dto.setStatus("CREATED");
        return dto;
    }

    private InspectionCall makeExistingCall(
            String icNumber,
            String vendorId,
            String companyName,
            String unitName,
            String poi,
            String poNo,
            String poSerialNo,
            String stage,
            String status) {
        InspectionCall ic = new InspectionCall();
        ic.setIcNumber(icNumber);
        ic.setVendorId(vendorId);
        ic.setCompanyName(companyName);
        ic.setUnitName(unitName);
        ic.setPlaceOfInspection(poi);
        ic.setPoNo(poNo);
        ic.setPoSerialNo(poSerialNo);
        ic.setTypeOfCall(stage);
        ic.setStatus(status);
        return ic;
    }

    private WorkflowTransition makeTransition(String requestId, String status) {
        WorkflowTransition wt = new WorkflowTransition();
        wt.setRequestId(requestId);
        wt.setStatus(status);
        return wt;
    }

    @Test
    void blocksDuplicateActiveCall_matchingVendorUnitPoiSerialAndStage() {
        InMemoryCallStore store = new InMemoryCallStore();
        store.committedCalls.add(makeExistingCall(
                "ER-1129260001", ":1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                "60260074102063", "60260074102063/001", "Raw Material", "CREATED"));
        store.latestTransitions.put("ER-1129260001", makeTransition("ER-1129260001", "IE_SCHEDULED"));

        ErcCallDuplicateValidator validator = new ErcCallDuplicateValidator(
                store.callRepoProxy(), store.workflowRepoProxy(), store.txManager());

        InspectionCallRequestDto req = makeRequest(
                "1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                "60260074102063", "001", "Raw Material");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> validator.validateNoDuplicateActiveCall(req));
        assertEquals(AppConstant.RECORD_ALREADY_EXIST, ex.getErrorDetails().getErrorCode());
        assertFalse(ex.getMessage().contains("Exception"));
        assertFalse(ex.getMessage().contains("SQL"));
    }

    @Test
    void allowsSimultaneousCall_forDifferentUnitAndPoi() {
        InMemoryCallStore store = new InMemoryCallStore();
        store.committedCalls.add(makeExistingCall(
                "ER-1129260001", "1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                "60260074102063", "001", "Raw Material", "CREATED"));
        store.latestTransitions.put("ER-1129260001", makeTransition("ER-1129260001", "CREATED"));

        ErcCallDuplicateValidator validator = new ErcCallDuplicateValidator(
                store.callRepoProxy(), store.workflowRepoProxy(), store.txManager());

        InspectionCallRequestDto differentUnit = makeRequest(
                "1084223", "Acme Pvt Ltd", "Unit B", "POI-002",
                "60260074102063", "001", "Raw Material");

        assertDoesNotThrow(() -> validator.validateNoDuplicateActiveCall(differentUnit));
    }

    @Test
    void allowsSimultaneousCall_forDifferentPoSerialNumber() {
        InMemoryCallStore store = new InMemoryCallStore();
        store.committedCalls.add(makeExistingCall(
                "ER-1129260001", "1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                "60260074102063", "001", "Raw Material", "CREATED"));

        ErcCallDuplicateValidator validator = new ErcCallDuplicateValidator(
                store.callRepoProxy(), store.workflowRepoProxy(), store.txManager());

        InspectionCallRequestDto differentSerial = makeRequest(
                "1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                "60260074102063", "002", "Raw Material");

        assertDoesNotThrow(() -> validator.validateNoDuplicateActiveCall(differentSerial));
    }

    @Test
    void allowsSimultaneousCall_forDifferentInspectionStage() {
        InMemoryCallStore store = new InMemoryCallStore();
        store.committedCalls.add(makeExistingCall(
                "ER-1129260001", "1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                "60260074102063", "001", "Raw Material", "CREATED"));

        ErcCallDuplicateValidator validator = new ErcCallDuplicateValidator(
                store.callRepoProxy(), store.workflowRepoProxy(), store.txManager());

        InspectionCallRequestDto processCall = makeRequest(
                "1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                "60260074102063", "001", "Process");

        assertDoesNotThrow(() -> validator.validateNoDuplicateActiveCall(processCall));
    }

    @Test
    void allowsNewCall_afterTerminalStatusesAndStartedProcess() {
        InMemoryCallStore store = new InMemoryCallStore();
        List<String> nonBlockingStatuses = List.of(
                "SEND_CALL_TO_IBS", "WITHDRAW", "WITHDRAWN", "CANCELLED", "REJECTED", "CLOSED");

        ErcCallDuplicateValidator validator = new ErcCallDuplicateValidator(
                store.callRepoProxy(), store.workflowRepoProxy(), store.txManager());

        int idx = 1;
        for (String status : nonBlockingStatuses) {
            String icNo = "ER-112926000" + idx++;
            store.committedCalls.clear();
            store.latestTransitions.clear();
            store.committedCalls.add(makeExistingCall(
                    icNo, "1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                    "60260074102063", "001", "Raw Material", "CREATED"));
            store.latestTransitions.put(icNo, makeTransition(icNo, status));

            InspectionCallRequestDto req = makeRequest(
                    "1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                    "60260074102063", "001", "Raw Material");
            assertDoesNotThrow(() -> validator.validateNoDuplicateActiveCall(req),
                    "Expected terminal status " + status + " not to block");
        }

        // Process call once inspection started should allow multi-lot process call raising
        store.committedCalls.clear();
        store.latestTransitions.clear();
        store.committedCalls.add(makeExistingCall(
                "EP-1129260009", "1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                "60260074102063", "001", "Process", "CREATED"));
        store.latestTransitions.put("EP-1129260009", makeTransition("EP-1129260009", "INITIATE_INSPECTION"));

        InspectionCallRequestDto processStartedReq = makeRequest(
                "1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                "60260074102063", "001", "Process");
        assertDoesNotThrow(() -> validator.validateNoDuplicateActiveCall(processStartedReq));

        // Uninitiated Process call MUST block duplicate
        store.latestTransitions.put("EP-1129260009", makeTransition("EP-1129260009", "CREATED"));
        assertThrows(BusinessException.class, () -> validator.validateNoDuplicateActiveCall(processStartedReq));
    }

    @Test
    void concurrentDuplicateRequests_commitOneAndRejectSecond() throws Exception {
        InMemoryCallStore store = new InMemoryCallStore();
        ErcCallDuplicateValidator validator = new ErcCallDuplicateValidator(
                store.callRepoProxy(), store.workflowRepoProxy(), store.txManager());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger conflictCount = new AtomicInteger();

        Callable<Void> task = () -> {
            InspectionCallRequestDto req = makeRequest(
                    "1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                    "60260074102063", "001", "Final");
            ready.countDown();
            assertTrue(start.await(5, TimeUnit.SECONDS));
            try {
                validator.executeWithDuplicateLock(req, () -> {
                    validator.validateNoDuplicateActiveCall(req);
                    // Simulate slight DB insert latency while inside transaction
                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                    InspectionCall saved = makeExistingCall(
                            "EF-1129260001", req.getVendorId(), req.getCompanyName(),
                            req.getUnitName(), req.getPlaceOfInspection(),
                            req.getPoNo(), req.getPoSerialNo(), req.getTypeOfCall(), "CREATED");
                    store.uncommittedCalls.get().add(saved);
                    return saved;
                });
                successCount.incrementAndGet();
            } catch (BusinessException ex) {
                assertEquals(AppConstant.RECORD_ALREADY_EXIST, ex.getErrorDetails().getErrorCode());
                conflictCount.incrementAndGet();
            }
            return null;
        };

        try {
            Future<Void> f1 = pool.submit(task);
            Future<Void> f2 = pool.submit(task);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            f1.get(10, TimeUnit.SECONDS);
            f2.get(10, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, successCount.get());
        assertEquals(1, conflictCount.get());
        assertEquals(1, store.committedCalls.size());
    }

    @Test
    void concurrentRequestsForDifferentUnitsAndSerials_bothSucceed() throws Exception {
        InMemoryCallStore store = new InMemoryCallStore();
        ErcCallDuplicateValidator validator = new ErcCallDuplicateValidator(
                store.callRepoProxy(), store.workflowRepoProxy(), store.txManager());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();

        Callable<Void> unitATask = () -> {
            InspectionCallRequestDto req = makeRequest(
                    "1084223", "Acme Pvt Ltd", "Unit A", "POI-001",
                    "60260074102063", "001", "Raw Material");
            ready.countDown();
            assertTrue(start.await(5, TimeUnit.SECONDS));
            validator.executeWithDuplicateLock(req, () -> {
                validator.validateNoDuplicateActiveCall(req);
                InspectionCall saved = makeExistingCall(
                        "ER-1129260001", req.getVendorId(), req.getCompanyName(),
                        req.getUnitName(), req.getPlaceOfInspection(),
                        req.getPoNo(), req.getPoSerialNo(), req.getTypeOfCall(), "CREATED");
                store.uncommittedCalls.get().add(saved);
                return saved;
            });
            successCount.incrementAndGet();
            return null;
        };

        Callable<Void> unitBTask = () -> {
            InspectionCallRequestDto req = makeRequest(
                    "1084223", "Acme Pvt Ltd", "Unit B", "POI-002",
                    "60260074102063", "002", "Raw Material");
            ready.countDown();
            assertTrue(start.await(5, TimeUnit.SECONDS));
            validator.executeWithDuplicateLock(req, () -> {
                validator.validateNoDuplicateActiveCall(req);
                InspectionCall saved = makeExistingCall(
                        "ER-1129260002", req.getVendorId(), req.getCompanyName(),
                        req.getUnitName(), req.getPlaceOfInspection(),
                        req.getPoNo(), req.getPoSerialNo(), req.getTypeOfCall(), "CREATED");
                store.uncommittedCalls.get().add(saved);
                return saved;
            });
            successCount.incrementAndGet();
            return null;
        };

        try {
            Future<Void> f1 = pool.submit(unitATask);
            Future<Void> f2 = pool.submit(unitBTask);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            f1.get(10, TimeUnit.SECONDS);
            f2.get(10, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        assertEquals(2, successCount.get());
        assertEquals(2, store.committedCalls.size());
    }
}
