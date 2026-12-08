package com.sarthi.productionstatus.service.Impl;

import static com.sarthi.productionstatus.ProductionStatusConstants.CACHE_TTL_MS;
import static com.sarthi.productionstatus.ProductionStatusConstants.ENTRY_ACCEPTANCE;
import static com.sarthi.productionstatus.ProductionStatusConstants.MAX_PAGE_SIZE;
import static com.sarthi.productionstatus.ProductionStatusConstants.PRODUCTS;
import static com.sarthi.productionstatus.ProductionStatusConstants.ROWS_CACHE_TTL_MS;
import static com.sarthi.productionstatus.ProductionStatusConstants.VIEW_ROLES;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sarthi.constant.AppConstant;
import com.sarthi.entity.UserMaster;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import com.sarthi.exception.UnauthorizedException;
import com.sarthi.mapping.repository.MappingReadRepository;
import com.sarthi.productionstatus.dto.FilterOptionsDTO;
import com.sarthi.productionstatus.dto.PlantDetailDTO;
import com.sarthi.productionstatus.dto.PlantStatusDTO;
import com.sarthi.productionstatus.dto.ProductionEntryDTO;
import com.sarthi.productionstatus.dto.ProductionStatusFilterDTO;
import com.sarthi.productionstatus.dto.ProductionStatusSummaryDTO;
import com.sarthi.productionstatus.repository.ProductionStatusRepository;
import com.sarthi.productionstatus.repository.ProductionStatusRepository.Row;
import com.sarthi.productionstatus.service.ProductionStatusService;

import lombok.RequiredArgsConstructor;

/**
 * Production Status report. Rules (SRS + decisions 05/12/2026): all qty in Nos.; production = IE-verified
 * (ERC: shearing manufactured - rejected); accepted = Final IC only; pending = production - accepted from 1 April of the
 * To date's financial year to the To date (decided 08/12/2026), never below 0;
 * eligible = pending for every product. Drawing no. exists for Rail Pad only (Sleeper has no drawing column).
 */
@Service
@RequiredArgsConstructor
@lombok.extern.slf4j.Slf4j
public class ProductionStatusServiceImpl implements ProductionStatusService {

    private final ProductionStatusRepository repository;
    private final MappingReadRepository roleRepository;

    /** Cached value with its load time (in-memory, CACHE_TTL_MS). */
    private record Cached<T>(long loadedAt, T value) {
    }

    /** product|to -> rows (near-live, ROWS_CACHE_TTL_MS); product -> plant names (CACHE_TTL_MS). */
    private final Map<String, Cached<List<Row>>> rowCache = new ConcurrentHashMap<>();
    private final Map<String, Cached<Map<String, String>>> nameCache = new ConcurrentHashMap<>();

