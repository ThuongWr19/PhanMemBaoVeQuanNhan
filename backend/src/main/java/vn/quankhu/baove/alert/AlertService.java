package vn.quankhu.baove.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.quankhu.baove.alert.dto.AlertListItem;
import vn.quankhu.baove.alert.dto.AlertAckRequest;
import vn.quankhu.baove.alert.dto.AlertConfiscateRequest;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.event.Event;
import vn.quankhu.baove.event.EventRepository;
import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.officer.UserRole;
import vn.quankhu.baove.soldier.Soldier;
import vn.quankhu.baove.soldier.SoldierRepository;
import vn.quankhu.baove.unit.Unit;
import vn.quankhu.baove.unit.UnitRepository;

import java.time.Instant;
import java.util.*;

@Service
public class AlertService {

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);

    private final AlertRepository alertRepo;
    private final AlertAckRepository ackRepo;
    private final EventRepository eventRepo;
    private final SoldierRepository soldierRepo;
    private final UnitRepository unitRepo;
    private final DeviceRepository deviceRepo;
    private final OfficerRepository officerRepo;
    private final AlertWebSocketHandler wsHandler;
    private final ObjectMapper mapper = new ObjectMapper();

    public AlertService(AlertRepository alertRepo,
                        AlertAckRepository ackRepo,
                        EventRepository eventRepo,
                        SoldierRepository soldierRepo,
                        UnitRepository unitRepo,
                        DeviceRepository deviceRepo,
                        OfficerRepository officerRepo,
                        AlertWebSocketHandler wsHandler) {
        this.alertRepo = alertRepo;
        this.ackRepo = ackRepo;
        this.eventRepo = eventRepo;
        this.soldierRepo = soldierRepo;
        this.unitRepo = unitRepo;
        this.deviceRepo = deviceRepo;
        this.officerRepo = officerRepo;
        this.wsHandler = wsHandler;
    }

    /** Tạo Alert từ Event và đẩy WebSocket tới CB1. */
    @Transactional
    public void createFromEvent(Event e) {
        Soldier s = soldierRepo.findById(e.getSoldierId()).orElse(null);
        if (s == null) return;

        Alert a = new Alert();
        a.setEventId(e.getId());
        a.setSoldierId(e.getSoldierId());
        a.setDeviceId(e.getDeviceId());
        a.setSeverity(e.getSeverity());
        a.setStatus(AlertStatus.NEW);
        a.setAssignedUnitId(s.getUnitId());

        Officer cb1 = officerRepo
                .findFirstByRoleAndUnitId(UserRole.CB1, s.getUnitId())
                .orElse(null);
        if (cb1 != null) a.setAssignedTo(cb1.getId());
        a = alertRepo.save(a);

        if (cb1 != null) {
            pushRealtime(a, e, s, cb1);
        } else {
            log.warn("[ALERT] khong tim thay CB1 cho unit={} alert={}", s.getUnitId(), a.getId());
        }
    }

    private void pushRealtime(Alert a, Event e, Soldier s, Officer cb1) {
        try {
            Unit u = unitRepo.findById(s.getUnitId()).orElse(null);
            Device d = a.getDeviceId() != null ? deviceRepo.findById(a.getDeviceId()).orElse(null) : null;

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("type", "NEW_ALERT");
            payload.put("alertId", a.getId());
            payload.put("eventType", e.getEventType().name());
            payload.put("severity", a.getSeverity().name());
            payload.put("domain", e.getDomain());
            payload.put("soldierName", s.getFullName());
            payload.put("serviceNumber", s.getServiceNumber());
            payload.put("unitName", u != null ? u.getName() : "");
            payload.put("deviceModel", d != null ? d.getBrand() + " " + d.getModel() : "");
            payload.put("occurredAt", e.getOccurredAt().toString());

            wsHandler.sendToOfficer(cb1.getId(), mapper.writeValueAsString(payload));
            log.info("[WS PUSH] alert={} -> officer={} ({})", a.getId(), cb1.getId(), cb1.getUsername());
        } catch (Exception ex) {
            log.warn("[WS PUSH] fail alert={}: {}", a.getId(), ex.getMessage());
        }
    }

    /**
     * Đẩy cảnh báo đã escalate tới CB2 (sau 30 phút CB1 không xử lý).
     * Payload khác NEW_ALERT để app/web CB2 biết đây là escalate.
     */
    public void pushEscalation(Long alertId, Long cb2Id, String cb1Name) {
        try {
            Alert a = alertRepo.findById(alertId).orElse(null);
            if (a == null) return;

            Event e = eventRepo.findById(a.getEventId()).orElse(null);
            Soldier s = soldierRepo.findById(a.getSoldierId()).orElse(null);
            Unit u = s != null ? unitRepo.findById(s.getUnitId()).orElse(null) : null;
            Device d = a.getDeviceId() != null
                    ? deviceRepo.findById(a.getDeviceId()).orElse(null)
                    : null;

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("type", "ESCALATED_TO_CB2");
            payload.put("alertId", a.getId());
            payload.put("severity", a.getSeverity().name());
            payload.put("eventType", e != null ? e.getEventType().name() : "");
            payload.put("domain", e != null ? e.getDomain() : null);
            payload.put("soldierName", s != null ? s.getFullName() : "");
            payload.put("serviceNumber", s != null ? s.getServiceNumber() : "");
            payload.put("unitName", u != null ? u.getName() : "");
            payload.put("deviceModel", d != null ? d.getBrand() + " " + d.getModel() : "");
            payload.put("occurredAt", e != null ? e.getOccurredAt().toString() : "");
            payload.put("originalCb1", cb1Name);
            payload.put("reason", "CB1 không xử lý trong 30 phút");

            wsHandler.sendToOfficer(cb2Id, mapper.writeValueAsString(payload));
            log.info("[WS PUSH-ESCALATE] alert={} -> CB2 officer={}", a.getId(), cb2Id);
        } catch (Exception ex) {
            log.warn("[WS PUSH-ESCALATE] fail alert={}: {}", alertId, ex.getMessage());
        }
    }

    public void pushAck(Long alertId, Long officerId) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("type", "ACKED");
            payload.put("alertId", alertId);
            wsHandler.sendToOfficer(officerId, mapper.writeValueAsString(payload));
        } catch (Exception ex) {
            log.warn("[WS PUSH-ACK] fail: {}", ex.getMessage());
        }
    }

    public void pushConfiscate(Long alertId, Long officerId) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("type", "CONFISCATED");
            payload.put("alertId", alertId);
            wsHandler.sendToOfficer(officerId, mapper.writeValueAsString(payload));
        } catch (Exception ex) {
            log.warn("[WS PUSH-CONFISCATE] fail: {}", ex.getMessage());
        }
    }

    public List<AlertListItem> listForOfficer(Long officerId, String statusFilter) {
        Officer o = officerRepo.findById(officerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Officer khong ton tai"));

        AlertStatus statusEnum = (statusFilter != null && !statusFilter.isBlank())
                ? AlertStatus.valueOf(statusFilter.toUpperCase())
                : null;

        List<Alert> alerts;

        if (o.getRole() == UserRole.QT) {
            // QT thấy toàn bộ
            alerts = statusEnum == null
                    ? alertRepo.findTop100ByOrderByCreatedAtDesc()
                    : alertRepo.findByStatusOrderByCreatedAtDesc(statusEnum);
        } else if (o.getRole() == UserRole.CB2 && statusEnum == AlertStatus.ESCALATED) {
            // CB2 xem cảnh báo bị chuyển cấp lên mình
            alerts = alertRepo.findByEscalatedToAndStatusOrderByCreatedAtDesc(officerId, statusEnum);
        } else {
            // CB1 (và CB2 khi xem các tab khác) xem cảnh báo được giao trực tiếp
            alerts = statusEnum == null
                    ? alertRepo.findByAssignedToOrderByCreatedAtDesc(officerId)
                    : alertRepo.findByAssignedToAndStatusOrderByCreatedAtDesc(officerId, statusEnum);
        }

        List<AlertListItem> result = new ArrayList<>();
        for (Alert a : alerts) result.add(toItem(a));
        return result;
    }

    private AlertListItem toItem(Alert a) {
        Event e = eventRepo.findById(a.getEventId()).orElse(null);
        Soldier s = soldierRepo.findById(a.getSoldierId()).orElse(null);
        Unit u = s != null ? unitRepo.findById(s.getUnitId()).orElse(null) : null;
        Device d = a.getDeviceId() != null ? deviceRepo.findById(a.getDeviceId()).orElse(null) : null;

        return new AlertListItem(
                a.getId(),
                e != null ? e.getEventType().name() : "",
                a.getSeverity().name(),
                e != null ? e.getDomain() : null,
                s != null ? s.getFullName() : "",
                s != null ? s.getServiceNumber() : "",
                u != null ? u.getName() : "",
                d != null ? d.getBrand() + " " + d.getModel() : "",
                e != null ? e.getOccurredAt() : a.getCreatedAt(),
                a.getStatus().name()
        );
    }

    @Transactional
    public void ack(Long alertId, Long officerId, AlertAckRequest req) {
        Alert a = alertRepo.findById(alertId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alert khong ton tai"));
        if (a.getStatus() != AlertStatus.NEW)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Alert da duoc xu ly");

        a.setStatus(AlertStatus.ACKED);
        a.setAckedAt(Instant.now());
        alertRepo.save(a);

        AlertAck ack = new AlertAck();
        ack.setAlertId(alertId);
        ack.setOfficerId(officerId);
        ack.setHandlingNote(req.note());
        ackRepo.save(ack);
        log.info("[ALERT ACK] alert={} by={}", alertId, officerId);

        pushAck(alertId, officerId);
    }

    @Transactional
    public void confiscate(Long alertId, Long officerId, AlertConfiscateRequest req) {
        Alert a = alertRepo.findById(alertId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alert khong ton tai"));

        a.setStatus(AlertStatus.CONFISCATED);
        a.setResolvedAt(Instant.now());
        alertRepo.save(a);

        AlertAck ack = ackRepo.findByAlertId(alertId).orElseGet(() -> {
            AlertAck x = new AlertAck();
            x.setAlertId(alertId);
            x.setOfficerId(officerId);
            return x;
        });
        if (req.confiscatedAt() != null) {
            try { ack.setConfiscatedAt(Instant.parse(req.confiscatedAt())); }
            catch (Exception ignored) { ack.setConfiscatedAt(Instant.now()); }
        } else ack.setConfiscatedAt(Instant.now());
        ack.setHandlingForm(req.handlingForm());
        ack.setHandlingNote(req.note());
        ackRepo.save(ack);
        log.info("[ALERT CONFISCATE] alert={} by={}", alertId, officerId);

        pushConfiscate(alertId, officerId);
    }
}