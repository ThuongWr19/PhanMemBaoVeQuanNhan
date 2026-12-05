package vn.quankhu.baove.event.dto;

import java.time.Instant;

public record EventItem(
        String eventCode,
        String eventType,
        String severity,
        String domain,
        String category,
        Instant occurredAt,
        String detail
) {}