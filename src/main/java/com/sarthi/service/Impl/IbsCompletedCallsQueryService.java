package com.sarthi.service.Impl;

import com.sarthi.dto.IBS.IbsInspectionDto;
import com.sarthi.entity.IBS.IbsCallRegistration;
import com.sarthi.repository.IbsCallRegistrationRepository;
import com.sarthi.service.IbsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Completed IBS calls screen with normal database paging.
 *
 * 1. ibs_call_registration picks the page (latest row per call, filters, newest first, LIMIT/OFFSET) and the total.
 * 2. Only those calls go through the detail queries (getCompletedIbsCallsFor), so each request works on ~25 calls.
 *
 * Filters: category / product (call-number prefix), IBS status, acknowledged date range, and a global search over every
 * field of the row (call no, SR no, case no, IC no, POI, IE, vendor code, Book/Set ...).
 */
@Service
@RequiredArgsConstructor
public class IbsCompletedCallsQueryService {

    private static final Map<String, String> CATEGORY_RX = Map.of(
            "ER", "^ER", "EP", "^EP", "EF", "^EF", "SF", "^SF", "RPP", "^RPP", "RPF", "^RPF");
    private static final Map<String, String> PRODUCT_RX = Map.of(
            "ERC", "^E[RPF]", "SLEEPER", "^SF", "RAILPAD", "^RP[PF]");

    private final IbsCallRegistrationRepository registrationRepository;
    private final IbsService ibsService;

