package vn.quankhu.baove.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Service
public class DeviceAuthService {

    @Value("${app.device.machine-code-secret}")
    private String secret;

    public boolean verify(String machineCode, String qrSignature) {
        if (machineCode == null || machineCode.isBlank()) return false;
        if (qrSignature == null || qrSignature.isBlank()) return false;
        return hmac(machineCode).equals(qrSignature.trim());
    }

    public String hmac(String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] sig = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(sig);
        } catch (Exception e) {
            throw new IllegalStateException("Không tạo được chữ ký thiết bị", e);
        }
    }
}