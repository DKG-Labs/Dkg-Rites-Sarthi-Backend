package com.sarthi.SRailPad.calibration.service;

import com.sarthi.SRailPad.calibration.dto.RailCalibrationDtos.FileContentDto;
import com.sarthi.SRailPad.calibration.dto.RailCalibrationDtos.ItemDto;
import com.sarthi.SRailPad.calibration.dto.RailCalibrationDtos.RegisterDto;
import com.sarthi.SRailPad.calibration.dto.RailCalibrationDtos.UploadedFileDto;
import com.sarthi.SRailPad.calibration.entity.RailCalibrationHistory;
import com.sarthi.SRailPad.calibration.entity.RailCalibrationItem;
import com.sarthi.SRailPad.calibration.entity.RailCalibrationRegister;
import com.sarthi.SRailPad.calibration.repository.RailCalibrationHistoryRepository;
import com.sarthi.SRailPad.calibration.repository.RailCalibrationRegisterRepository;
import com.sarthi.SRailPad.entity.raipadMapping.RailVendorPlants;
import com.sarthi.SRailPad.repository.RailVendorPlantsRepository;
import com.sarthi.constant.AppConstant;
import com.sarthi.entity.UserMaster;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import com.sarthi.exception.UnauthorizedException;
import com.sarthi.repository.UserMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RailCalibrationServiceImpl implements RailCalibrationService {

    private static final Set<String> VENDOR_ROLES = Set.of("Rail Vendor", "Railpad Vendor");
    private static final Set<String> CATEGORIES = Set.of("Document", "Instrument", "Gauge");
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final RailCalibrationRegisterRepository registerRepository;
    private final RailCalibrationHistoryRepository historyRepository;
    private final RailVendorPlantsRepository vendorPlantsRepository;
    private final UserMasterRepository userMasterRepository;
    private final RailCalibrationFileStore fileStore;

    @Override
    @Transactional(readOnly = true)
    public RegisterDto getByPlant(String plantId) {
        requireReadAccess(plantId);
        return findRegister(plantId).map(this::toDto).orElse(null);
    }

    @Override
    public UploadedFileDto upload(String plantId, MultipartFile file, boolean combined) {
        UserMaster user = currentUser();
        if (!isVendor(user)) throw unauthorized("Only Rail Pad vendors can upload calibration files");
        return fileStore.upload(requireOwnPlant(user, plantId), file, combined);
    }

    @Override
    @Transactional(readOnly = true)
    public FileContentDto getFile(String plantId, String path) {
        requireReadAccess(plantId);
        RailCalibrationRegister register = findRegister(plantId)
                .orElseThrow(() -> invalid("No calibration register for this plant"));
        if (path != null && path.equals(register.getCertificateFilePath())) {
            return fileStore.download(path, register.getCertificateFileName());
        }
        return register.getItems().stream()
                .filter(i -> path != null && path.equals(i.getItemCertificateFilePath()))
                .findFirst()
                .map(i -> fileStore.download(path, i.getItemCertificateFileName()))
                .orElseThrow(() -> invalid("This file is not part of the plant's calibration register"));
    }

    @Override
    @Transactional
    public RegisterDto save(RegisterDto request) {
        UserMaster user = currentUser();
        if (!isVendor(user)) throw unauthorized("Only Rail Pad vendors can save the calibration register");
        validate(request);
        String plantId = requireOwnPlant(user, request.getPlantId());
        requireOwnFiles(plantId, request);
        String by = String.valueOf(user.getUserId());

        RailCalibrationRegister register = findRegister(plantId).orElse(null);
        boolean isNew = register == null;
        if (isNew) {
            register = new RailCalibrationRegister();
            register.setPlantId(plantId);
            register.setCreatedBy(by);
        }
        register.setVendorCode(vendorCode(user));
        register.setCertificateFilePath(trim(request.getCertificateFilePath()));
        register.setCertificateFileName(trim(request.getCertificateFileName()));
        register.setUpdatedBy(by);

        List<RailCalibrationHistory> history = new ArrayList<>();
        mergeItems(register, request.getItems(), by, history);
        RailCalibrationRegister saved = registerRepository.save(register);

        history.add(0, historyRow(isNew ? RailCalibrationHistory.CREATE : RailCalibrationHistory.UPDATE, null,
                saved.getItems().size() + " item(s)", by));
        history.forEach(h -> { h.setRegisterId(saved.getId()); h.setPlantId(plantId); });
        historyRepository.saveAll(history);
        log.info("Rail Pad calibration register {} for plant {} by user {} ({} items)",
                isNew ? "created" : "updated", plantId, by, saved.getItems().size());
        return toDto(saved);
    }

    // ---------- items ----------

    /** Adds / updates / removes items by name and records each change in history. */
    private void mergeItems(RailCalibrationRegister register, List<ItemDto> incoming, String by,
                            List<RailCalibrationHistory> history) {
        Map<String, RailCalibrationItem> existing = register.getItems().stream()
                .collect(Collectors.toMap(i -> key(i.getItemName()), Function.identity(), (a, b) -> a));
        Set<String> kept = new HashSet<>();
        int srNo = 1;
        for (ItemDto dto : incoming) {
            String key = key(dto.getItemName());
            kept.add(key);
            RailCalibrationItem item = existing.get(key);
            if (item == null) {
                item = new RailCalibrationItem();
                item.setRegister(register);
                item.setCreatedBy(by);
                register.getItems().add(item);
                history.add(historyRow(RailCalibrationHistory.ITEM_ADDED, dto.getItemName(), null, by));
            } else {
                String change = changeSummary(item, dto);
                if (change != null) history.add(historyRow(RailCalibrationHistory.ITEM_UPDATED, dto.getItemName(), change, by));
            }
            apply(item, dto, srNo++, by);
        }
        register.getItems().removeIf(i -> {
            boolean removed = !kept.contains(key(i.getItemName()));
            if (removed) history.add(historyRow(RailCalibrationHistory.ITEM_REMOVED, i.getItemName(), null, by));
            return removed;
        });
    }

    private void apply(RailCalibrationItem item, ItemDto dto, int srNo, String by) {
        boolean approval = isApproval(dto.getCategory());
        item.setSrNo(srNo);
        item.setCategory(dto.getCategory());
        item.setItemName(trim(dto.getItemName()));
        item.setAdditionalItem(dto.isAdditionalItem());
        item.setUsedForProcess(dto.isUsedForProcess());
        item.setUsedForFinal(dto.isUsedForFinal());
        item.setSerialNumber(trim(dto.getSerialNumber()));
        item.setCertifyingLabName(trim(dto.getCertifyingLabName()));
        item.setCalibrationDate(dto.getCalibrationDate());
        item.setCalibrationDueDate(dto.getCalibrationDueDate());
        // Documents / gauge keep only document no., dates and approving authority
        item.setMakeModel(approval ? null : trim(dto.getMakeModel()));
        item.setCapacityRange(approval ? null : trim(dto.getCapacityRange()));
        item.setCalibrationCertificateNo(approval ? item.getSerialNumber() : trim(dto.getCalibrationCertificateNo()));
        item.setMasterEquipDetails(approval ? null : trim(dto.getMasterEquipDetails()));
        item.setMasterEquipNablDetails(approval ? null : trim(dto.getMasterEquipNablDetails()));
        item.setNotificationDays(Objects.requireNonNullElse(dto.getNotificationDays(), 30));
        item.setItemCertificateFilePath(trim(dto.getItemCertificateFilePath()));
        item.setItemCertificateFileName(item.getItemCertificateFilePath() == null ? null : trim(dto.getItemCertificateFileName()));
        item.setUpdatedBy(by);
    }

    /** Short "field: old → new" text of the audited fields that changed; null when nothing changed. */
    private String changeSummary(RailCalibrationItem item, ItemDto dto) {
        List<String> changes = new ArrayList<>();
        diff(changes, "Serial/Doc no.", item.getSerialNumber(), trim(dto.getSerialNumber()));
        diff(changes, "Certificate no.", item.getCalibrationCertificateNo(), trim(dto.getCalibrationCertificateNo()));
        diff(changes, "Lab/Authority", item.getCertifyingLabName(), trim(dto.getCertifyingLabName()));
        diff(changes, "Date", item.getCalibrationDate(), dto.getCalibrationDate());
        diff(changes, "Due date", item.getCalibrationDueDate(), dto.getCalibrationDueDate());
        if (!Objects.equals(item.getItemCertificateFilePath(), trim(dto.getItemCertificateFilePath()))) changes.add("Item PDF changed");
        if (changes.isEmpty()) return null;
        String text = String.join("; ", changes);
        return text.length() > 1000 ? text.substring(0, 1000) : text;
    }

    private static void diff(List<String> changes, String label, Object before, Object after) {
        if (!Objects.equals(before, after)) changes.add(label + ": " + (before == null ? "-" : before) + " → " + (after == null ? "-" : after));
    }

    // ---------- validation ----------

    private void validate(RegisterDto r) {
        if (r == null || isBlank(r.getPlantId())) throw invalid("Plant is required");
        if (isBlank(r.getCertificateFilePath())) throw invalid("Upload the combined calibration certificates file");
        if (r.getItems() == null || r.getItems().isEmpty()) throw invalid("Add the calibration items");
        Set<String> names = new HashSet<>();
        r.getItems().forEach(i -> validateItem(i, names));
    }

    private void validateItem(ItemDto i, Set<String> names) {
        String name = trim(i.getItemName());
        if (name == null) throw invalid("Every item needs a name");
        if (!names.add(key(name))) throw invalid("Duplicate item: " + name);
        if (!CATEGORIES.contains(i.getCategory())) throw invalid(name + ": category must be Document, Instrument or Gauge");
        boolean approval = isApproval(i.getCategory());
        require(i.getSerialNumber(), name + ": " + (approval ? "document number" : "serial number") + " is required");
        require(i.getCertifyingLabName(), name + ": " + (approval ? "approving authority" : "calibrating laboratory") + " is required");
        if (!approval) {
            require(i.getMakeModel(), name + ": make / model is required");
            require(i.getCapacityRange(), name + ": capacity / range is required");
            require(i.getCalibrationCertificateNo(), name + ": calibration certificate number is required");
            require(i.getMasterEquipDetails(), name + ": master equipment details are required");
            require(i.getMasterEquipNablDetails(), name + ": NABL accreditation details are required");
        }
        if (i.getCalibrationDate() == null || i.getCalibrationDueDate() == null) throw invalid(name + ": both dates are required");
        if (i.getCalibrationDueDate().isBefore(i.getCalibrationDate())) throw invalid(name + ": due / validity date must be after the calibration / issue date");
        if (i.getCalibrationDate().isAfter(LocalDate.now(IST))) throw invalid(name + ": calibration / issue date cannot be in the future");
    }

    /** Every file path in the request must be a blob uploaded for this plant (no pointing at other plants' files). */
    private void requireOwnFiles(String plantId, RegisterDto r) {
        boolean allOwn = fileStore.belongsTo(plantId, r.getCertificateFilePath())
                && r.getItems().stream().allMatch(i -> fileStore.belongsTo(plantId, i.getItemCertificateFilePath()));
        if (!allOwn) throw invalid("Upload the files again for this plant");
    }

    // ---------- access ----------

    /** The vendor's own plant matching the requested id (with / without a leading ':'); its stored spelling. */
    private String requireOwnPlant(UserMaster user, String plantId) {
        Set<String> spellings = spellings(plantId);
        return vendorPlantsRepository.findByVendorCode(vendorCode(user)).stream()
                .map(RailVendorPlants::getPlantId)
                .filter(p -> p != null && spellings.contains(p.trim()))
                .findFirst()
                .orElseThrow(() -> unauthorized("This plant is not mapped to your vendor account"));
    }

    /** Any logged-in user may read; a Rail Pad vendor only their own plants. */
    private void requireReadAccess(String plantId) {
        UserMaster user = currentUser();
        if (isVendor(user)) requireOwnPlant(user, plantId);
    }

    private Optional<RailCalibrationRegister> findRegister(String plantId) {
        return registerRepository.findByPlantIdIn(spellings(plantId)).stream().findFirst();
    }

    private static Set<String> spellings(String plantId) {
        String raw = isBlank(plantId) ? "" : plantId.trim();
        String bare = raw.startsWith(":") ? raw.substring(1) : raw;
        return new LinkedHashSet<>(List.of(raw, bare, ":" + bare));
    }

    private UserMaster currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserMaster u) || u.getUserId() == null) {
            throw unauthorized("Please log in again");
        }
        return u;
    }

    private boolean isVendor(UserMaster u) {
        List<String> roles = userMasterRepository.findRoleNamesByUserId(u.getUserId());
        return roles != null && roles.stream().filter(Objects::nonNull).map(String::trim).anyMatch(VENDOR_ROLES::contains);
    }

    private static String vendorCode(UserMaster u) {
        return trim(u.getUsername());
    }

    // ---------- mapping ----------

    private RegisterDto toDto(RailCalibrationRegister r) {
        RegisterDto dto = new RegisterDto();
        dto.setId(r.getId());
        dto.setPlantId(r.getPlantId());
        dto.setVendorCode(r.getVendorCode());
        dto.setCertificateFilePath(r.getCertificateFilePath());
        dto.setCertificateFileName(r.getCertificateFileName());
        dto.setUpdatedBy(r.getUpdatedBy());
        dto.setUpdatedDate(r.getUpdatedDate());
        dto.setItems(r.getItems().stream().map(RailCalibrationServiceImpl::toDto).toList());
        return dto;
    }

    private static ItemDto toDto(RailCalibrationItem i) {
        ItemDto dto = new ItemDto();
        dto.setId(i.getId());
        dto.setSrNo(i.getSrNo());
        dto.setCategory(i.getCategory());
        dto.setItemName(i.getItemName());
        dto.setAdditionalItem(i.isAdditionalItem());
        dto.setUsedForProcess(i.isUsedForProcess());
        dto.setUsedForFinal(i.isUsedForFinal());
        dto.setMakeModel(i.getMakeModel());
        dto.setCapacityRange(i.getCapacityRange());
        dto.setSerialNumber(i.getSerialNumber());
        dto.setCertifyingLabName(i.getCertifyingLabName());
        dto.setCalibrationCertificateNo(i.getCalibrationCertificateNo());
        dto.setCalibrationDate(i.getCalibrationDate());
        dto.setCalibrationDueDate(i.getCalibrationDueDate());
        dto.setMasterEquipDetails(i.getMasterEquipDetails());
        dto.setMasterEquipNablDetails(i.getMasterEquipNablDetails());
        dto.setNotificationDays(i.getNotificationDays());
        dto.setItemCertificateFilePath(i.getItemCertificateFilePath());
        dto.setItemCertificateFileName(i.getItemCertificateFileName());
        return dto;
    }

    private static RailCalibrationHistory historyRow(String action, String itemName, String details, String by) {
        RailCalibrationHistory h = new RailCalibrationHistory();
        h.setAction(action);
        h.setItemName(itemName);
        h.setDetails(details);
        h.setChangedBy(by);
        h.setChangedDate(LocalDateTime.now());
        return h;
    }

    // ---------- small helpers ----------

    private static boolean isApproval(String category) {
        return "Document".equals(category) || "Gauge".equals(category);
    }

    private static String key(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    private static String trim(String s) {
        return isBlank(s) ? null : s.trim();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static void require(String value, String message) {
        if (isBlank(value)) throw invalid(message);
    }

    private static InvalidInputException invalid(String msg) {
        return new InvalidInputException(new ErrorDetails(AppConstant.INVALID_INPUT,
                AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION, msg));
    }

    private static UnauthorizedException unauthorized(String msg) {
        return new UnauthorizedException(new ErrorDetails(AppConstant.UNAUTHORIZED_ACTION,
                AppConstant.ERROR_TYPE_CODE_VALIDATION, AppConstant.ERROR_TYPE_VALIDATION, msg));
    }
}
