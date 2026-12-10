package vn.quankhu.baove.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.time.SystemTimeProvider;
import jakarta.transaction.Transactional;
import vn.quankhu.baove.audit.AuditService;
import vn.quankhu.baove.auth.dto.LoginRequest;
import vn.quankhu.baove.auth.dto.LoginResponse;
import vn.quankhu.baove.auth.dto.OfficerResponse;
import vn.quankhu.baove.auth.dto.OtpVerifyRequest;
import vn.quankhu.baove.auth.dto.OtpVerifyResponse;
import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.officer.OfficerSession;
import vn.quankhu.baove.officer.OfficerSessionRepository;
import vn.quankhu.baove.officer.OfficerStatus;
import vn.quankhu.baove.officer.SessionState;

@Service 
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    
    private final OfficerRepository officerRepo;
    private final OfficerSessionRepository sessionRepo;
    private final JwtService jwtService;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final AuditService auditService;

    @Value("${app.auth.expose-otp:false}")
    private boolean exposeOtp;

    @Value("${app.auth.session-ttl-minutes:10}")
    private long sessionTtlMinutes;

    public AuthService(OfficerRepository officerRepo, OfficerSessionRepository sessionRepo, JwtService jwtService, AuditService auditService){
        this.officerRepo = officerRepo;
        this.sessionRepo = sessionRepo;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    //Xác thực username, trả về session token + otp
    @Transactional
    public LoginResponse login(LoginRequest req, String userAgent, String ip){
        if(req.username() == null || req.password() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thieu username hoac password");

        Officer officer = officerRepo.findByUsername(req.username()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sai tai khoan hoac mat khau"));
        
        if(officer.getStatus() != OfficerStatus.ACTIVE)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tai khoan bi khoa");

        if(officer.getLockedUntil() != null && officer.getLockedUntil().isAfter(Instant.now()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tai khoan tam khoa, thu lai sau");

        if(!encoder.matches(req.password(), officer.getPasswordHash())){
            officer.setFailedLoginCount(officer.getFailedLoginCount() + 1);
            if(officer.getFailedLoginCount() >= 5)
                officer.setLockedUntil(Instant.now().plus(Duration.ofMinutes(15)));
            officerRepo.save(officer);
            auditService.log(null, "LOGIN_FAIL", "officer", officer.getId(), "{\"username\":\"" + esc(req.username()) + "\"}");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sai tai khoan hoac mat khau");
        }

        officer.setFailedLoginCount(0);
        officer.setLockedUntil(null);
        officerRepo.save(officer);

        String rawSessionToken = UUID.randomUUID().toString();
        OfficerSession session = new OfficerSession();
        session.setOfficerId(officer.getId());
        session.setRefreshTokenHash(sha256(rawSessionToken));
        session.setState(SessionState.PENDING_OTP);
        session.setUserAgent(userAgent);
        session.setIpAddress(ip);
        session.setExpiresAt(Instant.now().plus(Duration.ofMinutes(sessionTtlMinutes)));
        sessionRepo.save(session);

        String otpCode = null;
        if(officer.isOtpEnabled() && officer.getOtpSecret() != null){
            otpCode = currentOtp(officer.getOtpSecret());
            log.info("[DEV OTP] username={} otp={} (Hieu luc 30s)", officer.getUsername(), otpCode);
        }

        return new LoginResponse(rawSessionToken, officer.isOtpEnabled(), (int) Duration.ofMinutes(sessionTtlMinutes).toSeconds(), exposeOtp ? otpCode : null);
    }

    //Xac thuc OTP, cap JWT
    @Transactional
    public OtpVerifyResponse verifyOtp(OtpVerifyRequest req){
        if(req.sessionToken() == null || req.otp() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thieu session token hoac OTP");

        OfficerSession session = sessionRepo.findByRefreshTokenHash(sha256(req.sessionToken())).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session khong ton tai"));

        if(session.getState() != SessionState.PENDING_OTP)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session khong o trang thai cho OTP");

        if(session.getExpiresAt().isBefore(Instant.now())){
            session.setState(SessionState.EXPIRED);
            sessionRepo.save(session);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session het han");
        }

        Officer officer = officerRepo.findById(session.getOfficerId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Officer khong ton tai"));
        if(officer.isOtpEnabled()){
            if(officer.getOtpSecret() == null)
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Officer chua cau hinh OTP`");

            if(!verifyOtp(officer.getOtpSecret(), req.otp()))
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Ma OTP khong dung");
        }

        session.setState(SessionState.ACTIVE);
        session.setOtpVerifiedAt(Instant.now());
        sessionRepo.save(session);

        officer.setLastLoginAt(Instant.now());
        officerRepo.save(officer);
        auditService.log(officer.getId(), "LOGIN_OK", "officer", officer.getId(), null);

        String jwt = jwtService.generateToken(officer);
        return new OtpVerifyResponse(jwt, "Bearer", jwtService.getExpiresInSeconds(), officer.getRole().name(), officer.getFullName(), officer.isMustChangePassword());
    }

    public OfficerResponse me(Long officerId){
        Officer o = officerRepo.findById(officerId).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Khong tim thay officer"));
        return new OfficerResponse(o.getId(), o.getUsername(), o.getFullName(), o.getRank(), o.getPosition(), o.getRole().name(), o.getUnitId());
    }

    private boolean verifyOtp(String secret, String otp) {
        try {
            DefaultCodeVerifier verifier = new DefaultCodeVerifier(new DefaultCodeGenerator(), new SystemTimeProvider());
            verifier.setAllowedTimePeriodDiscrepancy(1);
            return verifier.isValidCode(secret, otp);
        } catch (Exception e) {
            return false;
        }
    }

    private String currentOtp(String secret) {
        try {
            var gen = new DefaultCodeGenerator();
            long time = Math.floorDiv(Instant.now().getEpochSecond(), 30);
            return gen.generate(secret, time);
        } catch (Exception e) {
            log.warn("Khong the sinh OTP: {}", e.getMessage());
            return null;
        }
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for(byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }
}
