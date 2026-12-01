package com.sarthi.mapping.service;

import com.sarthi.entity.UserMaster;
import com.sarthi.mapping.entity.MappingAudit;
import com.sarthi.mapping.model.MappingCategory;
import com.sarthi.mapping.repository.MappingAuditRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Keeps the history of a user's Controlling Manager in mapping_audit (category cmie, entity_b = IE user id),
 * whichever screen changes it. Call it with the CM before and after the change; equal values are not recorded.
 */
@Component
@RequiredArgsConstructor
public class CmHistoryRecorder {

    public static final String SOURCE_MAPPING_MGMT = "MAPPING_MGMT";
    public static final String SOURCE_ADMIN_MAPPING = "ADMIN_MAPPING";
    public static final String SOURCE_USER_FORM = "USER_FORM";

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final MappingAuditRepository mappingAuditRepository;

    public void record(Integer ieUserId, Integer oldCmUserId, Integer newCmUserId, String source, String remarks) {
        if (ieUserId == null || Objects.equals(oldCmUserId, newCmUserId)) return;
        mappingAuditRepository.save(row(ieUserId, oldCmUserId, newCmUserId, source, remarks, currentUser()));
    }

    /** Many IEs moved to one CM in one save: one saveAll. Call before changing controllingManagerId. */
    public void recordAll(java.util.Collection<UserMaster> ies, Integer newCmUserId, String source) {
        String by = currentUser();
        java.util.List<MappingAudit> rows = ies.stream()
                .filter(ie -> ie.getUserId() != null && !Objects.equals(ie.getControllingManagerId(), newCmUserId))
                .map(ie -> row(ie.getUserId(), ie.getControllingManagerId(), newCmUserId, source, null, by))
                .toList();
        if (!rows.isEmpty()) mappingAuditRepository.saveAll(rows);
    }

    private static MappingAudit row(Integer ieUserId, Integer oldCmUserId, Integer newCmUserId, String source, String remarks, String by) {
        MappingAudit a = new MappingAudit();
        a.setCategory(MappingCategory.CM_IE.code());
        a.setEntityA(String.valueOf(newCmUserId != null ? newCmUserId : oldCmUserId));
        a.setEntityB(String.valueOf(ieUserId));
        a.setAction(action(oldCmUserId, newCmUserId));
        a.setPrevId(oldCmUserId == null ? null : oldCmUserId.toString());
        a.setNewId(newCmUserId == null ? null : newCmUserId.toString());
        a.setPrevValue(oldCmUserId == null ? "—" : "CM " + oldCmUserId);
        a.setNewValue(newCmUserId == null ? "—" : "CM " + newCmUserId);
        a.setRemarks(remarks);
        a.setSource(source);
        a.setChangedBy(by);
        a.setChangedAt(LocalDateTime.now(IST));
        return a;
    }

    private static String action(Integer oldCm, Integer newCm) {
        if (oldCm == null) return MappingWriter.CREATE;
        return newCm == null ? MappingWriter.DEACTIVATE : MappingWriter.REPLACE;
    }

    /** Employee code from the JWT; "system" when there is no signed-in user (e.g. a job). */
    private static String currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserMaster u) {
            return u.getEmployeeCode() != null ? u.getEmployeeCode() : String.valueOf(u.getUserId());
        }
        return "system";
    }
}
