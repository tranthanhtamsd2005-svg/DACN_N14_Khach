package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;

import com.homemate.app.auth.AuthSession;

public final class SettingsActivity extends AppCompatActivity {
    private AlertDialog confirmation;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_settings);
        SystemBarInsets.apply(findViewById(R.id.settings_root));
        findViewById(R.id.page_back).setOnClickListener(v -> finish());
        findViewById(R.id.settings_profile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
        findViewById(R.id.settings_logout).setOnClickListener(v -> {
            if (confirmation != null && confirmation.isShowing()) return;
            confirmation = ConfirmationDialog.show(this, R.string.account_logout_title,
                    R.string.account_logout_message, R.string.auth_logout, R.string.account_logout_stay,
                    true, null, () -> {
                        new AuthSession(this).logout();
                        startActivity(new Intent(this, WelcomeActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                    });
        });
    }
}
