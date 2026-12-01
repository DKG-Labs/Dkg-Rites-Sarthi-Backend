package com.sarthi.mapping.service;

import com.sarthi.mapping.dto.MappingDtos.Anchor;
import com.sarthi.mapping.dto.MappingDtos.Candidate;
import com.sarthi.mapping.dto.MappingDtos.Candidates;
import com.sarthi.mapping.dto.MappingDtos.Option;
import com.sarthi.mapping.model.MappingCategory;
import com.sarthi.mapping.model.MappingCategory.EntityType;
import com.sarthi.mapping.model.MappingCategory.Side;
import com.sarthi.mapping.model.MappingProduct;
import com.sarthi.mapping.model.MappingSnapshot;
import com.sarthi.mapping.model.MappingSnapshot.Emp;
import com.sarthi.mapping.model.MappingSnapshot.Plant;
import com.sarthi.mapping.service.MappingPairs.Pair;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Left list (anchors) and right list (candidates) of the mapping workspace, for both directions. */
@Component
public class MappingWorkspaceBuilder {

    /** Entities of one end of a category as id -> option (role / product filter applied). */
    public List<Option> entities(MappingSnapshot snap, MappingCategory category, MappingProduct product, Side side) {
        EntityType type = MappingPairs.type(category, side);
        List<Option> out = new ArrayList<>();
        switch (type) {
            case RIO -> MappingSnapshot.RIOS.forEach(r -> out.add(new Option(r, r)));
            case PLANT -> snap.plants().values().stream().filter(p -> p.inMaster() && p.product() == product)
                    .forEach(p -> out.add(new Option(p.key(), p.label(), p.detail())));
            case EMP -> snap.users().stream().filter(e -> fits(e, category, product, side))
                    .forEach(e -> out.add(new Option(e.userId().toString(), e.label(), String.join(", ", e.roles()))));
        }
        return out;
    }

    public List<Anchor> anchors(MappingSnapshot snap, MappingCategory category, MappingProduct product, Side side, String q) {
        EntityType type = MappingPairs.type(category, side);
        Map<String, Long> counts = MappingPairs.of(snap, category, product).stream()
                .collect(Collectors.groupingBy(p -> p.end(side), Collectors.counting()));
        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<Anchor> out = new ArrayList<>();
        for (Option o : entities(snap, category, product, side)) {
            if (!query.isEmpty() && !(o.label() + " " + o.detail()).toLowerCase(Locale.ROOT).contains(query)) continue;
            String id = MappingPairs.id(type, o.id());
            out.add(new Anchor(o.id(), o.label(), o.detail(), rioOf(snap, type, product, o.id()), counts.getOrDefault(id, 0L).intValue()));
        }
        return out;
    }

    public Candidates candidates(MappingSnapshot snap, MappingCategory category, MappingProduct product, Side side, String anchorId) {
        Side otherSide = side == Side.A ? Side.B : Side.A;
        EntityType anchorType = MappingPairs.type(category, side);
        EntityType otherType = MappingPairs.type(category, otherSide);
        String anchor = MappingPairs.id(anchorType, anchorId);
        String anchorRio = rioOf(snap, anchorType, product, anchorId);
        boolean rioRuled = category == MappingCategory.CM_IE || category.isPlantLink();

        List<Pair> pairs = MappingPairs.of(snap, category, product);
        Set<String> mappedNow = pairs.stream().filter(p -> p.end(side).equals(anchor)).map(p -> p.other(side)).collect(Collectors.toSet());
        Map<String, String> partnerOfOther = new HashMap<>();
        if (category.oneSide() == otherSide) pairs.forEach(p -> partnerOfOther.put(p.end(otherSide), p.end(side)));

        List<Candidate> items = new ArrayList<>();
        for (Option o : entities(snap, category, product, otherSide)) {
            String id = MappingPairs.id(otherType, o.id());
            String rio = rioOf(snap, otherType, product, o.id());
            boolean mapped = mappedNow.contains(id);
            if (rioRuled && !mapped && (anchorRio.isEmpty() || !anchorRio.equals(rio))) continue;
            String partner = partnerOfOther.get(id);
            String mappedTo = partner == null || partner.equals(anchor) ? null : MappingPairs.label(snap, anchorType, product, partner);
            items.add(new Candidate(o.id(), o.label(), o.detail(), rio, mapped, mappedTo));
        }
        return new Candidates(anchorId, MappingPairs.label(snap, anchorType, product, anchor), anchorRio,
                category.oneSide() == side, note(category, side, otherType, anchorRio, rioRuled), items);
    }

    private static String note(MappingCategory category, Side side, EntityType otherType, String anchorRio, boolean rioRuled) {
        String what = otherType == EntityType.EMP ? "people" : otherType == EntityType.PLANT ? "plants" : "RIOs";
        String head = category.oneSide() == side
                ? "Only one can be active. Choosing another replaces the current one."
                : "Tick to add. Untick an existing mapping to remove it; others stay unchanged.";
        if (!rioRuled) return head;
        if (anchorRio.isEmpty()) return head + " This has no RIO yet, so nothing new can be mapped. Assign a RIO first.";
        return head + " Showing only " + what + " from " + anchorRio + ".";
    }

    /** Which users can be on this end: role per category / product. */
    private static boolean fits(Emp e, MappingCategory category, MappingProduct product, Side side) {
        return switch (category) {
            case EMP_RIO -> e.isIe() || e.isCm();
            case CM_IE -> side == Side.A ? e.isCm() : e.isIe();
            case MAIN_IE, PROCESS_IE -> product != null && e.hasAnyRole(product.ieRoles(category));
            case PLANT_RIO -> false;
        };
    }

    static String rioOf(MappingSnapshot snap, EntityType type, MappingProduct product, String id) {
        return switch (type) {
            case RIO -> MappingSnapshot.rioCode(id);
            case EMP -> {
                Emp e = MappingPairs.emp(snap, id);
                yield e == null ? "" : e.rio();
            }
            case PLANT -> {
                Plant p = MappingPairs.plant(snap, product, id);
                yield p == null ? "" : p.rio();
            }
        };
    }
}
