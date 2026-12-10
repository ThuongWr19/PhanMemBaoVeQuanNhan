package vn.quankhu.baove.removal.dto;

import java.time.Instant;

public record RemovalListItem(
        Long id,
        Long soldierId,
        Long deviceId,
        String soldierName,
        String serviceNumber,
        String unitName,
        String machineCode,
        String deviceModel,
        String reason,
        String status,
        String note,
        String requestedByName,
        String approvedByName,
        String rejectedReason,
        Instant createdAt,
        Instant decidedAt,
        Instant appliedAt,
        Instant completedAt
) {}