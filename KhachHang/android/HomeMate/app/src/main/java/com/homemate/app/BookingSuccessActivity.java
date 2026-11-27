package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.Gson;
import com.homemate.app.booking.OrderResult;

public class BookingSuccessActivity extends AppCompatActivity {
    public static final String EXTRA_ORDER = "com.homemate.app.extra.CONFIRMED_ORDER";
    private OrderResult order;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String value = getIntent().getStringExtra(EXTRA_ORDER);
        try {
            order = new Gson().fromJson(value, OrderResult.class);
        } catch (RuntimeException ignored) {
            order = null;
        }
        if (order == null || order.maDon == null || order.maDon.isBlank()
                || !"CHO_NHAN".equals(order.trangThai)) {
            finish();
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_booking_success);
        SystemBarInsets.apply(findViewById(R.id.booking_success_root));
        ((TextView) findViewById(R.id.booking_success_code)).setText(order.maDon);
        ((TextView) findViewById(R.id.booking_success_service)).setText(order.tenDichVu);
        findViewById(R.id.booking_success_view).setOnClickListener(v -> startActivity(
                new Intent(this, OrderDetailActivity.class)
                        .putExtra(OrderDetailActivity.EXTRA_ID, order.maDon)));
        findViewById(R.id.booking_success_home).setOnClickListener(v -> startActivity(
                new Intent(this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)));
    }

}

