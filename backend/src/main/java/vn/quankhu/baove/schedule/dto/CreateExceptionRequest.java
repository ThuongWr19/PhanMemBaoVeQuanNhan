package vn.quankhu.baove.schedule.dto;

public record CreateExceptionRequest(
        Long unitId,      // null = toàn hệ thống (chỉ QT)
        String kind,      // EXTRA | SUSPENSION
        String startAt,   // ISO-8601
        String endAt,     // ISO-8601
        String reason
) {}