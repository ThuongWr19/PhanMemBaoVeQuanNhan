package vn.quankhu.baove.violation.dto;

import java.util.List;

public record ViolationPageResponse(
        List<ViolationListItem> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {}