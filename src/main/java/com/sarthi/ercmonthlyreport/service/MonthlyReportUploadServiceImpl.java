package com.sarthi.ercmonthlyreport.service;

import com.sarthi.constant.AppConstant;
import com.sarthi.entity.UserMaster;
import com.sarthi.ercmonthlyreport.dto.MonthlyReportMonthDTO;
import com.sarthi.ercmonthlyreport.dto.MonthlyReportUploadDTO;
import com.sarthi.ercmonthlyreport.entity.MonthlyReportUpload;
import com.sarthi.ercmonthlyreport.repository.MonthlyReportUploadRepository;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import com.sarthi.exception.UnauthorizedException;
import com.sarthi.mapping.repository.MappingReadRepository;
import com.sarthi.service.AzureBlobStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.sarthi.ercmonthlyreport.MonthlyReportUploadConstants.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class MonthlyReportUploadServiceImpl implements MonthlyReportUploadService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final MonthlyReportUploadRepository repository;
    private final MappingReadRepository roleRepository;
    private final AzureBlobStorageService blobStorage;

    @Override
    @Transactional
    public MonthlyReportUploadDTO upload(String product, int year, int month, MultipartFile file, String remarks) {
        UserMaster user = require(UPLOAD_ROLES, "Only RITES Admin can upload the monthly report.");
        String prod = product(product);
        checkMonth(year, month);
        if (file == null || file.isEmpty()) throw invalid("Please choose a file to upload.");
        if (file.getSize() > MAX_BYTES) throw invalid("File is larger than 5 MB.");

        String original = cleanName(file.getOriginalFilename());
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        String[] type = FILE_TYPES.get(ext);
        if (type == null) throw invalid("Only PDF or PPT/PPTX files can be uploaded.");
        byte[] bytes = read(file);
        if (!matchesSignature(ext, bytes)) throw invalid("The file content is not a valid " + type[0] + ".");
        if (remarks != null && remarks.length() > 500) throw invalid("Remarks can be at most 500 characters.");

        List<MonthlyReportUpload> existing = repository.lockMonth(prod, year, month);
        int version = existing.isEmpty() ? 1 : existing.get(0).getVersionNo() + 1;
        LocalDateTime now = LocalDateTime.now(IST);
        // container monthly-report → ERC/2026/12-December/v1_20261203174400.pdf
        String monthFolder = String.format("%02d-%s", month, java.time.Month.of(month).getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH));
        String blobName = String.format("%s/%d/%s/v%d_%s.%s", prod, year, monthFolder, version, now.format(STAMP), ext);

        blobStorage.uploadRawBytes(bytes, blobName, CONTAINER, type[1]);
        try {
            existing.stream().filter(u -> Boolean.TRUE.equals(u.getActive())).forEach(u -> u.setActive(false));
            MonthlyReportUpload row = new MonthlyReportUpload();
            row.setProduct(prod);
            row.setReportYear(year);
            row.setReportMonth(month);
            row.setVersionNo(version);
            row.setFileName(original);
            row.setFileType(type[0]);
            row.setContentType(type[1]);
            row.setFileSize((long) bytes.length);
            row.setContainer(CONTAINER);
            row.setBlobName(blobName);
            row.setRemarks(remarks == null || remarks.isBlank() ? null : remarks.trim());
            row.setActive(true);
            row.setDeleted(false);
            row.setUploadedBy(nameOf(user));
            row.setUploadedAt(now);
            return MonthlyReportUploadDTO.of(repository.saveAndFlush(row));
        } catch (RuntimeException e) {
            removeBlob(blobName);
            throw e;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public MonthlyReportMonthDTO getMonth(String product, int year, int month) {
        UserMaster user = require(VIEW_ROLES, "You do not have access to the monthly report.");
        List<MonthlyReportUploadDTO> history = repository
                .findByProductAndReportYearAndReportMonthOrderByVersionNoDesc(product(product), year, month)
                .stream().map(MonthlyReportUploadDTO::of).toList();
        MonthlyReportUploadDTO active = history.stream().filter(h -> h.active() && !h.deleted()).findFirst().orElse(null);
        return new MonthlyReportMonthDTO(active, history, hasRole(user, UPLOAD_ROLES), canViewSystem(user));
    }

    @Override
    @Transactional(readOnly = true)
    public void requireSystemView() {
        UserMaster user = require(VIEW_ROLES, "You do not have access to the monthly report.");
        if (!canViewSystem(user)) throw denied("Only the uploaded monthly report is available for your role.");
    }

    /** A view role that is not uploaded-only (Railway Board / Zonal Railway); several roles → the widest wins. */
    private boolean canViewSystem(UserMaster user) {
        return roleNamesOf(user).stream().anyMatch(r -> VIEW_ROLES.contains(r) && !UPLOADED_ONLY_ROLES.contains(r));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> uploadedMonths(String product, int year) {
        require(VIEW_ROLES, "You do not have access to the monthly report.");
        return repository.uploadedMonths(product(product), year).stream().sorted().toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FileContent getFile(String product, long id) {
        require(VIEW_ROLES, "You do not have access to the monthly report.");
        MonthlyReportUpload row = find(product, id);
        if (Boolean.TRUE.equals(row.getDeleted())) throw invalid("This version was deleted.");
        byte[] bytes;
        try {
            bytes = blobStorage.downloadFileFromContainer(row.getBlobName(), row.getContainer());
        } catch (RuntimeException e) {
            log.warn("Monthly report blob '{}' not readable: {}", row.getBlobName(), e.getMessage());
            bytes = null;
        }
        if (bytes == null || bytes.length == 0) throw invalid("The file could not be found in storage.");
        return new FileContent(row.getFileName(), row.getContentType(), bytes);
    }

    @Override
    @Transactional
    public MonthlyReportUploadDTO delete(String product, long id) {
        UserMaster user = require(UPLOAD_ROLES, "Only RITES Admin can delete the monthly report.");
        MonthlyReportUpload target = find(product, id);
        List<MonthlyReportUpload> rows = repository.lockMonth(target.getProduct(), target.getReportYear(), target.getReportMonth());
        MonthlyReportUpload row = rows.stream().filter(r -> r.getId().equals(target.getId())).findFirst().orElse(target);
        if (Boolean.TRUE.equals(row.getDeleted())) throw invalid("This version is already deleted.");

        boolean wasActive = Boolean.TRUE.equals(row.getActive());
        row.setDeleted(true);
        row.setActive(false);
        row.setDeletedBy(nameOf(user));
        row.setDeletedAt(LocalDateTime.now(IST));
        if (wasActive) {
            rows.stream().filter(r -> !Boolean.TRUE.equals(r.getDeleted())).findFirst().ifPresent(r -> r.setActive(true));
        }
        return MonthlyReportUploadDTO.of(row);
    }

    /* ---------- helpers ---------- */

    private MonthlyReportUpload find(String product, long id) {
        return repository.findByIdAndProduct(id, product(product))
                .orElseThrow(() -> invalid("Monthly report upload not found."));
    }

    private static String product(String product) {
        String p = product == null ? "" : product.trim().toUpperCase(Locale.ROOT);
        if (!PRODUCTS.contains(p)) throw invalid("Monthly report upload is not available for " + product + ".");
        return p;
    }

    private static void checkMonth(int year, int month) {
        if (month < 1 || month > 12 || year < FIRST_YEAR) throw invalid("Please select a valid year and month.");
        if (YearMonth.of(year, month).isAfter(YearMonth.now(IST))) throw invalid("Cannot upload a report for a future month.");
    }

    private static byte[] read(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw invalid("The file could not be read. Please try again.");
        }
    }

    /** PDF = %PDF, PPT = OLE compound file, PPTX = ZIP. */
    private static boolean matchesSignature(String ext, byte[] b) {
        return switch (ext) {
            case "pdf" -> b.length > 4 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F';
            case "ppt" -> b.length > 8 && (b[0] & 0xFF) == 0xD0 && (b[1] & 0xFF) == 0xCF && (b[2] & 0xFF) == 0x11 && (b[3] & 0xFF) == 0xE0;
            case "pptx" -> b.length > 4 && b[0] == 'P' && b[1] == 'K' && b[2] == 3 && b[3] == 4;
            default -> false;
        };
    }

    private static String cleanName(String name) {
        String n = name == null ? "report" : name.replaceAll("^.*[\\\\/]", "").replaceAll("[^A-Za-z0-9._ ()-]", "_").trim();
        if (n.isEmpty()) n = "report";
        return n.length() > 200 ? n.substring(n.length() - 200) : n;
    }

    private void removeBlob(String blobName) {
        try {
            blobStorage.deleteFile(blobName, CONTAINER);
        } catch (RuntimeException ex) {
            log.warn("Could not remove orphan blob '{}': {}", blobName, ex.getMessage());
        }
    }

    private UserMaster require(Set<String> roles, String message) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserMaster user) || user.getUserId() == null) {
            throw denied("Please sign in again.");
        }
        if (!hasRole(user, roles)) throw denied(message);
        return user;
    }

    private boolean hasRole(UserMaster user, Set<String> roles) {
        return roleNamesOf(user).stream().anyMatch(roles::contains);
    }

    /** All the user's roles, upper case: user_master.role_name (comma list) + user_role_master. */
    private Set<String> roleNamesOf(UserMaster user) {
        Stream<String> own = user.getRoleName() == null ? Stream.empty() : Stream.of(user.getRoleName().split(","));
        return Stream.concat(own, roleRepository.roleNamesOf(user.getUserId()).stream())
                .filter(r -> r != null && !r.isBlank())
                .map(r -> r.trim().toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }

    private static String nameOf(UserMaster user) {
        String name = user.getUsername() != null ? user.getUsername() : String.valueOf(user.getUserId());
        return user.getEmployeeCode() != null ? name + " (" + user.getEmployeeCode() + ")" : name;
    }

    private static InvalidInputException invalid(String message) {
        return new InvalidInputException(new ErrorDetails(400, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION, message));
    }

    private static UnauthorizedException denied(String message) {
        return new UnauthorizedException(new ErrorDetails(403, AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION, message));
    }
}
