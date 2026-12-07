package vn.quankhu.baove.app;

import android.Manifest;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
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

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.concurrent.Executors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.admin.AdminManager;
import vn.quankhu.baove.app.admin.DeviceAdminReceiverEx;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.RegisterResponse;
import vn.quankhu.baove.app.data.AppDatabase;
import vn.quankhu.baove.app.data.BlocklistSyncManager;
import vn.quankhu.baove.app.ui.RegisterActivity;
import vn.quankhu.baove.app.util.Prefs;
import vn.quankhu.baove.app.vpn.LocalVpnService;

public class MainActivity extends AppCompatActivity {

    private TextView tvStatus, tvBlocklist, tvMachine, tvRegisterStatus;
    private Button btnSync, btnRegister, btnCheck, btnVpn, btnStopVpn, btnAdmin;
    private ProgressBar progress;

    private ImageView ivQrCode;

    private boolean vpnRunning = false;

    private ActivityResultLauncher<Intent> vpnConsentLauncher;
    private ActivityResultLauncher<String> notifPermLauncher;
    private ActivityResultLauncher<Intent> registerLauncher;

    private final android.os.Handler pollHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            String status = Prefs.getLastStatus(MainActivity.this);
            if("PENDING".equals(status) || "ROSTER_MISMATCH".equals(status))
                checkRegisterStatusSliently();
            pollHandler.postDelayed(this, 30000);
        }
    };

    private void checkRegisterStatusSliently() {
        String machineCode = Prefs.getMachineCode(this);
        if(machineCode == null) return;
        try {
            ApiClient.get(this).status(machineCode).enqueue(new Callback<RegisterResponse>() {
                @Override
                public void onResponse(Call<RegisterResponse> call, Response<RegisterResponse> response) {
                    if(response.isSuccessful() && response.body() != null){
                        RegisterResponse b = response.body();
                        String oldStatus = Prefs.getLastStatus(MainActivity.this);
                        if(!b.status.equals(oldStatus)){
                            Prefs.setLastStatus(MainActivity.this, b.status);
                            refreshMachineInfo();
                            Toast.makeText(MainActivity.this, "Trạng thái đăng ký: " + b.status, Toast.LENGTH_SHORT).show();
                        }
                    }
                }

                @Override
                public void onFailure(Call<RegisterResponse> call, Throwable throwable) {

                }
            });
        } catch (Exception e) {

        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvStatus = findViewById(R.id.tvStatus);
        tvBlocklist = findViewById(R.id.tvBlocklist);
        tvMachine = findViewById(R.id.tvMachine);
        tvRegisterStatus = findViewById(R.id.tvRegisterStatus);
        btnSync = findViewById(R.id.btnSync);
        btnRegister = findViewById(R.id.btnRegister);
        btnCheck = findViewById(R.id.btnCheck);
        btnVpn = findViewById(R.id.btnVpn);
        btnStopVpn = findViewById(R.id.btnStopVpn);
        progress = findViewById(R.id.progress);
        ivQrCode = findViewById(R.id.ivQrCode);

        vpnConsentLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                r -> {
                    if (r.getResultCode() == RESULT_OK) startVpn();
                });
        notifPermLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> requestVpnPermission());
        registerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                r -> refreshMachineInfo());

        btnSync.setOnClickListener(v -> syncBlocklist());
        btnRegister.setOnClickListener(v ->
                registerLauncher.launch(new Intent(this, RegisterActivity.class)));
        btnCheck.setOnClickListener(v -> checkRegisterStatus());
        btnVpn.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                requestVpnPermission();
            }
        });
        btnStopVpn.setOnClickListener(v -> stopVpn());

        // Long press vào status bar để đổi base URL
        tvStatus.setOnLongClickListener(v -> {
            showEditBaseUrlDialog();
            return true;
        });

        refreshMachineInfo();
        refreshBlocklistInfo();

        btnAdmin = findViewById(R.id.btnAdmin);
        btnAdmin.setOnClickListener(v -> {
            ComponentName cn = new ComponentName(this, DeviceAdminReceiverEx.class);
            Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, cn);
            i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Cho phép app phát hiện hành vi gỡ cài đặt trái phép.");
            startActivity(i);
        });

        findViewById(R.id.btnAdmin).setOnLongClickListener(v -> {
            // Nhấn giữ nút Quản trị để chuyển sang màn hình Đăng nhập Cán bộ
            startActivity(new Intent(this, vn.quankhu.baove.app.ui.OfficerLoginActivity.class));
            return true;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshMachineInfo();
        refreshVpnState();

        if(isWeekend() && !Prefs.isVpnRunning(this)){
            startVpn();
        }

        pollHandler.post(pollRunnable);

        if (AdminManager.isActive(this)) {
            btnAdmin.setText("Quản trị thiết bị: ĐÃ BẬT");
            btnAdmin.setEnabled(false);
        } else {
            btnAdmin.setText("Cấp quyền quản trị");
            btnAdmin.setEnabled(true);
        }
    }

    private void refreshVpnState() {
        boolean running = Prefs.isVpnRunning(this);
        if (running) {
            btnVpn.setVisibility(View.GONE);
            btnStopVpn.setVisibility(View.VISIBLE);
            tvStatus.setText("VPN đang chạy (Bảo vệ đang bật)");
        } else {
            btnVpn.setVisibility(View.VISIBLE);
            btnStopVpn.setVisibility(View.GONE);
            tvStatus.setText("Sẵn sàng");
        }
    }

    private void refreshMachineInfo() {
        String machineCode = Prefs.getMachineCode(this);
        String status = Prefs.getLastStatus(this);
        if (machineCode == null || machineCode.isEmpty()) {
            tvMachine.setText("Chưa đăng ký máy");
            ivQrCode.setVisibility(View.GONE);
            tvRegisterStatus.setText("");
            btnCheck.setEnabled(false);
        } else {
            tvMachine.setText("Mã máy: " + machineCode);
            ivQrCode.setVisibility(View.VISIBLE);
            generateQrCode(machineCode);
            tvRegisterStatus.setText("Trạng thái: " + (status == null ? "—" : status));
            btnCheck.setEnabled(true);
        }
    }

    private void generateQrCode(String data) {
        QRCodeWriter writer = new QRCodeWriter();
        try {
            BitMatrix bitMatrix = writer.encode(data, BarcodeFormat.QR_CODE, 512, 512);
            int width = bitMatrix.getWidth();
            int height = bitMatrix.getHeight();
            Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565);
            for(int x = 0; x < width; x++){
                for(int y = 0; y < height; y++){
                    bmp.setPixel(x, y, bitMatrix.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }
            ivQrCode.setImageBitmap(bmp);
        } catch (WriterException e) {
            e.printStackTrace();
        }
    }

    private void refreshBlocklistInfo() {
        int version = Prefs.getBlocklistVersion(this);
        tvBlocklist.setText(getString(R.string.status_blocklist_format, version, 0));

        new Thread(() -> {
            int count = 0;
            try { count = AppDatabase.get(this).blocklistDao().count(); }
            catch (Exception e) { android.util.Log.w("MainActivity", "count: " + e.getMessage()); }
            final int c = count;
            runOnUiThread(() ->
                    tvBlocklist.setText(getString(R.string.status_blocklist_format, version, c)));
        }, "count-bl").start();
    }

    private void syncBlocklist() {
        progress.setVisibility(View.VISIBLE);
        btnSync.setEnabled(false);
        tvStatus.setText("Đang tải blocklist...");
        BlocklistSyncManager.sync(this, (ok, version, count, error) -> runOnUiThread(() -> {
            progress.setVisibility(View.GONE);
            btnSync.setEnabled(true);
            if (ok) {
                tvStatus.setText("✓ Đã tải blocklist");
                // Dùng count có sẵn, không cần query lại DB
                tvBlocklist.setText(getString(R.string.status_blocklist_format, version, count));
                Toast.makeText(this, "Đã tải " + count + " domain (v" + version + ")",
                        Toast.LENGTH_SHORT).show();
            } else {
                tvStatus.setText("✗ Lỗi tải blocklist: " + error);
            }
        }));
    }

    private void checkRegisterStatus() {
        String machineCode = Prefs.getMachineCode(this);
        if (machineCode == null) return;
        progress.setVisibility(View.VISIBLE);
        btnCheck.setEnabled(false);
        try {
            ApiClient.get(this).status(machineCode).enqueue(new Callback<RegisterResponse>() {
                @Override
                public void onResponse(Call<RegisterResponse> call, Response<RegisterResponse> res) {
                    progress.setVisibility(View.GONE);
                    btnCheck.setEnabled(true);
                    if (!res.isSuccessful() || res.body() == null) {
                        tvRegisterStatus.setText("Không kiểm tra được (HTTP " + res.code() + ")");
                        return;
                    }
                    RegisterResponse b = res.body();
                    Prefs.setLastStatus(MainActivity.this, b.status);
                    tvRegisterStatus.setText("Trạng thái: " + b.status + " — " + b.message);
                }

                @Override
                public void onFailure(Call<RegisterResponse> call, Throwable t) {
                    progress.setVisibility(View.GONE);
                    btnCheck.setEnabled(true);
                    tvRegisterStatus.setText("Lỗi mạng: " + t.getMessage());
                }
            });
        } catch (Exception e) {
            progress.setVisibility(View.GONE);
            btnCheck.setEnabled(true);
            tvRegisterStatus.setText("Lỗi: " + e.getMessage());
        }
    }

    private void requestVpnPermission() {
        Intent intent = VpnService.prepare(this);
        if (intent != null) vpnConsentLauncher.launch(intent);
        else startVpn();
    }

    private void startVpn() {
//        if(!isWeekend()){
//            Toast.makeText(this, "Chỉ bật bảo vệ vào cuối tuần (T7, CN)", Toast.LENGTH_LONG).show();
//            return;
//        }
        requestIgnoreBatteryOptimization();
        Intent i = new Intent(this, LocalVpnService.class);
        i.setAction(LocalVpnService.ACTION_START);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i);
        else startService(i);

        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(this::refreshVpnState, 1000);
    }

    private void stopVpn() {
        Intent i = new Intent(this, LocalVpnService.class);
        i.setAction(LocalVpnService.ACTION_STOP);
        startService(i);
        vpnRunning = false;
        btnVpn.setVisibility(View.VISIBLE);
        btnStopVpn.setVisibility(View.GONE);
        tvStatus.setText("VPN đã tắt");
    }

    private void showEditBaseUrlDialog() {
        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        et.setText(Prefs.getBaseUrl(this));
        new AlertDialog.Builder(this)
                .setTitle("Server API base URL")
                .setMessage("Emulator: http://10.0.2.2:8080\nMáy thật: http://192.168.x.x:8080")
                .setView(et)
                .setPositiveButton("Lưu", (d, w) -> {
                    Prefs.setBaseUrl(this, et.getText().toString());
                    ApiClient.invalidate();
                    Toast.makeText(this, "Đã cập nhật", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void requestIgnoreBatteryOptimization() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                Intent intent = new Intent();
                intent.setAction(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                intent.setData(android.net.Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            }
        }
    }

    private boolean isWeekend() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        int day = c.get(java.util.Calendar.DAY_OF_WEEK);
//        return day == java.util.Calendar.SATURDAY || day == java.util.Calendar.SUNDAY;
        return false;
    }
}