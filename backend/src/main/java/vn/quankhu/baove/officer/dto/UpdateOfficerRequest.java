package vn.quankhu.baove.officer.dto;

public record UpdateOfficerRequest(
        String fullName,
        String role,
        Long unitId
) {}