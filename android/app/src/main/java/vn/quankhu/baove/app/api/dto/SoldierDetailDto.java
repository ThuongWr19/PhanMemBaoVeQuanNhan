package vn.quankhu.baove.app.api.dto;

public class SoldierDetailDto {
    public long id;
    public String fullName;
    public String serviceNumber;
    public String birthDate;
    public String rank;
    public String position;
    public Long unitId;
    public String unitName;
    public String phone;
    public boolean active;

    public DeviceInfo device;
    public RegistrationInfo registration;
    public ProtectionInfo protection;
    public ViolationSummary summary;

    public static class DeviceInfo {
        public Long id;
        public String platform;
        public String brand;
        public String model;
        public String androidVersion;
        public String androidId;
        public String imei;
        public String machineCode;
        public String appVersion;
        public String lastSeenAt;
        public boolean active;
    }

    public static class RegistrationInfo {
        public Long id;
        public String status;
        public boolean rosterMatch;
        public String photoUrl;
        public String createdAt;
    }

    public static class ProtectionInfo {
        public String vpnStatus;
        public String adminStatus;
        public String lastHeartbeatAt;
        public boolean online;
    }

    public static class ViolationSummary {
        public long redCount;
        public long yellowCount;
        public long recordCount;
        public String lastViolationAt;
    }
}