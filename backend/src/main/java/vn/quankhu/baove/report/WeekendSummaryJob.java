package vn.quankhu.baove.report;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Job chạy lúc 07:00 thứ Hai hàng tuần:
 * - Tổng hợp số liệu cuối tuần vừa qua cho từng đơn vị
 * - Lưu vào bảng weekend_summaries
 * - Push notification SUMMARY_WEEKEND cho cán bộ (tùy chọn)
 */
@Component
public class WeekendSummaryJob {
    private static final Logger log = LoggerFactory.getLogger(WeekendSummaryJob.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final WeekendSummaryRepository summaryRepo;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper = new ObjectMapper();

    public WeekendSummaryJob(WeekendSummaryRepository summaryRepo, JdbcTemplate jdbc) {
        this.summaryRepo = summaryRepo;
        this.jdbc = jdbc;
    }

    @Scheduled(cron = "0 0 7 * * MON", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public void generateWeeklySummaries() {
        ZonedDateTime now = ZonedDateTime.now(ZONE);
        // Tính khung cuối tuần vừa qua (T7 00:00 → CN 23:59:59)
        ZonedDateTime lastSaturday = now.minusDays(2)
                .with(DayOfWeek.SATURDAY)
                .withHour(0).withMinute(0).withSecond(0).withNano(0);
        ZonedDateTime lastSunday = lastSaturday.plusDays(1)
                .withHour(23).withMinute(59).withSecond(59).withNano(0);

        Instant periodStart = lastSaturday.toInstant();
        Instant periodEnd = lastSunday.toInstant();

        log.info("[WEEKLY_SUMMARY] Generating for {} -> {}", periodStart, periodEnd);

        // Lấy danh sách đơn vị
        List<Long> unitIds = jdbc.queryForList("SELECT id FROM units WHERE active = true", Long.class);
        
        for (Long unitId : unitIds) {
            try {
                Map<String, Object> stats = collectStats(unitId, periodStart, periodEnd);
                String statsJson = mapper.writeValueAsString(stats);

                // Upsert: nếu đã có thì update, chưa có thì insert
                summaryRepo.findByUnitIdAndPeriodStart(unitId, periodStart).ifPresentOrElse(
                    existing -> {
                        existing.setStatsJson(statsJson);
                        summaryRepo.save(existing);
                    },
                    () -> {
                        WeekendSummary ws = new WeekendSummary();
                        ws.setUnitId(unitId);
                        ws.setPeriodStart(periodStart);
                        ws.setPeriodEnd(periodEnd);
                        ws.setStatsJson(statsJson);
                        summaryRepo.save(ws);
                    }
                );

                log.info("[WEEKLY_SUMMARY] unit={} stats={}", unitId, stats);
            } catch (Exception e) {
                log.error("[WEEKLY_SUMMARY] Failed for unit={}: {}", unitId, e.getMessage(), e);
            }
        }
    }

    private Map<String, Object> collectStats(Long unitId, Instant from, Instant to) {
        Map<String, Object> stats = new LinkedHashMap<>();

        // 1) Số quân nhân trong đơn vị
        Long soldierCount = jdbc.queryForObject(
            "SELECT COUNT(*) FROM soldiers WHERE unit_id = ? AND active = true",
            Long.class, unitId
        );
        stats.put("soldierCount", soldierCount);

        // 2) Số thiết bị hoạt động
        Long deviceCount = jdbc.queryForObject(
            "SELECT COUNT(DISTINCT d.id) FROM devices d " +
            "JOIN soldiers s ON s.id = d.soldier_id " +
            "WHERE s.unit_id = ? AND d.active = true",
            Long.class, unitId
        );
        stats.put("deviceCount", deviceCount);

        // 3) Số sự kiện vi phạm trong khung
        Long eventCount = jdbc.queryForObject(
            "SELECT COUNT(*) FROM events e " +
            "JOIN soldiers s ON s.id = e.soldier_id " +
            "WHERE s.unit_id = ? AND e.occurred_at >= ? AND e.occurred_at <= ?",
            Long.class, unitId, Timestamp.from(from), Timestamp.from(to) // SỬA CHỖ NÀY
        );
        stats.put("eventCount", eventCount);

        // 4) Số cảnh báo đỏ
        Long redAlertCount = jdbc.queryForObject(
            "SELECT COUNT(*) FROM alerts a " +
            "JOIN soldiers s ON s.id = a.soldier_id " +
            "WHERE s.unit_id = ? AND a.severity::text = 'RED' " +
            "AND a.created_at >= ? AND a.created_at <= ?",
            Long.class, unitId, Timestamp.from(from), Timestamp.from(to) // SỬA CHỖ NÀY
        );
        stats.put("redAlertCount", redAlertCount);

        // 5) Số cảnh báo vàng
        Long yellowAlertCount = jdbc.queryForObject(
            "SELECT COUNT(*) FROM alerts a " +
            "JOIN soldiers s ON s.id = a.soldier_id " +
            "WHERE s.unit_id = ? AND a.severity::text = 'YELLOW' " +
            "AND a.created_at >= ? AND a.created_at <= ?",
            Long.class, unitId, Timestamp.from(from), Timestamp.from(to) // SỬA CHỖ NÀY
        );
        stats.put("yellowAlertCount", yellowAlertCount);

        // 6) Số cảnh báo đã xử lý
        Long resolvedCount = jdbc.queryForObject(
            "SELECT COUNT(*) FROM alerts a " +
            "JOIN soldiers s ON s.id = a.soldier_id " +
            "WHERE s.unit_id = ? AND a.status::text = 'RESOLVED' " +
            "AND a.created_at >= ? AND a.created_at <= ?",
            Long.class, unitId, Timestamp.from(from), Timestamp.from(to) // SỬA CHỖ NÀY
        );
        stats.put("resolvedCount", resolvedCount);

        // 7) Top 5 tên miền bị chặn nhiều nhất
        List<Map<String, Object>> topDomains = jdbc.queryForList(
            "SELECT e.domain, COUNT(*) as count FROM events e " +
            "JOIN soldiers s ON s.id = e.soldier_id " +
            "WHERE s.unit_id = ? AND e.occurred_at >= ? AND e.occurred_at <= ? " +
            "AND e.domain IS NOT NULL " +
            "GROUP BY e.domain ORDER BY count DESC LIMIT 5",
            unitId, Timestamp.from(from), Timestamp.from(to) // SỬA CHỖ NÀY
        );
        stats.put("topDomains", topDomains);

        return stats;
    }
}