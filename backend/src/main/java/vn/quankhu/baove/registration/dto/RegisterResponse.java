package vn.quankhu.baove.registration.dto;

public record RegisterResponse(
        Long registrationId,
        String status,
        boolean rosterMatch,
        String machineCode,
        String qrSignature,
        String photoUrl,
        String message
) {}