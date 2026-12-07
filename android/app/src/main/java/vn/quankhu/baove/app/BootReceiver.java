package vn.quankhu.baove.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import vn.quankhu.baove.app.util.Prefs;
import vn.quankhu.baove.app.vpn.LocalVpnService;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if(Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())){
            if(Prefs.getMachineCode(context) != null && isWeekend()){
                Intent vpnIntent = new Intent(context, LocalVpnService.class);
                vpnIntent.setAction(LocalVpnService.ACTION_START);
                if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
                    context.startForegroundService(vpnIntent);
                } else {
                    context.startService(vpnIntent);
                }
            }
        }
    }

    private boolean isWeekend() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        int day = c.get(java.util.Calendar.DAY_OF_WEEK);
//        return day == java.util.Calendar.SATURDAY || day == java.util.Calendar.SUNDAY;
        return true;
    }

}
