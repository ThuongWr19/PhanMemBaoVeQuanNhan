package vn.quankhu.baove.app.rule;

import java.util.List;

public final class BlocklistFilter {
    private BlocklistFilter() {}

    public static boolean isBlocked(String domain, List<String> blocklist) {
        if (domain == null || blocklist == null || blocklist.isEmpty()) return false;
        String d = domain.toLowerCase();
        for (String b : blocklist) {
            if (b == null || b.isEmpty()) continue;
            if (d.equals(b)) return true;
            if (d.endsWith("." + b)) return true;
        }
        return false;
    }
}