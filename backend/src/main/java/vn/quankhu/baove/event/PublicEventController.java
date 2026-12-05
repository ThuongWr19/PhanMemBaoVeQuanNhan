package vn.quankhu.baove.event;

import org.springframework.web.bind.annotation.*;
import vn.quankhu.baove.event.dto.EventBatchRequest;
import vn.quankhu.baove.event.dto.EventBatchResponse;
import vn.quankhu.baove.event.dto.HeartbeatRequest;
import vn.quankhu.baove.event.dto.HeartbeatResponse;

import java.util.List;

@RestController
@RequestMapping("/api/public")
public class PublicEventController {

    private final EventService eventService;

    public PublicEventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping("/events")
    public EventBatchResponse events(@RequestBody EventBatchRequest req) {
        return eventService.ingest(req);
    }

    @PostMapping("/heartbeat")
    public HeartbeatResponse heartbeat(@RequestBody HeartbeatRequest req) {
        return new HeartbeatResponse(true, List.of());
    }
}