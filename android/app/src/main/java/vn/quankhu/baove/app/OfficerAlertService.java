package vn.quankhu.baove.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

import org.json.JSONObject;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import vn.quankhu.baove.app.util.Prefs;

public class OfficerAlertService extends Service {
    private WebSocket webSocket;
    private OkHttpClient client;
    private static final int NOTI_ID = 999;

    @Override
    public void onCreate() {
        super.onCreate();
        client = new OkHttpClient();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String jwt = Prefs.getJwt(this);
        if (jwt == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        createNotificationChannel();

        // SỬA LỖI TẠI ĐÂY: Phải truyền ForegroundServiceType
        Notification n = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(this, NOTI_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTI_ID, n);
        }

        connectWebSocket(jwt);

        return START_STICKY;
    }

    private void connectWebSocket(String jwt) {
        String baseUrl = Prefs.getBaseUrl(this).replace("http://", "ws://").replace("https://", "wss://");
        String wsUrl = baseUrl + "/ws/alerts?token=" + jwt;

        Request request = new Request.Builder().url(wsUrl).build();
        webSocket = client.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onOpen(WebSocket webSocket, okhttp3.Response response) {
                Log.i("OfficerWS", "Đã kết nối WebSocket");
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() ->
                        android.widget.Toast.makeText(OfficerAlertService.this, "WebSocket đã kết nối", android.widget.Toast.LENGTH_SHORT).show()
                );
            }

            @Override
            public void onMessage(WebSocket webSocket, String text) {
                Log.i("OfficerWS", "Nhận tin nhắn: " + text);
                try {
                    JSONObject json = new JSONObject(text);
                    String type = json.optString("type");
                    if ("NEW_ALERT".equals(type) || "ESCALATED_TO_CB2".equals(type)) {
                        showAlertNotification(text, json);
                    }
                } catch (Exception e) {
                    Log.e("OfficerWS", "Lỗi parse JSON", e);
                }
            }

            @Override
            public void onFailure(WebSocket webSocket, Throwable t, okhttp3.Response response) {
                Log.e("OfficerWS", "Lỗi kết nối: " + t.getMessage());

                if(response != null && response.code() == 401){
                    Log.e("OfficerWS", "JWT hết hạn. Dừng service");
                    Prefs.setJwt(OfficerAlertService.this, null);
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> android.widget.Toast.makeText(OfficerAlertService.this, "Phiên đăng nhập hết hạn. Vui lòng đăng nhập lại!", Toast.LENGTH_LONG).show());
                    stopSelf();
                    return;
                }

                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                        () -> connectWebSocket(Prefs.getJwt(OfficerAlertService.this)), 5000);
            }
        });
    }

    // Hàm mới: Bật màn hình đỏ bằng FullScreenIntent
    private void showAlertNotification(String payload, JSONObject json) {
        Intent fullScreenIntent = new Intent(this, AlertScreenActivity.class);
        fullScreenIntent.putExtra("payload", payload);
        fullScreenIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        try {
            startActivity(fullScreenIntent);
            Log.i("OfficerWS", "Đã gọi startActivity cho AlertScreen");
        } catch (Exception e) {
            Log.e("OfficerWS", "Không thể startActivity: " + e.getMessage());
        }

        PendingIntent fullScreenPendingIntent = PendingIntent.getActivity(this, 0,
                fullScreenIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder notificationBuilder =
                new NotificationCompat.Builder(this, "officer_alert_channel")
                        .setSmallIcon(android.R.drawable.ic_dialog_alert)
                        .setContentTitle("CẢNH BÁO VI PHẠM")
                        .setContentText("Quân nhân: " + json.optString("soldierName"))
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setCategory(NotificationCompat.CATEGORY_CALL)
                        .setFullScreenIntent(fullScreenPendingIntent, true); // Quan trọng: bật full màn hình

        NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager != null) {
            notificationManager.notify(1001, notificationBuilder.build());
        }
    }

    @Override
    public void onDestroy() {
        if (webSocket != null) webSocket.close(1000, "Service stopped");
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            // Channel chạy ngầm (im lặng)
            NotificationChannel ch = new NotificationChannel("officer_ws", "Kết nối Cán bộ", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
            // Channel Cảnh báo đỏ (Ưu tiên cao, đè màn hình)
            NotificationChannel alertCh = new NotificationChannel("officer_alert_channel", "Cảnh báo vi phạm", NotificationManager.IMPORTANCE_HIGH);
            alertCh.setDescription("Cảnh báo đỏ từ quân nhân");
            nm.createNotificationChannel(alertCh);
        }
    }

    private Notification buildNotification() {
        return new NotificationCompat.Builder(this, "officer_ws")
                .setContentTitle("Chế độ Cán bộ đang bật")
                .setContentText("Đang chờ cảnh báo từ máy quân nhân...")
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .setOngoing(true)
                .build();
    }
}