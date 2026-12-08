package vn.quankhu.baove.alert;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.event.Event;
import vn.quankhu.baove.event.EventRepository;
import vn.quankhu.baove.event.EventSource;
import vn.quankhu.baove.event.EventType;
import vn.quankhu.baove.event.SeverityLevel;
import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.officer.OfficerStatus;
import vn.quankhu.baove.officer.UserRole;
import vn.quankhu.baove.soldier.Soldier;
import vn.quankhu.baove.soldier.SoldierRepository;

@Component
public class AlertScheduler {
    private static final Logger log = LoggerFactory.getLogger(AlertScheduler.class);

    @Value("${app.alert.heartbeat-threshold-min:15}")
    private long heartbeatThresholdMin = 15;

    @Value("${app.alert.escalate-threshold-min:30}")
    private long escalateThresholdMin = 30;

    private final DeviceRepository deviceRepo;
    private final EventRepository eventRepo;
    private final AlertRepository alertRepo;
    private final SoldierRepository soldierRepo;
    private final OfficerRepository officerRepo;
    private final AlertService alertService;

    /** device_id đã báo HEARTBEAT_LOST_15 — tránh spam. */
    private final Set<Long> alertedDevices = ConcurrentHashMap.newKeySet();

    public AlertScheduler(DeviceRepository deviceRepo,
                          EventRepository eventRepo,
                          AlertRepository alertRepo,
                          SoldierRepository soldierRepo,
                          OfficerRepository officerRepo,
                          AlertService alertService) {
        this.deviceRepo = deviceRepo;
        this.eventRepo = eventRepo;
        this.alertRepo = alertRepo;
        this.soldierRepo = soldierRepo;
        this.officerRepo = officerRepo;
        this.alertService = alertService;
    }

    // JOB 1: mất heartbeat > N phút
    @Scheduled(fixedRate = 60_000)
    public void checkHeartbeats() {
        List<Device> devices = deviceRepo.findAll();
        Instant now = Instant.now();

        for (Device d : devices) {
            if (d == null || !d.isActive()) continue;
            if (d.getLastSeenAt() == null) continue;

            long minutes = Duration.between(d.getLastSeenAt(), now).toMinutes();

            if (minutes >= heartbeatThresholdMin) {

                boolean hasShutdownSignal = eventRepo.existsByDeviceIdAndEventTypeAndOccurredAtAfter(
                        d.getId(), EventType.DEVICE_OFF,
                        Instant.now().minus(Duration.ofMinutes(heartbeatThresholdMin)));
                if (hasShutdownSignal) {
                    log.info("[SCHEDULER] Device {} tắt nguồn, không báo vàng", d.getMachineCode());
                    continue;
                }
                // BUG FIX: chỉ báo 1 lần cho mỗi device cho tới khi heartbeat trở lại
                if (alertedDevices.add(d.getId())) {
                    log.warn("[SCHEDULER] Device {} mất heartbeat {} phút -> Cảnh báo VÀNG",
                            d.getMachineCode(), minutes);
                    createServerEvent(d, EventType.HEARTBEAT_LOST_15, SeverityLevel.YELLOW);
                }
            } else {
                // BUG FIX: phải gắn vào IF NGOÀI — device hoạt động bình thường thì clear
                if (alertedDevices.remove(d.getId())) {
                    log.info("[SCHEDULER] Device {} đã heartbeat trở lại -> clear alert flag",
                            d.getMachineCode());
                }
            }
        }
        
    }

    // JOB 2: escalate alert đỏ sau N phút CB1 không xử lý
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

    private void createServerEvent(Device d, EventType type, SeverityLevel severity) {
        try {
            Event e = new Event();
            e.setEventCode("SRV-" + UUID.randomUUID());
            e.setDeviceId(d.getId());
            e.setSoldierId(d.getSoldierId());
            e.setEventType(type);
            e.setSeverity(severity);
            e.setSource(EventSource.SERVER);
            e.setOccurredAt(Instant.now());
            e.setProcessed(false);
            e.setDetailJson("{\"source\":\"scheduler\",\"minutes\":" +
                    Duration.between(d.getLastSeenAt(), Instant.now()).toMinutes() + "}");
            e = eventRepo.save(e);

            // ⚠ AlertService.createFromEvent PHẢI chấp nhận source=SERVER.
            // Nếu nó lọc source=CLIENT thì alert heartbeat sẽ không được tạo → kiểm tra lại.
            alertService.createFromEvent(e);

            e.setProcessed(true);
            e.setProcessedAt(Instant.now());
            eventRepo.save(e);
        } catch (Exception ex) {
            log.error("[SCHEDULER] Tạo event {} cho device={} thất bại",
                    type, d.getMachineCode(), ex);
        }
    }

    private void escalateToCb2(Alert a) {
        try {
            Soldier s = soldierRepo.findById(a.getSoldierId()).orElse(null);
            if (s == null) {
                log.warn("[SCHEDULER] Không tìm thấy soldier cho alert={}", a.getId());
                return;
            }

            Officer cb2 = officerRepo.findFirstByRoleAndUnitId(UserRole.CB2, s.getUnitId())
                    .orElseGet(() -> officerRepo.findAll().stream()
                            .filter(o -> o.getRole() == UserRole.CB2
                                    && o.getStatus() == OfficerStatus.ACTIVE)
                            .findFirst().orElse(null));

            if (cb2 == null) {
                log.warn("[SCHEDULER] Không có CB2 ACTIVE để escalate alert={}", a.getId());
                return;
            }

            String cb1Name = "CB1";
            if (a.getAssignedTo() != null) {
                Officer cb1 = officerRepo.findById(a.getAssignedTo()).orElse(null);
                if (cb1 != null) cb1Name = cb1.getFullName() + " (" + cb1.getUsername() + ")";
            }

            a.setStatus(AlertStatus.ESCALATED);
            a.setEscalatedTo(cb2.getId());
            a.setEscalatedAt(Instant.now());
            alertRepo.save(a);

            alertService.pushEscalation(a.getId(), cb2.getId(), cb1Name);

            log.info("[SCHEDULER] Escalate alert={} -> CB2={} ({})",
                    a.getId(), cb2.getId(), cb2.getUsername());
        } catch (Exception ex) {
            log.error("[SCHEDULER] Escalate thất bại alert={}", a.getId(), ex);
        }
    }
}