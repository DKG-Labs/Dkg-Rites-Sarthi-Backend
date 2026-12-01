package com.sarthi.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Sleeper quantity UOM rules.
 * <p>
 * A "measured" UOM (e.g. running metres) is one whose call quantity is the declared, possibly fractional,
 * offered quantity instead of a count of sleepers or sets. Keep the list in sync with QTY_UOM_RULES aliases
 * in the Sleeper frontend (constants.js).
 * <p>
 * The values are defined here; a {@code sleeper.qty.*} property can still override them if ever needed.
 */
@Data
@Component
@ConfigurationProperties(prefix = "sleeper.qty")
public class SleeperQtyUomProperties {

    /** UOM spellings treated as measured quantities (compared ignoring case and extra spaces). */
    private List<String> measuredUoms = new ArrayList<>(List.of(
            "rmt", "r.m.t", "r.m.t.",
            "mtr", "mtr.", "mtrs", "mtrs.",
            "mts", "mts.",
            "running metre", "running meter", "running metres", "running meters"));

    /** True when the given UOM is one of the configured measured UOMs. */
    public boolean isMeasuredUom(String uom) {
        String value = normalize(uom);
        if (value.isEmpty() || measuredUoms == null) {
            return false;
        }
        return measuredUoms.stream().anyMatch(alias -> normalize(alias).equals(value));
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase().replaceAll("\\s+", " ");
    }
}
