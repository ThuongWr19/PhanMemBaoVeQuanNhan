package vn.quankhu.baove.app.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.CoverageDto;
import vn.quankhu.baove.app.api.dto.CoverageSummaryDto;
import vn.quankhu.baove.app.api.dto.FieldCheckDto;
import vn.quankhu.baove.app.api.dto.FieldCheckRequestDto;
import vn.quankhu.baove.app.api.dto.RegistrationListItemDto;
import vn.quankhu.baove.app.util.Prefs;
import vn.quankhu.baove.app.util.QrPayload;

/**
 * Màn "Rà soát cài đặt" của cán bộ: ai chưa cài / chờ duyệt / không chạy,
 * nhắc cài đặt qua SMS và kiểm tra tại chỗ bằng QR.
 * Mọi lần quét/nhập mã đều được ghi nhận xuống server (S-05b),
 * mất mạng thì xếp hàng đợi và tự gửi lại.
 */
public class OfficerReviewActivity extends AppCompatActivity {

    private static final String PREF_FC_QUEUE = "field_checks_pending";
    /** Nhiều app tin nhắn giới hạn số người nhận một lần. */
    private static final int SMS_BATCH = 20;
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private enum Tab { NOT_INSTALLED, PENDING, INACTIVE }

    private TextView tvReviewSub, tvInstalled, tvInstallRate, tvEmptyList;
    private TextView tabNotInstalled, tabPending, tabInactive;
    private TextView tvQrResultTitle, tvQrResultDetail;
    private ImageView ivQrResult;
    private View llInstallRate;
    private LinearProgressIndicator pbInstallRate;
    private ProgressBar progress;
    private MaterialCardView cardQrResult;
    private LinearLayout llListContainer;
    private MaterialButton btnRemind;

    private Tab currentTab = Tab.NOT_INSTALLED;
    // null = chưa tải được, khác với danh sách rỗng
    private List<CoverageDto.CoverageItem> notInstalled;
    private List<CoverageDto.CoverageItem> inactive;
    private List<RegistrationListItemDto> pending;
    private List<RegistrationListItemDto> mismatch;
    private int loading = 0;
    private int remindFrom = 0;

    private ActivityResultLauncher<ScanOptions> qrLauncher;

