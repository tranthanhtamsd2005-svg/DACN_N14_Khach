package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.homemate.app.auth.AuthApi;
import com.homemate.app.auth.AuthClient;
import com.homemate.app.auth.AuthSession;
import com.homemate.app.auth.SecureSessionStore;
import com.homemate.app.booking.OrderResult;
import com.homemate.app.orders.OrderDetail;
import com.homemate.app.orders.OrderDisplay;
import com.homemate.app.orders.OrderStatusUi;
import com.homemate.app.orders.OrdersApi;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class OrderDetailActivity extends AppCompatActivity {
    public static final String EXTRA_ID = "order_id";
    private Call<OrderDetail> call;
    private Call<OrderDetail> cancelCall;
    private View loading;
    private View content;
    private TextView error;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_order_detail);
        SystemBarInsets.apply(findViewById(R.id.order_detail_root));
        loading = findViewById(R.id.order_detail_loading);
        content = findViewById(R.id.order_detail_content);
        error = findViewById(R.id.order_detail_status);
        findViewById(R.id.order_detail_back).setOnClickListener(v -> finish());
        error.setOnClickListener(v -> load());
        load();
    }

    private void load() {
        if (call != null) call.cancel();
        content.setVisibility(View.GONE);
        error.setVisibility(View.GONE);
        loading.setVisibility(View.VISIBLE);
        String id = getIntent().getStringExtra(EXTRA_ID);
        if (id == null || id.isBlank()) {
            showError(getString(R.string.order_detail_missing));
            return;
        }
        new AuthSession(this).restore(new AuthSession.Result() {
            @Override
            public void success(AuthApi.Me me) {
                if (inactive()) return;
                SecureSessionStore.Stored session = new SecureSessionStore(OrderDetailActivity.this).read();
                OrdersApi api = AuthClient.service(OrdersApi.class);
                if (session == null || api == null) {
                    showError(getString(R.string.auth_session_expired));
                    return;
                }
                call = api.detail("Bearer " + session.tokens.accessToken, id);
                call.enqueue(new Callback<OrderDetail>() {
                    @Override
                    public void onResponse(@NonNull Call<OrderDetail> request,
                                           @NonNull Response<OrderDetail> response) {
                        if (request.isCanceled() || inactive()) return;
                        if (!response.isSuccessful() || response.body() == null
                                || response.body().donHang == null) {
                            showError(response.isSuccessful() ? getString(R.string.state_data_error)
                                    : AuthClient.error(OrderDetailActivity.this, response));
                            return;
                        }
                        show(response.body());
                    }

                    @Override
                    public void onFailure(@NonNull Call<OrderDetail> request,
                                          @NonNull Throwable cause) {
                        if (!request.isCanceled() && !inactive()) {
                            showError(getString(R.string.state_network_error));
                        }
                    }
                });
            }

            @Override
            public void failure(String message) {
                if (!inactive()) showError(message);
            }
        });
    }

    private void show(OrderDetail detail) {
        OrderResult order = detail.donHang;
        TextView badge = findViewById(R.id.order_detail_status_badge);
        OrderStatusUi.apply(badge, order.trangThai);
        ((TextView) findViewById(R.id.order_detail_status_description))
                .setText(OrderStatusUi.description(order.trangThai));
        ((TextView) findViewById(R.id.order_detail_service))
                .setText(value(order.tenDichVu));
        ((TextView) findViewById(R.id.order_detail_code))
                .setText(getString(R.string.order_code, value(order.maDon)));
        ((TextView) findViewById(R.id.order_detail_price))
                .setText(getString(R.string.order_price_range,
                        OrderDisplay.price(order.giaThapNhatApDung),
                        OrderDisplay.price(order.giaCaoNhatApDung)));
        ((TextView) findViewById(R.id.order_detail_date))
                .setText(getString(R.string.order_created_at, OrderDisplay.date(order.ngayTao)));
        ((TextView) findViewById(R.id.order_detail_type))
                .setText(getString(R.string.order_booking_type,
                        "HEN_GIO".equals(order.hinhThucDat) ? getString(R.string.booking_scheduled)
                                : getString(R.string.booking_now)));
        TextView appointment = findViewById(R.id.order_detail_appointment);
        boolean scheduled = "HEN_GIO".equals(order.hinhThucDat);
        appointment.setVisibility(scheduled ? View.VISIBLE : View.GONE);
        if (scheduled) appointment.setText(getString(R.string.order_appointment_at,
                OrderDisplay.date(order.gioHen)));
        ((TextView) findViewById(R.id.order_detail_address))
                .setText(getString(R.string.order_address, value(order.diaChiChiTiet)));
        ((TextView) findViewById(R.id.order_detail_description))
                .setText(getString(R.string.order_description, value(order.moTa)));

        LinearLayout timeline = findViewById(R.id.order_detail_timeline);
        timeline.removeAllViews();
        List<OrderDetail.StatusChange> history = detail.lichSuTrangThai;
        if (history == null || history.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.order_history_empty);
            empty.setTextColor(ContextCompat.getColor(this, R.color.hm_text_secondary));
            empty.setTextSize(14);
            timeline.addView(empty);
        } else {
            for (int i = 0; i < history.size(); i++) {
                OrderDetail.StatusChange change = history.get(i);
                if (change == null) continue;
                View row = LayoutInflater.from(this).inflate(R.layout.item_order_timeline,
                        timeline, false);
                boolean latest = i == history.size() - 1;
                TextView title = row.findViewById(R.id.timeline_title);
                title.setText(OrderDisplay.status(change.trangThaiMoi));
                title.setTextColor(ContextCompat.getColor(this,
                        latest ? R.color.hm_primary : R.color.hm_text_secondary));
                row.findViewById(R.id.timeline_dot).setBackgroundResource(
                        latest ? R.drawable.hm_timeline_dot : R.drawable.hm_timeline_dot_past);
                row.findViewById(R.id.timeline_line).setVisibility(latest ? View.GONE : View.VISIBLE);
                ((TextView) row.findViewById(R.id.timeline_date))
                        .setText(OrderDisplay.date(change.ngayThayDoi));
                TextView note = row.findViewById(R.id.timeline_note);
                if (change.ghiChu != null && !change.ghiChu.isBlank()) {
                    note.setText(change.ghiChu);
                    note.setVisibility(View.VISIBLE);
                }
                timeline.addView(row);
            }
        }
        View map = findViewById(R.id.order_detail_map);
        boolean hasAddress = order.diaChiChiTiet != null && !order.diaChiChiTiet.isBlank();
        map.setEnabled(hasAddress);
        map.setOnClickListener(v -> startActivity(new Intent(this, OrderLocationActivity.class)
                .putExtra(OrderLocationActivity.EXTRA_ADDRESS, order.diaChiChiTiet)
                .putExtra(OrderLocationActivity.EXTRA_STATUS, order.trangThai)));
        View cancelButton = findViewById(R.id.order_cancel);
        cancelButton.setEnabled(true);
        cancelButton.setVisibility("CHO_NHAN".equals(order.trangThai) ? View.VISIBLE : View.GONE);
        cancelButton.setOnClickListener(v -> ConfirmationDialog.show(this,
                R.string.order_cancel_title, R.string.order_cancel_message,
                R.string.order_cancel_confirm, R.string.order_cancel_keep, true, null,
                () -> cancel(order.maDon)));
        loading.setVisibility(View.GONE);
        error.setVisibility(View.GONE);
        content.setVisibility(View.VISIBLE);
    }

    private String value(String text) {
        return text == null || text.isBlank() ? getString(R.string.order_value_missing) : text;
    }

    private void cancel(String orderId) {
        if (cancelCall != null) return;
        SecureSessionStore.Stored session = new SecureSessionStore(this).read();
        OrdersApi api = AuthClient.service(OrdersApi.class);
        if (session == null || api == null) {
            Toast.makeText(this, R.string.auth_session_expired, Toast.LENGTH_LONG).show();
            load();
            return;
        }
        findViewById(R.id.order_cancel).setEnabled(false);
        findViewById(R.id.order_cancel_loading).setVisibility(View.VISIBLE);
        cancelCall = api.cancel("Bearer " + session.tokens.accessToken, orderId);
        cancelCall.enqueue(new Callback<OrderDetail>() {
            @Override
            public void onResponse(@NonNull Call<OrderDetail> request,
                                   @NonNull Response<OrderDetail> response) {
                cancelCall = null;
                if (inactive()) return;
                findViewById(R.id.order_cancel_loading).setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null
                        && response.body().donHang != null
                        && "DA_HUY".equals(response.body().donHang.trangThai)) {
                    Toast.makeText(OrderDetailActivity.this, R.string.order_cancel_success, Toast.LENGTH_SHORT).show();
                    show(response.body());
                } else {
                    Toast.makeText(OrderDetailActivity.this,
                            response.code() == 409 ? AuthClient.error(OrderDetailActivity.this, response)
                                    : getString(R.string.order_cancel_uncertain), Toast.LENGTH_LONG).show();
                    load();
                }
            }

            @Override
            public void onFailure(@NonNull Call<OrderDetail> request, @NonNull Throwable error) {
                cancelCall = null;
                if (request.isCanceled() || inactive()) return;
                findViewById(R.id.order_cancel_loading).setVisibility(View.GONE);
                Toast.makeText(OrderDetailActivity.this, R.string.order_cancel_uncertain, Toast.LENGTH_LONG).show();
                load();
            }
        });
    }

    private void showError(String message) {
        loading.setVisibility(View.GONE);
        content.setVisibility(View.GONE);
        error.setText(getString(R.string.order_retry_message, message));
        error.setVisibility(View.VISIBLE);
    }

    private boolean inactive() {
        return isFinishing() || isDestroyed();
    }

    @Override
    protected void onDestroy() {
        if (call != null) call.cancel();
        if (cancelCall != null) cancelCall.cancel();
        super.onDestroy();
    }
}
