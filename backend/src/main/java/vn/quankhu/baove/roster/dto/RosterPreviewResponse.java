package vn.quankhu.baove.roster.dto;

import java.util.List;

public record RosterPreviewResponse(
        Long importId,
        String fileName,
        String status,
        int totalRows,
        int errorRows,
        int newCount,
        int removedCount,
        int unitChangedCount,
        List<RosterRowDto> rows
) {}