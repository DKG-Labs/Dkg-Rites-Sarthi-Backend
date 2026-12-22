package com.sarthi.controller;

import com.sarthi.entity.UserMaster;
import com.sarthi.repository.mfa.AuthenticatorVerificationRepository;
import com.sarthi.repository.mfa.AuthenticatorVerificationRepository.ActiveLoginRow;
import com.sarthi.repository.mfa.AuthenticatorVerificationRepository.MappedPlantRow;
import com.sarthi.service.AzureBlobStorageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/active-logins")
@CrossOrigin(origins = "*")
public class ActiveLoginController {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ActiveLoginController.class);

    private static final String AUTHENTICATED = "AUTHENTICATED";
    private static final String LOGGED_OUT = "LOGGED_OUT";
    private static final int MAX_PAGE_SIZE = 100;

    /** A login within this distance (metres) of the user's mapped plant is ACTIVE, otherwise PASSIVE. */
    private static final double ACTIVE_RADIUS_METERS = 1500;
    private static final double EARTH_RADIUS_METERS = 6_371_000;

    @Autowired
    private AuthenticatorVerificationRepository verificationRepository;

    @Autowired
    private AzureBlobStorageService azureBlobStorageService;

    @Value("${azure.storage.authenticator-selfies-container-name:authenticator-selfies}")
    private String selfiesContainerName;

    /**
     * GET /api/active-logins
     * The latest valid login per user (authenticated, not expired, not logged out), newest first,
     * each compared with the user's mapped plant:
     *   Sleeper -> vendor_plant, Rail pad -> rail_vendor_plant, ERC -> pincode_poi_mapping.
     *
     * mode = ACTIVE (default): login point is within 1500 m of the plant.
     * mode = PASSIVE: more than 1500 m away, or the distance can't be measured
     *                 (no GPS on the login, no plant mapped, or the plant has no coordinates).
     * mode = ALL: both.
     * Optional params: page (0-based, default 0), size (default 10, max 100), search (name).
     * The selfie (LONGTEXT) is left out; fetch it via /{id}/selfie.
     */
    @GetMapping
    public ResponseEntity<?> getActiveLogins(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "ACTIVE") String mode) {
        try {
            int safePage = Math.max(page, 0);
            int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
            String term = search == null ? "" : search.trim().toLowerCase();
            String wanted = mode.trim().toUpperCase(Locale.ROOT);

            // One cheap query for valid logins (newest first), then keep the latest row per user
            Map<String, ActiveLoginRow> latestPerUser = new LinkedHashMap<>();
            for (ActiveLoginRow r : verificationRepository.findAllActive(AUTHENTICATED, LocalDateTime.now())) {
                if (!term.isEmpty() && (r.getUserName() == null || !r.getUserName().toLowerCase().contains(term))) {
                    continue;
                }
                latestPerUser.putIfAbsent(String.valueOf(r.getUserId()), r);
            }

            List<ActiveLoginRow> logins = new ArrayList<>(latestPerUser.values());
            logins.sort(Comparator.comparing(ActiveLoginRow::getVerifiedAt,
                    Comparator.nullsLast(Comparator.reverseOrder())));

            Map<Integer, List<MappedPlantRow>> plantsByUser = loadMappedPlants(logins);

            List<Map<String, Object>> rows = logins.stream()
                    .map(l -> toRow(l, plantsByUser))
                    .filter(r -> "ALL".equals(wanted) || wanted.equals(r.get("loginMode")))
                    .collect(Collectors.toList());

            int total = rows.size();
            int from = Math.min(safePage * safeSize, total);
            int to = Math.min(from + safeSize, total);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("content", rows.subList(from, to));
            body.put("page", safePage);
            body.put("size", safeSize);
            body.put("totalElements", total);
            body.put("totalPages", (total + safeSize - 1) / safeSize);
            body.put("activeRadiusMeters", ACTIVE_RADIUS_METERS);
            return ResponseEntity.ok(body);
        } catch (Exception e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", "Failed to fetch active logins: " + e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    /**
     * POST /api/active-logins/logout
     * Marks the calling user's active sessions as LOGGED_OUT so they drop off the Active Login list.
     * The user is taken from the JWT; the next login will ask for the QR/selfie again.
     */
    @PostMapping("/logout")
    public ResponseEntity<?> logout(@AuthenticationPrincipal Object principal) {
        if (!(principal instanceof UserMaster user) || user.getUserId() == null) {
            return ResponseEntity.ok(Map.of("ended", 0));
        }
        // The login page may have stored the numeric id or the login id, so match all of them
        Set<String> ids = new HashSet<>();
        ids.add(user.getUserId().toString());
        if (user.getEmployeeCode() != null) ids.add(user.getEmployeeCode());
        if (user.getUsername() != null) ids.add(user.getUsername());
        int ended = verificationRepository.endActiveSessions(ids, AUTHENTICATED, LOGGED_OUT, LocalDateTime.now());
        return ResponseEntity.ok(Map.of("ended", ended));
    }

    /**
     * GET /api/active-logins/me
     * The calling user's own login mode (same rule as the Railway Board Active/Passive pages).
     * Used by Sleeper / Rail pad shift duty and ERC call actions: a PASSIVE IE cannot start duty.
     */
    @GetMapping("/me")
    public ResponseEntity<?> myLoginMode(@AuthenticationPrincipal Object principal) {
        if (!(principal instanceof UserMaster user) || user.getUserId() == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Not authenticated"));
        }
        return ResponseEntity.ok(loginModeFor(user));
    }

    /**
     * Login mode for one user: their latest valid login compared with their mapped plants.
     * No valid login → PASSIVE with reason "No active login".
     */
    public Map<String, Object> loginModeFor(UserMaster user) {
        // The login page may have stored the numeric id, the employee code or the username
        Set<String> ids = new HashSet<>();
        ids.add(user.getUserId().toString());
        if (user.getEmployeeCode() != null) ids.add(user.getEmployeeCode());
        if (user.getUsername() != null) ids.add(user.getUsername());

        ActiveLoginRow latest = verificationRepository.findAllActive(AUTHENTICATED, LocalDateTime.now()).stream()
                .filter(r -> r.getUserId() != null && ids.contains(r.getUserId().trim()))
                .findFirst()
                .orElse(null);

        if (latest == null) {
            Map<String, Object> none = new LinkedHashMap<>();
            none.put("loginMode", "PASSIVE");
            none.put("modeReason", "No active login");
            none.put("activeRadiusMeters", ACTIVE_RADIUS_METERS);
            return none;
        }
        // Plants are looked up by numeric user id, whatever id the login row stored
        Map<Integer, List<MappedPlantRow>> plants = loadMappedPlantsForIds(Set.of(user.getUserId()));
        plants.computeIfAbsent(user.getUserId(), k -> new ArrayList<>());
        Map<Integer, List<MappedPlantRow>> keyed = new HashMap<>();
        Integer rowId = parseUserId(latest.getUserId());
        keyed.put(rowId != null ? rowId : user.getUserId(), plants.get(user.getUserId()));
        Map<String, Object> row = toRow(latest, keyed);
        row.put("activeRadiusMeters", ACTIVE_RADIUS_METERS);
        return row;
    }

    @GetMapping("/{id}/selfie")
    public ResponseEntity<?> getSelfie(@PathVariable Long id) {
        return verificationRepository.findById(id)
                .map(v -> {
                    Map<String, String> body = new HashMap<>();
                    body.put("selfieImageUrl", v.getSelfieImageUrl());
                    return ResponseEntity.ok((Object) body);
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * GET /api/active-logins/{id}/selfie/image
     * Proxies the selfie image bytes from the private Azure Blob container so the
     * browser can display it without a 403 / CORS error.
     */
    @GetMapping("/{id}/selfie/image")
    public ResponseEntity<byte[]> getSelfieImage(@PathVariable Long id) {
        return verificationRepository.findById(id)
                .map(v -> {
                    String url = v.getSelfieImageUrl();
                    if (url == null || url.isBlank()) {
                        return ResponseEntity.notFound().<byte[]>build();
                    }
                    try {
                        java.net.URI uri = new java.net.URI(url);
                        String path = uri.getPath(); // e.g. /authenticator-selfies/selfie_116_xxxx.jpg
                        // Strip leading /<container>/ to get just the blob name
                        String blobName = java.net.URLDecoder.decode(
                                path.replaceFirst("^/[^/]+/", ""), "UTF-8");
                        byte[] bytes = azureBlobStorageService.downloadFileFromContainer(
                                blobName, selfiesContainerName);
                        String contentType = blobName.toLowerCase().endsWith(".png")
                                ? "image/png" : "image/jpeg";
                        return ResponseEntity.ok()
                                .header(HttpHeaders.CACHE_CONTROL, "max-age=3600, private")
                                .contentType(MediaType.parseMediaType(contentType))
                                .body(bytes);
                    } catch (Exception e) {
                        return ResponseEntity.notFound().<byte[]>build();
                    }
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Times are saved with LocalDateTime.now() in this server's time zone, so attach that zone
     * (e.g. "2026-11-03T13:49:43+05:30") and the browser can show them correctly in IST.
     */
    private static String withZone(LocalDateTime t) {
        return t == null ? null : t.atZone(java.time.ZoneId.systemDefault()).toOffsetDateTime().toString();
    }

    private Map<Integer, List<MappedPlantRow>> loadMappedPlants(List<ActiveLoginRow> logins) {
        Set<Integer> userIds = logins.stream()
                .map(l -> parseUserId(l.getUserId()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return loadMappedPlantsForIds(userIds);
    }

    private Map<Integer, List<MappedPlantRow>> loadMappedPlantsForIds(Set<Integer> userIds) {
        if (userIds.isEmpty()) return new HashMap<>();

        // Sleeper -> vendor_plant, Rail pad -> rail_vendor_plant, ERC -> pincode_poi_mapping
        List<MappedPlantRow> all = new ArrayList<>();
        all.addAll(safeLoad("SLEEPER", () -> verificationRepository.findMappedPlants(userIds)));
        all.addAll(safeLoad("RAIL_PAD", () -> verificationRepository.findMappedRailPadPlants(userIds)));
        all.addAll(safeLoad("ERC", () -> verificationRepository.findMappedErcPlants(userIds)));
        return all.stream()
                .filter(p -> p.getUserId() != null)
                .collect(Collectors.groupingBy(MappedPlantRow::getUserId));
    }

    /** One product's lookup failing must not break the page; those users just show "No plant mapped". */
    private List<MappedPlantRow> safeLoad(String product, java.util.function.Supplier<List<MappedPlantRow>> query) {
        try {
            return query.get();
        } catch (Exception e) {
            log.warn("{} plant lookup failed: {}", product, e.getMessage());
            return Collections.emptyList();
        }
    }

    private Map<String, Object> toRow(ActiveLoginRow l, Map<Integer, List<MappedPlantRow>> plantsByUser) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", l.getId());
        row.put("sessionId", l.getSessionId());
        row.put("userId", l.getUserId());
        row.put("userName", l.getUserName());
        row.put("loginTransactionId", l.getLoginTransactionId());
        row.put("latitude", l.getLatitude());
        row.put("longitude", l.getLongitude());
        row.put("locationAddress", l.getLocationAddress());
        row.put("hasSelfie", l.getHasSelfie());
        row.put("deviceInfo", l.getDeviceInfo());
        row.put("ipAddress", l.getIpAddress());
        row.put("status", l.getStatus());
        row.put("createdAt", withZone(l.getCreatedAt()));
        row.put("verifiedAt", withZone(l.getVerifiedAt()));
        row.put("expiresAt", withZone(l.getExpiresAt()));

        List<MappedPlantRow> plants = plantsByUser.getOrDefault(parseUserId(l.getUserId()), Collections.emptyList());

        // A user can be mapped to more than one plant: compare with the nearest of their own plants.
        MappedPlantRow nearest = null;
        Double nearestDistance = null;
        for (MappedPlantRow p : plants) {
            Double d = distanceMeters(l.getLatitude(), l.getLongitude(), p.getLatitude(), p.getLongitude());
            if (d != null && (nearestDistance == null || d < nearestDistance)) {
                nearest = p;
                nearestDistance = d;
            }
        }

        String reason;
        if (plants.isEmpty()) reason = "No plant mapped";
        else if (l.getLatitude() == null || l.getLongitude() == null) reason = "No GPS on login";
        else if (nearest == null) reason = "Plant location not set";
        else reason = null;

        MappedPlantRow shown = nearest != null ? nearest : (plants.isEmpty() ? null : plants.get(0));
        row.put("productType", shown == null ? null : shown.getProductType());
        row.put("plantId", shown == null ? null : shown.getPlantId());
        row.put("plantName", shown == null ? null : shown.getPlantName());
        row.put("companyName", shown == null ? null : shown.getCompanyName());
        row.put("distanceMeters", nearestDistance == null ? null : Math.round(nearestDistance));
        row.put("loginMode", nearestDistance != null && nearestDistance <= ACTIVE_RADIUS_METERS ? "ACTIVE" : "PASSIVE");
        row.put("modeReason", reason);
        return row;
    }

    /** Haversine great-circle distance in metres; null when any coordinate is missing. */
    private static Double distanceMeters(Double lat1, Double lon1, Double lat2, Double lon2) {
        if (lat1 == null || lon1 == null || lat2 == null || lon2 == null) return null;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(a));
    }

    private static Integer parseUserId(String userId) {
        if (userId == null) return null;
        try {
            return Integer.valueOf(userId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
