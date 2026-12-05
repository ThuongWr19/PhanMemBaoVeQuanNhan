package vn.quankhu.baove.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.quankhu.baove.alert.AlertService;
import vn.quankhu.baove.blocklist.BlockCategory;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.event.dto.*;
import vn.quankhu.baove.soldier.Soldier;
import vn.quankhu.baove.soldier.SoldierRepository;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

@Service
public class EventService {

    private static final Logger log = LoggerFactory.getLogger(EventService.class);
    private static final int MAX_BATCH = 50;

    private final EventRepository eventRepo;
    private final DeviceRepository deviceRepo;
    private final SoldierRepository soldierRepo;
    private final AlertService alertService;

    @org.springframework.beans.factory.annotation.Value("${app.device.machine-code-secret}")
    private String machineCodeSecret;

    public EventService(EventRepository eventRepo,
                        DeviceRepository deviceRepo,
                        SoldierRepository soldierRepo,
                        AlertService alertService) {
        this.eventRepo = eventRepo;
        this.deviceRepo = deviceRepo;
        this.soldierRepo = soldierRepo;
        this.alertService = alertService;
    }

    private Device verifyDevice(String machineCode, String qrSignature) {
        if (machineCode == null || qrSignature == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thieu machineCode hoac qrSignature");
        Device d = deviceRepo.findByMachineCode(machineCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Device khong ton tai"));
        String expected = hmacSha256(machineCode);
        if (!expected.equals(qrSignature))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "QR signature khong hop le");
        if (!d.isActive())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Device bi khoa");
        return d;
    }

    @Transactional
    public EventBatchResponse ingest(EventBatchRequest req) {
        Device device = verifyDevice(req.machineCode(), req.qrSignature());
        List<EventItem> events = req.events();
        if (events == null) events = List.of();
        if (events.size() > MAX_BATCH)
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Batch qua " + MAX_BATCH);

        int accepted = 0, duplicated = 0;
        for (EventItem item : events) {
            if (item.eventCode() == null || item.eventCode().isBlank()) continue;
            if (eventRepo.findByEventCode(item.eventCode()).isPresent()) {
                duplicated++;
                continue;
            }
            Event e = new Event();
            e.setEventCode(item.eventCode());
            e.setDeviceId(device.getId());
            e.setSoldierId(device.getSoldierId());
            e.setEventType(EventType.valueOf(item.eventType()));
            e.setSeverity(SeverityLevel.valueOf(item.severity()));
            e.setSource(EventSource.APP);
            e.setDomain(item.domain());
            if (item.category() != null && !item.category().isBlank())
                e.setCategory(BlockCategory.valueOf(item.category()));
            e.setOccurredAt(item.occurredAt() != null ? item.occurredAt() : Instant.now());
            e.setDetailJson(item.detail());
            e = eventRepo.save(e);
            accepted++;

            // Nếu severity là RED hoặc YELLOW → tạo Alert
            if (e.getSeverity() == SeverityLevel.RED || e.getSeverity() == SeverityLevel.YELLOW) {
                alertService.createFromEvent(e);
            }
            e.setProcessed(true);
            e.setProcessedAt(Instant.now());
            eventRepo.save(e);
        }
        log.info("[EVENT INGEST] device={} received={} accepted={} dup={}",
                device.getMachineCode(), events.size(), accepted, duplicated);
        return new EventBatchResponse(events.size(), accepted, duplicated);
    }

    private String hmacSha256(String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(machineCodeSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] sig = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(sig);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}