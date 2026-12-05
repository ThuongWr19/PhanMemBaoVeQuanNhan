package vn.quankhu.baove.app.admin;

import android.app.admin.DeviceAdminReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import vn.quankhu.baove.app.data.EventQueue;

public class DeviceAdminReceiverEx extends DeviceAdminReceiver {
    private static final String TAG = "AdminReceiver";

    @Override
    public CharSequence onDisableRequested(Context context, Intent intent) {
        EventQueue.enqueue(context, "ADMIN_OFF", "RED",
                null, null, "{\"via\":\"onDisableRequested\"}");
        return "Hành vi này sẽ được báo cán bộ.";
    }

    @Override
    public void onDisabled(Context context, Intent intent) {
        Log.w(TAG, "Device admin disabled");
        EventQueue.enqueue(context, "ADMIN_OFF", "RED",
                null, null, "{\"via\":\"onDisabled\"}");
        super.onDisabled(context, intent);
    }

    @Override
    public void onEnabled(Context context, Intent intent) {
        Log.i(TAG, "Device admin enabled");
        super.onEnabled(context, intent);
    }
}