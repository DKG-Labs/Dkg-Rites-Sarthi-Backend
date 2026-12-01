package com.sarthi.mapping.service;

import com.sarthi.SRailPad.entity.raipadMapping.RailPoiIeMapping;
import com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants;
import com.sarthi.SRailPad.repository.RailPoiIeMappingRepository;
import com.sarthi.SRailPad.repository.RailVendorPlantsRepository;
import com.sarthi.SRailPad.service.RailWorkflowService;
import com.sarthi.Sleeper.entity.SleeperPoiIeMapping;
import com.sarthi.Sleeper.entity.VendorPlant;
import com.sarthi.Sleeper.repository.SleeperPoiIeMappingRepository;
import com.sarthi.Sleeper.repository.VendorPlantRepository;
import com.sarthi.entity.IePincodePoiMapping;
import com.sarthi.entity.PoiProcessIeMapping;
import com.sarthi.entity.UserMaster;
import com.sarthi.mapping.MappingValidationException;
import com.sarthi.mapping.entity.MappingAudit;
import com.sarthi.mapping.model.MappingCategory;
import com.sarthi.mapping.model.MappingProduct;
import com.sarthi.mapping.model.MappingSnapshot;
import com.sarthi.mapping.model.MappingSnapshot.Emp;
import com.sarthi.mapping.model.MappingSnapshot.Plant;
import com.sarthi.mapping.model.MappingSnapshot.PlantLink;
import com.sarthi.mapping.repository.MappingAuditRepository;
import com.sarthi.mapping.service.MappingPairs.Pair;
import com.sarthi.repository.IePincodePoiMappingRepository;
import com.sarthi.repository.PoiProcessIeMappingRepository;
import com.sarthi.repository.UserMasterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Writes a whole save in bulk: one read + one saveAll per table, one batch delete per mapping table and one
 * saveAll for the audit rows (no per-row queries). Callers validate first and hold the transaction.
 */
@Component
@RequiredArgsConstructor
public class MappingWriter {

    static final String CREATE = "CREATE";
    static final String REPLACE = "REPLACE";
    static final String DEACTIVATE = "DEACTIVATE";
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final UserMasterRepository userMasterRepository;
    private final VendorPlantRepository vendorPlantRepository;
    private final RailVendorPlantsRepository railVendorPlantsRepository;
    private final IePincodePoiMappingRepository iePincodePoiMappingRepository;
    private final PoiProcessIeMappingRepository poiProcessIeMappingRepository;
    private final SleeperPoiIeMappingRepository sleeperPoiIeMappingRepository;
    private final RailPoiIeMappingRepository railPoiIeMappingRepository;
    private final RailWorkflowService railWorkflowService;
    private final MappingAuditRepository mappingAuditRepository;

    /** Context of one save: who, why, and the data the rules were checked on. */
    record Ctx(MappingSnapshot snap, MappingCategory category, MappingProduct product, UserMaster by, String remarks) { }

    /** One audit row to write: prev / new labels and the ids of the end that changed. */
    record Change(Pair pair, String action, String prev, String next, String prevId, String newId) { }

    /** Removes {@code unlinks}, then adds {@code links} (so a replaced value ends as the new one), then writes the audit. */
    public void apply(Ctx ctx, List<Pair> unlinks, List<Pair> links, List<Change> changes) {
        switch (ctx.category()) {
            case EMP_RIO -> updateUsers(unlinks, links, (u, p) -> u.setRio(null), (u, p) -> u.setRio(p.a()));
            case CM_IE -> updateUsers(unlinks, links, (u, p) -> u.setControllingManagerId(null),
                    (u, p) -> u.setControllingManagerId(Integer.valueOf(p.a())));
            case PLANT_RIO -> updatePlantRios(ctx, unlinks, links);
            case MAIN_IE, PROCESS_IE -> {
                deletePlantLinks(ctx, unlinks);
                insertPlantLinks(ctx, links);
            }
        }
        writeAudit(ctx, changes);
    }

