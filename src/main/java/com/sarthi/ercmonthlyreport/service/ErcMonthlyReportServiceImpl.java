package com.sarthi.ercmonthlyreport.service;

import com.sarthi.ercmonthlyreport.dto.ErcDefectReportDTO;
import com.sarthi.ercmonthlyreport.dto.ErcDefectRowDTO;
import com.sarthi.ercmonthlyreport.dto.ErcPlantRowDTO;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class ErcMonthlyReportServiceImpl implements ErcMonthlyReportService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final long PAST_MONTH_TTL_MS = 60 * 60 * 1000L;    // closed months rarely change
    private static final long CURRENT_MONTH_TTL_MS = 10 * 60 * 1000L;

    private final InspectionCallRepository inspectionCallRepository;
    private final ConcurrentHashMap<YearMonth, Object[]> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<YearMonth, Object[]> plantCache = new ConcurrentHashMap<>();

    @Override
    @Transactional(readOnly = true)
    public List<ErcPlantRowDTO> getPlantReport(YearMonth month) {
        long now = System.currentTimeMillis();
        long ttl = month.equals(YearMonth.now(IST)) ? CURRENT_MONTH_TTL_MS : PAST_MONTH_TTL_MS;
        Object[] hit = plantCache.get(month);
        @SuppressWarnings("unchecked")
        List<ErcPlantRowDTO> rows = hit != null && now - (Long) hit[0] < ttl ? (List<ErcPlantRowDTO>) hit[1] : null;
        if (rows == null) {
            rows = loadPlants(month);
            plantCache.put(month, new Object[]{now, rows});
        }
        fillQtyUnderProcess(rows, month); // live, never cached
        return rows;
    }

    /** Units with a process IC in the month; FY figures 1 April -> month end. */
    private List<ErcPlantRowDTO> loadPlants(YearMonth month) {
        LocalDate end = month.atEndOfMonth();
        LocalDate fyStart = fyStartOf(end);
        Map<String, Object[]> fy = new HashMap<>();
        for (Object[] r : inspectionCallRepository.fetchProcessIcStatsByPoi(fyStart, end)) fy.put(str(r[0]), r);

        return inspectionCallRepository.fetchProcessIcStatsByPoi(month.atDay(1), end).stream().map(r -> {
            ErcPlantRowDTO d = new ErcPlantRowDTO();
            d.setPoiCode(str(r[0]));
            d.setManufacturer(str(r[1]));
            d.setRio(str(r[2]));
            // accepted = tempering accepted; inspected = accepted + rejected (same rule as the RB dashboard)
            d.setProcessAccepted(dbl(r[3]));
            d.setProcessRejectedQty(dbl(r[4]));
            d.setProcessInspected(d.getProcessAccepted() + d.getProcessRejectedQty());
            Object[] f = fy.get(d.getPoiCode());
            if (f != null) {
                d.setFyAccepted(dbl(f[3]));
                d.setFyRejected(dbl(f[4]));
                d.setFyInspected(d.getFyAccepted() + d.getFyRejected());
            }
            return d;
        }).toList();
    }

    /**
     * Qty under process per unit for the month:
     * tempering accepted till today (every process call except withdrawn / rejected / cancelled)
     * − tempering accepted of the calls whose IC was issued up to the month end (today for the current month).
     */
    private void fillQtyUnderProcess(List<ErcPlantRowDTO> rows, YearMonth month) {
        if (rows.isEmpty()) return;
        LocalDate asOn = qtyUnderProcessDate(month);
        Map<String, Double> underProcess = new HashMap<>();
        for (Object[] r : inspectionCallRepository.fetchQtyUnderProcessByPoi(asOn)) {
            underProcess.put(str(r[0]), Math.max(0, dbl(r[1]) - dbl(r[2])));
        }
        rows.forEach(d -> d.setQtyUnderProcess(underProcess.getOrDefault(d.getPoiCode(), 0d)));
    }

    /** Month end, or today while the month is still running. */
    static LocalDate qtyUnderProcessDate(YearMonth month) {
        LocalDate today = LocalDate.now(IST);
        LocalDate end = month.atEndOfMonth();
        return end.isAfter(today) ? today : end;
    }

    private static LocalDate fyStartOf(LocalDate d) {
        return LocalDate.of(d.getMonthValue() >= 4 ? d.getYear() : d.getYear() - 1, 4, 1);
    }

    private static double dbl(Object o) {
        return o instanceof Number n ? n.doubleValue() : 0d;
    }

    @Override
    @Transactional(readOnly = true)
    public ErcDefectReportDTO getDefectReport(YearMonth month) {
        long now = System.currentTimeMillis();
        long ttl = month.equals(YearMonth.now(IST)) ? CURRENT_MONTH_TTL_MS : PAST_MONTH_TTL_MS;
        Object[] hit = cache.get(month);
        if (hit != null && now - (Long) hit[0] < ttl) {
            return (ErcDefectReportDTO) hit[1];
        }
        ErcDefectReportDTO report = load(month);
        cache.put(month, new Object[]{now, report});
        return report;
    }

    private ErcDefectReportDTO load(YearMonth month) {
        LocalDate start = month.atDay(1);
        LocalDate end = month.atEndOfMonth();
        List<ErcDefectRowDTO> rows = inspectionCallRepository.fetchProcessDefectsByPoi(start, end)
                .stream().map(this::toRow).toList();

        ErcDefectRowDTO total = new ErcDefectRowDTO();
        total.setManufacturer("Total");
        rows.forEach(r -> add(total, r));
        finish(total);

        ErcDefectReportDTO dto = new ErcDefectReportDTO();
        dto.setStartDate(start);
        dto.setEndDate(end);
        dto.setRows(rows);
        dto.setTotal(total);
        return dto;
    }

    /** Column order as in InspectionCallRepository.fetchProcessDefectsByPoi (first column = place of inspection). */
    private ErcDefectRowDTO toRow(Object[] r) {
        ErcDefectRowDTO d = new ErcDefectRowDTO();
        d.setVendorCode(str(r[0]));
        d.setManufacturer(str(r[1]));
        d.setRio(str(r[2]));
        d.setInspected(num(r[3]));
        d.setRejected(num(r[4]));
        d.setRodDia(num(r[5]));
        d.setCutBarLength(num(r[6]));
        d.setShearedEdges(num(r[7]));
        d.setSurfaceDefects(num(r[8]));
        d.setTurningLength(num(r[9]));
        d.setTurningDiameter(num(r[10]));
        d.setMpi(num(r[11]));
        d.setDimension(num(r[12]));
        d.setForgingEmbossing(num(r[13]));
        d.setMarking(num(r[14]));
        d.setHardness(num(r[15]));
        finish(d);
        return d;
    }

    /** Accepted, % and Others from the totals and the classified defects. */
    private void finish(ErcDefectRowDTO d) {
        d.setAccepted(Math.max(0, d.getInspected() - d.getRejected()));
        d.setRejectionPct(d.getInspected() > 0 ? Math.round(d.getRejected() * 10000.0 / d.getInspected()) / 100.0 : 0);
        long classified = d.getRodDia() + d.getCutBarLength() + d.getShearedEdges() + d.getSurfaceDefects()
                + d.getTurningLength() + d.getTurningDiameter() + d.getMpi() + d.getDimension()
                + d.getForgingEmbossing() + d.getMarking() + d.getHardness();
        d.setOthers(Math.max(0, d.getRejected() - classified));
    }

    private void add(ErcDefectRowDTO t, ErcDefectRowDTO r) {
        t.setInspected(t.getInspected() + r.getInspected());
        t.setRejected(t.getRejected() + r.getRejected());
        t.setRodDia(t.getRodDia() + r.getRodDia());
        t.setCutBarLength(t.getCutBarLength() + r.getCutBarLength());
        t.setShearedEdges(t.getShearedEdges() + r.getShearedEdges());
        t.setSurfaceDefects(t.getSurfaceDefects() + r.getSurfaceDefects());
        t.setTurningLength(t.getTurningLength() + r.getTurningLength());
        t.setTurningDiameter(t.getTurningDiameter() + r.getTurningDiameter());
        t.setMpi(t.getMpi() + r.getMpi());
        t.setDimension(t.getDimension() + r.getDimension());
        t.setForgingEmbossing(t.getForgingEmbossing() + r.getForgingEmbossing());
        t.setMarking(t.getMarking() + r.getMarking());
        t.setHardness(t.getHardness() + r.getHardness());
    }

    private static String str(Object o) {
        return o != null ? o.toString() : null;
    }

    private static long num(Object o) {
        return o instanceof Number n ? n.longValue() : 0L;
    }
}
