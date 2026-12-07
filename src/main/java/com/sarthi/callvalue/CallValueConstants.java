package com.sarthi.callvalue;

import java.math.BigDecimal;

/** Call value IE assignment rule (docs/Call_Value_IE_Assignment_Plan.md). */
public final class CallValueConstants {

    /** Call value incl. GST at or above this needs a REGULAR IE (Rs 50 lakh). */
    public static final BigDecimal REGULAR_IE_LIMIT = new BigDecimal("5000000");

    /** user_master.EMPLOYMENT_TYPE value that counts as Regular (case-insensitive). */
    public static final String REGULAR = "REGULAR";

    /** responseStatus.errorType telling the UI to ask for confirmation and resend with overrideConfirmed=true. */
    public static final String CONFIRM_ERROR_TYPE = "CALL_VALUE_CONFIRM";

    public static final String PRODUCT_ERC = "ERC";
    public static final String PRODUCT_SLEEPER = "SLEEPER";
    public static final String PRODUCT_RAIL_PAD = "RAIL_PAD";

    private CallValueConstants() {
    }
}
