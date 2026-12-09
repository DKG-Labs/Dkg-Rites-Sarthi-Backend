package com.sarthi.rejectioncharge.service.Impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.entity.UserMaster;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.rejectioncharge.dto.RejectionTestChargeDto;
import com.sarthi.rejectioncharge.entity.CallRejectionTestCharge;
import com.sarthi.rejectioncharge.repository.CallRejectionTestChargeRepository;
import com.sarthi.rejectioncharge.service.RejectionTestChargeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class RejectionTestChargeServiceImpl implements RejectionTestChargeService {

    private static final Set<String> PRODUCTS = Set.of("ERC", "SLEEPER", "RAILPAD");
    /** Any IE role: "IE", "Main IE", "Process IE", "Sleeper Process IE", Rail Pad IE roles. */
    private static final Pattern IE_ROLE = Pattern.compile("\\bIE\\b");
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    static final String REJECTION_CHARGES = "REJECTION_CHARGES";

    private final CallRejectionTestChargeRepository repository;
    private final com.sarthi.service.WorkflowService workflowService;
    private final com.sarthi.repository.rawmaterial.InspectionCallRepository inspectionCallRepository;
    private final com.sarthi.repository.VendorFinancialLiabilityRepository vendorFinancialLiabilityRepository;

    @Override
    @Transactional
    public RejectionTestChargeDto save(RejectionTestChargeDto dto) {
        UserMaster user = currentIe();
        String callNumber = requireText(dto.getCallNumber(), "Call number is required.");
        String product = requireText(dto.getProductType(), "Product type is required.").toUpperCase();
        if (!PRODUCTS.contains(product)) throw invalid("Product type must be ERC, SLEEPER or RAILPAD.");
        BigDecimal amount = dto.getTestCharges();
        if (amount == null || amount.signum() < 0) throw invalid("Test charges must be 0 or more.");

        String userId = String.valueOf(user.getUserId());
        LocalDateTime now = LocalDateTime.now(IST);
        CallRejectionTestCharge row = repository.findByCallNumber(callNumber).orElseGet(() -> {
            CallRejectionTestCharge fresh = new CallRejectionTestCharge();
            fresh.setCallNumber(callNumber);
            fresh.setCreatedBy(userId);
            fresh.setCreatedAt(now);
            return fresh;
        });
        if (row.getId() != null) {
            row.setUpdatedBy(userId);
            row.setUpdatedAt(now);
        }
        row.setProductType(product);
        row.setTestCharges(amount.setScale(2, RoundingMode.HALF_UP));
        row.setRemarks(dto.getRemarks() == null || dto.getRemarks().isBlank() ? null : dto.getRemarks().trim());
        repository.save(row);
        log.info("Rejection test charges for call {} set to Rs {} by user {}", callNumber, row.getTestCharges(), userId);
        if ("ERC".equals(product)) recordErcRejectionLiability(callNumber, row.getTestCharges(), userId);
        return toDto(row);
    }

    /**
     * ERC rejected call: pending REJECTION_CHARGES liability = material value x slab rate % + test charges
     * (before GST; Payment Details adds 18%). Blocks call raising until RITES Finance approves the payment.
     */
    private void recordErcRejectionLiability(String callNumber, BigDecimal testCharges, String userId) {
        com.sarthi.dto.PoItemCalculationDto po = workflowService.getPoItemCalculationDetails(callNumber, null, null);
        double materialValue = po.getMaterialValue() == null ? 0.0 : po.getMaterialValue().doubleValue();
        double poTotal = po.getPoTotalValue() == null ? 0.0 : po.getPoTotalValue().doubleValue();
        BigDecimal amount = BigDecimal.valueOf(com.sarthi.rejectioncharge.util.InspectionChargeSlab
                .rejectionChargeBeforeGst(materialValue, poTotal, testCharges.doubleValue())).setScale(2, RoundingMode.HALF_UP);

        String vendorId = inspectionCallRepository.findFirstByIcNumber(callNumber)
                .map(c -> c.getVendorId() == null ? "" : c.getVendorId().replace(":", "").trim()).orElse("");
        com.sarthi.entity.VendorFinancialLiability liability = vendorFinancialLiabilityRepository.findByCallNumber(callNumber)
                .orElseGet(com.sarthi.entity.VendorFinancialLiability::new);
        if (liability.getId() != null && !REJECTION_CHARGES.equals(liability.getLiabilityType())) {
            log.warn("Call {} already has a {} liability; rejection liability not recorded", callNumber, liability.getLiabilityType());
            return;
        }
        liability.setCallNumber(callNumber);
        liability.setVendorCode(vendorId);
        liability.setLiabilityType(REJECTION_CHARGES);
        liability.setAmount(amount);
        if (liability.getId() == null) {
            liability.setPaymentStatus("PENDING");
            liability.setCreatedBy(userId);
        }
        liability.setUpdatedBy(userId);
        vendorFinancialLiabilityRepository.save(liability);
        log.info("Rejection liability Rs {} (before GST) recorded for call {} vendor {}", amount, callNumber, vendorId);
    }

    @Override
    public RejectionTestChargeDto get(String callNumber) {
        String call = requireText(callNumber, "Call number is required.");
        return repository.findByCallNumber(call).map(this::toDto).orElseGet(() -> {
            RejectionTestChargeDto empty = new RejectionTestChargeDto();
            empty.setCallNumber(call);
            return empty;
        });
    }

    @Override
    public Map<String, BigDecimal> testChargesByCall(Collection<String> callNumbers) {
        Map<String, BigDecimal> out = new HashMap<>();
        if (callNumbers == null || callNumbers.isEmpty()) return out;
        repository.findByCallNumberIn(callNumbers)
                .forEach(r -> out.put(r.getCallNumber().trim().toUpperCase(), r.getTestCharges()));
        return out;
    }

    private RejectionTestChargeDto toDto(CallRejectionTestCharge row) {
        RejectionTestChargeDto dto = new RejectionTestChargeDto();
        dto.setCallNumber(row.getCallNumber());
        dto.setProductType(row.getProductType());
        dto.setTestCharges(row.getTestCharges());
        dto.setRemarks(row.getRemarks());
        return dto;
    }

    private static UserMaster currentIe() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserMaster user)) throw invalid("Please log in again.");
        if (user.getRoleName() == null || !IE_ROLE.matcher(user.getRoleName()).find()) {
            throw invalid("Only the Inspecting Engineer can enter test charges.");
        }
        return user;
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) throw invalid(message);
        return value.trim();
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(new ErrorDetails(AppConstant.ERROR_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION, message));
    }
}
