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
import android.text.InputType;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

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

        TextView tvInfo = findViewById(R.id.tvInfo);
        Button btnAck = findViewById(R.id.btnAck);
        Button btnConfiscate = findViewById(R.id.btnConfiscate);

        String payloadStr = getIntent().getStringExtra("payload");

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

        // Nút Đã nhận (Không cần nhập ghi chú)
        btnAck.setOnClickListener(v -> {
            stopAlarmAndVibrate();
            sendAction(alertId, false, null, null);
        });

        // Nút Thu máy (Hiện Dialog nhập lý do)
        btnConfiscate.setOnClickListener(v -> {
            stopAlarmAndVibrate();
            showConfiscateDialog();
        });
    }

    // Hàm hiện Dialog nhập lý do/hình thức xử lý
    private void showConfiscateDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Ghi nhận thu máy");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 20, 50, 20);

        final EditText etForm = new EditText(this);
        etForm.setHint("Hình thức xử lý (VD: Tịch thu 1 tuần)");
        layout.addView(etForm);

        final EditText etNote = new EditText(this);
        etNote.setHint("Ghi chú thêm");
        layout.addView(etNote);

        builder.setView(layout);

        builder.setPositiveButton("Xác nhận", (dialog, which) -> {
            String form = etForm.getText().toString().trim();
            String note = etNote.getText().toString().trim();
            if (form.isEmpty()) form = "Tịch thu thiết bị"; // Mặc định nếu bỏ trống
            sendAction(alertId, true, form, note);
        });
        builder.setNegativeButton("Hủy", (dialog, which) -> playAlarmAndVibrate()); // Bật lại chuông nếu hủy
        builder.setCancelable(false);
        builder.show();
    }

    private void sendAction(long id, boolean isConfiscate, String form, String note) {
        String bearerJwt = "Bearer " + Prefs.getJwt(this);
        Map<String, String> body = new HashMap<>();

        if (note != null) body.put("note", note);
        if (isConfiscate) {
            body.put("confiscatedAt", new java.util.Date().toInstant().toString());
            body.put("handlingForm", form);
        }

        Call<Void> call = isConfiscate
                ? ApiClient.get(this).confiscateAlert(bearerJwt, id, body)
                : ApiClient.get(this).ackAlert(bearerJwt, id, body);

        call.enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(AlertScreenActivity.this, "Đã gửi xử lý thành công", Toast.LENGTH_SHORT).show();
                    finish();
                } else if (response.code() == 401) {
                    // XỬ LÝ LỖI HẾT HẠN JWT
                    Prefs.setJwt(AlertScreenActivity.this, null);
                    Toast.makeText(AlertScreenActivity.this, "Phiên đăng nhập hết hạn. Vui lòng đăng nhập lại!", Toast.LENGTH_LONG).show();
                    startActivity(new Intent(AlertScreenActivity.this, OfficerLoginActivity.class));
                    finish();
                } else {
                    Toast.makeText(AlertScreenActivity.this, "Lỗi: " + response.code(), Toast.LENGTH_SHORT).show();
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