package vn.quankhu.baove.audit.dto;

import java.time.Instant;

public record AuditLogItem(
        Long id,
        Long actorId,
        String actorName,
        String actorRole,
        String action,
        String targetType,
        Long targetId,
        String detailJson,
        String ipAddress,
        String userAgent,
        Instant createdAt,
        String prevHash
) {}