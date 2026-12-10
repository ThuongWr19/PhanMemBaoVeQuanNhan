package vn.quankhu.baove.removal;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;

@Entity
@Table(name = "removal_requests")
public class RemovalRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "soldier_id", nullable = false)
    public Long soldierId;

    @Column(name = "device_id", nullable = false)
    public Long deviceId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "removal_reason")
    public RemovalReason reason;

    @Column(length = 500)
    public String note;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "removal_status")
    public RemovalStatus status = RemovalStatus.PENDING;

    @Column(name = "requested_by", nullable = false)
    public Long requestedBy;

    @Column(name = "approved_by")
    public Long approvedBy;

    @Column(name = "rejected_reason", length = 500)
    public String rejectedReason;

    @Column(name = "decided_at")
    public Instant decidedAt;

    @Column(name = "applied_at")
    public Instant appliedAt;

    @Column(name = "completed_at")
    public Instant completedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    public Instant createdAt;
}