    @Override
    @Transactional(readOnly = true)
    public ProductionStatusSummaryDTO summary(String product, LocalDate from, LocalDate to,
                                              ProductionStatusFilterDTO filter) {
        requireViewer();
        String p = validate(product, from, to);
        List<Row> all = rows(p, to);
        Map<String, String> names = names(p);
        Predicate<Row> match = attributes(filter).and(search(filter, names));

        // one row per plant (unit): all its railways / types / drawings combined, listed comma-separated.
        // Zonal railway / type / drawing filters narrow the rows first, so a filtered view shows only that slice.
        Map<String, List<Row>> groups = all.stream().filter(r -> r.plantKey() != null).filter(match)
                .collect(Collectors.groupingBy(Row::plantKey, LinkedHashMap::new, Collectors.toList()));
        List<PlantStatusDTO> plants = groups.entrySet().stream()
                .map(e -> status(e.getKey(), nameOf(names, e.getKey()), joined(e.getValue(), Row::productType),
                        joined(e.getValue(), Row::railway), joined(e.getValue(), Row::drawingNo), e.getValue(), from, to))
                // keep plants with pending too: pending is year-to-date, so it must not depend on the From date
                .filter(s -> s.produced() > 0 || s.accepted() > 0 || s.pending() > 0)
                .sorted(Comparator.comparing(PlantStatusDTO::plantName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(s -> nullToEmpty(s.productType()))
                        .thenComparing(s -> nullToEmpty(s.drawingNo()))
                        .thenComparing(s -> nullToEmpty(s.railway())))
                .toList();
        PlantStatusDTO total = new PlantStatusDTO(null, "Total", null, null, null,
                plants.stream().mapToLong(PlantStatusDTO::produced).sum(),
                plants.stream().mapToLong(PlantStatusDTO::accepted).sum(),
                plants.stream().mapToLong(PlantStatusDTO::pending).sum(),
                plants.stream().mapToLong(PlantStatusDTO::eligible).sum());
        return new ProductionStatusSummaryDTO(p, from, to, plants, total, options(all));
    }

    @Override
    @Transactional(readOnly = true)
    public PlantDetailDTO plantDetail(String product, String plantKey, LocalDate from, LocalDate to,
                                      ProductionStatusFilterDTO filter, String entryType, int page, int size) {
        requireViewer();
        String p = validate(product, from, to);
        if (plantKey == null || plantKey.isBlank()) throw invalid("Select a plant.");
        int pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int pageNo = Math.max(page, 0);

        List<Row> plantRows = rows(p, to).stream().filter(r -> plantKey.equals(r.plantKey())).toList();
        String name = nameOf(names(p), plantKey);
        // pending (current FY) follows railway / type / drawing; entry type and search only narrow the table
        List<Row> scoped = plantRows.stream().filter(attributes(filter)).toList();
        PlantStatusDTO balance = status(plantKey, name, null, null, null, scoped, from, to);
        List<ProductionEntryDTO> filtered = tableRows(scoped, name, from, to, entryType, filter.search());

        PlantStatusDTO kpis = new PlantStatusDTO(plantKey, name, null, null, null,
                filtered.stream().mapToLong(ProductionEntryDTO::qtyProduced).sum(),
                filtered.stream().mapToLong(ProductionEntryDTO::qtyAccepted).sum(),
                balance.pending(), balance.eligible());
        List<ProductionEntryDTO> pageRows = filtered.stream()
                .skip((long) pageNo * pageSize).limit(pageSize).toList();
        FilterOptionsDTO options = options(plantRows);
        return new PlantDetailDTO(p, plantKey, name, from, to, kpis, pageRows, filtered.size(), pageNo, pageSize,
                options.productTypes(), options);
    }

    /** Railway / product type / drawing filters (any of the selected values, case-insensitive; none = all). */
    private static Predicate<Row> attributes(ProductionStatusFilterDTO f) {
        return r -> anyOf(f.zones(), r.railway()) && anyOf(f.productTypes(), r.productType())
                && anyOf(f.drawingNos(), r.drawingNo());
    }

    /** Global search: plant name / key, PO, IC no., railway, product type or drawing no. */
    private static Predicate<Row> search(ProductionStatusFilterDTO f, Map<String, String> names) {
        if (blank(f.search())) return r -> true;
        String q = f.search().trim().toUpperCase(Locale.ROOT);
        return r -> contains(nameOf(names, r.plantKey()), q) || contains(r.poNo(), q) || contains(r.icNo(), q)
                || contains(r.railway(), q) || contains(r.productType(), q) || contains(r.drawingNo(), q);
    }

    private static FilterOptionsDTO options(List<Row> rows) {
        return new FilterOptionsDTO(distinct(rows, Row::railway), distinct(rows, Row::productType),
                distinct(rows, Row::drawingNo));
    }

    /** Distinct values of a field, comma-separated (null when none) – for the combined plant row. */
    private static String joined(List<Row> rows, Function<Row, String> field) {
        List<String> values = distinct(rows, field);
        return values.isEmpty() ? null : String.join(", ", values);
    }

    private static List<String> distinct(List<Row> rows, Function<Row, String> field) {
        return rows.stream().map(field).filter(v -> !blank(v) && !"-".equals(v)).map(String::trim)
                .distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    /** Detail table: rows in range matching entry type and search, newest first; IC no. only on acceptance rows. */
    private static List<ProductionEntryDTO> tableRows(List<Row> rows, String plantName, LocalDate from, LocalDate to,
                                                      String entryType, String search) {
        String q = blank(search) ? null : search.trim().toUpperCase(Locale.ROOT);
        return rows.stream()
                .filter(r -> inRange(r.date(), from, to))
                .filter(r -> blank(entryType) || entryType.equalsIgnoreCase(r.entry()))
                .filter(r -> q == null || contains(r.poNo(), q) || contains(r.icNo(), q) || contains(r.drawingNo(), q))
                .sorted(Comparator.comparing(Row::date, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Row::entry, Comparator.reverseOrder())
                        .thenComparing(r -> nullToEmpty(r.shift())))
                .map(r -> new ProductionEntryDTO(r.date(), r.entry(), r.plantKey(), plantName, poWithRailway(r),
                        r.railway(), r.productType(), r.drawingNo(), r.shift(), r.produced(), r.accepted(),
                        ENTRY_ACCEPTANCE.equals(r.entry()) ? r.icNo() : null))
                .toList();
    }

    /**
     * produced / accepted inside [from, to]; pending = production - Final IC accepted in the current financial year
     * (1 April of the To date's FY .. To date), never below 0. Eligible = pending.
     */
    private static PlantStatusDTO status(String key, String name, String type, String railway, String drawing, List<Row> rows,
                                         LocalDate from, LocalDate to) {
        LocalDate fyStart = financialYearStart(to);
        long produced = 0, accepted = 0, fyProduced = 0, fyAccepted = 0;
        for (Row r : rows) {
            if (r.date() == null || r.date().isAfter(to)) continue;
            if (!r.date().isBefore(fyStart)) {
                fyProduced += r.produced();
                fyAccepted += r.accepted();
            }
            if (!r.date().isBefore(from)) {
                produced += r.produced();
                accepted += r.accepted();
            }
        }
        long pending = Math.max(0, fyProduced - fyAccepted);
        return new PlantStatusDTO(key, name, type, railway, drawing, produced, accepted, pending, pending);
    }

    /** 1 April of the Indian financial year containing the date (Jan–Mar belong to the FY that started the previous April). */
    private static LocalDate financialYearStart(LocalDate date) {
        int year = date.getMonthValue() >= 4 ? date.getYear() : date.getYear() - 1;
        return LocalDate.of(year, 4, 1);
    }

    /** Near-live production and IC rows: loaded at most once a minute per product + To date. */
    private List<Row> rows(String product, LocalDate to) {
        String key = product + "|" + to;
        long now = System.currentTimeMillis();
        Cached<List<Row>> hit = rowCache.get(key);
        if (hit != null && now - hit.loadedAt() < ROWS_CACHE_TTL_MS) return hit.value();
        List<Row> value = repository.load(product, to);
        log.info("Production status rows {} up to {}: {} rows in {} ms", product, to, value.size(),
                System.currentTimeMillis() - now);
        rowCache.put(key, new Cached<>(now, value));
        return value;
    }

    private Map<String, String> names(String product) {
        return cached(nameCache, product, () -> repository.plantNames(product));
    }

    private static <T> T cached(Map<String, Cached<T>> cache, String key, Supplier<T> loader) {
        long now = System.currentTimeMillis();
        Cached<T> hit = cache.get(key);
        if (hit != null && now - hit.loadedAt() < CACHE_TTL_MS) return hit.value();
        T value = loader.get();
        cache.put(key, new Cached<>(now, value));
        return value;
    }

    /** Plant display name; the key when the plant master has no (or a blank) name. */
    private static String nameOf(Map<String, String> names, String plantKey) {
        String name = names.get(plantKey);
        return blank(name) ? plantKey : name;
    }

    private static String poWithRailway(Row r) {
        if (r.poNo() == null) return null;
        return blank(r.railway()) ? r.poNo() : r.railway() + " / " + r.poNo();
    }

    private static String validate(String product, LocalDate from, LocalDate to) {
        String p = product == null ? "" : product.trim().toUpperCase(Locale.ROOT);
        if (!PRODUCTS.contains(p)) throw invalid("Product must be SLEEPER, RAILPAD or ERC.");
        if (from == null || to == null) throw invalid("Select From and To dates.");
        if (to.isBefore(from)) throw invalid("To date is before From date.");
        return p;
    }

    private void requireViewer() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserMaster user) || user.getUserId() == null) {
            throw denied("Please sign in again.");
        }
        Set<String> mine = Stream.concat(Stream.of(user.getRoleName()), roleRepository.roleNamesOf(user.getUserId()).stream())
                .filter(r -> r != null && !r.isBlank())
                .map(r -> r.trim().toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
        if (mine.stream().noneMatch(VIEW_ROLES::contains)) {
            throw denied("You do not have access to the Production Status report.");
        }
    }

    private static boolean inRange(LocalDate d, LocalDate from, LocalDate to) {
        return d != null && !d.isBefore(from) && !d.isAfter(to);
    }

    private static boolean contains(String value, String q) {
        return value != null && value.toUpperCase(Locale.ROOT).contains(q);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private static boolean anyOf(List<String> wanted, String value) {
        if (wanted == null || wanted.stream().allMatch(ProductionStatusServiceImpl::blank)) return true;
        String v = value == null ? "" : value.trim();
        return wanted.stream().anyMatch(w -> !blank(w) && w.trim().equalsIgnoreCase(v));
    }

    private static InvalidInputException invalid(String message) {
        return new InvalidInputException(new ErrorDetails(400, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION, message));
    }

    private static UnauthorizedException denied(String message) {
        return new UnauthorizedException(new ErrorDetails(403, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION, message));
    }
}
