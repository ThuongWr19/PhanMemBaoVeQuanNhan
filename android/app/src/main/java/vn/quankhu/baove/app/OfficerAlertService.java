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
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

import org.json.JSONObject;

import java.util.List;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.AlertListItemDto;
import vn.quankhu.baove.app.data.EventQueue;
import vn.quankhu.baove.app.util.Prefs;

public class OfficerAlertService extends Service {

    private static final String TAG = "OfficerWS";
    private static final int NOTI_ID = 999;

    private WebSocket webSocket;
    private OkHttpClient client;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    public void onCreate() {
        super.onCreate();
        client = new OkHttpClient();
        EventQueue.registerNetworkCallback(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String jwt = Prefs.getJwt(this);

        if (jwt == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        createNotificationChannel();

        Notification n = buildNotification();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                    this,
                    NOTI_ID,
                    n,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            );
        } else {
            startForeground(NOTI_ID, n);
        }

        connectWebSocket(jwt);

        return START_STICKY;
    }

    private void connectWebSocket(String jwt) {
        String baseUrl = Prefs.getBaseUrl(this)
                .replace("http://", "ws://")
                .replace("https://", "wss://");

        String wsUrl = baseUrl + "/ws/alerts?token=" + jwt;

        Request request = new Request.Builder()
                .url(wsUrl)
                .build();

        webSocket = client.newWebSocket(request, new WebSocketListener() {
            private int retryCount = 0;

            @Override
            public void onOpen(WebSocket webSocket, okhttp3.Response response) {
                retryCount = 0;

                Log.i(TAG, "Đã kết nối WebSocket");

                mainHandler.post(() ->
                        Toast.makeText(
                                OfficerAlertService.this,
                                "WebSocket đã kết nối",
                                Toast.LENGTH_SHORT
                        ).show()
                );

                // Rất quan trọng:
                // Nếu cảnh báo được tạo trước khi app cán bộ kết nối,
                // phải tải lại cảnh báo NEW từ REST API.
                fetchPendingAlerts(jwt);
            }

            @Override
            public void onMessage(WebSocket webSocket, String text) {
                Log.i(TAG, "Nhận tin nhắn: " + text);

                try {
                    JSONObject json = new JSONObject(text);
                    String type = json.optString("type");

                    if ("NEW_ALERT".equals(type) || "ESCALATED_TO_CB2".equals(type)) {
                        showAlertNotification(text, json);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Lỗi parse JSON", e);
                }
            }

            @Override
            public void onFailure(WebSocket webSocket, Throwable t, okhttp3.Response response) {
                Log.e(TAG, "Lỗi kết nối: " + t.getMessage());

                if (response != null && response.code() == 401) {
                    Log.e(TAG, "JWT hết hạn. Dừng service");

                    Prefs.setJwt(OfficerAlertService.this, null);

                    mainHandler.post(() ->
                            Toast.makeText(
                                    OfficerAlertService.this,
                                    "Phiên đăng nhập hết hạn. Vui lòng đăng nhập lại!",
                                    Toast.LENGTH_LONG
                            ).show()
                    );

                    stopSelf();
                    return;
                }

                long delay = Math.min(60_000L, 5_000L * (1L << Math.min(retryCount, 4)));
                retryCount++;

                mainHandler.postDelayed(
                        () -> {
                            String currentJwt = Prefs.getJwt(OfficerAlertService.this);
                            if (currentJwt != null) {
                                connectWebSocket(currentJwt);
                            } else {
                                stopSelf();
                            }
                        },
                        delay
                );
            }
        });
    }

    private void fetchPendingAlerts(String jwt) {
        if (jwt == null || jwt.isEmpty()) {
            return;
        }

        ApiClient.get(this)
                .getAlerts("Bearer " + jwt, "NEW")
                .enqueue(new retrofit2.Callback<List<AlertListItemDto>>() {
                    @Override
                    public void onResponse(retrofit2.Call<List<AlertListItemDto>> call,
                                           retrofit2.Response<List<AlertListItemDto>> response) {

                        if (response.code() == 401) {
                            Prefs.setJwt(OfficerAlertService.this, null);
                            stopSelf();
                            return;
                        }

                        if (!response.isSuccessful() || response.body() == null) {
                            return;
                        }

                        List<AlertListItemDto> items = response.body();

                        if (items.isEmpty()) {
                            return;
                        }

                        // Lấy cảnh báo RED mới nhất trong danh sách trả về.
                        for (int i = items.size() - 1; i >= 0; i--) {
                            AlertListItemDto item = items.get(i);

                            if (item == null) {
                                continue;
                            }

                            if (!"RED".equals(item.severity)) {
                                continue;
                            }

                            showPendingAlert(item);
                            break;
                        }
                    }

                    @Override
                    public void onFailure(retrofit2.Call<List<AlertListItemDto>> call, Throwable t) {
                        Log.w(TAG, "Không tải được cảnh báo chờ: " + t.getMessage());
                    }
                });
    }

    private void showPendingAlert(AlertListItemDto item) {
        try {
            JSONObject json = new JSONObject();

            json.put("type", "NEW_ALERT");
            json.put("alertId", item.id);
            json.put("eventType", item.eventType);
            json.put("severity", item.severity);
            json.put("domain", item.domain);
            json.put("soldierName", item.soldierName);
            json.put("serviceNumber", item.serviceNumber);
            json.put("unitName", item.unitName);
            json.put("deviceModel", item.deviceModel);
            json.put("occurredAt", item.occurredAt);

            showAlertNotification(json.toString(), json);

        } catch (Exception e) {
            Log.e(TAG, "Lỗi dựng alert từ REST", e);
        }
    }

    private void showAlertNotification(String payload, JSONObject json) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            int permission = checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS);

