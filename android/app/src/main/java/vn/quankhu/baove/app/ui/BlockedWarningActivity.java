package vn.quankhu.baove.app.ui;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.data.EventQueue;
import vn.quankhu.baove.app.util.Prefs;

public class BlockedWarningActivity extends AppCompatActivity {

    private CountDownTimer timer;
    private TextView tvCountdown2Min;
    private ProgressBar pbCountdown;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_blocked_warning);

        String domain = getIntent().getStringExtra("domain");
        String category = getIntent().getStringExtra("category");
        long occurredAtMs = getIntent().getLongExtra("occurredAtMs", 0L);

        if (domain == null || domain.isEmpty()) domain = Prefs.getLastBlockedDomain(this);
        if (category == null || category.isEmpty()) category = Prefs.getLastBlockedCategory(this);
        if (occurredAtMs == 0L) occurredAtMs = Prefs.getLastBlockedMs(this);
        if (occurredAtMs == 0L) occurredAtMs = System.currentTimeMillis();

        TextView tvDomain = findViewById(R.id.tvBlockedDomain);
        TextView tvCat = findViewById(R.id.tvBlockedCategory);
        TextView tvTime = findViewById(R.id.tvBlockedTime);
        tvCountdown2Min = findViewById(R.id.tvCountdown2Min);
        pbCountdown = findViewById(R.id.pbCountdown);

        tvDomain.setText(domain);
        tvCat.setText(category);
        tvTime.setText(new SimpleDateFormat("HH:mm · dd/MM/yyyy", Locale.getDefault()).format(new Date(occurredAtMs)));

        long elapsed = System.currentTimeMillis() - occurredAtMs;
        long remaining = Math.max(0L, 120_000L - elapsed);

        startCountdown(remaining);

        final String finalDomain = domain;
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnFalsePositive).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Báo chặn nhầm")
                        .setMessage("Gửi tên miền '" + finalDomain + "' để cán bộ đại đội xem xét?")
                        .setPositiveButton("Gửi báo cáo", (d, w) -> {
                            EventQueue.enqueue(this, "BLOCKED_VISIT", "RECORD", finalDomain, null,
                                    "{\"falsePositiveReport\":true}");
                            Prefs.appendPersonalEvent(this, "• Đã báo chặn nhầm: " + finalDomain);
                            Toast.makeText(this, "Đã gửi báo cáo chặn nhầm tới cán bộ", Toast.LENGTH_SHORT).show();
                            finish();
                        })
                        .setNegativeButton("Hủy", null)
                        .show()
        );
    }

    private void startCountdown(long millis) {
        if (millis <= 0) {
            tvCountdown2Min.setText("00:00");
            return;
        }
        timer = new CountDownTimer(millis, 1000) {
            @Override
            public void onTick(long left) {
                int sec = (int) (left / 1000);
                tvCountdown2Min.setText(String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60));
                pbCountdown.setProgress(sec);
            }
            @Override
            public void onFinish() {
                tvCountdown2Min.setText("00:00");
                pbCountdown.setProgress(0);
            }
        }.start();
    }

    @Override
    protected void onDestroy() {
        if (timer != null) timer.cancel();
        super.onDestroy();
    }
}