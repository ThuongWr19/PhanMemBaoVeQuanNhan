package vn.quankhu.baove.removal;

import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/public/commands")
public class DeviceCommandAckController {

    private final RemovalService service;

    public DeviceCommandAckController(RemovalService service) {
        this.service = service;
    }

    @PostMapping("/ack")
    public Map<String, Object> ack(@RequestBody Map<String, String> body) {
        String type = body.getOrDefault("type", "RELEASE");
        if (!"RELEASE".equalsIgnoreCase(type)) {
            return Map.of("ok", true);
        }
        boolean applied = service.ackRelease(body.get("machineCode"), body.get("qrSignature"));
        return Map.of("ok", true, "releaseApplied", applied);
    }
}