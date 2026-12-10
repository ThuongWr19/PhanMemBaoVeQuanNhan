package vn.quankhu.baove.roster;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import vn.quankhu.baove.roster.dto.RosterImportSummary;
import vn.quankhu.baove.roster.dto.RosterPreviewResponse;

import java.util.List;

@RestController
@RequestMapping("/api/cb2/roster/imports")
public class RosterController {

    private final RosterImportService service;

    public RosterController(RosterImportService service) {
        this.service = service;
    }

    @PostMapping
    public RosterPreviewResponse upload(@RequestParam("file") MultipartFile file,
                                        Authentication auth) {
        return service.upload(Long.parseLong(auth.getName()), file);
    }

    @PostMapping("/{id}/confirm")
    public RosterPreviewResponse confirm(@PathVariable("id") Long id, Authentication auth) {
        return service.confirm(Long.parseLong(auth.getName()), id);
    }

    @GetMapping("/{id}")
    public RosterPreviewResponse detail(@PathVariable("id") Long id, Authentication auth) {
        return service.detail(Long.parseLong(auth.getName()), id);
    }

    @GetMapping
    public List<RosterImportSummary> list(Authentication auth) {
        return service.list(Long.parseLong(auth.getName()));
    }
}