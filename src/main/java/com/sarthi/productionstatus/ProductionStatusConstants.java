package com.sarthi.productionstatus;

import java.util.Set;

/** Railway Board Production Status report (SRS 05/12/2026): plant-wise produced / Final IC accepted / pending / eligible. */
public final class ProductionStatusConstants {

    private ProductionStatusConstants() {
    }

    public static final String SLEEPER = "SLEEPER";
    public static final String RAILPAD = "RAILPAD";
    public static final String ERC = "ERC";
    public static final Set<String> PRODUCTS = Set.of(SLEEPER, RAILPAD, ERC);

    public static final String ENTRY_PRODUCTION = "Production";
    public static final String ENTRY_ACCEPTANCE = "Acceptance";

    /** Step 1: Railway Board, RITES management and admin roles see every plant (IE / CM / vendor scoping comes later). */
    public static final Set<String> VIEW_ROLES = Set.of("RAILWAY BOARD", "RAILWAY_BOARD", "RB", "RITES ADMIN",
            "ADMIN", "SUPER ADMIN", "CM", "CONTROL MANAGER", "CONTROLLING MANAGER");

    /** Summary cache lifetime (in-memory; the app uses the simple cache, no Redis). */
    public static final long CACHE_TTL_MS = 10 * 60 * 1000L;

    /** Production / IC rows: near-live – reused for 60 s so filter, search and plant clicks don't re-query. */
    public static final long ROWS_CACHE_TTL_MS = 60 * 1000L;

    public static final int MAX_PAGE_SIZE = 200;
}
