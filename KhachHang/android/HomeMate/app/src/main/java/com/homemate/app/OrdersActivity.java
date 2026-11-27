package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.homemate.app.auth.*;
import com.homemate.app.booking.OrderResult;
import com.homemate.app.orders.*;

import java.util.List;

import retrofit2.*;

public final class OrdersActivity extends AppCompatActivity {
    private OrdersApi api;
    private RecyclerView list;
    private TextView status;
    private View loading;
    private MaterialButton retry;
    private OrderAdapter adapter;
    private Call<List<OrderItem>> call;
    private String bearer;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_orders);
        SystemBarInsets.apply(findViewById(R.id.orders_root));
        list = findViewById(R.id.orders_list);
        status = findViewById(R.id.orders_status);
        loading = findViewById(R.id.orders_loading);
        retry = findViewById(R.id.orders_retry);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new OrderAdapter(this::open);
        list.setAdapter(adapter);
        findViewById(R.id.orders_back).setOnClickListener(v -> finish());
        findViewById(R.id.orders_refresh).setOnClickListener(v -> load());
        retry.setOnClickListener(v -> load());
        api = AuthClient.service(OrdersApi.class);
        new AuthSession(this).restore(new AuthSession.Result() {
            public void success(AuthApi.Me me) {
                if (isFinishing()) return;
                SecureSessionStore.Stored s = new SecureSessionStore(OrdersActivity.this).read();
                if (s == null) {
                    login();
                    return;
                }
                bearer = "Bearer " + s.tokens.accessToken;
                load();
            }

            public void failure(String m) {
                if (isFinishing()) return;
                status.setText(m);
                retry.setVisibility(View.GONE);
                login();
            }
        });
    }

    private void load() {
        if (api == null || bearer == null) {
            state(getString(R.string.state_config_error), false);
            return;
        }
        if (call != null) call.cancel();
        adapter.submit(null);
        list.setVisibility(View.GONE);
        loading.setVisibility(View.VISIBLE);
        status.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
        call = api.mine(bearer);
        call.enqueue(new Callback<List<OrderItem>>() {
            public void onResponse(@NonNull Call<List<OrderItem>> c, @NonNull Response<List<OrderItem>> r) {
                if (isFinishing() || c.isCanceled()) return;
                loading.setVisibility(View.GONE);
                if (r.code() == 401) {
                    new AuthSession(OrdersActivity.this).restore(new AuthSession.Result() {
                        public void success(AuthApi.Me m) {
                            SecureSessionStore.Stored s = new SecureSessionStore(OrdersActivity.this).read();
                            if (s == null) {
                                state(getString(R.string.auth_session_expired), false);
                                return;
                            }
                            String refreshed = "Bearer " + s.tokens.accessToken;
                            if (refreshed.equals(bearer)) {
                                state(getString(R.string.auth_session_expired), false);
                                return;
                            }
                            bearer = refreshed;
                            load();
                        }

                        public void failure(String m) {
                            state(m, false);
                        }
                    });
                    return;
                }
                if (!r.isSuccessful() || r.body() == null) {
                    state(AuthClient.error(OrdersActivity.this, r), true);
                    return;
                }
                adapter.submit(r.body());
                list.setVisibility(r.body().isEmpty() ? View.GONE : View.VISIBLE);
                state(r.body().isEmpty() ? getString(R.string.orders_empty) : getString(R.string.orders_count, r.body().size()), false);
                status.setVisibility(View.VISIBLE);
            }

            public void onFailure(@NonNull Call<List<OrderItem>> c, @NonNull Throwable t) {
                if (c.isCanceled() || isFinishing()) return;
                loading.setVisibility(View.GONE);
                state(getString(R.string.state_network_error), true);
            }
        });
    }

    private void state(String s, boolean canRetry) {
        status.setText(s);
        status.setVisibility(View.VISIBLE);
        retry.setVisibility(canRetry ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (bearer != null) load();
    }

    private void open(OrderResult o) {
        startActivity(new Intent(this, OrderDetailActivity.class).putExtra(OrderDetailActivity.EXTRA_ID, o.maDon));
    }

    private void login() {
        new MaterialAlertDialogBuilder(this).setMessage(R.string.orders_login).setPositiveButton(R.string.button_login, (d, w) -> startActivity(new Intent(this, RoleSelectionActivity.class).putExtra(RoleSelectionActivity.EXTRA_MODE, RoleSelectionActivity.MODE_LOGIN))).setNegativeButton(R.string.auth_close, (d, w) -> finish()).show();
    }

    @Override
    protected void onDestroy() {
        if (call != null) call.cancel();
        super.onDestroy();
    }
}
