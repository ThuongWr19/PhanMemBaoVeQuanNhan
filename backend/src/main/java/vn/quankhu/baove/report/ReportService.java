package vn.quankhu.baove.report;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.report.dto.WeekendSummaryDto;
import vn.quankhu.baove.unit.Unit;
import vn.quankhu.baove.unit.UnitRepository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;

@Service
public class ReportService {
    private static final Logger log = LoggerFactory.getLogger(ReportService.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final WeekendSummaryRepository summaryRepo;
    private final UnitRepository unitRepo;
    private final OfficerRepository officerRepo;
    private final OfficerUnitAccessService unitAccess;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper = new ObjectMapper();

    public ReportService(WeekendSummaryRepository summaryRepo,
                         UnitRepository unitRepo,
                         OfficerRepository officerRepo,
                         OfficerUnitAccessService unitAccess,
                         JdbcTemplate jdbc) {
        this.summaryRepo = summaryRepo;
        this.unitRepo = unitRepo;
        this.officerRepo = officerRepo;
        this.unitAccess = unitAccess;
        this.jdbc = jdbc;
    }

    // ==================== BÁO CÁO CUỐI TUẦN ====================

    public List<WeekendSummaryDto> getWeekendSummaries(Long officerId, Long unitId, Instant from, Instant to) {
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);
        if (unitId != null) {
            unitAccess.requireUnitAllowed(access, unitId);
        }

        List<Long> allowedUnitIds;
        if (unitId != null) {
            allowedUnitIds = List.of(unitId);
        } else if (access.allAccess()) {
            allowedUnitIds = unitRepo.findByActiveTrueOrderByPathAsc().stream().map(Unit::getId).toList();
        } else {
            allowedUnitIds = new ArrayList<>(access.allowedUnitIds());
        }

        if (allowedUnitIds.isEmpty()) {
            return List.of();
        }

        List<WeekendSummary> summaries;
        if (from != null && to != null) {
            summaries = allowedUnitIds.stream()
                    .flatMap(uid -> summaryRepo.findByUnitIdAndPeriodBetween(uid, from, to).stream())
                    .sorted(Comparator.comparing(WeekendSummary::getPeriodStart).reversed())
                    .toList();
        } else {
            summaries = allowedUnitIds.stream()
                    .flatMap(uid -> summaryRepo.findAll().stream().filter(s -> s.getUnitId().equals(uid)))
                    .sorted(Comparator.comparing(WeekendSummary::getPeriodStart).reversed())
                    .limit(50)
                    .toList();
        }

        return summaries.stream().map(this::toDto).toList();
    }

    private WeekendSummaryDto toDto(WeekendSummary ws) {
        String unitName = ws.getUnitId() != null
                ? unitRepo.findById(ws.getUnitId()).map(Unit::getName).orElse("Không rõ")
                : "Toàn hệ thống";

        Map<String, Object> stats = parseStats(ws.getStatsJson());

        return new WeekendSummaryDto(
                ws.getId(),
                ws.getUnitId(),
                unitName,
                ws.getPeriodStart(),
                ws.getPeriodEnd(),
                getLong(stats, "soldierCount"),
                getLong(stats, "deviceCount"),
                getLong(stats, "eventCount"),
                getLong(stats, "redAlertCount"),
                getLong(stats, "yellowAlertCount"),
                getLong(stats, "resolvedCount"),
                getTopDomains(stats),
                ws.getCreatedAt()
        );
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseStats(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return mapper.readValue(json, Map.class);
        } catch (Exception e) {
            log.warn("[REPORT] parse stats failed: {}", e.getMessage());
            return Map.of();
        }
    }

