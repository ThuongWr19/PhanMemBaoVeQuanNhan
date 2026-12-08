// android/app/src/main/java/vn/quankhu/baove/app/ui/OfficerReviewActivity.java
package vn.quankhu.baove.app.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.RegisterResponse;
import vn.quankhu.baove.app.api.dto.RegistrationListItemDto;
import vn.quankhu.baove.app.util.Prefs;

public class OfficerReviewActivity extends AppCompatActivity {
    private TextView tvReviewSummary, tvQrResultTitle, tvQrResultDetail, tvEmptyList;
    private ProgressBar pbInstallRate, progress;
    private MaterialCardView cardQrResult;
    private LinearLayout llListContainer;
    private EditText etManualCode;
    private MaterialButton tabPending, tabMismatch, tabApproved;
    private String currentStatus = "PENDING";
    private ActivityResultLauncher<ScanOptions> qrLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_review);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvReviewSummary = findViewById(R.id.tvReviewSummary);
        pbInstallRate = findViewById(R.id.pbInstallRate);
        cardQrResult = findViewById(R.id.cardQrResult);
        tvQrResultTitle = findViewById(R.id.tvQrResultTitle);
        tvQrResultDetail = findViewById(R.id.tvQrResultDetail);
        llListContainer = findViewById(R.id.llListContainer);
        tvEmptyList = findViewById(R.id.tvEmptyList);
        progress = findViewById(R.id.progress);
        etManualCode = findViewById(R.id.etManualCode);
        tabPending = findViewById(R.id.tabPending);
        tabMismatch = findViewById(R.id.tabMismatch);
        tabApproved = findViewById(R.id.tabApproved);

        qrLauncher = registerForActivityResult(new ScanContract(), result -> {
            if (result.getContents() != null) {
                verifyMachineCode(result.getContents().trim());
            }
        });

        findViewById(R.id.btnScanQr).setOnClickListener(v -> {
            ScanOptions opt = new ScanOptions();
            opt.setPrompt("Đưa camera vào mã QR trên máy quân nhân");
            opt.setBeepEnabled(true);
            opt.setOrientationLocked(true);
            qrLauncher.launch(opt);
        });

        findViewById(R.id.btnVerifyCode).setOnClickListener(v -> {
            String code = etManualCode.getText().toString().trim();
            if (!code.isEmpty()) verifyMachineCode(code);
        });

        tabPending.setOnClickListener(v -> switchTab("PENDING"));
        tabMismatch.setOnClickListener(v -> switchTab("ROSTER_MISMATCH"));
        tabApproved.setOnClickListener(v -> switchTab("APPROVED"));

        switchTab("PENDING");
    }

    private void switchTab(String status) {
        currentStatus = status;
        styleTab(tabPending, "PENDING".equals(status));
        styleTab(tabMismatch, "ROSTER_MISMATCH".equals(status));
        styleTab(tabApproved, "APPROVED".equals(status));
        loadList();
    }

    private void styleTab(MaterialButton btn, boolean active) {
        if (active) {
            btn.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.olive_700));
            btn.setTextColor(ContextCompat.getColor(this, R.color.white));
        } else {
            btn.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.white));
            btn.setTextColor(ContextCompat.getColor(this, R.color.olive_700));
        }
    }

    private void loadList() {
        String jwt = Prefs.getJwt(this);
        if (jwt == null) {
            finish();
            return;
        }

        progress.setVisibility(View.VISIBLE);
        llListContainer.removeAllViews();
        tvEmptyList.setVisibility(View.GONE);

        ApiClient.get(this).getRegistrations("Bearer " + jwt, currentStatus)
                .enqueue(new Callback<List<RegistrationListItemDto>>() {
                    @Override
                    public void onResponse(Call<List<RegistrationListItemDto>> call,
                                           Response<List<RegistrationListItemDto>> res) {
                        progress.setVisibility(View.GONE);
                        if (!res.isSuccessful() || res.body() == null) {
                            Toast.makeText(OfficerReviewActivity.this,
                                    "Lỗi tải danh sách (" + res.code() + ")", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        List<RegistrationListItemDto> items = res.body();
                        tvReviewSummary.setText("Danh sách " + currentStatus + ": " + items.size() + " hồ sơ");
                        pbInstallRate.setProgress("APPROVED".equals(currentStatus) ? 100 : 50);

                        if (items.isEmpty()) {
                            tvEmptyList.setVisibility(View.VISIBLE);
                            return;
                        }
                        for (RegistrationListItemDto item : items) {
                            addItemCard(item);
                        }
                    }

                    @Override
                    public void onFailure(Call<List<RegistrationListItemDto>> call, Throwable t) {
                        progress.setVisibility(View.GONE);
                        Toast.makeText(OfficerReviewActivity.this,
                                "Lỗi mạng: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void addItemCard(RegistrationListItemDto item) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = 16;
        card.setLayoutParams(lp);
        card.setRadius(24f);
        card.setStrokeWidth(2);
        card.setStrokeColor(ContextCompat.getColor(this, R.color.border_subtle));
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.white));

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(32, 24, 32, 24);

        TextView title = new TextView(this);
        title.setText(item.soldierName + " (" + item.serviceNumber + ")");
        title.setTextSize(15f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));

        TextView sub = new TextView(this);
        sub.setText(item.unitName + " · " + item.deviceModel + (item.rosterMatch ? " · Khớp QS" : " · Không khớp QS"));
        sub.setTextSize(12f);
        sub.setTextColor(ContextCompat.getColor(this, item.rosterMatch ? R.color.text_secondary : R.color.amber_700));

        inner.addView(title);
        inner.addView(sub);

        // Hiển thị nút Duyệt / Từ chối nếu hồ sơ chưa được xử lý
        if (!"APPROVED".equals(item.status) && !"REJECTED".equals(item.status)) {
            LinearLayout buttonRow = new LinearLayout(this);
            buttonRow.setOrientation(LinearLayout.HORIZONTAL);
            buttonRow.setPadding(0, 16, 0, 0);

            // --- SỬA LỖI: Chuyển đổi 10dp sang pixels ---
            int radiusPx = (int) android.util.TypedValue.applyDimension(
                    android.util.TypedValue.COMPLEX_UNIT_DIP, 10, getResources().getDisplayMetrics());

            MaterialButton btnApprove = new MaterialButton(this);
            btnApprove.setText("✓ Duyệt");
            btnApprove.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.olive_700));
            btnApprove.setTextColor(ContextCompat.getColor(this, R.color.white));
            btnApprove.setCornerRadius(radiusPx); // Dùng giá trị pixels
            btnApprove.setOnClickListener(v -> approveRegistration(item.id, item.soldierName));

            LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            btnLp.setMargins(0, 0, 8, 0);
            buttonRow.addView(btnApprove, btnLp);

            MaterialButton btnReject = new MaterialButton(this);
            btnReject.setText("✗ Từ chối");
            btnReject.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.white));
            btnReject.setTextColor(ContextCompat.getColor(this, R.color.red_600));
            btnReject.setStrokeColor(ContextCompat.getColorStateList(this, R.color.red_100));
            btnReject.setStrokeWidth(2);
            btnReject.setCornerRadius(radiusPx); // Dùng giá trị pixels
            btnReject.setOnClickListener(v -> showRejectDialog(item.id, item.soldierName));

            LinearLayout.LayoutParams btnLp2 = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            btnLp2.setMargins(8, 0, 0, 0);
            buttonRow.addView(btnReject, btnLp2);

            inner.addView(buttonRow);
        }

        card.addView(inner);
        llListContainer.addView(card);
    }

    private void approveRegistration(long regId, String soldierName) {
        String jwt = Prefs.getJwt(this);
        if (jwt == null) return;

        progress.setVisibility(View.VISIBLE);
        ApiClient.get(this).approveRegistration("Bearer " + jwt, regId)
                .enqueue(new Callback<RegistrationListItemDto>() {
                    @Override
                    public void onResponse(Call<RegistrationListItemDto> call,
                                           Response<RegistrationListItemDto> res) {
                        progress.setVisibility(View.GONE);
                        if (res.isSuccessful()) {
                            Toast.makeText(OfficerReviewActivity.this,
                                    "Đã duyệt: " + soldierName, Toast.LENGTH_SHORT).show();
                            loadList();
                        } else {
                            Toast.makeText(OfficerReviewActivity.this,
                                    "Lỗi duyệt: HTTP " + res.code(), Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<RegistrationListItemDto> call, Throwable t) {
                        progress.setVisibility(View.GONE);
                        Toast.makeText(OfficerReviewActivity.this,
                                "Lỗi mạng: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showRejectDialog(long regId, String soldierName) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 12);

        final EditText etReason = new EditText(this);
        etReason.setHint("Nhập lý do từ chối...");
        etReason.setMinLines(3);
        layout.addView(etReason);

        new AlertDialog.Builder(this)
                .setTitle("Từ chối: " + soldierName)
                .setView(layout)
                .setPositiveButton("Xác nhận từ chối", (d, w) -> {
                    String reason = etReason.getText().toString().trim();
                    if (reason.isEmpty()) reason = "Không có lý do cụ thể";
                    rejectRegistration(regId, reason);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void rejectRegistration(long regId, String reason) {
        String jwt = Prefs.getJwt(this);
        if (jwt == null) return;

        Map<String, String> body = new HashMap<>();
        body.put("reason", reason);

        progress.setVisibility(View.VISIBLE);
        ApiClient.get(this).rejectRegistration("Bearer " + jwt, regId, body)
                .enqueue(new Callback<RegistrationListItemDto>() {
                    @Override
                    public void onResponse(Call<RegistrationListItemDto> call,
                                           Response<RegistrationListItemDto> res) {
                        progress.setVisibility(View.GONE);
                        if (res.isSuccessful()) {
                            Toast.makeText(OfficerReviewActivity.this,
                                    "Đã từ chối hồ sơ", Toast.LENGTH_SHORT).show();
                            loadList();
                        } else {
                            Toast.makeText(OfficerReviewActivity.this,
                                    "Lỗi: HTTP " + res.code(), Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<RegistrationListItemDto> call, Throwable t) {
                        progress.setVisibility(View.GONE);
                        Toast.makeText(OfficerReviewActivity.this,
                                "Lỗi mạng: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void verifyMachineCode(String code) {
        progress.setVisibility(View.VISIBLE);
        ApiClient.get(this).status(code).enqueue(new Callback<RegisterResponse>() {
            @Override
            public void onResponse(Call<RegisterResponse> call, Response<RegisterResponse> res) {
                progress.setVisibility(View.GONE);
                cardQrResult.setVisibility(View.VISIBLE);
                if (res.isSuccessful() && res.body() != null) {
                    RegisterResponse b = res.body();
                    tvQrResultTitle.setText("✓ Hợp lệ: " + b.machineCode);
                    tvQrResultDetail.setText("Trạng thái: " + b.status + " — " + b.message);
                } else {
                    tvQrResultTitle.setText("✗ Không tìm thấy mã máy");
                    tvQrResultDetail.setText("Mã '" + code + "' chưa có trên hệ thống.");
                }
            }

            @Override
            public void onFailure(Call<RegisterResponse> call, Throwable t) {
                progress.setVisibility(View.GONE);
                Toast.makeText(OfficerReviewActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
            }
        });
    }
}