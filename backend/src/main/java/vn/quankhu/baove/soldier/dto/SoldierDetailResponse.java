package vn.quankhu.baove.soldier.dto;

import java.time.Instant;
import java.time.LocalDate;

public record SoldierDetailResponse(
        Long id,
        String fullName,
        String serviceNumber,
        LocalDate birthDate,
        String rank,
        String position,
        Long unitId,
        String unitName,
        String phone,
        boolean active,

        DeviceInfo device,
        RegistrationInfo registration,
        ProtectionInfo protection,
        ViolationSummary summary
) {

    public record DeviceInfo(
            Long id,
            String platform,
            String brand,
            String model,
            String androidVersion,
            String androidId,
            String imei,
            String machineCode,
            String appVersion,
            Integer blocklistVersion,
            Instant lastSeenAt,
            boolean active
    ) {}

    public record RegistrationInfo(
            Long id,
            String status,
            boolean rosterMatch,
            String photoUrl,
            Instant createdAt
    ) {}

    public record ProtectionInfo(
            String vpnStatus,
            String adminStatus,
            Instant lastHeartbeatAt,
            boolean online
    ) {}

    public record ViolationSummary(
            long redCount,
            long yellowCount,
            long recordCount,
            Instant lastViolationAt
    ) {}
}