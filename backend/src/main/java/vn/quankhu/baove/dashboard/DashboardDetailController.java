package vn.quankhu.baove.dashboard;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cb1/dashboard")
public class DashboardDetailController {

    private final DashboardDetailService service;

    public DashboardDetailController(DashboardDetailService service) {
        this.service = service;
    }

    @GetMapping("/stats")
    public DashboardDetailStats stats(
            Authentication auth,
            @RequestParam(required = false) Long unitId
    ) {
        Long officerId = Long.parseLong(auth.getName());
        return service.getStats(officerId, unitId);
    }
}