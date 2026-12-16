package com.sarthi.caseletter;

import com.sarthi.entity.certificate.CaseLetterDocument;
import com.sarthi.repository.certificate.CaseLetterDocumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Case letters of the earlier calls a call was raised against:
 * ERC Process  -> its RM calls; ERC Final -> its Process calls and their RM calls; Rail Pad Final -> its Process calls.
 * Links are read from the vendor's selections (RM / Process IC ids and certificate numbers); a certificate number
 * is resolved to its call number through the inspection-complete tables. All lookups are bulk (no per-row queries).
 */
@Service
@RequiredArgsConstructor
public class LinkedCaseLetterService {

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;
    private final CaseLetterDocumentRepository caseLetterRepository;

    @Transactional(readOnly = true)
    public List<LinkedCaseLetterDto> findLinked(String callNo) {
        String call = callNo == null ? "" : callNo.trim();
        if (call.isEmpty()) return List.of();

        Map<String, Set<String>> tokensByStage = new LinkedHashMap<>();
        tokensByStage.put(LinkedCaseLetterDto.RAW_MATERIAL, new LinkedHashSet<>());
        tokensByStage.put(LinkedCaseLetterDto.PROCESS, new LinkedHashSet<>());

        if (call.toUpperCase().startsWith("RP")) {
            collectRailPad(call, tokensByStage);
        } else {
            collectErc(call, tokensByStage);
        }
        return toCaseLetters(call, tokensByStage);
    }

    // ---- ERC: inspection_calls ids -> process_inspection_details / process_rm_ic_mapping / final_process_ic_mapping
    private void collectErc(String call, Map<String, Set<String>> tokens) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM inspection_calls WHERE ic_number = ? LIMIT 1", Long.class, call);
        if (ids.isEmpty()) return;
        Long callId = ids.get(0);
        Set<String> rm = tokens.get(LinkedCaseLetterDto.RAW_MATERIAL);
        Set<String> process = tokens.get(LinkedCaseLetterDto.PROCESS);

        // Final call -> its Process calls
        Set<Long> rmSourceIds = new LinkedHashSet<>(List.of(callId));
        jdbc.query("""
                SELECT m.process_ic_id, pc.ic_number, m.process_ic_number
                FROM final_process_ic_mapping m
                LEFT JOIN inspection_calls pc ON pc.id = m.process_ic_id
                WHERE m.final_ic_id = ?""", rs -> {
            long pid = rs.getLong(1);
            if (!rs.wasNull()) rmSourceIds.add(pid);
            addAll(process, rs.getString(2));
            addAll(process, rs.getString(3));
        }, callId);

        // Certificates the vendor picked (comma-separated): call details + the Final call's own details
        jdbc.query("SELECT rm_ic_number, process_ic_number FROM inspection_call_details WHERE inspection_call_no = ?", rs -> {
            addAll(rm, rs.getString(1));
            addAll(process, rs.getString(2));
        }, call);
        jdbc.query("""
                SELECT d.rm_ic_number, d.process_ic_number, d.process_ic_id
                FROM final_inspection_details d WHERE d.ic_id = ?""", rs -> {
            addAll(rm, rs.getString(1));
            addAll(process, rs.getString(2));
            long pid = rs.getLong(3);
            if (!rs.wasNull()) rmSourceIds.add(pid);
        }, callId);
        // Process call ids behind the picked Process certificates, so their RM calls are found too
        if (!process.isEmpty()) {
            named.query("""
                    SELECT ic.id FROM inspection_complete_details icd
                    JOIN inspection_calls ic ON ic.ic_number = icd.CALL_NO
                    WHERE icd.CERTIFICATE_NO IN (:certs) OR icd.CALL_NO IN (:certs)""",
                    new MapSqlParameterSource("certs", new ArrayList<>(process)), rs -> {
                rmSourceIds.add(rs.getLong(1));
            });
        }

        // RM calls of this call (Process) or of its Process calls (Final)
        MapSqlParameterSource p = new MapSqlParameterSource("ids", rmSourceIds);
        named.query("""
                SELECT rc.ic_number, d.rm_ic_number FROM process_inspection_details d
                LEFT JOIN inspection_calls rc ON rc.id = d.rm_ic_id WHERE d.ic_id IN (:ids)
                UNION
                SELECT rc.ic_number, m.rm_ic_number FROM process_rm_ic_mapping m
                LEFT JOIN inspection_calls rc ON rc.id = m.rm_ic_id WHERE m.process_ic_id IN (:ids)""", p, rs -> {
            addAll(rm, rs.getString(1));
            addAll(rm, rs.getString(2));
        });

