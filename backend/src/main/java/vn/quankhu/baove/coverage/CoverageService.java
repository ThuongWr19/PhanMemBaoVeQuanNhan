package vn.quankhu.baove.coverage;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import vn.quankhu.baove.roster.RosterEntryRepository;

import java.sql.Timestamp;
import java.util.*;

@Service
public class CoverageService {

    private final JdbcTemplate jdbc;
    private final RosterEntryRepository rosterRepo;

    public CoverageService(JdbcTemplate jdbc, RosterEntryRepository rosterRepo) {
        this.jdbc = jdbc;
        this.rosterRepo = rosterRepo;
    }

    /**
     * Giữ nguyên khóa trả về: notInstalled / pendingApproval / inactiveLastFrame
     * để CoveragePage.tsx hiện tại không phải sửa.
     */
    public Map<String, List<?>> getCoverage(Long unitId, boolean allAccess, Set<Long> allowedUnitIds) {
        if (!allAccess && (allowedUnitIds == null || allowedUnitIds.isEmpty())) {
            return emptyResult();
        }
        if (unitId != null && !allAccess && !allowedUnitIds.contains(unitId)) {
            return emptyResult();
        }

        boolean useRoster = rosterRepo.countByActiveTrue() > 0;

        List<Object> params = new ArrayList<>();
        String unitClause = buildUnitClause("s.unit_id", unitId, allAccess, allowedUnitIds, params);

        String notInstalledSql;
        if (useRoster) {
            // Có quân số Excel: chưa cài = có trong roster nhưng chưa có máy nào
            List<Object> p = new ArrayList<>();
            String rosterUnitClause = buildUnitClause("re.unit_id", unitId, allAccess, allowedUnitIds, p);
            notInstalledSql = """
                    SELECT re.service_number, re.full_name, u.name AS unit_name, re.phone, TRUE AS in_roster
                    FROM roster_entries re
                    LEFT JOIN units u    ON u.id = re.unit_id
                    LEFT JOIN soldiers s ON s.service_number = re.service_number
                    LEFT JOIN devices d  ON d.soldier_id = s.id
                    WHERE re.active = TRUE AND d.id IS NULL
                    """ + rosterUnitClause + """
                    ORDER BY u.name NULLS LAST, re.full_name
                    LIMIT 1000
                    """;
            params.clear();
            params.addAll(p);
        } else {
            // Chưa nhập quân số: fallback theo soldiers (giữ hành vi demo cũ)
            notInstalledSql = """
                    SELECT s.service_number, s.full_name, u.name AS unit_name, s.phone, FALSE AS in_roster
                    FROM soldiers s
                    LEFT JOIN devices d ON d.soldier_id = s.id
                    LEFT JOIN units u   ON u.id = s.unit_id
                    WHERE d.id IS NULL
                    """ + unitClause + """
                    ORDER BY u.name NULLS LAST, s.full_name
                    LIMIT 1000
                    """;
        }

        List<Map<String, Object>> notInstalled = jdbc.queryForList(notInstalledSql, params.toArray());

        List<Object> p2 = new ArrayList<>();
        String c2 = buildUnitClause("s.unit_id", unitId, allAccess, allowedUnitIds, p2);
        String pendingSql = """
                SELECT s.service_number, s.full_name, u.name AS unit_name, r.status::text AS status
                FROM registrations r
                JOIN soldiers s   ON s.id = r.soldier_id
                LEFT JOIN units u ON u.id = s.unit_id
                WHERE r.status::text IN ('PENDING','ROSTER_MISMATCH')
                """ + c2 + """
                ORDER BY r.created_at DESC
                LIMIT 1000
                """;
        List<Map<String, Object>> pending = jdbc.queryForList(pendingSql, p2.toArray());

        List<Object> p3 = new ArrayList<>();
        String c3 = buildUnitClause("s.unit_id", unitId, allAccess, allowedUnitIds, p3);
        String inactiveSql = """
                SELECT s.service_number, s.full_name, u.name AS unit_name, d.last_seen_at
                FROM devices d
                JOIN soldiers s   ON s.id = d.soldier_id
                LEFT JOIN units u ON u.id = s.unit_id
                WHERE d.active = TRUE
                  AND EXISTS (SELECT 1 FROM registrations r
                              WHERE r.device_id = d.id AND r.status::text = 'APPROVED')
                  AND (d.last_seen_at IS NULL OR d.last_seen_at < now() - interval '48 hours')
                """ + c3 + """
                ORDER BY d.last_seen_at NULLS FIRST
                LIMIT 1000
                """;
        List<Map<String, Object>> inactive = jdbc.queryForList(inactiveSql, p3.toArray());

        Map<String, List<?>> result = new LinkedHashMap<>();
        result.put("notInstalled", notInstalled);
        result.put("pendingApproval", pending);
        result.put("inactiveLastFrame", inactive);
        return result;
    }

