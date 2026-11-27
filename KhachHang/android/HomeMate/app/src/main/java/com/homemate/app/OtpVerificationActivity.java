package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.util.TypedValue;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.homemate.app.auth.AuthApi;
import com.homemate.app.auth.AuthClient;
import com.homemate.app.auth.AuthSession;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class OtpVerificationActivity extends AppCompatActivity {
    public static final String EXTRA_PHONE = "com.homemate.app.extra.AUTH_PHONE";
    public static final String EXTRA_VALID_SECONDS = "com.homemate.app.extra.OTP_VALID_SECONDS";
    public static final String EXTRA_OTP_ID = "com.homemate.app.extra.OTP_ID";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateTimer();
            handler.postDelayed(this, 1000);
        }
    };
    private String phone, mode;
    private EditText input;
    private final TextView[] boxes = new TextView[6];
    private TextView status, timer;
    private TextView devReference;
    private MaterialButton verify, resend;
    private Call<?> activeCall;
    private long expiresAt, resendAt;
    private long otpId;
    private boolean busy;
    private boolean sessionPending;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_otp_verification);
        SystemBarInsets.apply(findViewById(R.id.otp_root));
        phone = getIntent().getStringExtra(EXTRA_PHONE);
        mode = getIntent().getStringExtra(RoleSelectionActivity.EXTRA_MODE);
        int seconds = getIntent().getIntExtra(EXTRA_VALID_SECONDS, 0);
        if (phone == null || seconds <= 0 || (!RoleSelectionActivity.MODE_LOGIN.equals(mode)
                && !RoleSelectionActivity.MODE_REGISTER.equals(mode))) {
            finish();
            return;
        }
        input = findViewById(R.id.otp_input);
        createBoxes();
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderBoxes(s);
                if (verify != null) setBusy(busy);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        status = findViewById(R.id.otp_status);
        timer = findViewById(R.id.otp_timer);
        devReference = findViewById(R.id.otp_dev_reference);
        otpId = savedInstanceState == null ? getIntent().getLongExtra(EXTRA_OTP_ID, -1)
                : savedInstanceState.getLong("otpId", -1);
        showDevReference(otpId);
        verify = findViewById(R.id.button_verify_otp);
        resend = findViewById(R.id.button_resend_otp);
        findViewById(R.id.otp_back).setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        verify.setOnClickListener(view -> verify());
        resend.setOnClickListener(view -> resend());
        long now = SystemClock.elapsedRealtime();
        expiresAt = savedInstanceState == null ? now + seconds * 1000L
                : savedInstanceState.getLong("expiresAt", now + seconds * 1000L);
        resendAt = savedInstanceState == null ? now + 60000L
                : savedInstanceState.getLong("resendAt", now + 60000L);
        sessionPending = savedInstanceState != null && savedInstanceState.getBoolean("sessionPending");
        setBusy(false);
        handler.post(tick);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        state.putLong("expiresAt", expiresAt);
        state.putLong("resendAt", resendAt);
        state.putBoolean("sessionPending", sessionPending);
        state.putLong("otpId", otpId);
        super.onSaveInstanceState(state);
    }

    private String purpose() {
        return RoleSelectionActivity.MODE_LOGIN.equals(mode) ? "DANG_NHAP" : "DANG_KY";
    }

    private void createBoxes() {
        LinearLayout row = findViewById(R.id.otp_boxes);
        for (int i = 0; i < boxes.length; i++) {
            TextView box = new TextView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1);
            if (i > 0)
                params.setMarginStart((int) (getResources().getDisplayMetrics().density * 7));
            box.setLayoutParams(params);
            box.setGravity(android.view.Gravity.CENTER);
            box.setTextColor(getColor(R.color.hm_text_primary));
            box.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            box.setBackgroundResource(R.drawable.hm_otp_box);
            box.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(box);
            boxes[i] = box;
        }
        renderBoxes(input.getText());
    }

    private void renderBoxes(CharSequence code) {
        for (int i = 0; i < boxes.length; i++) {
            boxes[i].setText(i < code.length() ? String.valueOf(code.charAt(i)) : "");
            boxes[i].setBackgroundResource(i == code.length() && i < 6
                    ? R.drawable.hm_otp_box_filled : R.drawable.hm_otp_box);
        }
    }

    private void setBusy(boolean value) {
        busy = value;
        verify.setEnabled(!value && (sessionPending || (input.length() == 6
                && SystemClock.elapsedRealtime() < expiresAt)));
        verify.setText(value ? R.string.auth_verifying_otp
                : sessionPending ? R.string.action_retry : R.string.auth_verify_otp);
        resend.setEnabled(!value && !sessionPending && SystemClock.elapsedRealtime() >= resendAt);
    }

    private void updateTimer() {
        long now = SystemClock.elapsedRealtime();
        long valid = Math.max(0, (expiresAt - now + 999) / 1000);
        long wait = Math.max(0, (resendAt - now + 999) / 1000);
        timer.setText(getString(R.string.auth_otp_timer, valid / 60, valid % 60, wait));
        if (!busy) setBusy(false);
        if (!busy) resend.setEnabled(!sessionPending && wait == 0);
    }

    private void verify() {
        if (sessionPending) {
            setBusy(true);
            new AuthSession(this).restore(new AuthSession.Result() {
                @Override
                public void success(AuthApi.Me account) {
                    if (!isFinishing() && !isDestroyed()) openHome();
                }

                @Override
                public void failure(String message) {
                    if (!isFinishing() && !isDestroyed()) {
                        setBusy(false);
                        showStatus(message);
                    }
                }
            });
            return;
        }
        String code = input.getText().toString().trim();
        if (!code.matches("[0-9]{6}")) {
            showStatus(getString(R.string.auth_otp_invalid));
            return;
        }
        AuthApi api = AuthClient.api();
        if (api == null) {
            showStatus(getString(R.string.state_config_error));
            return;
        }
        showStatus("");
        setBusy(true);
        Call<AuthApi.VerificationResult> call = api.verifyOtp(new AuthApi.OtpVerification(phone, purpose(), code));
        activeCall = call;
        call.enqueue(new Callback<AuthApi.VerificationResult>() {
            @Override
            public void onResponse(@NonNull Call<AuthApi.VerificationResult> call,
                                   @NonNull Response<AuthApi.VerificationResult> response) {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                if (!response.isSuccessful()) {
                    showStatus(AuthClient.error(OtpVerificationActivity.this, response));
                    return;
                }
                AuthApi.VerificationResult body = response.body();
                if (body == null) {
                    showStatus(getString(R.string.auth_invalid_response));
                    return;
                }
                if (RoleSelectionActivity.MODE_REGISTER.equals(mode)) {
                    if (body.bangChungDangKy == null || body.bangChungDangKy.isEmpty() || body.phien != null) {
                        showStatus(getString(R.string.auth_invalid_response));
                        return;
                    }
                    startActivity(new Intent(OtpVerificationActivity.this, RegistrationActivity.class)
                            .putExtra(EXTRA_PHONE, phone)
                            .putExtra(RegistrationActivity.EXTRA_PROOF, body.bangChungDangKy)
                            .putExtra(RoleSelectionActivity.EXTRA_ROLE, RoleSelectionActivity.ROLE_CUSTOMER));
                    return;
                }
                if (body.phien == null || body.bangChungDangKy != null) {
                    showStatus(getString(R.string.auth_invalid_response));
                    return;
                }
                sessionPending = true;
                setBusy(true);
                new AuthSession(OtpVerificationActivity.this).accept(body.phien, new AuthSession.Result() {
                    @Override
                    public void success(AuthApi.Me account) {
                        if (!isFinishing() && !isDestroyed()) openHome();
                    }

                    @Override
                    public void failure(String message) {
                        if (!isFinishing() && !isDestroyed()) {
                            setBusy(false);
                            showStatus(message);
                        }
                    }
                });
            }

            @Override
            public void onFailure(@NonNull Call<AuthApi.VerificationResult> call, @NonNull Throwable error) {
                if (call.isCanceled() || isFinishing() || isDestroyed()) return;
                setBusy(false);
                showStatus(getString(R.string.state_network_error));
            }
        });
    }

    private void resend() {
        AuthApi api = AuthClient.api();
        if (api == null) {
            showStatus(getString(R.string.state_config_error));
            return;
        }
        showStatus("");
        setBusy(true);
        Call<AuthApi.OtpRequestResult> call = api.requestOtp(new AuthApi.OtpRequest(phone, purpose()));
        activeCall = call;
        call.enqueue(new Callback<AuthApi.OtpRequestResult>() {
            @Override
            public void onResponse(@NonNull Call<AuthApi.OtpRequestResult> call,
                                   @NonNull Response<AuthApi.OtpRequestResult> response) {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                if (!response.isSuccessful()) {
                    showStatus(AuthClient.error(OtpVerificationActivity.this, response));
                    if (response.code() == 429) resendAt = SystemClock.elapsedRealtime() + 60000L;
                    return;
                }
                AuthApi.OtpRequestResult result = response.body();
                if (result == null || result.maOtp <= 0 || result.hetHanSauGiay <= 0) {
                    showStatus(getString(R.string.auth_invalid_response));
                    return;
                }
                input.setText("");
                long now = SystemClock.elapsedRealtime();
                expiresAt = now + result.hetHanSauGiay * 1000L;
                resendAt = now + 60000L;
                otpId = result.maOtp;
                showDevReference(otpId);
                showStatus(getString(R.string.auth_otp_resent));
                updateTimer();
            }

            @Override
            public void onFailure(@NonNull Call<AuthApi.OtpRequestResult> call, @NonNull Throwable error) {
                if (call.isCanceled() || isFinishing() || isDestroyed()) return;
                setBusy(false);
                showStatus(getString(R.string.state_network_error));
            }
        });
    }

    private void showStatus(String message) {
        status.setText(message);
        status.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void showDevReference(long id) {
        if (BuildConfig.DEBUG && id > 0) {
            devReference.setText(getString(R.string.auth_dev_otp_reference, id));
            devReference.setVisibility(View.VISIBLE);
        } else devReference.setVisibility(View.GONE);
    }

    private void openHome() {
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        if (activeCall != null) activeCall.cancel();
        super.onDestroy();
    }
}
