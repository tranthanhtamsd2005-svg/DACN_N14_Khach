package com.homemate.app;

import static org.junit.Assert.*;

import android.content.Intent;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.material.card.MaterialCardView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class RedesignInstrumentedTest {
    private Intent intent(Class<?> type) {
        return new Intent(InstrumentationRegistry.getInstrumentation().getTargetContext(), type);
    }

    private void capture(String name) throws Exception {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        Thread.sleep(500);
        String set = InstrumentationRegistry.getArguments().getString("screenshotSet", "default");
        File dir = new File(InstrumentationRegistry.getInstrumentation().getTargetContext()
                .getExternalFilesDir(null), "qa-11f/" + set);
        assertTrue(dir.isDirectory() || dir.mkdirs());
        Bitmap bitmap = null;
        for (int attempt = 0; attempt < 5 && bitmap == null; attempt++) {
            bitmap = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
            if (bitmap == null) Thread.sleep(300);
        }
        assertNotNull(bitmap);
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out));
        } finally {
            bitmap.recycle();
        }
    }
    private void redact(android.widget.TextView field, String replacement) {
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable value) {
                if (!replacement.contentEquals(value)) field.setText(replacement);
            }
        });
        field.setText(replacement);
    }

    @Test
    public void roleSelectionSurvivesRecreation() throws Exception {
        try (ActivityScenario<RoleSelectionActivity> scenario = ActivityScenario.launch(
                intent(RoleSelectionActivity.class).putExtra(RoleSelectionActivity.EXTRA_MODE, RoleSelectionActivity.MODE_LOGIN))) {
            scenario.onActivity(a -> a.findViewById(R.id.card_customer).performClick());
            capture("role-customer");
            scenario.onActivity(a -> a.findViewById(R.id.card_worker).performClick());
            scenario.recreate();
            scenario.onActivity(a -> assertTrue(((MaterialCardView) a.findViewById(R.id.card_worker)).isChecked()));
            capture("role-worker");
        }
    }

    @Test
    public void settingsLogoutDismissalsAndSingleConfirmation() throws Exception {
        AtomicInteger actions = new AtomicInteger();
        try (ActivityScenario<SettingsActivity> scenario = ActivityScenario.launch(intent(SettingsActivity.class))) {
            capture("settings");
            scenario.onActivity(a -> a.findViewById(R.id.settings_logout).performClick());
            capture("logout-dialog");
            scenario.onActivity(a -> {
                AlertDialog d = (AlertDialog) a.getWindow().getDecorView().getTag(R.id.dialog_confirm);
                assertNotNull(d);
                d.findViewById(R.id.dialog_close).performClick();
                assertFalse(d.isShowing());
            });
            capture("logout-dismissed");
            scenario.onActivity(a -> {
                AlertDialog d = ConfirmationDialog.show(a, R.string.account_logout_title,
                        R.string.account_logout_message, R.string.auth_logout,
                        R.string.account_logout_stay, true, null, actions::incrementAndGet);
                assertSame(d, ConfirmationDialog.show(a, R.string.account_logout_title,
                        0, R.string.auth_logout, R.string.account_logout_stay, true, null, actions::incrementAndGet));
                d.findViewById(R.id.dialog_stay).performClick();
                assertEquals(0, actions.get());
                d = ConfirmationDialog.show(a, R.string.account_logout_title,
                        0, R.string.auth_logout, R.string.account_logout_stay, true, null, actions::incrementAndGet);
                d.cancel();
                assertEquals(0, actions.get());
                d = ConfirmationDialog.show(a, R.string.account_logout_title,
                        0, R.string.auth_logout, R.string.account_logout_stay, true, null, actions::incrementAndGet);
                View yes = d.findViewById(R.id.dialog_confirm);
                yes.performClick();
                assertEquals(1, actions.get());
            });
        }
    }

    @Test
    public void otpLayoutWithUiOnlyInputFixture() throws Exception {
        // No OTP API request or verification: these screenshots only verify native input layout.
        Intent launch = intent(OtpVerificationActivity.class)
                .putExtra(OtpVerificationActivity.EXTRA_PHONE, "0900000000")
                .putExtra(OtpVerificationActivity.EXTRA_VALID_SECONDS, 120)
                .putExtra(RoleSelectionActivity.EXTRA_MODE, RoleSelectionActivity.MODE_LOGIN);
        try (ActivityScenario<OtpVerificationActivity> scenario = ActivityScenario.launch(launch)) {
            capture("otp-empty-ui-fixture");
            scenario.onActivity(a -> {
                EditText input = a.findViewById(R.id.otp_input);
                input.setText("001234");
                assertTrue(a.findViewById(R.id.button_verify_otp).isEnabled());
            });
            capture("otp-entered-ui-fixture");
            scenario.onActivity(a -> {
                EditText input = a.findViewById(R.id.otp_input);
                input.requestFocus();
                ((android.view.inputmethod.InputMethodManager) a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE))
                        .showSoftInput(input, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            });
            capture("otp-keyboard-ui-fixture");
        }
    }

    @Test
    public void homeUsesRealApiAndAccountShowsSessionState() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent(MainActivity.class))) {
            Thread.sleep(1800);
            capture("home");
            scenario.onActivity(a -> {
                View grid = a.findViewById(R.id.category_grid);
                grid.requestRectangleOnScreen(new android.graphics.Rect(0, 0, grid.getWidth(), grid.getHeight()), true);
            });
            capture("categories");
        }
        try (ActivityScenario<AccountActivity> scenario = ActivityScenario.launch(intent(AccountActivity.class))) {
            Thread.sleep(1000);
            scenario.onActivity(a -> {
                if (a.findViewById(R.id.account_card).getVisibility() == View.VISIBLE) {
                    assertFalse(((android.widget.TextView) a.findViewById(R.id.account_name)).getText().toString().isBlank());
                    assertFalse(((android.widget.TextView) a.findViewById(R.id.account_phone)).getText().toString().isBlank());
                    redact(a.findViewById(R.id.account_name), "Tên đã che");
                    redact(a.findViewById(R.id.account_phone), "Số điện thoại đã che");
                    ((android.widget.TextView) a.findViewById(R.id.account_avatar)).setText("H");
                }
            });
            capture("account-redacted");
        }
        try (ActivityScenario<ProfileActivity> scenario = ActivityScenario.launch(intent(ProfileActivity.class))) {
            Thread.sleep(1000);
            scenario.onActivity(a -> {
                android.widget.TextView name = a.findViewById(R.id.profile_name);
                android.widget.TextView phone = a.findViewById(R.id.profile_phone);
                if (!name.getText().toString().isBlank() && !phone.getText().toString().isBlank()) {
                    redact(name, "Tên đã che");
                    redact(phone, "Số điện thoại đã che");
                }
            });
            capture("profile-redacted");
        }
    }
}
