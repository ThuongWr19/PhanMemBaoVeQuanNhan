package vn.quankhu.baove.app.api.dto;

public class OtpVerifyRequest {
    public String sessionToken;
    public String otp;
    public OtpVerifyRequest(String s, String o) { this.sessionToken = s; this.otp = o; }
}