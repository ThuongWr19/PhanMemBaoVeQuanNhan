package vn.quankhu.baove.report.dto;

import java.time.Instant;
import java.util.Map;

public record QuarterlyReportDto(
        Long id,
        Long unitId,
        String unitName,
        int year,
        int quarter,
        String format,
        String fileUrl,
        Map<String, Object> stats,
        Long createdBy,
        String createdByName,
        Instant createdAt
) {}