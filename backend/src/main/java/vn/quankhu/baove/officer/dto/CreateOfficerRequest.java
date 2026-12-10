package vn.quankhu.baove.officer.dto;

public record CreateOfficerRequest(
        String username,
        String fullName,
        String role,      // CB1 | CB2 | QT
        Long unitId,      // có thể null với QT
        String tempPassword
) {}