package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.homemate.app.auth.AuthApi;
import com.homemate.app.auth.AuthClient;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PhoneAuthActivity extends AppCompatActivity {
    private EditText phoneInput;
    private TextView error;
    private MaterialButton sendButton;
    private Call<AuthApi.OtpRequestResult> activeCall;
    private String mode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_phone_auth);
        SystemBarInsets.apply(findViewById(R.id.phone_root));
        String role = getIntent().getStringExtra(RoleSelectionActivity.EXTRA_ROLE);
        mode = getIntent().getStringExtra(RoleSelectionActivity.EXTRA_MODE);
        if ((!RoleSelectionActivity.ROLE_CUSTOMER.equals(role) && !RoleSelectionActivity.ROLE_WORKER.equals(role))
                || (!RoleSelectionActivity.MODE_LOGIN.equals(mode) && !RoleSelectionActivity.MODE_REGISTER.equals(mode))) {
            finish();
            return;
        }
        ((TextView) findViewById(R.id.phone_role)).setText(RoleSelectionActivity.ROLE_WORKER.equals(role)
                ? R.string.auth_worker : R.string.auth_customer);
        ((TextView) findViewById(R.id.phone_title)).setText(RoleSelectionActivity.MODE_LOGIN.equals(mode)
                ? R.string.auth_login_title : R.string.auth_register_title);
        phoneInput = findViewById(R.id.phone_input);
        error = findViewById(R.id.phone_error);
        sendButton = findViewById(R.id.button_send_otp);
        findViewById(R.id.phone_back).setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        if (RoleSelectionActivity.ROLE_WORKER.equals(role)) {
            sendButton.setEnabled(false);
            showError(getString(R.string.auth_worker_pending));
        } else sendButton.setOnClickListener(view -> sendOtp());
    }

    private void sendOtp() {
        String phone = phoneInput.getText().toString().trim();
        if (!phone.matches("(?:0|\\+84)[35789][0-9]{8}")) {
            phoneInput.setError(getString(R.string.auth_phone_invalid));
            error.setVisibility(View.GONE);
            return;
        }
        AuthApi api = AuthClient.api();
        if (api == null) {
            showError(getString(R.string.state_config_error));
            return;
        }
        error.setVisibility(View.GONE);
        sendButton.setEnabled(false);
        sendButton.setText(R.string.auth_sending_otp);
        String purpose = RoleSelectionActivity.MODE_LOGIN.equals(mode) ? "DANG_NHAP" : "DANG_KY";
        activeCall = api.requestOtp(new AuthApi.OtpRequest(phone, purpose));
        activeCall.enqueue(new Callback<AuthApi.OtpRequestResult>() {
            @Override
            public void onResponse(@NonNull Call<AuthApi.OtpRequestResult> call,
                                   @NonNull Response<AuthApi.OtpRequestResult> response) {
                if (isFinishing() || isDestroyed()) return;
                sendButton.setEnabled(true);
                sendButton.setText(R.string.auth_send_otp);
                if (!response.isSuccessful()) {
                    showError(AuthClient.error(PhoneAuthActivity.this, response));
                    return;
                }
                AuthApi.OtpRequestResult result = response.body();
                if (result == null || result.maOtp <= 0 || result.hetHanSauGiay <= 0) {
                    showError(getString(R.string.auth_invalid_response));
                    return;
                }
                startActivity(new Intent(PhoneAuthActivity.this, OtpVerificationActivity.class)
                        .putExtra(OtpVerificationActivity.EXTRA_PHONE, phone)
                        .putExtra(OtpVerificationActivity.EXTRA_OTP_ID, result.maOtp)
                        .putExtra(RoleSelectionActivity.EXTRA_MODE, mode)
                        .putExtra(OtpVerificationActivity.EXTRA_VALID_SECONDS, result.hetHanSauGiay));
            }

            @Override
            public void onFailure(@NonNull Call<AuthApi.OtpRequestResult> call, @NonNull Throwable throwable) {
                if (call.isCanceled() || isFinishing() || isDestroyed()) return;
                sendButton.setEnabled(true);
                sendButton.setText(R.string.auth_send_otp);
                showError(getString(R.string.state_network_error));
            }
        });
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDestroy() {
        if (activeCall != null) activeCall.cancel();
        super.onDestroy();
    }
}