    /** IE / CM ends: one findAllById + one saveAll. Pair.b is the user id in both categories. */
    private void updateUsers(List<Pair> unlinks, List<Pair> links, BiConsumer<UserMaster, Pair> clear, BiConsumer<UserMaster, Pair> set) {
        Set<Integer> ids = new LinkedHashSet<>();
        unlinks.forEach(p -> ids.add(Integer.valueOf(p.b())));
        links.forEach(p -> ids.add(Integer.valueOf(p.b())));
        Map<Integer, UserMaster> users = new HashMap<>();
        userMasterRepository.findAllById(ids).forEach(u -> users.put(u.getUserId(), u));
        unlinks.forEach(p -> clear.accept(user(users, p.b()), p));
        links.forEach(p -> set.accept(user(users, p.b()), p));
        userMasterRepository.saveAll(users.values());
    }

    private static UserMaster user(Map<Integer, UserMaster> users, String id) {
        UserMaster u = users.get(Integer.valueOf(id));
        if (u == null) throw new MappingValidationException("User " + id + " no longer exists. Please refresh.");
        return u;
    }

    /** Sleeper / Rail Pad plant RIO: one findByPlantIdIn + one saveAll. Pair.a = RIO, Pair.b = plant. */
    private void updatePlantRios(Ctx ctx, List<Pair> unlinks, List<Pair> links) {
        Map<String, String> rioByKey = new HashMap<>();
        unlinks.forEach(p -> rioByKey.put(plantKey(ctx, p.b()), null));
        links.forEach(p -> rioByKey.put(plantKey(ctx, p.b()), p.a()));
        List<String> keys = new ArrayList<>(rioByKey.keySet());
        if (keys.isEmpty()) return;
        if (ctx.product() == MappingProduct.SLEEPER) {
            List<VendorPlant> plants = vendorPlantRepository.findByPlantIdIn(keys);
            plants.forEach(v -> v.setRio(rioByKey.get(v.getPlantId())));
            vendorPlantRepository.saveAll(plants);
        } else if (ctx.product() == MappingProduct.RAILPAD) {
            List<RailVendorPlants> plants = railVendorPlantsRepository.findByPlantIdIn(keys);
            plants.forEach(v -> v.setRio(rioByKey.get(v.getPlantId())));
            railVendorPlantsRepository.saveAll(plants);
        }
    }

    /** Stored plant_id (with its original ':' / case) so the IN lookup matches. */
    private static String plantKey(Ctx ctx, String plantId) {
        Plant p = MappingPairs.plant(ctx.snap(), ctx.product(), plantId);
        return p == null ? plantId : p.key();
    }

    /** Every row of these plant + IE pairs (old duplicates included), one batch delete per table. */
    private void deletePlantLinks(Ctx ctx, List<Pair> unlinks) {
        if (unlinks.isEmpty()) return;
        Set<Pair> gone = new LinkedHashSet<>(unlinks);
        List<Long> rowIds = new ArrayList<>();
        for (PlantLink l : ctx.snap().links()) {
            boolean match = l.category() == ctx.category() && l.product() == ctx.product()
                    && gone.contains(new Pair(MappingSnapshot.plantMatchKey(l.plantKey()), l.ieUserId().toString()));
            if (match) rowIds.add(l.rowId());
        }
        if (rowIds.isEmpty()) return;
        switch (ctx.product()) {
            case ERC -> {
                if (ctx.category() == MappingCategory.PROCESS_IE) poiProcessIeMappingRepository.deleteAllByIdInBatch(rowIds);
                else iePincodePoiMappingRepository.deleteAllByIdInBatch(rowIds);
            }
            case SLEEPER -> sleeperPoiIeMappingRepository.deleteAllByIdInBatch(rowIds);
            case RAILPAD -> railPoiIeMappingRepository.deleteAllByIdInBatch(rowIds);
        }
    }

    /** All new rows of the save in one saveAll per table. */
    private void insertPlantLinks(Ctx ctx, List<Pair> links) {
        if (links.isEmpty()) return;
        boolean isProcess = ctx.category() == MappingCategory.PROCESS_IE;
        switch (ctx.product()) {
            case ERC -> insertErc(ctx, links, isProcess);
            case SLEEPER -> sleeperPoiIeMappingRepository.saveAll(build(ctx, links, (p, ie) -> sleeperRow(p, ie, isProcess)));
            case RAILPAD -> {
                Map<String, String> poiByPlant = new HashMap<>();
                Function<Plant, String> poi = p -> poiByPlant.computeIfAbsent(p.key(), k -> railWorkflowService.resolveRailpadPoiCode(k, null));
                railPoiIeMappingRepository.saveAll(build(ctx, links, (p, ie) -> railRow(p, ie, isProcess, poi.apply(p))));
            }
        }
    }

