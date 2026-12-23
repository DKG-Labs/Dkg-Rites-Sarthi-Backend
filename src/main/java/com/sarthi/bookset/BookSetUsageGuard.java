package com.sarthi.bookset;

import com.sarthi.entity.UserMaster;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Book No + Set No can be used on only one IC per region (ERC, Sleeper, Rail Pad); the region is the first
 * part of the IC number, so the same pair may be used once in C and once in W.
 * check(): used by "Verify Book &amp; Set". claim(): used by every Save Changes / Edit save.
 */
@Service
@RequiredArgsConstructor
public class BookSetUsageGuard {

    private final IcBookSetUsageRepository repository;
    private final IcBookSetVerificationRepository verificationRepository;
    private final com.sarthi.repository.UserMasterRepository userMasterRepository;

    /** IBS accepted this pair: remember it so saves / IC generation can require it. */
    @Transactional
    public void recordVerified(String bookNo, String setNo, String icNumber, String empNo) {
        String book = norm(bookNo), set = norm(setNo);
        if (book == null || set == null) return;
        IcBookSetVerification v = verificationRepository.findByBookNoAndSetNo(book, set)
                .orElseGet(IcBookSetVerification::new);
        v.setBookNo(book);
        v.setSetNo(set);
        v.setIcNumber(icNumber == null ? null : icNumber.trim());
        v.setEmpNo(empNo);
        v.setVerifiedAt(LocalDateTime.now());
        verificationRepository.save(v);
    }

    /** Throws BookSetNotVerifiedException unless this pair passed IBS "Verify Book & Set". */
    @Transactional(readOnly = true)
    public void requireVerified(String bookNo, String setNo) {
        String book = norm(bookNo), set = norm(setNo);
        if (book == null || set == null) {
            throw new BookSetNotVerifiedException("Book No. and Set No. are required.");
        }
        if (!verificationRepository.existsByBookNoAndSetNo(book, set)) {
            throw new BookSetNotVerifiedException("Book No. " + book + " / Set No. " + set
                    + " is not verified. Please click \"Verify Book & Set No.\" first.");
        }
    }

    /** The IC that already holds this pair, if it is a different IC. Empty when free or held by this same IC. */
    @Transactional(readOnly = true)
    public Optional<IcBookSetUsage> findConflict(String bookNo, String setNo, String icNumber) {
        String book = norm(bookNo), set = norm(setNo), key = icKey(icNumber);
        if (book == null || set == null) return Optional.empty();
        return repository.findByRegionAndBookNoAndSetNo(region(icNumber), book, set)
                .filter(u -> key == null || !u.getIcKey().equals(key));
    }

    /** e.g. "...already used for IC W/ER-02180005/KJM by KAMAL J MEHTA (Emp. Code 12345)..." */
    public String conflictMessage(IcBookSetUsage u) {
        return "Book No. " + u.getBookNo() + " / Set No. " + u.getSetNo()
                + " is already used" + regionText(u.getRegion()) + " for IC " + u.getIcNumber()
                + usedBy(u.getUserId())
                + ". Please use a different Book No. / Set No.";
    }

    /** " by NAME (Emp. Code X)" from the stored user ID; empty when the user can't be found. */
    private String usedBy(String userId) {
        if (userId == null || userId.isBlank()) return "";
        UserMaster user = null;
        try {
            user = userMasterRepository.findByUserId(Integer.valueOf(userId.trim())).orElse(null);
        } catch (NumberFormatException ignored) {
            // older rows may hold something other than a numeric user ID
        }
        if (user == null) return "";
        // UserMaster exposes userName via UserDetails.getUsername() (Lombok skips getUserName)
        String name = user.getUsername() != null ? user.getUsername().trim() : "";
        String emp = user.getEmployeeCode() != null && !user.getEmployeeCode().isBlank()
                ? user.getEmployeeCode().trim()
                : (user.getRitesEmployeeCode() != null ? String.valueOf(user.getRitesEmployeeCode()) : "");
        if (name.isEmpty() && emp.isEmpty()) return "";
        return " by " + (name.isEmpty() ? "" : name) + (emp.isEmpty() ? "" : (name.isEmpty() ? "" : " ") + "(Emp. Code " + emp + ")");
    }

    /**
     * Records that this IC uses the pair. Throws BookSetInUseException when another IC already has it.
     * If this IC earlier held a different pair, that pair is released.
     */
    @Transactional
    public void claim(String bookNo, String setNo, String icNumber, String productStage) {
        String book = norm(bookNo), set = norm(setNo), key = icKey(icNumber), region = region(icNumber);
        if (book == null || set == null || key == null) return;

        Optional<IcBookSetUsage> existing = repository.findByRegionAndBookNoAndSetNo(region, book, set);
        if (existing.isPresent()) {
            IcBookSetUsage u = existing.get();
            if (!u.getIcKey().equals(key)) throw new BookSetInUseException(conflictMessage(u));
            return; // same IC re-saving its own pair
        }

        // this IC is switching to a new pair: free the old one
        repository.findByIcKey(key).forEach(repository::delete);

        IcBookSetUsage u = new IcBookSetUsage();
        u.setRegion(region);
        u.setBookNo(book);
        u.setSetNo(set);
        u.setIcKey(key);
        u.setIcNumber(icNumber.trim());
        u.setProductStage(productStage);
        u.setUserId(currentUserId());
        u.setCreatedAt(LocalDateTime.now());
        try {
            repository.saveAndFlush(u);
        } catch (DataIntegrityViolationException race) {
            // another IC claimed it at the same moment
            throw new BookSetInUseException("Book No. " + book + " / Set No. " + set
                    + " was just used for another IC. Please use a different Book No. / Set No.");
        }
    }

    /** "E/EF-26110903/RAJE" -> "EF-26110903"; "RPP-101626003" -> "RPP-101626003". */
    static String icKey(String icNumber) {
        if (icNumber == null || icNumber.isBlank()) return null;
        String[] parts = icNumber.trim().split("\\s*/\\s*");
        String key = parts.length >= 3
                ? String.join("/", java.util.Arrays.copyOfRange(parts, 1, parts.length - 1))
                : icNumber.trim();
        return key.toUpperCase();
    }

    /** Region letter: first part of a "R/CALL/USER" IC number, upper case; "" when there is none. */
    static String region(String icNumber) {
        if (icNumber == null || icNumber.isBlank()) return "";
        String[] parts = icNumber.trim().split("\\s*/\\s*");
        return parts.length >= 3 ? parts[0].trim().toUpperCase() : "";
    }

    private static String regionText(String region) {
        if (region == null || region.isBlank()) return "";
        String name = switch (region) {
            case "C" -> "Central";
            case "E" -> "Eastern";
            case "N" -> "Northern";
            case "S" -> "Southern";
            case "W" -> "Western";
            default -> region;
        };
        return " in " + name + " Region";
    }

    private static String norm(String v) {
        if (v == null) return null;
        String t = v.trim().toUpperCase();
        return t.isEmpty() ? null : t;
    }

    private static String currentUserId() {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof UserMaster u && u.getUserId() != null) {
                return String.valueOf(u.getUserId());
            }
        } catch (Exception ignored) { }
        return null;
    }
}
