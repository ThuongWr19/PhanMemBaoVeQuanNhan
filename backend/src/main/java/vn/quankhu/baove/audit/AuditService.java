package vn.quankhu.baove.audit;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import vn.quankhu.baove.audit.dto.AuditLogItem;
import vn.quankhu.baove.audit.dto.AuditPageResponse;
import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.officer.UserRole;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Service
public class AuditService {
    // Khóa đồng bộ hóa việc ghi log để bảo vệ chuỗi băm prev_hash
    private static final Object LOCK = new Object();

    private final AuditWriter writer;
    private final AuditLogRepository repo;
    private final OfficerRepository officerRepo;
    private final OfficerUnitAccessService unitAccess;
    private final JdbcTemplate jdbc;

    public AuditService(AuditWriter writer,
                        AuditLogRepository repo,
                        OfficerRepository officerRepo,
                        OfficerUnitAccessService unitAccess,
                        JdbcTemplate jdbc) {
        this.writer = writer;
        this.repo = repo;
        this.officerRepo = officerRepo;
        this.unitAccess = unitAccess;
        this.jdbc = jdbc;
    }

    /**
     * Điểm vào duy nhất để ghi nhật ký.
     * Gọi qua AuditWriter (một bean khác) để Spring AOP Proxy can thiệp tạo REQUIRES_NEW transaction.
     */
    public void log(Long actorId, String action, String targetType, Long targetId, String detailJson) {
        synchronized (LOCK) {
            writer.write(actorId, action, targetType, targetId, detailJson);
        }
    }

    // ==================== PHẦN TRUY VẤN (DÀNH CHO WEB ADMIN) ====================

    public AuditPageResponse list(Long officerId, Long actorId, String action,
                                  Instant from, Instant to, int page, int size) {
        Officer o = officerRepo.findById(officerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Officer không tồn tại"));
        if (o.getRole() == UserRole.CB1) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "CB1 không có quyền xem nhật ký");
        }
        if (page < 0) page = 0;
        if (size <= 0 || size > 100) size = 20;

        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (o.getRole() == UserRole.CB2) {
            OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);
            List<Long> actorIds = allowedActorIds(access.allowedUnitIds());
            if (actorIds.isEmpty()) {
                return new AuditPageResponse(List.of(), page, size, 0, 0);
            }
            String ph = String.join(",", Collections.nCopies(actorIds.size(), "?"));
            where.append(" AND a.actor_id IN (").append(ph).append(") ");
            params.addAll(actorIds);
        }
        if (actorId != null) {
            where.append(" AND a.actor_id = ? ");
            params.add(actorId);
        }
        if (action != null && !action.isBlank()) {
            where.append(" AND a.action = ? ");
            params.add(action.trim());
        }
        if (from != null) {
            where.append(" AND a.created_at >= ? ");
            params.add(Timestamp.from(from));
        }
        if (to != null) {
            where.append(" AND a.created_at <= ? ");
            params.add(Timestamp.from(to));
        }

        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs a" + where,
                Long.class, params.toArray());
        long totalElements = total == null ? 0 : total;
        if (totalElements == 0) {
            return new AuditPageResponse(List.of(), page, size, 0, 0);
        }
        int totalPages = (int) Math.ceil((double) totalElements / size);

        List<Object> dataParams = new ArrayList<>(params);
        dataParams.add(size);
        dataParams.add(page * size);

        List<AuditLogItem> content = jdbc.query("""
                SELECT a.id, a.actor_id, o.full_name AS actor_name, a.actor_role, a.action,
                       a.target_type, a.target_id, a.detail_json, a.ip_address, a.user_agent,
                       a.created_at, a.prev_hash
                FROM audit_logs a LEFT JOIN officers o ON o.id = a.actor_id
                """ + where + """
                ORDER BY a.id DESC
                LIMIT ? OFFSET ?
                """, (rs, rowNum) -> {
            Timestamp ts = rs.getTimestamp("created_at");
            return new AuditLogItem(
                    rs.getLong("id"),
                    rs.getObject("actor_id") == null ? null : rs.getLong("actor_id"),
                    rs.getString("actor_name"),
                    rs.getString("actor_role"),
                    rs.getString("action"),
                    rs.getString("target_type"),
                    rs.getObject("target_id") == null ? null : rs.getLong("target_id"),
                    rs.getString("detail_json"),
                    rs.getString("ip_address"),
                    rs.getString("user_agent"),
                    ts != null ? ts.toInstant() : null,
                    rs.getString("prev_hash"));
        }, dataParams.toArray());

        return new AuditPageResponse(content, page, size, totalElements, totalPages);
    }

    private List<Long> allowedActorIds(Set<Long> allowedUnitIds) {
        if (allowedUnitIds == null || allowedUnitIds.isEmpty()) return List.of();
        String ph = String.join(",", Collections.nCopies(allowedUnitIds.size(), "?"));
        return jdbc.queryForList(
                "SELECT id FROM officers WHERE unit_id IS NULL OR unit_id IN (" + ph + ")",
                Long.class, allowedUnitIds.toArray());
    }

    /** Hàm tiện ích escape chuỗi JSON (dùng khi gọi log) */
    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }
}