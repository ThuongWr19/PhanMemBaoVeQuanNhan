package vn.quankhu.baove.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import vn.quankhu.baove.app.schedule.WeekendClock;
import vn.quankhu.baove.app.util.Prefs;
import vn.quankhu.baove.app.vpn.LocalVpnService;

public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }

        if (Prefs.getMachineCode(context) == null) {
            return;
        }

        WeekendClock.init(context);

        final PendingResult result = goAsync();

        WeekendClock.sync(context, () -> {
            try {
                if (WeekendClock.isActive()) {
                    Intent vpnIntent = new Intent(context, LocalVpnService.class);
                    vpnIntent.setAction(LocalVpnService.ACTION_START);

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(vpnIntent);
                    } else {
                        context.startService(vpnIntent);
                    }
                }
            } finally {
                result.finish();
            }
        });
    }
}