            if (permission != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "Chưa có quyền POST_NOTIFICATIONS. Cảnh báo có thể không hiển thị đầy đủ.");
            }
        }

        Intent fullScreenIntent = new Intent(this, AlertScreenActivity.class);
        fullScreenIntent.putExtra("payload", payload);
        fullScreenIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        try {
            startActivity(fullScreenIntent);
            Log.i(TAG, "Đã gọi startActivity cho AlertScreen");
        } catch (Exception e) {
            Log.e(TAG, "Không thể startActivity: " + e.getMessage());
        }

        PendingIntent fullScreenPendingIntent = PendingIntent.getActivity(
                this,
                0,
                fullScreenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder notificationBuilder =
                new NotificationCompat.Builder(this, "officer_alert_channel")
                        .setSmallIcon(android.R.drawable.ic_dialog_alert)
                        .setContentTitle("CẢNH BÁO VI PHẠM")
                        .setContentText("Quân nhân: " + json.optString("soldierName"))
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setCategory(NotificationCompat.CATEGORY_CALL)
                        .setFullScreenIntent(fullScreenPendingIntent, true);

        NotificationManager notificationManager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        if (notificationManager != null) {
            notificationManager.notify(1001, notificationBuilder.build());
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = getSystemService(NotificationManager.class);

            NotificationChannel ch = new NotificationChannel(
                    "officer_ws",
                    "Kết nối Cán bộ",
                    NotificationManager.IMPORTANCE_LOW
            );

            NotificationChannel alertCh = new NotificationChannel(
                    "officer_alert_channel",
                    "Cảnh báo vi phạm",
                    NotificationManager.IMPORTANCE_HIGH
            );

            alertCh.setDescription("Cảnh báo đỏ từ quân nhân");

            if (nm != null) {
                nm.createNotificationChannel(ch);
                nm.createNotificationChannel(alertCh);
            }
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

    @Override
    public void onDestroy() {
        if (webSocket != null) {
            webSocket.close(1000, "Service stopped");
        }

        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}