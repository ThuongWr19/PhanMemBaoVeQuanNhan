package vn.quankhu.baove.app.ui;

import android.Manifest;
import android.app.DatePickerDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ViewFlipper;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.textfield.TextInputEditText;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.admin.AdminManager;
import vn.quankhu.baove.app.admin.DeviceAdminReceiverEx;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.RegisterRequest;
import vn.quankhu.baove.app.api.dto.RegisterResponse;
import vn.quankhu.baove.app.api.dto.RegulationResponse;
import vn.quankhu.baove.app.api.dto.UnitDto;
import vn.quankhu.baove.app.util.Prefs;

public class OnboardingActivity extends AppCompatActivity {

    private ViewFlipper viewFlipper;
    private TextView tvStepTitle, tvStepIndicator;
    private View viewStep1Bar, viewStep2Bar, viewStep3Bar;

    // Step 1: Permissions
    private TextView tvPermVpnStatus, tvPermAdminStatus, tvPermNotifStatus, tvPermBatteryStatus, tvPermBatteryHint, tvRegulationTitle;
    private Button btnPermVpn, btnPermAdmin, btnPermNotif, btnPermBattery, btnNextStep1;

    // Step 2: Soldier Info
    private ImageView ivAvatar;
    private TextInputEditText etFullName, etServiceNumber, etBirthDate, etRank, etPosition, etPhone;
    private Spinner spUnit;
    private String currentPhotoBase64;
    private final List<UnitDto> units = new ArrayList<>();

    // Step 3: Device & Regulation
    private TextView tvDeviceBrand, tvDeviceModel, tvDeviceAndroid, tvDeviceId, tvScrollHint, tvError;
    private TextInputEditText etImei;
    private ScrollView svRegulation;
    private CheckBox cbAgree;
    private Button btnSubmit;
    private ProgressBar progress;

    private ActivityResultLauncher<Intent> vpnLauncher, adminLauncher, batteryLauncher, photoLauncher;
    private ActivityResultLauncher<String> notifLauncher, cameraPermLauncher;

