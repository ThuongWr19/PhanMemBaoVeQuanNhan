package vn.quankhu.baove.registration;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.quankhu.baove.registration.dto.RegisterRequest;
import vn.quankhu.baove.registration.dto.RegisterResponse;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@RestController 
@RequestMapping("/api/public/registrations")
public class PublicRegistrationController {
    private final RegistrationService service;

    public PublicRegistrationController(RegistrationService service){
        this.service = service;
    }

    @PostMapping
    public RegisterResponse register(@RequestBody RegisterRequest req) {
        return service.register(req);
    }

    @GetMapping("/status/{machineCode}")
    public RegisterResponse status(@PathVariable("machineCode") String machineCode) {
        return service.checkStatus(machineCode);
    }
    
    
}
