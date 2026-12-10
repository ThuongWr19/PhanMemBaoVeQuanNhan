package vn.quankhu.baove.report.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record WeekendSummaryDto(
        Long id,
        Long unitId,
        String unitName,
        Instant periodStart,
        Instant periodEnd,
        Long soldierCount,
        Long deviceCount,
        Long eventCount,
        Long redAlertCount,
        Long yellowAlertCount,
        Long resolvedCount,
        List<Map<String, Object>> topDomains,
        Instant createdAt
) {}