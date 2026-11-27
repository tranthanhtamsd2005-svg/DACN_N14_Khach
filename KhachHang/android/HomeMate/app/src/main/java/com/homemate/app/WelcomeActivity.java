package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

public class WelcomeActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_welcome);
        SystemBarInsets.apply(findViewById(R.id.welcome_root));

        findViewById(R.id.button_login).setOnClickListener(view -> openRoleSelection(RoleSelectionActivity.MODE_LOGIN));
        findViewById(R.id.button_register).setOnClickListener(view -> openRoleSelection(RoleSelectionActivity.MODE_REGISTER));
        findViewById(R.id.button_explore).setOnClickListener(view ->
                startActivity(new Intent(this, MainActivity.class)));
    }

    private void openRoleSelection(String mode) {
        startActivity(new Intent(this, RoleSelectionActivity.class)
                .putExtra(RoleSelectionActivity.EXTRA_MODE, mode));
    }
}
