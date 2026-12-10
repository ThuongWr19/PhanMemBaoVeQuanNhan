package vn.quankhu.baove.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import vn.quankhu.baove.app.MainActivity;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.RegisterResponse;
import vn.quankhu.baove.app.data.BlocklistSyncManager;
import vn.quankhu.baove.app.util.Prefs;

public class WaitingApprovalActivity extends AppCompatActivity {

    private TextView tvStatusBadge, tvStatusTitle, tvStatusMessage, tvMachineCode, tvRejectReason;
    private MaterialCardView cardRejectReason;
    private Button btnCheckStatus, btnEditRegister;
    private ProgressBar progress;

    private final Handler pollHandler = new Handler(Looper.getMainLooper());

    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            if (Prefs.isReleased(WaitingApprovalActivity.this)) return;
            checkStatus(true);
            pollHandler.postDelayed(this, 15_000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_waiting_approval);

        tvStatusBadge = findViewById(R.id.tvStatusBadge);
        tvStatusTitle = findViewById(R.id.tvStatusTitle);
        tvStatusMessage = findViewById(R.id.tvStatusMessage);
        tvMachineCode = findViewById(R.id.tvMachineCode);
        tvRejectReason = findViewById(R.id.tvRejectReason);
        cardRejectReason = findViewById(R.id.cardRejectReason);
        btnCheckStatus = findViewById(R.id.btnCheckStatus);
        btnEditRegister = findViewById(R.id.btnEditRegister);
        progress = findViewById(R.id.progress);

        tvMachineCode.setText("Mã máy: " + Prefs.getMachineCode(this));
        renderStatus(Prefs.getLastStatus(this), Prefs.getLastMessage(this));

        btnCheckStatus.setOnClickListener(v -> {
            if (Prefs.isReleased(this)) {
                Toast.makeText(this, "Máy đã được phép gỡ app", Toast.LENGTH_SHORT).show();
                return;
            }
            checkStatus(false);
        });

        btnEditRegister.setOnClickListener(v -> {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
        });

        View btnSwitchOfficer = findViewById(R.id.btnSwitchOfficer);
        if (btnSwitchOfficer != null) btnSwitchOfficer.setVisibility(View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Prefs.isReleased(this)) pollHandler.post(pollTask);
    }

    @Override
    protected void onPause() {
        super.onPause();
        pollHandler.removeCallbacks(pollTask);
    }

    private void checkStatus(boolean silent) {
        String machineCode = Prefs.getMachineCode(this);
        if (machineCode == null) return;

        // Không cho server ghi đè trạng thái RELEASED
        if (Prefs.isReleased(this)) return;

        if (!silent) progress.setVisibility(View.VISIBLE);

        ApiClient.get(this).status(machineCode).enqueue(new Callback<RegisterResponse>() {
            @Override
            public void onResponse(Call<RegisterResponse> call, Response<RegisterResponse> res) {
                progress.setVisibility(View.GONE);
                if (!res.isSuccessful() || res.body() == null) return;
                if (Prefs.isReleased(WaitingApprovalActivity.this)) return;

                RegisterResponse b = res.body();
                Prefs.setLastStatus(WaitingApprovalActivity.this, b.status);
                Prefs.setLastMessage(WaitingApprovalActivity.this, b.message);

                if ("APPROVED".equals(b.status)) {
                    BlocklistSyncManager.sync(WaitingApprovalActivity.this, (ok, v, c, e) -> { });
                    Toast.makeText(WaitingApprovalActivity.this, "Hồ sơ đã được duyệt!", Toast.LENGTH_SHORT).show();
                    startActivity(new Intent(WaitingApprovalActivity.this, MainActivity.class));
                    finish();
                } else {
                    renderStatus(b.status, b.message);
                }
            }

            @Override
            public void onFailure(Call<RegisterResponse> call, Throwable t) {
                progress.setVisibility(View.GONE);
                if (!silent) {
                    Toast.makeText(WaitingApprovalActivity.this,
                            "Không kết nối được máy chủ", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void renderStatus(String status, String message) {
        tvStatusBadge.setText(status == null ? "PENDING" : status);

        if ("RELEASED".equals(status)) {
            tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.olive_700));
            tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_olive);
            tvStatusTitle.setText("Đã được phép gỡ app");
            tvStatusMessage.setText(message != null && !message.isEmpty()
                    ? message
                    : "Cấp trên đã phê duyệt kết thúc quản lý. Quyền quản trị thiết bị đã được tắt, bạn có thể gỡ cài đặt bình thường.");
            cardRejectReason.setVisibility(View.GONE);
            btnEditRegister.setVisibility(View.GONE);
            btnCheckStatus.setVisibility(View.GONE);
            return;
        }

        btnCheckStatus.setVisibility(View.VISIBLE);
        tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.amber_700));
        tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_amber);

        if ("REJECTED".equals(status)) {
            tvStatusTitle.setText("Đăng ký bị từ chối");
            tvStatusMessage.setText("Vui lòng kiểm tra lý do bên dưới và gửi lại thông tin chính xác.");
            cardRejectReason.setVisibility(View.VISIBLE);
            tvRejectReason.setText(message != null ? message : "Thông tin chưa khớp");
            btnEditRegister.setVisibility(View.VISIBLE);
        } else if ("ROSTER_MISMATCH".equals(status)) {
            tvStatusTitle.setText("Chờ xác minh quân số");
            tvStatusMessage.setText("Thông tin chưa khớp file quân số. Cán bộ đại đội sẽ kiểm tra trực tiếp.");
            cardRejectReason.setVisibility(View.GONE);
            btnEditRegister.setVisibility(View.VISIBLE);
        } else {
            tvStatusTitle.setText("Đang chờ cán bộ duyệt");
            tvStatusMessage.setText("Cán bộ đại đội đang đối chiếu ảnh chân dung và thông tin máy.");
            cardRejectReason.setVisibility(View.GONE);
            btnEditRegister.setVisibility(View.GONE);
        }
    }
}