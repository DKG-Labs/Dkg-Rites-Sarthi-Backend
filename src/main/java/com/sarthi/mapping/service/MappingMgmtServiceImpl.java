package com.sarthi.mapping.service;

import com.sarthi.mapping.dto.MappingDtos.Anchor;
import com.sarthi.mapping.dto.MappingDtos.Audit;
import com.sarthi.mapping.dto.MappingDtos.Candidates;
import com.sarthi.mapping.dto.MappingDtos.CategorySummary;
import com.sarthi.mapping.dto.MappingDtos.DeactivateRequest;
import com.sarthi.mapping.dto.MappingDtos.EntityView;
import com.sarthi.mapping.dto.MappingDtos.GroupSummary;
import com.sarthi.mapping.dto.MappingDtos.Option;
import com.sarthi.mapping.dto.MappingDtos.Page;
import com.sarthi.mapping.dto.MappingDtos.Row;
import com.sarthi.mapping.dto.MappingDtos.SaveRequest;
import com.sarthi.mapping.dto.MappingDtos.SaveResult;
import com.sarthi.mapping.dto.MappingDtos.Summary;
import com.sarthi.mapping.entity.MappingAudit;
import com.sarthi.mapping.model.MappingCategory;
import com.sarthi.mapping.model.MappingCategory.Side;
import com.sarthi.mapping.model.MappingProduct;
import com.sarthi.mapping.model.MappingSnapshot;
import com.sarthi.mapping.model.MappingStatus;
import com.sarthi.mapping.repository.MappingAuditRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

