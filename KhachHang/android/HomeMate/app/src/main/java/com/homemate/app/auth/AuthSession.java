package com.homemate.app.auth;

import android.content.Context;

import androidx.annotation.NonNull;

import com.homemate.app.R;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Validates the server role and refreshes at most once per /me request.
 */
public final class AuthSession {
    public interface Result {
        void success(AuthApi.Me account);

        void failure(String message);
    }

    private final Context context;
    private final SecureSessionStore store;
    private final AuthApi api;

    public AuthSession(Context context) {
        this.context = context.getApplicationContext();
        store = new SecureSessionStore(context);
        api = AuthClient.api();
    }

    public void accept(AuthApi.Tokens tokens, Result result) {
        if (!validCustomer(tokens)) {
            result.failure(context.getString(R.string.auth_account_denied));
            return;
        }
        if (api == null) {
            result.failure(context.getString(R.string.state_config_error));
            return;
        }
        try {
            store.save(tokens);
        } catch (Exception ex) {
            result.failure(context.getString(R.string.auth_storage_error));
            return;
        }
        checkMe(tokens, true, true, result);
    }

    public void restore(Result result) {
        SecureSessionStore.Stored stored = store.read();
        if (stored == null || api == null) {
            result.failure(context.getString(R.string.auth_session_expired));
            return;
        }
        if (stored.expiresAt <= System.currentTimeMillis() + 30000L) {
            refresh(stored.tokens, result);
        } else {
            checkMe(stored.tokens, true, true, result);
        }
    }

    private void checkMe(AuthApi.Tokens tokens, boolean saved, boolean allowRefresh, Result result) {
        api.me("Bearer " + tokens.accessToken).enqueue(new Callback<AuthApi.Me>() {
            @Override
            public void onResponse(@NonNull Call<AuthApi.Me> call,
                                   @NonNull Response<AuthApi.Me> response) {
                if (response.code() == 401 && allowRefresh) {
                    refresh(tokens, result);
                    return;
                }
                AuthApi.Me account = response.body();
                if (!response.isSuccessful() || account == null || !"KHACH".equals(account.vaiTro)
                        || !validCustomer(tokens)) {
                    if (saved && (response.code() == 401 || response.code() == 403
                            || response.isSuccessful())) store.clear();
                    result.failure(response.isSuccessful()
                            ? context.getString(account == null ? R.string.auth_invalid_response : R.string.auth_account_denied)
                            : AuthClient.error(context, response));
                    return;
                }
                try {
                    store.save(tokens);
                    result.success(account);
                } catch (Exception ex) {
                    result.failure(context.getString(R.string.auth_storage_error));
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthApi.Me> call, @NonNull Throwable error) {
                result.failure(context.getString(R.string.state_network_error));
            }
        });
    }

    private void refresh(AuthApi.Tokens old, Result result) {
        if (old == null || old.refreshToken == null || api == null) {
            store.clear();
            result.failure(context.getString(R.string.auth_session_expired));
            return;
        }
        api.refresh(new AuthApi.RefreshRequest(old.refreshToken)).enqueue(new Callback<AuthApi.Tokens>() {
            @Override
            public void onResponse(@NonNull Call<AuthApi.Tokens> call,
                                   @NonNull Response<AuthApi.Tokens> response) {
                if (!response.isSuccessful() || !validCustomer(response.body())) {
                    if (response.code() == 400 || response.code() == 401 || response.code() == 403
                            || response.isSuccessful()) store.clear();
                    result.failure(response.isSuccessful() ? context.getString(R.string.auth_invalid_response)
                            : AuthClient.error(context, response));
                    return;
                }
                // Persist rotated refresh token before calling /me, so it cannot be lost on process death.
                try {
                    store.save(response.body());
                } catch (Exception ex) {
                    result.failure(context.getString(R.string.auth_storage_error));
                    return;
                }
                checkMe(response.body(), true, false, result);
            }

            @Override
            public void onFailure(@NonNull Call<AuthApi.Tokens> call, @NonNull Throwable error) {
                result.failure(context.getString(R.string.state_network_error));
            }
        });
    }

    public void logout() {
        SecureSessionStore.Stored saved = store.read();
        store.clear();
        if (saved == null || api == null) return;
        revoke(saved.tokens, true);
    }

    private void revoke(AuthApi.Tokens tokens, boolean allowRefresh) {
        api.logout("Bearer " + tokens.accessToken).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(@NonNull Call<Void> call, @NonNull Response<Void> response) {
                if (response.code() == 401 && allowRefresh) {
                    api.refresh(new AuthApi.RefreshRequest(tokens.refreshToken)).enqueue(new Callback<AuthApi.Tokens>() {
                        @Override
                        public void onResponse(@NonNull Call<AuthApi.Tokens> call,
                                               @NonNull Response<AuthApi.Tokens> refreshed) {
                            if (refreshed.isSuccessful() && refreshed.body() != null)
                                revoke(refreshed.body(), false);
                        }

                        @Override
                        public void onFailure(@NonNull Call<AuthApi.Tokens> call, @NonNull Throwable error) {
                        }
                    });
                }
            }

            @Override
            public void onFailure(@NonNull Call<Void> call, @NonNull Throwable error) {
            }
        });
    }

    private static boolean validCustomer(AuthApi.Tokens tokens) {
        return tokens != null && "KHACH".equals(tokens.vaiTro)
                && tokens.accessToken != null && !tokens.accessToken.isEmpty()
                && tokens.refreshToken != null && !tokens.refreshToken.isEmpty()
                && tokens.hetHanSauGiay > 0;
    }
}
