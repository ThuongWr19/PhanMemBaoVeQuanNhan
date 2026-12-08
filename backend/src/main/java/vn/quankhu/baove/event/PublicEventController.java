package vn.quankhu.baove.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.quankhu.baove.command.CommandQueue;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.event.dto.EventBatchRequest;
import vn.quankhu.baove.event.dto.EventBatchResponse;
import vn.quankhu.baove.event.dto.HeartbeatRequest;
import vn.quankhu.baove.event.dto.HeartbeatResponse;
import vn.quankhu.baove.heartbeat.Heartbeat;
import vn.quankhu.baove.heartbeat.HeartbeatRepository;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/public")
public class PublicEventController {
    private static final Logger log = LoggerFactory.getLogger(PublicEventController.class);

    private final EventService eventService;
    private final DeviceRepository deviceRepo;
    private final HeartbeatRepository heartbeatRepo;   // <-- MỚI
    private final CommandQueue commandQueue;            // <-- MỚI

    public PublicEventController(EventService eventService,
                                 DeviceRepository deviceRepo,
                                 HeartbeatRepository heartbeatRepo,   // <-- MỚI
                                 CommandQueue commandQueue) {         // <-- MỚI
        this.eventService = eventService;
        this.deviceRepo = deviceRepo;
        this.heartbeatRepo = heartbeatRepo;
        this.commandQueue = commandQueue;
    }

    @PostMapping("/events")
    public EventBatchResponse events(@RequestBody EventBatchRequest req) {
        return eventService.ingest(req);
    }

    @PostMapping("/heartbeat")
    @Transactional
    public HeartbeatResponse heartbeat(@RequestBody HeartbeatRequest req) {
        if (req.machineCode() == null) {
            return new HeartbeatResponse(false, List.of());
        }
        Device d = deviceRepo.findByMachineCode(req.machineCode()).orElse(null);
        if (d == null) {
            log.warn("[HEARTBEAT] Không tìm thấy device={}", req.machineCode());
            return new HeartbeatResponse(false, List.of());
        }

        // 1. Cập nhật last_seen_at trên devices
        d.setLastSeenAt(Instant.now());
        if (req.appVersion() != null) d.setAppVersion(req.appVersion());
        deviceRepo.save(d);

        // 2. Lưu vào bảng heartbeats (lịch sử)
        Heartbeat hb = new Heartbeat();
        hb.setDeviceId(d.getId());
        hb.setBattery(req.battery());
        hb.setNetworkType(req.networkType());
        hb.setAppVersion(req.appVersion());
        hb.setBlocklistVersion(req.blocklistVersion());
        hb.setVpnStatus(req.vpnStatus());
        hb.setAdminStatus(req.adminStatus());
        heartbeatRepo.save(hb);

        log.debug("[HEARTBEAT] device={} battery={} net={}",
                d.getMachineCode(), req.battery(), req.networkType());

        // 3. Trả về các lệnh đang chờ
        List<HeartbeatResponse.Command> commands = commandQueue.pollForDevice(d.getId());
        return new HeartbeatResponse(true, commands);
    }
}