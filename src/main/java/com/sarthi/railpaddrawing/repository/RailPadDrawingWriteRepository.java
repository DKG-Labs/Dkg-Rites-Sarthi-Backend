package com.sarthi.railpaddrawing.repository;

import com.sarthi.railpaddrawing.RailPadDrawingFamily;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Writes for the Rail Pad drawing masters. Table / column names come only from {@link RailPadDrawingFamily};
 * every value is a bind parameter.
 */
@Repository
@RequiredArgsConstructor
public class RailPadDrawingWriteRepository {

    private final JdbcTemplate jdbc;

    /** Current row (all columns) or null; locked FOR UPDATE inside the caller's transaction. */
    public Map<String, Object> findForUpdate(RailPadDrawingFamily f, long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM " + f.table() + " WHERE id = ? FOR UPDATE", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long insert(RailPadDrawingFamily f, Map<String, Object> values, String user) {
        Map<String, Object> v = new LinkedHashMap<>(values);
        v.put("created_by", user);
        v.put("updated_by", user);
        String cols = String.join(", ", v.keySet());
        String marks = v.keySet().stream().map(k -> "?").collect(Collectors.joining(", "));
        List<Object> args = new ArrayList<>(v.values());
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("INSERT INTO " + f.table() + " (" + cols + ") VALUES (" + marks + ")",
                    Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    public void update(RailPadDrawingFamily f, long id, Map<String, Object> values, String user) {
        Map<String, Object> v = new LinkedHashMap<>(values);
        v.put("updated_by", user);
        String sets = v.keySet().stream().map(k -> k + " = ?").collect(Collectors.joining(", "));
        List<Object> args = new ArrayList<>(v.values());
        args.add(id);
        jdbc.update("UPDATE " + f.table() + " SET " + sets + " WHERE id = ?", args.toArray());
    }

    public void setActive(RailPadDrawingFamily f, long id, boolean active, String user) {
        jdbc.update("UPDATE " + f.table() + " SET active = ?, updated_by = ? WHERE id = ?", active ? 1 : 0, user, id);
    }

    /** True when the value (any spelling) is already another row's code / drawing no. in this family (+ pad type for GRSP / CGRSP). */
    public boolean codeExists(RailPadDrawingFamily f, String value, Long padTypeId, Long exceptId) {
        String sql = "SELECT COUNT(*) FROM " + f.table() + " WHERE UPPER(TRIM(" + f.codeColumn() + ")) = UPPER(TRIM(?))"
                + (padTypeId != null ? " AND pad_type_id = " + padTypeId.longValue() : "")
                + (exceptId != null ? " AND id <> " + exceptId.longValue() : "");
        Integer n = jdbc.queryForObject(sql, Integer.class, value);
        return n != null && n > 0;
    }

    /** True when any Rail Pad call (final or process) uses this drawing number, spelling-insensitive. */
    public boolean drawingUsedByCalls(String drawingNo) {
        String key = "REGEXP_REPLACE(REGEXP_REPLACE(REGEXP_REPLACE(UPPER(%s), '1 IN (12|8.5)', ''), 'RDSO|[^A-Z0-9]', ''), '^R?T([0-9])', '$1')";
        String sql = "SELECT (SELECT COUNT(*) FROM rail_inspection_call WHERE " + key.formatted("drawing_no") + " = " + key.formatted("?") + ")"
                + " + (SELECT COUNT(*) FROM rail_process_call_details WHERE " + key.formatted("drawing_no") + " = " + key.formatted("?") + ")";
        Integer n = jdbc.queryForObject(sql, Integer.class, drawingNo, drawingNo);
        return n != null && n > 0;
    }

    public void history(RailPadDrawingFamily f, long recordId, String action, String oldJson, String newJson,
                        Integer userId, String empCode, String userName) {
        jdbc.update("INSERT INTO railpad_drawing_history (family, record_id, action, old_json, new_json, user_id, emp_code, user_name) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                f.name(), recordId, action, oldJson, newJson, userId, empCode, userName);
    }

    /** Latest changes first: [family, record_id, action, old_json, new_json, user_id, emp_code, user_name, created_at] */
    public List<Map<String, Object>> historyPage(String family, int limit, int offset) {
        return family == null || family.isBlank()
                ? jdbc.queryForList("SELECT * FROM railpad_drawing_history ORDER BY id DESC LIMIT ? OFFSET ?", limit, offset)
                : jdbc.queryForList("SELECT * FROM railpad_drawing_history WHERE family = ? ORDER BY id DESC LIMIT ? OFFSET ?", family, limit, offset);
    }
}
