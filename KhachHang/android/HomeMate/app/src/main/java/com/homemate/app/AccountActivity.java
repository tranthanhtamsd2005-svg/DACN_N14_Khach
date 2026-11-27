package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.homemate.app.auth.AuthApi;
import com.homemate.app.auth.AuthSession;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class AccountActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_account);
        SystemBarInsets.apply(findViewById(R.id.account_root));
        findViewById(R.id.account_login).setOnClickListener(v -> startActivity(
                new Intent(this, RoleSelectionActivity.class)
                        .putExtra(RoleSelectionActivity.EXTRA_MODE, RoleSelectionActivity.MODE_LOGIN)));
        findViewById(R.id.account_orders).setOnClickListener(v -> startActivity(new Intent(this, OrdersActivity.class)));
        findViewById(R.id.account_profile).setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
        findViewById(R.id.account_settings).setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        ((TextView) findViewById(R.id.account_version)).setText(getString(R.string.account_version, BuildConfig.VERSION_NAME));
        com.google.android.material.bottomnavigation.BottomNavigationView nav = findViewById(R.id.account_navigation);
        if (getResources().getConfiguration().screenWidthDp < 360
                && getResources().getConfiguration().fontScale >= 1.3f)
            nav.setLabelVisibilityMode(
                    com.google.android.material.navigation.NavigationBarView.LABEL_VISIBILITY_UNLABELED);
        nav.setSelectedItemId(R.id.nav_account);
        nav.setOnItemSelectedListener(item -> {
            if (item.getItemId() == R.id.nav_account) return true;
            if (item.getItemId() == R.id.nav_home) {
                startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
                finish();
                return false;
            }
            if (item.getItemId() == R.id.nav_orders)
                startActivity(new Intent(this, OrdersActivity.class));
            else
                com.google.android.material.snackbar.Snackbar.make(nav, R.string.feature_coming_soon, com.google.android.material.snackbar.Snackbar.LENGTH_SHORT).show();
            return false;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        findViewById(R.id.account_loading).setVisibility(View.VISIBLE);
        findViewById(R.id.account_status).setVisibility(View.GONE);
        findViewById(R.id.account_login).setVisibility(View.GONE);
        findViewById(R.id.account_card).setVisibility(View.GONE);
        findViewById(R.id.account_orders).setVisibility(View.GONE);
        findViewById(R.id.account_menu).setVisibility(View.GONE);
        new AuthSession(this).restore(new AuthSession.Result() {
            @Override
            public void success(AuthApi.Me account) {
                if (isFinishing() || isDestroyed()) return;
                findViewById(R.id.account_loading).setVisibility(View.GONE);
                String name = account.hoTen == null || account.hoTen.isBlank()
                        ? getString(R.string.order_value_missing) : account.hoTen;
                ((TextView) findViewById(R.id.account_name)).setText(name);
                ((TextView) findViewById(R.id.account_phone)).setText(account.soDienThoai);
                ((TextView) findViewById(R.id.account_avatar)).setText(
                        name.equals(getString(R.string.order_value_missing)) ? "H"
                                : name.substring(0, 1).toUpperCase(java.util.Locale.forLanguageTag("vi-VN")));
                findViewById(R.id.account_card).setVisibility(View.VISIBLE);
                findViewById(R.id.account_orders).setVisibility(View.VISIBLE);
                findViewById(R.id.account_menu).setVisibility(View.VISIBLE);
            }

            @Override
            public void failure(String message) {
                if (isFinishing() || isDestroyed()) return;
                findViewById(R.id.account_loading).setVisibility(View.GONE);
                ((TextView) findViewById(R.id.account_status)).setText(message);
                findViewById(R.id.account_status).setVisibility(View.VISIBLE);
                findViewById(R.id.account_login).setVisibility(View.VISIBLE);
            }
        });
    }
}
