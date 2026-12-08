package vn.quankhu.baove.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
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
import vn.quankhu.baove.app.api.dto.ViolationListItemDto;
import vn.quankhu.baove.app.api.dto.ViolationPageDto;
import vn.quankhu.baove.app.util.Prefs;

public class OfficerViolationsActivity extends AppCompatActivity {

    private LinearLayout llList;
    private ProgressBar progress;
    private TextView tvEmpty;
    private Button btnLoadMore;
    private EditText etKeyword;

    private MaterialButton tabAll;
    private MaterialButton tabRed;
    private MaterialButton tabYellow;
    private MaterialButton tabRecord;

    private String severityFilter = null;
    private String keyword = null;

    private int currentPage = 0;
    private int totalPages = 0;
    private boolean loading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_violations);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        llList = findViewById(R.id.llList);
        progress = findViewById(R.id.progress);
        tvEmpty = findViewById(R.id.tvEmpty);
        btnLoadMore = findViewById(R.id.btnLoadMore);
        etKeyword = findViewById(R.id.etKeyword);

        tabAll = findViewById(R.id.tabAll);
        tabRed = findViewById(R.id.tabRed);
        tabYellow = findViewById(R.id.tabYellow);
        tabRecord = findViewById(R.id.tabRecord);

        tabAll.setOnClickListener(v -> {
            severityFilter = null;
            styleTabs();
            load(true);
        });

        tabRed.setOnClickListener(v -> {
            severityFilter = "RED";
            styleTabs();
            load(true);
        });

        tabYellow.setOnClickListener(v -> {
            severityFilter = "YELLOW";
            styleTabs();
            load(true);
        });

        tabRecord.setOnClickListener(v -> {
            severityFilter = "RECORD";
            styleTabs();
            load(true);
        });

        findViewById(R.id.btnSearch).setOnClickListener(v -> {
            keyword = etKeyword.getText().toString().trim();
            if (keyword.isEmpty()) keyword = null;
            load(true);
        });

        btnLoadMore.setOnClickListener(v -> load(false));

        styleTabs();
        load(true);
    }

    private void styleTabs() {
        styleTab(tabAll, severityFilter == null);
        styleTab(tabRed, "RED".equals(severityFilter));
        styleTab(tabYellow, "YELLOW".equals(severityFilter));
        styleTab(tabRecord, "RECORD".equals(severityFilter));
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

    private void load(boolean reset) {
        String jwt = Prefs.getJwt(this);

        if (jwt == null) {
            finish();
            return;
        }

        if (loading) return;

        loading = true;
        progress.setVisibility(View.VISIBLE);

        if (reset) {
            llList.removeAllViews();
            currentPage = 0;
            tvEmpty.setVisibility(View.GONE);
            btnLoadMore.setVisibility(View.GONE);
        }

        int requestPage = reset ? 0 : currentPage + 1;

        ApiClient.get(this)
                .getViolations("Bearer " + jwt, requestPage, 20, severityFilter, keyword)
                .enqueue(new Callback<ViolationPageDto>() {
                    @Override
                    public void onResponse(Call<ViolationPageDto> call,
                                           Response<ViolationPageDto> res) {
                        loading = false;
                        progress.setVisibility(View.GONE);

                        if (!res.isSuccessful() || res.body() == null) {
                            Toast.makeText(
                                    OfficerViolationsActivity.this,
                                    "Lỗi tải danh sách: HTTP " + res.code(),
                                    Toast.LENGTH_SHORT
                            ).show();
                            return;
                        }

                        ViolationPageDto body = res.body();

                        currentPage = body.page;
                        totalPages = body.totalPages;

                        List<ViolationListItemDto> items = body.content;

                        if (items == null || items.isEmpty()) {
                            if (reset) tvEmpty.setVisibility(View.VISIBLE);
                            btnLoadMore.setVisibility(View.GONE);
                            return;
                        }

                        for (ViolationListItemDto item : items) {
                            addItem(item);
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
                        progress.setVisibility(View.GONE);

                        Toast.makeText(
                                OfficerViolationsActivity.this,
                                "Lỗi mạng: " + t.getMessage(),
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }

    private void addItem(ViolationListItemDto item) {
        MaterialCardView card = new MaterialCardView(this);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );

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
        title.setText(mapEventName(item.eventType));
        title.setTextSize(15f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));

        TextView sub = new TextView(this);
        sub.setText(
                (item.soldierName == null ? "—" : item.soldierName)
                        + " · "
                        + (item.serviceNumber == null ? "" : item.serviceNumber)
        );
        sub.setTextSize(12f);
        sub.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));

        TextView meta = new TextView(this);
        meta.setText(
                formatTime(item.occurredAt)
                        + " · "
                        + (item.unitName == null ? "—" : item.unitName)
        );
        meta.setTextSize(12f);
        meta.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));

        TextView domain = new TextView(this);

        if (item.domain != null && !item.domain.isEmpty()) {
            domain.setText("Domain: " + item.domain);
        } else {
            domain.setText("Không có domain");
        }

        domain.setTextSize(12f);
        domain.setTextColor(ContextCompat.getColor(this, R.color.text_primary));

        TextView badge = new TextView(this);
        badge.setText(item.severity);
        badge.setTextSize(11f);
        badge.setTypeface(null, android.graphics.Typeface.BOLD);

        if ("RED".equals(item.severity)) {
            badge.setTextColor(ContextCompat.getColor(this, R.color.red_800));
            badge.setBackgroundResource(R.drawable.bg_badge_red);
        } else if ("YELLOW".equals(item.severity)) {
            badge.setTextColor(ContextCompat.getColor(this, R.color.amber_700));
            badge.setBackgroundResource(R.drawable.bg_badge_amber);
        } else {
            badge.setTextColor(ContextCompat.getColor(this, R.color.olive_700));
            badge.setBackgroundResource(R.drawable.bg_badge_olive);
        }

        inner.addView(title);
        inner.addView(sub);
        inner.addView(meta);
        inner.addView(domain);
        inner.addView(badge);

        card.addView(inner);

        card.setOnClickListener(v -> {
            if (item.soldierId != null) {
                Intent intent = new Intent(this, SoldierDetailActivity.class);
                intent.putExtra("soldierId", item.soldierId);
                startActivity(intent);
            }
        });

        llList.addView(card);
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
            Instant instant = Instant.parse(iso);

            DateTimeFormatter formatter =
                    DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy")
                            .withZone(ZoneId.systemDefault());

            return formatter.format(instant);
        } catch (Exception e) {
            return iso == null ? "" : iso;
        }
    }
}