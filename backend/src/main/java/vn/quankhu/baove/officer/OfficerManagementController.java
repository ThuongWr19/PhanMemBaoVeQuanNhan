package vn.quankhu.baove.officer;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.quankhu.baove.officer.dto.CreateOfficerRequest;
import vn.quankhu.baove.officer.dto.OfficerDto;
import vn.quankhu.baove.officer.dto.UpdateOfficerRequest;

import java.util.List;

@RestController
@RequestMapping("/api/admin/officers")
public class OfficerManagementController {
    private final OfficerManagementService service;

    public OfficerManagementController(OfficerManagementService service) {
        this.service = service;
    }

    @GetMapping
    public List<OfficerDto> list() { return service.list(); }

    @PostMapping
    public OfficerDto create(@RequestBody CreateOfficerRequest req) { return service.create(req); }

    @PutMapping("/{id}")
    public OfficerDto update(@PathVariable Long id, @RequestBody UpdateOfficerRequest req) {
        return service.update(id, req);
    }

    @PostMapping("/{id}/lock")
    public OfficerDto lock(@PathVariable Long id) { return service.setStatus(id, OfficerStatus.LOCKED); }

    @PostMapping("/{id}/unlock")
    public OfficerDto unlock(@PathVariable Long id) { return service.setStatus(id, OfficerStatus.ACTIVE); }

    @PostMapping("/{id}/reset-otp")
    public OfficerDto resetOtp(@PathVariable Long id) { return service.resetOtp(id); }
}