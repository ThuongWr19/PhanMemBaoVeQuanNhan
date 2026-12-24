package vn.quankhu.baove.fieldcheck;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.quankhu.baove.fieldcheck.dto.FieldCheckDto;
import vn.quankhu.baove.fieldcheck.dto.FieldCheckRequest;

import java.util.List;

@RestController
@RequestMapping("/api/cb1/field-checks")
public class FieldCheckController {
    private final FieldCheckService service;

    public FieldCheckController(FieldCheckService service) {
        this.service = service;
    }

    @PostMapping
    public FieldCheckDto record(@RequestBody FieldCheckRequest req, Authentication auth) {
        return service.record(Long.parseLong(auth.getName()), req);
    }

    @GetMapping("/latest")
    public FieldCheckDto latest(@RequestParam("machineCode") String machineCode, Authentication auth) {
        return service.latest(Long.parseLong(auth.getName()), machineCode);
    }

    @GetMapping
    public List<FieldCheckDto> history(@RequestParam("machineCode") String machineCode, Authentication auth) {
        return service.history(Long.parseLong(auth.getName()), machineCode);
    }
}