    private void insertErc(Ctx ctx, List<Pair> links, boolean isProcess) {
        if (isProcess) {
            Long by = ctx.by().getUserId() == null ? null : ctx.by().getUserId().longValue();
            poiProcessIeMappingRepository.saveAll(build(ctx, links, (p, ie) -> ercProcessRow(p, ie, by)));
        } else {
            iePincodePoiMappingRepository.saveAll(build(ctx, links, MappingWriter::ercMainRow));
        }
    }

    private static <T> List<T> build(Ctx ctx, List<Pair> links, java.util.function.BiFunction<Plant, Emp, T> row) {
        List<T> out = new ArrayList<>();
        for (Pair pair : links) {
            out.add(row.apply(MappingPairs.plant(ctx.snap(), ctx.product(), pair.a()), MappingPairs.emp(ctx.snap(), pair.b())));
        }
        return out;
    }

    private static IePincodePoiMapping ercMainRow(Plant p, Emp ie) {
        IePincodePoiMapping m = new IePincodePoiMapping();
        m.setEmployeeCode(ie.empCode());
        m.setProduct("ERC");
        m.setPinCode(p.pinCode());
        m.setPoiCode(p.key());
        m.setIeType("Primary");
        return m;
    }

    private static PoiProcessIeMapping ercProcessRow(Plant p, Emp ie, Long by) {
        PoiProcessIeMapping m = new PoiProcessIeMapping();
        m.setEmployeeCode(ie.empCode());
        m.setPoiCode(p.key());
        m.setCreatedBy(by);
        m.setCreatedDate(new Date());
        return m;
    }

    private static SleeperPoiIeMapping sleeperRow(Plant p, Emp ie, boolean isProcess) {
        if (p.poiCode() == null || p.poiCode().isBlank()) {
            throw new MappingValidationException("Cannot map " + p.label() + ": no POI is set up for this plant's company in Sleeper. Please add the company POI first.");
        }
        SleeperPoiIeMapping m = new SleeperPoiIeMapping();
        m.setPoiCode(p.poiCode());
        m.setPlantId(p.key());
        m.setIeUserId(ie.userId());
        m.setIeType(isProcess ? "Process IE" : "Main IE");
        m.setCreatedDate(LocalDateTime.now(IST));
        return m;
    }

    private static RailPoiIeMapping railRow(Plant p, Emp ie, boolean isProcess, String poiCode) {
        RailPoiIeMapping m = new RailPoiIeMapping();
        m.setPoiCode(poiCode);
        m.setPlantId(p.key());
        m.setIeUserId(ie.userId());
        m.setIeType(isProcess ? "Process IE" : "Main IE");
        m.setCreatedDate(LocalDateTime.now(IST));
        return m;
    }

    private void writeAudit(Ctx ctx, List<Change> changes) {
        String by = ctx.by().getEmployeeCode() != null ? ctx.by().getEmployeeCode() : String.valueOf(ctx.by().getUserId());
        LocalDateTime now = LocalDateTime.now(IST);
        List<MappingAudit> rows = new ArrayList<>();
        for (Change c : changes) {
            MappingAudit a = new MappingAudit();
            a.setCategory(ctx.category().code());
            a.setProduct(ctx.product() == null ? null : ctx.product().name());
            a.setEntityA(c.pair().a());
            a.setEntityB(c.pair().b());
            a.setAction(c.action());
            a.setPrevId(c.prevId());
            a.setNewId(c.newId());
            a.setPrevValue(cut(c.prev(), 255));
            a.setNewValue(cut(c.next(), 255));
            a.setRemarks(cut(ctx.remarks(), 500));
            a.setSource(CmHistoryRecorder.SOURCE_MAPPING_MGMT);
            a.setChangedBy(by);
            a.setChangedAt(now);
            rows.add(a);
        }
        mappingAuditRepository.saveAll(rows);
    }

    private static String cut(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
