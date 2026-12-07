package vn.quankhu.baove.app.ui;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import vn.quankhu.baove.app.MainActivity;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.admin.AdminManager;
import vn.quankhu.baove.app.admin.DeviceAdminReceiverEx;
import vn.quankhu.baove.app.util.Prefs;
import vn.quankhu.baove.app.vpn.LocalVpnService;

public class ProtectionOffActivity extends AppCompatActivity {

    private ActivityResultLauncher<Intent> vpnLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_protection_off);

        String behavior = getIntent().getStringExtra("behavior");
        long timeMs = getIntent().getLongExtra("occurredAtMs", System.currentTimeMillis());

        ((TextView) findViewById(R.id.tvOffBehavior)).setText(behavior != null ? behavior : "Ngắt bảo vệ");
        ((TextView) findViewById(R.id.tvOffTime)).setText(
                new SimpleDateFormat("HH:mm · dd/MM/yyyy", Locale.getDefault()).format(new Date(timeMs)));
        ((TextView) findViewById(R.id.tvOffUserDevice)).setText(
                Prefs.getSoldierName(this) + " · " + Build.MODEL);
        ((TextView) findViewById(R.id.tvOffReportedTo)).setText(
                "Cán bộ " + (Prefs.getUnitName(this).isEmpty() ? "đại đội" : Prefs.getUnitName(this)));

        vpnLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            if (r.getResultCode() == RESULT_OK) startVpnAndClose();
        });

        findViewById(R.id.btnReenableProtection).setOnClickListener(v -> {
            if (!AdminManager.isActive(this)) {
                Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
                i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, new ComponentName(this, DeviceAdminReceiverEx.class));
                startActivity(i);
                return;
            }
            Intent vpnIntent = VpnService.prepare(this);
            if (vpnIntent != null) vpnLauncher.launch(vpnIntent);
            else startVpnAndClose();
        });

        findViewById(R.id.btnBackHome).setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        });
    }

    private void startVpnAndClose() {
        Intent i = new Intent(this, LocalVpnService.class);
        i.setAction(LocalVpnService.ACTION_START);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i);
        else startService(i);
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}