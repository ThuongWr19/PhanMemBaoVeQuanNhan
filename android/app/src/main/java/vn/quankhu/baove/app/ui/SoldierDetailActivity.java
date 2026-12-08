package vn.quankhu.baove.app.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.SoldierDetailDto;
import vn.quankhu.baove.app.api.dto.ViolationListItemDto;
import vn.quankhu.baove.app.api.dto.ViolationPageDto;
import vn.quankhu.baove.app.util.Prefs;

public class SoldierDetailActivity extends AppCompatActivity {

    private long soldierId;

    private TextView tvName;
    private TextView tvServiceNumber;
    private TextView tvUnit;
    private TextView tvRankPosition;
    private TextView tvPhone;
    private TextView tvDevice;
    private TextView tvMachineCode;
    private TextView tvLastSeen;
    private TextView tvProtection;
    private TextView tvSummary;

    private LinearLayout llViolations;
    private ProgressBar progressViolations;
    private Button btnLoadMore;

    private int currentPage = 0;
    private int totalPages = 0;
    private boolean loading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_soldier_detail);

        soldierId = getIntent().getLongExtra("soldierId", -1L);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvName = findViewById(R.id.tvName);
        tvServiceNumber = findViewById(R.id.tvServiceNumber);
        tvUnit = findViewById(R.id.tvUnit);
        tvRankPosition = findViewById(R.id.tvRankPosition);
        tvPhone = findViewById(R.id.tvPhone);
        tvDevice = findViewById(R.id.tvDevice);
        tvMachineCode = findViewById(R.id.tvMachineCode);
        tvLastSeen = findViewById(R.id.tvLastSeen);
        tvProtection = findViewById(R.id.tvProtection);
        tvSummary = findViewById(R.id.tvSummary);

        llViolations = findViewById(R.id.llViolations);
        progressViolations = findViewById(R.id.progressViolations);
        btnLoadMore = findViewById(R.id.btnLoadMore);

        btnLoadMore.setOnClickListener(v -> loadViolations(false));

        loadDetail();
        loadViolations(true);
    }

    private void loadDetail() {
        String jwt = Prefs.getJwt(this);

        if (jwt == null || soldierId <= 0) {
            finish();
            return;
        }

        ApiClient.get(this)
                .getSoldierDetail("Bearer " + jwt, soldierId)
                .enqueue(new Callback<SoldierDetailDto>() {
                    @Override
                    public void onResponse(Call<SoldierDetailDto> call,
                                           Response<SoldierDetailDto> res) {
                        if (!res.isSuccessful() || res.body() == null) {
                            Toast.makeText(
                                    SoldierDetailActivity.this,
                                    "Lỗi tải thông tin quân nhân",
                                    Toast.LENGTH_SHORT
                            ).show();
                            return;
                        }

                        renderDetail(res.body());
                    }

                    @Override
                    public void onFailure(Call<SoldierDetailDto> call, Throwable t) {
                        Toast.makeText(
                                SoldierDetailActivity.this,
                                "Lỗi mạng: " + t.getMessage(),
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }

    private void renderDetail(SoldierDetailDto d) {
        tvName.setText(d.fullName);
        tvServiceNumber.setText(d.serviceNumber);
        tvUnit.setText(d.unitName == null ? "—" : d.unitName);

        String rank = d.rank == null ? "" : d.rank;
        String position = d.position == null ? "" : d.position;

        if (!rank.isEmpty() && !position.isEmpty()) {
            tvRankPosition.setText(rank + " · " + position);
        } else if (!rank.isEmpty()) {
            tvRankPosition.setText(rank);
        } else if (!position.isEmpty()) {
            tvRankPosition.setText(position);
        } else {
            tvRankPosition.setText("—");
        }

        tvPhone.setText(d.phone == null || d.phone.isEmpty() ? "—" : d.phone);

        if (d.device != null) {
            tvDevice.setText((d.device.brand == null ? "" : d.device.brand)
                    + " "
                    + (d.device.model == null ? "" : d.device.model));

            tvMachineCode.setText(d.device.machineCode == null ? "—" : d.device.machineCode);
            tvLastSeen.setText(formatTime(d.device.lastSeenAt));
        } else {
            tvDevice.setText("Chưa có thiết bị");
            tvMachineCode.setText("—");
            tvLastSeen.setText("—");
        }

        if (d.protection != null) {
            String vpn = d.protection.vpnStatus == null ? "?" : d.protection.vpnStatus;
            String admin = d.protection.adminStatus == null ? "?" : d.protection.adminStatus;
            String online = d.protection.online ? "Online" : "Offline";

            tvProtection.setText("VPN: " + vpn + " · Admin: " + admin + " · " + online);
        } else {
            tvProtection.setText("Không có dữ liệu bảo vệ");
        }

        if (d.summary != null) {
            tvSummary.setText(
                    "Đỏ: " + d.summary.redCount
                            + " · Vàng: " + d.summary.yellowCount
                            + " · Ghi nhận: " + d.summary.recordCount
            );
        } else {
            tvSummary.setText("Chưa có thống kê");
        }
    }

    private void loadViolations(boolean reset) {
        String jwt = Prefs.getJwt(this);

        if (jwt == null || soldierId <= 0) return;

        if (loading) return;

        loading = true;
        progressViolations.setVisibility(View.VISIBLE);

        if (reset) {
            llViolations.removeAllViews();
            currentPage = 0;
            btnLoadMore.setVisibility(View.GONE);
        }

        int requestPage = reset ? 0 : currentPage + 1;

        ApiClient.get(this)
                .getSoldierViolations("Bearer " + jwt, soldierId, requestPage, 20)
                .enqueue(new Callback<ViolationPageDto>() {
                    @Override
                    public void onResponse(Call<ViolationPageDto> call,
                                           Response<ViolationPageDto> res) {
                        loading = false;
                        progressViolations.setVisibility(View.GONE);

                        if (!res.isSuccessful() || res.body() == null) {
                            return;
                        }

                        ViolationPageDto body = res.body();

                        currentPage = body.page;
                        totalPages = body.totalPages;

                        List<ViolationListItemDto> items = body.content;

                        if (items == null || items.isEmpty()) {
                            btnLoadMore.setVisibility(View.GONE);
                            return;
                        }

                        for (ViolationListItemDto item : items) {
                            addViolationItem(item);
                        }

                        if (currentPage < totalPages - 1) {
                            btnLoadMore.setVisibility(View.VISIBLE);
                        } else {
                            btnLoadMore.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onFailure(Call<ViolationPageDto> call, Throwable t) {
                        loading = false;
                        progressViolations.setVisibility(View.GONE);
                    }
                });
    }

    private void addViolationItem(ViolationListItemDto item) {
        MaterialCardView card = new MaterialCardView(this);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );

        lp.bottomMargin = 12;
        card.setLayoutParams(lp);
        card.setRadius(20f);
        card.setStrokeWidth(2);
        card.setStrokeColor(ContextCompat.getColor(this, R.color.border_subtle));
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.white));

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(28, 20, 28, 20);

        TextView title = new TextView(this);
        title.setText(mapEventName(item.eventType));
        title.setTextSize(14f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));

        TextView time = new TextView(this);
        time.setText(formatTime(item.occurredAt));
        time.setTextSize(12f);
        time.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));

        TextView domain = new TextView(this);

        if (item.domain != null && !item.domain.isEmpty()) {
            domain.setText("Domain: " + item.domain);
        } else {
            domain.setText("Không có domain");
        }

        domain.setTextSize(12f);
        domain.setTextColor(ContextCompat.getColor(this, R.color.text_primary));

        TextView severity = new TextView(this);
        severity.setText(item.severity);
        severity.setTextSize(11f);
        severity.setTypeface(null, android.graphics.Typeface.BOLD);

        if ("RED".equals(item.severity)) {
            severity.setTextColor(ContextCompat.getColor(this, R.color.red_800));
            severity.setBackgroundResource(R.drawable.bg_badge_red);
        } else if ("YELLOW".equals(item.severity)) {
            severity.setTextColor(ContextCompat.getColor(this, R.color.amber_700));
            severity.setBackgroundResource(R.drawable.bg_badge_amber);
        } else {
            severity.setTextColor(ContextCompat.getColor(this, R.color.olive_700));
            severity.setBackgroundResource(R.drawable.bg_badge_olive);
        }

        inner.addView(title);
        inner.addView(time);
        inner.addView(domain);
        inner.addView(severity);

        card.addView(inner);
        llViolations.addView(card);
    }

    private String mapEventName(String type) {
        if (type == null) return "Không xác định";

        switch (type) {
            case "DELIBERATE_ACCESS":
                return "Cố tình truy cập web cấm";

            case "BLOCKED_VISIT":
                return "Chặn truy cập";

            case "NAIVE_REPEAT_3":
                return "Vào nhầm ≥ 3 lần";

            case "VPN_OFF":
                return "Tắt VPN";

            case "ADMIN_OFF":
                return "Tắt quyền quản trị";

            case "DEVICE_OFF":
                return "Tắt nguồn";

            case "HEARTBEAT_LOST_15":
                return "Mất liên lạc > 15 phút";

            default:
                return type;
        }
    }

    private String formatTime(String iso) {
        try {
            if (iso == null) return "—";

            Instant instant = Instant.parse(iso);

            DateTimeFormatter formatter =
                    DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy")
                            .withZone(ZoneId.systemDefault());

            return formatter.format(instant);
        } catch (Exception e) {
            return iso;
        }
    }
}