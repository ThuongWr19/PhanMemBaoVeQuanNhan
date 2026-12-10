package vn.quankhu.baove.schedule;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.quankhu.baove.schedule.dto.CreateExceptionRequest;
import vn.quankhu.baove.schedule.dto.ScheduleDto;

import java.util.List;

@RestController
@RequestMapping("/api/cb2/schedules")
public class ScheduleController {
    private final WeekendScheduleService service;

    public ScheduleController(WeekendScheduleService service) {
        this.service = service;
    }

    @GetMapping
    public List<ScheduleDto> list(Authentication auth,
                                  @RequestParam(value = "unitId", required = false) Long unitId) {
        return service.listForOfficer(Long.parseLong(auth.getName()), unitId);
    }

    @PostMapping("/exceptions")
    public ScheduleDto create(@RequestBody CreateExceptionRequest req, Authentication auth) {
        return service.createException(Long.parseLong(auth.getName()), req);
    }

    @PostMapping("/{id}/deactivate")
    public ScheduleDto deactivate(@PathVariable("id") Long id, Authentication auth) {
        return service.deactivate(Long.parseLong(auth.getName()), id);
    }
}