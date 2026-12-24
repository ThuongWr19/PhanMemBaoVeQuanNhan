package vn.quankhu.baove.coverage;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import vn.quankhu.baove.common.OfficerUnitAccessService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cb1")
public class CoverageController {

    private final CoverageService service;
    private final OfficerUnitAccessService unitAccess;

    public CoverageController(CoverageService service, OfficerUnitAccessService unitAccess) {
        this.service = service;
        this.unitAccess = unitAccess;
    }

    @GetMapping("/coverage")
    public Map<String, List<?>> coverage(@RequestParam(value = "unitId", required = false) Long unitId,
                                         Authentication auth) {
        OfficerUnitAccessService.UnitAccess access =
                unitAccess.resolve(Long.parseLong(auth.getName()));
        unitAccess.requireUnitAllowed(access, unitId);
        return service.getCoverage(unitId, access.allAccess(), access.allowedUnitIds());
    }

    @GetMapping("/coverage/summary")
    public CoverageSummary summary(@RequestParam(value = "unitId", required = false) Long unitId,
                                   Authentication auth) {
        Long officerId = Long.parseLong(auth.getName());
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);
        unitAccess.requireUnitAllowed(access, unitId);
        return service.getSummary(officerId, unitId, access.allAccess(), access.allowedUnitIds());
    }
}
