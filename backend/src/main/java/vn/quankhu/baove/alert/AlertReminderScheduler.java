package vn.quankhu.baove.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Nhắc lại sau 5 phút khi cán bộ chưa mở/ chưa nhận cảnh báo (S-09, A-19).
 * Tối đa 5 lần nhắc cho một thông báo; sau đó chờ cơ chế escalate 30 phút.
 */
@Component
public class AlertReminderScheduler {
    private static final Logger log = LoggerFactory.getLogger(AlertReminderScheduler.class);
    private static final int MAX_REMIND = 5;

    private final AlertNotificationRepository notifRepo;
    private final AlertRepository alertRepo;
    private final AlertWebSocketHandler wsHandler;
    private final ObjectMapper mapper = new ObjectMapper();

    public AlertReminderScheduler(AlertNotificationRepository notifRepo,
                                  AlertRepository alertRepo,
                                  AlertWebSocketHandler wsHandler) {
        this.notifRepo = notifRepo;
        this.alertRepo = alertRepo;
        this.wsHandler = wsHandler;
    }

    @Scheduled(fixedRate = 60_000)
    @Transactional
    public void remind() {
        List<AlertNotification> due = notifRepo.findRemindDue(Instant.now(), MAX_REMIND);
        if (due.isEmpty()) return;
        Instant now = Instant.now();
        for (AlertNotification n : due) {
            Alert a = alertRepo.findById(n.getAlertId()).orElse(null);
            if (a == null || (a.getStatus() != AlertStatus.NEW && a.getStatus() != AlertStatus.ESCALATED)) {
                n.setReadAt(now);
                notifRepo.save(n);
                continue;
            }
            String json = buildReminderPayload(n);
            if (json != null) {
                wsHandler.sendToOfficer(n.getOfficerId(), json);
            }
            n.setRemindCount(n.getRemindCount() + 1);
            n.setRemindAt(now.plusSeconds(300));
            notifRepo.save(n);
            log.info("[REMIND] alert={} officer={} lần={}", n.getAlertId(), n.getOfficerId(), n.getRemindCount());
        }
    }

    @SuppressWarnings("unchecked")
    private String buildReminderPayload(AlertNotification n) {
        try {
            Map<String, Object> payload;
            if (n.getPayloadJson() != null && !n.getPayloadJson().isBlank()) {
                payload = mapper.readValue(n.getPayloadJson(), Map.class);
            } else {
                payload = new java.util.LinkedHashMap<>();
                payload.put("alertId", n.getAlertId());
            }
            payload.put("type", "REMINDER_5MIN");
            return mapper.writeValueAsString(payload);
        } catch (Exception e) {
            log.warn("[REMIND] dựng payload thất bại notif={}: {}", n.getId(), e.getMessage());
            return null;
        }
    }
}