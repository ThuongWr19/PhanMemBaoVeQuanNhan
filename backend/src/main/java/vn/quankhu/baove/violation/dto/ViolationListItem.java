package vn.quankhu.baove.violation.dto;

import java.time.Instant;

public record ViolationListItem(
        Long eventId,
        String eventCode,
        String eventType,
        String severity,
        String domain,
        Instant occurredAt,
        Long soldierId,
        String soldierName,
        String serviceNumber,
        Long unitId,
        String unitName,
        Long deviceId,
        String deviceModel,
        Long alertId,
        String alertStatus
) {}