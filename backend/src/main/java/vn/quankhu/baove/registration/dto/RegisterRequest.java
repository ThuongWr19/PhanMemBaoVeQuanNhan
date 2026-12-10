package vn.quankhu.baove.registration.dto;

public record RegisterRequest(
        // Soldier (A-02)
        String fullName,
        String serviceNumber,
        String birthDate,        // ISO "yyyy-MM-dd"
        String rank,
        String position,
        Long unitId,
        String phone,
        // Device (A-03)
        String deviceBrand,
        String deviceModel,
        String androidVersion,
        String androidId,
        String imei,
        String appVersion,
        // Photo optional: data URL hoặc base64 thuần
        String photoBase64,
        String rulesVersion
) {}