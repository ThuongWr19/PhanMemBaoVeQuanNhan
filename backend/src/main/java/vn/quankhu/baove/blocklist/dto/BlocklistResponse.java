package vn.quankhu.baove.blocklist.dto;

import java.util.List;

public record BlocklistResponse(int version, List<DomainItem> domains) {
    public record DomainItem(String domain, String category) {}
}