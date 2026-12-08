package com.sarthi.railpaddrawing.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sarthi.constant.AppConstant;
import com.sarthi.entity.UserMaster;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.mapping.service.MappingAccess;
import com.sarthi.railpaddrawing.RailPadDrawingFamily;
import com.sarthi.railpaddrawing.dto.RailPadDrawingSaveRequest;
import com.sarthi.railpaddrawing.repository.RailPadDrawingWriteRepository;
import com.sarthi.railpaddrawing.service.RailPadDrawingAdminService;
import com.sarthi.railpaddrawing.service.RailPadDrawingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RailPadDrawingAdminServiceImpl implements RailPadDrawingAdminService {

    private static final Set<String> FAMILIES = Set.of("GRSP", "CGRSP", "NCRGRSP");

    private final RailPadDrawingWriteRepository repository;
    private final RailPadDrawingService readService;
    private final MappingAccess access;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public long save(RailPadDrawingFamily family, Long id, RailPadDrawingSaveRequest r) {
        UserMaster user = access.requireAdmin();
        Map<String, Object> values = values(family, r);
        Map<String, Object> old = id == null ? null : repository.findForUpdate(family, id);
        if (id != null && old == null) throw invalid("Record not found");

        if (family.codeColumn() != null) {
            String code = (String) values.get(family.codeColumn());
            Long padTypeId = (Long) values.get("pad_type_id");
            if (repository.codeExists(family, code, padTypeId, id)) throw invalid(code + " already exists");
            String oldCode = old == null ? null : (String) old.get(family.codeColumn());
            if (oldCode != null && !oldCode.trim().equalsIgnoreCase(code) && repository.drawingUsedByCalls(oldCode)) {
                throw invalid(oldCode + " is used on calls and cannot be renamed – add a new drawing and deactivate this one");
            }
        }

        String by = user.getEmployeeCode() != null ? user.getEmployeeCode() : String.valueOf(user.getUserId());
        long recordId;
        if (id == null) {
            recordId = repository.insert(family, values, by);
        } else {
            repository.update(family, id, values, by);
            recordId = id;
        }
        repository.history(family, recordId, id == null ? "ADD" : "EDIT", json(old), json(values),
                user.getUserId(), user.getEmployeeCode(), user.getUsername());
        readService.evictCache();
        return recordId;
    }

    @Override
    @Transactional
    public void setActive(RailPadDrawingFamily family, long id, boolean active) {
        UserMaster user = access.requireAdmin();
        Map<String, Object> old = repository.findForUpdate(family, id);
        if (old == null) throw invalid("Record not found");
        String by = user.getEmployeeCode() != null ? user.getEmployeeCode() : String.valueOf(user.getUserId());
        repository.setActive(family, id, active, by);
        repository.history(family, id, active ? "ACTIVATE" : "DEACTIVATE", json(old), json(Map.of("active", active)),
                user.getUserId(), user.getEmployeeCode(), user.getUsername());
        readService.evictCache();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> history(String family, int page, int size) {
        access.requireAdmin();
        int limit = Math.min(Math.max(size, 1), 200);
        return repository.historyPage(family, limit, Math.max(page, 0) * limit);
    }

    /** Required fields per family, trimmed; only the family's own columns. */
    private static Map<String, Object> values(RailPadDrawingFamily family, RailPadDrawingSaveRequest r) {
        if (r == null) throw invalid("Details are required");
        Map<String, Object> v = new LinkedHashMap<>();
        switch (family) {
            case PAD_TYPE -> {
                v.put("name", required(r.name(), "Pad type name"));
                String fam = required(r.family(), "Family").toUpperCase();
                if (!FAMILIES.contains(fam)) throw invalid("Family must be GRSP, CGRSP or NCRGRSP");
                v.put("family", fam);
                v.put("thickness_mm", positive(r.thicknessMm(), "Thickness (mm)"));
            }
            case GRSP, CGRSP -> {
                if (r.padTypeId() == null) throw invalid("Pad type is required");
                v.put("pad_type_id", r.padTypeId());
                String dwg = required(r.drawingNo(), "Drawing No.");
                v.put("drawing_no", dwg);
                v.put("label", blankToNull(r.label()) != null ? r.label().trim() : dwg);
                v.put("max_weight_g", r.maxWeightG() == null ? null : positive(r.maxWeightG(), "Max weight (g)"));
                v.put("weight_test", r.weightTest() == null || r.weightTest() ? 1 : 0);
            }
            case NCRGRSP -> {
                String code = required(r.code(), "Drawing code");
                v.put("code", code);
                v.put("label", blankToNull(r.label()) != null ? r.label().trim() : code);
                boolean six = Boolean.TRUE.equals(r.is6mm());
                boolean ten = Boolean.TRUE.equals(r.is10mm());
                if (!six && !ten) throw invalid("Select 6 mm and / or 10 mm");
                v.put("is_6mm", six ? 1 : 0);
                v.put("is_10mm", ten ? 1 : 0);
            }
            case NCRGRSP_PART -> {
                v.put("drawing_id", r.drawingId());
                v.put("part_drawing_no", required(r.partDrawingNo(), "Sub drawing No."));
                int qty = r.qtyPerSet() == null ? 0 : r.qtyPerSet();
                if (r.drawingId() != null && qty <= 0) throw invalid("Qty per set must be more than 0");
                if (qty < 0) throw invalid("Qty per set cannot be negative");
                v.put("qty_per_set", qty);
                v.put("description", blankToNull(r.description()));
            }
        }
        v.put("sort_order", r.sortOrder() == null ? 0 : r.sortOrder());
        return v;
    }

    private String json(Object o) {
        if (o == null) return null;
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }

    private static String required(String s, String field) {
        String v = blankToNull(s);
        if (v == null) throw invalid(field + " is required");
        return v;
    }

    private static BigDecimal positive(BigDecimal n, String field) {
        if (n == null || n.signum() <= 0) throw invalid(field + " must be more than 0");
        return n;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(new ErrorDetails(AppConstant.INVALID_INPUT, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION, message));
    }
}
