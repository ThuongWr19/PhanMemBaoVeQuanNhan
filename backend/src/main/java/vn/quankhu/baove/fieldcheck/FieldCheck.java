package vn.quankhu.baove.fieldcheck;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "field_checks")
public class FieldCheck {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false)
    private Long deviceId;

    @Column(name = "officer_id", nullable = false)
    private Long officerId;

    @Column(nullable = false, length = 20)
    private String result;   // OK | MISMATCH | MANUAL (chỉ tra mã, không có chữ ký QR) | OFFLINE

    @Column(length = 500)
    private String note;

    @Column(name = "checked_at", insertable = false, updatable = false)
    private Instant checkedAt;

    public Long getId() { return id; }
    public Long getDeviceId() { return deviceId; }
    public void setDeviceId(Long v) { this.deviceId = v; }
    public Long getOfficerId() { return officerId; }
    public void setOfficerId(Long v) { this.officerId = v; }
    public String getResult() { return result; }
    public void setResult(String v) { this.result = v; }
    public String getNote() { return note; }
    public void setNote(String v) { this.note = v; }
    public Instant getCheckedAt() { return checkedAt; }
}