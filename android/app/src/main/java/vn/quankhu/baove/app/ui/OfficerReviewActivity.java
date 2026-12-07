package vn.quankhu.baove.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.util.List;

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
                    public void onResponse(Call<List<RegistrationListItemDto>> call, Response<List<RegistrationListItemDto>> res) {
                        progress.setVisibility(View.GONE);
                        if (!res.isSuccessful() || res.body() == null) {
                            Toast.makeText(OfficerReviewActivity.this, "Lỗi tải danh sách (" + res.code() + ")", Toast.LENGTH_SHORT).show();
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
                        Toast.makeText(OfficerReviewActivity.this, "Lỗi mạng: " + t.getMessage(), Toast.LENGTH_SHORT).show();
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
        card.addView(inner);
        llListContainer.addView(card);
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