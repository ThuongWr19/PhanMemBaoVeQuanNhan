package vn.quankhu.baove.app.util;

import android.content.Context;
import android.content.SharedPreferences;

import vn.quankhu.baove.app.BuildConfig;

public final class Prefs {
    private static final String NAME = "baove_prefs";

    private Prefs() {}

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static String getBaseUrl(Context ctx) {
        return sp(ctx).getString("base_url", BuildConfig.API_BASE);
    }

    public static void setBaseUrl(Context ctx, String url) {
        String cleaned = url == null ? "" : url.trim();
        if (cleaned.endsWith("/")) cleaned = cleaned.substring(0, cleaned.length() - 1);
        sp(ctx).edit().putString("base_url", cleaned).apply();
    }

    public static String getMachineCode(Context ctx) {
        return sp(ctx).getString("machine_code", null);
    }

    public static String getQrSignature(Context ctx) {
        return sp(ctx).getString("qr_signature", null);
    }

    public static void saveRegistration(Context ctx, String machineCode, String qrSignature, String status) {
        sp(ctx).edit()
                .putString("machine_code", machineCode)
                .putString("qr_signature", qrSignature)
                .putString("last_status", status)
                .apply();
    }

    public static void saveSoldierProfile(Context ctx, String fullName, String serviceNumber,
                                          String rank, String unitName) {
        sp(ctx).edit()
                .putString("soldier_name", fullName)
                .putString("service_number", serviceNumber)
                .putString("soldier_rank", rank)
                .putString("unit_name", unitName)
                .apply();
    }

    public static String getSoldierName(Context ctx) { return sp(ctx).getString("soldier_name", "Quân nhân"); }
    public static String getServiceNumber(Context ctx) { return sp(ctx).getString("service_number", ""); }
    public static String getSoldierRank(Context ctx) { return sp(ctx).getString("soldier_rank", ""); }
    public static String getUnitName(Context ctx) { return sp(ctx).getString("unit_name", ""); }

    public static String getLastStatus(Context ctx) { return sp(ctx).getString("last_status", null); }
    public static void setLastStatus(Context ctx, String status) { sp(ctx).edit().putString("last_status", status).apply(); }

    public static String getLastMessage(Context ctx) { return sp(ctx).getString("last_message", ""); }
    public static void setLastMessage(Context ctx, String msg) { sp(ctx).edit().putString("last_message", msg).apply(); }

    public static int getBlocklistVersion(Context ctx) { return sp(ctx).getInt("blocklist_version", 0); }
    public static void setBlocklistVersion(Context ctx, int version) { sp(ctx).edit().putInt("blocklist_version", version).apply(); }

    public static boolean isVpnRunning(Context ctx) { return sp(ctx).getBoolean("vpn_running", false); }
    public static void setVpnRunning(Context ctx, boolean running) { sp(ctx).edit().putBoolean("vpn_running", running).apply(); }

    public static String getJwt(Context ctx) { return sp(ctx).getString("jwt", null); }
    public static void setJwt(Context ctx, String jwt) { sp(ctx).edit().putString("jwt", jwt).apply(); }

    // Ghi nhận cá nhân hiển thị ở Trang chính QN (A-17)
    public static void appendPersonalEvent(Context ctx, String line) {
        String current = sp(ctx).getString("personal_events", "");
        String updated = line + (current.isEmpty() ? "" : "\n" + current);
        if (updated.length() > 1500) updated = updated.substring(0, 1500);
        sp(ctx).edit().putString("personal_events", updated).apply();
    }

    public static String getPersonalEvents(Context ctx) {
        return sp(ctx).getString("personal_events", "");
    }

    public static void saveLastBlocked(Context ctx, String domain, String category, long timeMs) {
        sp(ctx).edit()
                .putString("last_blocked_domain", domain)
                .putString("last_blocked_cat", category)
                .putLong("last_blocked_ms", timeMs)
                .apply();
    }

    public static String getLastBlockedDomain(Context ctx) { return sp(ctx).getString("last_blocked_domain", ""); }
    public static String getLastBlockedCategory(Context ctx) { return sp(ctx).getString("last_blocked_cat", "WEB CẤM"); }
    public static long getLastBlockedMs(Context ctx) { return sp(ctx).getLong("last_blocked_ms", 0L); }
}