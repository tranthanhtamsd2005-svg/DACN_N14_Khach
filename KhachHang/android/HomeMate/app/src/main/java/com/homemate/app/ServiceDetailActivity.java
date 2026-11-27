package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.homemate.app.home.CategoryIcons;
import com.homemate.app.services.RetrofitServiceRepository;
import com.homemate.app.services.ServiceInfo;
import com.homemate.app.services.ServiceRepository;
import com.homemate.app.services.ServiceText;

public class ServiceDetailActivity extends AppCompatActivity {
    public static final String EXTRA_SERVICE_CODE = "com.homemate.app.extra.SERVICE_CODE";

    private String serviceCode;
    private ServiceRepository repository;
    private View content;
    private View state;
    private View loading;
    private View retry;
    private View bookingBar;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        serviceCode = getIntent().getStringExtra(EXTRA_SERVICE_CODE);
        if (serviceCode == null || serviceCode.trim().isEmpty()) {
            finish();
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_service_detail);
        SystemBarInsets.apply(findViewById(R.id.service_detail_root));
        findViewById(R.id.service_detail_back).setOnClickListener(view ->
                getOnBackPressedDispatcher().onBackPressed());
        content = findViewById(R.id.service_detail_content);
        state = findViewById(R.id.service_detail_state);
        loading = findViewById(R.id.service_detail_loading);
        retry = findViewById(R.id.service_detail_retry);
        bookingBar = findViewById(R.id.service_detail_booking_bar);
        status = findViewById(R.id.service_detail_status);
        repository = new RetrofitServiceRepository();
        retry.setOnClickListener(view -> loadDetail());
        loadDetail();
    }

    private void loadDetail() {
        content.setVisibility(View.GONE);
        bookingBar.setVisibility(View.GONE);
        state.setVisibility(View.VISIBLE);
        loading.setVisibility(View.VISIBLE);
        status.setText(R.string.state_loading);
        retry.setVisibility(View.GONE);

        repository.loadDetail(serviceCode, new ServiceRepository.Callback<ServiceInfo>() {
            @Override
            public void onSuccess(ServiceInfo service) {
                if (isFinishing() || isDestroyed()) return;
                bindService(service);
                state.setVisibility(View.GONE);
                content.setVisibility(View.VISIBLE);
                bookingBar.setVisibility(View.VISIBLE);
            }

            @Override
            public void onError(ServiceRepository.ErrorKind kind) {
                if (isFinishing() || isDestroyed()) return;
                loading.setVisibility(View.GONE);
                status.setText(ServiceText.errorMessage(kind, true));
                retry.setVisibility(kind == ServiceRepository.ErrorKind.NOT_FOUND
                        || kind == ServiceRepository.ErrorKind.NOT_CONFIGURED
                        ? View.GONE : View.VISIBLE);
            }
        });
    }

    private void bindService(ServiceInfo service) {
        ((ImageView) findViewById(R.id.service_detail_icon)).setImageResource(
                CategoryIcons.forCode(service.getCategoryCode()));
        ((TextView) findViewById(R.id.service_detail_category)).setText(service.getCategoryName());
        ((TextView) findViewById(R.id.service_detail_name)).setText(service.getName());
        String description = service.getDescription();
        ((TextView) findViewById(R.id.service_detail_description)).setText(
                description == null || description.trim().isEmpty()
                        ? getString(R.string.service_description_unavailable) : description);
        String price = ServiceText.priceRange(this, service.getMinPrice(), service.getMaxPrice());
        ((TextView) findViewById(R.id.service_detail_price)).setText(price);
        ((TextView) findViewById(R.id.service_detail_bottom_price)).setText(price);
        ((TextView) findViewById(R.id.service_detail_warranty)).setText(
                service.getWarrantyHours() == 0 ? getString(R.string.service_no_warranty)
                        : ServiceText.duration(this, service.getWarrantyHours()));
        ((TextView) findViewById(R.id.service_detail_complaint)).setText(
                ServiceText.duration(this, service.getComplaintHours()));
        findViewById(R.id.service_detail_book).setOnClickListener(view -> {
            Intent intent = new Intent(this, BookingInfoActivity.class);
            intent.putExtra(BookingInfoActivity.EXTRA_SERVICE_CODE, service.getCode());
            intent.putExtra(BookingInfoActivity.EXTRA_SERVICE_NAME, service.getName());
            startActivity(intent);
        });
    }

    @Override
    protected void onDestroy() {
        if (repository != null) repository.cancel();
        super.onDestroy();
    }
}
