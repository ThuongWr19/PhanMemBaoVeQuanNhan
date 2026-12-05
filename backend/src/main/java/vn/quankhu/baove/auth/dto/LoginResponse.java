package vn.quankhu.baove.auth.dto;

public record LoginResponse(String sessionToken, boolean otpRequired, int otpExpiresInSeconds, String devOtpCode) {
}
