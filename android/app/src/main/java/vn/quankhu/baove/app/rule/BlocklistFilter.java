package vn.quankhu.baove.app.rule;

import java.util.Map;

public final class BlocklistFilter {
    private BlocklistFilter() {}

    /** @return tên miền trong danh sách chặn khớp với domain (chính nó hoặc tên miền cha), null nếu không bị chặn */
    public static String findMatch(String domain, Map<String, String> blocklist) {
        if (domain == null || blocklist == null || blocklist.isEmpty()) return null;
        String d = domain.toLowerCase();
        while (true) {
            if (!d.isEmpty() && blocklist.containsKey(d)) return d;
            int dot = d.indexOf('.');
            if (dot < 0) return null;
            d = d.substring(dot + 1);
        }
    }
}
