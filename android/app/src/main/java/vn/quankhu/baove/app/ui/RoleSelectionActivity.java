package vn.quankhu.baove.app.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.util.AppMode;

public class RoleSelectionActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_role_selection);

        findViewById(R.id.btnSoldier).setOnClickListener(v -> {
            AppMode.setSoldier(this);
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
        });

        findViewById(R.id.btnOfficer).setOnClickListener(v -> {
            AppMode.setOfficer(this);
            startActivity(new Intent(this, OfficerLoginActivity.class));
            finish();
        });
    }
}