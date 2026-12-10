package vn.quankhu.baove.regulation;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "regulations")
public class Regulation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String version;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "effective_from", nullable = false)
    private Instant effectiveFrom;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    public Long getId() { return id; }
    public String getVersion() { return version; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public Instant getEffectiveFrom() { return effectiveFrom; }
    public boolean isActive() { return active; }
}