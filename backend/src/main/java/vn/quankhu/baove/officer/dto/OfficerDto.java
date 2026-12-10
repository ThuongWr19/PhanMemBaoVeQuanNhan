package vn.quankhu.baove.officer.dto;

public record OfficerDto(
        Long id,
        String username,
        String fullName,
        String role,
        Long unitId,
        String unitName,
        String status,
        boolean otpEnabled,
        boolean mustChangePassword
) {}