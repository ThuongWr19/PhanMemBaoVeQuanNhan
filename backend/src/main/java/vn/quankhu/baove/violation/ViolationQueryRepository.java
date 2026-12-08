package vn.quankhu.baove.violation;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import vn.quankhu.baove.violation.dto.ViolationListItem;
import vn.quankhu.baove.violation.dto.ViolationPageResponse;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Repository
public class ViolationQueryRepository {

    private final JdbcTemplate jdbc;

    public ViolationQueryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String BASE_FROM = """
            FROM events e
            LEFT JOIN soldiers s ON s.id = e.soldier_id
            LEFT JOIN units u ON u.id = s.unit_id
            LEFT JOIN devices d ON d.id = e.device_id
            LEFT JOIN alerts a ON a.event_id = e.id
            """;

    private static final String BASE_SELECT = """
            SELECT
                e.id AS event_id,
                e.event_code,
                e.event_type,
                e.severity,
                e.domain,
                e.occurred_at,
                e.soldier_id,
                s.full_name AS soldier_name,
                s.service_number,
                s.unit_id,
                u.name AS unit_name,
                e.device_id,
                d.model AS device_model,
                a.id AS alert_id,
                a.status AS alert_status
            """;

    public ViolationPageResponse search(
            Long unitId,
            boolean allAccess,
            Set<Long> allowedUnitIds,
            String severity,
            String eventType,
            String alertStatus,
            String keyword,
            Instant from,
            Instant to,
            Long soldierId,
            int page,
            int size
    ) {
        if (page < 0) page = 0;
        if (size <= 0) size = 20;
        if (size > 100) size = 100;

        if (!allAccess && (allowedUnitIds == null || allowedUnitIds.isEmpty())) {
            return new ViolationPageResponse(List.of(), page, size, 0, 0);
        }

        if (unitId != null && !allAccess && !allowedUnitIds.contains(unitId)) {
            return new ViolationPageResponse(List.of(), page, size, 0, 0);
        }

        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (unitId != null) {
            where.append(" AND s.unit_id = ? ");
            params.add(unitId);
        } else if (!allAccess) {
            String placeholders = String.join(",", Collections.nCopies(allowedUnitIds.size(), "?"));
            where.append(" AND s.unit_id IN (").append(placeholders).append(") ");
            params.addAll(allowedUnitIds);
        }

        if (soldierId != null) {
            where.append(" AND e.soldier_id = ? ");
            params.add(soldierId);
        }

        if (severity != null && !severity.isBlank()) {
            where.append(" AND e.severity::text = ? ");
            params.add(severity.toUpperCase());
        }

        if (eventType != null && !eventType.isBlank()) {
            where.append(" AND e.event_type::text = ? ");
            params.add(eventType.toUpperCase());
        }

        if (alertStatus != null && !alertStatus.isBlank()) {
            if (alertStatus.equalsIgnoreCase("NO_ALERT")) {
                where.append(" AND a.id IS NULL ");
            } else {
                where.append(" AND a.status::text = ? ");
                params.add(alertStatus.toUpperCase());
            }
        }

        if (keyword != null && !keyword.isBlank()) {
            where.append("""
                    AND (
                        lower(s.full_name) LIKE ?
                        OR lower(s.service_number) LIKE ?
                        OR lower(e.domain) LIKE ?
                    )
                    """);

            String like = "%" + keyword.toLowerCase() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }

        if (from != null) {
            where.append(" AND e.occurred_at >= ? ");
            params.add(Timestamp.from(from));
        }

        if (to != null) {
            where.append(" AND e.occurred_at <= ? ");
            params.add(Timestamp.from(to));
        }

        String countSql = "SELECT COUNT(*) " + BASE_FROM + where;
        Long total = jdbc.queryForObject(countSql, Long.class, params.toArray());
        long totalElements = total == null ? 0L : total;

        if (totalElements == 0) {
            return new ViolationPageResponse(List.of(), page, size, 0, 0);
        }

        int totalPages = (int) Math.ceil((double) totalElements / size);

        List<Object> dataParams = new ArrayList<>(params);
        dataParams.add(size);
        dataParams.add(page * size);

        String dataSql = BASE_SELECT + BASE_FROM + where + """
                ORDER BY e.occurred_at DESC, e.id DESC
                LIMIT ? OFFSET ?
                """;

        List<ViolationListItem> content = jdbc.query(dataSql, this::mapRow, dataParams.toArray());

        return new ViolationPageResponse(content, page, size, totalElements, totalPages);
    }

    private ViolationListItem mapRow(ResultSet rs, int rowNum) throws SQLException {
        long eventId = rs.getLong("event_id");

        String eventCode = rs.getString("event_code");
        String eventType = rs.getString("event_type");
        String severity = rs.getString("severity");
        String domain = rs.getString("domain");

        Timestamp occurredTs = rs.getTimestamp("occurred_at");
        Instant occurredAt = occurredTs != null ? occurredTs.toInstant() : null;

        long soldierIdRaw = rs.getLong("soldier_id");
        Long soldierId = rs.wasNull() ? null : soldierIdRaw;

        String soldierName = rs.getString("soldier_name");
        String serviceNumber = rs.getString("service_number");

        long unitIdRaw = rs.getLong("unit_id");
        Long unitId = rs.wasNull() ? null : unitIdRaw;

        String unitName = rs.getString("unit_name");

        long deviceIdRaw = rs.getLong("device_id");
        Long deviceId = rs.wasNull() ? null : deviceIdRaw;

        String deviceModel = rs.getString("device_model");

        long alertIdRaw = rs.getLong("alert_id");
        Long alertId = rs.wasNull() ? null : alertIdRaw;

        String alertStatus = rs.getString("alert_status");

        return new ViolationListItem(
                eventId,
                eventCode,
                eventType,
                severity,
                domain,
                occurredAt,
                soldierId,
                soldierName,
                serviceNumber,
                unitId,
                unitName,
                deviceId,
                deviceModel,
                alertId,
                alertStatus
        );
    }
}