package vn.quankhu.baove.app.api.dto;

public class HeartbeatRequest {
    public String machineCode;
    public String qrSignature;
    public Integer battery;
    public String networkType;
    public String appVersion;
    public Integer blocklistVersion;
    public String vpnStatus;
    public String adminStatus;

    public HeartbeatRequest() {}

    public HeartbeatRequest(String machineCode, String qrSignature, Integer battery,
                            String networkType, String appVersion, Integer blocklistVersion,
                            String vpnStatus, String adminStatus) {
        this.machineCode = machineCode;
        this.qrSignature = qrSignature;
        this.battery = battery;
        this.networkType = networkType;
        this.appVersion = appVersion;
        this.blocklistVersion = blocklistVersion;
        this.vpnStatus = vpnStatus;
        this.adminStatus = adminStatus;
    }
}