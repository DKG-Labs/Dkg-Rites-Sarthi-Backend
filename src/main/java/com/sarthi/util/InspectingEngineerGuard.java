package com.sarthi.util;

import com.sarthi.constant.AppConstant;
import com.sarthi.entity.UserMaster;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.repository.UserMasterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Shared check that the logged-in user (JWT principal) is an Inspecting Engineer of any product.
 * Used by ERC and Rail Pad ITP observation edits.
 */
@Component
@RequiredArgsConstructor
public class InspectingEngineerGuard {

    /** IE role names (exact, case-insensitive) from user_role_master or user_master.role_name. */
    private static final Set<String> IE_ROLES = Set.of("IE", "MAIN IE", "PROCESS IE", "ERC IE", "ERC MAIN IE", "ERC PROCESS IE",
            "RAIL MAIN IE", "RAIL PROCESS IE", "RAILPAD MAIN IE", "RAILPAD PROCESS IE");

    private final UserMasterRepository userMasterRepository;

    /** Returns the IE's user name; throws a business error when not logged in or not an IE. */
    public String requireIe(String action) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        UserMaster user = auth != null && auth.getPrincipal() instanceof UserMaster u ? u : null;
        if (user == null || user.getUserId() == null) throw forbidden("Please log in again to " + action);
        List<String> roles = new ArrayList<>(Optional.ofNullable(userMasterRepository.findRoleNamesByUserId(user.getUserId())).orElse(List.of()));
        if (user.getRoleName() != null) roles.add(user.getRoleName());
        boolean isIe = roles.stream().filter(Objects::nonNull).map(r -> r.trim().toUpperCase()).anyMatch(IE_ROLES::contains);
        if (!isIe) throw forbidden("Only an Inspecting Engineer can " + action);
        return user.getUsername() != null ? user.getUsername() : String.valueOf(user.getUserId());
    }

    private static BusinessException forbidden(String message) {
        return new BusinessException(new ErrorDetails(AppConstant.UNAUTHORIZED_ACTION, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION, message));
    }
}
