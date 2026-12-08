package vn.quankhu.baove.heartbeat;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "heartbeats")
public class Heartbeat {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false)
    private Long deviceId;

    private Integer battery;

    @Column(name = "network_type", length = 20)
    private String networkType;

    @Column(name = "app_version", length = 20)
    private String appVersion;

    @Column(name = "blocklist_version")
    private Integer blocklistVersion;

    @Column(name = "vpn_status", length = 20)
    private String vpnStatus;

    @Column(name = "admin_status", length = 20)
    private String adminStatus;

    @Column(name = "received_at", insertable = false, updatable = false)
    private Instant receivedAt;

    // getters/setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getDeviceId() { return deviceId; }
    public void setDeviceId(Long deviceId) { this.deviceId = deviceId; }
    public Integer getBattery() { return battery; }
    public void setBattery(Integer battery) { this.battery = battery; }
    public String getNetworkType() { return networkType; }
    public void setNetworkType(String networkType) { this.networkType = networkType; }
    public String getAppVersion() { return appVersion; }
    public void setAppVersion(String appVersion) { this.appVersion = appVersion; }
    public Integer getBlocklistVersion() { return blocklistVersion; }
    public void setBlocklistVersion(Integer blocklistVersion) { this.blocklistVersion = blocklistVersion; }
    public String getVpnStatus() { return vpnStatus; }
    public void setVpnStatus(String vpnStatus) { this.vpnStatus = vpnStatus; }
    public String getAdminStatus() { return adminStatus; }
    public void setAdminStatus(String adminStatus) { this.adminStatus = adminStatus; }
    public Instant getReceivedAt() { return receivedAt; }
}