package vn.quankhu.baove.app;

import android.app.KeyguardManager;
import android.content.Context;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.util.Prefs;

public class AlertScreenActivity extends AppCompatActivity {

    private Ringtone ringtone;
    private Vibrator vibrator;
    private long alertId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Bật sáng màn hình và hiển thị trên màn hình khóa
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

        TextView tvInfo = findViewById(R.id.tvInfo);
        Button btnAck = findViewById(R.id.btnAck);
        Button btnConfiscate = findViewById(R.id.btnConfiscate);

        String payloadStr = getIntent().getStringExtra("payload");
        String bearerJwt = "Bearer " + Prefs.getJwt(this);

        try {
            JSONObject json = new JSONObject(payloadStr);
            alertId = json.optLong("alertId");
            String soldierName = json.optString("soldierName");
            String unitName = json.optString("unitName");
            String eventType = json.optString("eventType");
            String domain = json.optString("domain");

            tvInfo.setText("Quân nhân: " + soldierName + "\n" +
                    "Đơn vị: " + unitName + "\n" +
                    "Hành vi: " + eventType + "\n" +
                    "Tên miền: " + domain);
        } catch (Exception e) {
            tvInfo.setText("Lỗi đọc dữ liệu cảnh báo");
        }

        playAlarmAndVibrate();

        btnAck.setOnClickListener(v -> sendAction("/api/cb1/alerts/" + alertId + "/ack", false));
        btnConfiscate.setOnClickListener(v -> sendAction("/api/cb1/alerts/" + alertId + "/confiscate", true));
    }

    private void sendAction(String path, boolean isConfiscate) {
        stopAlarmAndVibrate();
        String bearerJwt = "Bearer " + Prefs.getJwt(this);
        Map<String, String> body = new HashMap<>();
        body.put("note", "Xử lý từ App Cán bộ");
        if (isConfiscate) body.put("handlingForm", "Tịch thu thiết bị");

        // Gọi API bằng Retrofit (truyền động endpoint)
        // Để đơn giản, ta dùng OkHttp trực tiếp hoặc ApiClient custom.
        // Ở đây dùng tạm ApiClient có sẵn.
        Call<Void> call;
        if (isConfiscate) {
            call = ApiClient.get(this).confiscateAlert(bearerJwt, alertId, body);
        } else {
            call = ApiClient.get(this).ackAlert(bearerJwt, alertId, body);
        }

        call.enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                Toast.makeText(AlertScreenActivity.this, "Đã gửi xử lý thành công", Toast.LENGTH_SHORT).show();
                finish();
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(AlertScreenActivity.this, "Lỗi mạng!", Toast.LENGTH_SHORT).show();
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
            long[] pattern = {0, 1000, 500, 1000, 500, 1000}; // Rung theo nhịp
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0)); // 0 = lặp lại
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