    public Map<String, Object> search(int page, int size, String category, String product, String status,
                                      String search, String from, String to) {
        long startNs = System.nanoTime();
        int p = Math.max(page, 1);
        int s = size <= 0 ? 0 : Math.min(size, 500);   // size=0: every matching row (CSV export)

        String prefixRx = has(category) ? CATEGORY_RX.get(category.toUpperCase())
                : has(product) ? PRODUCT_RX.get(product.toUpperCase()) : null;
        String st = has(status) ? status.trim().toUpperCase() : null;
        String q = notBlank(search) ? search.trim() : null;
        LocalDateTime fromTs = notBlank(from) ? LocalDate.parse(from.trim()).atStartOfDay() : null;
        LocalDateTime toTs = notBlank(to) ? LocalDate.parse(to.trim()).plusDays(1).atStartOfDay() : null;

        if (q != null) {
            return globalSearch(p, s, prefixRx, st, q, fromTs, toTs, startNs);
        }

        long total = registrationRepository.countCompleted(prefixRx, st, null, fromTs, toTs);
        List<Long> ids = registrationRepository.findCompletedPageIds(prefixRx, st, null, fromTs, toTs,
                s == 0 ? (int) Math.max(total, 1) : s, s == 0 ? 0 : (p - 1) * s);

        List<IbsInspectionDto> content = List.of();
        if (!ids.isEmpty()) {
            List<IbsCallRegistration> regs = new ArrayList<>(registrationRepository.findAllById(ids));
            regs.sort(Comparator.comparing(IbsCallRegistration::getId).reversed()); // newest first, like findAllCalls()
            content = new ArrayList<>(ibsService.getCompletedIbsCallsFor(regs));
            // keep the page order (newest acknowledgement first)
            content.sort(Comparator.comparing(IbsInspectionDto::getAcknowledgedAt,
                    Comparator.nullsLast(Comparator.reverseOrder())));
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("content", content);
        out.put("total", total);
        out.put("page", p);
        out.put("size", s);
        out.put("totalPages", s == 0 ? 1 : Math.max(1, (int) Math.ceil(total / (double) s)));
        out.put("stats", stats());
        out.put("serverMs", (System.nanoTime() - startNs) / 1_000_000);
        return out;
    }

    // ---------- Global search: every field of the row (call no, SR no, case no, IC no, POI, IE, vendor, Book/Set, ...) ----------
    // Case no / IC no / POI / IE are resolved per call from other tables, so the rows are built first (same as the CSV
    // export) and matched in memory. Built rows are kept 2 minutes per filter set so typing / paging stays fast.

    private static final long ROWS_TTL_MS = 120_000;
    private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER = new com.fasterxml.jackson.databind.ObjectMapper()
            .findAndRegisterModules();
    private final Map<String, CachedRows> rowsCache = new java.util.concurrent.ConcurrentHashMap<>();

    private record CachedRows(long at, List<IbsInspectionDto> rows, List<String> texts) { }

    private Map<String, Object> globalSearch(int p, int s, String prefixRx, String st, String q,
                                             LocalDateTime fromTs, LocalDateTime toTs, long startNs) {
        CachedRows cached = rowsFor(prefixRx, st, fromTs, toTs);
        String[] words = q.toLowerCase().trim().split("\\s+");
        List<IbsInspectionDto> matched = new ArrayList<>();
        for (int i = 0; i < cached.rows().size(); i++) {
            String text = cached.texts().get(i);
            if (Arrays.stream(words).allMatch(text::contains)) matched.add(cached.rows().get(i));
        }
        int total = matched.size();
        List<IbsInspectionDto> content = s == 0 ? matched
                : matched.subList(Math.min((p - 1) * s, total), Math.min(p * s, total));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("content", new ArrayList<>(content));
        out.put("total", (long) total);
        out.put("page", p);
        out.put("size", s);
        out.put("totalPages", s == 0 ? 1 : Math.max(1, (int) Math.ceil(total / (double) s)));
        out.put("stats", stats());
        out.put("serverMs", (System.nanoTime() - startNs) / 1_000_000);
        return out;
    }

    private CachedRows rowsFor(String prefixRx, String st, LocalDateTime fromTs, LocalDateTime toTs) {
        String key = prefixRx + "|" + st + "|" + fromTs + "|" + toTs;
        long now = System.currentTimeMillis();
        rowsCache.values().removeIf(c -> now - c.at() > ROWS_TTL_MS);
        CachedRows hit = rowsCache.get(key);
        if (hit != null) return hit;

        long total = registrationRepository.countCompleted(prefixRx, st, null, fromTs, toTs);
        List<Long> ids = total == 0 ? List.of()
                : registrationRepository.findCompletedPageIds(prefixRx, st, null, fromTs, toTs, (int) total, 0);
        List<IbsInspectionDto> rows = new ArrayList<>();
        if (!ids.isEmpty()) {
            List<IbsCallRegistration> regs = new ArrayList<>(registrationRepository.findAllById(ids));
            regs.sort(Comparator.comparing(IbsCallRegistration::getId).reversed());
            rows.addAll(ibsService.getCompletedIbsCallsFor(regs));
            rows.sort(Comparator.comparing(IbsInspectionDto::getAcknowledgedAt,
                    Comparator.nullsLast(Comparator.reverseOrder())));
        }
        List<String> texts = new ArrayList<>(rows.size());
        for (IbsInspectionDto r : rows) texts.add(searchText(r));
        CachedRows built = new CachedRows(now, rows, texts);
        rowsCache.put(key, built);
        return built;
    }

    /** All values of the row (nested too), lower-case, for "contains" matching. */
    private static String searchText(IbsInspectionDto row) {
        StringBuilder sb = new StringBuilder();
        try {
            collect(MAPPER.valueToTree(row), sb);
        } catch (IllegalArgumentException e) {
            sb.append(String.valueOf(row.getCallNumber()));
        }
        return sb.toString().toLowerCase();
    }

    private static void collect(com.fasterxml.jackson.databind.JsonNode n, StringBuilder sb) {
        if (n == null || n.isNull()) return;
        if (n.isValueNode()) { sb.append(n.asText()).append(" | "); return; }
        n.forEach(child -> collect(child, sb));
    }

    private Map<String, Object> stats() {
        Map<String, Object> st = new LinkedHashMap<>();
        long all = 0;
        Map<String, Long> by = new HashMap<>();
        for (Object[] row : registrationRepository.countCompletedByCategory()) {
            long c = ((Number) row[1]).longValue();
            by.put(String.valueOf(row[0]), c);
            all += c;
        }
        st.put("TOTAL", all);
        for (String k : List.of("ER", "EP", "EF", "SF", "RPP", "RPF", "OTHER")) st.put(k, by.getOrDefault(k, 0L));
        return st;
    }

    private static boolean notBlank(String v) { return v != null && !v.isBlank(); }
    private static boolean has(String v) { return notBlank(v) && !"ALL".equalsIgnoreCase(v); }
}
