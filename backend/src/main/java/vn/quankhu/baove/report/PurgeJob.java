package vn.quankhu.baove.report;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Job chạy lúc 03:00 sáng ngày 1 hàng tháng:
 * - Xóa chi tiết sự kiện (detail_json) older than 12 months.
 * - Xóa heartbeat records older than 12 months.
 * - Xóa notification logs older than 6 months.
 */
@Component
public class PurgeJob {
    private static final Logger log = LoggerFactory.getLogger(PurgeJob.class);

    private final JdbcTemplate jdbc;

    public PurgeJob(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Scheduled(cron = "0 0 3 1 * *", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public void purgeOldData() {
        Instant cutoff12Months = Instant.now().minus(12, ChronoUnit.MONTHS);
        Instant cutoff6Months = Instant.now().minus(6, ChronoUnit.MONTHS);
        Timestamp ts12 = Timestamp.from(cutoff12Months);
        Timestamp ts6 = Timestamp.from(cutoff6Months);

        log.info("[PURGE] Starting purge job. Cutoff 12m: {}, 6m: {}", ts12, ts6);

        // 1. Xóa detail_json của events cũ (giữ lại record để thống kê)
        int eventsUpdated = jdbc.update(
                "UPDATE events SET detail_json = NULL WHERE occurred_at < ? AND detail_json IS NOT NULL",
                ts12
        );
        log.info("[PURGE] Cleared detail_json for {} events", eventsUpdated);

        // 2. Xóa handling_note của alert_acks cũ (giữ lại timestamp và form)
        int acksUpdated = jdbc.update(
                "UPDATE alert_acks SET handling_note = NULL WHERE acked_at < ? AND handling_note IS NOT NULL",
                ts12
        );
        log.info("[PURGE] Cleared handling_note for {} alert_acks", acksUpdated);

        // 3. Xóa bản ghi heartbeat cũ (dữ liệu thô, không cần giữ lâu)
        int heartbeatsDeleted = jdbc.update(
                "DELETE FROM heartbeats WHERE received_at < ?",
                ts12
        );
        log.info("[PURGE] Deleted {} old heartbeats", heartbeatsDeleted);

        // 4. Xóa notification logs cũ
        int notifsDeleted = jdbc.update(
                "DELETE FROM alert_notifications WHERE created_at < ?",
                ts6
        );
        log.info("[PURGE] Deleted {} old notifications", notifsDeleted);
    }
}