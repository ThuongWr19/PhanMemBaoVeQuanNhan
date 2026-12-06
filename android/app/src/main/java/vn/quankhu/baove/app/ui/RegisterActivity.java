package vn.quankhu.baove.app.ui;

import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.RegisterRequest;
import vn.quankhu.baove.app.api.dto.RegisterResponse;
import vn.quankhu.baove.app.api.dto.UnitDto;
import vn.quankhu.baove.app.util.Prefs;

public class RegisterActivity extends AppCompatActivity {

    private TextInputEditText etFullName, etServiceNumber, etBirthDate, etRank, etPosition,
            etPhone, etBrand, etModel, etImei;
    private Spinner spUnit;
    private Button btnSubmit;
    private ProgressBar progress;
    private TextView tvError;
    private CheckBox cbAgree;

    private final List<UnitDto> units = new ArrayList<>();
    private final List<String> unitLabels = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        etFullName = findViewById(R.id.etFullName);
        etServiceNumber = findViewById(R.id.etServiceNumber);
        etBirthDate = findViewById(R.id.etBirthDate);
        etRank = findViewById(R.id.etRank);
        etPosition = findViewById(R.id.etPosition);
        etPhone = findViewById(R.id.etPhone);
        etBrand = findViewById(R.id.etBrand);
        etModel = findViewById(R.id.etModel);
        etImei = findViewById(R.id.etImei);
        spUnit = findViewById(R.id.spUnit);
        btnSubmit = findViewById(R.id.btnSubmit);
        progress = findViewById(R.id.progress);
        tvError = findViewById(R.id.tvError);

        // Auto-fill device info
        etBrand.setText(Build.MANUFACTURER);
        etModel.setText(Build.MODEL);

        cbAgree = findViewById(R.id.cbAgree);

        loadUnits();
        btnSubmit.setOnClickListener(v -> submit());
    }

    private void loadUnits() {
        progress.setVisibility(View.VISIBLE);
        tvError.setVisibility(View.GONE);
        try {
            ApiClient.get(this).getUnits().enqueue(new Callback<List<UnitDto>>() {
                @Override
                public void onResponse(Call<List<UnitDto>> call, Response<List<UnitDto>> res) {
                    progress.setVisibility(View.GONE);
                    if (!res.isSuccessful() || res.body() == null) {
                        showError("Không tải được đơn vị (HTTP " + res.code() + ")");
                        return;
                    }
                    units.clear();
                    unitLabels.clear();
                    for (UnitDto u : res.body()) {
                        units.add(u);
                        unitLabels.add(u.name + " (" + u.code + ")");
                    }
                    ArrayAdapter<String> ad = new ArrayAdapter<>(
                            RegisterActivity.this,
                            android.R.layout.simple_spinner_item,
                            unitLabels);
                    ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                    spUnit.setAdapter(ad);
                }

                @Override
                public void onFailure(Call<List<UnitDto>> call, Throwable t) {
                    progress.setVisibility(View.GONE);
                    showError("Lỗi mạng: " + t.getMessage());
                }
            });
        } catch (Exception e) {
            progress.setVisibility(View.GONE);
            showError("Lỗi: " + e.getMessage());
        }
    }

    private void submit() {
        tvError.setVisibility(View.GONE);

        if(!cbAgree.isChecked()){
            showError("Bạn phải đồng ý với quy chế để tiếp tục");
            return;
        }

        String fullName = text(etFullName);
        String serviceNumber = text(etServiceNumber);
        int unitIdx = spUnit.getSelectedItemPosition();

        if (fullName.isEmpty()) { showError("Thiếu họ tên"); return; }
        if (serviceNumber.isEmpty()) { showError("Thiếu số hiệu"); return; }
        if (units.isEmpty() || unitIdx < 0 || unitIdx >= units.size()) {
            showError("Chưa chọn đơn vị"); return;
        }

        RegisterRequest req = new RegisterRequest();
        req.fullName = fullName;
        req.serviceNumber = serviceNumber;
        req.birthDate = text(etBirthDate);
        req.rank = text(etRank);
        req.position = text(etPosition);
        req.unitId = units.get(unitIdx).id;
        req.phone = text(etPhone);

        req.deviceBrand = text(etBrand);
        req.deviceModel = text(etModel);
        req.androidVersion = String.valueOf(Build.VERSION.RELEASE);
        req.androidId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
        req.imei = text(etImei);
        req.appVersion = "1.0.0";
        req.photoBase64 = null;

        progress.setVisibility(View.VISIBLE);
        btnSubmit.setEnabled(false);
        try {
            ApiClient.get(this).register(req).enqueue(new Callback<RegisterResponse>() {
                @Override
                public void onResponse(Call<RegisterResponse> call, Response<RegisterResponse> res) {
                    progress.setVisibility(View.GONE);
                    btnSubmit.setEnabled(true);
                    if (!res.isSuccessful() || res.body() == null) {
                        String msg = "HTTP " + res.code();
                        try {
                            if (res.errorBody() != null) msg += " — " + res.errorBody().string();
                        } catch (Exception ignored) {}
                        showError("Đăng ký thất bại: " + msg);
                        return;
                    }
                    RegisterResponse body = res.body();
                    Prefs.saveRegistration(
                            RegisterActivity.this,
                            body.machineCode,
                            body.qrSignature,
                            body.status);
                    new androidx.appcompat.app.AlertDialog.Builder(RegisterActivity.this)
                            .setTitle("Đăng ký thành công")
                            .setMessage(
                                    "Mã máy: " + body.machineCode + "\n\n" +
                                            "Trạng thái: " + body.status + "\n\n" +
                                            body.message)
                            .setPositiveButton("OK", (d, w) -> finish())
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
        } catch (Exception e) {
            progress.setVisibility(View.GONE);
            btnSubmit.setEnabled(true);
            showError("Lỗi: " + e.getMessage());
        }
    }

    private static String text(TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    private void showError(String msg) {
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
    }
}