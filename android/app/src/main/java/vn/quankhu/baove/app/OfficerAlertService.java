package vn.quankhu.baove.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import androidx.core.app.NotificationCompat;

import org.json.JSONObject;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import vn.quankhu.baove.app.util.Prefs;

public class OfficerAlertService extends Service {
    private static final String TAG = "OfficerAlertService";
    private static final String CHANNEL_ID = "officer_ws";
    private static final int NOTI_ID = 999;
    private static final long RECONNECT_DELAY_MS = 5000;

    // Dùng chung cho toàn bộ vòng đời Service, KHÔNG tạo lại mỗi lần kết nối
    private OkHttpClient wsClient;
    private WebSocket socket;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable reconnectRunnable;

    private String lastJwt;
    private boolean isDestroyed = false;
    private boolean isConnecting = false; // Cờ chống gọi chồng chéo

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();

        // Khởi tạo OkHttpClient 1 LẦN DUY NHẤT
        wsClient = new OkHttpClient.Builder()
                .pingInterval(30, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS) // Keep alive
                .build();

        Log.i(TAG, "Service created & OkHttpClient initialized");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // 1. Lên Foreground ngay lập tức
        startForeground(NOTI_ID, buildForegroundNotification());

        // 2. Lấy JWT
        String jwt = (intent != null) ? intent.getStringExtra("jwt") : null;
        if (jwt == null || jwt.isEmpty()) {
            jwt = Prefs.getJwt(this);
        }

        if (jwt == null || jwt.isEmpty()) {
            Log.w(TAG, "No JWT, stopping service");
            stopSelf();
            return START_NOT_STICKY;
        }

        lastJwt = jwt;

        // 3. Kết nối (có cơ chế chống chồng chéo)
        ensureConnected(jwt);

        return START_STICKY;
    }

    /**
     * Chỉ kết nối nếu chưa có kết nối nào đang hoạt động.
     * Tránh việc Activity gọi startService nhiều lần tạo ra hàng loạt socket ma.
     */
    private synchronized void ensureConnected(String jwt) {
        if (isConnecting) {
            Log.d(TAG, "Already connecting, skip...");
            return;
        }
        if (socket != null) {
            // OkHttp WebSocket không có isOpen(), nhưng nếu chưa bị cancel/close thì ta coi như đang sống
            // Cách an toàn: cứ thử kết nối lại nếu nghi ngờ, nhưng ở đây ta tin tưởng state
            Log.d(TAG, "Socket already exists, skip...");
            return;
        }
        connectWebSocket(jwt);
    }

    private void connectWebSocket(String jwt) {
        isConnecting = true;

        // Hủy lịch reconnect cũ (nếu có)
        if (reconnectRunnable != null) {
            mainHandler.removeCallbacks(reconnectRunnable);
        }

        try {
            String baseUrl = Prefs.getBaseUrl(this);
            if (baseUrl == null) {
                Log.e(TAG, "Base URL is null");
                isConnecting = false;
                return;
            }
            String wsUrl = baseUrl.replace("http", "ws") + "/ws/alerts?token=" + jwt;
            Log.i(TAG, "Connecting to " + wsUrl);

            Request request = new Request.Builder().url(wsUrl).build();

            socket = wsClient.newWebSocket(request, new WebSocketListener() {
                @Override
                public void onOpen(WebSocket webSocket, Response response) {
                    isConnecting = false;
                    Log.i(TAG, "WebSocket CONNECTED, code=" + response.code());
                    mainHandler.post(() -> Toast.makeText(OfficerAlertService.this,
                            "Đã kết nối máy chủ cảnh báo", Toast.LENGTH_SHORT).show());
                }

                @Override
                public void onMessage(WebSocket webSocket, String text) {
                    Log.i(TAG, "Nhận tin nhắn: " + text);
                    handleMessage(text);
                }

                @Override
                public void onClosing(WebSocket webSocket, int code, String reason) {
                    Log.w(TAG, "WebSocket CLOSING: " + code + " " + reason);
                    webSocket.close(1000, null);
                }

                @Override
                public void onClosed(WebSocket webSocket, int code, String reason) {
                    isConnecting = false;
                    socket = null; // Xóa reference để lần sau ensureConnected cho phép nối lại
                    Log.w(TAG, "WebSocket CLOSED: " + code + " " + reason);

                    if (code == 1008 || code == 1002 || code == 4001 || code == 4003) {
                        Log.e(TAG, "Lỗi xác thực, dừng service");
                        Prefs.setJwt(OfficerAlertService.this, null);
                        stopSelf();
                        return;
                    }

                    if (!isDestroyed) scheduleReconnect();
                }

                @Override
                public void onFailure(WebSocket webSocket, Throwable t, Response response) {
                    isConnecting = false;
                    socket = null;
                    Log.e(TAG, "WebSocket FAILURE: " + t.getMessage());

                    if (response != null && response.code() == 401) {
                        Prefs.setJwt(OfficerAlertService.this, null);
                        stopSelf();
                        return;
                    }

                    if (!isDestroyed) scheduleReconnect();
                }
            });
        } catch (Exception e) {
            isConnecting = false;
            socket = null;
            Log.e(TAG, "Exception in connectWebSocket", e);
            scheduleReconnect();
        }
    }

    private void scheduleReconnect() {
        if (isDestroyed || lastJwt == null) return;
        Log.i(TAG, "Scheduling reconnect in " + (RECONNECT_DELAY_MS / 1000) + "s");

        reconnectRunnable = () -> {
            if (!isDestroyed && lastJwt != null) {
                // Reset socket về null để ép buộc kết nối lại
                socket = null;
                connectWebSocket(lastJwt);
            }
        };
        mainHandler.postDelayed(reconnectRunnable, RECONNECT_DELAY_MS);
    }

    private void handleMessage(String message) {
        try {
            JSONObject json = new JSONObject(message);
            String type = json.optString("type");
            String severity = json.optString("severity");

            boolean isRed = "RED".equalsIgnoreCase(severity);
            boolean isAlert = "NEW_ALERT".equals(type) || "ESCALATED_TO_CB2".equals(type) || "REMINDER_5MIN".equals(type);

            if (isRed && isAlert) {
                Intent intent = new Intent(this, AlertScreenActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                intent.putExtra("alert_json", json.toString());
                startActivity(intent);
            }
        } catch (Exception e) {
            Log.e(TAG, "Parse JSON error", e);
        }
    }

    private Notification buildForegroundNotification() {
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Bảo vệ quân nhân")
                .setContentText("Đang giám sát vi phạm...")
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setOngoing(true)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Kết nối Cán bộ", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    @Override
    public void onDestroy() {
        isDestroyed = true;
        if (reconnectRunnable != null) mainHandler.removeCallbacks(reconnectRunnable);
        if (socket != null) {
            socket.close(1000, "Service destroyed");
            socket = null;
        }
        // KHÔNG shutdown wsClient.dispatcher() ở đây nếu muốn tái sử dụng,
        // nhưng vì Service chết nên OS sẽ dọn dẹp.
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}