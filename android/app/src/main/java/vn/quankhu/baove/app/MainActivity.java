package vn.quankhu.baove.app;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.google.android.material.card.MaterialCardView;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.Calendar;
import java.util.concurrent.TimeUnit;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import vn.quankhu.baove.app.admin.AdminManager;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.RegisterResponse;
import vn.quankhu.baove.app.data.AppDatabase;
import vn.quankhu.baove.app.data.BlocklistSyncManager;
import vn.quankhu.baove.app.data.EventQueue;
import vn.quankhu.baove.app.schedule.WeekendClock;
import vn.quankhu.baove.app.service.ProtectionWatchService;
import vn.quankhu.baove.app.ui.OfficerHomeActivity;
import vn.quankhu.baove.app.ui.OfficerLoginActivity;
import vn.quankhu.baove.app.ui.OnboardingActivity;
import vn.quankhu.baove.app.ui.RoleSelectionActivity;
import vn.quankhu.baove.app.ui.WaitingApprovalActivity;
import vn.quankhu.baove.app.util.AppMode;
import vn.quankhu.baove.app.util.Prefs;
import vn.quankhu.baove.app.util.QrPayload;
import vn.quankhu.baove.app.util.UpdateChecker;
import vn.quankhu.baove.app.vpn.LocalVpnService;
import vn.quankhu.baove.app.worker.HeartbeatWorker;

public class MainActivity extends AppCompatActivity {

    private TextView tvAvatarInitials, tvSoldierName, tvSoldierUnit, tvApprovalBadge;
    private MaterialCardView cardProtectionHero;
    private TextView tvHeroLabel, tvCountdown, tvWindowRange;
    private TextView tvVpnTile, tvAdminTile, tvBlocklistTile, tvServerTile, tvPersonalEvents, tvMachineCode;
    private ImageView ivQrCode;
    private Button btnCheckUpdate, btnActionVpn;
    private ProgressBar progress;

    private ActivityResultLauncher<Intent> vpnLauncher;

