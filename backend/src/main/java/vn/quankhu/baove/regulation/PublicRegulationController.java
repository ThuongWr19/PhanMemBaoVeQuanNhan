package vn.quankhu.baove.regulation;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/public/regulations")
public class PublicRegulationController {
    private final RegulationRepository repo;

    public PublicRegulationController(RegulationRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/current")
    public Map<String, Object> current() {
        Regulation r = repo.findFirstByActiveTrueOrderByEffectiveFromDesc()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chưa có quy chế"));
        return Map.of(
                "version", r.getVersion(),
                "title", r.getTitle(),
                "content", r.getContent(),
                "effectiveFrom", r.getEffectiveFrom().toString());
    }
}