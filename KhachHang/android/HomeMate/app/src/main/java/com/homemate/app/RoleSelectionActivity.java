package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;

public class RoleSelectionActivity extends AppCompatActivity {
    public static final String EXTRA_MODE = "com.homemate.app.extra.AUTH_MODE";
    public static final String EXTRA_ROLE = "com.homemate.app.extra.AUTH_ROLE";
    public static final String MODE_LOGIN = "LOGIN";
    public static final String MODE_REGISTER = "REGISTER";
    public static final String ROLE_CUSTOMER = "KHACH";
    public static final String ROLE_WORKER = "THO";

    private String selectedRole;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_role_selection);
        SystemBarInsets.apply(findViewById(R.id.role_root));

        String mode = getIntent().getStringExtra(EXTRA_MODE);
        if (!MODE_LOGIN.equals(mode) && !MODE_REGISTER.equals(mode)) {
            finish();
            return;
        }
        ((android.widget.TextView) findViewById(R.id.role_flow_title)).setText(
                MODE_LOGIN.equals(mode) ? R.string.button_login : R.string.auth_register_action);
        MaterialCardView customer = findViewById(R.id.card_customer);
        MaterialCardView worker = findViewById(R.id.card_worker);
        customer.setOnClickListener(view -> selectRole(ROLE_CUSTOMER, customer, worker));
        worker.setOnClickListener(view -> selectRole(ROLE_WORKER, customer, worker));
        if (savedInstanceState != null && savedInstanceState.getString("selected_role") != null)
            selectRole(savedInstanceState.getString("selected_role"), customer, worker);
        findViewById(R.id.role_back).setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        findViewById(R.id.button_role_continue).setOnClickListener(view -> {
            if (selectedRole == null) {
                android.widget.Toast.makeText(this, R.string.auth_choose_role_error, android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(new Intent(this, PhoneAuthActivity.class)
                    .putExtra(EXTRA_MODE, mode)
                    .putExtra(EXTRA_ROLE, selectedRole));
        });
    }

    private void selectRole(String role, MaterialCardView customer, MaterialCardView worker) {
        selectedRole = role;
        int selected = getColor(R.color.hm_primary);
        int normal = getColor(R.color.hm_outline);
        customer.setStrokeColor(ROLE_CUSTOMER.equals(role) ? selected : normal);
        worker.setStrokeColor(ROLE_WORKER.equals(role) ? selected : normal);
        customer.setStrokeWidth(dp(ROLE_CUSTOMER.equals(role) ? 2 : 1));
        worker.setStrokeWidth(dp(ROLE_WORKER.equals(role) ? 2 : 1));
        customer.setCardBackgroundColor(getColor(ROLE_CUSTOMER.equals(role) ? R.color.hm_primary_light : R.color.hm_surface));
        worker.setCardBackgroundColor(getColor(ROLE_WORKER.equals(role) ? R.color.hm_primary_light : R.color.hm_surface));
        customer.setChecked(ROLE_CUSTOMER.equals(role));
        worker.setChecked(ROLE_WORKER.equals(role));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("selected_role", selectedRole);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
