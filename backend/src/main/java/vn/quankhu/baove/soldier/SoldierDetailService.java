package vn.quankhu.baove.soldier;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import vn.quankhu.baove.alert.AlertStatus;
import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.heartbeat.Heartbeat;
import vn.quankhu.baove.heartbeat.HeartbeatRepository;
import vn.quankhu.baove.registration.Registration;
import vn.quankhu.baove.registration.RegistrationRepository;
import vn.quankhu.baove.soldier.dto.SoldierDetailResponse;
import vn.quankhu.baove.unit.Unit;
import vn.quankhu.baove.unit.UnitRepository;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

@Service
public class SoldierDetailService {

    private final SoldierRepository soldierRepo;
    private final UnitRepository unitRepo;
    private final DeviceRepository deviceRepo;
    private final RegistrationRepository registrationRepo;
    private final HeartbeatRepository heartbeatRepo;
    private final OfficerUnitAccessService unitAccess;
    private final JdbcTemplate jdbc;

    public SoldierDetailService(
            SoldierRepository soldierRepo,
            UnitRepository unitRepo,
            DeviceRepository deviceRepo,
            RegistrationRepository registrationRepo,
            HeartbeatRepository heartbeatRepo,
            OfficerUnitAccessService unitAccess,
            JdbcTemplate jdbc
    ) {
        this.soldierRepo = soldierRepo;
        this.unitRepo = unitRepo;
        this.deviceRepo = deviceRepo;
        this.registrationRepo = registrationRepo;
        this.heartbeatRepo = heartbeatRepo;
        this.unitAccess = unitAccess;
        this.jdbc = jdbc;
    }

    public SoldierDetailResponse getDetail(Long officerId, Long soldierId) {
        OfficerUnitAccessService.UnitAccess access = unitAccess.resolve(officerId);

        Soldier soldier = soldierRepo.findById(soldierId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Không tìm thấy quân nhân"
                ));

        if (!access.allAccess() && !access.allowedUnitIds().contains(soldier.getUnitId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Không có quyền xem quân nhân này"
            );
        }

        Unit unit = soldier.getUnitId() != null
                ? unitRepo.findById(soldier.getUnitId()).orElse(null)
                : null;

        Device device = deviceRepo.findFirstBySoldierIdOrderByIdDesc(soldierId).orElse(null);

        Registration registration =
                registrationRepo.findFirstBySoldierIdOrderByIdDesc(soldierId).orElse(null);

        Heartbeat heartbeat = device != null
                ? heartbeatRepo.findFirstByDeviceIdOrderByIdDesc(device.getId()).orElse(null)
                : null;

        SoldierDetailResponse.DeviceInfo deviceInfo = device == null ? null :
                new SoldierDetailResponse.DeviceInfo(
                        device.getId(),
                        device.getPlatform() != null ? device.getPlatform().name() : null,
                        device.getBrand(),
                        device.getModel(),
                        device.getAndroidVersion(),
                        device.getAndroidId(),
                        device.getImei(),
                        device.getMachineCode(),
                        device.getAppVersion(),
                        null,
                        device.getLastSeenAt(),
                        device.isActive()
                );

        SoldierDetailResponse.RegistrationInfo registrationInfo = registration == null ? null :
                new SoldierDetailResponse.RegistrationInfo(
                        registration.getId(),
                        registration.getStatus() != null ? registration.getStatus().name() : null,
                        registration.isRosterMatch(),
                        registration.getPhotoUrl(),
                        registration.getCreatedAt()
                );

        boolean online = false;

        if (device != null && device.getLastSeenAt() != null) {
            online = Duration.between(device.getLastSeenAt(), Instant.now()).toMinutes() <= 15;
        }

        SoldierDetailResponse.ProtectionInfo protectionInfo =
                new SoldierDetailResponse.ProtectionInfo(
                        heartbeat != null ? heartbeat.getVpnStatus() : null,
                        heartbeat != null ? heartbeat.getAdminStatus() : null,
                        heartbeat != null ? heartbeat.getReceivedAt() : null,
                        online
                );

        long red = countBySeverity(soldierId, "RED");
        long yellow = countBySeverity(soldierId, "YELLOW");
        long record = countBySeverity(soldierId, "RECORD");
        Instant lastViolationAt = getLastViolationAt(soldierId);

        SoldierDetailResponse.ViolationSummary summary =
                new SoldierDetailResponse.ViolationSummary(
                        red,
                        yellow,
                        record,
                        lastViolationAt
                );

        return new SoldierDetailResponse(
                soldier.getId(),
                soldier.getFullName(),
                soldier.getServiceNumber(),
                soldier.getBirthDate(),
                soldier.getRank(),
                soldier.getPosition(),
                soldier.getUnitId(),
                unit != null ? unit.getName() : null,
                soldier.getPhone(),
                soldier.isActive(),
                deviceInfo,
                registrationInfo,
                protectionInfo,
                summary
        );
    }

    private long countBySeverity(Long soldierId, String severity) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM events WHERE soldier_id = ? AND severity::text = ?",
                Long.class,
                soldierId,
                severity
        );

        return count == null ? 0L : count;
    }

    private Instant getLastViolationAt(Long soldierId) {
        return jdbc.query(
                "SELECT MAX(occurred_at) FROM events WHERE soldier_id = ?",
                rs -> {
                    if (rs.next()) {
                        Timestamp ts = rs.getTimestamp(1);
                        return ts != null ? ts.toInstant() : null;
                    }
                    return null;
                },
                soldierId
        );
    }
}