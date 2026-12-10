package vn.quankhu.baove.violation;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.violation.dto.ViolationListItem;
import vn.quankhu.baove.violation.dto.ViolationPageResponse;

import java.time.Instant;

@RestController
@RequestMapping("/api/cb1/violations")
public class ViolationController {

    private final ViolationQueryRepository repository;
    private final OfficerUnitAccessService unitAccess;

    public ViolationController(ViolationQueryRepository repository,
                               OfficerUnitAccessService unitAccess) {
        this.repository = repository;
        this.unitAccess = unitAccess;
    }

    @GetMapping
    public ViolationPageResponse list(
            Authentication auth,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long unitId,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String alertStatus,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) Long soldierId
    ) {
        Long officerId = Long.parseLong(auth.getName());
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);
        unitAccess.requireUnitAllowed(access, unitId);

        return repository.search(
                unitId,
                access.allAccess(),
                access.allowedUnitIds(),
                severity,
                eventType,
                alertStatus,
                keyword,
                from,
                to,
                soldierId,
                page,
                size
        );
    }

    @GetMapping("/{eventId}")
    public ViolationListItem detail(
            @PathVariable("eventId") Long eventId,
            Authentication auth
    ) {
        Long officerId = Long.parseLong(auth.getName());
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);

        ViolationListItem item = repository.findByEventId(
                eventId,
                access.allAccess(),
                access.allowedUnitIds()
        );

        if (item == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Không tìm thấy vi phạm hoặc không có quyền xem"
            );
        }

        return item;
    }
}