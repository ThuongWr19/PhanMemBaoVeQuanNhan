package vn.quankhu.baove.fieldcheck.dto;

import java.time.Instant;

public record FieldCheckDto(
        Long id,
        Long deviceId,
        String machineCode,
        String soldierName,
        String unitName,
        String result,
        String note,
        String officerName,
        Instant checkedAt
) {}