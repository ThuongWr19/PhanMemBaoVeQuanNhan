package vn.quankhu.baove.app.vpn;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.VpnService;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

import vn.quankhu.baove.app.MainActivity;
import vn.quankhu.baove.app.R;

@SuppressLint("VpnServicePolicy")
public class LocalVpnService extends VpnService {
    private static final String TAG = "LocalVpnService";
    public static final String ACTION_START = "vn.quankhu.baove.app.VPN_START";
    public static final String ACTION_STOP = "vn.quankhu.baove.app.VPN_STOP";

    private static final String CHANNEL_ID = "vpn_status_channel";
    private static final int NOTIFICATION_ID = 1001;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if(intent != null && ACTION_STOP.equals(intent.getAction())){
            Log.i(TAG, "Stop requested");
            stopSelf();
            return START_NOT_STICKY;
        }

        Log.i(TAG, "Starting foreground VPN service");

        Notification notif = buildNotification();
        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
            ServiceCompat.startForeground(
                    this, NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            );
        else
            startForeground(NOTIFICATION_ID, notif);

        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        Log.i(TAG, "VPN service stopping");
        super.onDestroy();
    }

    private void createNotificationChannel() {
        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "Trạng thái bảo vệ VPN", NotificationManager.IMPORTANCE_LOW
            );
            ch.setDescription("Hiển thị khi VPN đang bảo vệ điện thoại");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if(nm != null) nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                                    .setContentTitle("Bảo vệ quân nhân")
                                    .setContentText("VPN đang chạy - đang chặn web cấm")
                                    .setSmallIcon(R.mipmap.ic_launcher)
                                    .setContentIntent(pi)
                                    .setOngoing(true)
                                    .setPriority(NotificationCompat.PRIORITY_LOW)
                                    .build();
    }
}
