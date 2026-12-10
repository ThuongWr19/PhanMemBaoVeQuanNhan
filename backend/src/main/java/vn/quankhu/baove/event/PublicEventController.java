package vn.quankhu.baove.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import vn.quankhu.baove.command.CommandQueue;
import vn.quankhu.baove.common.DeviceAuthService;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.event.dto.EventBatchRequest;
import vn.quankhu.baove.event.dto.EventBatchResponse;
import vn.quankhu.baove.event.dto.HeartbeatRequest;
import vn.quankhu.baove.event.dto.HeartbeatResponse;
import vn.quankhu.baove.heartbeat.Heartbeat;
import vn.quankhu.baove.heartbeat.HeartbeatRepository;
import vn.quankhu.baove.removal.RemovalService;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/public")
public class PublicEventController {

    private static final Logger log = LoggerFactory.getLogger(PublicEventController.class);

    private final EventService eventService;
    private final DeviceRepository deviceRepo;
    private final HeartbeatRepository heartbeatRepo;
    private final CommandQueue commandQueue;
    private final DeviceAuthService deviceAuth;
    private final RemovalService removalService;

    public PublicEventController(EventService eventService,
                                 DeviceRepository deviceRepo,
                                 HeartbeatRepository heartbeatRepo,
                                 CommandQueue commandQueue,
                                 DeviceAuthService deviceAuth,
                                 RemovalService removalService) {
        this.eventService = eventService;
        this.deviceRepo = deviceRepo;
        this.heartbeatRepo = heartbeatRepo;
        this.commandQueue = commandQueue;
        this.deviceAuth = deviceAuth;
        this.removalService = removalService;
    }

    @PostMapping("/events")
    public EventBatchResponse events(@RequestBody EventBatchRequest req) {
        return eventService.ingest(req);
    }

    @PostMapping("/heartbeat")
    @Transactional
    public HeartbeatResponse heartbeat(@RequestBody HeartbeatRequest req) {
        if (req == null || req.machineCode() == null) {
            return new HeartbeatResponse(false, List.of());
        }

        // Bảo mật: heartbeat phải có chữ ký thiết bị hợp lệ
        if (!deviceAuth.verify(req.machineCode(), req.qrSignature())) {
            log.warn("[HEARTBEAT] Chữ ký không hợp lệ cho device={}", req.machineCode());
            return new HeartbeatResponse(false, List.of());
        }

        Device d = deviceRepo.findByMachineCode(req.machineCode()).orElse(null);
        if (d == null) {
            log.warn("[HEARTBEAT] Không tìm thấy device={}", req.machineCode());
            return new HeartbeatResponse(false, List.of());
        }
        if (!d.isActive()) {
            return new HeartbeatResponse(true, List.of());
        }

        d.setLastSeenAt(Instant.now());
        if (req.appVersion() != null) d.setAppVersion(req.appVersion());
        deviceRepo.save(d);

        Heartbeat hb = new Heartbeat();
        hb.setDeviceId(d.getId());
        hb.setBattery(req.battery());
        hb.setNetworkType(req.networkType());
        hb.setAppVersion(req.appVersion());
        hb.setBlocklistVersion(req.blocklistVersion());
        hb.setVpnStatus(req.vpnStatus());
        hb.setAdminStatus(req.adminStatus());
        heartbeatRepo.save(hb);

        List<HeartbeatResponse.Command> commands =
                new ArrayList<>(commandQueue.pollForDevice(d.getId()));

        // Tự bù lệnh: còn đề nghị gỡ APPROVED thì luôn nhắc RELEASE
        if (removalService.hasApprovedRemoval(d.getId())) {
            boolean has = commands.stream().anyMatch(c -> "RELEASE".equals(c.type()));
            if (!has) {
                commands.add(new HeartbeatResponse.Command("RELEASE", "{\"resend\":true}"));
            }
        }

        return new HeartbeatResponse(true, commands);
    }
}