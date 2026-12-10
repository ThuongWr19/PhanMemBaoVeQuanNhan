package vn.quankhu.baove.registration;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.quankhu.baove.registration.dto.ApproveRejectRequest;
import vn.quankhu.baove.registration.dto.RegistrationListItem;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;



@RestController 
@RequestMapping("/api/cb1/registrations")
public class OfficerRegistrationController {
    private final RegistrationService service;

    public OfficerRegistrationController(RegistrationService service){
        this.service = service;
    }

    @GetMapping
    public List<RegistrationListItem> list(Authentication auth, @RequestParam(required = false) String status) {
        Long officerId = Long.parseLong(auth.getName());
        return service.listForOfficer(officerId, status);
    }

    @PostMapping("/{id}/approve")
    public RegistrationListItem approve(@PathVariable("id") Long id, Authentication auth) {
        Long officerId = Long.parseLong(auth.getName());
        return service.approve(id, officerId);
    }

    @PostMapping("/{id}/reject")
    public RegistrationListItem reject(@PathVariable("id") Long id, @RequestBody(required = false) ApproveRejectRequest body, Authentication auth) {
        Long officerId = Long.parseLong(auth.getName());
        String reason = body != null ? body.reason() : null;
        return service.reject(id, officerId, reason);
    }
    
    @GetMapping("/{id}")
    public RegistrationListItem detail(@PathVariable("id") Long id, Authentication auth) {
        Long officerId = Long.parseLong(auth.getName());
        return service.getById(officerId, id);
    }
    
}
