package vn.quankhu.baove.app.api.dto;

import java.util.List;

public class BlocklistResponse {
    public int version;
    public List<DomainItem> domains;

    public static class DomainItem {
        public String domain;
        public String category;
    }
}