package vn.quankhu.baove.app.api.dto;

import java.util.List;

public class CoverageDto {
    public List<CoverageItem> notInstalled;
    public List<CoverageItem> pendingApproval;
    public List<CoverageItem> inactiveLastFrame;

    public static class CoverageItem {
        public String service_number;
        public String full_name;
        public String unit_name;
        public String phone;        // chỉ có ở notInstalled
        public Boolean in_roster;   // chỉ có ở notInstalled
        public String last_seen_at; // chỉ có ở inactiveLastFrame
    }
}