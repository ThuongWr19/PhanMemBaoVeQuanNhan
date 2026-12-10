package vn.quankhu.baove.alert;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.quankhu.baove.alert.dto.AlertAckRequest;
import vn.quankhu.baove.alert.dto.AlertConfiscateRequest;
import vn.quankhu.baove.alert.dto.AlertListItem;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cb1/alerts")
public class OfficerAlertController {

    private final AlertService alertService;

    public OfficerAlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public List<AlertListItem> list(Authentication auth,
                                    @RequestParam(value = "status", required = false) String status) {
        Long officerId = Long.parseLong(auth.getName());
        return alertService.listForOfficer(officerId, status);
    }

    @PostMapping("/{id}/ack")
    public void ack(@PathVariable("id") Long id,
                    @RequestBody(required = false) AlertAckRequest req,
                    Authentication auth) {
        Long officerId = Long.parseLong(auth.getName());
        alertService.ack(id, officerId, req != null ? req : new AlertAckRequest(null));
    }

    @PostMapping("/{id}/confiscate")
    public void confiscate(@PathVariable("id") Long id,
                           @RequestBody AlertConfiscateRequest req,
                           Authentication auth) {
        Long officerId = Long.parseLong(auth.getName());
        alertService.confiscate(id, officerId, req);
    }

    @PostMapping("/{id}/read")
    public Map<String, Object> read(@PathVariable("id") Long id, Authentication auth) {
        alertService.markRead(id, Long.parseLong(auth.getName()));
        return Map.of("ok", true);
    }
}