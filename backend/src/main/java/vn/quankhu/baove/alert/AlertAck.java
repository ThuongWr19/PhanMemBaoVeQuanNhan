package vn.quankhu.baove.alert;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "alert_acks")
public class AlertAck {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alert_id", nullable = false)
    private Long alertId;

    @Column(name = "officer_id", nullable = false)
    private Long officerId;

    @Column(name = "acked_at", insertable = false, updatable = false)
    private Instant ackedAt;

    @Column(name = "confiscated_at")
    private Instant confiscatedAt;

    @Column(name = "handling_form", length = 255)
    private String handlingForm;

    @Column(name = "handling_note", columnDefinition = "text")
    private String handlingNote;

    @Column(name = "is_false_positive", nullable = false)
    private boolean falsePositive = false;

    public Long getId() { return id; }
    public Long getAlertId() { return alertId; }
    public void setAlertId(Long alertId) { this.alertId = alertId; }
    public Long getOfficerId() { return officerId; }
    public void setOfficerId(Long officerId) { this.officerId = officerId; }
    public Instant getAckedAt() { return ackedAt; }
    public Instant getConfiscatedAt() { return confiscatedAt; }
    public void setConfiscatedAt(Instant confiscatedAt) { this.confiscatedAt = confiscatedAt; }
    public String getHandlingForm() { return handlingForm; }
    public void setHandlingForm(String handlingForm) { this.handlingForm = handlingForm; }
    public String getHandlingNote() { return handlingNote; }
    public void setHandlingNote(String handlingNote) { this.handlingNote = handlingNote; }
    public boolean isFalsePositive() { return falsePositive; }
    public void setFalsePositive(boolean falsePositive) { this.falsePositive = falsePositive; }
}