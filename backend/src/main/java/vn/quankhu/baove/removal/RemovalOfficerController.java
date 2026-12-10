package vn.quankhu.baove.removal;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import vn.quankhu.baove.removal.dto.CreateRemovalRequest;
import vn.quankhu.baove.removal.dto.RemovalListItem;

import java.util.List;

@RestController
@RequestMapping("/api/cb1/removal-requests")
public class RemovalOfficerController {

    private final RemovalService service;

    public RemovalOfficerController(RemovalService service) {
        this.service = service;
    }

    @GetMapping
    public List<RemovalListItem> list(Authentication auth,
                                      @RequestParam(value = "status", required = false) String status) {
        return service.list(Long.parseLong(auth.getName()), status);
    }

    @PostMapping
    public RemovalListItem create(@RequestBody CreateRemovalRequest body, Authentication auth) {
        return service.create(Long.parseLong(auth.getName()), body);
    }

    @PostMapping("/{id}/complete")
    public RemovalListItem complete(@PathVariable("id") Long id, Authentication auth) {
        return service.complete(Long.parseLong(auth.getName()), id);
    }

    @GetMapping("/{id}")
    public RemovalListItem detail(@PathVariable("id") Long id, Authentication auth) {
        return service.getById(Long.parseLong(auth.getName()), id);
    }
}