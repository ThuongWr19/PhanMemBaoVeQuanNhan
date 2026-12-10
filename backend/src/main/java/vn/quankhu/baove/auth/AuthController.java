package vn.quankhu.baove.auth;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;
import vn.quankhu.baove.audit.AuditService;
import vn.quankhu.baove.auth.dto.LoginRequest;
import vn.quankhu.baove.auth.dto.LoginResponse;
import vn.quankhu.baove.auth.dto.OfficerResponse;
import vn.quankhu.baove.auth.dto.OtpVerifyRequest;
import vn.quankhu.baove.auth.dto.OtpVerifyResponse;
import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;



@RestController 
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final AuditService auditService;
    private final OfficerRepository officerRepo;
    private static final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthController(AuthService authService, OfficerRepository officerRepo, AuditService auditService){
        this.authService = authService;
        this.officerRepo = officerRepo;
        this.auditService = auditService;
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

    @PostMapping("/change-password")
    public Map<String, Object> changePassword(Authentication auth,
                                              @RequestBody Map<String, String> body) {
        String oldPwd = body.get("oldPassword");
        String newPwd = body.get("newPassword");
        if (newPwd == null || newPwd.length() < 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mật khẩu mới tối thiểu 8 ký tự");
        }
        Officer o = officerRepo.findById(Long.parseLong(auth.getName()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (!encoder.matches(oldPwd, o.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mật khẩu cũ không đúng");
        }
        o.setPasswordHash(encoder.encode(newPwd));
        o.setMustChangePassword(false);
        officerRepo.save(o);
        auditService.log(o.getId(), "CHANGE_PASSWORD", "officer", o.getId(), null);
        return Map.of("ok", true);
    }
    
    
}
