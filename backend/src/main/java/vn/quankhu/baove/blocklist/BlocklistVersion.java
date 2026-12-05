package vn.quankhu.baove.blocklist;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "blocklist_versions")
public class BlocklistVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Integer version;

    @Column(name = "diff_json", columnDefinition = "jsonb")
    private String diffJson;

    @Column(name = "published_by")
    private Long publishedBy;

    @Column(name = "published_at", insertable = false, updatable = false)
    private Instant publishedAt;

    public Long getId() { return id; }
    public Integer getVersion() { return version; }
    public String getDiffJson() { return diffJson; }
    public Long getPublishedBy() { return publishedBy; }
    public Instant getPublishedAt() { return publishedAt; }

    public void setVersion(Integer version) { this.version = version; }
    public void setDiffJson(String diffJson) { this.diffJson = diffJson; }
    public void setPublishedBy(Long publishedBy) { this.publishedBy = publishedBy; }
}