    private String currentRegulationVersion = null;
    private boolean regulationLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);

        bindViews();
        setupLaunchers();
        setupStep1();
        setupStep2();
        setupStep3();

        showStep(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPermissionStates();
    }

    private void bindViews() {
        viewFlipper = findViewById(R.id.viewFlipper);
        tvStepTitle = findViewById(R.id.tvStepTitle);
        tvStepIndicator = findViewById(R.id.tvStepIndicator);
        viewStep1Bar = findViewById(R.id.viewStep1Bar);
        viewStep2Bar = findViewById(R.id.viewStep2Bar);
        viewStep3Bar = findViewById(R.id.viewStep3Bar);

        tvPermVpnStatus = findViewById(R.id.tvPermVpnStatus);
        tvPermAdminStatus = findViewById(R.id.tvPermAdminStatus);
        tvPermNotifStatus = findViewById(R.id.tvPermNotifStatus);
        tvPermBatteryStatus = findViewById(R.id.tvPermBatteryStatus);
        tvPermBatteryHint = findViewById(R.id.tvPermBatteryHint);
        btnPermVpn = findViewById(R.id.btnPermVpn);
        btnPermAdmin = findViewById(R.id.btnPermAdmin);
        btnPermNotif = findViewById(R.id.btnPermNotif);
        btnPermBattery = findViewById(R.id.btnPermBattery);
        btnNextStep1 = findViewById(R.id.btnNextStep1);

        ivAvatar = findViewById(R.id.ivAvatar);
        etFullName = findViewById(R.id.etFullName);
        etServiceNumber = findViewById(R.id.etServiceNumber);
        etBirthDate = findViewById(R.id.etBirthDate);
        etRank = findViewById(R.id.etRank);
        etPosition = findViewById(R.id.etPosition);
        etPhone = findViewById(R.id.etPhone);
        spUnit = findViewById(R.id.spUnit);

        tvDeviceBrand = findViewById(R.id.tvDeviceBrand);
        tvDeviceModel = findViewById(R.id.tvDeviceModel);
        tvDeviceAndroid = findViewById(R.id.tvDeviceAndroid);
        tvDeviceId = findViewById(R.id.tvDeviceId);
        etImei = findViewById(R.id.etImei);
        svRegulation = findViewById(R.id.svRegulation);
        tvScrollHint = findViewById(R.id.tvScrollHint);
        cbAgree = findViewById(R.id.cbAgree);
        tvError = findViewById(R.id.tvError);
        btnSubmit = findViewById(R.id.btnSubmit);
        progress = findViewById(R.id.progress);
    }

    private void setupLaunchers() {
        vpnLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> refreshPermissionStates());
        adminLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> refreshPermissionStates());
        batteryLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> refreshPermissionStates());
        notifLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), g -> refreshPermissionStates());
        photoLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null && result.getData().getExtras() != null) {
                Bitmap bmp = (Bitmap) result.getData().getExtras().get("data");
                if (bmp != null) {
                    ivAvatar.setImageBitmap(bmp);
                    Executors.newSingleThreadExecutor().execute(() -> {
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        bmp.compress(Bitmap.CompressFormat.JPEG, 55, baos);
                        String b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
                        runOnUiThread(() -> {
                            currentPhotoBase64 = b64;
                            Toast.makeText(this, "Đã chụp ảnh chân dung", Toast.LENGTH_SHORT).show();
                        });
                    });
                }
            }
        });
        cameraPermLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        photoLauncher.launch(new Intent(MediaStore.ACTION_IMAGE_CAPTURE));
                    } else {
                        Toast.makeText(this, "Cần cấp quyền Camera để chụp ảnh chân dung", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void setupStep1() {
        String brand = Build.MANUFACTURER.toLowerCase(Locale.ROOT);
        if (brand.contains("xiaomi") || brand.contains("redmi")) {
            tvPermBatteryHint.setText("Xiaomi/Redmi: Chọn Pin > Không hạn chế để không tự tắt ngầm.");
        } else if (brand.contains("oppo") || brand.contains("realme")) {
            tvPermBatteryHint.setText("Oppo/Realme: Cho phép chạy nền và Tự khởi chạy trong Cài đặt Pin.");
        } else if (brand.contains("vivo")) {
            tvPermBatteryHint.setText("Vivo: Chọn Tiêu thụ pin nền cao > Cho phép.");
        } else if (brand.contains("samsung")) {
            tvPermBatteryHint.setText("Samsung: Chọn Pin > Không giới hạn.");
        }

        btnPermVpn.setOnClickListener(v -> {
            Intent i = VpnService.prepare(this);
            if (i != null) vpnLauncher.launch(i);
            else refreshPermissionStates();
        });

        btnPermAdmin.setOnClickListener(v -> {
            ComponentName cn = new ComponentName(this, DeviceAdminReceiverEx.class);
            Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, cn);
            i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Bắt buộc cấp quyền quản trị để phát hiện gỡ cài đặt trái phép.");
            adminLauncher.launch(i);
        });

        btnPermNotif.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        });

        btnPermBattery.setOnClickListener(v -> {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            i.setData(Uri.parse("package:" + getPackageName()));
            batteryLauncher.launch(i);
        });

        btnNextStep1.setOnClickListener(v -> showStep(1));
    }

    private void refreshPermissionStates() {
        boolean vpnOk = (VpnService.prepare(this) == null);
        boolean adminOk = AdminManager.isActive(this);
        boolean notifOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        boolean batteryOk = pm == null || pm.isIgnoringBatteryOptimizations(getPackageName());

        applyPermUi(vpnOk, tvPermVpnStatus, btnPermVpn);
        applyPermUi(adminOk, tvPermAdminStatus, btnPermAdmin);
        applyPermUi(notifOk, tvPermNotifStatus, btnPermNotif);
        applyPermUi(batteryOk, tvPermBatteryStatus, btnPermBattery);

        int missing = (vpnOk ? 0 : 1) + (adminOk ? 0 : 1) + (notifOk ? 0 : 1) + (batteryOk ? 0 : 1);
        if (missing == 0) {
            btnNextStep1.setEnabled(true);
            btnNextStep1.setText("Tiếp tục: thông tin người");
        } else {
            btnNextStep1.setEnabled(false);
            btnNextStep1.setText("Tiếp tục (còn " + missing + " quyền)");
        }
    }

    private void applyPermUi(boolean granted, TextView statusTv, Button btn) {
        if (granted) {
            statusTv.setText("✓ Đã cấp");
            statusTv.setTextColor(ContextCompat.getColor(this, R.color.olive_700));
            btn.setText("Đã cấp");
            btn.setEnabled(false);
        } else {
            statusTv.setText("Chưa cấp");
            statusTv.setTextColor(ContextCompat.getColor(this, R.color.amber_700));
            btn.setText("Cấp quyền");
            btn.setEnabled(true);
        }
    }

    private void setupStep2() {
        findViewById(R.id.btnTakePhoto).setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                photoLauncher.launch(new Intent(MediaStore.ACTION_IMAGE_CAPTURE));
            } else {
                cameraPermLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        etBirthDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            new DatePickerDialog(this, (view, y, m, d) ->
                    etBirthDate.setText(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)),
                    2002, 0, 1).show();
        });

        loadUnits();

        findViewById(R.id.btnBackStep2).setOnClickListener(v -> showStep(0));
        findViewById(R.id.btnNextStep2).setOnClickListener(v -> {
            if (currentPhotoBase64 == null) {
                Toast.makeText(this, "Vui lòng chụp ảnh chân dung tại chỗ", Toast.LENGTH_SHORT).show();
                return;
            }
            if (text(etFullName).isEmpty() || text(etServiceNumber).isEmpty() || text(etBirthDate).isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập đầy đủ Họ tên, Số hiệu và Ngày sinh", Toast.LENGTH_SHORT).show();
                return;
            }
            if (units.isEmpty() || spUnit.getSelectedItemPosition() < 0) {
                Toast.makeText(this, "Chưa chọn đơn vị", Toast.LENGTH_SHORT).show();
                return;
            }
            showStep(2);
        });
    }

    private void loadUnits() {
        try {
            ApiClient.get(this).getUnits().enqueue(new Callback<List<UnitDto>>() {
                @Override
                public void onResponse(Call<List<UnitDto>> call, Response<List<UnitDto>> res) {
                    if (!res.isSuccessful() || res.body() == null) return;
                    units.clear();
                    List<String> labels = new ArrayList<>();
                    for (UnitDto u : res.body()) {
                        units.add(u);
                        labels.add(u.name + " (" + u.code + ")");
                    }
                    ArrayAdapter<String> ad = new ArrayAdapter<>(OnboardingActivity.this,
                            android.R.layout.simple_spinner_item, labels);
                    ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                    spUnit.setAdapter(ad);
                }
                @Override public void onFailure(Call<List<UnitDto>> call, Throwable t) {}
            });
        } catch (Exception ignored) {}
    }

    private void setupStep3() {
        tvDeviceBrand.setText(Build.MANUFACTURER);
        tvDeviceModel.setText(Build.MODEL);
        tvDeviceAndroid.setText("Android " + Build.VERSION.RELEASE);
        tvDeviceId.setText(Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID));

        tvRegulationTitle = findViewById(R.id.tvRegulationTitle);
        svRegulation = findViewById(R.id.svRegulation);
        tvScrollHint = findViewById(R.id.tvScrollHint);
        cbAgree = findViewById(R.id.cbAgree);

        // Tải quy chế từ server
        loadRegulationFromServer();

        // Bắt buộc cuộn hết quy chế mới mở khóa CheckBox (A-04)
        svRegulation.getViewTreeObserver().addOnScrollChangedListener(() -> {
            View child = svRegulation.getChildAt(0);
            if (child != null) {
                int diff = child.getBottom() - (svRegulation.getHeight() + svRegulation.getScrollY());
                if (diff <= 20 && !cbAgree.isEnabled() && regulationLoaded) {
                    cbAgree.setEnabled(true);
                    tvScrollHint.setText("✓ Đã đọc hết quy chế. Tích chọn để xác nhận.");
                    tvScrollHint.setTextColor(ContextCompat.getColor(this, R.color.olive_700));
                }
            }
        });

        findViewById(R.id.btnBackStep3).setOnClickListener(v -> showStep(1));
        btnSubmit.setOnClickListener(v -> submitRegistration());
    }

    private void submitRegistration() {
        tvError.setVisibility(View.GONE);

        if (!regulationLoaded || currentRegulationVersion == null) {
            showError("Chưa tải được quy chế. Kiểm tra kết nối máy chủ và thử lại.");
            return;
        }

        String imei = text(etImei);
        if (imei.length() < 8) {
            showError("Vui lòng nhập IMEI máy (bấm *#06# để lấy)");
            return;
        }
        if (!cbAgree.isChecked()) {
            showError("Bạn phải cuộn đọc hết và tích đồng ý với quy chế");
            return;
        }

        UnitDto unit = units.get(spUnit.getSelectedItemPosition());
        RegisterRequest req = new RegisterRequest();
        req.fullName = text(etFullName);
        req.serviceNumber = text(etServiceNumber);
        req.birthDate = text(etBirthDate);
        req.rank = text(etRank);
        req.position = text(etPosition);
        req.unitId = unit.id;
        req.phone = text(etPhone);
        req.deviceBrand = Build.MANUFACTURER;
        req.deviceModel = Build.MODEL;
        req.androidVersion = String.valueOf(Build.VERSION.RELEASE);
        req.androidId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
        req.imei = imei;
        req.appVersion = "1.0.0";
        req.photoBase64 = currentPhotoBase64;
        req.rulesVersion = currentRegulationVersion;   // MỚI

        progress.setVisibility(View.VISIBLE);
        btnSubmit.setEnabled(false);

        ApiClient.get(this).register(req).enqueue(new Callback<RegisterResponse>() {
            @Override
            public void onResponse(Call<RegisterResponse> call, Response<RegisterResponse> res) {
                progress.setVisibility(View.GONE);
                btnSubmit.setEnabled(true);
                if (!res.isSuccessful() || res.body() == null) {
                    showError("Đăng ký thất bại (HTTP " + res.code() + ")");
                    return;
                }
                RegisterResponse body = res.body();
                Prefs.saveRegistration(OnboardingActivity.this, body.machineCode, body.qrSignature, body.status);
                Prefs.setLastMessage(OnboardingActivity.this, body.message);
                Prefs.saveSoldierProfile(OnboardingActivity.this, req.fullName, req.serviceNumber,
                        req.rank.isEmpty() ? "Quân nhân" : req.rank, unit.name);
                new AlertDialog.Builder(OnboardingActivity.this)
                        .setTitle("Đã gửi đăng ký")
                        .setMessage("Mã máy: " + body.machineCode + "\n\n" + body.message)
                        .setPositiveButton("Tiếp tục", (d, w) -> {
                            startActivity(new Intent(OnboardingActivity.this, WaitingApprovalActivity.class));
                            finish();
                        })
                        .setCancelable(false)
                        .show();
            }

            @Override
            public void onFailure(Call<RegisterResponse> call, Throwable t) {
                progress.setVisibility(View.GONE);
                btnSubmit.setEnabled(true);
                showError("Lỗi mạng: " + t.getMessage());
            }
        });
    }

    private void showStep(int index) {
        viewFlipper.setDisplayedChild(index);
        tvStepIndicator.setText("Bước " + (index + 1) + "/3");
        int olive = ContextCompat.getColor(this, R.color.olive_700);
        int gray = ContextCompat.getColor(this, R.color.border_subtle);
        viewStep1Bar.setBackgroundColor(olive);
        viewStep2Bar.setBackgroundColor(index >= 1 ? olive : gray);
        viewStep3Bar.setBackgroundColor(index >= 2 ? olive : gray);

        if (index == 0) tvStepTitle.setText("Cài đặt bảo vệ");
        else if (index == 1) tvStepTitle.setText("Đăng ký người dùng");
        else tvStepTitle.setText("Thông tin máy và quy chế");
    }

    private void showError(String msg) {
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
    }

    private static String text(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }
    private void loadRegulationFromServer() {
        cbAgree.setEnabled(false);
        cbAgree.setChecked(false);
        tvScrollHint.setText("↓ Đang tải quy chế từ máy chủ...");
        tvScrollHint.setTextColor(ContextCompat.getColor(this, R.color.amber_700));

        try {
            ApiClient.get(this).getCurrentRegulation().enqueue(new Callback<RegulationResponse>() {
                @Override
                public void onResponse(Call<RegulationResponse> call, Response<RegulationResponse> res) {
                    if (res.isSuccessful() && res.body() != null) {
                        RegulationResponse body = res.body();
                        currentRegulationVersion = body.version;
                        regulationLoaded = true;

                        if (tvRegulationTitle != null) {
                            tvRegulationTitle.setText(body.title + " (v" + body.version + ")");
                        }
                        // Tìm TextView nội dung trong ScrollView và set text
                        TextView tvContent = svRegulation.findViewById(R.id.tvRegulationContent);
                        if (tvContent != null) {
                            tvContent.setText(body.content);
                        }

                        tvScrollHint.setText("↓ Cuộn đọc hết quy chế để bật ô xác nhận");
                        tvScrollHint.setTextColor(ContextCompat.getColor(OnboardingActivity.this, R.color.amber_700));
                    } else {
                        handleRegulationLoadError("Không tải được quy chế (HTTP " + res.code() + ")");
                    }
                }

                @Override
                public void onFailure(Call<RegulationResponse> call, Throwable t) {
                    handleRegulationLoadError("Lỗi mạng khi tải quy chế: " + t.getMessage());
                }
            });
        } catch (Exception e) {
            handleRegulationLoadError("Lỗi kết nối máy chủ: " + e.getMessage());
        }
    }

    private void handleRegulationLoadError(String message) {
        regulationLoaded = false;
        currentRegulationVersion = null;
        cbAgree.setEnabled(false);
        tvScrollHint.setText("⚠ " + message);
        tvScrollHint.setTextColor(ContextCompat.getColor(this, R.color.red_600));
    }
}