    // ==================================================================
    // VÒNG ĐỜI
    // ==================================================================
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_review);
        // Nền sáng nên giờ/pin trên thanh trạng thái phải là chữ đậm
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);

        tvReviewSub = findViewById(R.id.tvReviewSub);
        llInstallRate = findViewById(R.id.llInstallRate);
        tvInstalled = findViewById(R.id.tvInstalled);
        tvInstallRate = findViewById(R.id.tvInstallRate);
        pbInstallRate = findViewById(R.id.pbInstallRate);
        tabNotInstalled = findViewById(R.id.tabNotInstalled);
        tabPending = findViewById(R.id.tabPending);
        tabInactive = findViewById(R.id.tabInactive);
        progress = findViewById(R.id.progress);
        llListContainer = findViewById(R.id.llListContainer);
        tvEmptyList = findViewById(R.id.tvEmptyList);
        cardQrResult = findViewById(R.id.cardQrResult);
        ivQrResult = findViewById(R.id.ivQrResult);
        tvQrResultTitle = findViewById(R.id.tvQrResultTitle);
        tvQrResultDetail = findViewById(R.id.tvQrResultDetail);
        btnRemind = findViewById(R.id.btnRemind);

        qrLauncher = registerForActivityResult(new ScanContract(), result -> {
            if (result.getContents() == null) return; // người dùng tự hủy quét
            QrPayload qr = QrPayload.parse(result.getContents());
            if (qr == null) {
                showQrCard(false, "QR không hợp lệ", "Không đọc được mã máy từ mã QR này.");
                return;
            }
            sendFieldCheck(qr.machineCode, qr.signature, "Quét QR tận nơi");
        });

        findViewById(R.id.cardScanQr).setOnClickListener(v -> {
            ScanOptions opts = new ScanOptions();
            opts.setDesiredBarcodeFormats(ScanOptions.QR_CODE);
            opts.setPrompt("Quét mã QR trên máy quân nhân");
            opts.setBeepEnabled(false);
            opts.setOrientationLocked(false);
            qrLauncher.launch(opts);
        });
        findViewById(R.id.tvManualCode).setOnClickListener(v -> askManualCode());

        tabNotInstalled.setOnClickListener(v -> switchTab(Tab.NOT_INSTALLED));
        tabPending.setOnClickListener(v -> switchTab(Tab.PENDING));
        tabInactive.setOnClickListener(v -> switchTab(Tab.INACTIVE));
        btnRemind.setOnClickListener(v -> confirmRemind());

        render();
        loadAll();
    }

    @Override
    protected void onResume() {
        super.onResume();
        flushPendingFieldChecks();   // gửi nốt ghi nhận còn tồn khi mất mạng
    }

    // ==================================================================
    // TẢI SỐ LIỆU
    // ==================================================================
    private interface OnData<T> { void set(T body); }

    private <T> void load(Call<T> call, OnData<T> onData) {
        loading++;
        progress.setVisibility(View.VISIBLE);
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> c, Response<T> res) {
                if (isFinishing() || isDestroyed()) return;
                if (res.code() == 401) {
                    goToLogin();
                    return;
                }
                onData.set(res.isSuccessful() ? res.body() : null);
                done();
            }

            @Override
            public void onFailure(Call<T> c, Throwable t) {
                if (isFinishing() || isDestroyed()) return;
                onData.set(null);
                done();
            }

            private void done() {
                if (--loading == 0) progress.setVisibility(View.GONE);
                render();
            }
        });
    }

    private void loadAll() {
        String jwt = Prefs.getJwt(this);
        if (jwt == null) {
            goToLogin();
            return;
        }
        String auth = "Bearer " + jwt;
        load(ApiClient.get(this).coverageSummary(auth), this::renderSummary);
        load(ApiClient.get(this).coverage(auth), c -> {
            notInstalled = c == null ? null : c.notInstalled;
            inactive = c == null ? null : c.inactiveLastFrame;
            remindFrom = 0;
        });
        load(ApiClient.get(this).getRegistrations(auth, "PENDING"), l -> pending = l);
        load(ApiClient.get(this).getRegistrations(auth, "ROSTER_MISMATCH"), l -> mismatch = l);
    }

    private void goToLogin() {
        Prefs.setJwt(this, null);
        startActivity(new Intent(this, OfficerLoginActivity.class));
        finish();
    }

    // ==================================================================
    // HIỂN THỊ
    // ==================================================================
    private void renderSummary(CoverageSummaryDto s) {
        int vis = s == null || s.total == 0 ? View.GONE : View.VISIBLE;
        llInstallRate.setVisibility(vis);
        pbInstallRate.setVisibility(vis);
        if (s == null) {
            tvReviewSub.setText("Không tải được số liệu quân số");
            return;
        }

        StringBuilder sub = new StringBuilder();
        if (s.unitName != null) sub.append(s.unitName).append(" · ");
        sub.append("Quân số ").append(s.total).append(" · ");
        String date = formatDate(s.rosterImportedAt, "dd/MM");
        sub.append(date == null ? "Chưa nhập file quân số" : "Đối chiếu file quân số " + date);
        tvReviewSub.setText(sub);

        if (s.total > 0) {
            int rate = Math.round(100f * s.approved / s.total);
            tvInstalled.setText("Đã cài và được duyệt " + s.approved + " / " + s.total);
            tvInstallRate.setText(rate + "%");
            pbInstallRate.setProgressCompat(rate, false);
        }
    }

    private void switchTab(Tab tab) {
        currentTab = tab;
        render();
    }

    private void render() {
        List<RegistrationListItemDto> waiting = null;
        if (pending != null && mismatch != null) {
            waiting = new ArrayList<>(pending);
            waiting.addAll(mismatch);
        }

        styleTab(tabNotInstalled, "Chưa cài", notInstalled, Tab.NOT_INSTALLED);
        styleTab(tabPending, "Chờ duyệt", waiting, Tab.PENDING);
        styleTab(tabInactive, "Không chạy", inactive, Tab.INACTIVE);

        llListContainer.removeAllViews();
        List<?> shown;
        String emptyText;
        switch (currentTab) {
            case PENDING:
                shown = waiting;
                emptyText = "Không có hồ sơ chờ duyệt";
                if (waiting != null) for (RegistrationListItemDto r : waiting) addPending(r);
                break;
            case INACTIVE:
                shown = inactive;
                emptyText = "Mọi máy đều đang hoạt động";
                if (inactive != null) for (CoverageDto.CoverageItem i : inactive) {
                    String seen = formatDate(i.last_seen_at, "HH:mm dd/MM");
                    addRow(i.full_name, i.unit_name,
                            seen == null ? "chưa từng kết nối" : "kết nối cuối " + seen,
                            "Không chạy", R.drawable.bg_badge_amber, R.color.amber_700);
                }
                break;
            default:
                shown = notInstalled;
                emptyText = "Cả đơn vị đã cài app";
                if (notInstalled != null) for (CoverageDto.CoverageItem i : notInstalled) {
                    addRow(i.full_name, i.unit_name,
                            Boolean.TRUE.equals(i.in_roster) ? "có trong quân số" : i.service_number,
                            "Chưa cài", R.drawable.bg_badge_red, R.color.red_800);
                }
        }

        boolean empty = shown == null || shown.isEmpty();
        tvEmptyList.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            tvEmptyList.setText(shown != null ? emptyText
                    : loading > 0 ? "Đang tải…" : "Không tải được danh sách. Chạm để thử lại.");
            tvEmptyList.setOnClickListener(shown == null && loading == 0 ? v -> loadAll() : null);
        }

        int remind = notInstalled == null ? 0 : notInstalled.size();
        btnRemind.setVisibility(currentTab == Tab.NOT_INSTALLED && remind > 0 ? View.VISIBLE : View.GONE);
        btnRemind.setText(remindFrom > 0
                ? "Gửi nhắc nhóm tiếp theo"
                : "Gửi nhắc cài đặt cho " + remind + " người");
    }

    private void styleTab(TextView tv, String label, List<?> data, Tab tab) {
        boolean on = tab == currentTab;
        tv.setText(data == null ? label : label + " (" + data.size() + ")");
        tv.setSelected(on);
        if (on) tv.setBackgroundResource(R.drawable.bg_segment_selected);
        else tv.setBackground(null);
        tv.setTextColor(ContextCompat.getColor(this, on ? R.color.text_primary : R.color.text_secondary));
        tv.setTypeface(null, on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    private View addRow(String name, String unit, String note, String badge, int badgeBg, int badgeColor) {
        if (llListContainer.getChildCount() > 0) {
            View line = new View(this);
            line.setBackgroundColor(ContextCompat.getColor(this, R.color.border_subtle));
            llListContainer.addView(line, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    Math.max(1, Math.round(getResources().getDisplayMetrics().density))));
        }
        View row = getLayoutInflater().inflate(R.layout.item_review_person, llListContainer, false);
        ((TextView) row.findViewById(R.id.tvName)).setText(name == null ? "Không rõ tên" : name);
        ((TextView) row.findViewById(R.id.tvSub)).setText(join(unit, note));
        TextView b = row.findViewById(R.id.tvBadge);
        b.setText(badge);
        b.setBackgroundResource(badgeBg);
        b.setTextColor(ContextCompat.getColor(this, badgeColor));
        llListContainer.addView(row);
        return row;
    }

    private void addPending(RegistrationListItemDto r) {
        boolean bad = !r.rosterMatch;
        View row = addRow(r.soldierName, r.unitName, bad ? "KHÔNG khớp quân số" : "khớp quân số", "", 0, R.color.amber_700);
        row.findViewById(R.id.tvBadge).setVisibility(View.GONE);
        View approve = row.findViewById(R.id.btnApprove);
        approve.setVisibility(View.VISIBLE);
        approve.setContentDescription("Duyệt " + r.soldierName);
        approve.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Duyệt " + r.soldierName + "?")
                .setMessage("Số hiệu: " + r.serviceNumber
                        + "\nĐơn vị: " + r.unitName
                        + "\nMáy: " + r.deviceModel
                        + (bad ? "\n\nThông tin KHÔNG khớp quân số. Chỉ duyệt khi đã xác minh đúng người." : ""))
                .setPositiveButton("Duyệt", (d, w) -> approve(r.id))
                .setNegativeButton("Hủy", null)
                .show());
    }

    private void approve(Long regId) {
        String jwt = Prefs.getJwt(this);
        if (jwt == null || regId == null) return;
        ApiClient.get(this).approveRegistration("Bearer " + jwt, regId)
                .enqueue(new Callback<RegistrationListItemDto>() {
                    @Override
                    public void onResponse(Call<RegistrationListItemDto> call,
                                           Response<RegistrationListItemDto> res) {
                        if (isFinishing() || isDestroyed()) return;
                        toast(res.isSuccessful() ? "Đã duyệt" : "Không duyệt được (HTTP " + res.code() + ")");
                        loadAll();
                    }

                    @Override
                    public void onFailure(Call<RegistrationListItemDto> call, Throwable t) {
                        toast("Mất mạng, chưa duyệt được");
                    }
                });
    }

    // ==================================================================
    // NHẮC CÀI ĐẶT
    // ==================================================================

    /**
     * Người chưa cài thì chưa có app để nhận thông báo, nên nhắc bằng SMS.
     * App chỉ soạn sẵn tin; cán bộ xem lại và tự bấm gửi trong app tin nhắn.
     */
    private void confirmRemind() {
        if (notInstalled == null) return;
        List<String> phones = new ArrayList<>();
        List<String> noPhone = new ArrayList<>();
        for (CoverageDto.CoverageItem i : notInstalled) {
            String p = i.phone == null ? "" : i.phone.replaceAll("[^0-9+]", "");
            if (p.length() >= 9) phones.add(p);
            else noPhone.add(i.full_name);
        }
        if (remindFrom >= phones.size()) remindFrom = 0;
        int to = Math.min(remindFrom + SMS_BATCH, phones.size());

        StringBuilder msg = new StringBuilder();
        if (phones.isEmpty()) {
            msg.append("Không ai trong danh sách có số điện thoại trong file quân số.");
        } else {
            msg.append("Mở ứng dụng tin nhắn với nội dung soạn sẵn cho ")
                    .append(to - remindFrom).append(" người");
            if (phones.size() > SMS_BATCH) {
                msg.append(" (từ ").append(remindFrom + 1).append(" đến ").append(to)
                        .append(" trên ").append(phones.size()).append(")");
            }
            msg.append(". Bạn xem lại rồi bấm gửi.");
        }
        if (!noPhone.isEmpty()) {
            msg.append("\n\nChưa có số điện thoại, cần nhắc trực tiếp:\n• ")
                    .append(String.join("\n• ", noPhone));
        }

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("Nhắc cài đặt")
                .setMessage(msg)
                .setNegativeButton("Đóng", null);
        if (!phones.isEmpty()) {
            final int from = remindFrom;
            b.setPositiveButton("Mở tin nhắn", (d, w) -> {
                Intent sms = new Intent(Intent.ACTION_SENDTO,
                        Uri.parse("smsto:" + String.join(";", phones.subList(from, to))));
                sms.putExtra("sms_body", "Đồng chí chưa cài ứng dụng Bảo vệ quân nhân. "
                        + "Đề nghị cài đặt và đăng ký trước 00:00 thứ Bảy, có vướng mắc báo cán bộ đại đội.");
                try {
                    startActivity(sms);
                    remindFrom = to < phones.size() ? to : 0;
                    render();
                } catch (ActivityNotFoundException e) {
                    toast("Máy này không có ứng dụng tin nhắn");
                }
            });
        }
        b.show();
    }

    // ==================================================================
    // KIỂM TRA TẠI CHỖ + GHI NHẬN S-05b
    // ==================================================================
    private void askManualCode() {
        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        et.setHint("Mã máy in dưới mã QR");
        new AlertDialog.Builder(this)
                .setTitle("Nhập mã máy")
                .setView(et)
                .setPositiveButton("Kiểm tra", (d, w) -> {
                    String code = et.getText().toString().trim();
                    if (!code.isEmpty()) sendFieldCheck(code, null, "Nhập mã thủ công");
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    /** Server vừa kết luận vừa lưu lần kiểm tra, app chỉ hiển thị lại kết quả đó. */
    private void sendFieldCheck(String machineCode, String signature, String note) {
        String jwt = Prefs.getJwt(this);
        if (jwt == null) {
            goToLogin();
            return;
        }
        progress.setVisibility(View.VISIBLE);
        ApiClient.get(this).recordFieldCheck("Bearer " + jwt,
                        new FieldCheckRequestDto(machineCode, signature, null, note))
                .enqueue(new Callback<FieldCheckDto>() {
                    @Override
                    public void onResponse(Call<FieldCheckDto> call, Response<FieldCheckDto> res) {
                        if (isFinishing() || isDestroyed()) return;
                        progress.setVisibility(View.GONE);
                        if (res.isSuccessful() && res.body() != null) {
                            showFieldCheck(res.body());
                        } else if (res.code() == 401) {
                            goToLogin();
                        } else if (res.code() == 404) {
                            showQrCard(false, "Không tìm thấy thiết bị", "Mã máy chưa đăng ký trên hệ thống.");
                        } else if (res.code() == 403) {
                            showQrCard(false, "Máy không thuộc đơn vị", "Bạn không quản lý quân nhân này.");
                        } else {
                            showQrCard(false, "Lỗi kiểm tra", "Máy chủ trả về HTTP " + res.code());
                        }
                    }

                    @Override
                    public void onFailure(Call<FieldCheckDto> call, Throwable t) {
                        queuePendingFieldCheck(new FieldCheckRequestDto(machineCode, signature, "OFFLINE",
                                note + ". Không kết nối được server khi kiểm tra"));
                        if (isFinishing() || isDestroyed()) return;
                        progress.setVisibility(View.GONE);
                        showQrCard(false, "Mất kết nối",
                                "Chưa xác minh được. Lần kiểm tra đã lưu tạm và sẽ tự gửi khi có mạng.");
                    }
                });
    }

    private void showFieldCheck(FieldCheckDto r) {
        String who = (r.soldierName == null ? "Không rõ tên" : r.soldierName)
                + String.format(Locale.US, " · DEV-%06d", r.deviceId);
        boolean approved = "APPROVED".equals(r.registrationStatus);
        boolean verified = "OK".equals(r.result);

        String title;
        if (verified) title = (approved ? "Khớp: " : "Chưa được duyệt: ") + who;
        else if ("MANUAL".equals(r.result)) title = "Có trong hệ thống: " + who;
        else title = "KHÔNG khớp: " + who;

        String imei = r.imei == null || r.imei.length() < 4 ? null
                : "IMEI đăng ký đuôi " + r.imei.substring(r.imei.length() - 4);
        String detail = join(r.deviceModel, imei, r.protection);
        if ("MANUAL".equals(r.result)) detail += "\nChưa xác thực bằng QR, hãy đối chiếu trực tiếp.";
        else if (!verified) detail += "\nChữ ký QR sai. Yêu cầu mở app, đồng bộ lại rồi quét lần nữa.";
        showQrCard(verified && approved, title, detail);
    }

    private void showQrCard(boolean ok, String title, String detail) {
        int fg = ContextCompat.getColor(this, ok ? R.color.olive_700 : R.color.red_800);
        cardQrResult.setCardBackgroundColor(ContextCompat.getColor(this, ok ? R.color.olive_100 : R.color.red_100));
        ivQrResult.setImageResource(ok ? R.drawable.ic_check_circle : R.drawable.ic_error_circle);
        ivQrResult.setImageTintList(ColorStateList.valueOf(fg));
        tvQrResultTitle.setTextColor(fg);
        tvQrResultDetail.setTextColor(fg);
        tvQrResultTitle.setText(title);
        tvQrResultDetail.setText(detail);
        cardQrResult.setVisibility(View.VISIBLE);
    }

    // ==================================================================
    // TIỆN ÍCH
    // ==================================================================
    private void toast(String s) {
        Toast.makeText(getApplicationContext(), s, Toast.LENGTH_SHORT).show();
    }

    private static String join(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(p.trim());
        }
        return sb.toString();
    }

    private static String formatDate(String iso, String pattern) {
        if (iso == null) return null;
        try {
            // Jackson trả java.sql.Timestamp dạng +00:00, Instant dạng Z
            Instant t = java.time.OffsetDateTime.parse(iso).toInstant();
            return DateTimeFormatter.ofPattern(pattern).withZone(ZONE).format(t);
        } catch (Exception e) {
            return null;
        }
    }

    // ==================================================================
    // HÀNG ĐỢI OFFLINE
    // ==================================================================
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
                first.optString("result", null),
                first.optString("note", ""));

        ApiClient.get(this).recordFieldCheck("Bearer " + jwt, body)
                .enqueue(new Callback<FieldCheckDto>() {
                    @Override
                    public void onResponse(Call<FieldCheckDto> call, Response<FieldCheckDto> res) {
                        // 403/404: máy ngoài đơn vị hoặc không tồn tại, gửi lại cũng vô ích
                        // nên bỏ khỏi hàng đợi để không chặn các ghi nhận phía sau.
                        if (res.isSuccessful() || res.code() == 403 || res.code() == 404) {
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
