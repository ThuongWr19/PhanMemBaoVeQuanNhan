package vn.quankhu.baove.app.schedule;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import vn.quankhu.baove.app.MainActivity;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.service.ProtectionWatchService;
import vn.quankhu.baove.app.util.Prefs;
import vn.quankhu.baove.app.vpn.LocalVpnService;

/**
 * Tự bật bảo vệ khi khung bắt đầu (00:00 thứ Bảy) mà không cần mở app.
 * Báo thức đặt theo đồng hồ chạy máy tính từ giờ server, nên chỉnh giờ điện thoại không né được.
 */
public final class ProtectionScheduler {

    private static final String TAG = "ProtectionScheduler";
    private static final String CHANNEL = "protection_start";
    private static final int NOTIFICATION_ID = 2003;

    private ProtectionScheduler() {}

    /** Đặt báo thức cho khung kế tiếp. Gọi lại nhiều lần vô hại: báo thức cũ được thay thế. */
    public static void scheduleNext(Context ctx) {
        long delay = WeekendClock.msUntilStart();
        if (delay <= 0 || !isManaged(ctx)) return;

        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 20,
                new Intent(ctx, StartReceiver.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        long at = SystemClock.elapsedRealtime() + delay + 1_000L;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi);
        }
    }

    /** Đang trong khung mà bảo vệ chưa chạy thì bật; không bật được thì báo người dùng mở app. */
    public static void ensureRunning(Context ctx) {
        if (!isManaged(ctx) || !WeekendClock.isActive()) return;
        try {
            ContextCompat.startForegroundService(ctx, new Intent(ctx, ProtectionWatchService.class));
            if (LocalVpnService.isRunning()) return;
            if (VpnService.prepare(ctx) != null) {   // quyền VPN đã bị thu hồi
                notifyNeedOpen(ctx);
                return;
            }
            ContextCompat.startForegroundService(ctx,
                    new Intent(ctx, LocalVpnService.class).setAction(LocalVpnService.ACTION_START));
        } catch (Exception e) {
            // Android 12+ có thể cấm mở dịch vụ từ nền
            Log.w(TAG, "Không tự bật được bảo vệ: " + e.getMessage());
            notifyNeedOpen(ctx);
        }
    }

    private static boolean isManaged(Context ctx) {
        return Prefs.getMachineCode(ctx) != null && "APPROVED".equals(Prefs.getLastStatus(ctx));
    }

    private static void notifyNeedOpen(Context ctx) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) return;
        nm.createNotificationChannel(new NotificationChannel(
                CHANNEL, "Nhắc bật bảo vệ", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent pi = PendingIntent.getActivity(ctx, 21, new Intent(ctx, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(NOTIFICATION_ID, new NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Bảo vệ chưa bật")
                .setContentText("Đang trong khung cuối tuần. Chạm để bật bảo vệ.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build());
    }

    public static class StartReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            Context ctx = context.getApplicationContext();
            WeekendClock.init(ctx);
            // Bật ngay theo lịch đã lưu: chạy được cả khi mất mạng, và còn trong
            // khoảng thời gian Android cho phép mở dịch vụ từ báo thức.
            ensureRunning(ctx);
            WeekendClock.sync(ctx, null);
        }
    }
}
