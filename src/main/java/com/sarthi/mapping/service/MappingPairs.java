package com.sarthi.mapping.service;

import com.sarthi.mapping.model.MappingCategory;
import com.sarthi.mapping.model.MappingCategory.EntityType;
import com.sarthi.mapping.model.MappingCategory.Side;
import com.sarthi.mapping.model.MappingProduct;
import com.sarthi.mapping.model.MappingSnapshot;
import com.sarthi.mapping.model.MappingSnapshot.Emp;
import com.sarthi.mapping.model.MappingSnapshot.Plant;
import com.sarthi.mapping.model.MappingSnapshot.PlantLink;

import java.util.ArrayList;
import java.util.List;

/** Current links of a category as (a, b) pairs with normalised ids, so both workspace directions compare alike. */
final class MappingPairs {

    private MappingPairs() {
    }

    record Pair(String a, String b) {
        String end(Side side) { return side == Side.A ? a : b; }
        String other(Side side) { return side == Side.A ? b : a; }
    }

    static List<Pair> of(MappingSnapshot snap, MappingCategory category, MappingProduct product) {
        List<Pair> pairs = new ArrayList<>();
        switch (category) {
            case EMP_RIO -> snap.users().forEach(e -> {
                if ((e.isIe() || e.isCm()) && !e.rio().isEmpty()) pairs.add(new Pair(e.rio(), e.userId().toString()));
            });
            case PLANT_RIO -> snap.plants().values().forEach(p -> {
                if (p.inMaster() && p.product() == product && !p.rio().isEmpty()) pairs.add(new Pair(p.rio(), id(EntityType.PLANT, p.key())));
            });
            case CM_IE -> snap.users().forEach(e -> {
                if (e.isIe() && e.cmUserId() != null) pairs.add(new Pair(e.cmUserId().toString(), e.userId().toString()));
            });
            case MAIN_IE, PROCESS_IE -> {
                for (PlantLink l : snap.links()) {
                    if (l.category() == category && l.product() == product) pairs.add(new Pair(id(EntityType.PLANT, l.plantKey()), l.ieUserId().toString()));
                }
            }
        }
        return pairs;
    }

    /** Normalised id of an entity: plant keys without ':' and lower case, RIOs as NRIO..., user ids trimmed. */
    static String id(EntityType type, String raw) {
        String v = raw == null ? "" : raw.trim();
        return switch (type) {
            case PLANT -> MappingSnapshot.plantMatchKey(v);
            case RIO -> MappingSnapshot.rioCode(v);
            case EMP -> v;
        };
    }

    static EntityType type(MappingCategory category, Side side) {
        return side == Side.A ? category.typeA() : category.typeB();
    }

    static Emp emp(MappingSnapshot snap, String userId) {
        try {
            return snap.emps().get(Integer.valueOf(userId.trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Plant plant(MappingSnapshot snap, MappingProduct product, String plantId) {
        return product == null ? null : snap.plant(product, plantId);
    }

    /** Human label of an entity for messages and the audit trail. */
    static String label(MappingSnapshot snap, EntityType type, MappingProduct product, String id) {
        return switch (type) {
            case RIO -> id;
            case EMP -> {
                Emp e = emp(snap, id);
                yield e == null ? "User " + id : e.label();
            }
            case PLANT -> {
                Plant p = plant(snap, product, id);
                yield p == null ? id : p.label();
            }
        };
    }
}