    /** Số liệu đầu màn Rà soát: tổng quân số, số đã cài và được duyệt, ngày nhập file quân số. */
    public CoverageSummary getSummary(Long officerId, Long unitId, boolean allAccess, Set<Long> allowedUnitIds) {
        String unitName = unitId != null
                ? firstString("SELECT name FROM units WHERE id = ?", unitId)
                : firstString("SELECT u.name FROM officers o JOIN units u ON u.id = o.unit_id WHERE o.id = ?", officerId);
        if (!allAccess && (allowedUnitIds == null || allowedUnitIds.isEmpty())) {
            return new CoverageSummary(unitName, 0, 0, null);
        }

        boolean useRoster = rosterRepo.countByActiveTrue() > 0;
        List<Object> params = new ArrayList<>();
        String sql;
        if (useRoster) {
            String clause = buildUnitClause("re.unit_id", unitId, allAccess, allowedUnitIds, params);
            sql = """
                    SELECT count(*) AS total,
                           count(*) FILTER (WHERE EXISTS (
                               SELECT 1 FROM soldiers s
                               JOIN devices d       ON d.soldier_id = s.id AND d.active = TRUE
                               JOIN registrations r ON r.device_id = d.id AND r.status::text = 'APPROVED'
                               WHERE s.service_number = re.service_number)) AS approved,
                           max(ri.imported_at) AS imported_at
                    FROM roster_entries re
                    LEFT JOIN roster_imports ri ON ri.id = re.import_id
                    WHERE re.active = TRUE
                    """ + clause;
        } else {
            String clause = buildUnitClause("s.unit_id", unitId, allAccess, allowedUnitIds, params);
            sql = """
                    SELECT count(*) AS total,
                           count(*) FILTER (WHERE EXISTS (
                               SELECT 1 FROM devices d
                               JOIN registrations r ON r.device_id = d.id AND r.status::text = 'APPROVED'
                               WHERE d.soldier_id = s.id AND d.active = TRUE)) AS approved,
                           NULL::timestamptz AS imported_at
                    FROM soldiers s
                    WHERE 1 = 1
                    """ + clause;
        }
        return jdbc.queryForObject(sql, (rs, i) -> {
            Timestamp at = rs.getTimestamp("imported_at");
            return new CoverageSummary(unitName, rs.getInt("total"), rs.getInt("approved"),
                    at == null ? null : at.toInstant());
        }, params.toArray());
    }

    private String firstString(String sql, Object arg) {
        List<String> rows = jdbc.queryForList(sql, String.class, arg);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private String buildUnitClause(String column,
                                   Long unitId,
                                   boolean allAccess,
                                   Set<Long> allowedUnitIds,
                                   List<Object> params) {
        if (unitId != null) {
            params.add(unitId);
            return " AND " + column + " = ? ";
        }
        if (allAccess) return "";

        String ph = String.join(",", Collections.nCopies(allowedUnitIds.size(), "?"));
        params.addAll(allowedUnitIds);
        return " AND " + column + " IN (" + ph + ") ";
    }

    private Map<String, List<?>> emptyResult() {
        Map<String, List<?>> m = new LinkedHashMap<>();
        m.put("notInstalled", List.of());
        m.put("pendingApproval", List.of());
        m.put("inactiveLastFrame", List.of());
        return m;
    }
}