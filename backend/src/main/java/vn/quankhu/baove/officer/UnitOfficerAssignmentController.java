package vn.quankhu.baove.officer;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * API cho QT quản lý gán CB1 cố định cho đơn vị.
 * Endpoint: /api/admin/unit-assignments
 */
@RestController
@RequestMapping("/api/admin/unit-assignments")
public class UnitOfficerAssignmentController {

    private final UnitOfficerAssignmentService service;

    public UnitOfficerAssignmentController(UnitOfficerAssignmentService service) {
        this.service = service;
    }

    /** Liệt kê tất cả assignment */
    @GetMapping
    public List<Map<String, Object>> listAll() {
        return service.listAll().stream()
                .map(this::toDto)
                .toList();
    }

    /** Liệt kê assignment của 1 đơn vị */
    @GetMapping("/unit/{unitId}")
    public List<Map<String, Object>> listByUnit(@PathVariable Long unitId) {
        return service.listByUnit(unitId).stream()
                .map(this::toDto)
                .toList();
    }

    /** Gán CB1 chính cho đơn vị */
    @PostMapping
    public Map<String, Object> assign(
            @RequestBody AssignRequest req,
            Authentication auth) {
        Long assignedBy = Long.parseLong(auth.getName());
        UnitOfficerAssignment a = service.assignPrimary(
                req.unitId(), req.officerId(), assignedBy, req.note());
        return toDto(a);
    }

    /** Xóa assignment */
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    private Map<String, Object> toDto(UnitOfficerAssignment a) {
        return Map.of(
                "id", a.getId(),
                "unitId", a.getUnitId(),
                "officerId", a.getOfficerId(),
                "isPrimary", a.getIsPrimary(),
                "note", a.getNote() == null ? "" : a.getNote(),
                "assignedAt", a.getAssignedAt() == null ? null : a.getAssignedAt().toString(),
                "assignedBy", a.getAssignedBy() == null ? null : a.getAssignedBy()
        );
    }

    public record AssignRequest(Long unitId, Long officerId, String note) {}
}