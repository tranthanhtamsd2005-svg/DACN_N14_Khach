package com.homemate.app.services;

import androidx.annotation.NonNull;

import com.homemate.app.BuildConfig;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class RetrofitServiceRepository implements ServiceRepository {
    private final ServiceApiService api;
    private Call<?> activeCall;

    public RetrofitServiceRepository() {
        if (BuildConfig.API_BASE_URL.isEmpty()) {
            api = null;
            return;
        }
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(BuildConfig.API_BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        api = retrofit.create(ServiceApiService.class);
    }

    @Override
    public void loadByCategory(String categoryCode, Callback<List<ServiceInfo>> callback) {
        if (api == null) {
            callback.onError(ErrorKind.NOT_CONFIGURED);
            return;
        }
        enqueueList(api.getByCategory(categoryCode), callback);
    }

    @Override
    public void loadDetail(String serviceCode, Callback<ServiceInfo> callback) {
        if (api == null) {
            callback.onError(ErrorKind.NOT_CONFIGURED);
            return;
        }
        cancel();
        Call<ServiceResponse> call = api.getDetail(serviceCode);
        activeCall = call;
        call.enqueue(new retrofit2.Callback<ServiceResponse>() {
            @Override
            public void onResponse(@NonNull Call<ServiceResponse> request,
                                   @NonNull Response<ServiceResponse> response) {
                if (request.isCanceled()) return;
                if (!response.isSuccessful()) {
                    callback.onError(errorForStatus(response.code()));
                    return;
                }
                ServiceResponse body = response.body();
                ServiceInfo info = body == null ? null : body.toServiceInfo();
                if (info == null || !serviceCode.equals(info.getCode())) {
                    callback.onError(ErrorKind.INVALID_RESPONSE);
                    return;
                }
                callback.onSuccess(info);
            }

            @Override
            public void onFailure(@NonNull Call<ServiceResponse> request, @NonNull Throwable error) {
                if (!request.isCanceled()) callback.onError(errorForFailure(error));
            }
        });
    }

    @Override
    public void search(String query, Callback<List<ServiceInfo>> callback) {
        if (api == null) {
            callback.onError(ErrorKind.NOT_CONFIGURED);
            return;
        }
        enqueueList(api.search(query), callback);
    }

    private void enqueueList(Call<List<ServiceResponse>> call, Callback<List<ServiceInfo>> callback) {
        cancel();
        activeCall = call;
        call.enqueue(new retrofit2.Callback<List<ServiceResponse>>() {
            @Override
            public void onResponse(@NonNull Call<List<ServiceResponse>> request,
                                   @NonNull Response<List<ServiceResponse>> response) {
                if (request.isCanceled()) return;
                if (!response.isSuccessful()) {
                    callback.onError(errorForStatus(response.code()));
                    return;
                }
                List<ServiceResponse> body = response.body();
                if (body == null) {
                    callback.onError(ErrorKind.INVALID_RESPONSE);
                    return;
                }
                List<ServiceInfo> items = new ArrayList<>(body.size());
                for (ServiceResponse item : body) {
                    ServiceInfo info = item == null ? null : item.toServiceInfo();
                    if (info == null) {
                        callback.onError(ErrorKind.INVALID_RESPONSE);
                        return;
                    }
                    items.add(info);
                }
                callback.onSuccess(items);
            }

            @Override
            public void onFailure(@NonNull Call<List<ServiceResponse>> request,
                                  @NonNull Throwable error) {
                if (!request.isCanceled()) callback.onError(errorForFailure(error));
            }
        });
    }

    private static ErrorKind errorForStatus(int code) {
        if (code == 404) return ErrorKind.NOT_FOUND;
        if (code == 400) return ErrorKind.INVALID_REQUEST;
        return ErrorKind.SERVER;
    }

    private static ErrorKind errorForFailure(Throwable error) {
        return error instanceof IOException ? ErrorKind.NETWORK : ErrorKind.INVALID_RESPONSE;
    }

    @Override
    public void cancel() {
        if (activeCall != null) {
            activeCall.cancel();
            activeCall = null;
        }
    }
}
