package com.sarthi.railpaddrawing.service.impl;

import com.sarthi.railpaddrawing.dto.RailPadDrawingsDto;
import com.sarthi.railpaddrawing.dto.RailPadDrawingsDto.MainDrawing;
import com.sarthi.railpaddrawing.dto.RailPadDrawingsDto.NcrgrspDrawing;
import com.sarthi.railpaddrawing.dto.RailPadDrawingsDto.PadType;
import com.sarthi.railpaddrawing.dto.RailPadDrawingsDto.Part;
import com.sarthi.railpaddrawing.repository.RailPadDrawingQueryRepository;
import com.sarthi.railpaddrawing.service.RailPadDrawingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RailPadDrawingServiceImpl implements RailPadDrawingService {

    /** Masters change rarely; edits clear the cache at once, this only bounds staleness across servers. */
    private static final long CACHE_TTL_MS = 10 * 60 * 1000L;

    private final RailPadDrawingQueryRepository repository;

    private volatile RailPadDrawingsDto cached;
    private volatile long cachedAt;

    @Override
    @Transactional(readOnly = true)
    public RailPadDrawingsDto getAll() {
        RailPadDrawingsDto c = cached;
        if (c != null && System.currentTimeMillis() - cachedAt < CACHE_TTL_MS) return c;
        RailPadDrawingsDto fresh = load();
        cached = fresh;
        cachedAt = System.currentTimeMillis();
        return fresh;
    }

    @Override
    public void evictCache() {
        cached = null;
    }

    private RailPadDrawingsDto load() {
        List<PadType> padTypes = repository.findPadTypes().stream()
                .map(r -> new PadType(lng(r[0]), str(r[1]), str(r[2]), dec(r[3]), integer(r[4]), bool(r[5])))
                .toList();

        List<MainDrawing> grsp = new ArrayList<>();
        List<MainDrawing> cgrsp = new ArrayList<>();
        for (Object[] r : repository.findGrspAndCgrspDrawings()) {
            MainDrawing d = new MainDrawing(lng(r[1]), str(r[2]), str(r[3]), str(r[4]), dec(r[5]), bool(r[6]),
                    integer(r[7]), bool(r[8]));
            ("GRSP".equals(str(r[0])) ? grsp : cgrsp).add(d);
        }

        Map<Long, List<Part>> partsByDrawing = new LinkedHashMap<>();
        List<Part> productionList = new ArrayList<>();
        for (Object[] r : repository.findNcrgrspParts()) {
            Part p = new Part(lng(r[0]), str(r[2]), integer(r[3]), str(r[4]), integer(r[5]), bool(r[6]));
            Long drawingId = lng(r[1]);
            if (drawingId == null) productionList.add(p);
            else partsByDrawing.computeIfAbsent(drawingId, k -> new ArrayList<>()).add(p);
        }

        List<NcrgrspDrawing> ncrgrsp = repository.findNcrgrspDrawings().stream()
                .map(r -> new NcrgrspDrawing(lng(r[0]), str(r[1]), str(r[2]), bool(r[3]), bool(r[4]), integer(r[5]),
                        bool(r[6]), partsByDrawing.getOrDefault(lng(r[0]), List.of())))
                .toList();

        return new RailPadDrawingsDto(padTypes, grsp, cgrsp, ncrgrsp, productionList);
    }

    private static String str(Object o) {
        return o == null ? null : o.toString();
    }

    private static Long lng(Object o) {
        return o instanceof Number n ? n.longValue() : null;
    }

    private static int integer(Object o) {
        return o instanceof Number n ? n.intValue() : 0;
    }

    private static BigDecimal dec(Object o) {
        return o == null ? null : new BigDecimal(o.toString());
    }

    private static boolean bool(Object o) {
        if (o instanceof Boolean b) return b;
        return o instanceof Number n && n.intValue() != 0;
    }
}
