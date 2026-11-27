package com.homemate.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class OtpScreenInstrumentedTest {
    @Test
    public void oneInputRendersSixBoxesAndKeepsLeadingZeroes() {
        Intent intent = new Intent(InstrumentationRegistry.getInstrumentation().getTargetContext(),
                OtpVerificationActivity.class);
        intent.putExtra(OtpVerificationActivity.EXTRA_PHONE, "0900000000");
        intent.putExtra(OtpVerificationActivity.EXTRA_VALID_SECONDS, 120);
        intent.putExtra(RoleSelectionActivity.EXTRA_MODE, RoleSelectionActivity.MODE_LOGIN);
        try (ActivityScenario<OtpVerificationActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                LinearLayout boxes = activity.findViewById(R.id.otp_boxes);
                EditText input = activity.findViewById(R.id.otp_input);
                assertEquals(6, boxes.getChildCount());
                input.setText("001234");
                assertEquals("0", ((TextView) boxes.getChildAt(0)).getText().toString());
                assertEquals("0", ((TextView) boxes.getChildAt(1)).getText().toString());
                assertTrue(activity.findViewById(R.id.button_verify_otp).isEnabled());
            });
        }
    }
}
