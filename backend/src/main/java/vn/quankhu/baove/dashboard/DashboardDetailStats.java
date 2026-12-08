package vn.quankhu.baove.dashboard;

import vn.quankhu.baove.violation.dto.ViolationListItem;

import java.util.List;

public record DashboardDetailStats(
        long totalSoldiers,
        long totalDevices,
        long activeDevices,
        long protectedDevices,
        long lostContactDevices,
        long pendingRegistrations,
        long newRedAlerts,
        long newYellowAlerts,
        long acknowledgedAlerts,
        long confiscatedAlerts,
        double installRate,
        List<TopDomainStat> topDomains,
        List<ViolationListItem> recentViolations,
        List<UnitStat> unitStats
) {
    public record TopDomainStat(
            String domain,
            long count
    ) {}

    public record UnitStat(
            Long unitId,
            String unitName,
            long soldiers,
            long devices,
            long redAlerts,
            long yellowAlerts
    ) {}
}