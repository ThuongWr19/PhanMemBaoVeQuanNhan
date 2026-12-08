package vn.quankhu.baove.coverage;

import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cb1") // Đổi từ /api thành /api/cb1 để khớp với phân quyền
public class CoverageController {

    private final CoverageService service;

    public CoverageController(CoverageService service) {
        this.service = service;
    }

    @GetMapping("/coverage")
    public Map<String, List<?>> coverage(
            @RequestParam(value = "unitId", required = false) Long unitId) {
        return service.getCoverage(unitId);
    }
}