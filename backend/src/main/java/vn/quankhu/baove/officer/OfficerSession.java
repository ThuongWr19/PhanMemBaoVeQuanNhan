package vn.quankhu.baove.officer;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity 
@Table(name = "officer_sessions")
public class OfficerSession {
    @Id 
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "officer_id", nullable = false)
    private Long officerId;

    @Column(name = "refresh_token_hash", nullable = false)
    private String refreshTokenHash;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "session_state")
    private SessionState state = SessionState.PENDING_OTP;

    @Column(name = "user_agent", length = 500)
    private String userAgent;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "otp_verified_at")
    private Instant otpVerifiedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    public Long         getId() { return id; }
    public Long         getOfficerId() { return officerId; }
    public void         setOfficerId(Long officerId) { this.officerId = officerId; }
    public String       getRefreshTokenHash() { return refreshTokenHash; }
    public void         setRefreshTokenHash(String refreshTokenHash) { this.refreshTokenHash = refreshTokenHash; }
    public SessionState getState() { return state; }
    public void         setState(SessionState state) { this.state = state; }
    public String       getUserAgent() { return userAgent; }
    public void         setUserAgent(String userAgent) { this.userAgent = userAgent; }
    public String       getIpAddress() { return ipAddress; }
    public void         setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
    public Instant      getExpiresAt() { return expiresAt; }
    public void         setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public Instant      getOtpVerifiedAt() { return otpVerifiedAt; }
    public void         setOtpVerifiedAt(Instant otpVerifiedAt) { this.otpVerifiedAt = otpVerifiedAt; }
    public Instant      getRevokedAt() { return revokedAt; }
    public void         setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
    public Instant      getCreatedAt() { return createdAt; }
}
