package vn.quankhu.baove.registration;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "registrations")
public class Registration {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "soldier_id", nullable = false)
    private Long soldierId;

    @Column(name = "device_id", nullable = false)
    private Long deviceId;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Column(name = "roster_match", nullable = false)
    private boolean rosterMatch = false;

    @Column(name = "roster_mismatch_note", length = 500)
    private String rosterMismatchNote;

    // Thông tin người đăng ký tự khai, giữ lại để đối chiếu khi quân số thay đổi
    @Column(name = "declared_full_name")
    private String declaredFullName;

    @Column(name = "declared_birth_date")
    private LocalDate declaredBirthDate;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "registration_status")
    private RegistrationStatus status = RegistrationStatus.PENDING;

    @Column(name = "reject_reason", length = 500)
    private String rejectReason;

    @Column(name = "approved_by")
    private Long approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private Instant updatedAt;

    // getters / setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSoldierId() { return soldierId; }
    public void setSoldierId(Long soldierId) { this.soldierId = soldierId; }
    public Long getDeviceId() { return deviceId; }
    public void setDeviceId(Long deviceId) { this.deviceId = deviceId; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public boolean isRosterMatch() { return rosterMatch; }
    public void setRosterMatch(boolean rosterMatch) { this.rosterMatch = rosterMatch; }
    public String getRosterMismatchNote() { return rosterMismatchNote; }
    public void setRosterMismatchNote(String v) { this.rosterMismatchNote = v; }
    public String getDeclaredFullName() { return declaredFullName; }
    public void setDeclaredFullName(String v) { this.declaredFullName = v; }
    public LocalDate getDeclaredBirthDate() { return declaredBirthDate; }
    public void setDeclaredBirthDate(LocalDate v) { this.declaredBirthDate = v; }
    public RegistrationStatus getStatus() { return status; }
    public void setStatus(RegistrationStatus status) { this.status = status; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public Long getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Long approvedBy) { this.approvedBy = approvedBy; }
    public Instant getApprovedAt() { return approvedAt; }
    public void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}