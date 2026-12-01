package com.sarthi.mapping.service;

import com.sarthi.mapping.dto.MappingDtos.Assigned;
import com.sarthi.mapping.dto.MappingDtos.LinkRef;
import com.sarthi.mapping.dto.MappingDtos.Row;
import com.sarthi.mapping.model.MappingCategory;
import com.sarthi.mapping.model.MappingProduct;
import com.sarthi.mapping.model.MappingSnapshot;
import com.sarthi.mapping.model.MappingSnapshot.Emp;
import com.sarthi.mapping.model.MappingSnapshot.Plant;
import com.sarthi.mapping.model.MappingSnapshot.PlantLink;
import com.sarthi.mapping.model.MappingStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns the snapshot into register rows (one per entity) with a status:
 * Completed, Pending (nothing mapped), Partial (fewer than {@link #MIN_PROCESS_IES} Process IEs) or
 * Conflict (different RIOs, more than one active Main IE / CM, plant without RIO, plant not in master).
 */
@Component
public class MappingRegisterBuilder {

    public static final int MIN_PROCESS_IES = 2;

    public List<Row> rows(MappingSnapshot snap, MappingCategory category, MappingProduct product) {
        return switch (category) {
            case EMP_RIO -> empRioRows(snap);
            case PLANT_RIO -> plantRioRows(snap, product);
            case CM_IE -> cmIeRows(snap);
            case MAIN_IE, PROCESS_IE -> plantIeRows(snap, category, product);
        };
    }

    private List<Row> empRioRows(MappingSnapshot snap) {
        List<Row> rows = new ArrayList<>();
        for (Emp e : snap.users()) {
            if (!e.isIe() && !e.isCm()) continue;
            boolean hasRio = !e.rio().isEmpty();
            rows.add(row(MappingCategory.EMP_RIO, null, "EMP", e.userId().toString(), e.label(), String.join(", ", e.roles()),
                    e.rio(), hasRio ? List.of(rioAssigned(e.rio())) : List.of(),
                    hasRio ? MappingStatus.COMPLETED : MappingStatus.PENDING, "", List.of()));
        }
        return rows;
    }

    private List<Row> plantRioRows(MappingSnapshot snap, MappingProduct product) {
        List<Row> rows = new ArrayList<>();
        for (Plant p : snap.plants().values()) {
            if (!p.inMaster() || !matches(p, product)) continue;
            boolean hasRio = !p.rio().isEmpty();
            rows.add(row(MappingCategory.PLANT_RIO, p.product(), "PLANT", p.key(), p.label(), p.detail(), p.rio(),
                    hasRio ? List.of(rioAssigned(p.rio())) : List.of(),
                    hasRio ? MappingStatus.COMPLETED : MappingStatus.PENDING,
                    hasRio ? "" : "Plant has no RIO", List.of()));
        }
        return rows;
    }

    private List<Row> cmIeRows(MappingSnapshot snap) {
        List<Row> rows = new ArrayList<>();
        for (Emp ie : snap.users()) {
            if (!ie.isIe()) continue;
            Emp cm = ie.cmUserId() == null ? null : snap.emps().get(ie.cmUserId());
            MappingStatus status = MappingStatus.COMPLETED;
            String reason = "";
            List<Assigned> assigned = new ArrayList<>();
            List<LinkRef> fix = new ArrayList<>();
            if (ie.cmUserId() == null) {
                status = MappingStatus.PENDING;
            } else {
                assigned.add(new Assigned(ie.cmUserId().toString(), cm == null ? "User " + ie.cmUserId() : cm.label(), cm == null ? "" : cm.rio()));
                fix.add(new LinkRef(ie.cmUserId().toString(), ie.userId().toString(), "CM " + (cm == null ? ie.cmUserId() : cm.empCode())));
                reason = cmConflict(ie, cm);
                if (!reason.isEmpty()) status = MappingStatus.CONFLICT;
            }
            rows.add(row(MappingCategory.CM_IE, null, "EMP", ie.userId().toString(), ie.label(), String.join(", ", ie.roles()),
                    ie.rio(), assigned, status, reason, status == MappingStatus.CONFLICT ? fix : List.of()));
        }
        return rows;
    }

    private static String cmConflict(Emp ie, Emp cm) {
        if (cm == null || !cm.isCm()) return "Mapped CM is not an active Controlling Manager";
        if (rioMismatch(ie.rio(), cm.rio())) return "RIO mismatch (IE " + ie.rio() + " vs CM " + cm.rio() + ")";
        return "";
    }

    private List<Row> plantIeRows(MappingSnapshot snap, MappingCategory category, MappingProduct product) {
        Map<String, List<PlantLink>> linksByPlant = new HashMap<>();
        for (PlantLink l : snap.links()) {
            if (l.category() == category) linksByPlant.computeIfAbsent(l.plantRef(), k -> new ArrayList<>()).add(l);
        }
        List<Row> rows = new ArrayList<>();
        for (Plant p : snap.plants().values()) {
            if (!matches(p, product)) continue;
            List<PlantLink> links = linksByPlant.getOrDefault(p.ref(), List.of());
            if (!p.inMaster() && links.isEmpty()) continue;
            rows.add(plantIeRow(snap, category, p, links));
        }
        return rows;
    }

    private Row plantIeRow(MappingSnapshot snap, MappingCategory category, Plant p, List<PlantLink> links) {
        List<Assigned> assigned = new ArrayList<>();
        List<LinkRef> mismatched = new ArrayList<>();
        List<LinkRef> all = new ArrayList<>();
        java.util.Set<Integer> seenIes = new java.util.HashSet<>();
        for (PlantLink l : links) {
            // Old data has the same IE + plant saved twice; show it once (removing it deletes every copy)
            if (!seenIes.add(l.ieUserId())) continue;
            Emp ie = snap.emps().get(l.ieUserId());
            String ieRio = ie == null ? "" : ie.rio();
            String label = ie == null ? "User " + l.ieUserId() : ie.label();
            assigned.add(new Assigned(l.ieUserId().toString(), label, ieRio));
            LinkRef ref = new LinkRef(p.key(), l.ieUserId().toString(), ie == null ? l.ieUserId().toString() : ie.empCode());
            all.add(ref);
            if (rioMismatch(p.rio(), ieRio)) mismatched.add(ref);
        }
        int ieCount = seenIes.size();
        String reason = plantIeConflict(category, p, ieCount, all, mismatched, snap);
        MappingStatus status;
        if (!reason.isEmpty()) status = MappingStatus.CONFLICT;
        else if (ieCount == 0) status = MappingStatus.PENDING;
        else if (category == MappingCategory.PROCESS_IE && ieCount < MIN_PROCESS_IES) status = MappingStatus.PARTIAL;
        else status = MappingStatus.COMPLETED;
        if (status == MappingStatus.PARTIAL) reason = ieCount + " of " + MIN_PROCESS_IES + " Process IEs";
        // Several Main IEs: offer every one, the admin decides which stays; otherwise only the IEs in the wrong RIO
        boolean multipleMain = category == MappingCategory.MAIN_IE && ieCount > 1;
        List<LinkRef> fix = status != MappingStatus.CONFLICT ? List.of() : (multipleMain || mismatched.isEmpty() ? all : mismatched);
        return row(category, p.product(), "PLANT", p.key(), p.inMaster() ? p.label() : p.key(), p.detail(), p.rio(),
                assigned, status, reason, fix);
    }

    /** Every problem of the plant in one sentence, naming the IEs and their RIOs. */
    private static String plantIeConflict(MappingCategory category, Plant p, int ieCount, List<LinkRef> all,
                                          List<LinkRef> mismatched, MappingSnapshot snap) {
        if (ieCount == 0) return "";
        if (!p.inMaster()) return "Plant not found in plant master";
        if (p.rio().isEmpty()) return "Plant has no RIO";
        List<String> parts = new ArrayList<>();
        if (category == MappingCategory.MAIN_IE && ieCount > 1) {
            parts.add(ieCount + " active Main IEs: " + iesWithRio(all, snap) + " (only one allowed)");
        }
        if (!mismatched.isEmpty()) {
            parts.add("RIO mismatch with " + iesWithRio(mismatched, snap) + "; plant is " + p.rio());
        }
        return String.join(". ", parts);
    }

    private static String iesWithRio(List<LinkRef> refs, MappingSnapshot snap) {
        List<String> out = new ArrayList<>();
        for (LinkRef r : refs) {
            Emp ie = snap.emps().get(Integer.valueOf(r.b()));
            out.add(r.label() + " (" + (ie == null || ie.rio().isEmpty() ? "no RIO" : ie.rio()) + ")");
        }
        return String.join(", ", out);
    }

    /** Both RIOs known and different. A missing RIO is reported separately, not as a mismatch. */
    static boolean rioMismatch(String a, String b) {
        return !a.isEmpty() && !b.isEmpty() && !a.equals(b);
    }

    private static boolean matches(Plant p, MappingProduct product) {
        return product == null || p.product() == product;
    }

    private static Assigned rioAssigned(String rio) {
        return new Assigned(rio, rio, rio);
    }

    private static Row row(MappingCategory c, MappingProduct product, String type, String id, String name, String sub, String rio,
                           List<Assigned> assigned, MappingStatus status, String reason, List<LinkRef> fix) {
        return new Row(c.code(), product == null ? null : product.name(), type, id, name, sub == null ? "" : sub,
                rio == null ? "" : rio, assigned, status.code(), reason, fix);
    }
}
