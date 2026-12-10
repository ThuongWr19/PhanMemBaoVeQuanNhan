package vn.quankhu.baove.officer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.quankhu.baove.unit.UnitRepository;

import java.util.List;
import java.util.Optional;

@Service
public class UnitOfficerAssignmentService {

    private static final Logger log = LoggerFactory.getLogger(UnitOfficerAssignmentService.class);

    private final UnitOfficerAssignmentRepository assignmentRepo;
    private final OfficerRepository officerRepo;
    private final UnitRepository unitRepo;

    public UnitOfficerAssignmentService(
            UnitOfficerAssignmentRepository assignmentRepo,
            OfficerRepository officerRepo,
            UnitRepository unitRepo) {
        this.assignmentRepo = assignmentRepo;
        this.officerRepo = officerRepo;
        this.unitRepo = unitRepo;
    }

    /**
     * Gán (hoặc thay đổi) CB1 chính cho đơn vị.
     */
    @Transactional
    public UnitOfficerAssignment assignPrimary(Long unitId, Long officerId, Long assignedBy, String note) {
        // Validate
        if (!unitRepo.existsById(unitId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Đơn vị không tồn tại");
        }
        Officer officer = officerRepo.findById(officerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cán bộ không tồn tại"));
        if (officer.getRole() != UserRole.CB1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Chỉ được gán cán bộ có vai trò CB1");
        }
        if (!OfficerStatus.ACTIVE.equals(officer.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cán bộ đang bị khóa, không thể gán");
        }

        // Xóa assignment chính cũ (nếu có)
        int deleted = assignmentRepo.deletePrimaryByUnitId(unitId);
        if (deleted > 0) {
            log.info("[UOA] Xóa assignment cũ của unit={}", unitId);
        }

        // Tạo assignment mới
        UnitOfficerAssignment a = new UnitOfficerAssignment();
        a.setUnitId(unitId);
        a.setOfficerId(officerId);
        a.setIsPrimary(true);
        a.setNote(note);
        a.setAssignedBy(assignedBy);

        UnitOfficerAssignment saved = assignmentRepo.save(a);
        log.info("[UOA] Gán CB1 {} cho đơn vị {} (by officer={})",
                officerId, unitId, assignedBy);
        return saved;
    }

    /**
     * Tìm CB1 chính của đơn vị.
     */
    public Optional<Officer> findPrimaryCb1(Long unitId) {
        Optional<UnitOfficerAssignment> assignmentOpt = assignmentRepo.findByUnitIdAndIsPrimaryTrue(unitId);
        
        if (assignmentOpt.isPresent()) {
            return officerRepo.findById(assignmentOpt.get().getOfficerId());
        }
        
        // Fallback: Nếu chưa có mapping, tìm CB1 có ID nhỏ nhất trong đơn vị
        return officerRepo.findFirstByRoleAndUnitIdOrderByIdAsc(UserRole.CB1, unitId);
    }

    /**
     * Liệt kê tất cả assignment của đơn vị
     */
    public List<UnitOfficerAssignment> listByUnit(Long unitId) {  // ← THÊM METHOD NÀY
        return assignmentRepo.findByUnitIdOrderByIsPrimaryDesc(unitId);
    }

    /**
     * Liệt kê tất cả assignment trong hệ thống
     */
    public List<UnitOfficerAssignment> listAll() {  // ← THÊM METHOD NÀY
        return assignmentRepo.findAll();
    }

    /**
     * Xóa assignment
     */
    @Transactional
    public void delete(Long id) {  // ← THÊM METHOD NÀY
        if (!assignmentRepo.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment không tồn tại");
        }
        assignmentRepo.deleteById(id);
    }
}