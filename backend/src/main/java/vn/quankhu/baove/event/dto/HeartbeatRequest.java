package vn.quankhu.baove.event.dto;

public record HeartbeatRequest(
        String machineCode,
        String qrSignature,
        Integer battery,
        String networkType,
        String appVersion,
        Integer blocklistVersion,
        String vpnStatus,
        String adminStatus
) {}