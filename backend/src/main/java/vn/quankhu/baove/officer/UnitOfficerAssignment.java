package vn.quankhu.baove.officer;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "unit_officer_assignments",
       uniqueConstraints = @UniqueConstraint(
               name = "uq_primary_per_unit",
               columnNames = {"unit_id", "is_primary"}))
public class UnitOfficerAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "unit_id", nullable = false)
    private Long unitId;

    @Column(name = "officer_id", nullable = false)
    private Long officerId;

    @Column(name = "is_primary", nullable = false)
    private Boolean isPrimary = true;

    @Column(name = "note", length = 255)
    private String note;

    @Column(name = "assigned_at", insertable = false, updatable = false)
    private Instant assignedAt;

    @Column(name = "assigned_by")
    private Long assignedBy;

    // Getters & Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUnitId() { return unitId; }
    public void setUnitId(Long unitId) { this.unitId = unitId; }

    public Long getOfficerId() { return officerId; }
    public void setOfficerId(Long officerId) { this.officerId = officerId; }

    public Boolean getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Boolean isPrimary) { this.isPrimary = isPrimary; }

    public String getNote() { return note; }  // ← THÊM GETTER NÀY
    public void setNote(String note) { this.note = note; }

    public Instant getAssignedAt() { return assignedAt; }

    public Long getAssignedBy() { return assignedBy; }  // ← THÊM GETTER NÀY
    public void setAssignedBy(Long assignedBy) { this.assignedBy = assignedBy; }
}