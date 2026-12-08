package vn.quankhu.baove.app.util;

public final class AppMode {

    public static final String SOLDIER = "SOLDIER";
    public static final String OFFICER = "OFFICER";

    private AppMode() {}

    public static String get(android.content.Context ctx) {
        return Prefs.getAppMode(ctx);
    }

    public static void setSoldier(android.content.Context ctx) {
        Prefs.setAppMode(ctx, SOLDIER);
    }

    public static void setOfficer(android.content.Context ctx) {
        Prefs.setAppMode(ctx, OFFICER);
    }

    public static boolean isOfficer(android.content.Context ctx) {
        return OFFICER.equals(Prefs.getAppMode(ctx));
    }

    public static boolean isSoldier(android.content.Context ctx) {
        return SOLDIER.equals(Prefs.getAppMode(ctx));
    }
}