package com.homemate.app;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.Gson;
import com.homemate.app.auth.AuthApi;
import com.homemate.app.auth.AuthClient;
import com.homemate.app.auth.AuthSession;
import com.homemate.app.auth.SecureSessionStore;
import com.homemate.app.booking.BookingApi;
import com.homemate.app.booking.BookingRequest;
import com.homemate.app.booking.OrderResult;
import com.homemate.app.booking.Region;
import com.homemate.app.services.RetrofitServiceRepository;
import com.homemate.app.services.ServiceInfo;
import com.homemate.app.services.ServiceRepository;
import com.homemate.app.services.ServiceText;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class BookingInfoActivity extends AppCompatActivity {
    public static final String EXTRA_SERVICE_CODE = "com.homemate.app.extra.BOOKING_SERVICE_CODE";
    public static final String EXTRA_SERVICE_NAME = "com.homemate.app.extra.BOOKING_SERVICE_NAME";
    private static final String STATE_APPOINTMENT = "booking_appointment";

    private final Gson gson = new Gson();
    private String serviceCode, appointment, pendingAccountId, otherPendingServiceCode;
    private BookingRequest pending;
    private ServiceInfo service;
    private BookingApi api;
    private RetrofitServiceRepository serviceRepository;
    private Call<List<Region>> regionCall;
    private Call<OrderResult> orderCall;
    private boolean busy;
    private List<Region> regions = new ArrayList<>();
    private TextView serviceName, price, status, appointmentText;
    private Spinner regionSpinner;
    private EditText address, description;
    private RadioGroup bookingType;
    private MaterialButton submitButton, appointmentButton, reloadButton;
    private ProgressBar loading;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        serviceCode = getIntent().getStringExtra(EXTRA_SERVICE_CODE);
        if (serviceCode == null || serviceCode.isBlank()) {
            finish();
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_booking_info);
        SystemBarInsets.apply(findViewById(R.id.booking_root));
        serviceName = findViewById(R.id.booking_service_name);
        price = findViewById(R.id.booking_price);
        status = findViewById(R.id.booking_status);
        appointmentText = findViewById(R.id.booking_appointment_text);
        regionSpinner = findViewById(R.id.booking_region);
        address = findViewById(R.id.booking_address);
        description = findViewById(R.id.booking_description);
        bookingType = findViewById(R.id.booking_type);
        submitButton = findViewById(R.id.booking_submit);
        appointmentButton = findViewById(R.id.booking_pick_time);
        reloadButton = findViewById(R.id.booking_reload);
        loading = findViewById(R.id.booking_loading);
        serviceName.setText(getIntent().getStringExtra(EXTRA_SERVICE_NAME));
        findViewById(R.id.booking_back).setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        bookingType.setOnCheckedChangeListener((group, checked) -> {
            boolean scheduled = checked == R.id.booking_scheduled;
            appointmentButton.setVisibility(scheduled ? View.VISIBLE : View.GONE);
            appointmentText.setVisibility(scheduled ? View.VISIBLE : View.GONE);
        });
        appointmentButton.setOnClickListener(v -> pickAppointment());
        submitButton.setOnClickListener(v -> {
            if (pending == null) confirmNewRequest();
            else sendPending(false);
        });
        reloadButton.setOnClickListener(v -> loadReferences());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (pending == null) {
                    finish();
                    return;
                }
                new MaterialAlertDialogBuilder(BookingInfoActivity.this)
                        .setMessage(R.string.booking_leave_pending)
                        .setPositiveButton(R.string.action_retry, (dialog, which) -> sendPending(false))
                        .setNegativeButton(R.string.booking_leave, (dialog, which) -> finish()).show();
            }
        });
        api = AuthClient.service(BookingApi.class);
        serviceRepository = new RetrofitServiceRepository();
        if (state != null) appointment = state.getString(STATE_APPOINTMENT);
        String saved = new SecureSessionStore(this).readPendingBooking();
        if (saved != null) {
            try {
                PendingEnvelope envelope = gson.fromJson(saved, PendingEnvelope.class);
                if (envelope != null && serviceCode.equals(envelope.serviceCode)
                        && envelope.request != null && envelope.accountId != null) {
                    pending = envelope.request;
                    pendingAccountId = envelope.accountId;
                } else if (envelope != null && envelope.request != null
                        && envelope.serviceCode != null && envelope.accountId != null) {
                    otherPendingServiceCode = envelope.serviceCode;
                }
            } catch (RuntimeException ignored) {
            }
        }
        if (appointment != null) displayAppointment(appointment);
        if (pending != null) {
            address.setText(pending.diaChiChiTiet);
            description.setText(pending.moTa);
            bookingType.check("HEN_GIO".equals(pending.hinhThucDat)
                    ? R.id.booking_scheduled : R.id.booking_now);
            appointment = pending.gioHen;
            if (appointment != null) displayAppointment(appointment);
            freezeForm();
            status.setText(R.string.booking_retry_same_request);
        }
        loadReferences();
        if (otherPendingServiceCode != null) {
            showStatus(getString(R.string.booking_other_pending));
            new MaterialAlertDialogBuilder(this).setMessage(R.string.booking_other_pending)
                    .setPositiveButton(R.string.booking_open_pending, (dialog, which) -> {
                        startActivity(new Intent(this, BookingInfoActivity.class)
                                .putExtra(EXTRA_SERVICE_CODE, otherPendingServiceCode));
                        finish();
                    })
                    .setNegativeButton(R.string.booking_leave, (dialog, which) -> finish()).show();
        }
    }

    private void loadReferences() {
        if (api == null) {
            showStatus(getString(R.string.state_config_error));
            return;
        }
        reloadButton.setVisibility(View.GONE);
        if (pending == null) showStatus(getString(R.string.state_loading));
        serviceRepository.loadDetail(serviceCode, new ServiceRepository.Callback<ServiceInfo>() {
            @Override
            public void onSuccess(ServiceInfo item) {
                if (inactive()) return;
                service = item;
                serviceName.setText(item.getName());
                price.setText(ServiceText.priceRange(BookingInfoActivity.this, item.getMinPrice(), item.getMaxPrice()));
                if (!regions.isEmpty() && pending == null && otherPendingServiceCode == null)
                    showStatus("");
                updateAvailability();
            }

            @Override
            public void onError(ServiceRepository.ErrorKind kind) {
                if (inactive()) return;
                service = null;
                showStatus(getString(ServiceText.errorMessage(kind, true)));
                reloadButton.setVisibility(View.VISIBLE);
                updateAvailability();
            }
        });
        if (regionCall != null) regionCall.cancel();
        regionCall = api.regions();
        regionCall.enqueue(new Callback<List<Region>>() {
            @Override
            public void onResponse(@NonNull Call<List<Region>> call,
                                   @NonNull Response<List<Region>> response) {
                if (call.isCanceled() || inactive()) return;
                if (!response.isSuccessful() || response.body() == null) {
                    regions = new ArrayList<>();
                    showStatus(response.isSuccessful() ? getString(R.string.booking_region_invalid)
                            : AuthClient.error(BookingInfoActivity.this, response));
                    reloadButton.setVisibility(View.VISIBLE);
                } else {
                    List<Region> loaded = response.body();
                    for (Region region : loaded)
                        if (region == null || !region.valid()) {
                            regions = new ArrayList<>();
                            showStatus(getString(R.string.booking_region_invalid));
                            reloadButton.setVisibility(View.VISIBLE);
                            updateAvailability();
                            return;
                        }
                    regions = loaded;
                    List<String> labels = new ArrayList<>();
                    labels.add(getString(R.string.booking_region_prompt));
                    for (Region region : regions) labels.add(region.tenKhuVuc);
                    ArrayAdapter<String> adapter = new ArrayAdapter<>(BookingInfoActivity.this,
                            android.R.layout.simple_spinner_item, labels);
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                    regionSpinner.setAdapter(adapter);
                    if (pending != null) for (int i = 0; i < regions.size(); i++) {
                        if (pending.maKhuVuc.equals(regions.get(i).maKhuVuc)) {
                            regionSpinner.setSelection(i + 1);
                            break;
                        }
                    }
                    if (regions.isEmpty()) showStatus(getString(R.string.booking_no_regions));
                    else if (service != null && pending == null && otherPendingServiceCode == null)
                        showStatus("");
                }
                updateAvailability();
            }

            @Override
            public void onFailure(@NonNull Call<List<Region>> call, @NonNull Throwable error) {
                if (call.isCanceled() || inactive()) return;
                regions = new ArrayList<>();
                showStatus(getString(error instanceof IOException
                        ? R.string.state_network_error : R.string.booking_region_invalid));
                reloadButton.setVisibility(View.VISIBLE);
                updateAvailability();
            }
        });
    }

    private void updateAvailability() {
        if (pending == null && !busy) submitButton.setEnabled(
                otherPendingServiceCode == null && service != null && !regions.isEmpty());
    }

    private void pickAppointment() {
        Calendar now = Calendar.getInstance();
        DatePickerDialog date = new DatePickerDialog(this, (picker, year, month, day) -> {
            TimePickerDialog time = new TimePickerDialog(this, (clock, hour, minute) -> {
                ZonedDateTime selected = ZonedDateTime.of(LocalDate.of(year, month + 1, day),
                        LocalTime.of(hour, minute), ZoneId.systemDefault());
                appointment = selected.toOffsetDateTime().toString();
                displayAppointment(appointment);
            }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), true);
            time.show();
        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH));
        date.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        date.show();
    }

    private void displayAppointment(String value) {
        OffsetDateTime selected = OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.systemDefault()).toOffsetDateTime();
        String display = String.format(Locale.forLanguageTag("vi-VN"), "%02d:%02d %02d/%02d/%d",
                selected.getHour(), selected.getMinute(), selected.getDayOfMonth(),
                selected.getMonthValue(), selected.getYear());
        appointmentButton.setText(display);
        appointmentText.setText(getString(R.string.booking_appointment_selected, display));
    }

    private void confirmNewRequest() {
        if (busy || otherPendingServiceCode != null || service == null || regions.isEmpty()) return;
        int position = regionSpinner.getSelectedItemPosition();
        if (position <= 0 || position > regions.size()) {
            showStatus(getString(R.string.booking_region_required));
            return;
        }
        String street = address.getText().toString().strip();
        String detail = description.getText().toString().strip();
        if (street.isEmpty() || street.length() > 500) {
            address.setError(getString(R.string.booking_address_invalid));
            return;
        }
        if (detail.isEmpty() || detail.length() > 2000) {
            description.setError(getString(R.string.booking_description_invalid));
            return;
        }
        boolean scheduled = bookingType.getCheckedRadioButtonId() == R.id.booking_scheduled;
        if (scheduled && (appointment == null || !OffsetDateTime.parse(appointment).toInstant()
                .isAfter(java.time.Instant.now()))) {
            showStatus(getString(R.string.booking_time_invalid));
            return;
        }
        if (new SecureSessionStore(this).read() == null) {
            askLogin();
            return;
        }
        Region chosen = regions.get(position - 1);
        String chosenServiceName = service.getName();
        String chosenPrice = ServiceText.priceRange(this, service.getMinPrice(), service.getMaxPrice());
        String chosenTime = scheduled ? appointmentText.getText().toString() : getString(R.string.booking_now);
        String chosenAppointment = scheduled ? appointment : null;
        setBusy(true);
        new AuthSession(this).restore(new AuthSession.Result() {
            @Override
            public void success(AuthApi.Me account) {
                if (inactive()) return;
                setBusy(false);
                showStatus("");
                if (account == null || account.maTaiKhoan == null) {
                    showStatus(getString(R.string.auth_invalid_response));
                    return;
                }
                String type = scheduled ? "HEN_GIO" : "DAT_NGAY";
                View summary = LayoutInflater.from(BookingInfoActivity.this).inflate(R.layout.dialog_booking_confirm, null);
                ((TextView) summary.findViewById(R.id.confirm_service)).setText(chosenServiceName);
                ((TextView) summary.findViewById(R.id.confirm_region)).setText(chosen.tenKhuVuc);
                ((TextView) summary.findViewById(R.id.confirm_address)).setText(street);
                ((TextView) summary.findViewById(R.id.confirm_description)).setText(detail);
                ((TextView) summary.findViewById(R.id.confirm_price)).setText(chosenPrice);
                ((TextView) summary.findViewById(R.id.confirm_time)).setText(chosenTime);
                ConfirmationDialog.show(BookingInfoActivity.this, R.string.booking_confirm_title,
                        0, R.string.booking_confirm_action, R.string.action_back, false, summary, () -> {
                            BookingRequest request = new BookingRequest(UUID.randomUUID().toString(), serviceCode,
                                    chosen.maKhuVuc, street, detail, type, chosenAppointment);
                            PendingEnvelope envelope = new PendingEnvelope(request, account.maTaiKhoan, serviceCode);
                            try {
                                new SecureSessionStore(BookingInfoActivity.this)
                                        .savePendingBooking(gson.toJson(envelope));
                            } catch (Exception ex) {
                                showStatus(getString(R.string.booking_storage_error));
                                return;
                            }
                            pendingAccountId = account.maTaiKhoan;
                            pending = request;
                            freezeForm();
                            sendPending(false);
                        });
            }

            @Override
            public void failure(String message) {
                if (inactive()) return;
                setBusy(false);
                showStatus(message);
                if (new SecureSessionStore(BookingInfoActivity.this).read() == null) askLogin();
            }
        });
    }

    private void freezeForm() {
        regionSpinner.setEnabled(false);
        address.setEnabled(false);
        description.setEnabled(false);
        bookingType.setEnabled(false);
        appointmentButton.setEnabled(false);
        submitButton.setText(R.string.booking_retry_action);
        submitButton.setEnabled(true);
    }

    private void sendPending(boolean retriedAfter401) {
        if (busy || pending == null) return;
        setBusy(true);
        new AuthSession(this).restore(new AuthSession.Result() {
            @Override
            public void success(AuthApi.Me account) {
                if (inactive()) return;
                if (account == null || pendingAccountId == null
                        || !pendingAccountId.equals(account.maTaiKhoan)) {
                    setBusy(false);
                    showStatus(getString(R.string.booking_account_changed));
                    return;
                }
                SecureSessionStore.Stored session = new SecureSessionStore(BookingInfoActivity.this).read();
                if (session == null || session.tokens == null || session.tokens.accessToken == null) {
                    setBusy(false);
                    askLogin();
                    return;
                }
                orderCall = api.create("Bearer " + session.tokens.accessToken, pending);
                orderCall.enqueue(new Callback<OrderResult>() {
                    @Override
                    public void onResponse(@NonNull Call<OrderResult> call,
                                           @NonNull Response<OrderResult> response) {
                        if (call.isCanceled() || inactive()) return;
                        setBusy(false);
                        if (response.code() == 401 && !retriedAfter401) {
                            sendPending(true);
                            return;
                        }
                        if ((response.code() == 201 || response.code() == 200)
                                && response.body() != null && response.body().matches(pending)) {
                            new SecureSessionStore(BookingInfoActivity.this).clearPendingBooking();
                            startActivity(new Intent(BookingInfoActivity.this, BookingSuccessActivity.class)
                                    .putExtra(BookingSuccessActivity.EXTRA_ORDER, gson.toJson(response.body())));
                            finish();
                            return;
                        }
                        if (response.isSuccessful())
                            showStatus(getString(R.string.booking_invalid_response));
                        else if (response.code() == 401) {
                            showStatus(getString(R.string.auth_session_expired));
                            askLogin();
                        } else if (response.code() == 400 || response.code() == 403
                                || response.code() == 404 || response.code() == 409) {
                            showStatus(AuthClient.error(BookingInfoActivity.this, response));
                            new SecureSessionStore(BookingInfoActivity.this).clearPendingBooking();
                            pending = null;
                            pendingAccountId = null;
                            regionSpinner.setEnabled(true);
                            address.setEnabled(true);
                            description.setEnabled(true);
                            bookingType.setEnabled(true);
                            appointmentButton.setEnabled(true);
                            submitButton.setText(R.string.booking_confirm_action);
                            updateAvailability();
                        } else showStatus(getString(R.string.booking_uncertain_retry));
                    }

                    @Override
                    public void onFailure(@NonNull Call<OrderResult> call, @NonNull Throwable error) {
                        if (call.isCanceled() || inactive()) return;
                        setBusy(false);
                        showStatus(getString(R.string.booking_uncertain_retry));
                    }
                });
            }

            @Override
            public void failure(String message) {
                if (inactive()) return;
                setBusy(false);
                showStatus(message);
                if (new SecureSessionStore(BookingInfoActivity.this).read() == null) askLogin();
            }
        });
    }

    private void askLogin() {
        new MaterialAlertDialogBuilder(this).setMessage(R.string.booking_login_required)
                .setPositiveButton(R.string.button_login, (dialog, which) -> startActivity(
                        new Intent(this, RoleSelectionActivity.class)
                                .putExtra(RoleSelectionActivity.EXTRA_MODE, RoleSelectionActivity.MODE_LOGIN)))
                .setNegativeButton(R.string.auth_close, null).show();
    }

    private void setBusy(boolean value) {
        busy = value;
        loading.setVisibility(value ? View.VISIBLE : View.GONE);
        submitButton.setEnabled(!value);
        if (pending == null) {
            regionSpinner.setEnabled(!value);
            address.setEnabled(!value);
            description.setEnabled(!value);
            bookingType.setEnabled(!value);
            appointmentButton.setEnabled(!value);
        }
        if (value) showStatus(getString(R.string.booking_sending));
    }

    private void showStatus(String message) {
        status.setText(message);
    }

    private boolean inactive() {
        return isFinishing() || isDestroyed();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle out) {
        out.putString(STATE_APPOINTMENT, appointment);
        super.onSaveInstanceState(out);
    }

    @Override
    protected void onDestroy() {
        if (regionCall != null) regionCall.cancel();
        if (orderCall != null) orderCall.cancel();
        if (serviceRepository != null) serviceRepository.cancel();
        super.onDestroy();
    }

    private static final class PendingEnvelope {
        final BookingRequest request;
        final String accountId;
        final String serviceCode;

        PendingEnvelope(BookingRequest request, String accountId, String serviceCode) {
            this.request = request;
            this.accountId = accountId;
            this.serviceCode = serviceCode;
        }
    }
}
