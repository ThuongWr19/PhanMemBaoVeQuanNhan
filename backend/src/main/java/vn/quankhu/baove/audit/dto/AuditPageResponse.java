package vn.quankhu.baove.audit.dto;

import java.util.List;

public record AuditPageResponse(
        List<AuditLogItem> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {}