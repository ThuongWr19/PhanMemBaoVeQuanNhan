package vn.quankhu.baove.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultCaller;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import vn.quankhu.baove.app.vpn.LocalVpnService;

public class MainActivity extends AppCompatActivity {

    private TextView tvStatus;
    private ActivityResultLauncher<Intent> vpnConsentLauncher;
    private ActivityResultLauncher<String> notifPermLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvStatus = findViewById(R.id.tvStatus);
        Button btnStart = findViewById(R.id.btnStart);
        Button btnStop = findViewById(R.id.btnStop);

        vpnConsentLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if(result.getResultCode() == Activity.RESULT_OK)
                        startVpn();
                    else {
                        Toast.makeText(this, "Bạn đã từ chối cấp quyền VPN", Toast.LENGTH_LONG).show();
                        tvStatus.setText("VPN chưa được cấp quyền");
                    }
                });

        notifPermLauncher = registerForActivityResult(
              new ActivityResultContracts.RequestPermission(),
              granted -> {
                  if(!granted)
                      Toast.makeText(this, "Cần quyền thông báo để VPN chạy nền", Toast.LENGTH_LONG).show();
                  requestVpnPermission();
              });

        btnStart.setOnClickListener(v-> {
            if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                   notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            else
                requestVpnPermission();
        });

        btnStop.setOnClickListener(v -> stopVpn());
    }

    private void requestVpnPermission() {
        Intent consent = VpnService.prepare(this);
        if(consent != null)
            vpnConsentLauncher.launch(consent);
        else
            startVpn();
    }

    private void startVpn() {
        Intent intent = new Intent(this, LocalVpnService.class);
        intent.setAction(LocalVpnService.ACTION_START);
        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            startForegroundService(intent);
        else
            startService(intent);
        tvStatus.setText("VPN đang bật");
        Toast.makeText(this, "Đang bật VPN...", Toast.LENGTH_SHORT).show();
    }

    private void stopVpn() {
        Intent intent = new Intent(this, LocalVpnService.class);
        intent.setAction(LocalVpnService.ACTION_STOP);
        startService(intent);
        tvStatus.setText("VPN đã tắt");
    }
}