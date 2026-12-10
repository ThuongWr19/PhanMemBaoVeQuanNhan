package vn.quankhu.baove.app.ui;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;

import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.CoverageDto;
import vn.quankhu.baove.app.api.dto.FieldCheckDto;
import vn.quankhu.baove.app.api.dto.FieldCheckRequestDto;
import vn.quankhu.baove.app.api.dto.RegistrationListItemDto;
import vn.quankhu.baove.app.util.Prefs;

/**
 * Màn rà soát của cán bộ: duyệt đăng ký + kiểm tra tận nơi bằng QR.
 * Mọi lần quét/nhập mã đều được ghi nhận xuống server (S-05b),
 * mất mạng thì xếp hàng đợi và tự gửi lại.
 */
public class OfficerReviewActivity extends AppCompatActivity {

    private static final String PREF_FC_QUEUE = "field_checks_pending";

    private TextView tvReviewSummary;
    private TextView tvQrResultTitle;
    private TextView tvQrResultDetail;
    private TextView tvEmptyList;
    private TextView tvFieldCheckStatus;   // có thể null nếu layout cũ chưa có
    private ProgressBar pbInstallRate;
    private ProgressBar progress;
    private View cardQrResult;
    private LinearLayout llListContainer;
    private EditText etManualCode;
    private View tabPending, tabMismatch, tabApproved;
    private Button btnScanQr, btnCheckManual;

    private String currentStatus = "PENDING";
    private ActivityResultLauncher<ScanOptions> qrLauncher;

