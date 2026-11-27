package com.homemate.app.home;

import androidx.annotation.NonNull;

import com.homemate.app.BuildConfig;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class RetrofitCategoryRepository implements CategoryRepository {
    private final CategoryApiService api;
    private Call<List<CategoryResponse>> activeCall;

    public RetrofitCategoryRepository() {
        if (BuildConfig.API_BASE_URL.isEmpty()) {
            api = null;
            return;
        }
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(BuildConfig.API_BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        api = retrofit.create(CategoryApiService.class);
    }

    @Override
    public void loadMainCategories(CategoryRepository.Callback callback) {
        cancel();
        if (api == null) {
            callback.onError(ErrorKind.NOT_CONFIGURED);
            return;
        }
        activeCall = api.getMainCategories();
        activeCall.enqueue(new retrofit2.Callback<List<CategoryResponse>>() {
            @Override
            public void onResponse(@NonNull Call<List<CategoryResponse>> call,
                                   @NonNull Response<List<CategoryResponse>> response) {
                if (call.isCanceled()) return;
                if (!response.isSuccessful()) {
                    callback.onError(ErrorKind.SERVER);
                    return;
                }
                List<CategoryResponse> body = response.body();
                if (body == null) {
                    callback.onError(ErrorKind.INVALID_RESPONSE);
                    return;
                }
                List<ServiceCategory> result = new ArrayList<>(body.size());
                for (CategoryResponse item : body) {
                    if (item == null || item.getMaDanhMuc() == null || item.getMaDanhMuc().trim().isEmpty()
                            || item.getTenDanhMuc() == null || item.getTenDanhMuc().trim().isEmpty()
                            || item.getSoDichVu() == null || item.getSoDichVu() < 0) {
                        callback.onError(ErrorKind.INVALID_RESPONSE);
                        return;
                    }
                    result.add(new ServiceCategory(item.getMaDanhMuc(),
                            item.getTenDanhMuc(), item.getSoDichVu()));
                }
                callback.onSuccess(result);
            }

            @Override
            public void onFailure(@NonNull Call<List<CategoryResponse>> call, @NonNull Throwable error) {
                if (call.isCanceled()) return;
                callback.onError(error instanceof IOException
                        ? ErrorKind.NETWORK : ErrorKind.INVALID_RESPONSE);
            }
        });
    }

    @Override
    public void cancel() {
        if (activeCall != null) {
            activeCall.cancel();
            activeCall = null;
        }
    }
}
