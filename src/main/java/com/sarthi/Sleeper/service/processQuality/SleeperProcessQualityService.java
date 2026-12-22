package com.sarthi.Sleeper.service.processQuality;

import com.sarthi.Sleeper.dto.processQuality.SleeperProcessQualityDto;
import com.sarthi.Sleeper.dto.processQuality.SleeperProcessQualityMonthDto;
import com.sarthi.Sleeper.repository.dashboard.SleeperProcessQualityRepository;
import com.sarthi.dto.reports.ManufacturerPoDetailsDto;
import com.sarthi.dto.reports.PoOpenCallDetailsDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Railway Board → Sleeper → Process Inspection Quality.
 * Produced = verified declarations cast in the period. Inspected / accepted / rejected = IC-issued calls with IC date
 * in the period. Defect columns = rejected sleepers of those calls' batches, each sleeper in one group; "Other" is the
 * rest of the rejected Nos, so the five defect columns add up to the rejection %.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SleeperProcessQualityService {

    private static final int DEFAULT_MONTHS = 6;
    private static final int SURFACE = 1, DIMENSIONAL = 2, INSERT = 3, DOWEL = 4;

    private final SleeperProcessQualityRepository repository;

    public List<SleeperProcessQualityDto> getPlantWiseQuality(LocalDate startDate, LocalDate endDate) {
        LocalDate end = endDate != null ? endDate : LocalDate.now();
        LocalDate start = startDate != null ? startDate : end.minusMonths(DEFAULT_MONTHS);

        Map<String, SleeperProcessQualityDto> rows = new LinkedHashMap<>();
        for (Object[] r : repository.findProducedByPlant(start, end)) {
            row(rows, r[0]).setTotalProduced(num(r[1]));
        }
        for (Object[] r : repository.findInspectedByPlant(start, end)) {
            SleeperProcessQualityDto dto = row(rows, r[0]);
            dto.setTotalInspected(num(r[1]));
            dto.setTotalAccepted(num(r[2]));
            dto.setTotalRejected(num(r[3]));
            dto.setInspectedSets(num(r[4]));
        }
        Map<String, long[]> groups = new HashMap<>();
        for (Object[] r : repository.findDefectGroupsByPlant(start, end)) {
            groups.computeIfAbsent(str(r[0]), k -> new long[5])[(int) num(r[1]) - 1] += num(r[2]);
        }

        Map<String, Object[]> names = new HashMap<>();
        for (Object[] r : repository.findPlantNames()) names.put(str(r[0]), r);

        rows.forEach((key, dto) -> {
            Object[] n = names.get(key);
            dto.setPlantId(n != null ? str(n[1]) : key);
            dto.setPlantName(n != null && !str(n[2]).isEmpty() ? str(n[2]) : key);
            dto.setCompanyName(n != null ? str(n[3]) : "");
            applyDefects(dto, groups.getOrDefault(key, new long[5]));
        });

        List<SleeperProcessQualityDto> list = new ArrayList<>(rows.values());
        list.sort(Comparator.comparing(SleeperProcessQualityDto::getCompanyName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(SleeperProcessQualityDto::getPlantName, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    public List<SleeperProcessQualityMonthDto> getPlantMonthWise(String plantId, LocalDate startDate, LocalDate endDate) {
        LocalDate end = endDate != null ? endDate : LocalDate.now();
        LocalDate start = startDate != null ? startDate : end.minusMonths(DEFAULT_MONTHS);
        return toMonths(repository.findMonthlyByPlant(plantKey(plantId), start, end));
    }

    /** All plants, month-wise: the Chart View's monthly rejection trend. */
    public List<SleeperProcessQualityMonthDto> getMonthlyTrend(LocalDate startDate, LocalDate endDate) {
        LocalDate end = endDate != null ? endDate : LocalDate.now();
        LocalDate start = startDate != null ? startDate : end.minusMonths(DEFAULT_MONTHS);
        return toMonths(repository.findMonthlyAll(start, end));
    }

    private static List<SleeperProcessQualityMonthDto> toMonths(List<Object[]> rows) {
        List<SleeperProcessQualityMonthDto> list = new ArrayList<>();
        for (Object[] r : rows) {
            SleeperProcessQualityMonthDto dto = new SleeperProcessQualityMonthDto();
            dto.setMonth(str(r[0]));
            dto.setInspected(num(r[1]));
            dto.setRejected(num(r[2]));
            dto.setRejectionPercent(pct(dto.getRejected(), dto.getInspected()));
            list.add(dto);
        }
        return list;
    }

    public List<ManufacturerPoDetailsDto> getPlantPoDetails(String plantId) {
        List<ManufacturerPoDetailsDto> list = new ArrayList<>();
        for (Object[] r : repository.findPlantPoDetails(plantKey(plantId))) {
            if (r[0] == null) continue;
            list.add(ManufacturerPoDetailsDto.builder()
                    .poNumber(str(r[0]))
                    .poDate(r[1] != null ? r[1].toString() : "-")
                    .poQuantity(num(r[2]))
                    .openInspectionCalls((int) num(r[3]))
                    .build());
        }
        return list;
    }

    public List<PoOpenCallDetailsDto> getPoOpenCalls(String poNo, String plantId) {
        List<PoOpenCallDetailsDto> list = new ArrayList<>();
        for (Object[] r : repository.findOpenCalls(poNo.trim(), plantKey(plantId))) {
            if (r[0] == null) continue;
            list.add(PoOpenCallDetailsDto.builder()
                    .callNo(str(r[0]))
                    .callDate(r[1] != null ? r[1].toString() : "-")
                    .desiredDate(r[2] != null ? r[2].toString() : "-")
                    .offeredQty(num(r[3]))
                    .stage(r[4] != null ? r[4].toString() : "-")
                    .status(r[5] != null ? r[5].toString() : "-")
                    .placeOfInspection(r[6] != null ? r[6].toString() : "-")
                    .build());
        }
        return list;
    }

    private static void applyDefects(SleeperProcessQualityDto dto, long[] g) {
        long base = dto.getTotalInspected();
        long other = Math.max(0, dto.getTotalRejected()
                - g[SURFACE - 1] - g[DIMENSIONAL - 1] - g[INSERT - 1] - g[DOWEL - 1]);
        dto.setRejectionPercent(pct(dto.getTotalRejected(), base));
        dto.setSurfaceRejected(g[SURFACE - 1]);
        dto.setSurfacePercent(pct(g[SURFACE - 1], base));
        dto.setDimensionalRejected(g[DIMENSIONAL - 1]);
        dto.setDimensionalPercent(pct(g[DIMENSIONAL - 1], base));
        dto.setInsertRejected(g[INSERT - 1]);
        dto.setInsertPercent(pct(g[INSERT - 1], base));
        dto.setDowelRejected(g[DOWEL - 1]);
        dto.setDowelPercent(pct(g[DOWEL - 1], base));
        dto.setOtherRejected(other);
        dto.setOtherPercent(pct(other, base));
    }

    private static SleeperProcessQualityDto row(Map<String, SleeperProcessQualityDto> rows, Object key) {
        return rows.computeIfAbsent(str(key), k -> new SleeperProcessQualityDto());
    }

    /** Same cleaning as the queries: no leading ':', no spaces, upper case. */
    private static String plantKey(String plantId) {
        String p = plantId == null ? "" : plantId.trim();
        if (p.startsWith(":")) p = p.substring(1);
        return p.replace(" ", "").toUpperCase();
    }

    private static double pct(long part, long whole) {
        return whole > 0 ? Math.round(part * 10000.0 / whole) / 100.0 : 0.0;
    }

    private static long num(Object o) {
        return o instanceof Number n ? Math.round(n.doubleValue()) : 0L;
    }

    private static String str(Object o) {
        return o != null ? o.toString().trim() : "";
    }
}
