package com.sarthi.mapping.service;

import com.sarthi.entity.UserMaster;
import com.sarthi.mapping.MappingValidationException;
import com.sarthi.mapping.dto.MappingDtos.DeactivateRequest;
import com.sarthi.mapping.dto.MappingDtos.SaveRequest;
import com.sarthi.mapping.dto.MappingDtos.SaveResult;
import com.sarthi.mapping.model.MappingCategory;
import com.sarthi.mapping.model.MappingCategory.EntityType;
import com.sarthi.mapping.model.MappingCategory.Side;
import com.sarthi.mapping.model.MappingProduct;
import com.sarthi.mapping.model.MappingSnapshot;
import com.sarthi.mapping.service.MappingPairs.Pair;
import com.sarthi.mapping.service.MappingWriter.Change;
import com.sarthi.mapping.service.MappingWriter.Ctx;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Turns "this anchor should be linked to exactly these" into adds / removes / replaces,
 * checks every add, and only then writes (all or nothing; the caller holds the transaction).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MappingSaveHandler {

    private final MappingSnapshotBuilder snapshotBuilder;
    private final MappingRuleChecker ruleChecker;
    private final MappingWriter writer;

    public SaveResult save(SaveRequest req, UserMaster by) {
        MappingCategory category = MappingCategory.of(req.category());
        MappingProduct product = category.needsProduct() ? MappingProduct.of(req.product()) : null;
        Side side = side(req.side());
        Side otherSide = side == Side.A ? Side.B : Side.A;
        String anchor = MappingPairs.id(MappingPairs.type(category, side), req.anchorId());
        if (anchor.isEmpty()) throw new MappingValidationException("Please select what to map first.");
        Set<String> targets = targets(category, otherSide, req.targetIds());
        if (category.oneSide() == side && targets.size() > 1) {
            throw new MappingValidationException("Only one " + typeLabel(MappingPairs.type(category, otherSide)) + " can be active here.");
        }

        MappingSnapshot snap = snapshotBuilder.fresh();
        List<Pair> current = MappingPairs.of(snap, category, product);
        Set<String> linkedNow = new LinkedHashSet<>();
        current.stream().filter(p -> p.end(side).equals(anchor)).forEach(p -> linkedNow.add(p.other(side)));

        List<Pair> adds = new ArrayList<>();
        List<Pair> removes = new ArrayList<>();
        targets.stream().filter(t -> !linkedNow.contains(t)).forEach(t -> adds.add(pair(side, anchor, t)));
        linkedNow.stream().filter(t -> !targets.contains(t)).forEach(t -> removes.add(pair(side, anchor, t)));
        List<Pair> replaced = replacedByAdds(category, side, otherSide, anchor, adds, current);
        if (adds.isEmpty() && removes.isEmpty()) return new SaveResult(0, 0, "No changes to save.");

        List<Pair> gone = new ArrayList<>(removes);
        gone.addAll(replaced);
        checkAll(snap, category, product, adds, gone);

        Ctx ctx = new Ctx(snap, category, product, by, req.remarks());
        apply(ctx, side, adds, removes, replaced);
        snapshotBuilder.evict();
        log.info("Mapping saved by {}: {} {} anchor {} (+{} -{} replaced {})", by.getEmployeeCode(), category.code(),
                product == null ? "" : product.name(), anchor, adds.size(), removes.size(), replaced.size());
        return new SaveResult(adds.size(), removes.size() + replaced.size(), "Mapping saved and added to the audit trail.");
    }

    public SaveResult deactivate(DeactivateRequest req, UserMaster by) {
        MappingCategory category = MappingCategory.of(req.category());
        MappingProduct product = category.needsProduct() ? MappingProduct.of(req.product()) : null;
        Pair pair = new Pair(MappingPairs.id(category.typeA(), req.a()), MappingPairs.id(category.typeB(), req.b()));
        MappingSnapshot snap = snapshotBuilder.fresh();
        if (!MappingPairs.of(snap, category, product).contains(pair)) {
            throw new MappingValidationException("This mapping was already removed. Please refresh.");
        }
        Ctx ctx = new Ctx(snap, category, product, by, req.remarks() == null || req.remarks().isBlank() ? "Conflict resolution" : req.remarks());
        Side end = changingEnd(category, Side.A);
        writer.apply(ctx, List.of(pair), List.of(),
                List.of(new Change(pair, MappingWriter.DEACTIVATE, label(ctx, pair), "—", pair.end(end), null)));
        snapshotBuilder.evict();
        log.info("Mapping deactivated by {}: {} {} / {}", by.getEmployeeCode(), category.code(), pair.a(), pair.b());
        return new SaveResult(0, 1, "Mapping deactivated and added to the audit trail.");
    }

    /** Links that lose their partner because the target end allows only one active link (e.g. IE moved to another CM). */
    private static List<Pair> replacedByAdds(MappingCategory category, Side side, Side otherSide, String anchor,
                                             List<Pair> adds, List<Pair> current) {
        List<Pair> replaced = new ArrayList<>();
        if (category.oneSide() != otherSide) return replaced;
        for (Pair add : adds) {
            current.stream().filter(p -> p.end(otherSide).equals(add.end(otherSide)) && !p.end(side).equals(anchor))
                    .forEach(replaced::add);
        }
        return replaced;
    }

    private void checkAll(MappingSnapshot snap, MappingCategory category, MappingProduct product, List<Pair> adds, List<Pair> gone) {
        List<String> errors = new ArrayList<>();
        for (Pair add : adds) {
            String error = ruleChecker.checkAdd(snap, category, product, add, gone);
            if (!error.isEmpty()) errors.add(error);
        }
        if (!errors.isEmpty()) throw new MappingValidationException("Mapping not saved. " + String.join(" | ", errors));
    }

    /** One bulk write for the whole save: removes + replaced first, then adds, then all audit rows. */
    private void apply(Ctx ctx, Side side, List<Pair> adds, List<Pair> removes, List<Pair> replaced) {
        boolean oneForOne = ctx.category().oneSide() == side && adds.size() == 1 && removes.size() == 1;
        Side end = changingEnd(ctx.category(), side);
        List<Change> changes = new ArrayList<>();
        if (!oneForOne) {
            removes.forEach(r -> changes.add(new Change(r, MappingWriter.DEACTIVATE, label(ctx, r), "—", r.end(end), null)));
        }
        for (Pair a : adds) {
            Pair old = oneForOne ? removes.get(0) : replacedFor(ctx, a, replaced);
            changes.add(old == null
                    ? new Change(a, MappingWriter.CREATE, "—", label(ctx, a), null, a.end(end))
                    : new Change(a, MappingWriter.REPLACE, label(ctx, old), label(ctx, a), old.end(end), a.end(end)));
        }
        List<Pair> unlinks = new ArrayList<>(removes);
        unlinks.addAll(replaced);
        writer.apply(ctx, unlinks, adds, changes);
    }

    /**
     * The end whose value changes in an audit row: for one-active categories the end opposite the limited one
     * (IE -> CM: the CM), otherwise the end opposite the anchor.
     */
    private static Side changingEnd(MappingCategory category, Side anchorSide) {
        Side fixed = category.oneSide() != null ? category.oneSide() : anchorSide;
        return fixed == Side.A ? Side.B : Side.A;
    }

    private static Pair replacedFor(Ctx ctx, Pair add, List<Pair> replaced) {
        Side oneSide = ctx.category().oneSide();
        if (oneSide == null) return null;
        return replaced.stream().filter(r -> r.end(oneSide).equals(add.end(oneSide))).findFirst().orElse(null);
    }

    private static String label(Ctx ctx, Pair p) {
        MappingCategory c = ctx.category();
        return MappingPairs.label(ctx.snap(), c.typeA(), ctx.product(), p.a()) + " / "
                + MappingPairs.label(ctx.snap(), c.typeB(), ctx.product(), p.b());
    }

    private static Set<String> targets(MappingCategory category, Side otherSide, List<String> ids) {
        Set<String> out = new LinkedHashSet<>();
        if (ids == null) return out;
        EntityType type = MappingPairs.type(category, otherSide);
        ids.forEach(id -> {
            String norm = MappingPairs.id(type, id);
            if (!norm.isEmpty()) out.add(norm);
        });
        return out;
    }

    private static Pair pair(Side side, String anchor, String other) {
        return side == Side.A ? new Pair(anchor, other) : new Pair(other, anchor);
    }

    private static Side side(String s) {
        return "B".equalsIgnoreCase(s == null ? "" : s.trim()) ? Side.B : Side.A;
    }

    private static String typeLabel(EntityType type) {
        return switch (type) {
            case EMP -> "person";
            case PLANT -> "plant";
            case RIO -> "RIO";
        };
    }
}
