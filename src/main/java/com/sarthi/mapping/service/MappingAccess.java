package com.sarthi.mapping.service;

import com.sarthi.constant.AppConstant;
import com.sarthi.entity.UserMaster;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.UnauthorizedException;
import com.sarthi.mapping.repository.MappingReadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Mapping Management is for Admin / Super Admin only; the user always comes from the JWT.
 * The role answer is kept per user for one minute so every tab load does not re-query roles.
 */
@Component
@RequiredArgsConstructor
public class MappingAccess {

    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN", "SUPER ADMIN");
    private static final long CHECK_TTL_MS = 60_000L;

    private final MappingReadRepository readRepository;
    private final Map<Integer, long[]> adminCheckedAt = new ConcurrentHashMap<>();

    public UserMaster requireAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserMaster user) || user.getUserId() == null) {
            throw denied("Please sign in again.");
        }
        if (!isAdmin(user)) throw denied("Only Admin users can view or change mappings.");
        return user;
    }

    /** long[0] = checked at (ms), long[1] = 1 when admin. */
    private boolean isAdmin(UserMaster user) {
        long now = System.currentTimeMillis();
        long[] hit = adminCheckedAt.get(user.getUserId());
        if (hit != null && now - hit[0] < CHECK_TTL_MS) return hit[1] == 1;
        boolean admin = isAdminRole(user.getRoleName())
                || readRepository.roleNamesOf(user.getUserId()).stream().anyMatch(MappingAccess::isAdminRole);
        adminCheckedAt.put(user.getUserId(), new long[] { now, admin ? 1 : 0 });
        return admin;
    }

    private static boolean isAdminRole(String role) {
        return role != null && ADMIN_ROLES.contains(role.trim().toUpperCase(Locale.ROOT));
    }

    private static UnauthorizedException denied(String message) {
        return new UnauthorizedException(new ErrorDetails(403, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION, message));
    }
}
