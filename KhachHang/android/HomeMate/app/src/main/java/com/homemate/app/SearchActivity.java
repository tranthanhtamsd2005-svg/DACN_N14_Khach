package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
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

public class SearchActivity extends AppCompatActivity {
    private static final long SEARCH_DELAY_MS = 350L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;
    private int requestVersion;
    private ServiceRepository repository;
    private ServiceAdapter adapter;
    private EditText input;
    private RecyclerView results;
    private TextView count;
    private TextView status;
    private View state;
    private View loading;
    private View retry;
    private View clear;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_search);
        SystemBarInsets.apply(findViewById(R.id.search_root));

        findViewById(R.id.search_back).setOnClickListener(view ->
                getOnBackPressedDispatcher().onBackPressed());
        input = findViewById(R.id.search_input);
        results = findViewById(R.id.search_results);
        count = findViewById(R.id.search_result_count);
        status = findViewById(R.id.search_status);
        state = findViewById(R.id.search_state);
        loading = findViewById(R.id.search_loading);
        retry = findViewById(R.id.search_retry);
        clear = findViewById(R.id.search_clear);
        adapter = new ServiceAdapter(this::openDetail);
        results.setLayoutManager(new LinearLayoutManager(this));
        results.setAdapter(adapter);
        repository = new RetrofitServiceRepository();

        clear.setOnClickListener(view -> input.setText(""));
        retry.setOnClickListener(view -> runSearch(input.getText().toString().trim()));
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                scheduleSearch(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        input.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_SEARCH) return false;
            if (pendingSearch != null) handler.removeCallbacks(pendingSearch);
            runSearch(input.getText().toString().trim());
            InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            keyboard.hideSoftInputFromWindow(input.getWindowToken(), 0);
            return true;
        });
    }

    private void openDetail(ServiceInfo service) {
        Intent intent = new Intent(this, ServiceDetailActivity.class);
        intent.putExtra(ServiceDetailActivity.EXTRA_SERVICE_CODE, service.getCode());
        startActivity(intent);
    }

    private void scheduleSearch(String value) {
        requestVersion++;
        repository.cancel();
        if (pendingSearch != null) handler.removeCallbacks(pendingSearch);
        clear.setVisibility(value.isEmpty() ? View.GONE : View.VISIBLE);
        results.setVisibility(View.GONE);
        count.setVisibility(View.GONE);
        adapter.submitServices(java.util.Collections.emptyList());
        state.setVisibility(View.VISIBLE);
        loading.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);

        String query = value.trim();
        if (query.isEmpty()) {
            status.setText(R.string.search_start_prompt);
            return;
        }
        if (query.codePoints().noneMatch(Character::isLetterOrDigit)) {
            status.setText(R.string.search_invalid_query);
            return;
        }
        status.setText(R.string.search_waiting);
        pendingSearch = () -> runSearch(query);
        handler.postDelayed(pendingSearch, SEARCH_DELAY_MS);
    }

    private void runSearch(String query) {
        if (query.isEmpty() || query.codePoints().noneMatch(Character::isLetterOrDigit)) {
            status.setText(R.string.search_invalid_query);
            return;
        }
        int version = ++requestVersion;
        results.setVisibility(View.GONE);
        count.setVisibility(View.GONE);
        state.setVisibility(View.VISIBLE);
        loading.setVisibility(View.VISIBLE);
        status.setText(R.string.search_loading);
        retry.setVisibility(View.GONE);
        repository.search(query, new ServiceRepository.Callback<List<ServiceInfo>>() {
            @Override
            public void onSuccess(List<ServiceInfo> services) {
                if (version != requestVersion || isFinishing() || isDestroyed()) return;
                loading.setVisibility(View.GONE);
                adapter.submitServices(services);
                if (services.isEmpty()) {
                    status.setText(R.string.search_no_results);
                    return;
                }
                state.setVisibility(View.GONE);
                count.setText(getString(R.string.search_result_count, services.size()));
                count.setVisibility(View.VISIBLE);
                results.setVisibility(View.VISIBLE);
            }

            @Override
            public void onError(ServiceRepository.ErrorKind kind) {
                if (version != requestVersion || isFinishing() || isDestroyed()) return;
                loading.setVisibility(View.GONE);
                status.setText(kind == ServiceRepository.ErrorKind.NOT_FOUND
                        ? R.string.state_server_error : ServiceText.errorMessage(kind, false));
                retry.setVisibility(kind == ServiceRepository.ErrorKind.NOT_CONFIGURED
                        || kind == ServiceRepository.ErrorKind.INVALID_REQUEST
                        ? View.GONE : View.VISIBLE);
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (pendingSearch != null) handler.removeCallbacks(pendingSearch);
        if (repository != null) repository.cancel();
        super.onDestroy();
    }
}
