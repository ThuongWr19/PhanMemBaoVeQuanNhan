package vn.quankhu.baove.app.admin;

import android.app.admin.DeviceAdminReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import vn.quankhu.baove.app.data.EventQueue;
import vn.quankhu.baove.app.ui.ProtectionOffActivity;
import vn.quankhu.baove.app.util.Prefs;

public class DeviceAdminReceiverEx extends DeviceAdminReceiver {

    private static final String TAG = "AdminReceiver";

    @Override
    public CharSequence onDisableRequested(Context context, Intent intent) {
        if (Prefs.isReleased(context)) {
            return "Đã được cấp trên cho phép gỡ app.";
        }

        EventQueue.enqueue(context, "ADMIN_OFF", "RED",
                null, null, "{\"via\":\"onDisableRequested\"}");
        Prefs.appendPersonalEvent(context, "• Yêu cầu tắt quyền quản trị (Đã báo cán bộ)");
        return "Hành vi này sẽ được báo ngay cho cán bộ đại đội.";
    }

    @Override
    public void onDisabled(Context context, Intent intent) {
        if (Prefs.isReleased(context)) {
            Log.i(TAG, "Admin tắt sau khi được phép gỡ -> không báo vi phạm");
            super.onDisabled(context, intent);
            return;
        }

        Log.w(TAG, "Device admin disabled");
        EventQueue.enqueue(context, "ADMIN_OFF", "RED",
                null, null, "{\"via\":\"onDisabled\"}");
        Prefs.appendPersonalEvent(context, "• Đã tắt quyền quản trị (Đã báo cán bộ)");

        Intent i = new Intent(context, ProtectionOffActivity.class);
        i.putExtra("behavior", "Tắt quyền quản trị thiết bị");
        i.putExtra("occurredAtMs", System.currentTimeMillis());
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try { context.startActivity(i); } catch (Exception ignored) { }

        super.onDisabled(context, intent);
    }

    @Override
    public void onEnabled(Context context, Intent intent) {
        Log.i(TAG, "Device admin enabled");
        super.onEnabled(context, intent);
    }
}