@Service
@RequiredArgsConstructor
public class MappingMgmtServiceImpl implements MappingMgmtService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_OPTIONS = 50;
    private static final DateTimeFormatter IST_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final MappingAccess access;
    private final MappingSnapshotBuilder snapshotBuilder;
    private final MappingRegisterBuilder registerBuilder;
    private final MappingWorkspaceBuilder workspaceBuilder;
    private final MappingEntityViewBuilder entityViewBuilder;
    private final MappingSaveHandler saveHandler;
    private final MappingAuditRepository mappingAuditRepository;

    @Override
    public Summary summary() {
        access.requireAdmin();
        MappingSnapshot snap = snapshotBuilder.get();
        List<Row> all = new ArrayList<>();
        List<CategorySummary> categories = new ArrayList<>();
        for (MappingCategory c : MappingCategory.values()) {
            List<Row> rows = registerBuilder.rows(snap, c, null);
            all.addAll(rows);
            categories.add(new CategorySummary(c.code(), c.label(), rows.size(), counts(rows)));
        }
        List<GroupSummary> byRio = new ArrayList<>();
        MappingSnapshot.RIOS.forEach(r -> byRio.add(group(r, r, all, row -> r.equals(row.rio()))));
        List<GroupSummary> byProduct = new ArrayList<>();
        for (MappingProduct p : MappingProduct.values()) {
            byProduct.add(group(p.name(), p.label(), all, row -> p.name().equals(row.product())
                    && (MappingCategory.MAIN_IE.code().equals(row.category()) || MappingCategory.PROCESS_IE.code().equals(row.category()))));
        }
        Map<String, Integer> counts = counts(all);
        int done = counts.get(MappingStatus.COMPLETED.code());
        return new Summary(all.size(), done, all.isEmpty() ? 0 : Math.round(done * 100f / all.size()), counts,
                categories, byRio, byProduct, MappingRegisterBuilder.MIN_PROCESS_IES);
    }

    @Override
    public Page<Row> register(String category, String product, String status, String rio, String q, int page, int size) {
        access.requireAdmin();
        MappingCategory c = MappingCategory.of(category);
        List<Row> rows = registerBuilder.rows(snapshotBuilder.get(), c, optionalProduct(product));
        String st = lower(status);
        String r = MappingSnapshot.rioCode(rio);
        String query = lower(q);
        List<Row> filtered = rows.stream()
                .filter(x -> st.isEmpty() || st.equals(x.status()))
                .filter(x -> r.isEmpty() || r.equals(x.rio()))
                .filter(x -> query.isEmpty() || (x.id() + " " + x.name() + " " + x.sub()).toLowerCase(Locale.ROOT).contains(query))
                .toList();
        return page(filtered, page, size);
    }

    @Override
    public Page<Row> conflicts(String category, String product, int page, int size) {
        access.requireAdmin();
        MappingSnapshot snap = snapshotBuilder.get();
        MappingProduct p = optionalProduct(product);
        List<Row> out = new ArrayList<>();
        for (MappingCategory c : MappingCategory.values()) {
            if (!lower(category).isEmpty() && !c.code().equals(lower(category))) continue;
            registerBuilder.rows(snap, c, p).stream().filter(x -> MappingStatus.CONFLICT.code().equals(x.status())).forEach(out::add);
        }
        return page(out, page, size);
    }

    @Override
    public Page<Anchor> anchors(String category, String product, String side, String q, int page, int size) {
        access.requireAdmin();
        MappingCategory c = MappingCategory.of(category);
        List<Anchor> anchors = workspaceBuilder.anchors(snapshotBuilder.get(), c, productFor(c, product), side(side), q);
        return page(anchors, page, size);
    }

    @Override
    public Candidates candidates(String category, String product, String side, String anchorId) {
        access.requireAdmin();
        MappingCategory c = MappingCategory.of(category);
        return workspaceBuilder.candidates(snapshotBuilder.get(), c, productFor(c, product), side(side), anchorId);
    }

    @Override
    @Transactional
    public SaveResult save(SaveRequest request) {
        return saveHandler.save(request, access.requireAdmin());
    }

    @Override
    @Transactional
    public SaveResult deactivate(DeactivateRequest request) {
        return saveHandler.deactivate(request, access.requireAdmin());
    }

    @Override
    public EntityView entity(String type, String id, String product) {
        access.requireAdmin();
        return entityViewBuilder.build(snapshotBuilder.get(), type, id, product);
    }

    @Override
    public List<Option> entityOptions(String type, String product, String q) {
        access.requireAdmin();
        MappingSnapshot snap = snapshotBuilder.get();
        String t = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
        List<Option> options = switch (t) {
            case "PLANT" -> workspaceBuilder.entities(snap, MappingCategory.MAIN_IE, MappingProduct.of(product), Side.A);
            case "RIO" -> workspaceBuilder.entities(snap, MappingCategory.EMP_RIO, null, Side.A);
            default -> workspaceBuilder.entities(snap, MappingCategory.EMP_RIO, null, Side.B);
        };
        String query = lower(q);
        return options.stream().filter(o -> query.isEmpty() || (o.label() + " " + o.detail()).toLowerCase(Locale.ROOT).contains(query))
                .limit(MAX_OPTIONS).toList();
    }

    @Override
    public Page<Audit> audit(String category, String entity, int page, int size) {
        access.requireAdmin();
        int s = pageSize(size);
        int p = Math.max(page, 0);
        org.springframework.data.domain.Page<MappingAudit> rows = mappingAuditRepository.search(lower(category),
                entity == null ? "" : entity.trim(), PageRequest.of(p, s));
        return new Page<>(rows.map(this::toAudit).getContent(), rows.getTotalElements(), p, s);
    }

    private Audit toAudit(MappingAudit a) {
        String label = MappingCategory.of(a.getCategory()).label();
        return new Audit(a.getId(), a.getCategory(), label, a.getProduct(), a.getEntityA(), a.getEntityB(), a.getAction(),
                a.getPrevId(), a.getNewId(), a.getPrevValue(), a.getNewValue(), a.getRemarks(), a.getSource(),
                a.getChangedBy(), a.getChangedAt() == null ? "" : a.getChangedAt().format(IST_TIME));
    }

    private static Map<String, Integer> counts(List<Row> rows) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (MappingStatus s : MappingStatus.values()) counts.put(s.code(), 0);
        rows.forEach(r -> counts.merge(r.status(), 1, Integer::sum));
        return counts;
    }

    private static GroupSummary group(String key, String label, List<Row> all, Predicate<Row> filter) {
        List<Row> rows = all.stream().filter(filter).toList();
        Map<String, Integer> counts = counts(rows);
        return new GroupSummary(key, label, rows.size(), counts.get(MappingStatus.COMPLETED.code()), counts);
    }

    private static <T> Page<T> page(List<T> items, int page, int size) {
        int s = pageSize(size);
        int p = Math.max(page, 0);
        int from = Math.min(p * s, items.size());
        return new Page<>(items.subList(from, Math.min(from + s, items.size())), items.size(), p, s);
    }

    private static int pageSize(int size) {
        return size <= 0 ? 20 : Math.min(size, MAX_PAGE_SIZE);
    }

    private static MappingProduct productFor(MappingCategory c, String product) {
        return c.needsProduct() ? MappingProduct.of(product) : null;
    }

    private static MappingProduct optionalProduct(String product) {
        return product == null || product.isBlank() ? null : MappingProduct.of(product);
    }

    private static Side side(String s) {
        return "B".equalsIgnoreCase(s == null ? "" : s.trim()) ? Side.B : Side.A;
    }

    private static String lower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }
}
