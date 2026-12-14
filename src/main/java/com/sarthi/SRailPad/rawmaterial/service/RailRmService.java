package com.sarthi.SRailPad.rawmaterial.service;

import com.sarthi.SRailPad.rawmaterial.entity.RailRmTransaction;
import com.sarthi.SRailPad.rawmaterial.repository.RailRmTransactionRepository;
import com.sarthi.constant.AppConstant;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Rail Pad Raw Material: Incoming / Consumption entered by Vendor, verified by Process IE; Ledger from verified rows.
 */
@Service
@RequiredArgsConstructor
public class RailRmService {

    public static final String INCOMING = "INCOMING";
    public static final String CONSUMPTION = "CONSUMPTION";
    public static final String PENDING = "PENDING";
    public static final String RETURNED = "RETURNED";
    public static final String VERIFIED = "VERIFIED";
    private static final Set<String> CATEGORIES = Set.of("virgin", "carbon", "silica", "nylon", "chemical");

    private final RailRmTransactionRepository repo;

    public List<RailRmTransaction> list(String txnType, String category, String vendorCode, String plantId, String status) {
        String cat = blank(category) ? null : category.trim().toLowerCase();
        List<RailRmTransaction> base;
        if (blank(vendorCode)) {
            base = cat == null ? repo.findByDeletedFalseOrderByTxnDateDescIdDesc()
                    : repo.findByDeletedFalseAndMaterialCategoryOrderByTxnDateDescIdDesc(cat);
        } else {
            base = cat == null ? repo.findByDeletedFalseAndVendorCodeIgnoreCaseOrderByTxnDateDescIdDesc(vendorCode.trim())
                    : repo.findByDeletedFalseAndVendorCodeIgnoreCaseAndMaterialCategoryOrderByTxnDateDescIdDesc(vendorCode.trim(), cat);
        }
        return base.stream()
                .filter(t -> txnType == null || txnType.equalsIgnoreCase(t.getTxnType()))
                .filter(t -> category == null || category.equalsIgnoreCase(t.getMaterialCategory()))
                .filter(t -> blank(vendorCode) || vendorCode.equalsIgnoreCase(t.getVendorCode()))
                .filter(t -> blank(plantId) || plantId.equalsIgnoreCase(t.getPlantId()))
                .filter(t -> blank(status) || status.equalsIgnoreCase(t.getStatus()))
                .collect(Collectors.toList());
    }

    public RailRmTransaction get(Long id) {
        return repo.findById(id).filter(t -> !Boolean.TRUE.equals(t.getDeleted()))
                .orElseThrow(() -> invalid("Entry not found"));
    }

    @Transactional
    public RailRmTransaction create(RailRmTransaction in, String user) {
        in.setId(null);
        validate(in, null);
        in.setStatus(PENDING);
        in.setDeleted(false);
        in.setIeRemarks(null);
        in.setVerifiedBy(null);
        in.setVerifiedAt(null);
        in.setCreatedBy(user);
        in.setUpdatedBy(user);
        return repo.save(in);
    }

    @Transactional
    public RailRmTransaction update(Long id, RailRmTransaction in, String user) {
        RailRmTransaction cur = get(id);
        if (VERIFIED.equals(cur.getStatus())) throw invalid("Verified entry is locked and cannot be edited");
        in.setTxnType(cur.getTxnType());
        in.setVendorCode(cur.getVendorCode());
        validate(in, id);
        cur.setPlantId(in.getPlantId());
        cur.setMaterialCategory(in.getMaterialCategory());
        cur.setMaterialSubType(in.getMaterialSubType());
        cur.setSpecValue(in.getSpecValue());
        cur.setSourceOfSupply(in.getSourceOfSupply());
        cur.setTxnDate(in.getTxnDate());
        cur.setInvoiceNumber(in.getInvoiceNumber());
        cur.setInvoiceDate(in.getInvoiceDate());
        cur.setEwayBillNumber(in.getEwayBillNumber());
        cur.setEwayBillDate(in.getEwayBillDate());
        cur.setTcNumber(in.getTcNumber());
        cur.setTcDate(in.getTcDate());
        cur.setUsedFor(in.getUsedFor());
        cur.setBatchRef(in.getBatchRef());
        cur.setQuantity(in.getQuantity());
        cur.setRemarks(in.getRemarks());
        if (!blank(in.getDocumentUrl())) cur.setDocumentUrl(in.getDocumentUrl());
        cur.setStatus(PENDING); // resubmitted after return
        cur.setUpdatedBy(user);
        return repo.save(cur);
    }

    @Transactional
    public void delete(Long id, String user) {
        RailRmTransaction cur = get(id);
        if (VERIFIED.equals(cur.getStatus())) throw invalid("Verified entry is locked and cannot be deleted");
        cur.setDeleted(true);
        cur.setUpdatedBy(user);
        repo.save(cur);
    }

    /** IE action: VERIFY or RETURN_TO_VENDOR */
    @Transactional
    public RailRmTransaction action(Long id, String action, String remarks, String user) {
        RailRmTransaction cur = get(id);
        if (!PENDING.equals(cur.getStatus())) throw invalid("Only pending entries can be actioned");
        if ("VERIFY".equalsIgnoreCase(action)) {
            if (CONSUMPTION.equals(cur.getTxnType())) {
                BigDecimal bal = verifiedBalance(cur.getVendorCode(), cur.getMaterialCategory(), cur.getMaterialSubType());
                if (cur.getQuantity().compareTo(bal) > 0)
                    throw invalid("Consumption " + cur.getQuantity() + " Kg exceeds verified balance " + bal + " Kg");
            }
            cur.setStatus(VERIFIED);
        } else if ("RETURN_TO_VENDOR".equalsIgnoreCase(action)) {
            if (blank(remarks)) throw invalid("Remarks are required to return the entry");
            cur.setStatus(RETURNED);
        } else {
            throw invalid("Invalid action");
        }
        cur.setIeRemarks(remarks);
        cur.setVerifiedBy(user);
        cur.setVerifiedAt(LocalDateTime.now());
        cur.setUpdatedBy(user);
        return repo.save(cur);
    }

