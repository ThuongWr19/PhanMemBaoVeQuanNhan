package vn.quankhu.baove.auth.dto;

public record OtpVerifyRequest(String sessionToken, String otp) {
    
}
