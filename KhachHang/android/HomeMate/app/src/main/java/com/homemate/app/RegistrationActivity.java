package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.material.button.MaterialButton;
import com.homemate.app.auth.AuthApi;
import com.homemate.app.auth.AuthClient;
import com.homemate.app.auth.AuthSession;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RegistrationActivity extends AppCompatActivity {
    public static final String EXTRA_PROOF = "com.homemate.app.extra.REGISTRATION_PROOF";
    private Call<AuthApi.Tokens> activeCall;
    private MaterialButton createButton;
    private TextView status;
    private String phone, proof;
    private boolean sessionPending;
    private final ActivityResultLauncher<String> cccdPicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) ((TextView) findViewById(R.id.cccd_photo_status))
                        .setText(R.string.auth_photo_selected);
            });
    private final ActivityResultLauncher<String> certificatePicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) ((TextView) findViewById(R.id.certificate_photo_status))
                        .setText(R.string.auth_photo_selected);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_registration);
        SystemBarInsets.apply(findViewById(R.id.registration_root));
        String role = getIntent().getStringExtra(RoleSelectionActivity.EXTRA_ROLE);
        if (!RoleSelectionActivity.ROLE_CUSTOMER.equals(role) && !RoleSelectionActivity.ROLE_WORKER.equals(role)) {
            finish();
            return;
        }
        boolean worker = RoleSelectionActivity.ROLE_WORKER.equals(role);
        ((TextView) findViewById(R.id.registration_role)).setText(worker
                ? R.string.auth_worker : R.string.auth_customer);
        findViewById(R.id.worker_requirements).setVisibility(worker ? View.VISIBLE : View.GONE);
        findViewById(R.id.registration_email_label).setVisibility(worker ? View.VISIBLE : View.GONE);
        findViewById(R.id.registration_email).setVisibility(worker ? View.VISIBLE : View.GONE);
        if (worker) {
            findViewById(R.id.button_pick_cccd).setOnClickListener(view -> cccdPicker.launch("image/*"));
            findViewById(R.id.button_pick_certificate).setOnClickListener(view -> certificatePicker.launch("image/*"));
        }
        findViewById(R.id.registration_back).setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        createButton = findViewById(R.id.button_create_account);
        status = findViewById(R.id.registration_status);
        sessionPending = savedInstanceState != null && savedInstanceState.getBoolean("sessionPending");
        phone = getIntent().getStringExtra(OtpVerificationActivity.EXTRA_PHONE);
        proof = getIntent().getStringExtra(EXTRA_PROOF);
        if (worker || phone == null || proof == null || proof.isEmpty()) {
            createButton.setEnabled(false);
            status.setText(worker ? R.string.auth_worker_pending : R.string.auth_not_verified);
        } else {
            createButton.setEnabled(true);
            status.setText(R.string.auth_registration_ready);
            createButton.setOnClickListener(view -> register());
        }
    }

    private void register() {
        if (sessionPending) {
            createButton.setEnabled(false);
            new AuthSession(this).restore(new AuthSession.Result() {
                @Override public void success(AuthApi.Me account) { if (!isFinishing() && !isDestroyed()) openHome(); }
                @Override public void failure(String message) {
                    if (!isFinishing() && !isDestroyed()) { resetButton(); status.setText(message); }
                }
            });
            return;
        }
        EditText nameInput = findViewById(R.id.registration_name);
        String name = nameInput.getText().toString().trim();
        if (name.isEmpty() || name.length() > 120) {
            nameInput.setError(getString(R.string.auth_name_invalid)); return;
        }
        AuthApi api = AuthClient.api();
        if (api == null) { status.setText(R.string.state_config_error); return; }
        createButton.setEnabled(false);
        createButton.setText(R.string.auth_registering);
        status.setText("");
        activeCall = api.register(new AuthApi.CustomerRegistration(phone, proof, name));
        activeCall.enqueue(new Callback<AuthApi.Tokens>() {
            @Override public void onResponse(@NonNull Call<AuthApi.Tokens> call,
                                             @NonNull Response<AuthApi.Tokens> response) {
                if (isFinishing() || isDestroyed()) return;
                if (!response.isSuccessful() || response.body() == null) {
                    resetButton();
                    status.setText(response.isSuccessful() ? getString(R.string.auth_invalid_response)
                            : AuthClient.error(RegistrationActivity.this, response));
                    return;
                }
                sessionPending = true;
                new AuthSession(RegistrationActivity.this).accept(response.body(), new AuthSession.Result() {
                    @Override public void success(AuthApi.Me account) { if (!isFinishing() && !isDestroyed()) openHome(); }
                    @Override public void failure(String message) {
                        if (!isFinishing() && !isDestroyed()) { resetButton(); status.setText(message); }
                    }
                });
            }
            @Override public void onFailure(@NonNull Call<AuthApi.Tokens> call, @NonNull Throwable error) {
                if (call.isCanceled() || isFinishing() || isDestroyed()) return;
                resetButton(); status.setText(R.string.state_network_error);
            }
        });
    }

    private void resetButton() { createButton.setEnabled(true); createButton.setText(R.string.auth_create_account); }
    @Override protected void onSaveInstanceState(@NonNull Bundle state) {
        state.putBoolean("sessionPending", sessionPending);
        super.onSaveInstanceState(state);
    }
    private void openHome() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }
    @Override protected void onDestroy() {
        if (activeCall != null) activeCall.cancel();
        super.onDestroy();
    }
}
