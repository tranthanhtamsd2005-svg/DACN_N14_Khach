package com.homemate.app.auth;

import android.content.Context;

import com.google.gson.Gson;
import com.homemate.app.BuildConfig;
import com.homemate.app.R;

import java.io.IOException;

import okhttp3.ResponseBody;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class AuthClient {
    private static final Gson GSON = new Gson();
    private static Retrofit retrofit;

    private AuthClient() {
    }

    public static synchronized AuthApi api() {
        return service(AuthApi.class);
    }

    public static synchronized <T> T service(Class<T> type) {
        if (BuildConfig.API_BASE_URL.isEmpty()) return null;
        if (retrofit == null) retrofit = new Retrofit.Builder().baseUrl(BuildConfig.API_BASE_URL)
                .addConverterFactory(GsonConverterFactory.create()).build();
        return retrofit.create(type);
    }

    public static String error(Context context, Response<?> response) {
        int status = response.code();
        try (ResponseBody body = response.errorBody()) {
            if (body != null) {
                ErrorBody parsed = GSON.fromJson(body.string(), ErrorBody.class);
                if (parsed != null && parsed.loi != null && !parsed.loi.trim().isEmpty())
                    return parsed.loi;
            }
        } catch (IOException | RuntimeException ignored) {
        }
        if (status == 429) return context.getString(R.string.auth_rate_limited);
        if (status == 401) return context.getString(R.string.auth_session_expired);
        if (status == 403) return context.getString(R.string.auth_account_denied);
        if (status == 503) return context.getString(R.string.auth_service_unavailable);
        return context.getString(R.string.state_server_error);
    }

    private static final class ErrorBody {
        String loi;
    }
}
