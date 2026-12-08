package vn.quankhu.baove.app.ui;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import vn.quankhu.baove.app.OfficerAlertService;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.util.Prefs;

public class OfficerHomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Prefs.getJwt(this) == null) {
            startActivity(new Intent(this, OfficerLoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_officer_home);

        TextView tvOfficerInitials = findViewById(R.id.tvOfficerInitials);
        TextView tvOfficerName = findViewById(R.id.tvOfficerName);
        TextView tvOfficerUnit = findViewById(R.id.tvOfficerUnit);
        TextView tvJwtStatus = findViewById(R.id.tvJwtStatus);

        String name = Prefs.getOfficerName(this);
        String role = Prefs.getOfficerRole(this);

        if (name == null || name.isEmpty()) {
            name = "Cán bộ";
        }

        if (role == null || role.isEmpty()) {
            role = "CB";
        }

        tvOfficerName.setText(name);
        tvOfficerUnit.setText(role);
        tvOfficerInitials.setText(getInitials(name));
        tvJwtStatus.setText("Phiên đăng nhập cán bộ đang hoạt động.");

        // Tự động bật dịch vụ cảnh báo khi vào trang cán bộ.
        startAlertService();

        findViewById(R.id.btnStartAlertService).setOnClickListener(v -> {
            startAlertService();
        });

        findViewById(R.id.btnOpenReview).setOnClickListener(v -> {
            startActivity(new Intent(this, OfficerReviewActivity.class));
        });

        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            try {
                stopService(new Intent(this, OfficerAlertService.class));
            } catch (Exception ignored) {
            }

            Prefs.clearOfficerSession(this);

            startActivity(new Intent(this, OfficerLoginActivity.class));
            finish();
        });
    }

    private void startAlertService() {
        Intent serviceIntent = new Intent(this, OfficerAlertService.class);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent);
        } else {
            startService(serviceIntent);
        }
    }

    private String getInitials(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "CB";
        }

        String[] parts = fullName.trim().split("\\s+");

        if (parts.length == 1) {
            return parts[0].substring(0, 1).toUpperCase();
        }

        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }
}