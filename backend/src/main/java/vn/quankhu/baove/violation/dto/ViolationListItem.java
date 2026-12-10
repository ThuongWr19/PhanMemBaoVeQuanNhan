package vn.quankhu.baove.violation.dto;

import java.time.Instant;

public record ViolationListItem(
        // ===== EVENT =====
        Long eventId,
        String eventCode,
        String eventType,
        String severity,
        String domain,
        String category,
        String detailJson,
        Instant occurredAt,
        Instant receivedAt,

        // ===== SOLDIER =====
        Long soldierId,
        String soldierName,
        String serviceNumber,
        String soldierRank,
        String soldierPosition,
        String soldierPhone,

        // ===== UNIT =====
        Long unitId,
        String unitName,
        String unitCode,

        // ===== DEVICE =====
        Long deviceId,
        String deviceBrand,
        String deviceModel,
        String imei,
        String machineCode,

        // ===== ALERT =====
        Long alertId,
        String alertStatus,
        Instant alertCreatedAt,
        Instant alertAckedAt,
        Instant alertResolvedAt,
        Long alertAssignedTo,
        String alertAssignedToName,
        Long alertEscalatedTo,
        String alertEscalatedToName,
        Instant alertEscalatedAt,

        // ===== ALERT ACK / XỬ LÝ =====
        Long ackOfficerId,
        String ackOfficerName,
        Instant ackedAt,
        Instant confiscatedAt,
        String handlingForm,
        String handlingNote,
        boolean falsePositive
) {}