package com.sarthi.mapping.service;

import com.sarthi.mapping.model.MappingCategory;
import com.sarthi.mapping.model.MappingProduct;
import com.sarthi.mapping.model.MappingSnapshot;
import com.sarthi.mapping.model.MappingSnapshot.Emp;
import com.sarthi.mapping.model.MappingSnapshot.Plant;
import com.sarthi.mapping.model.MappingSnapshot.PlantLink;
import com.sarthi.mapping.repository.MappingAuditRepository;
import com.sarthi.mapping.repository.MappingReadRepository;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * Builds all mapping data with one lean query per table (12 queries, run in parallel, no per-row lookups).
 * Reads are served from memory: an expired snapshot is returned at once while a new one builds in the background,
 * so a user only waits on the very first load after start-up. Writes call {@link #fresh()} so rules use current data.
 * Every read also compares the latest mapping audit id with the one the snapshot was built at: a save on any server
 * (UAT/prod run several instances, each with its own snapshot) adds an audit row, so the next read rebuilds at once.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MappingSnapshotBuilder {

    /** After this a background refresh starts; changes from other screens show within about this time. */
    private static final long TTL_MS = 60_000L;

    private final MappingReadRepository readRepository;
    private final MappingAuditRepository auditRepository;

    private final ExecutorService pool = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "mapping-snapshot");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean refreshing = new AtomicBoolean(false);
    private volatile MappingSnapshot cached;
    private volatile long cachedAt;
    /** Latest mapping_audit id when the cached snapshot was built. */
    private volatile long cachedMarker = -1L;

    public MappingSnapshot get() {
        MappingSnapshot snap = cached;
        if (snap == null) return firstLoad();
        long marker = auditRepository.latestId();
        if (marker != cachedMarker) return rebuildIfChanged(marker);
        if (System.currentTimeMillis() - cachedAt >= TTL_MS && refreshing.compareAndSet(false, true)) {
            CompletableFuture.runAsync(this::refreshQuietly, pool);
        }
        return snap;
    }

    /** Always reloads (before every write, so rules run on current data). */
    public MappingSnapshot fresh() {
        long marker = auditRepository.latestId();
        MappingSnapshot snap = build();
        store(snap, marker);
        return snap;
    }

    /** A mapping changed since the snapshot was built (on this or another server): rebuild once, others wait. */
    private synchronized MappingSnapshot rebuildIfChanged(long marker) {
        return cachedMarker >= marker && cached != null ? cached : fresh();
    }

    /**
     * After a write: rebuild once the transaction has committed (a rebuild before commit would read the old data),
     * still inside the request, so the screen's next read already shows the change.
     */
    public void evict() {
        cachedAt = 0L;
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            rebuildNow();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                rebuildNow();
            }
        });
    }

    private void rebuildNow() {
        try {
            fresh();
        } catch (Exception e) {
            log.warn("Mapping snapshot rebuild after save failed, next read will retry: {}", e.getMessage());
        }
    }

    @PreDestroy
    void shutdown() {
        pool.shutdownNow();
    }

    private synchronized MappingSnapshot firstLoad() {
        return cached != null ? cached : fresh();
    }

    private void refreshQuietly() {
        try {
            fresh();
        } catch (Exception e) {
            log.warn("Mapping snapshot refresh failed, keeping the previous one: {}", e.getMessage());
        } finally {
            refreshing.set(false);
        }
    }

    /** Keeps the newer snapshot: a slow background build that started before a save must not overwrite it. */
    private synchronized void store(MappingSnapshot snap, long marker) {
        if (marker < cachedMarker) return;
        cached = snap;
        cachedMarker = marker;
        cachedAt = System.currentTimeMillis();
    }

    private MappingSnapshot build() {
        long started = System.currentTimeMillis();
        var users = async(readRepository::users);
        var roles = async(readRepository::userRoles);
        var ercRio = async(readRepository::ercRioByPincode);
        var ercPlants = async(readRepository::ercPlants);
        var sleeperPoi = async(readRepository::sleeperPoiByVendor);
        var sleeperPlants = async(readRepository::sleeperPlants);
        var railPlants = async(readRepository::railPlants);
        var ercMain = async(readRepository::ercMainLinks);
        var ercProcess = async(readRepository::ercProcessLinks);
        var sleeperLinks = async(readRepository::sleeperLinks);
        var railLinks = async(readRepository::railLinks);

        List<UserRow> userRows = userRows(users.join());
        Map<String, Integer> userIdByEmpCode = new HashMap<>();
        userRows.forEach(u -> { if (!u.empCode().isEmpty()) userIdByEmpCode.putIfAbsent(upper(u.empCode()), u.userId()); });

        Map<String, Plant> plants = new LinkedHashMap<>();
        addErcPlants(plants, ercPlants.join(), ercRio.join());
        addVendorPlants(plants, MappingProduct.SLEEPER, sleeperPlants.join(), poiByVendor(sleeperPoi.join()));
        addVendorPlants(plants, MappingProduct.RAILPAD, railPlants.join(), Map.of());

        List<PlantLink> links = new ArrayList<>();
        addErcMainLinks(links, ercMain.join(), userIdByEmpCode);
        addErcProcessLinks(links, ercProcess.join(), userIdByEmpCode);
        addIdLinks(links, MappingProduct.SLEEPER, sleeperLinks.join());
        addIdLinks(links, MappingProduct.RAILPAD, railLinks.join());
        links.forEach(l -> plants.computeIfAbsent(l.plantRef(), r -> missingPlant(l)));

        Set<Integer> linkedUserIds = new HashSet<>();
        links.forEach(l -> linkedUserIds.add(l.ieUserId()));
        MappingSnapshot snap = new MappingSnapshot(emps(userRows, roleMap(roles.join()), linkedUserIds), plants, links);
        log.info("Mapping snapshot built in {} ms ({} users, {} plants, {} links)", System.currentTimeMillis() - started,
                snap.emps().size(), plants.size(), links.size());
        return snap;
    }

    private CompletableFuture<List<Object[]>> async(Supplier<List<Object[]>> query) {
        return CompletableFuture.supplyAsync(query, pool);
    }

    /** The user columns mapping needs. */
    private record UserRow(Integer userId, String empCode, String fullName, String userName, String roleName, String rio, Integer cmUserId) { }

    // [0] USERID, [1] EMPLOYEE_CODE, [2] FULL_NAME, [3] USERNAME, [4] role_name, [5] Region, [6] controlling_manager_id
    private static List<UserRow> userRows(List<Object[]> rows) {
        List<UserRow> out = new ArrayList<>();
        for (Object[] r : rows) {
            if (r[0] == null) continue;
            out.add(new UserRow(num(r[0]), str(r[1]), str(r[2]), str(r[3]), str(r[4]), str(r[5]), r[6] == null ? null : num(r[6])));
        }
        return out;
    }

    // [0] USERID, [1] ROLENAME
    private static Map<Integer, Set<String>> roleMap(List<Object[]> rows) {
        Map<Integer, Set<String>> roles = new HashMap<>();
        for (Object[] r : rows) {
            if (r[0] == null || r[1] == null) continue;
            roles.computeIfAbsent(num(r[0]), k -> new LinkedHashSet<>()).add(str(r[1]));
        }
        return roles;
    }

    /** IE / CM users, plus any user still referenced by a mapping or as a CM. */
    private static Map<Integer, Emp> emps(List<UserRow> users, Map<Integer, Set<String>> roles, Set<Integer> linkedUserIds) {
        users.forEach(u -> { if (u.cmUserId() != null) linkedUserIds.add(u.cmUserId()); });
        Map<Integer, Emp> emps = new LinkedHashMap<>();
        for (UserRow u : users) {
            Set<String> userRoles = new LinkedHashSet<>(roles.getOrDefault(u.userId(), Set.of()));
            for (String r : u.roleName().split(",")) if (!r.isBlank()) userRoles.add(r.trim());
            Emp emp = new Emp(u.userId(), u.empCode(), first(u.fullName(), u.userName()), userRoles,
                    MappingSnapshot.rioCode(u.rio()), u.cmUserId());
            if (emp.isIe() || emp.isCm() || linkedUserIds.contains(u.userId())) emps.put(u.userId(), emp);
        }
        return emps;
    }

    // ercPlants: [0] poi_code, [1] unit_name, [2] company_name, [3] pin_code, [4] vendor_code; ercRio: [0] pin_code, [1] rio
    private static void addErcPlants(Map<String, Plant> plants, List<Object[]> rows, List<Object[]> rioRows) {
        Map<String, String> rioByPin = new HashMap<>();
        rioRows.forEach(r -> rioByPin.putIfAbsent(str(r[0]), MappingSnapshot.rioCode(str(r[1]))));
        for (Object[] r : rows) {
            String poi = str(r[0]);
            String pin = str(r[3]);
            put(plants, new Plant(MappingProduct.ERC, poi, first(str(r[1]), str(r[2])), str(r[2]), pin, str(r[4]), poi,
                    rioByPin.getOrDefault(pin, ""), true));
        }
    }

    // [0] vendor_code, [1] poi_code
    private static Map<String, String> poiByVendor(List<Object[]> rows) {
        Map<String, String> out = new HashMap<>();
        rows.forEach(r -> out.putIfAbsent(MappingSnapshot.plantMatchKey(str(r[0])), str(r[1])));
        return out;
    }

    // [0] plant_id, [1] plant_name, [2] company_name, [3] plant_pincode, [4] vendor_code, [5] rio
    private static void addVendorPlants(Map<String, Plant> plants, MappingProduct product, List<Object[]> rows, Map<String, String> poiByVendor) {
        for (Object[] r : rows) {
            String vendor = str(r[4]);
            put(plants, new Plant(product, str(r[0]), first(str(r[1]), str(r[2])), str(r[2]), str(r[3]), vendor,
                    poiByVendor.get(MappingSnapshot.plantMatchKey(vendor)), MappingSnapshot.rioCode(str(r[5])), true));
        }
    }

    // [0] id, [1] employee_code, [2] poi_code, [3] ie_type — blank / PRIMARY / MAIN is the Main IE (as findPrimaryMappingsByPoiCode)
    private static void addErcMainLinks(List<PlantLink> links, List<Object[]> rows, Map<String, Integer> userIdByEmpCode) {
        for (Object[] r : rows) {
            Integer userId = userIdByEmpCode.get(upper(str(r[1])));
            String type = upper(str(r[3]));
            boolean isMain = type.isEmpty() || type.equals("PRIMARY") || type.contains("MAIN");
            if (userId == null || str(r[2]).isEmpty() || !isMain) continue;
            links.add(new PlantLink(MappingProduct.ERC, MappingCategory.MAIN_IE, rowId(r[0]), str(r[2]), userId));
        }
    }

    // [0] id, [1] employee_code, [2] poi_code
    private static void addErcProcessLinks(List<PlantLink> links, List<Object[]> rows, Map<String, Integer> userIdByEmpCode) {
        for (Object[] r : rows) {
            Integer userId = userIdByEmpCode.get(upper(str(r[1])));
            if (userId == null || str(r[2]).isEmpty()) continue;
            links.add(new PlantLink(MappingProduct.ERC, MappingCategory.PROCESS_IE, rowId(r[0]), str(r[2]), userId));
        }
    }

    // [0] id, [1] plant_id, [2] ie_user_id, [3] ie_type
    private static void addIdLinks(List<PlantLink> links, MappingProduct product, List<Object[]> rows) {
        for (Object[] r : rows) {
            if (r[2] == null || str(r[1]).isEmpty()) continue;
            MappingCategory category = upper(str(r[3])).contains("PROCESS") ? MappingCategory.PROCESS_IE : MappingCategory.MAIN_IE;
            links.add(new PlantLink(product, category, rowId(r[0]), str(r[1]), num(r[2])));
        }
    }

    private static Plant missingPlant(PlantLink l) {
        return new Plant(l.product(), l.plantKey(), null, null, null, null, null, "", false);
    }

    private static void put(Map<String, Plant> plants, Plant p) {
        plants.putIfAbsent(p.ref(), p);
    }

    private static int num(Object o) {
        return ((Number) o).intValue();
    }

    private static long rowId(Object o) {
        return ((Number) o).longValue();
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString().trim();
    }

    private static String first(String a, String b) {
        return a.isEmpty() ? b : a;
    }

    private static String upper(String s) {
        return s.toUpperCase(Locale.ROOT);
    }
}
