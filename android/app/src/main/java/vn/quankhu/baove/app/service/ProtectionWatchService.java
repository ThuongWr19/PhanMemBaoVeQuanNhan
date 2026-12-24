package vn.quankhu.baove.app.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.core.app.NotificationCompat;

import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.admin.AdminManager;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.HeartbeatRequest;
import vn.quankhu.baove.app.api.dto.HeartbeatResponse;
import vn.quankhu.baove.app.command.CommandHandler;
import vn.quankhu.baove.app.data.EventQueue;
import vn.quankhu.baove.app.schedule.WeekendClock;
import vn.quankhu.baove.app.util.DeviceInfo;
import vn.quankhu.baove.app.util.Prefs;

public class ProtectionWatchService extends Service {

    private static final long HEARTBEAT_INTERVAL_MS = 5 * 60 * 1000L;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable heartbeatRunnable = new Runnable() {
        @Override
        public void run() {
            if (!WeekendClock.isActive()) {
                stopSelf();
                return;
            }

            sendHeartbeat();

            handler.postDelayed(this, HEARTBEAT_INTERVAL_MS);
        }
    };

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        createChannel();

        startForeground(2001, buildNotification());
        WeekendClock.init(this);
        WeekendClock.sync(this, () -> handler.post(heartbeatRunnable));

        return START_STICKY;
    }

    private void sendHeartbeat() {
        String machineCode = Prefs.getMachineCode(this);
        String qrSig = Prefs.getQrSignature(this);

        if (machineCode == null || qrSig == null) {
            return;
        }

        EventQueue.flush(this);

        HeartbeatRequest req = new HeartbeatRequest(
                machineCode,
                qrSig,
                DeviceInfo.battery(this),
                DeviceInfo.network(this),
                vn.quankhu.baove.app.BuildConfig.VERSION_NAME,
                Prefs.getBlocklistVersion(this),
                Prefs.isVpnRunning(this) ? "ON" : "OFF",
                AdminManager.isActive(this) ? "ON" : "OFF"
        );

        ApiClient.get(this).postHeartbeat(req)
                .enqueue(new retrofit2.Callback<HeartbeatResponse>() {
                    @Override
                    public void onResponse(retrofit2.Call<HeartbeatResponse> call,
                                           retrofit2.Response<HeartbeatResponse> response) {
                        if (!response.isSuccessful() || response.body() == null) {
                            return;
                        }

                        HeartbeatResponse body = response.body();

                        if (body.commands != null) {
                            for (HeartbeatResponse.Command cmd : body.commands) {
                                CommandHandler.handle(
                                        ProtectionWatchService.this,
                                        cmd.type,
                                        cmd.payload
                                );
                            }
                        }
                    }

                    @Override
                    public void onFailure(retrofit2.Call<HeartbeatResponse> call, Throwable t) {
                    }
                });
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    "protection_watch",
                    "Giám sát bảo vệ",
                    NotificationManager.IMPORTANCE_LOW
            );

            NotificationManager nm = getSystemService(NotificationManager.class);

            if (nm != null) {
                nm.createNotificationChannel(ch);
            }
        }
    }

    private Notification buildNotification() {
        return new NotificationCompat.Builder(this, "protection_watch")
                .setContentTitle("Bảo vệ quân nhân")
                .setContentText("Đang giám sát trong khung cuối tuần")
                .setSmallIcon(R.drawable.ic_notification)
                .setOngoing(true)
                .build();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(heartbeatRunnable);
        super.onDestroy();
    }
}