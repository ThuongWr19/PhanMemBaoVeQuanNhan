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
            LEFT JOIN alert_acks aa ON aa.alert_id = a.id
            LEFT JOIN officers o_assigned ON o_assigned.id = a.assigned_to
            LEFT JOIN officers o_escalated ON o_escalated.id = a.escalated_to
            LEFT JOIN officers o_ack ON o_ack.id = aa.officer_id
            """;

    private static final String BASE_SELECT = """
            SELECT
                e.id AS event_id,
                e.event_code,
                e.event_type,
                e.severity,
                e.domain,
                e.category,
                e.detail_json,
                e.occurred_at,
                e.received_at,

                e.soldier_id,
                s.full_name AS soldier_name,
                s.service_number,
                s.rank AS soldier_rank,
                s.position AS soldier_position,
                s.phone AS soldier_phone,

                s.unit_id,
                u.name AS unit_name,
                u.code AS unit_code,

                e.device_id,
                d.brand AS device_brand,
                d.model AS device_model,
                d.imei,
                d.machine_code,

                a.id AS alert_id,
                a.status AS alert_status,
                a.created_at AS alert_created_at,
                a.acked_at AS alert_acked_at,
                a.resolved_at AS alert_resolved_at,
                a.assigned_to AS alert_assigned_to,
                o_assigned.full_name AS alert_assigned_to_name,
                a.escalated_to AS alert_escalated_to,
                o_escalated.full_name AS alert_escalated_to_name,
                a.escalated_at AS alert_escalated_at,

                aa.officer_id AS ack_officer_id,
                o_ack.full_name AS ack_officer_name,
                aa.acked_at,
                aa.confiscated_at,
                aa.handling_form,
                aa.handling_note,
                aa.is_false_positive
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
                        OR lower(e.event_code) LIKE ?
                    )
                    """);
            String like = "%" + keyword.toLowerCase() + "%";
            params.add(like);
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

    public ViolationListItem findByEventId(
            Long eventId,
            boolean allAccess,
            Set<Long> allowedUnitIds
    ) {
        String sql = BASE_SELECT + BASE_FROM + " WHERE e.id = ? ";
        List<ViolationListItem> rows = jdbc.query(sql, this::mapRow, eventId);

        if (rows.isEmpty()) return null;

        ViolationListItem item = rows.get(0);

        if (!allAccess) {
            if (item.unitId() == null || !allowedUnitIds.contains(item.unitId())) {
                return null;
            }
        }

        return item;
    }

    private ViolationListItem mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new ViolationListItem(
                rs.getLong("event_id"),
                rs.getString("event_code"),
                rs.getString("event_type"),
                rs.getString("severity"),
                rs.getString("domain"),
                rs.getString("category"),
                rs.getString("detail_json"),
                toInstant(rs.getTimestamp("occurred_at")),
                toInstant(rs.getTimestamp("received_at")),

                nullableLong(rs, "soldier_id"),
                rs.getString("soldier_name"),
                rs.getString("service_number"),
                rs.getString("soldier_rank"),
                rs.getString("soldier_position"),
                rs.getString("soldier_phone"),

                nullableLong(rs, "unit_id"),
                rs.getString("unit_name"),
                rs.getString("unit_code"),

                nullableLong(rs, "device_id"),
                rs.getString("device_brand"),
                rs.getString("device_model"),
                rs.getString("imei"),
                rs.getString("machine_code"),

                nullableLong(rs, "alert_id"),
                rs.getString("alert_status"),
                toInstant(rs.getTimestamp("alert_created_at")),
                toInstant(rs.getTimestamp("alert_acked_at")),
                toInstant(rs.getTimestamp("alert_resolved_at")),
                nullableLong(rs, "alert_assigned_to"),
                rs.getString("alert_assigned_to_name"),
                nullableLong(rs, "alert_escalated_to"),
                rs.getString("alert_escalated_to_name"),
                toInstant(rs.getTimestamp("alert_escalated_at")),

                nullableLong(rs, "ack_officer_id"),
                rs.getString("ack_officer_name"),
                toInstant(rs.getTimestamp("acked_at")),
                toInstant(rs.getTimestamp("confiscated_at")),
                rs.getString("handling_form"),
                rs.getString("handling_note"),
                rs.getBoolean("is_false_positive")
        );
    }

    private Instant toInstant(Timestamp ts) {
        return ts != null ? ts.toInstant() : null;
    }

    private Long nullableLong(ResultSet rs, String col) throws SQLException {
        long v = rs.getLong(col);
        return rs.wasNull() ? null : v;
    }
}