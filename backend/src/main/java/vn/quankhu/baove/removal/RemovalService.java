package vn.quankhu.baove.removal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import vn.quankhu.baove.audit.AuditService;
import vn.quankhu.baove.command.CommandQueue;
import vn.quankhu.baove.common.DeviceAuthService;
import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.removal.dto.CreateRemovalRequest;
import vn.quankhu.baove.removal.dto.RemovalListItem;
import vn.quankhu.baove.soldier.Soldier;
import vn.quankhu.baove.soldier.SoldierRepository;
import vn.quankhu.baove.unit.Unit;
import vn.quankhu.baove.unit.UnitRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class RemovalService {

    private static final Logger log = LoggerFactory.getLogger(RemovalService.class);

    private final RemovalRequestRepository repo;
    private final DeviceRepository deviceRepo;
    private final SoldierRepository soldierRepo;
    private final UnitRepository unitRepo;
    private final OfficerRepository officerRepo;
    private final OfficerUnitAccessService unitAccess;
    private final CommandQueue commandQueue;
    private final DeviceAuthService deviceAuth;
    private final AuditService auditService;

    public RemovalService(RemovalRequestRepository repo,
                          DeviceRepository deviceRepo,
                          SoldierRepository soldierRepo,
                          UnitRepository unitRepo,
                          OfficerRepository officerRepo,
                          OfficerUnitAccessService unitAccess,
                          CommandQueue commandQueue,
                          DeviceAuthService deviceAuth,
                          AuditService auditService) {
        this.repo = repo;
        this.deviceRepo = deviceRepo;
        this.soldierRepo = soldierRepo;
        this.unitRepo = unitRepo;
        this.officerRepo = officerRepo;
        this.unitAccess = unitAccess;
        this.commandQueue = commandQueue;
        this.deviceAuth = deviceAuth;
        this.auditService = auditService;
    }

    // ==================== CB1: đề nghị ====================

    @Transactional
    public RemovalListItem create(Long officerId, CreateRemovalRequest req) {
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);

        if (req == null || req.machineCode() == null || req.machineCode().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu mã máy");
        }

        Device device = deviceRepo.findByMachineCode(req.machineCode().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Mã máy không tồn tại"));

        Soldier soldier = soldierRepo.findById(device.getSoldierId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quân nhân không tồn tại"));

        if (!access.allAccess() && !access.allowedUnitIds().contains(soldier.getUnitId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Không có quyền với quân nhân này");
        }

        if (repo.existsByDeviceIdAndStatus(device.getId(), RemovalStatus.PENDING)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Máy này đã có đề nghị đang chờ duyệt");
        }
        if (repo.existsByDeviceIdAndStatus(device.getId(), RemovalStatus.APPROVED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Máy này đã được phê duyệt gỡ");
        }

        RemovalReason reason;
        try {
            reason = RemovalReason.valueOf(String.valueOf(req.reason()).trim().toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lý do không hợp lệ: " + req.reason());
        }

        RemovalRequest r = new RemovalRequest();
        r.soldierId = soldier.getId();
        r.deviceId = device.getId();
        r.reason = reason;
        r.note = req.note();
        r.status = RemovalStatus.PENDING;
        r.requestedBy = officerId;
        r = repo.save(r);

        log.info("[REMOVAL CREATE] id={} device={} by={}", r.id, device.getMachineCode(), officerId);
        return toItem(r);
    }

    // ==================== CB2/QT: duyệt ====================

    @Transactional
    public RemovalListItem approve(Long officerId, Long id) {
        RemovalRequest r = requirePending(id);
        unitAccess.requireUnitAllowed(unitAccess.resolve(officerId), unitOf(r));

        r.status = RemovalStatus.APPROVED;
        r.approvedBy = officerId;
        r.decidedAt = Instant.now();
        r.rejectedReason = null;
        repo.save(r);

        commandQueue.push(r.deviceId, "RELEASE", "{\"removalId\":" + r.id + "}");

        log.info("[REMOVAL APPROVE] id={} device={} by={}", r.id, r.deviceId, officerId);
        auditService.log(officerId, "REMOVAL_APPROVE", "removal_request", id, null);
        return toItem(r);
    }

    @Transactional
    public RemovalListItem reject(Long officerId, Long id, String reason) {
        RemovalRequest r = requirePending(id);
        unitAccess.requireUnitAllowed(unitAccess.resolve(officerId), unitOf(r));

        r.status = RemovalStatus.REJECTED;
        r.approvedBy = officerId;
        r.decidedAt = Instant.now();
        r.rejectedReason = (reason == null || reason.isBlank()) ? "Không có lý do cụ thể" : reason;
        repo.save(r);

        log.info("[REMOVAL REJECT] id={} by={}", id, officerId);
        auditService.log(officerId, "REMOVAL_REJECT", "removal_request", id, null);
        return toItem(r);
    }

    // ==================== CB1/QT: ghi nhận đã gỡ ====================

    @Transactional
    public RemovalListItem complete(Long officerId, Long id) {
        RemovalRequest r = repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Đề nghị không tồn tại"));

        unitAccess.requireUnitAllowed(unitAccess.resolve(officerId), unitOf(r));

        if (r.status != RemovalStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Đề nghị chưa được phê duyệt");
        }

        r.status = RemovalStatus.COMPLETED;
        r.completedAt = Instant.now();
        repo.save(r);

        deviceRepo.findById(r.deviceId).ifPresent(d -> {
            d.setActive(false);
            deviceRepo.save(d);
        });

        log.info("[REMOVAL COMPLETE] id={} by={}", id, officerId);
        auditService.log(officerId, "REMOVAL_COMPLETE", "removal_request", id, null);
        return toItem(r);
    }

    // ==================== App: ack lệnh RELEASE ====================

    @Transactional
    public boolean ackRelease(String machineCode, String qrSignature) {
        if (!deviceAuth.verify(machineCode, qrSignature)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Chữ ký thiết bị không hợp lệ");
        }

        Device d = deviceRepo.findByMachineCode(machineCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Máy không tồn tại"));

        return repo.findFirstByDeviceIdAndStatusOrderByIdDesc(d.getId(), RemovalStatus.APPROVED)
                .map(r -> {
                    if (r.appliedAt == null) {
                        r.appliedAt = Instant.now();
                        repo.save(r);
                        log.info("[REMOVAL APPLIED] id={} device={}", r.id, machineCode);
                    }
                    return true;
                })
                .orElse(false);
    }

    /** Dùng cho heartbeat: còn đề nghị APPROVED thì luôn kèm lệnh RELEASE (tự bù lệnh). */
    public boolean hasApprovedRemoval(Long deviceId) {
        return deviceId != null && repo.existsByDeviceIdAndStatus(deviceId, RemovalStatus.APPROVED);
    }

    // ==================== Danh sách ====================

    public List<RemovalListItem> list(Long officerId, String statusFilter) {
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);

        List<RemovalRequest> all;
        if (statusFilter == null || statusFilter.isBlank()) {
            all = repo.findTop200ByOrderByIdDesc();
        } else {
            RemovalStatus st;
            try {
                st = RemovalStatus.valueOf(statusFilter.trim().toUpperCase(Locale.ROOT));
            } catch (Exception e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Trạng thái không hợp lệ");
            }
            all = repo.findTop200ByStatusOrderByIdDesc(st);
        }

        List<RemovalListItem> out = new ArrayList<>();
        for (RemovalRequest r : all) {
            Long unitId = unitOf(r);
            if (!access.allAccess() && (unitId == null || !access.allowedUnitIds().contains(unitId))) continue;
            out.add(toItem(r));
        }
        return out;
    }

    // ==================== helpers ====================

    private RemovalRequest requirePending(Long id) {
        RemovalRequest r = repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Đề nghị không tồn tại"));
        if (r.status != RemovalStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Đề nghị đã xử lý: " + r.status);
        }
        return r;
    }

    private Long unitOf(RemovalRequest r) {
        return soldierRepo.findById(r.soldierId).map(s -> s.getUnitId()).orElse(null);
    }

    private RemovalListItem toItem(RemovalRequest r) {
        Soldier s = soldierRepo.findById(r.soldierId).orElse(null);
        Device d = deviceRepo.findById(r.deviceId).orElse(null);
        Unit u = (s != null && s.getUnitId() != null) ? unitRepo.findById(s.getUnitId()).orElse(null) : null;

        return new RemovalListItem(
                r.id, r.soldierId, r.deviceId,
                s != null ? s.getFullName() : null,
                s != null ? s.getServiceNumber() : null,
                u != null ? u.getName() : null,
                d != null ? d.getMachineCode() : null,
                d != null ? ((d.getBrand() == null ? "" : d.getBrand()) + " "
                        + (d.getModel() == null ? "" : d.getModel())).trim() : null,
                r.reason.name(), r.status.name(), r.note,
                officerName(r.requestedBy), officerName(r.approvedBy), r.rejectedReason,
                r.createdAt, r.decidedAt, r.appliedAt, r.completedAt
        );
    }

    private String officerName(Long id) {
        if (id == null) return null;
        return officerRepo.findById(id).map(Officer::getFullName).orElse(null);
    }

    public RemovalListItem getById(Long officerId, Long id) {
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);
        RemovalRequest r = repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Đề nghị không tồn tại"));
        Long unitId = unitOf(r);
        if (!access.allAccess() && (unitId == null || !access.allowedUnitIds().contains(unitId))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Không có quyền xem đề nghị này");
        }
        return toItem(r);
    }
}