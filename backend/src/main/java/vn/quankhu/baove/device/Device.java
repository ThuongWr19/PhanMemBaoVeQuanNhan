package vn.quankhu.baove.device;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;

@Entity
@Table(name = "devices")
public class Device {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "soldier_id", nullable = false)
    private Long soldierId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "platform_type")
    private PlatformType platform = PlatformType.ANDROID;

    private String brand;
    private String model;

    @Column(name = "android_version")
    private String androidVersion;

    @Column(name = "android_id")
    private String androidId;

    private String imei;

    @Column(name = "machine_code", nullable = false, unique = true, length = 100)
    private String machineCode;

    @Column(name = "qr_signature", length = 255)
    private String qrSignature;

    @Column(name = "qr_signature_issued_at")
    private Instant qrSignatureIssuedAt;

    @Column(name = "app_version")
    private String appVersion;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    // ===== getters =====
    public Long getId() { return id; }
    public Long getSoldierId() { return soldierId; }
    public PlatformType getPlatform() { return platform; }
    public String getBrand() { return brand; }
    public String getModel() { return model; }
    public String getAndroidVersion() { return androidVersion; }
    public String getAndroidId() { return androidId; }
    public String getImei() { return imei; }
    public String getMachineCode() { return machineCode; }
    public String getQrSignature() { return qrSignature; }
    public Instant getQrSignatureIssuedAt() { return qrSignatureIssuedAt; }
    public String getAppVersion() { return appVersion; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }

    // ===== setters =====
    public void setId(Long id) { this.id = id; }
    public void setSoldierId(Long soldierId) { this.soldierId = soldierId; }
    public void setPlatform(PlatformType platform) { this.platform = platform; }
    public void setBrand(String brand) { this.brand = brand; }
    public void setModel(String model) { this.model = model; }
    public void setAndroidVersion(String androidVersion) { this.androidVersion = androidVersion; }
    public void setAndroidId(String androidId) { this.androidId = androidId; }
    public void setImei(String imei) { this.imei = imei; }
    public void setMachineCode(String machineCode) { this.machineCode = machineCode; }
    public void setQrSignature(String qrSignature) { this.qrSignature = qrSignature; }
    public void setQrSignatureIssuedAt(Instant t) { this.qrSignatureIssuedAt = t; }
    public void setAppVersion(String appVersion) { this.appVersion = appVersion; }
    public void setLastSeenAt(Instant lastSeenAt) { this.lastSeenAt = lastSeenAt; } 
    public void setActive(boolean active) { this.active = active; }
}