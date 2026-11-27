package com.homemate.app.home;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;

public interface CategoryApiService {
    @GET("api/danh-muc")
    Call<List<CategoryResponse>> getMainCategories();
}
