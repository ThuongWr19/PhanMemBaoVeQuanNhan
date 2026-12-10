package vn.quankhu.baove.removal;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.quankhu.baove.removal.dto.RejectRemovalRequest;
import vn.quankhu.baove.removal.dto.RemovalListItem;
import java.util.List;

@RestController
@RequestMapping("/api/cb2/removal-requests")
public class RemovalApproveController {

    private final RemovalService service;

    public RemovalApproveController(RemovalService service) {
        this.service = service;
    }

    @GetMapping
    public List<RemovalListItem> list(Authentication auth,
                                      @RequestParam(value = "status", required = false) String status) {
        return service.list(Long.parseLong(auth.getName()), status);
    }

    @PostMapping("/{id}/approve")
    public RemovalListItem approve(@PathVariable("id") Long id, Authentication auth) {
        return service.approve(Long.parseLong(auth.getName()), id);
    }

    @PostMapping("/{id}/reject")
    public RemovalListItem reject(@PathVariable("id") Long id,
                                  @RequestBody(required = false) RejectRemovalRequest body,
                                  Authentication auth) {
        return service.reject(Long.parseLong(auth.getName()), id, body == null ? null : body.reason());
    }
}