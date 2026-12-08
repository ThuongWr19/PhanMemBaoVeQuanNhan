package vn.quankhu.baove.soldier;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.soldier.dto.SoldierDetailResponse;
import vn.quankhu.baove.violation.ViolationQueryRepository;
import vn.quankhu.baove.violation.dto.ViolationPageResponse;

@RestController
@RequestMapping("/api/cb1/soldiers/{id}")
public class SoldierViewController {

    private final SoldierDetailService soldierDetailService;
    private final ViolationQueryRepository violationRepo;
    private final OfficerUnitAccessService unitAccess;

    public SoldierViewController(
            SoldierDetailService soldierDetailService,
            ViolationQueryRepository violationRepo,
            OfficerUnitAccessService unitAccess
    ) {
        this.soldierDetailService = soldierDetailService;
        this.violationRepo = violationRepo;
        this.unitAccess = unitAccess;
    }

    @GetMapping
    public SoldierDetailResponse detail(
            @PathVariable("id") Long id,
            Authentication auth
    ) {
        Long officerId = Long.parseLong(auth.getName());
        return soldierDetailService.getDetail(officerId, id);
    }

    @GetMapping("/violations")
    public ViolationPageResponse soldierViolations(
            @PathVariable("id") Long id,
            Authentication auth,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String alertStatus
    ) {
        Long officerId = Long.parseLong(auth.getName());

        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);

        return violationRepo.search(
                null,
                access.allAccess(),
                access.allowedUnitIds(),
                severity,
                eventType,
                alertStatus,
                null,
                null,
                null,
                id,
                page,
                size
        );
    }
}