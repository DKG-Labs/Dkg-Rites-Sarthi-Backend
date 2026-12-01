package com.sarthi.service.Impl;

import com.sarthi.dto.IcDtos.InspectionCallRequestDto;
import com.sarthi.entity.CallCancellationDetail;
import com.sarthi.entity.VendorFinancialLiability;
import com.sarthi.entity.rawmaterial.InspectionCall;
import com.sarthi.exception.BusinessException;
import com.sarthi.repository.CallCancellationDetailRepository;
import com.sarthi.repository.VendorFinancialLiabilityRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.service.WorkflowService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkflowServicePaymentBlockTest {
    private static final String VENDOR_CODE = "VENDOR-1";
    private static final String BLOCKED_POI = "POI-UNIT-1";

    private final CallCancellationDetailRepository cancellationRepository =
            mock(CallCancellationDetailRepository.class);
    private final VendorFinancialLiabilityRepository liabilityRepository =
            mock(VendorFinancialLiabilityRepository.class);
    private final InspectionCallRepository inspectionCallRepository =
            mock(InspectionCallRepository.class);
    private final WorkflowServiceImpl workflowService = new WorkflowServiceImpl();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(workflowService, "callCancellationDetailRepository", cancellationRepository);
        ReflectionTestUtils.setField(workflowService, "vendorFinancialLiabilityRepository", liabilityRepository);
        ReflectionTestUtils.setField(workflowService, "inspectionCallRepository", inspectionCallRepository);

        CallCancellationDetail cancellation = new CallCancellationDetail();
        cancellation.setCallNumber("ERC-CALL-1");
        cancellation.setVendorCode(VENDOR_CODE);
        cancellation.setCancellationBasis("CHARGEABLE");
        cancellation.setFinalCancellationCharges(new BigDecimal("100.00"));
        when(cancellationRepository.findByVendorCode(VENDOR_CODE)).thenReturn(List.of(cancellation));

        VendorFinancialLiability liability = new VendorFinancialLiability();
        liability.setCallNumber("ERC-CALL-1");
        liability.setVendorCode(VENDOR_CODE);
        liability.setAmount(new BigDecimal("100.00"));
        liability.setPaymentStatus("PENDING");
        when(liabilityRepository.findByVendorCode(VENDOR_CODE)).thenReturn(List.of(liability));

        InspectionCall call = new InspectionCall();
        call.setIcNumber("ERC-CALL-1");
        call.setVendorId(VENDOR_CODE);
        call.setPlaceOfInspection(BLOCKED_POI);
        when(inspectionCallRepository.findByIcNumberIn(anyList())).thenReturn(List.of(call));
    }

    @Test
    void pendingCancellationChargeBlocksOnlyItsPlaceOfInspection() {
        assertTrue(workflowService.isPlantBlockedForCallRaising(BLOCKED_POI, VENDOR_CODE));
        assertFalse(workflowService.isPlantBlockedForCallRaising("POI-UNIT-2", VENDOR_CODE));
        assertFalse(workflowService.isPlantBlockedForCallRaising(BLOCKED_POI, "VENDOR-2"));
    }

    @Test
    void lookupFailureIsNotTreatedAsAnUnblockedUnit() {
        doThrow(new IllegalStateException("database unavailable"))
                .when(cancellationRepository).findByVendorCode(VENDOR_CODE);

        assertThrows(IllegalStateException.class,
                () -> workflowService.isPlantBlockedForCallRaising(BLOCKED_POI, VENDOR_CODE));
    }

    @Test
    void processAndFinalCallsAreRejectedForBlockedPoi() {
        WorkflowService blockedWorkflow = mock(WorkflowService.class);
        when(blockedWorkflow.isPlantBlockedForCallRaising(BLOCKED_POI, VENDOR_CODE)).thenReturn(true);
        InspectionCallRequestDto request = new InspectionCallRequestDto();
        request.setVendorId(VENDOR_CODE);
        request.setPlaceOfInspection(BLOCKED_POI);

        InspectionCallServiceImpl rawMaterialService = new InspectionCallServiceImpl(
                null, null, null, null, null, null, blockedWorkflow, null, null);
        assertThrows(BusinessException.class,
                () -> rawMaterialService.createInspectionCall(request, null));

        ProcessInspectionCallServiceImpl processService = new ProcessInspectionCallServiceImpl(
                null, null, null, null, null, blockedWorkflow, null);
        assertThrows(BusinessException.class,
                () -> processService.createProcessInspectionCall(request, List.of()));

        FinalInspectionCallServiceImpl finalService = new FinalInspectionCallServiceImpl();
        ReflectionTestUtils.setField(finalService, "workflowService", blockedWorkflow);
        assertThrows(BusinessException.class,
                () -> finalService.createFinalInspectionCall(request, null, List.of()));
        verify(blockedWorkflow, org.mockito.Mockito.times(3))
                .isPlantBlockedForCallRaising(BLOCKED_POI, VENDOR_CODE);
    }
}