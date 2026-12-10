package vn.quankhu.baove.roster.dto;

import java.time.Instant;

public record RosterImportSummary(
        Long id,
        String fileName,
        String status,
        int totalRecords,
        int errorCount,
        int newCount,
        int removedCount,
        int changedUnitCount,
        Instant importedAt
) {}