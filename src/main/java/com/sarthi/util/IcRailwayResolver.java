package com.sarthi.util;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Railway short name (NR, SECR, NWR, ...) of the PO a call was raised on, for the IC number
 * "RIO / RAILWAY / CALL / IE". One lookup when the IE finishes the call; never blocks finishing.
 */
@Component
public class IcRailwayResolver {

    /** Used when the PO has no railway in po_header */
    public static final String UNKNOWN = "NA";

    private final JdbcTemplate jdbcTemplate;

    public IcRailwayResolver(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** po_header.rly_short_name of the PO ("60267144203355/018" -> PO "60267144203355"), or "NA". */
    public String railwayOfPo(String poNo) {
        if (poNo == null || poNo.isBlank()) return UNKNOWN;
        String po = poNo.trim();
        int slash = po.indexOf('/');
        if (slash > 0) po = po.substring(0, slash).trim();   // older Rail Pad calls store PO/serial
        try {
            List<String> rly = jdbcTemplate.queryForList(
                    "SELECT rly_short_name FROM po_header WHERE po_no = ? AND rly_short_name IS NOT NULL "
                            + "AND TRIM(rly_short_name) <> '' ORDER BY id DESC LIMIT 1",
                    String.class, po);
            return rly.isEmpty() ? UNKNOWN : rly.get(0).trim().toUpperCase();
        } catch (Exception e) {
            return UNKNOWN;
        }
    }
}
