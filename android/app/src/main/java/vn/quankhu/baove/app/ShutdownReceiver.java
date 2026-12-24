package vn.quankhu.baove.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import vn.quankhu.baove.app.data.EventQueue;
import vn.quankhu.baove.app.util.DeviceInfo;

public class ShutdownReceiver extends BroadcastReceiver {

    private static final String TAG = "ShutdownReceiver";

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();

        if (!Intent.ACTION_SHUTDOWN.equals(action)
                && !"android.intent.action.QUICKBOOT_POWEROFF".equals(action)) {
            return;
        }

        Log.i(TAG, "Device shutting down");

        final PendingResult result = goAsync();

        executor.execute(() -> {
            try {
                int battery = DeviceInfo.battery(context);

                String detail = "{\"battery\":" + battery
                        + ",\"via\":\"" + action + "\"}";

                EventQueue.enqueueSync(
                        context,
                        "DEVICE_OFF",
                        "RECORD",
                        null,
                        null,
                        detail
                );

                EventQueue.flushSync(context);

            } catch (Exception e) {
                Log.e(TAG, "shutdown flush fail", e);
            } finally {
                result.finish();
            }
        });
    }
}