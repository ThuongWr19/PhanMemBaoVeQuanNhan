package vn.quankhu.baove.auth;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import vn.quankhu.baove.auth.dto.LoginRequest;
import vn.quankhu.baove.auth.dto.LoginResponse;
import vn.quankhu.baove.auth.dto.OfficerResponse;
import vn.quankhu.baove.auth.dto.OtpVerifyRequest;
import vn.quankhu.baove.auth.dto.OtpVerifyResponse;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;



@RestController 
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService){
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest req, HttpServletRequest http) {
        String ua = http.getHeader("User-Agent");
        String ip = http.getRemoteAddr();
        return ResponseEntity.ok(authService.login(req,ua,ip));
    }
    
    @PostMapping("/otp")
    public ResponseEntity<OtpVerifyResponse> verifyOtp(@RequestBody OtpVerifyRequest req) {
        return ResponseEntity.ok(authService.verifyOtp(req));
    }

    @GetMapping("/me")
    public ResponseEntity<OfficerResponse> me(Authentication auth) {
        Long officerId = Long.parseLong(auth.getName());
        return ResponseEntity.ok(authService.me(officerId));
    }
    
    
}
