package vn.quankhu.baove.blocklist;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "block_domains")
public class BlockDomain {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String domain;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "block_category")
    private BlockCategory category;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "block_status")
    private BlockStatus status = BlockStatus.PENDING;

    @Column(name = "proposed_by")
    private Long proposedBy;

    @Column(name = "proposed_note", length = 500)
    private String proposedNote;

    @Column(name = "approved_by")
    private Long approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "version_added")
    private Integer versionAdded;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private Instant updatedAt;

    // getters
    public Long getId() { return id; }
    public String getDomain() { return domain; }
    public BlockCategory getCategory() { return category; }
    public BlockStatus getStatus() { return status; }
    public Long getProposedBy() { return proposedBy; }
    public String getProposedNote() { return proposedNote; }
    public Long getApprovedBy() { return approvedBy; }
    public Instant getApprovedAt() { return approvedAt; }
    public Integer getVersionAdded() { return versionAdded; }
    public Instant getCreatedAt() { return createdAt; }

    // setters
    public void setId(Long id) { this.id = id; }
    public void setDomain(String domain) { this.domain = domain; }
    public void setCategory(BlockCategory category) { this.category = category; }
    public void setStatus(BlockStatus status) { this.status = status; }
    public void setProposedBy(Long proposedBy) { this.proposedBy = proposedBy; }
    public void setProposedNote(String proposedNote) { this.proposedNote = proposedNote; }
    public void setApprovedBy(Long approvedBy) { this.approvedBy = approvedBy; }
    public void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }
    public void setVersionAdded(Integer versionAdded) { this.versionAdded = versionAdded; }
}