        resolveCertificates(rm, "SELECT CALL_NO, CERTIFICATE_NO FROM inspection_complete_details WHERE CERTIFICATE_NO IN (:certs)");
        resolveCertificates(process, "SELECT CALL_NO, CERTIFICATE_NO FROM inspection_complete_details WHERE CERTIFICATE_NO IN (:certs)");
    }

    // ---- Rail Pad: final call's process_ic_no (comma-separated certificate / call numbers)
    private void collectRailPad(String call, Map<String, Set<String>> tokens) {
        Set<String> process = tokens.get(LinkedCaseLetterDto.PROCESS);
        jdbc.query("SELECT process_ic_no FROM rail_inspection_call WHERE call_no = ?", rs -> {
            addAll(process, rs.getString(1));
        }, call);
        resolveCertificates(process, "SELECT call_no, certificate_no FROM rail_inspection_complete_details WHERE certificate_no IN (:certs)");
    }

    /** Adds the call number of every certificate number in the set (the set keeps the certificate too). */
    private void resolveCertificates(Set<String> tokens, String sql) {
        if (tokens.isEmpty()) return;
        named.query(sql, new MapSqlParameterSource("certs", new ArrayList<>(tokens)), rs -> {
            addAll(tokens, rs.getString(1));
        });
    }

    private List<LinkedCaseLetterDto> toCaseLetters(String self, Map<String, Set<String>> tokensByStage) {
        Set<String> all = new HashSet<>();
        tokensByStage.values().forEach(all::addAll);
        all.remove(self);
        if (all.isEmpty()) return List.of();

        // Latest active letter per call (key: upper-case call no)
        Map<String, CaseLetterDocument> latestByCall = new LinkedHashMap<>();
        for (CaseLetterDocument d : caseLetterRepository.findActiveByCallTokens(all)) {
            if (d.getCallNo() == null || d.getCallNo().trim().equalsIgnoreCase(self)) continue;
            latestByCall.merge(d.getCallNo().trim().toUpperCase(), d, (a, b) -> isNewer(b, a) ? b : a);
        }

        // Every linked call no, letter or not. RM wins when a call sits in both sets.
        Set<String> rm = tokensByStage.get(LinkedCaseLetterDto.RAW_MATERIAL);
        Map<String, String> stageByCall = new LinkedHashMap<>();
        for (String stage : List.of(LinkedCaseLetterDto.RAW_MATERIAL, LinkedCaseLetterDto.PROCESS)) {
            for (String t : tokensByStage.get(stage)) {
                if (CALL_NO_ONLY.matcher(t).matches() && !t.equalsIgnoreCase(self)) stageByCall.putIfAbsent(t.toUpperCase(), stage);
            }
        }
        // Letters found only through an IC number still get listed under their call no
        for (Map.Entry<String, CaseLetterDocument> e : latestByCall.entrySet()) {
            String ic = e.getValue().getIcNumber() == null ? "" : e.getValue().getIcNumber().trim();
            stageByCall.putIfAbsent(e.getKey(), rm.contains(ic) ? LinkedCaseLetterDto.RAW_MATERIAL : LinkedCaseLetterDto.PROCESS);
        }

        List<LinkedCaseLetterDto> out = new ArrayList<>();
        stageByCall.forEach((c, stage) -> {
            CaseLetterDocument d = latestByCall.get(c);
            out.add(d == null
                    ? new LinkedCaseLetterDto(stage, c, null, false, null, null)
                    : new LinkedCaseLetterDto(stage, d.getCallNo().trim(), d.getIcNumber(), true,
                        d.getOriginalFileName() != null ? d.getOriginalFileName() : "Case_Letter_" + c + ".pdf", d.getUploadedAt()));
        });
        out.sort(Comparator.comparing(LinkedCaseLetterDto::stage, Comparator.reverseOrder()).thenComparing(LinkedCaseLetterDto::callNo));
        return out;
    }

    private static final java.util.regex.Pattern CALL_NO_ONLY =
            java.util.regex.Pattern.compile("(?i)(ER|EP|EF|RPR|RPP|RPF|SR|SP|SF)-\\d{6,}");

    private static boolean isNewer(CaseLetterDocument a, CaseLetterDocument b) {
        if (a.getUploadedAt() == null) return false;
        return b.getUploadedAt() == null || a.getUploadedAt().isAfter(b.getUploadedAt());
    }

    // A call number inside a certificate text, e.g. "E/ER-26120903/SHIU dated 12/12/2026" -> "ER-26120903"
    private static final java.util.regex.Pattern CALL_NO =
            java.util.regex.Pattern.compile("\\b(ER|EP|EF|RPR|RPP|RPF|SR|SP|SF)-\\d{6,}\\b", java.util.regex.Pattern.CASE_INSENSITIVE);

    private static void addAll(Set<String> target, String csv) {
        if (csv == null) return;
        for (String s : csv.split(",")) {
            String t = s.replaceAll("(?i)\\s+dated\\b.*$", "").trim();   // drop the " dated dd/mm/yyyy" suffix
            if (t.isEmpty() || "-".equals(t)) continue;
            target.add(t);
            java.util.regex.Matcher m = CALL_NO.matcher(t);
            while (m.find()) target.add(m.group().toUpperCase());
        }
    }
}