    private Long getLong(Map<String, Object> stats, String key) {
        Object v = stats.get(key);
        if (v == null) return 0L;
        if (v instanceof Number) return ((Number) v).longValue();
        try {
            return Long.parseLong(v.toString());
        } catch (Exception e) {
            return 0L;
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> getTopDomains(Map<String, Object> stats) {
        Object v = stats.get("topDomains");
        if (v instanceof List) return (List<Map<String, Object>>) v;
        return List.of();
    }

    // ==================== BÁO CÁO QUÝ ====================

    public Map<String, Object> generateQuarterlyReport(Long officerId, Long unitId, int year, int quarter) {
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);
        if (unitId != null) {
            unitAccess.requireUnitAllowed(access, unitId);
        }

        // Tính khoảng thời gian quý
        ZonedDateTime qStart = ZonedDateTime.of(year, (quarter - 1) * 3 + 1, 1, 0, 0, 0, 0, ZONE);
        ZonedDateTime qEnd = qStart.plusMonths(3).minusSeconds(1);

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("year", year);
        report.put("quarter", quarter);
        report.put("periodStart", qStart.toInstant().toString());
        report.put("periodEnd", qEnd.toInstant().toString());

        // Lấy danh sách đơn vị
        List<Long> unitIds;
        if (unitId != null) {
            unitIds = List.of(unitId);
        } else if (access.allAccess()) {
            unitIds = unitRepo.findByActiveTrueOrderByPathAsc().stream().map(Unit::getId).toList();
        } else {
            unitIds = new ArrayList<>(access.allowedUnitIds());
        }

        List<Map<String, Object>> unitReports = new ArrayList<>();
        for (Long uid : unitIds) {
            Map<String, Object> ur = collectQuarterlyStats(uid, qStart.toInstant(), qEnd.toInstant());
            unitReports.add(ur);
        }
        report.put("units", unitReports);

        return report;
    }

    private Map<String, Object> collectQuarterlyStats(Long unitId, Instant from, Instant to) {
        Map<String, Object> stats = new LinkedHashMap<>();

        String unitName = unitRepo.findById(unitId).map(Unit::getName).orElse("Không rõ");
        stats.put("unitId", unitId);
        stats.put("unitName", unitName);

        // Số quân nhân
        Long soldierCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM soldiers WHERE unit_id = ? AND active = true",
                Long.class, unitId
        );
        stats.put("soldierCount", soldierCount);

        // Số thiết bị
        Long deviceCount = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT d.id) FROM devices d " +
                        "JOIN soldiers s ON s.id = d.soldier_id " +
                        "WHERE s.unit_id = ? AND d.active = true",
                Long.class, unitId
        );
        stats.put("deviceCount", deviceCount);

        // Tỷ lệ cài đặt
        long installRate = soldierCount > 0 ? Math.round((double) deviceCount / soldierCount * 100) : 0;
        stats.put("installRate", installRate);

        // Số sự kiện vi phạm
        Long eventCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM events e " +
                        "JOIN soldiers s ON s.id = e.soldier_id " +
                        "WHERE s.unit_id = ? AND e.occurred_at >= ? AND e.occurred_at <= ?",
                Long.class, unitId, Timestamp.from(from), Timestamp.from(to) // SỬA CHỖ NÀY
        );
        stats.put("eventCount", eventCount);

        // Số cảnh báo theo loại
        Long redCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM alerts a " +
                        "JOIN soldiers s ON s.id = a.soldier_id " +
                        "WHERE s.unit_id = ? AND a.severity::text = 'RED' " +
                        "AND a.created_at >= ? AND a.created_at <= ?",
                Long.class, unitId, Timestamp.from(from), Timestamp.from(to) // SỬA CHỖ NÀY
        );
        stats.put("redAlertCount", redCount);

        Long yellowCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM alerts a " +
                        "JOIN soldiers s ON s.id = a.soldier_id " +
                        "WHERE s.unit_id = ? AND a.severity::text = 'YELLOW' " +
                        "AND a.created_at >= ? AND a.created_at <= ?",
                Long.class, unitId, Timestamp.from(from), Timestamp.from(to) // SỬA CHỖ NÀY
        );
        stats.put("yellowAlertCount", yellowCount);

        // Số cảnh báo đã xử lý
        Long resolvedCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM alerts a " +
                        "JOIN soldiers s ON s.id = a.soldier_id " +
                        "WHERE s.unit_id = ? AND a.status::text IN ('RESOLVED', 'CONFISCATED') " +
                        "AND a.created_at >= ? AND a.created_at <= ?",
                Long.class, unitId, Timestamp.from(from), Timestamp.from(to) // SỬA CHỖ NÀY
        );
        stats.put("resolvedCount", resolvedCount);

        // Top 10 tên miền bị chặn nhiều nhất
        List<Map<String, Object>> topDomains = jdbc.queryForList(
                "SELECT e.domain, COUNT(*) as count FROM events e " +
                        "JOIN soldiers s ON s.id = e.soldier_id " +
                        "WHERE s.unit_id = ? AND e.occurred_at >= ? AND e.occurred_at <= ? " +
                        "AND e.domain IS NOT NULL " +
                        "GROUP BY e.domain ORDER BY count DESC LIMIT 10",
                unitId, Timestamp.from(from), Timestamp.from(to) // SỬA CHỖ NÀY
        );
        stats.put("topDomains", topDomains);

        return stats;
    }
}