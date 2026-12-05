package vn.quankhu.baove.app.admin;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;

public final class AdminManager {
    private AdminManager() {}

    public static ComponentName component(Context ctx) {
        return new ComponentName(ctx, DeviceAdminReceiverEx.class);
    }

    public static boolean isActive(Context ctx) {
        DevicePolicyManager dpm =
                (DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
        return dpm != null && dpm.isAdminActive(component(ctx));
    }
}