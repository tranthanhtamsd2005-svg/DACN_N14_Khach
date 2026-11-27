package com.homemate.app;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertFalse;

import android.content.Intent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class BookingScreenInstrumentedTest {
    @Test
    public void bookingFormOpensWithoutPostingAnOrder() {
        Intent intent = new Intent(InstrumentationRegistry.getInstrumentation().getTargetContext(),
                BookingInfoActivity.class);
        intent.putExtra(BookingInfoActivity.EXTRA_SERVICE_CODE, "DV_TEST_UNAVAILABLE");
        intent.putExtra(BookingInfoActivity.EXTRA_SERVICE_NAME, "Dịch vụ kiểm tra giao diện");
        try (ActivityScenario<BookingInfoActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                assertNotNull(activity.findViewById(R.id.booking_region));
                assertNotNull(activity.findViewById(R.id.booking_address));
                assertNotNull(activity.findViewById(R.id.booking_description));
                assertFalse(activity.findViewById(R.id.booking_submit).isEnabled());
            });
        }
    }
}

