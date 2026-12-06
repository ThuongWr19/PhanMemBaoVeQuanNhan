package vn.quankhu.baove.app.api.dto;

public class LoginResponse {
    public String sessionToken;
    public boolean otpRequired;
    public int otpExpiresInSeconds;
    public String devOtpCode;
}