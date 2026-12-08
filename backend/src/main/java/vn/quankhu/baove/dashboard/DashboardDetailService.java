package vn.quankhu.baove.dashboard;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.violation.ViolationQueryRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Service
public class DashboardDetailService {

    private final JdbcTemplate jdbc;
    private final OfficerUnitAccessService unitAccess;
    private final ViolationQueryRepository violationRepo;

    public DashboardDetailService(
            JdbcTemplate jdbc,
            OfficerUnitAccessService unitAccess,
            ViolationQueryRepository violationRepo
    ) {
        this.jdbc = jdbc;
        this.unitAccess = unitAccess;
        this.violationRepo = violationRepo;
    }

    private record UnitFilter(String clause, List<Object> values) {}

    public DashboardDetailStats getStats(Long officerId, Long unitId) {
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);

        unitAccess.requireUnitAllowed(access, unitId);

        if (!access.allAccess() && access.allowedUnitIds().isEmpty()) {
            return emptyStats();
        }

        UnitFilter f = buildUnitFilter(unitId, access);

        long totalSoldiers = count(
                "SELECT COUNT(*) FROM soldiers s WHERE 1=1 " + f.clause(),
                f.values()
        );

        long totalDevices = count(
                """
                SELECT COUNT(*)
                FROM devices d
                JOIN soldiers s ON s.id = d.soldier_id
                WHERE 1=1
                """ + f.clause(),
                f.values()
        );

        long activeDevices = count(
                """
                SELECT COUNT(*)
                FROM devices d
                JOIN soldiers s ON s.id = d.soldier_id
                WHERE d.active = TRUE
                """ + f.clause(),
                f.values()
        );

        long protectedDevices = count(
                """
                SELECT COUNT(DISTINCT h.device_id)
                FROM heartbeats h
                JOIN devices d ON d.id = h.device_id
                JOIN soldiers s ON s.id = d.soldier_id
                WHERE h.received_at >= now() - interval '15 minutes'
                  AND h.vpn_status = 'ON'
                """ + f.clause(),
                f.values()
        );

        long lostContactDevices = count(
                """
                SELECT COUNT(*)
                FROM devices d
                JOIN soldiers s ON s.id = d.soldier_id
                WHERE d.active = TRUE
                  AND (d.last_seen_at IS NULL OR d.last_seen_at < now() - interval '15 minutes')
                """ + f.clause(),
                f.values()
        );

        long pendingRegistrations = count(
                """
                SELECT COUNT(*)
                FROM registrations r
                JOIN soldiers s ON s.id = r.soldier_id
                WHERE r.status::text IN ('PENDING', 'ROSTER_MISMATCH')
                """ + f.clause(),
                f.values()
        );

        long newRedAlerts = count(
                """
                SELECT COUNT(*)
                FROM alerts a
                JOIN soldiers s ON s.id = a.soldier_id
                WHERE a.severity::text = 'RED'
                  AND a.status::text IN ('NEW', 'ESCALATED')
                """ + f.clause(),
                f.values()
        );

        long newYellowAlerts = count(
                """
                SELECT COUNT(*)
                FROM alerts a
                JOIN soldiers s ON s.id = a.soldier_id
                WHERE a.severity::text = 'YELLOW'
                  AND a.status::text IN ('NEW', 'ESCALATED')
                """ + f.clause(),
                f.values()
        );

        long acknowledgedAlerts = count(
                """
                SELECT COUNT(*)
                FROM alerts a
                JOIN soldiers s ON s.id = a.soldier_id
                WHERE a.status::text = 'ACKED'
                """ + f.clause(),
                f.values()
        );

        long confiscatedAlerts = count(
                """
                SELECT COUNT(*)
                FROM alerts a
                JOIN soldiers s ON s.id = a.soldier_id
                WHERE a.status::text = 'CONFISCATED'
                """ + f.clause(),
                f.values()
        );

        double installRate = 0.0;

        if (totalSoldiers > 0) {
            installRate = Math.round((activeDevices * 10000.0 / totalSoldiers)) / 100.0;
        }

