package vn.quankhu.baove.removal.dto;

public record CreateRemovalRequest(
        String machineCode,
        String reason,
        String note
) {}