package vn.quankhu.baove.coverage;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class CoverageService {

    private final JdbcTemplate jdbc;

    public CoverageService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, List<?>> getCoverage(Long unitId) {
        // Bộ lọc đơn vị (nếu có)
        String unitFilter = unitId == null ? "" : " AND s.unit_id = " + unitId;

        // 1. Chưa cài: Có trong bảng soldiers (do seed hoặc import) nhưng chưa có device
        String notInstalledSql = """
            SELECT s.service_number, s.full_name, u.name as unit_name
            FROM soldiers s
            LEFT JOIN devices d ON d.soldier_id = s.id
            LEFT JOIN units u ON u.id = s.unit_id
            WHERE d.id IS NULL
        """ + unitFilter;

        // 2. Chờ duyệt: Đã có registration nhưng chưa APPROVED
        String pendingSql = """
            SELECT s.service_number, s.full_name, u.name as unit_name, r.status
            FROM soldiers s
            JOIN registrations r ON r.soldier_id = s.id
            LEFT JOIN units u ON u.id = s.unit_id
            WHERE r.status IN ('PENDING', 'ROSTER_MISMATCH')
        """ + unitFilter;

        // 3. Không hoạt động: Có device active nhưng mất liên lạc (> 48h)
        String inactiveSql = """
            SELECT s.service_number, s.full_name, u.name as unit_name, d.last_seen_at
            FROM soldiers s
            JOIN devices d ON d.soldier_id = s.id
            LEFT JOIN units u ON u.id = s.unit_id
            WHERE d.active = TRUE
              AND (d.last_seen_at IS NULL OR d.last_seen_at < now() - interval '48 hours')
        """ + unitFilter;

        List<Map<String, Object>> notInstalled = jdbc.queryForList(notInstalledSql);
        List<Map<String, Object>> pendingApproval = jdbc.queryForList(pendingSql);
        List<Map<String, Object>> inactive = jdbc.queryForList(inactiveSql);

        Map<String, List<?>> result = new LinkedHashMap<>();
        result.put("notInstalled", notInstalled);
        result.put("pendingApproval", pendingApproval);
        result.put("inactiveLastFrame", inactive);
        return result;
    }
}