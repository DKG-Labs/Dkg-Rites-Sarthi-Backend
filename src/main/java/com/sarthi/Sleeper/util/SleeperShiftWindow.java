package com.sarthi.Sleeper.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Shift windows of the Sleeper process screens, identical to the rule in every service's
 * getRecordsByDate: created times are stored in UTC, so shift C (IST 22:00 - 09:00) is
 * UTC 16:30 to 03:30 next day and every other shift is the UTC calendar day.
 * Kept identical so the process annexure shows exactly what the duty screens show.
 */
public final class SleeperShiftWindow {

    private static final String NIGHT_SHIFT = "C";
    private static final LocalTime NIGHT_START = LocalTime.of(16, 30);
    private static final LocalTime NIGHT_END = LocalTime.of(3, 30);
    private static final LocalTime DAY_END = LocalTime.of(23, 59, 59);

    private SleeperShiftWindow() {
    }

    /** Inclusive time window, the same as SQL BETWEEN. */
    public record Window(LocalDateTime start, LocalDateTime end) {

        public boolean contains(LocalDateTime time) {
            return time != null && !time.isBefore(start) && !time.isAfter(end);
        }
    }

    /** Window of one shift on one date. */
    public static Window of(LocalDate date, String shift) {
        if (isNightShift(shift)) {
            return new Window(date.atTime(NIGHT_START), date.plusDays(1).atTime(NIGHT_END));
        }
        return new Window(date.atStartOfDay(), date.atTime(DAY_END));
    }

    /** One window holding every shift window of the dates from..to (the last night shift ends next morning). */
    public static Window rangeOf(LocalDate from, LocalDate to) {
        return new Window(from.atStartOfDay(), to.plusDays(1).atTime(NIGHT_END));
    }

    /** Date whose window of this shift holds the time; empty when no window of the shift holds it. */
    public static Optional<LocalDate> shiftDateOf(String shift, LocalDateTime createdAt) {
        if (createdAt == null) {
            return Optional.empty();
        }
        LocalDate day = createdAt.toLocalDate();
        if (of(day, shift).contains(createdAt)) {
            return Optional.of(day);
        }
        LocalDate previousDay = day.minusDays(1);
        if (of(previousDay, shift).contains(createdAt)) {
            return Optional.of(previousDay);
        }
        return Optional.empty();
    }

    /**
     * Groups rows by (shift date, shift) for the requested shifts and dates. A row's shift matches a
     * requested code trimmed and case-insensitively, as the DB collation compares it; rows outside
     * every window of their shift, or dated outside from..to, are left out.
     */
    public static <E> SortedMap<SleeperShiftKey, List<E>> bucket(Collection<E> rows,
                                                               Function<E, String> shiftOf,
                                                               Function<E, LocalDateTime> createdOf,
                                                               List<String> shifts,
                                                               LocalDate from,
                                                               LocalDate to) {
        SortedMap<SleeperShiftKey, List<E>> buckets = new TreeMap<>(keyOrder(shifts));
        for (E row : rows) {
            String shift = matchShift(shiftOf.apply(row), shifts);
            if (shift == null) {
                continue;
            }
            shiftDateOf(shift, createdOf.apply(row))
                    .filter(date -> !date.isBefore(from) && !date.isAfter(to))
                    .ifPresent(date -> buckets
                            .computeIfAbsent(new SleeperShiftKey(date, shift), key -> new ArrayList<>())
                            .add(row));
        }
        return buckets;
    }

    /** Maps every bucket's rows, keeping the bucket order. */
    public static <E, D> Map<SleeperShiftKey, List<D>> mapBuckets(Map<SleeperShiftKey, List<E>> buckets,
                                                                  Function<E, D> mapper) {
        Map<SleeperShiftKey, List<D>> mapped = new LinkedHashMap<>();
        buckets.forEach((key, rows) -> mapped.put(key, rows.stream().map(mapper).toList()));
        return mapped;
    }

    /** Orders sheets by date, then by the order in which the shifts were requested. */
    public static Comparator<SleeperShiftKey> keyOrder(List<String> shifts) {
        return Comparator.comparing(SleeperShiftKey::shiftDate)
                .thenComparingInt(key -> shifts.indexOf(key.shift()));
    }

    private static String matchShift(String rowShift, List<String> shifts) {
        if (rowShift == null) {
            return null;
        }
        String trimmed = rowShift.trim();
        return shifts.stream().filter(shift -> shift.equalsIgnoreCase(trimmed)).findFirst().orElse(null);
    }

    private static boolean isNightShift(String shift) {
        return NIGHT_SHIFT.equalsIgnoreCase(shift);
    }
}
