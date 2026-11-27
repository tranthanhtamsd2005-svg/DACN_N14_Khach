package com.homemate.app;

import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

public final class OrderLocationActivity extends AppCompatActivity {
    public static final String EXTRA_ADDRESS = "order_location_address";
    public static final String EXTRA_STATUS = "order_location_status";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String address = getIntent().getStringExtra(EXTRA_ADDRESS);
        if (address == null || address.isBlank()) {
            finish();
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_order_location);
        SystemBarInsets.apply(findViewById(R.id.order_location_root));
        findViewById(R.id.order_location_back).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.order_location_address)).setText(address);
        String status = getIntent().getStringExtra(EXTRA_STATUS);
        int message;
        if ("CHO_NHAN".equals(status)) message = R.string.order_location_waiting;
        else if ("DA_NHAN".equals(status)) message = R.string.order_location_accepted;
        else if ("DANG_LAM".equals(status)) message = R.string.order_location_working;
        else if ("HOAN_THANH".equals(status) || "DA_HUY".equals(status))
            message = R.string.order_location_finished;
        else message = R.string.order_location_no_gps;
        ((TextView) findViewById(R.id.order_location_progress)).setText(message);
    }
}
