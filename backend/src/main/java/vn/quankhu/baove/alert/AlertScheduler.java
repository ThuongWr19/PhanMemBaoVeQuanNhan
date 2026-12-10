package vn.quankhu.baove.alert;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import vn.quankhu.baove.event.Event;
import vn.quankhu.baove.event.EventRepository;
import vn.quankhu.baove.event.EventSource;
import vn.quankhu.baove.event.EventType;
import vn.quankhu.baove.event.SeverityLevel;
import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.officer.OfficerStatus;
import vn.quankhu.baove.officer.UserRole;
import vn.quankhu.baove.schedule.WeekendScheduleService;
import vn.quankhu.baove.soldier.Soldier;
import vn.quankhu.baove.soldier.SoldierRepository;

@Component
public class AlertScheduler {
    private static final Logger log = LoggerFactory.getLogger(AlertScheduler.class);

    /** Ứng viên: máy đang hoạt động và có đăng ký ĐÃ DUYỆT. */
    private static final String CANDIDATE_SQL = """
            SELECT d.id AS device_id, d.soldier_id, d.last_seen_at, s.unit_id
            FROM devices d
            JOIN soldiers s ON s.id = d.soldier_id
            WHERE d.active = true
              AND EXISTS (
                    SELECT 1 FROM registrations r
                    WHERE r.soldier_id = s.id AND r.status = 'APPROVED'::registration_status
                  )
            """;

    @Value("${app.alert.heartbeat-threshold-min:15}")
    private long heartbeatThresholdMin = 15;

    @Value("${app.alert.escalate-threshold-min:30}")
    private long escalateThresholdMin = 30;

    private final JdbcTemplate jdbc;
    private final EventRepository eventRepo;
    private final AlertRepository alertRepo;
    private final SoldierRepository soldierRepo;
    private final OfficerRepository officerRepo;
    private final AlertService alertService;
    private final WeekendScheduleService scheduleService;

    /** deviceId → windowKey đã báo mất liên lạc (mỗi khung chỉ báo 1 lần). */
    private final Map<Long, String> alertedLost = new ConcurrentHashMap<>();
    /** deviceId → windowKey đã báo bật bảo vệ trễ. */
    private final Map<Long, String> alertedLate = new ConcurrentHashMap<>();

    public AlertScheduler(JdbcTemplate jdbc,
                          EventRepository eventRepo,
                          AlertRepository alertRepo,
                          SoldierRepository soldierRepo,
                          OfficerRepository officerRepo,
                          AlertService alertService,
                          WeekendScheduleService scheduleService) {
        this.jdbc = jdbc;
        this.eventRepo = eventRepo;
        this.alertRepo = alertRepo;
        this.soldierRepo = soldierRepo;
        this.officerRepo = officerRepo;
        this.alertService = alertService;
        this.scheduleService = scheduleService;
    }

    private record Candidate(Long deviceId, Long soldierId, Long unitId, Instant lastSeen) {}

    private List<Candidate> candidates() {
        return jdbc.query(CANDIDATE_SQL, (rs, rowNum) -> {
            Timestamp ts = rs.getTimestamp("last_seen_at");
            return new Candidate(
                    rs.getLong("device_id"),
                    rs.getLong("soldier_id"),
                    rs.getLong("unit_id"),
                    ts != null ? ts.toInstant() : null);
        });
    }

    // JOB 1: mất liên lạc > N phút CHỈ TRONG khung của đơn vị
    @Scheduled(fixedRate = 60_000)
    public void checkHeartbeats() {
        Instant now = Instant.now();
        for (Candidate c : candidates()) {
            // NGOÀI KHUNG: không xét, không sinh cảnh báo giả (lỗi cũ: xét 24/7)
            String wk = scheduleService.windowKey(c.unitId(), now);
            if (wk == null) continue;

            Instant windowStart = scheduleService.windowStart(c.unitId(), now);
            // Chưa từng online trong khung này → để job PROTECT_LATE_60 xử lý
            if (c.lastSeen() == null || c.lastSeen().isBefore(windowStart)) continue;

            long minutes = Duration.between(c.lastSeen(), now).toMinutes();
            if (minutes >= heartbeatThresholdMin) {
                boolean hasShutdown = eventRepo.existsByDeviceIdAndEventTypeAndOccurredAtAfter(
                        c.deviceId(), EventType.DEVICE_OFF, windowStart);
                if (hasShutdown) continue;
                if (!wk.equals(alertedLost.get(c.deviceId()))) {
                    alertedLost.put(c.deviceId(), wk);
                    log.warn("[SCHEDULER] device={} mất heartbeat {} phút trong khung -> VÀNG",
                            c.deviceId(), minutes);
                    createServerEvent(c, EventType.HEARTBEAT_LOST_15, SeverityLevel.YELLOW, minutes, wk);
                }
            } else {
                alertedLost.remove(c.deviceId());
            }
        }
    }

