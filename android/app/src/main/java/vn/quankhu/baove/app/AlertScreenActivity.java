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
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.ui.OfficerLoginActivity;
import vn.quankhu.baove.app.util.Prefs;

public class AlertScreenActivity extends AppCompatActivity {

    private Ringtone ringtone;
    private Vibrator vibrator;
    private long alertId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (km != null) km.requestDismissKeyguard(this, null);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON |
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }

        setContentView(R.layout.activity_alert_screen);

        TextView tvHeaderTime = findViewById(R.id.tvAlertHeaderTime);
        TextView tvTitle = findViewById(R.id.tvAlertTitle);
        TextView tvInitials = findViewById(R.id.tvSoldierInitials);
        TextView tvName = findViewById(R.id.tvSoldierName);
        TextView tvUnit = findViewById(R.id.tvSoldierUnit);
        TextView tvDevice = findViewById(R.id.tvDeviceInfo);
        TextView tvDomain = findViewById(R.id.tvDomainInfo);
        TextView tvServiceNo = findViewById(R.id.tvViolationHint);

        String payloadStr = getIntent().getStringExtra("payload");
        try {
            JSONObject json = new JSONObject(payloadStr);
            alertId = json.optLong("alertId");
            String soldierName = json.optString("soldierName", "Quân nhân");
            String unitName = json.optString("unitName", "");
            String eventType = json.optString("eventType", "");
            String domain = json.optString("domain", "");
            String deviceModel = json.optString("deviceModel", "");
            String serviceNumber = json.optString("serviceNumber", "");
            String occurredAt = json.optString("occurredAt", "");

            String timePart = occurredAt.length() >= 16 ? occurredAt.substring(11, 16) : "--:--";
            tvHeaderTime.setText("CẢNH BÁO ĐỎ · " + timePart);
            tvTitle.setText(mapEventTitle(eventType));
            tvInitials.setText(soldierName.isEmpty() ? "QN" : soldierName.substring(0, 1).toUpperCase());
            tvName.setText(soldierName);
            tvUnit.setText(unitName);
            tvDevice.setText(deviceModel);
            tvDomain.setText((domain == null || domain.equals("null") || domain.isEmpty()) ? "Can thiệp hệ thống" : domain);
            tvServiceNo.setText(serviceNumber);
        } catch (Exception ignored) {}

        playAlarmAndVibrate();

        findViewById(R.id.btnAck).setOnClickListener(v -> {
            stopAlarmAndVibrate();
            sendAction(alertId, false, null, null);
        });

        findViewById(R.id.btnConfiscate).setOnClickListener(v -> {
            stopAlarmAndVibrate();
            showConfiscateDialog();
        });

        findViewById(R.id.btnCallSoldier).setOnClickListener(v -> {
            stopAlarmAndVibrate();
            startActivity(new Intent(Intent.ACTION_DIAL));
        });
    }

    private String mapEventTitle(String type) {
        switch (type) {
            case "DELIBERATE_ACCESS": return "Cố tình truy cập web cấm";
            case "VPN_OFF": return "Tắt VPN chặn web";
            case "ADMIN_OFF": return "Tắt quyền quản trị thiết bị";
            case "HEARTBEAT_LOST_15": return "Mất liên lạc > 15 phút";
            default: return type;
        }
    }

    private void showConfiscateDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 12);

        final EditText etForm = new EditText(this);
        etForm.setHint("Hình thức xử lý (VD: Tịch thu thiết bị)");
        layout.addView(etForm);

        final EditText etNote = new EditText(this);
        etNote.setHint("Ghi chú thêm");
        layout.addView(etNote);

        new AlertDialog.Builder(this)
                .setTitle("Ghi nhận đã thu máy")
                .setView(layout)
                .setPositiveButton("Xác nhận", (d, w) -> {
                    String form = etForm.getText().toString().trim();
                    String note = etNote.getText().toString().trim();
                    if (form.isEmpty()) form = "Tịch thu thiết bị";
                    sendAction(alertId, true, form, note);
                })
                .setNegativeButton("Hủy", (d, w) -> playAlarmAndVibrate())
                .setCancelable(false)
                .show();
    }

    private void sendAction(long id, boolean isConfiscate, String form, String note) {
        String bearerJwt = "Bearer " + Prefs.getJwt(this);
        Map<String, String> body = new HashMap<>();
        if (note != null) body.put("note", note);
        if (isConfiscate) {
            body.put("confiscatedAt", Instant.now().toString());
            body.put("handlingForm", form);
        }

        Call<Void> call = isConfiscate
                ? ApiClient.get(this).confiscateAlert(bearerJwt, id, body)
                : ApiClient.get(this).ackAlert(bearerJwt, id, body);

        call.enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(AlertScreenActivity.this, "Đã ghi nhận xử lý", Toast.LENGTH_SHORT).show();
                    finish();
                } else if (response.code() == 401) {
                    Prefs.setJwt(AlertScreenActivity.this, null);
                    startActivity(new Intent(AlertScreenActivity.this, OfficerLoginActivity.class));
                    finish();
                } else {
                    Toast.makeText(AlertScreenActivity.this, "Lỗi: HTTP " + response.code(), Toast.LENGTH_SHORT).show();
                    finish();
                }
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(AlertScreenActivity.this, "Lỗi mạng: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void playAlarmAndVibrate() {
        try {
            Uri alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (alarmUri == null) alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            ringtone = RingtoneManager.getRingtone(this, alarmUri);
            ringtone.setStreamType(AudioManager.STREAM_ALARM);
            ringtone.play();
        } catch (Exception ignored) {}

        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null && vibrator.hasVibrator()) {
            long[] pattern = {0, 1000, 500, 1000, 500, 1000};
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
            } else {
                vibrator.vibrate(pattern, 0);
            }
        }
    }

    private void stopAlarmAndVibrate() {
        if (ringtone != null && ringtone.isPlaying()) ringtone.stop();
        if (vibrator != null) vibrator.cancel();
    }

    @Override
    protected void onDestroy() {
        stopAlarmAndVibrate();
        super.onDestroy();
    }
}