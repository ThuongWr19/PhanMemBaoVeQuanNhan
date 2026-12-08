package vn.quankhu.baove.app.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.textfield.TextInputEditText;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import vn.quankhu.baove.app.OfficerAlertService;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.LoginRequest;
import vn.quankhu.baove.app.api.dto.LoginResponse;
import vn.quankhu.baove.app.api.dto.OtpVerifyRequest;
import vn.quankhu.baove.app.api.dto.OtpVerifyResponse;
import vn.quankhu.baove.app.util.Prefs;

public class OfficerLoginActivity extends AppCompatActivity {

    private TextInputEditText etUser, etPass, etOtp;
    private LinearLayout layoutOtp;
    private String currentSessionToken;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_login);

        etUser = findViewById(R.id.etUser);
        etPass = findViewById(R.id.etPass);
        etOtp = findViewById(R.id.etOtp);
        layoutOtp = findViewById(R.id.layoutOtp);

        findViewById(R.id.btnLogin).setOnClickListener(v -> doLogin());
        findViewById(R.id.btnVerifyOtp).setOnClickListener(v -> doVerifyOtp());

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED) {

                androidx.core.app.ActivityCompat.requestPermissions(
                        this,
                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                        1001
                );
            }
        }
    }

    private void doLogin() {
        String u = etUser.getText().toString().trim();
        String p = etPass.getText().toString().trim();

        if (u.isEmpty() || p.isEmpty()) {
            return;
        }

        ApiClient.get(this).login(new LoginRequest(u, p))
                .enqueue(new Callback<LoginResponse>() {
                    @Override
                    public void onResponse(Call<LoginResponse> call, Response<LoginResponse> res) {
                        if (res.isSuccessful() && res.body() != null) {
                            if (res.body().otpRequired) {
                                currentSessionToken = res.body().sessionToken;
                                layoutOtp.setVisibility(View.VISIBLE);

                                TextView tvDevOtp = findViewById(R.id.tvDevOtp);

                                String devOtp = res.body().devOtpCode;

                                if (devOtp != null && !devOtp.isEmpty()) {
                                    tvDevOtp.setVisibility(View.VISIBLE);
                                    tvDevOtp.setText("Mã OTP demo: " + devOtp);

                                    // Nếu muốn tiện hơn khi demo, có thể tự điền luôn:
                                    etOtp.setText(devOtp);
                                } else {
                                    tvDevOtp.setVisibility(View.GONE);
                                }

                                Toast.makeText(
                                        OfficerLoginActivity.this,
                                        "Vui lòng nhập OTP",
                                        Toast.LENGTH_SHORT
                                ).show();
                            } else {
                                Toast.makeText(OfficerLoginActivity.this,
                                        "Tài khoản cần bật OTP",
                                        Toast.LENGTH_SHORT).show();
                            }
                        } else {
                            Toast.makeText(OfficerLoginActivity.this,
                                    "Sai tài khoản hoặc mật khẩu",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<LoginResponse> call, Throwable t) {
                        Toast.makeText(OfficerLoginActivity.this,
                                "Lỗi mạng: " + t.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void doVerifyOtp() {
        String otp = etOtp.getText().toString().trim();

        if (otp.isEmpty() || currentSessionToken == null) {
            return;
        }

        ApiClient.get(this).verifyOtp(new OtpVerifyRequest(currentSessionToken, otp))
                .enqueue(new Callback<OtpVerifyResponse>() {
                    @Override
                    public void onResponse(Call<OtpVerifyResponse> call, Response<OtpVerifyResponse> res) {
                        if (res.isSuccessful() && res.body() != null) {

                            Prefs.setJwt(OfficerLoginActivity.this, res.body().accessToken);
                            Prefs.saveOfficerProfile(
                                    OfficerLoginActivity.this,
                                    res.body().fullName,
                                    res.body().role
                            );

                            Toast.makeText(OfficerLoginActivity.this,
                                    "Đăng nhập thành công: " + res.body().fullName,
                                    Toast.LENGTH_SHORT).show();

                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                                if (!Settings.canDrawOverlays(OfficerLoginActivity.this)) {
                                    Intent intent = new Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:" + getPackageName())
                                    );
                                    startActivity(intent);

                                    Toast.makeText(OfficerLoginActivity.this,
                                            "Cần cấp quyền 'Hiển thị trên ứng dụng khác' để nhận cảnh báo",
                                            Toast.LENGTH_LONG).show();
                                }
                            }

                            Intent serviceIntent = new Intent(
                                    OfficerLoginActivity.this,
                                    OfficerAlertService.class
                            );

                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                startForegroundService(serviceIntent);
                            } else {
                                startService(serviceIntent);
                            }

                            startActivity(new Intent(
                                    OfficerLoginActivity.this,
                                    OfficerHomeActivity.class
                            ));

                            finish();
                        } else {
                            Toast.makeText(OfficerLoginActivity.this,
                                    "Sai OTP",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<OtpVerifyResponse> call, Throwable t) {
                        Toast.makeText(OfficerLoginActivity.this,
                                "Lỗi mạng: " + t.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }
}