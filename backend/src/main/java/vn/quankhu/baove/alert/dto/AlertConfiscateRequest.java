package vn.quankhu.baove.alert.dto;

public record AlertConfiscateRequest(
        String confiscatedAt,
        String handlingForm,
        String note
) {}