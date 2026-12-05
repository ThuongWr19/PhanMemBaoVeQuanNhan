package vn.quankhu.baove.registration.dto;

import java.time.Instant;

public record RegistrationListItem(
        Long id,
        String soldierName,
        String serviceNumber,
        String unitName,
        String deviceModel,
        String status,
        boolean rosterMatch,
        Instant createdAt,
        String photoUrl
) {}