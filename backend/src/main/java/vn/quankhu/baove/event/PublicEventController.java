package vn.quankhu.baove.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.event.dto.EventBatchRequest;
import vn.quankhu.baove.event.dto.EventBatchResponse;
import vn.quankhu.baove.event.dto.HeartbeatRequest;
import vn.quankhu.baove.event.dto.HeartbeatResponse;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/public")
public class PublicEventController {

    private static final Logger log = LoggerFactory.getLogger(PublicEventController.class);

    private final EventService eventService;
    private final DeviceRepository deviceRepo;

    public PublicEventController(EventService eventService, DeviceRepository deviceRepo) {
        this.eventService = eventService;
        this.deviceRepo = deviceRepo;
    }

    @PostMapping("/events")
    public EventBatchResponse events(@RequestBody EventBatchRequest req) {
        return eventService.ingest(req);
    }

    @PostMapping("/heartbeat")
    @Transactional // Thêm dòng này để đảm bảo transaction được commit
    public HeartbeatResponse heartbeat(@RequestBody HeartbeatRequest req) {
        if(req.machineCode() != null){
            Device d = deviceRepo.findByMachineCode(req.machineCode()).orElse(null);
            
            if(d != null){
                d.setLastSeenAt(Instant.now());
                if(req.appVersion() != null) d.setAppVersion(req.appVersion());
                deviceRepo.save(d);
                // Đổi log.debug thành log.info để nó hiện ra ở Console
                log.info("[HEARTBEAT] Đã cập nhật last_seen_at cho device={}", d.getMachineCode());
            } else {
                // Báo động đỏ nếu không tìm thấy thiết bị
                log.warn("[HEARTBEAT] KHÔNG TÌM THẤY device có machine_code={} trong DB!", req.machineCode());
            }
        }
        return new HeartbeatResponse(true, List.of());
    }

}