    /** Per-category totals (verified only) and pending counts. */
    public List<Map<String, Object>> summary(String vendorCode, String plantId) {
        List<RailRmTransaction> all = list(null, null, vendorCode, plantId, null);
        List<Map<String, Object>> out = new ArrayList<>();
        for (String c : List.of("virgin", "carbon", "silica", "nylon", "chemical")) {
            BigDecimal in = BigDecimal.ZERO, used = BigDecimal.ZERO;
            long pi = 0, pc = 0;
            for (RailRmTransaction t : all) {
                if (!c.equals(t.getMaterialCategory())) continue;
                boolean inc = INCOMING.equals(t.getTxnType());
                if (VERIFIED.equals(t.getStatus())) {
                    if (inc) in = in.add(t.getQuantity()); else used = used.add(t.getQuantity());
                } else if (PENDING.equals(t.getStatus())) {
                    if (inc) pi++; else pc++;
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("category", c);
            m.put("procured", in);
            m.put("used", used);
            m.put("balance", in.subtract(used));
            m.put("pendingIncoming", pi);
            m.put("pendingConsumption", pc);
            out.add(m);
        }
        return out;
    }

    /** Chronological passbook of VERIFIED entries with running balance. */
    public List<Map<String, Object>> ledger(String category, String vendorCode, String plantId, String subType) {
        List<RailRmTransaction> rows = list(null, category, vendorCode, plantId, VERIFIED).stream()
                .filter(t -> blank(subType) || subType.equalsIgnoreCase(t.getMaterialSubType()))
                .sorted(Comparator.comparing(RailRmTransaction::getTxnDate).thenComparing(RailRmTransaction::getId))
                .collect(Collectors.toList());
        BigDecimal run = BigDecimal.ZERO;
        List<Map<String, Object>> out = new ArrayList<>();
        for (RailRmTransaction t : rows) {
            boolean inc = INCOMING.equals(t.getTxnType());
            run = inc ? run.add(t.getQuantity()) : run.subtract(t.getQuantity());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("date", t.getTxnDate());
            m.put("vendorCode", t.getVendorCode());
            m.put("subType", t.getMaterialSubType());
            m.put("type", inc ? "Incoming" : "Consumption");
            m.put("reference", inc ? t.getInvoiceNumber() : (blank(t.getBatchRef()) ? t.getUsedFor() : t.getBatchRef()));
            m.put("incoming", inc ? t.getQuantity() : BigDecimal.ZERO);
            m.put("consumed", inc ? BigDecimal.ZERO : t.getQuantity());
            m.put("balance", run);
            out.add(m);
        }
        return out;
    }

    public BigDecimal verifiedBalance(String vendorCode, String category, String subType) {
        BigDecimal bal = BigDecimal.ZERO;
        for (RailRmTransaction t : list(null, category, vendorCode, null, VERIFIED)) {
            if (!blank(subType) && !subType.equalsIgnoreCase(t.getMaterialSubType())) continue;
            bal = INCOMING.equals(t.getTxnType()) ? bal.add(t.getQuantity()) : bal.subtract(t.getQuantity());
        }
        return bal;
    }

    private void validate(RailRmTransaction t, Long id) {
        if (!INCOMING.equals(t.getTxnType()) && !CONSUMPTION.equals(t.getTxnType())) throw invalid("Invalid entry type");
        if (blank(t.getVendorCode())) throw invalid("Vendor code is required");
        if (t.getMaterialCategory() == null || !CATEGORIES.contains(t.getMaterialCategory())) throw invalid("Invalid material category");
        if (t.getTxnDate() == null) throw invalid("Date is required");
        if (t.getQuantity() == null || t.getQuantity().signum() <= 0) throw invalid("Enter valid quantity");
        long self = id == null ? -1L : id;
        if (INCOMING.equals(t.getTxnType())) {
            if (blank(t.getInvoiceNumber())) throw invalid("Invoice Number is required");
            if (repo.existsByDeletedFalseAndTxnTypeAndInvoiceNumberIgnoreCaseAndIdNot(INCOMING, t.getInvoiceNumber().trim(), self))
                throw invalid("Invoice Number already exists. Duplicate entries are not allowed.");
            if (!blank(t.getEwayBillNumber()) && repo.existsByDeletedFalseAndTxnTypeAndEwayBillNumberIgnoreCaseAndIdNot(INCOMING, t.getEwayBillNumber().trim(), self))
                throw invalid("E-way Bill Number already exists. Duplicate entries are not allowed.");
        } else {
            if (blank(t.getUsedFor())) throw invalid("Used For is required");
            BigDecimal bal = verifiedBalance(t.getVendorCode(), t.getMaterialCategory(), t.getMaterialSubType());
            if (t.getQuantity().compareTo(bal) > 0)
                throw invalid("Consumption exceeds available verified balance (" + bal + " Kg)");
        }
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }

    private static InvalidInputException invalid(String msg) {
        return new InvalidInputException(new ErrorDetails(AppConstant.INVALID_INPUT,
                AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION, msg));
    }
}