    // JOB 2: đầu khung quá 60 phút mà máy chưa bật bảo vệ
    @Scheduled(fixedRate = 60_000)
    public void checkProtectLate() {
        Instant now = Instant.now();
        for (Candidate c : candidates()) {
            Instant windowStart = scheduleService.windowStart(c.unitId(), now);
            if (windowStart == null) continue;
            if (now.isBefore(windowStart.plusSeconds(3600))) continue;
            // Đã online ít nhất 1 lần trong khung → không coi là trễ
            if (c.lastSeen() != null && !c.lastSeen().isBefore(windowStart)) continue;

            String wk = "FRAME_" + windowStart.toEpochMilli();
            if (wk.equals(alertedLate.get(c.deviceId()))) continue;
            alertedLate.put(c.deviceId(), wk);
            long minutes = Duration.between(windowStart, now).toMinutes();
            log.warn("[SCHEDULER] device={} quá 60 phút đầu khung chưa bật bảo vệ -> VÀNG", c.deviceId());
            createServerEvent(c, EventType.PROTECT_LATE_60, SeverityLevel.YELLOW, minutes, wk);
        }
    }

    // JOB 3: escalate alert đỏ sau N phút (giữ nguyên hành vi cũ)
    @Scheduled(fixedRate = 60_000)
    public void checkEscalations() {
        List<Alert> newAlerts = alertRepo.findByStatusOrderByCreatedAtDesc(AlertStatus.NEW);
        Instant now = Instant.now();
        for (Alert a : newAlerts) {
            if (a == null || a.getSeverity() != SeverityLevel.RED) continue;
            if (a.getCreatedAt() == null) continue;
            long minutes = Duration.between(a.getCreatedAt(), now).toMinutes();
            if (minutes >= escalateThresholdMin) {
                escalateToCb2(a);
            }
        }
    }

    private void createServerEvent(Candidate c, EventType type, SeverityLevel severity,
                                   long minutes, String windowKey) {
        try {
            Event e = new Event();
            e.setEventCode("SRV-" + UUID.randomUUID());
            e.setDeviceId(c.deviceId());
            e.setSoldierId(c.soldierId());
            e.setEventType(type);
            e.setSeverity(severity);
            e.setSource(EventSource.SERVER);
            e.setOccurredAt(Instant.now());
            e.setProcessed(false);
            e.setDetailJson("{\"source\":\"scheduler\",\"minutes\":" + minutes
                    + ",\"windowKey\":\"" + windowKey + "\"}");
            e = eventRepo.save(e);
            alertService.createFromEvent(e);
            e.setProcessed(true);
            e.setProcessedAt(Instant.now());
            eventRepo.save(e);
        } catch (Exception ex) {
            log.error("[SCHEDULER] tạo event {} cho device={} thất bại", type, c.deviceId(), ex);
        }
    }

    private void escalateToCb2(Alert a) {
    try {
        Soldier s = soldierRepo.findById(a.getSoldierId()).orElse(null);
        if (s == null) {
            log.warn("[SCHEDULER] không tìm thấy soldier cho alert={}", a.getId());
            return;
        }
        
        // Bước 1: Tìm CB1 được gán cho alert
        String cb1Name = "CB1";
        if (a.getAssignedTo() != null) {
            Officer cb1 = officerRepo.findById(a.getAssignedTo()).orElse(null);
            if (cb1 != null) {
                cb1Name = cb1.getFullName() + " (" + cb1.getUsername() + ")";
            }
        }
        
        // Bước 2: Tìm CB2 để escalate - tách rõ ràng 2 trường hợp
        Officer cb2 = null;
        
        // Ưu tiên 1: CB2 cùng đơn vị với soldier
        Optional<Officer> cb2SameUnit = officerRepo.findFirstByRoleAndUnitId(UserRole.CB2, s.getUnitId());
        if (cb2SameUnit.isPresent()) {
            cb2 = cb2SameUnit.get();
        } else {
            // Ưu tiên 2: Bất kỳ CB2 nào đang ACTIVE
            cb2 = officerRepo.findAll().stream()
                    .filter(o -> o.getRole() == UserRole.CB2 
                            && o.getStatus() == OfficerStatus.ACTIVE)
                    .findFirst()
                    .orElse(null);
        }
        
        if (cb2 == null) {
            log.warn("[SCHEDULER] không có CB2 ACTIVE để escalate alert={}", a.getId());
            return;
        }
        
        // Bước 3: Cập nhật alert và push notification
        a.setStatus(AlertStatus.ESCALATED);
        a.setEscalatedTo(cb2.getId());
        a.setEscalatedAt(Instant.now());
        alertRepo.save(a);
        alertService.pushEscalation(a.getId(), cb2.getId(), cb1Name);
        log.info("[SCHEDULER] escalate alert={} -> CB2={}", a.getId(), cb2.getUsername());
        
    } catch (Exception ex) {
        log.error("[SCHEDULER] escalate thất bại alert={}", a.getId(), ex);
    }
}
}