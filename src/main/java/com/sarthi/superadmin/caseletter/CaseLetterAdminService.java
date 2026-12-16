package com.sarthi.superadmin.caseletter;

import com.sarthi.entity.UserMaster;
import com.sarthi.entity.certificate.CaseLetterDocument;
import com.sarthi.repository.certificate.CaseLetterDocumentRepository;
import com.sarthi.service.CaseLetterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Super Admin – replace the case letter of a call by uploading the document directly (ERC / Sleeper / Rail Pad).
 *
 * The upload goes through the same CaseLetterService.saveCaseLetter as the IE screen (merge, compress, Azure upload),
 * which marks the previous ACTIVE case letter SUPERSEDED, so every earlier version is kept and still viewable.
 * Each replace is written to case_letter_admin_history with who / when / reason.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CaseLetterAdminService {

    private final CaseLetterService caseLetterService;
    private final CaseLetterDocumentRepository caseLetterRepo;
    private final JdbcTemplate jdbc;
    private final com.sarthi.superadmin.SuperAdminTxnService superAdminTxnService;   // latest workflow status check

    private static final long MAX_FILE_BYTES = 20L * 1024 * 1024;
    private static final int MAX_FILES = 10;

    /** All case letter versions of the call (newest first) + Super Admin history. */
    public Map<String, Object> details(String callNoRaw) {
        String callNo = normCall(callNoRaw);
        List<Map<String, Object>> versions = caseLetterRepo.findByCallNo(callNo).stream()
                .sorted(Comparator.comparing(CaseLetterDocument::getId).reversed())
                .map(d -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", d.getId());
                    m.put("status", d.getStatus());
                    m.put("fileName", d.getOriginalFileName());
                    m.put("stage", d.getStage());
                    m.put("sizeBytes", d.getFileSizeCompressed());
                    m.put("mergedDocCount", d.getMergedDocCount());
                    m.put("uploadedBy", d.getUploadedBy());
                    m.put("uploadedAt", d.getUploadedAt());
                    return m;
                })
                .collect(Collectors.toList());
        List<Map<String, Object>> history = jdbc.queryForList(
                "SELECT id, action, old_doc_id AS oldDocId, new_doc_id AS newDocId, file_count AS fileCount, remarks, "
                        + "changed_by_name AS changedByName, changed_by_emp_code AS changedByEmpCode, changed_at AS changedAt "
                        + "FROM case_letter_admin_history WHERE call_no = ? ORDER BY id DESC LIMIT 200", callNo);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("callNo", callNo);
        out.put("active", versions.stream().filter(v -> "ACTIVE".equals(v.get("status"))).findFirst().orElse(null));
        out.put("versions", versions);
        out.put("history", history);
        return out;
    }

    /** Uploaded PDFs (merged in the order given) become the call's case letter; the old one is kept as SUPERSEDED. */
    @Transactional
    public Map<String, Object> replace(String callNoRaw, List<MultipartFile> files, String remarksRaw, UserMaster user) {
        String callNo = normCall(callNoRaw);
        String remarks = requireRemarks(remarksRaw);
        List<MultipartFile> pdfs = files == null ? List.of() : files.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (pdfs.isEmpty()) throw new IllegalArgumentException("Upload the case letter PDF.");
        if (pdfs.size() > MAX_FILES) throw new IllegalArgumentException("Upload at most " + MAX_FILES + " PDFs at a time.");
        for (MultipartFile f : pdfs) checkPdf(f);
        if (!superAdminTxnService.isSentToIbs(callNo)) {
            throw new IllegalArgumentException("Case letter can be updated only for calls with status Send Call to IBS.");
        }

        // lock the call's case letter rows so two Super Admins cannot replace at the same time
        jdbc.queryForList("SELECT ID FROM case_letter_document WHERE CALL_NO = ? FOR UPDATE", callNo);
        Optional<CaseLetterDocument> old = caseLetterRepo.findFirstByCallNoAndStatusOrderByUploadedAtDesc(callNo, "ACTIVE");

        String name = user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getUsername();
        String uploadedBy = name + (user.getEmployeeCode() != null ? " (" + user.getEmployeeCode() + ")" : "") + " – Super Admin";
        CaseLetterDocument saved = caseLetterService.saveCaseLetter(pdfs, callNo,
                old.map(CaseLetterDocument::getIcNumber).orElse(null), moduleOf(callNo),
                old.map(CaseLetterDocument::getStage).orElse(null), uploadedBy);

        jdbc.update("INSERT INTO case_letter_admin_history (call_no, action, old_doc_id, new_doc_id, file_count, remarks, "
                        + "changed_by, changed_by_emp_code, changed_by_name, changed_at) VALUES (?,?,?,?,?,?,?,?,?,NOW())",
                callNo, "REPLACE", old.map(CaseLetterDocument::getId).orElse(null), saved.getId(), pdfs.size(), remarks,
                user.getUserId(), user.getEmployeeCode(), name);
        log.info("Super Admin {} replaced case letter of {} ({} -> {})", user.getUserId(), callNo,
                old.map(CaseLetterDocument::getId).orElse(null), saved.getId());
        return details(callNo);
    }

    /** PDF of any version of the call's case letter. */
    public byte[] version(String callNoRaw, Long docId) {
        String callNo = normCall(callNoRaw);
        CaseLetterDocument d = caseLetterRepo.findById(docId)
                .orElseThrow(() -> new NoSuchElementException("Case letter version not found."));
        if (!callNo.equalsIgnoreCase(String.valueOf(d.getCallNo()).trim())) {
            throw new IllegalArgumentException("This version does not belong to call " + callNo + ".");
        }
        byte[] pdf = caseLetterService.getCaseLetterPdf(docId);
        if (pdf == null || pdf.length == 0) throw new NoSuchElementException("Case letter file not found in storage.");
        return pdf;
    }

    // ───────────────────────────── helpers ─────────────────────────────

    private static void checkPdf(MultipartFile f) {
        String name = Optional.ofNullable(f.getOriginalFilename()).orElse("file");
        if (f.getSize() > MAX_FILE_BYTES) throw new IllegalArgumentException(name + " is larger than 20 MB.");
        try (var in = f.getInputStream()) {
            byte[] head = in.readNBytes(5);
            if (head.length < 5 || head[0] != '%' || head[1] != 'P' || head[2] != 'D' || head[3] != 'F' || head[4] != '-') {
                throw new IllegalArgumentException(name + " is not a PDF file.");
            }
        } catch (java.io.IOException e) {
            throw new IllegalArgumentException(name + " could not be read.");
        }
    }

    /** Same module names the IE screen sends. */
    private static String moduleOf(String callNo) {
        if (callNo.startsWith("SF") || callNo.startsWith("SP-")) return "SLEEPER";
        if (callNo.startsWith("RPP") || callNo.startsWith("RPF")) return "RAILPAD";
        return "ERC";
    }

    private static String normCall(String v) {
        String c = v == null ? "" : v.trim().toUpperCase();
        if (c.isEmpty()) throw new IllegalArgumentException("Select a call.");
        if (!c.matches("^(ER|EP|EF|SF|SP|RPP|RPF)[-A-Z0-9/_]*$")) {
            throw new IllegalArgumentException("Unknown call number " + c + " (expected ER/EP/EF, SF, RPP or RPF).");
        }
        return c;
    }

    private static String requireRemarks(String v) {
        String r = v == null ? "" : v.trim();
        if (r.length() < 5) throw new IllegalArgumentException("Enter the reason for this change (at least 5 characters).");
        return r.length() > 1000 ? r.substring(0, 1000) : r;
    }
}
