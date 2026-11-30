package com.sarthi.mapping.model;

import com.sarthi.mapping.MappingValidationException;

import java.util.Arrays;

/**
 * Mapping categories shown in Admin -> Mapping. Side A / B name the two ends of a link;
 * {@code oneSide} is the end that may have only one active link (null = many to many).
 */
public enum MappingCategory {
    EMP_RIO("emprio", "IE / CM – RIO", EntityType.RIO, EntityType.EMP, Side.B, Side.B),
    PLANT_RIO("plantrio", "Plant – RIO", EntityType.RIO, EntityType.PLANT, Side.B, Side.B),
    CM_IE("cmie", "Controlling Manager – IE", EntityType.EMP, EntityType.EMP, Side.B, Side.B),
    MAIN_IE("main", "Plant – Main IE", EntityType.PLANT, EntityType.EMP, Side.A, Side.A),
    PROCESS_IE("proc", "Plant – Process IE", EntityType.PLANT, EntityType.EMP, null, Side.A);

    public enum Side { A, B }

    public enum EntityType { EMP, PLANT, RIO }

    private final String code;
    private final String label;
    private final EntityType typeA;
    private final EntityType typeB;
    private final Side oneSide;
    private final Side registerSide;

    MappingCategory(String code, String label, EntityType typeA, EntityType typeB, Side oneSide, Side registerSide) {
        this.code = code;
        this.label = label;
        this.typeA = typeA;
        this.typeB = typeB;
        this.oneSide = oneSide;
        this.registerSide = registerSide;
    }

    public String code() { return code; }
    public String label() { return label; }
    public EntityType typeA() { return typeA; }
    public EntityType typeB() { return typeB; }
    public Side oneSide() { return oneSide; }
    /** The end each register row is about (e.g. one row per plant for Main IE). */
    public Side registerSide() { return registerSide; }
    public boolean isPlantLink() { return this == MAIN_IE || this == PROCESS_IE; }
    public boolean needsProduct() { return isPlantLink() || this == PLANT_RIO; }

    public static MappingCategory of(String code) {
        return Arrays.stream(values()).filter(c -> c.code.equalsIgnoreCase(code == null ? "" : code.trim()))
                .findFirst()
                .orElseThrow(() -> new MappingValidationException("Unknown mapping category: " + code));
    }
}
