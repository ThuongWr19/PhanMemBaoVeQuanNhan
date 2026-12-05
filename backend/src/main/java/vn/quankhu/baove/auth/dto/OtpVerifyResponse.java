package vn.quankhu.baove.auth.dto;

public record OtpVerifyResponse(String accessToken, String tokenType, long expiresInSeconds, String role, String fullName, boolean mustChangePassword) {
    
}