        List<DashboardDetailStats.TopDomainStat> topDomains = jdbc.query(
                """
                SELECT e.domain, COUNT(*) AS c
                FROM events e
                JOIN soldiers s ON s.id = e.soldier_id
                WHERE e.domain IS NOT NULL
                """ + f.clause() + """
                GROUP BY e.domain
                ORDER BY c DESC
                LIMIT 10
                """,
                (rs, rowNum) -> new DashboardDetailStats.TopDomainStat(
                        rs.getString("domain"),
                        rs.getLong("c")
                ),
                f.values().toArray()
        );

        List<vn.quankhu.baove.violation.dto.ViolationListItem> recentViolations =
                violationRepo.search(
                        unitId,
                        access.allAccess(),
                        access.allowedUnitIds(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        0,
                        10
                ).content();

        List<DashboardDetailStats.UnitStat> unitStats = loadUnitStats(unitId, access);

        return new DashboardDetailStats(
                totalSoldiers,
                totalDevices,
                activeDevices,
                protectedDevices,
                lostContactDevices,
                pendingRegistrations,
                newRedAlerts,
                newYellowAlerts,
                acknowledgedAlerts,
                confiscatedAlerts,
                installRate,
                topDomains,
                recentViolations,
                unitStats
        );
    }

    private UnitFilter buildUnitFilter(Long unitId, OfficerUnitAccessService.UnitAccess access) {
        if (unitId != null) {
            return new UnitFilter(" AND s.unit_id = ? ", List.of(unitId));
        }

        if (access.allAccess()) {
            return new UnitFilter("", List.of());
        }

        if (access.allowedUnitIds().isEmpty()) {
            return new UnitFilter(" AND 1=0 ", List.of());
        }

        String placeholders = String.join(",", Collections.nCopies(access.allowedUnitIds().size(), "?"));

        return new UnitFilter(
                " AND s.unit_id IN (" + placeholders + ") ",
                new ArrayList<>(access.allowedUnitIds())
        );
    }

    private List<DashboardDetailStats.UnitStat> loadUnitStats(
            Long unitId,
            OfficerUnitAccessService.UnitAccess access
    ) {
        StringBuilder where = new StringBuilder(" WHERE u.active = TRUE ");
        List<Object> params = new ArrayList<>();

        if (unitId != null) {
            where.append(" AND u.id = ? ");
            params.add(unitId);
        } else if (!access.allAccess()) {
            if (access.allowedUnitIds().isEmpty()) {
                return List.of();
            }

            String placeholders = String.join(",", Collections.nCopies(access.allowedUnitIds().size(), "?"));
            where.append(" AND u.id IN (").append(placeholders).append(") ");
            params.addAll(access.allowedUnitIds());
        }

        String sql = """
                SELECT
                    u.id AS unit_id,
                    u.name AS unit_name,
                    (SELECT COUNT(*) FROM soldiers s WHERE s.unit_id = u.id) AS soldiers,
                    (
                        SELECT COUNT(*)
                        FROM devices d
                        JOIN soldiers s ON s.id = d.soldier_id
                        WHERE s.unit_id = u.id
                    ) AS devices,
                    (
                        SELECT COUNT(*)
                        FROM alerts a
                        JOIN soldiers s ON s.id = a.soldier_id
                        WHERE s.unit_id = u.id
                          AND a.severity::text = 'RED'
                          AND a.status::text IN ('NEW', 'ESCALATED')
                    ) AS red_alerts,
                    (
                        SELECT COUNT(*)
                        FROM alerts a
                        JOIN soldiers s ON s.id = a.soldier_id
                        WHERE s.unit_id = u.id
                          AND a.severity::text = 'YELLOW'
                          AND a.status::text IN ('NEW', 'ESCALATED')
                    ) AS yellow_alerts
                FROM units u
                """ + where + """
                ORDER BY u.path
                LIMIT 100
                """;

        return jdbc.query(
                sql,
                (rs, rowNum) -> new DashboardDetailStats.UnitStat(
                        rs.getLong("unit_id"),
                        rs.getString("unit_name"),
                        rs.getLong("soldiers"),
                        rs.getLong("devices"),
                        rs.getLong("red_alerts"),
                        rs.getLong("yellow_alerts")
                ),
                params.toArray()
        );
    }

    private long count(String sql, List<Object> values) {
        Long result = jdbc.queryForObject(sql, Long.class, values.toArray());
        return result == null ? 0L : result;
    }

    private DashboardDetailStats emptyStats() {
        return new DashboardDetailStats(
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0.0,
                List.of(),
                List.of(),
                List.of()
        );
    }
}