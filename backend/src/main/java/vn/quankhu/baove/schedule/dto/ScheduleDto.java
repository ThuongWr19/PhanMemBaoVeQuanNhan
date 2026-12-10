package vn.quankhu.baove.schedule.dto;

import java.time.Instant;

public record ScheduleDto(
        Long id,
        Long unitId,
        String unitName,
        String kind,
        Instant startAt,
        Instant endAt,
        String reason,
        boolean active,
        String createdByName
) {}