    private boolean pendingForceTest = false;
    private boolean autoStartRequested = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);


        WeekendClock.init(this);

        String machineCode = Prefs.getMachineCode(this);
        String appMode = Prefs.getAppMode(this);

        if (appMode == null) {
            if (machineCode != null && !machineCode.isEmpty()) {
                AppMode.setSoldier(this);
                appMode = AppMode.SOLDIER;
            } else {
                startActivity(new Intent(this, RoleSelectionActivity.class));
                finish();
                return;
            }
        }

        if (AppMode.OFFICER.equals(appMode)) {
            if (Prefs.getJwt(this) == null) {
                startActivity(new Intent(this, OfficerLoginActivity.class));
            } else {
                startActivity(new Intent(this, OfficerHomeActivity.class));
            }
            finish();
            return;
        }

        String regStatus = Prefs.getLastStatus(this);

        if (machineCode == null || machineCode.isEmpty()) {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }

        if (!"APPROVED".equals(regStatus)) {
            startActivity(new Intent(this, WaitingApprovalActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);

        bindViews();

        // Nếu service đã bị kill mà Pref cũ vẫn báo VPN đang chạy thì phải xóa trạng thái sai.
        if (!LocalVpnService.isRunning() && Prefs.isVpnRunning(this)) {
            Prefs.setVpnRunning(this, false);
        }

        scheduleHeartbeatWorker();

        vpnLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                r -> {
                    if (r.getResultCode() == RESULT_OK) {
                        startVpnService();
                    } else {
                        autoStartRequested = false;
                    }
                }
        );

        btnCheckUpdate.setOnClickListener(v -> syncAllFromServer());

        btnActionVpn.setOnClickListener(v -> {
            boolean forceTest = Boolean.TRUE.equals(v.getTag());
            requestAndStartVpn(forceTest);
        });

        // Chỉ bản thử nghiệm: đổi được máy chủ là cắt được toàn bộ báo cáo về cán bộ.
        if (BuildConfig.DEBUG) {
            tvSoldierName.setOnLongClickListener(v -> {
                showEditBaseUrlDialog();
                return true;
            });
        }

        UpdateChecker.check(this);

        if (Prefs.getBlocklistVersion(this) == 0) {
            BlocklistSyncManager.sync(this, (ok, v, c, e) ->
                    runOnUiThread(this::refreshUi));
        }

        WeekendClock.sync(this, () ->
                runOnUiThread(() -> {
                    refreshUi();
                    maybeStartProtectionWatch();
                    maybeAutoStartVpn();
                }));

        EventQueue.registerNetworkCallback(this);
    }

    @Override
    protected void onResume() {
        super.onResume();

        WeekendClock.init(this);

        if (!LocalVpnService.isRunning() && Prefs.isVpnRunning(this)) {
            Prefs.setVpnRunning(this, false);
        }

        refreshUi();
        maybeStartProtectionWatch();
        maybeAutoStartVpn();
    }

    private void bindViews() {
        tvAvatarInitials = findViewById(R.id.tvAvatarInitials);
        tvSoldierName = findViewById(R.id.tvSoldierName);
        tvSoldierUnit = findViewById(R.id.tvSoldierUnit);
        tvApprovalBadge = findViewById(R.id.tvApprovalBadge);

        cardProtectionHero = findViewById(R.id.cardProtectionHero);
        tvHeroLabel = findViewById(R.id.tvHeroLabel);
        tvCountdown = findViewById(R.id.tvCountdown);
        tvWindowRange = findViewById(R.id.tvWindowRange);

        tvVpnTile = findViewById(R.id.tvVpnTile);
        tvAdminTile = findViewById(R.id.tvAdminTile);
        tvBlocklistTile = findViewById(R.id.tvBlocklistTile);
        tvServerTile = findViewById(R.id.tvServerTile);
        tvPersonalEvents = findViewById(R.id.tvPersonalEvents);

        ivQrCode = findViewById(R.id.ivQrCode);
        tvMachineCode = findViewById(R.id.tvMachineCode);

        btnCheckUpdate = findViewById(R.id.btnCheckUpdate);
        btnActionVpn = findViewById(R.id.btnActionVpn);
        progress = findViewById(R.id.progress);

        View officerMode = findViewById(R.id.tvOfficerMode);
        if (officerMode != null) {
            officerMode.setVisibility(View.GONE);
        }
    }

    private void maybeAutoStartVpn() {
        if (autoStartRequested) {
            return;
        }
        if (Prefs.isReleased(this)) {
            return;
        }

        if (!AppMode.isSoldier(this)) {
            return;
        }

        if (Prefs.getMachineCode(this) == null) {
            return;
        }

        if (!WeekendClock.isActive()) {
            return;
        }

        if (LocalVpnService.isRunning()) {
            autoStartRequested = false;
            return;
        }

        autoStartRequested = true;
        requestAndStartVpn(false);
    }

    private void maybeStartProtectionWatch() {
        if (!AppMode.isSoldier(this)) {
            return;
        }

        if (Prefs.isReleased(this)) {
            return;
        }

        if (Prefs.getMachineCode(this) == null) {
            return;
        }

        if (!WeekendClock.isActive()) {
            return;
        }

        Intent intent = new Intent(this, ProtectionWatchService.class);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    private void refreshUi() {
        String name = Prefs.getSoldierName(this);

        tvSoldierName.setText(name);
        tvAvatarInitials.setText(getInitials(name));
        tvSoldierUnit.setText(Prefs.getSoldierRank(this) + " · " + Prefs.getUnitName(this));
        tvApprovalBadge.setText("Đã duyệt");

        boolean vpnOn = LocalVpnService.isRunning();
        boolean adminOn = AdminManager.isActive(this);
        boolean weekend = WeekendClock.isActive();

        if (!vpnOn && Prefs.isVpnRunning(this)) {
            Prefs.setVpnRunning(this, false);
        }

        if (vpnOn) {
            autoStartRequested = false;

            cardProtectionHero.setCardBackgroundColor(ContextCompat.getColor(this, R.color.olive_700));
            tvHeroLabel.setText("● Bảo vệ đang bật");
            tvCountdown.setText(computeRemainingWeekendText());
            tvWindowRange.setText("Khung cuối tuần kết thúc 23:59 Chủ nhật");

            btnActionVpn.setVisibility(View.GONE);
            btnActionVpn.setTag(false);
        } else if (weekend) {
            cardProtectionHero.setCardBackgroundColor(ContextCompat.getColor(this, R.color.red_800));
            tvHeroLabel.setText("● Bảo vệ chưa bật");
            tvCountdown.setText("Cần bật ngay");
            tvWindowRange.setText("Đang trong khung cuối tuần, hãy bật VPN bảo vệ.");

            btnActionVpn.setVisibility(View.VISIBLE);
            btnActionVpn.setText("Bật bảo vệ ngay");
            btnActionVpn.setTag(false);
            btnActionVpn.setEnabled(true);
            btnActionVpn.setBackgroundTintList(
                    ContextCompat.getColorStateList(this, R.color.olive_700)
            );
        } else {
            cardProtectionHero.setCardBackgroundColor(ContextCompat.getColor(this, R.color.olive_950));
            tvHeroLabel.setText("Ngoài khung cuối tuần");
            tvCountdown.setText("App đang nghỉ");
            tvWindowRange.setText("Tự động bật vào 00:00 Thứ Bảy");

            if (BuildConfig.DEBUG) {
                btnActionVpn.setVisibility(View.VISIBLE);
                btnActionVpn.setText("Bật bảo vệ (Thử nghiệm)");
                btnActionVpn.setTag(true);
                btnActionVpn.setEnabled(true);
                btnActionVpn.setBackgroundTintList(
                        ContextCompat.getColorStateList(this, R.color.amber_600)
                );
            } else {
                btnActionVpn.setVisibility(View.GONE);
                btnActionVpn.setTag(false);
                btnActionVpn.setEnabled(false);
            }
        }

        tvVpnTile.setText(vpnOn ? "Đang bật" : "Đã tắt");
        tvVpnTile.setTextColor(ContextCompat.getColor(
                this, vpnOn ? R.color.olive_700 : R.color.red_600));

        tvAdminTile.setText(adminOn ? "Đang bật" : "Đã tắt");
        tvAdminTile.setTextColor(ContextCompat.getColor(
                this, adminOn ? R.color.olive_700 : R.color.red_600));

        int version = Prefs.getBlocklistVersion(this);

        new Thread(() -> {
            int count = 0;

            try {
                count = AppDatabase.get(this).blocklistDao().count();
            } catch (Exception ignored) {
            }

            final int c = count;

            runOnUiThread(() ->
                    tvBlocklistTile.setText("Bản v" + version + " (" + c + ")"));
        }).start();

        String logs = Prefs.getPersonalEvents(this);

        tvPersonalEvents.setText(logs.isEmpty()
                ? "Chưa có ghi nhận vi phạm nào trong tuần này."
                : logs);

        String code = Prefs.getMachineCode(this);
        tvMachineCode.setText(code);

        renderQr(QrPayload.encode(code, Prefs.getQrSignature(this)));
    }

    private void syncAllFromServer() {
        progress.setVisibility(View.VISIBLE);
        btnCheckUpdate.setEnabled(false);

        BlocklistSyncManager.sync(this, (ok, version, count, err) ->
                runOnUiThread(() -> {
                    tvServerTile.setText(ok ? "Tốt" : "Mất kết nối");
                    tvServerTile.setTextColor(ContextCompat.getColor(
                            this, ok ? R.color.olive_700 : R.color.amber_700));
                    refreshUi();
                }));

        String machineCode = Prefs.getMachineCode(this);

        ApiClient.get(this).status(machineCode)
                .enqueue(new Callback<RegisterResponse>() {
                    @Override
                    public void onResponse(Call<RegisterResponse> call,
                                           Response<RegisterResponse> res) {
                        progress.setVisibility(View.GONE);
                        btnCheckUpdate.setEnabled(true);

                        if (res.isSuccessful() && res.body() != null) {
                            Toast.makeText(MainActivity.this,
                                    "Đã đồng bộ: " + res.body().message,
                                    Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<RegisterResponse> call, Throwable t) {
                        progress.setVisibility(View.GONE);
                        btnCheckUpdate.setEnabled(true);

                        Toast.makeText(MainActivity.this,
                                "Lỗi mạng: " + t.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void requestAndStartVpn(boolean forceTest) {
        pendingForceTest = forceTest;

        Intent intent = VpnService.prepare(this);

        if (intent != null) {
            vpnLauncher.launch(intent);
        } else {
            startVpnService();
        }
    }

    private void startVpnService() {
        Intent i = new Intent(this, LocalVpnService.class);
        i.setAction(LocalVpnService.ACTION_START);
        i.putExtra(LocalVpnService.EXTRA_FORCE_TEST, pendingForceTest);

        pendingForceTest = false;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(i);
        } else {
            startService(i);
        }

        new android.os.Handler(android.os.Looper.getMainLooper())
                .postDelayed(this::refreshUi, 700);
    }

    private void renderQr(String data) {
        if (data == null || data.isEmpty()) {
            return;
        }

        try {
            BitMatrix bm = new QRCodeWriter().encode(data, BarcodeFormat.QR_CODE, 400, 400);
            Bitmap bmp = Bitmap.createBitmap(bm.getWidth(), bm.getHeight(), Bitmap.Config.RGB_565);

            for (int x = 0; x < bm.getWidth(); x++) {
                for (int y = 0; y < bm.getHeight(); y++) {
                    bmp.setPixel(x, y, bm.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }

            ivQrCode.setImageBitmap(bmp);
        } catch (Exception ignored) {
        }
    }

    private void scheduleHeartbeatWorker() {
        // Chỉ chạy worker khi thiết bị có kết nối mạng
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(
                HeartbeatWorker.class,
                15,
                TimeUnit.MINUTES
        )
                .setConstraints(constraints) // Thêm dòng này
                .build();

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "heartbeat_work",
                ExistingPeriodicWorkPolicy.KEEP,
                req
        );
    }

    private String computeRemainingWeekendText() {
        Calendar now = Calendar.getInstance();
        Calendar end = (Calendar) now.clone();

        int daysToSunday = (Calendar.SUNDAY - now.get(Calendar.DAY_OF_WEEK) + 7) % 7;

        end.add(Calendar.DAY_OF_YEAR, daysToSunday);
        end.set(Calendar.HOUR_OF_DAY, 23);
        end.set(Calendar.MINUTE, 59);
        end.set(Calendar.SECOND, 59);

        long diffMs = Math.max(0, end.getTimeInMillis() - now.getTimeInMillis());
        long hours = diffMs / 3600000L;
        long days = hours / 24;
        long remHours = hours % 24;

        return days > 0
                ? ("Còn " + days + " ngày " + remHours + " giờ")
                : ("Còn " + remHours + " giờ");
    }

    private String getInitials(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "QN";
        }

        String[] parts = fullName.trim().split("\\s+");

        if (parts.length == 1) {
            return parts[0].substring(0, 1).toUpperCase();
        }

        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }

    private void showEditBaseUrlDialog() {
        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        et.setText(Prefs.getBaseUrl(this));

        new AlertDialog.Builder(this)
                .setTitle("Cấu hình Server API")
                .setView(et)
                .setPositiveButton("Lưu", (d, w) -> {
                    Prefs.setBaseUrl(this, et.getText().toString());
                    ApiClient.invalidate();
                    Toast.makeText(this, "Đã lưu URL mới", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}