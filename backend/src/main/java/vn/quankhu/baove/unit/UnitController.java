package vn.quankhu.baove.unit;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
@RestController 
@RequestMapping("/api/public/units")
public class UnitController {
    private final UnitRepository repo;

    public UnitController(UnitRepository repo){
        this.repo = repo;
    }

    @GetMapping
    public List<UnitDto> List() {
        return repo.findByActiveTrueOrderByPathAsc().stream().map(u -> new UnitDto(u.getId(), u.getCode(), u.getName(), u.getLevel().name(), u.getParentId())).toList();
    }
    
}
