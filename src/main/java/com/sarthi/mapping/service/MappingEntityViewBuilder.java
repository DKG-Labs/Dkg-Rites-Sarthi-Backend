package com.sarthi.mapping.service;

import com.sarthi.mapping.MappingValidationException;
import com.sarthi.mapping.dto.MappingDtos.EntityView;
import com.sarthi.mapping.dto.MappingDtos.Field;
import com.sarthi.mapping.dto.MappingDtos.Row;
import com.sarthi.mapping.model.MappingCategory;
import com.sarthi.mapping.model.MappingProduct;
import com.sarthi.mapping.model.MappingSnapshot;
import com.sarthi.mapping.model.MappingSnapshot.Emp;
import com.sarthi.mapping.model.MappingSnapshot.Plant;
import com.sarthi.mapping.model.MappingSnapshot.PlantLink;
import com.sarthi.mapping.model.MappingStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 360° view: everything linked to one employee, plant or RIO. */
@Component
@RequiredArgsConstructor
public class MappingEntityViewBuilder {

    private static final java.time.format.DateTimeFormatter WHEN = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final MappingRegisterBuilder registerBuilder;
    private final com.sarthi.mapping.repository.MappingAuditRepository mappingAuditRepository;

    public EntityView build(MappingSnapshot snap, String type, String id, String product) {
        String t = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
        return switch (t) {
            case "EMP" -> emp(snap, id);
            case "PLANT" -> plant(snap, MappingProduct.of(product), id);
            case "RIO" -> rio(snap, MappingSnapshot.rioCode(id));
            default -> throw new MappingValidationException("Choose Employee, Plant or RIO.");
        };
    }

    private EntityView emp(MappingSnapshot snap, String id) {
        Emp e = MappingPairs.emp(snap, id);
        if (e == null) throw new MappingValidationException("Employee " + id + " is not an IE or Controlling Manager.");
        List<Field> f = new ArrayList<>();
        f.add(field("Role", e.roles().isEmpty() ? List.of() : List.of(String.join(", ", e.roles()))));
        f.add(field("RIO", rioList(e.rio())));
        if (e.isIe()) {
            Emp cm = e.cmUserId() == null ? null : snap.emps().get(e.cmUserId());
            f.add(field("Controlling Manager", e.cmUserId() == null ? List.of() : List.of(cm == null ? "User " + e.cmUserId() : cm.label())));
            f.add(field("CM history", cmHistory(snap, e)));
            f.add(field("Main IE plants", plantsOf(snap, e, MappingCategory.MAIN_IE)));
            f.add(field("Process IE plants", plantsOf(snap, e, MappingCategory.PROCESS_IE)));
        }
        if (e.isCm()) {
            List<String> ies = snap.users().stream().filter(u -> e.userId().equals(u.cmUserId())).map(Emp::label).toList();
            f.add(field("Mapped IEs", ies));
        }
        return new EntityView("EMP", id, e.label(), f);
    }

    private EntityView plant(MappingSnapshot snap, MappingProduct product, String id) {
        Plant p = MappingPairs.plant(snap, product, id);
        if (p == null) throw new MappingValidationException("Plant " + id + " was not found.");
        List<Field> f = new ArrayList<>();
        f.add(field("Product", List.of(product.label())));
        f.add(field("Vendor", text(p.company())));
        f.add(field("Vendor code", text(p.vendorCode())));
        f.add(field("Pincode", text(p.pinCode())));
        f.add(field("RIO", rioList(p.rio())));
        f.add(field("Main IE", iesOf(snap, p, MappingCategory.MAIN_IE)));
        f.add(field("Process IEs", iesOf(snap, p, MappingCategory.PROCESS_IE)));
        if (!p.inMaster()) f.add(field("Note", List.of("Not in plant master (only found in mapping rows)")));
        return new EntityView("PLANT", id, p.label(), f);
    }

    private EntityView rio(MappingSnapshot snap, String rio) {
        if (!MappingSnapshot.RIOS.contains(rio)) throw new MappingValidationException("Unknown RIO.");
        List<Field> f = new ArrayList<>();
        f.add(field("CMs", snap.users().stream().filter(e -> e.isCm() && rio.equals(e.rio())).map(Emp::label).toList()));
        f.add(field("IEs", snap.users().stream().filter(e -> e.isIe() && rio.equals(e.rio())).map(Emp::label).toList()));
        for (MappingProduct p : MappingProduct.values()) {
            long n = snap.plants().values().stream().filter(x -> x.inMaster() && x.product() == p && rio.equals(x.rio())).count();
            f.add(field(p.label() + " plants", List.of(n + " plants")));
        }
        f.add(field("Completion", List.of(completion(snap, rio) + "% of mappings complete")));
        return new EntityView("RIO", rio, rio, f);
    }

    private int completion(MappingSnapshot snap, String rio) {
        int total = 0;
        int done = 0;
        for (MappingCategory c : MappingCategory.values()) {
            for (Row r : registerBuilder.rows(snap, c, null)) {
                if (!rio.equals(r.rio())) continue;
                total++;
                if (MappingStatus.COMPLETED.code().equals(r.status())) done++;
            }
        }
        return total == 0 ? 0 : Math.round(done * 100f / total);
    }

    /** Every CM change of this IE, newest first: "dd/MM/yyyy HH:mm: old CM -> new CM (by, screen)". */
    private List<String> cmHistory(MappingSnapshot snap, Emp e) {
        List<String> out = new ArrayList<>();
        for (var a : mappingAuditRepository.findTop50ByCategoryAndEntityBOrderByChangedAtDescIdDesc(
                MappingCategory.CM_IE.code(), e.userId().toString())) {
            String when = a.getChangedAt() == null ? "" : a.getChangedAt().format(WHEN);
            out.add(when + ": " + cmLabel(snap, a.getPrevId()) + " → " + cmLabel(snap, a.getNewId())
                    + " (by " + a.getChangedBy() + (a.getSource() == null ? "" : ", " + a.getSource()) + ")");
        }
        return out;
    }

    private static String cmLabel(MappingSnapshot snap, String userId) {
        if (userId == null || userId.isBlank()) return "No CM";
        Emp cm = MappingPairs.emp(snap, userId);
        return cm == null ? "User " + userId : cm.label();
    }

    private static List<String> plantsOf(MappingSnapshot snap, Emp e, MappingCategory category) {
        List<String> out = new ArrayList<>();
        for (PlantLink l : snap.links()) {
            if (l.category() != category || !e.userId().equals(l.ieUserId())) continue;
            Plant p = snap.plants().get(l.plantRef());
            out.add(l.product().label() + ": " + (p == null ? l.plantKey() : p.label()));
        }
        return out;
    }

    private static List<String> iesOf(MappingSnapshot snap, Plant p, MappingCategory category) {
        List<String> out = new ArrayList<>();
        for (PlantLink l : snap.links()) {
            if (l.category() != category || !l.plantRef().equals(p.ref())) continue;
            Emp ie = snap.emps().get(l.ieUserId());
            out.add(ie == null ? "User " + l.ieUserId() : ie.label() + (ie.rio().isEmpty() ? "" : " (" + ie.rio() + ")"));
        }
        return out;
    }

    private static List<String> rioList(String rio) {
        return rio == null || rio.isEmpty() ? List.of() : List.of(rio);
    }

    private static List<String> text(String s) {
        return s == null || s.isBlank() ? List.of() : List.of(s);
    }

    private static Field field(String label, List<String> values) {
        return new Field(label, values);
    }
}
