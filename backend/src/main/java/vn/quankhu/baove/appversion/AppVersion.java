package vn.quankhu.baove.appversion;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "app_versions")
public class AppVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "version_code", nullable = false, unique = true)
    private Integer versionCode;

    @Column(name = "version_name", nullable = false, length = 50)
    private String versionName;

    @Column(name = "file_url", nullable = false, length = 500)
    private String fileUrl;

    // Cột NOT NULL trong V1 - bắt buộc set khi insert
    @Column(name = "checksum_sha256", nullable = false, length = 64)
    private String checksumSha256;

    // DB dùng "release_notes" (có s)
    @Column(name = "release_notes", columnDefinition = "TEXT")
    private String releaseNotes;

    @Column(name = "mandatory", nullable = false)
    private Boolean mandatory = false;

    // DB dùng "published_by" / "published_at" theo đặc tả §4.2
    @Column(name = "published_by")
    private Long publishedBy;

    @Column(name = "published_at", insertable = false, updatable = false)
    private Instant publishedAt;

    public Long getId() { return id; }
    public Integer getVersionCode() { return versionCode; }
    public void setVersionCode(Integer v) { this.versionCode = v; }
    public String getVersionName() { return versionName; }
    public void setVersionName(String v) { this.versionName = v; }
    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String v) { this.fileUrl = v; }
    public String getChecksumSha256() { return checksumSha256; }
    public void setChecksumSha256(String v) { this.checksumSha256 = v; }
    public String getReleaseNotes() { return releaseNotes; }
    public void setReleaseNotes(String v) { this.releaseNotes = v; }
    public Boolean getMandatory() { return mandatory; }
    public void setMandatory(Boolean v) { this.mandatory = v; }
    public Long getPublishedBy() { return publishedBy; }
    public void setPublishedBy(Long v) { this.publishedBy = v; }
    public Instant getPublishedAt() { return publishedAt; }
}