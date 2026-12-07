package com.sarthi.SRailPad.service.Impl.dashboard;

import com.sarthi.SRailPad.dto.dashboard.RailPadProcessQualityDto;
import com.sarthi.SRailPad.dto.dashboard.RailPadProcessQualityMonthDto;
import com.sarthi.SRailPad.repository.dashboard.RailPadProcessQualityRepository;
import com.sarthi.SRailPad.service.dashboard.RailPadProcessQualityService;
import com.sarthi.SRailPad.util.RailPadRejectionBuckets;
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
import java.util.TreeMap;
import java.util.TreeSet;

import static com.sarthi.SRailPad.util.RailPadRejectionBuckets.BUBBLES_BLISTERS;
import static com.sarthi.SRailPad.util.RailPadRejectionBuckets.SHORT_MOULDING;
import static com.sarthi.SRailPad.util.RailPadRejectionBuckets.SURFACE_ROUGHNESS;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RailPadProcessQualityServiceImpl implements RailPadProcessQualityService {

    private static final int DEFAULT_MONTHS = 6;

    private final RailPadProcessQualityRepository repository;

    @Override
    public List<RailPadProcessQualityDto> getPlantWiseQuality(LocalDate startDate, LocalDate endDate) {
        LocalDate end = endDate != null ? endDate : LocalDate.now();
        LocalDate start = startDate != null ? startDate : end.minusMonths(DEFAULT_MONTHS);

        Map<String, RailPadProcessQualityDto> rows = new LinkedHashMap<>();
        Map<String, long[]> buckets = new LinkedHashMap<>();

        for (Object[] r : repository.findProducedByPlant(start, end)) {
            row(rows, r).setTotalProduced(num(r[2]));
        }
        for (Object[] r : repository.findInspectedByPlant(start, end)) {
            RailPadProcessQualityDto dto = row(rows, r);
            dto.setTotalInspected(num(r[2]));
            dto.setInspectedSets(num(r[3]));
        }
        for (Object[] r : repository.findAcceptedByPlant(start, end)) {
            row(rows, r).setTotalAccepted(num(r[2]));
        }
        for (Object[] r : repository.findRejectionsByPlant(start, end)) {
            row(rows, r);
            long[] b = buckets.computeIfAbsent(key(r), k -> new long[RailPadRejectionBuckets.SIZE]);
            RailPadRejectionBuckets.add(b, str(r[2]), num(r[3]), r[4] != null ? num(r[4]) : 1L);
        }

        Map<String, String[]> plantNames = new HashMap<>();
        for (Object[] r : repository.findPlantNames()) {
            plantNames.put(cleanPlant(str(r[1])), new String[]{str(r[2]), str(r[3])});
        }

        // Vendor name from railpad_pincode_poi_mapping: POI code (plant_id prefix) first, then vendor code
        Map<String, String> companyByPoi = new HashMap<>();
        Map<String, String> companyByVendor = new HashMap<>();
        for (Object[] r : repository.findCompanyNames()) {
            companyByVendor.putIfAbsent(str(r[0]), str(r[2]));
            companyByPoi.putIfAbsent(str(r[1]), str(r[2]));
        }

        rows.forEach((k, dto) -> {
            String[] names = plantNames.get(dto.getPlantId());
            dto.setPlantName(names != null && !names[0].isBlank() ? names[0] : dto.getPlantId());
            String poi = dto.getPlantId().split("/", 2)[0].replace(":", "").trim();
            String company = companyByPoi.getOrDefault(poi,
                    companyByVendor.get(dto.getVendorCode().replace(":", "").trim()));
            dto.setCompanyName(company != null ? company : (names != null ? names[1] : ""));
            applyRejections(dto, buckets.getOrDefault(k, new long[RailPadRejectionBuckets.SIZE]));
        });

        List<RailPadProcessQualityDto> list = new ArrayList<>(rows.values());
        list.sort(Comparator.comparing(RailPadProcessQualityDto::getCompanyName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(RailPadProcessQualityDto::getPlantName, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    @Override
    public List<RailPadProcessQualityMonthDto> getPlantMonthWise(String plantId, LocalDate startDate, LocalDate endDate) {
        LocalDate end = endDate != null ? endDate : LocalDate.now();
        LocalDate start = startDate != null ? startDate : end.minusMonths(DEFAULT_MONTHS);

        Map<String, long[]> monthBuckets = new TreeMap<>();
        Map<String, Long> monthInspected = new TreeMap<>();
        for (Object[] r : repository.findMonthlyInspected(cleanPlant(plantId), start, end)) {
            monthInspected.put(str(r[0]), num(r[1]));
        }
        for (Object[] r : repository.findMonthlyRejections(cleanPlant(plantId), start, end)) {
            long[] b = monthBuckets.computeIfAbsent(str(r[0]), k -> new long[RailPadRejectionBuckets.SIZE]);
            RailPadRejectionBuckets.add(b, str(r[1]), num(r[2]), r[3] != null ? num(r[3]) : 1L);
        }

        TreeSet<String> months = new TreeSet<>(monthInspected.keySet());
        months.addAll(monthBuckets.keySet());

        List<RailPadProcessQualityMonthDto> list = new ArrayList<>();
        for (String month : months) {
            long[] b = monthBuckets.getOrDefault(month, new long[RailPadRejectionBuckets.SIZE]);
            RailPadProcessQualityMonthDto dto = new RailPadProcessQualityMonthDto();
            dto.setMonth(month);
            dto.setInspected(monthInspected.getOrDefault(month, 0L));
            dto.setProcessRejected(RailPadRejectionBuckets.total(b));
            dto.setProcessRejPercent(pct(dto.getProcessRejected(), dto.getInspected()));
            dto.setShortMoulding(b[SHORT_MOULDING]);
            dto.setBubblesBlisters(b[BUBBLES_BLISTERS]);
            dto.setSurfaceRoughness(b[SURFACE_ROUGHNESS]);
            dto.setSizeShape(RailPadRejectionBuckets.sizeShape(b));
            dto.setOther(RailPadRejectionBuckets.other(b));
            list.add(dto);
        }
        return list;
    }

    @Override
    public List<ManufacturerPoDetailsDto> getPlantPoDetails(String plantId) {
        List<ManufacturerPoDetailsDto> list = new ArrayList<>();
        for (Object[] r : repository.findPlantPoDetails(cleanPlant(plantId))) {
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

    @Override
    public List<PoOpenCallDetailsDto> getPoOpenCalls(String poNo, String plantId) {
        List<PoOpenCallDetailsDto> list = new ArrayList<>();
        for (Object[] r : repository.findOpenCalls(poNo, cleanPlant(plantId))) {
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

    private static void applyRejections(RailPadProcessQualityDto dto, long[] b) {
        long base = dto.getTotalInspected();
        long sizeShape = RailPadRejectionBuckets.sizeShape(b);
        long other = RailPadRejectionBuckets.other(b);
        dto.setTotalRejected(RailPadRejectionBuckets.total(b));
        dto.setRejectionPercent(pct(dto.getTotalRejected(), base));
        dto.setShortMouldingRejected(b[SHORT_MOULDING]);
        dto.setShortMouldingPercent(pct(b[SHORT_MOULDING], base));
        dto.setBubblesBlistersRejected(b[BUBBLES_BLISTERS]);
        dto.setBubblesBlistersPercent(pct(b[BUBBLES_BLISTERS], base));
        dto.setSurfaceRoughnessRejected(b[SURFACE_ROUGHNESS]);
        dto.setSurfaceRoughnessPercent(pct(b[SURFACE_ROUGHNESS], base));
        dto.setSizeShapeRejected(sizeShape);
        dto.setSizeShapePercent(pct(sizeShape, base));
        dto.setOtherRejected(other);
        dto.setOtherPercent(pct(other, base));
    }

    private static RailPadProcessQualityDto row(Map<String, RailPadProcessQualityDto> rows, Object[] r) {
        return rows.computeIfAbsent(key(r), k -> {
            RailPadProcessQualityDto dto = new RailPadProcessQualityDto();
            dto.setVendorCode(str(r[0]));
            dto.setPlantId(cleanPlant(str(r[1])));
            return dto;
        });
    }

    /** Row key = cleaned plant id; vendor code is not part of it (stored inconsistently). */
    private static String key(Object[] r) {
        return cleanPlant(str(r[1]));
    }

    private static String cleanPlant(String plantId) {
        String p = plantId == null ? "" : plantId.trim();
        return p.startsWith(":") ? p.substring(1).trim() : p;
    }

    private static double pct(long part, long whole) {
        return whole > 0 ? Math.round(part * 10000.0 / whole) / 100.0 : 0.0;
    }

    private static long num(Object o) {
        return o instanceof Number n ? n.longValue() : 0L;
    }

    private static String str(Object o) {
        return o != null ? o.toString().trim() : "";
    }
}
