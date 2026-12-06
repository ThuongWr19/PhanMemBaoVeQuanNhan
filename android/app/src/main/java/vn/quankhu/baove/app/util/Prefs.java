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

    public static String getLastStatus(Context ctx) {
        return sp(ctx).getString("last_status", null);
    }

    public static void setLastStatus(Context ctx, String status) {
        sp(ctx).edit().putString("last_status", status).apply();
    }

    public static int getBlocklistVersion(Context ctx) {
        return sp(ctx).getInt("blocklist_version", 0);
    }

    public static void setBlocklistVersion(Context ctx, int version) {
        sp(ctx).edit().putInt("blocklist_version", version).apply();
    }

    public static boolean isVpnRunning(Context ctx) {
        return sp(ctx).getBoolean("vpn_running", false);
    }

    public static void setVpnRunning(Context ctx, boolean running) {
        sp(ctx).edit().putBoolean("vpn_running", running).apply();
    }

    public static String getJwt(Context ctx) {
        return sp(ctx).getString("jwt", null);
    }

    public static void setJwt(Context ctx, String jwt) {
        sp(ctx).edit().putString("jwt", jwt).apply();
    }
}