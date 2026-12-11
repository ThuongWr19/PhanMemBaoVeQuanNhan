package vn.quankhu.baove.officer;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.*;

@Entity 
@Table(name = "officers")
public class Officer {

    @Id 
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    private String rank;
    private String position;
    private String phone;
    private String email;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "user_role")
    private UserRole role;

    @Column(name = "unit_id")
    private Long unitId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "officer_status")
    private OfficerStatus status = OfficerStatus.ACTIVE;

    @Column(name = "otp_enabled", nullable = false)
    private boolean otpEnabled = true;

    @Column(name = "otp_secret", length = 64)
    private String otpSecret;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword = true;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "failed_login_count", nullable = false)
    private int failedLoginCount = 0;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    public Long     getId() { return id; }
    public void     setId(Long id) { this.id = id; }
    public String   getUsername() { return username; }
    public void     setUsername(String username) { this.username = username; }
    public String   getPasswordHash() { return passwordHash; }
    public void     setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String   getFullName() { return fullName; }
    public void     setFullName(String fullName) { this.fullName = fullName; }
    public String   getRank() { return rank; }
    public void     setRank(String rank) { this.rank = rank; }
    public String   getPosition() { return position; }
    public void     setPosition(String position) { this.position = position; }
    public String   getPhone() { return phone; }
    public void     setPhone(String phone) { this.phone = phone; }
    public String   getEmail() { return email; }
    public void     setEmail(String email) { this.email = email; }
    public UserRole getRole() { return role; }
    public void     setRole(UserRole role) { this.role = role; }
    public Long     getUnitId() { return unitId; }
    public void     setUnitId(Long unitId) { this.unitId = unitId; }
    public OfficerStatus getStatus() { return status; }
    public void     setStatus(OfficerStatus status) { this.status = status; }
    public boolean  isOtpEnabled() { return otpEnabled; }
    public void     setOtpEnabled(boolean otpEnabled) { this.otpEnabled = otpEnabled; }
    public String   getOtpSecret() { return otpSecret; }
    public void     setOtpSecret(String otpSecret) { this.otpSecret = otpSecret; }
    public boolean  isMustChangePassword() { return mustChangePassword; }
    public void     setMustChangePassword(boolean mustChangePassword) { this.mustChangePassword = mustChangePassword; }
    public Instant  getLastLoginAt() { return lastLoginAt; }
    public void     setLastLoginAt(Instant lastLoginAt) { this.lastLoginAt = lastLoginAt; }
    public int      getFailedLoginCount() { return failedLoginCount; }
    public void     setFailedLoginCount(int failedLoginCount) { this.failedLoginCount = failedLoginCount; }
    public Instant  getLockedUntil() { return lockedUntil; }
    public void     setLockedUntil(Instant lockedUntil) { this.lockedUntil = lockedUntil; }
    public Long     getCreatedBy() { return createdBy; }
    public void     setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public Instant  getCreatedAt() { return createdAt; }
    public Instant  getUpdatedAt() { return updatedAt; }
}
