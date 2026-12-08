package vn.quankhu.baove.common;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.officer.UserRole;
import vn.quankhu.baove.unit.Unit;
import vn.quankhu.baove.unit.UnitRepository;

import java.util.HashSet;
import java.util.Set;

@Service
public class OfficerUnitAccessService {

    public record UnitAccess(
            boolean allAccess,
            Set<Long> allowedUnitIds
    ) {}

    private final OfficerRepository officerRepo;
    private final UnitRepository unitRepo;

    public OfficerUnitAccessService(OfficerRepository officerRepo,
                                    UnitRepository unitRepo) {
        this.officerRepo = officerRepo;
        this.unitRepo = unitRepo;
    }

    public UnitAccess resolve(Long officerId) {
        Officer officer = officerRepo.findById(officerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Officer không tồn tại"
                ));

        // QT xem toàn bộ
        if (officer.getRole() == UserRole.QT || officer.getUnitId() == null) {
            return new UnitAccess(true, Set.of());
        }

        Unit baseUnit = unitRepo.findById(officer.getUnitId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Đơn vị của officer không tồn tại"
                ));

        String prefix = baseUnit.getPath();

        Set<Long> allowed = new HashSet<>();

        for (Unit u : unitRepo.findByActiveTrueOrderByPathAsc()) {
            if (u.getPath() == null) continue;

            if (u.getPath().equals(prefix) || u.getPath().startsWith(prefix + ".")) {
                allowed.add(u.getId());
            }
        }

        return new UnitAccess(false, allowed);
    }

    public void requireUnitAllowed(UnitAccess access, Long unitId) {
        if (unitId == null) return;

        if (access.allAccess()) return;

        if (!access.allowedUnitIds().contains(unitId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Không có quyền xem đơn vị này"
            );
        }
    }
}