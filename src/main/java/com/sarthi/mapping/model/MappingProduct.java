package com.sarthi.mapping.model;

import com.sarthi.mapping.MappingValidationException;

import java.util.Arrays;
import java.util.List;

/**
 * Products with plant mappings, and the exact role names of their Main / Process IEs
 * (same names as UserServiceImpl.getIesByRio; the first one is shown in messages).
 */
public enum MappingProduct {
    ERC("ERC", List.of("IE"), List.of("Process IE")),
    SLEEPER("Sleeper", List.of("Main IE", "Sleeper Main IE", "Sleeper IE"), List.of("Sleeper Process IE")),
    RAILPAD("Rail Pad", List.of("Rail Main IE"), List.of("Rail Process IE"));

    private final String label;
    private final List<String> mainIeRoles;
    private final List<String> processIeRoles;

    MappingProduct(String label, List<String> mainIeRoles, List<String> processIeRoles) {
        this.label = label;
        this.mainIeRoles = mainIeRoles;
        this.processIeRoles = processIeRoles;
    }

    public String label() { return label; }

    public List<String> ieRoles(MappingCategory category) {
        return category == MappingCategory.PROCESS_IE ? processIeRoles : mainIeRoles;
    }

    public static MappingProduct of(String code) {
        return Arrays.stream(values()).filter(p -> p.name().equalsIgnoreCase(code == null ? "" : code.trim()))
                .findFirst()
                .orElseThrow(() -> new MappingValidationException("Please choose a product (ERC, Sleeper or Rail Pad)."));
    }
}
