package vn.quankhu.baove.app;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.ui.OfficerLoginActivity;
import vn.quankhu.baove.app.util.Prefs;

/**
 * Màn hình cảnh báo đỏ full-screen.
 * Đọc payload JSON từ WebSocket và gọi API ack/confiscate.
 */
public class AlertScreenActivity extends AppCompatActivity {

    private static final String TAG = "AlertScreen";

    private TextView tvTitle, tvTime, tvInitials, tvName, tvUnit, tvDevice, tvDomain, tvServiceNo;

    private Ringtone ringtone;
    private Vibrator vibrator;

    // SỬA LỖI: đọc đúng key "alertId" từ payload
    private long alertId = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Full-screen + bật màn hình khi khóa
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);

        setContentView(R.layout.activity_alert_screen);

        tvTitle = findViewById(R.id.tvAlertTitle);
        tvTime = findViewById(R.id.tvAlertTime);
        tvInitials = findViewById(R.id.tvAlertInitials);
        tvName = findViewById(R.id.tvAlertName);
        tvUnit = findViewById(R.id.tvAlertUnit);
        tvDevice = findViewById(R.id.tvAlertDevice);
        tvDomain = findViewById(R.id.tvAlertDomain);
        tvServiceNo = findViewById(R.id.tvAlertServiceNo);

        String jsonStr = getIntent().getStringExtra("alert_json");
        if (jsonStr == null || jsonStr.isEmpty()) {
            Toast.makeText(this, "Không có dữ liệu cảnh báo", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        try {
            JSONObject json = new JSONObject(jsonStr);

            // ===== ĐỌC ĐÚNG KEY "alertId" (KHÔNG PHẢI "id") =====
            alertId = json.optLong("alertId", 0);
            if (alertId == 0) {
                // Fallback: một số payload cũ có thể dùng key "id"
                alertId = json.optLong("id", 0);
            }

            String eventType = json.optString("eventType", "VIOLATION");
            String severity = json.optString("severity", "RED");
            String domain = json.optString("domain", "");
            String soldierName = json.optString("soldierName", "");
            String serviceNumber = json.optString("serviceNumber", "");
            String unitName = json.optString("unitName", "");
            String deviceModel = json.optString("deviceModel", "");
            String occurredAt = json.optString("occurredAt", "");

            // Hiển thị thời gian
            String timePart = formatTime(occurredAt);
            tvTime.setText("CẢNH BÁO ĐỎ · " + timePart);
            tvTitle.setText(mapEventTitle(eventType));
            tvInitials.setText(soldierName.isEmpty() ? "QN"
                    : soldierName.substring(0, 1).toUpperCase());
            tvName.setText(soldierName);
            tvUnit.setText(unitName);
            tvDevice.setText(deviceModel);
            tvDomain.setText((domain == null || domain.equals("null") || domain.isEmpty())
                    ? "Can thiệp hệ thống" : domain);
            tvServiceNo.setText(serviceNumber);

            android.util.Log.i(TAG, "Loaded alertId=" + alertId + " type=" + eventType);
        } catch (Exception e) {
            android.util.Log.e(TAG, "Parse alert_json failed", e);
        }

        playAlarmAndVibrate();

        // Nút XÁC NHẬN (ACK)
        findViewById(R.id.btnAck).setOnClickListener(v -> sendAck());

        // Nút THU MÁY (CONFISCATE) — nếu layout có
        int confiscateBtnId = getResources().getIdentifier(
                "btnConfiscate", "id", getPackageName());
        if (confiscateBtnId != 0) {
            findViewById(confiscateBtnId).setOnClickListener(v -> sendConfiscate());
        }

        // Nút BỎ QUA (DISMISS) — nếu layout có
        int dismissBtnId = getResources().getIdentifier(
                "btnDismiss", "id", getPackageName());
        if (dismissBtnId != 0) {
            findViewById(dismissBtnId).setOnClickListener(v -> {
                stopAlarmAndVibrate();
                finish();
            });
        }
    }

    // ==================================================================
    // GỌI API ACK / CONFISCATE
    // ==================================================================

    private void sendAck() {
        if (alertId == 0) {
            Toast.makeText(this, "Không xác định được alert ID", Toast.LENGTH_SHORT).show();
            stopAlarmAndVibrate();
            finish();
            return;
        }
        String jwt = Prefs.getJwt(this);
        if (jwt == null) {
            Prefs.setJwt(this, null);
            startActivity(new Intent(this, OfficerLoginActivity.class));
            finish();
            return;
        }

        android.util.Log.i(TAG, "Gọi ACK alertId=" + alertId);
        java.util.Map<String, String> body = new java.util.HashMap<>();

        ApiClient.get(this).ackAlert("Bearer " + jwt, alertId, body)
                .enqueue(new retrofit2.Callback<Void>() {
                    @Override
                    public void onResponse(retrofit2.Call<Void> call,
                                           retrofit2.Response<Void> res) {
                        runOnUiThread(() -> {
                            stopAlarmAndVibrate();
                            Toast.makeText(AlertScreenActivity.this,
                                    res.isSuccessful()
                                            ? "Đã xác nhận cảnh báo #" + alertId
                                            : "Ack lỗi HTTP " + res.code(),
                                    Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    }

                    @Override
                    public void onFailure(retrofit2.Call<Void> call, Throwable t) {
                        runOnUiThread(() -> Toast.makeText(AlertScreenActivity.this,
                                "Lỗi mạng: " + t.getMessage(), Toast.LENGTH_SHORT).show());
                    }
                });
    }

    private void sendConfiscate() {
        if (alertId == 0) {
            Toast.makeText(this, "Không xác định được alert ID", Toast.LENGTH_SHORT).show();
            return;
        }
        String jwt = Prefs.getJwt(this);
        if (jwt == null) return;

        // ===== SỬA: dùng Map<String, String> thay vì Map<String, Object> =====
        java.util.Map<String, String> body = new java.util.HashMap<>();
        body.put("confiscatedAt", java.time.Instant.now().toString());
        body.put("handlingForm", "TREN_TUAN_LE");
        body.put("note", "Thu máy qua app cán bộ");

        ApiClient.get(this).confiscateAlert("Bearer " + jwt, alertId, body)
                .enqueue(new retrofit2.Callback<Void>() {
                    @Override
                    public void onResponse(retrofit2.Call<Void> call,
                                           retrofit2.Response<Void> res) {
                        runOnUiThread(() -> {
                            stopAlarmAndVibrate();
                            Toast.makeText(AlertScreenActivity.this,
                                    res.isSuccessful()
                                            ? "Đã ghi nhận thu máy #" + alertId
                                            : "Thu máy lỗi HTTP " + res.code(),
                                    Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    }

                    @Override
                    public void onFailure(retrofit2.Call<Void> call, Throwable t) {
                        runOnUiThread(() -> Toast.makeText(AlertScreenActivity.this,
                                "Lỗi mạng: " + t.getMessage(), Toast.LENGTH_SHORT).show());
                    }
                });
    }

    // ==================================================================
    // ÂM THANH + RUNG
    // ==================================================================

    private void playAlarmAndVibrate() {
        try {
            Uri alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (alarmUri == null) {
                alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            }
            if (alarmUri != null) {
                ringtone = RingtoneManager.getRingtone(getApplicationContext(), alarmUri);
                if (ringtone != null) {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                        ringtone.setStreamType(AudioManager.STREAM_ALARM);
                    }
                    ringtone.play();
                }
            }
        } catch (Exception e) {
            android.util.Log.w(TAG, "Ringtone fail: " + e.getMessage());
        }

        try {
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                long[] pattern = {0, 500, 200, 500, 200, 500};
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
                } else {
                    vibrator.vibrate(pattern, 0);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void stopAlarmAndVibrate() {
        if (ringtone != null && ringtone.isPlaying()) ringtone.stop();
        if (vibrator != null) vibrator.cancel();
    }

    // ==================================================================
    // TIỆN ÍCH
    // ==================================================================

    private String mapEventTitle(String eventType) {
        if (eventType == null) return "VI PHẠM";
        switch (eventType) {
            case "DELIBERATE_ACCESS": return "CỐ TÌNH TRUY CẬP WEB CẤM";
            case "VPN_OFF": return "TẮT VPN BẢO VỆ";
            case "HEARTBEAT_LOST_15": return "MẤT KẾT NỐI 15 PHÚT";
            case "PROTECT_LATE_60": return "QUÂN NHÂN VỀ MUỘN 60 PHÚT";
            case "ADMIN_REMOVED": return "GỠ QUYỀN QUẢN TRỊ";
            default: return "VI PHẠM: " + eventType;
        }
    }

    private String formatTime(String iso) {
        try {
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            in.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = in.parse(iso.replace("Z", "").split("\\.")[0]);
            SimpleDateFormat out = new SimpleDateFormat("HH:mm dd/MM", Locale.US);
            out.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
            return d == null ? iso : out.format(d);
        } catch (Exception e) {
            return iso;
        }
    }

    @Override
    protected void onDestroy() {
        stopAlarmAndVibrate();
        super.onDestroy();
    }
}