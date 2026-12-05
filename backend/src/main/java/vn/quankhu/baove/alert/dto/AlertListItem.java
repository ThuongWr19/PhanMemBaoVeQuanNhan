package vn.quankhu.baove.alert.dto;

import java.time.Instant;

public record AlertListItem(
        Long id,
        String eventType,
        String severity,
        String domain,
        String soldierName,
        String serviceNumber,
        String unitName,
        String deviceModel,
        Instant occurredAt,
        String status
) {}