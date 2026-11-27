package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.homemate.app.services.RetrofitServiceRepository;
import com.homemate.app.services.ServiceAdapter;
import com.homemate.app.services.ServiceInfo;
import com.homemate.app.services.ServiceRepository;
import com.homemate.app.services.ServiceText;

import java.util.List;

public class ServiceListActivity extends AppCompatActivity {
    public static final String EXTRA_CATEGORY_CODE = "com.homemate.app.extra.CATEGORY_CODE";
    public static final String EXTRA_CATEGORY_NAME = "com.homemate.app.extra.CATEGORY_NAME";

    private String categoryCode;
    private ServiceRepository repository;
    private ServiceAdapter adapter;
    private RecyclerView list;
    private TextView count;
    private TextView status;
    private View state;
    private View loading;
    private View retry;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        categoryCode = getIntent().getStringExtra(EXTRA_CATEGORY_CODE);
        if (categoryCode == null || categoryCode.trim().isEmpty()) {
            finish();
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_service_list);
        SystemBarInsets.apply(findViewById(R.id.service_list_root));

        findViewById(R.id.service_list_back).setOnClickListener(view ->
                getOnBackPressedDispatcher().onBackPressed());
        String categoryName = getIntent().getStringExtra(EXTRA_CATEGORY_NAME);
        ((TextView) findViewById(R.id.service_list_title)).setText(
                categoryName == null || categoryName.trim().isEmpty()
                        ? getString(R.string.service_list_title) : categoryName);

        list = findViewById(R.id.service_list_items);
        count = findViewById(R.id.service_list_count);
        status = findViewById(R.id.service_list_status);
        state = findViewById(R.id.service_list_state);
        loading = findViewById(R.id.service_list_loading);
        retry = findViewById(R.id.service_list_retry);
        adapter = new ServiceAdapter(this::openDetail);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        repository = new RetrofitServiceRepository();
        retry.setOnClickListener(view -> loadServices());
        loadServices();
    }

    private void openDetail(ServiceInfo service) {
        Intent intent = new Intent(this, ServiceDetailActivity.class);
        intent.putExtra(ServiceDetailActivity.EXTRA_SERVICE_CODE, service.getCode());
        startActivity(intent);
    }

    private void loadServices() {
        list.setVisibility(View.GONE);
        count.setVisibility(View.GONE);
        state.setVisibility(View.VISIBLE);
        loading.setVisibility(View.VISIBLE);
        status.setText(R.string.state_loading);
        retry.setVisibility(View.GONE);

        repository.loadByCategory(categoryCode, new ServiceRepository.Callback<List<ServiceInfo>>() {
            @Override
            public void onSuccess(List<ServiceInfo> services) {
                if (isFinishing() || isDestroyed()) return;
                loading.setVisibility(View.GONE);
                adapter.submitServices(services);
                if (services.isEmpty()) {
                    status.setText(R.string.service_list_empty);
                    return;
                }
                state.setVisibility(View.GONE);
                count.setText(getString(R.string.service_list_count, services.size()));
                count.setVisibility(View.VISIBLE);
                list.setVisibility(View.VISIBLE);
            }

            @Override
            public void onError(ServiceRepository.ErrorKind kind) {
                if (isFinishing() || isDestroyed()) return;
                loading.setVisibility(View.GONE);
                status.setText(ServiceText.errorMessage(kind, false));
                retry.setVisibility(kind == ServiceRepository.ErrorKind.NOT_FOUND
                        || kind == ServiceRepository.ErrorKind.NOT_CONFIGURED
                        ? View.GONE : View.VISIBLE);
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (repository != null) repository.cancel();
        super.onDestroy();
    }
}
