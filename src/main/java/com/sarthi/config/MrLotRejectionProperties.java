package com.sarthi.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * MR (Moment of Resistance) lot rejection rules. Values match what the MR page sends (compared ignoring case).
 * <p>
 * The values are defined here; a {@code sleeper.mr.*} property can still override one if ever needed.
 * <p>
 * A first test can end in "Retest": 2 other sleepers of the same lot are then declared for double testing
 * ({@link #retestTestType}). A {@link #failResult} in double testing rejects the whole lot
 * (batch returned to vendor, every sleeper rejected).
 */
@Data
@Component
@ConfigurationProperties(prefix = "sleeper.mr")
public class MrLotRejectionProperties {

    /** MR test type of a sample declared for double testing (the retest of 2 other sleepers). */
    private String retestTestType = "Retest";

    /** MR test result that counts as a failure. */
    private String failResult = "Fail";

    /** Reason stored on the rejected batch and shown to the IE and the vendor. */
    private String rejectionReason = "MR test failed in double testing (02 samples)";

    /** Stops the application at startup if an override blanks out one of the rules. */
    @PostConstruct
    void validate() {
        if (isBlank(retestTestType) || isBlank(failResult) || isBlank(rejectionReason)) {
            throw new IllegalStateException(
                    "sleeper.mr.retest-test-type, sleeper.mr.fail-result and sleeper.mr.rejection-reason must be set");
        }
    }

    /** True when an MR sample declaration's test type is the double testing (retest) type. */
    public boolean isRetest(String mrTestType) {
        return matches(mrTestType, retestTestType);
    }

    /** True when an MR test result is the failure result. */
    public boolean isFail(String testResult) {
        return matches(testResult, failResult);
    }

    private static boolean matches(String value, String expected) {
        return value != null && expected != null && value.trim().equalsIgnoreCase(expected.trim());
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
