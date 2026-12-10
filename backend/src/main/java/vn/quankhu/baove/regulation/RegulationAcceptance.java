package vn.quankhu.baove.regulation;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "regulation_acceptances")
public class RegulationAcceptance {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "soldier_id", nullable = false)
    private Long soldierId;

    @Column(name = "regulation_id", nullable = false)
    private Long regulationId;

    @Column(name = "accepted_at", insertable = false, updatable = false)
    private Instant acceptedAt;

    public void setSoldierId(Long v) { this.soldierId = v; }
    public void setRegulationId(Long v) { this.regulationId = v; }
}