    // ==================================================================
    // VÒNG ĐỜI
    // ==================================================================
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_review);

        tvReviewSummary = findViewById(R.id.tvReviewSummary);
        tvQrResultTitle = findViewById(R.id.tvQrResultTitle);
        tvQrResultDetail = findViewById(R.id.tvQrResultDetail);
        tvEmptyList = findViewById(R.id.tvEmptyList);
        pbInstallRate = findViewById(R.id.pbInstallRate);
        progress = findViewById(R.id.progress);
        cardQrResult = findViewById(R.id.cardQrResult);
        llListContainer = findViewById(R.id.llListContainer);
        etManualCode = findViewById(R.id.etManualCode);
        tabPending = findViewById(R.id.tabPending);
        tabMismatch = findViewById(R.id.tabMismatch);
        tabApproved = findViewById(R.id.tabApproved);

        // View tùy chọn (layout cũ chưa có vẫn chạy bình thường)
        int fcStatusId = getResources().getIdentifier(
                "tvFieldCheckStatus", "id", getPackageName());
        if (fcStatusId != 0) tvFieldCheckStatus = findViewById(fcStatusId);
        btnScanQr = findViewById(R.id.btnScanQr);
        btnCheckManual = findViewById(R.id.btnCheckManual);

        // ----- Quét QR -----
        qrLauncher = registerForActivityResult(new ScanContract(), result -> {
            if (result.getContents() == null) {
                Toast.makeText(this, "Đã hủy quét", Toast.LENGTH_SHORT).show();
                return;
            }
            String[] parsed = parseQr(result.getContents());
            if (parsed == null || parsed[0].isEmpty()) {
                showQrCard(false, "QR không hợp lệ",
                        "Không đọc được mã máy từ mã QR này.");
                sendFieldCheck(result.getContents(), null, "MISMATCH",
                        "QR không đúng định dạng");
                return;
            }
            verifyMachineCode(parsed[0], parsed[1]);
        });

        if (btnScanQr != null) {
            btnScanQr.setOnClickListener(v -> {
                ScanOptions opts = new ScanOptions();
                opts.setPrompt("Quét mã QR trên máy quân nhân");
                opts.setBeepEnabled(false);
                qrLauncher.launch(opts);
            });
        }

        // ----- Nhập mã tay -----
        if (btnCheckManual != null) {
            btnCheckManual.setOnClickListener(v -> {
                String code = etManualCode == null || etManualCode.getText() == null
                        ? "" : etManualCode.getText().toString().trim();
                if (code.isEmpty()) {
                    Toast.makeText(this, "Nhập mã máy trước", Toast.LENGTH_SHORT).show();
                    return;
                }
                verifyMachineCode(code, null);
            });
        }

        // ----- Tab danh sách -----
        if (tabPending != null)
            tabPending.setOnClickListener(v -> switchTab("PENDING"));
        if (tabMismatch != null)
            tabMismatch.setOnClickListener(v -> switchTab("ROSTER_MISMATCH"));
        if (tabApproved != null)
            tabApproved.setOnClickListener(v -> switchTab("APPROVED"));

        loadSummary();
        loadRegistrations();
    }

    @Override
    protected void onResume() {
        super.onResume();
        flushPendingFieldChecks();   // gửi nốt ghi nhận còn tồn khi mất mạng
    }

    // ==================================================================
    // TÓM TẮT + DANH SÁCH DUYỆT
    // ==================================================================
    private void switchTab(String status) {
        currentStatus = status;
        loadRegistrations();
    }

    private void loadSummary() {
        String jwt = Prefs.getJwt(this);
        if (jwt == null) return;

        ApiClient.get(this).coverage("Bearer " + jwt).enqueue(new Callback<CoverageDto>() {
            @Override
            public void onResponse(Call<CoverageDto> call, Response<CoverageDto> res) {
                if (!res.isSuccessful() || res.body() == null) return;
                CoverageDto c = res.body();
                int notInstalled = c.notInstalled == null ? 0 : c.notInstalled.size();
                int pending = c.pendingApproval == null ? 0 : c.pendingApproval.size();
                int inactive = c.inactiveLastFrame == null ? 0 : c.inactiveLastFrame.size();

                // Tỷ lệ phủ = đã đăng ký / tổng quân số rà soát được
                ApiClient.get(OfficerReviewActivity.this)
                        .getRegistrations("Bearer " + jwt, "APPROVED")
                        .enqueue(new Callback<List<RegistrationListItemDto>>() {
                            @Override
                            public void onResponse(Call<List<RegistrationListItemDto>> call2,
                                                   Response<List<RegistrationListItemDto>> res2) {
                                int approved = (res2.isSuccessful() && res2.body() != null)
                                        ? res2.body().size() : 0;
                                int total = approved + pending + inactive + notInstalled;
                                int rate = total == 0 ? 100
                                        : Math.round(100f * (total - notInstalled) / total);
                                runOnUiThread(() -> {
                                    if (tvReviewSummary != null) {
                                        tvReviewSummary.setText(getString(
                                                R.string.review_summary_fmt,
                                                pending, notInstalled, inactive));
                                    }
                                    if (pbInstallRate != null) pbInstallRate.setProgress(rate);
                                });
                            }

                            @Override
                            public void onFailure(Call<List<RegistrationListItemDto>> call2, Throwable t) {
                                // giữ nguyên giao diện, không chặn người dùng
                            }
                        });
            }

            @Override
            public void onFailure(Call<CoverageDto> call, Throwable t) {
                runOnUiThread(() -> {
                    if (tvReviewSummary != null)
                        tvReviewSummary.setText("Không tải được số liệu rà soát");
                });
            }
        });
    }

    private void loadRegistrations() {
        String jwt = Prefs.getJwt(this);
        if (jwt == null) return;
        progress.setVisibility(View.VISIBLE);

        ApiClient.get(this).getRegistrations("Bearer " + jwt, currentStatus)
                .enqueue(new Callback<List<RegistrationListItemDto>>() {
                    @Override
                    public void onResponse(Call<List<RegistrationListItemDto>> call,
                                           Response<List<RegistrationListItemDto>> res) {
                        progress.setVisibility(View.GONE);
                        if (res.code() == 401) {
                            Prefs.setJwt(OfficerReviewActivity.this, null);
                            startActivity(new Intent(OfficerReviewActivity.this,
                                    OfficerLoginActivity.class));
                            finish();
                            return;
                        }
                        final List<RegistrationListItemDto> items =
                                (res.isSuccessful() && res.body() != null) ? res.body() : List.of();
                        runOnUiThread(() -> renderList(items));
                    }

                    @Override
                    public void onFailure(Call<List<RegistrationListItemDto>> call, Throwable t) {
                        runOnUiThread(() -> {
                            progress.setVisibility(View.GONE);
                            renderList(List.of());
                        });
                    }
                });
    }

    private void renderList(List<RegistrationListItemDto> items) {
        if (llListContainer == null) return;
        llListContainer.removeAllViews();

        if (tvEmptyList != null)
            tvEmptyList.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);

        boolean canApprove = !"APPROVED".equals(currentStatus);
        for (RegistrationListItemDto r : items) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(8, 12, 8, 12);

            TextView tv = new TextView(this);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            tv.setText(getString(R.string.review_row_fmt,
                    r.soldierName == null ? "Không rõ" : r.soldierName,
                    r.serviceNumber == null ? "" : r.serviceNumber,
                    r.unitName == null ? "" : r.unitName));
            row.addView(tv);

            if (canApprove) {
                Button b = new Button(this);
                b.setText(R.string.approve);
                b.setOnClickListener(v -> approve(r.id));
                row.addView(b);
            }
            llListContainer.addView(row);
        }
    }

    private void approve(Long regId) {
        String jwt = Prefs.getJwt(this);
        if (jwt == null || regId == null) return;
        ApiClient.get(this).approveRegistration("Bearer " + jwt, regId)
                .enqueue(new Callback<RegistrationListItemDto>() {
                    @Override
                    public void onResponse(Call<RegistrationListItemDto> call,
                                           Response<RegistrationListItemDto> res) {
                        runOnUiThread(() -> {
                            if (res.isSuccessful()) {
                                Toast.makeText(OfficerReviewActivity.this,
                                        "Đã duyệt", Toast.LENGTH_SHORT).show();
                                loadRegistrations();
                                loadSummary();
                            } else {
                                Toast.makeText(OfficerReviewActivity.this,
                                        "Lỗi: HTTP " + res.code(), Toast.LENGTH_SHORT).show();
                            }
                        });
                    }

                    @Override
                    public void onFailure(Call<RegistrationListItemDto> call, Throwable t) {
                        runOnUiThread(() -> Toast.makeText(OfficerReviewActivity.this,
                                "Lỗi mạng: " + t.getMessage(), Toast.LENGTH_SHORT).show());
                    }
                });
    }

    // ==================================================================
    // KIỂM TRA QR / MÃ TAY + GHI NHẬN S-05b
    // ==================================================================

    /** Chấp nhận QR dạng JSON {"machineCode","qrSignature"} hoặc "MACHINE|SIGNATURE". */
    private String[] parseQr(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        String s = raw.trim();
        try {
            JSONObject o = new JSONObject(s);
            String mc = o.optString("machineCode", "");
            String sig = o.optString("qrSignature", "");
            if (!mc.isEmpty()) return new String[]{mc, sig.isEmpty() ? null : sig};
        } catch (Exception ignored) {
            // không phải JSON
        }
        if (s.contains("|")) {
            String[] parts = s.split("\\|", 2);
            if (!parts[0].trim().isEmpty()) {
                return new String[]{parts[0].trim(),
                        parts[1].trim().isEmpty() ? null : parts[1].trim()};
            }
        }
        return new String[]{s, null};
    }

    private void verifyMachineCode(final String code, final String sig) {
        progress.setVisibility(View.VISIBLE);
        final String source = (sig == null) ? "Nhập mã thủ công" : "Quét QR tận nơi";

        ApiClient.get(this).status(code).enqueue(new Callback<vn.quankhu.baove.app.api.dto.RegisterResponse>() {
            @Override
            public void onResponse(Call<vn.quankhu.baove.app.api.dto.RegisterResponse> call,
                                   Response<vn.quankhu.baove.app.api.dto.RegisterResponse> res) {
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    if (cardQrResult != null) cardQrResult.setVisibility(View.VISIBLE);

                    if (res.isSuccessful() && res.body() != null) {
                        vn.quankhu.baove.app.api.dto.RegisterResponse b = res.body();
                        showQrCard(true, "Hợp lệ: " + b.machineCode,
                                "Trạng thái: " + b.status
                                        + (b.rosterMatch ? " · khớp quân số" : " · KHÔNG khớp quân số"));
                        sendFieldCheck(code, sig, "OK",
                                source + ". Trạng thái hồ sơ: " + b.status);

                    } else if (res.code() == 404) {
                        showQrCard(false, "Không tìm thấy thiết bị",
                                "Mã máy chưa đăng ký trên hệ thống.");
                        sendFieldCheck(code, sig, "MISMATCH",
                                source + ". Mã máy không tồn tại trên server");

                    } else {
                        showQrCard(false, "Lỗi kiểm tra",
                                "Server trả về HTTP " + res.code());
                        sendFieldCheck(code, sig, "MISMATCH",
                                source + ". Server lỗi HTTP " + res.code());
                    }
                });
            }

            @Override
            public void onFailure(Call<vn.quankhu.baove.app.api.dto.RegisterResponse> call, Throwable t) {
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    if (cardQrResult != null) cardQrResult.setVisibility(View.VISIBLE);
                    showQrCard(false, "Mất kết nối",
                            "Không kiểm tra được trạng thái thiết bị.");
                    sendFieldCheck(code, sig, "OFFLINE",
                            source + ". Không kết nối được server khi kiểm tra");
                });
            }
        });
    }

    private void showQrCard(boolean ok, String title, String detail) {
        if (tvQrResultTitle != null) tvQrResultTitle.setText(title);
        if (tvQrResultDetail != null) tvQrResultDetail.setText(detail);
        if (cardQrResult != null) cardQrResult.setVisibility(View.VISIBLE);
    }

    private void setFieldCheckStatus(String text) {
        if (tvFieldCheckStatus != null) {
            runOnUiThread(() -> tvFieldCheckStatus.setText(text));
        }
    }

    // ==================================================================
    // GỬI GHI NHẬN + HÀNG ĐỢI OFFLINE
    // ==================================================================
    private void sendFieldCheck(String machineCode, String qrSignature,
                                String result, String note) {
        final FieldCheckRequestDto body =
                new FieldCheckRequestDto(machineCode, qrSignature, result, note);

        String jwt = Prefs.getJwt(this);
        if (jwt == null) {
            queuePendingFieldCheck(body);
            setFieldCheckStatus("Ghi nhận chờ gửi (chưa đăng nhập)");
            return;
        }

        ApiClient.get(this).recordFieldCheck("Bearer " + jwt, body)
                .enqueue(new Callback<FieldCheckDto>() {
                    @Override
                    public void onResponse(Call<FieldCheckDto> call, Response<FieldCheckDto> res) {
                        if (res.isSuccessful()) {
                            setFieldCheckStatus("Đã gửi ghi nhận kiểm tra lên hệ thống");
                            Toast.makeText(OfficerReviewActivity.this,
                                    "Đã ghi nhận kiểm tra: " + result, Toast.LENGTH_SHORT).show();
                            flushPendingFieldChecks();
                        } else if (res.code() == 401) {
                            Prefs.setJwt(OfficerReviewActivity.this, null);
                            queuePendingFieldCheck(body);
                            setFieldCheckStatus("Ghi nhận chờ gửi (phiên hết hạn)");
                            startActivity(new Intent(OfficerReviewActivity.this,
                                    OfficerLoginActivity.class));
                            finish();
                        } else {
                            queuePendingFieldCheck(body);
                            setFieldCheckStatus("Ghi nhận chờ gửi (HTTP " + res.code() + ")");
                        }
                    }

                    @Override
                    public void onFailure(Call<FieldCheckDto> call, Throwable t) {
                        queuePendingFieldCheck(body);
                        setFieldCheckStatus("Ghi nhận chờ gửi (mất mạng, sẽ tự gửi lại)");
                        Toast.makeText(OfficerReviewActivity.this,
                                "Mất kết nối: ghi nhận được lưu tạm", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private SharedPreferences fcPrefs() {
        return getSharedPreferences(PREF_FC_QUEUE, MODE_PRIVATE);
    }

    private void queuePendingFieldCheck(FieldCheckRequestDto body) {
        try {
            JSONArray arr = new JSONArray(fcPrefs().getString("queue", "[]"));
            JSONObject o = new JSONObject();
            o.put("machineCode", body.machineCode == null ? "" : body.machineCode);
            o.put("qrSignature", body.qrSignature == null ? "" : body.qrSignature);
            o.put("result", body.result);
            o.put("note", body.note == null ? "" : body.note);
            arr.put(o);
            fcPrefs().edit().putString("queue", arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private void flushPendingFieldChecks() {
        String jwt = Prefs.getJwt(this);
        if (jwt == null) return;

        final JSONArray arr;
        try {
            arr = new JSONArray(fcPrefs().getString("queue", "[]"));
        } catch (Exception e) {
            return;
        }
        if (arr.length() == 0) return;

        final JSONObject first = arr.optJSONObject(0);
        if (first == null) {
            fcPrefs().edit().putString("queue", "[]").apply();
            return;
        }

        FieldCheckRequestDto body = new FieldCheckRequestDto(
                first.optString("machineCode", ""),
                first.optString("qrSignature", ""),
                first.optString("result", "OK"),
                first.optString("note", ""));

        ApiClient.get(this).recordFieldCheck("Bearer " + jwt, body)
                .enqueue(new Callback<FieldCheckDto>() {
                    @Override
                    public void onResponse(Call<FieldCheckDto> call, Response<FieldCheckDto> res) {
                        if (res.isSuccessful()) {
                            JSONArray rest = new JSONArray();
                            for (int i = 1; i < arr.length(); i++) rest.put(arr.opt(i));
                            fcPrefs().edit().putString("queue", rest.toString()).apply();
                            flushPendingFieldChecks();
                        }
                    }

                    @Override
                    public void onFailure(Call<FieldCheckDto> call, Throwable t) {
                        // còn mất mạng: giữ hàng đợi, thử lại lần mở màn hình sau
                    }
                });
    }
}