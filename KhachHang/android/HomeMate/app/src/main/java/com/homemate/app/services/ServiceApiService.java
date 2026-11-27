package com.homemate.app.services;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

interface ServiceApiService {
    @GET("api/danh-muc/{maDanhMuc}/dich-vu")
    Call<List<ServiceResponse>> getByCategory(@Path("maDanhMuc") String categoryCode);

    @GET("api/dich-vu/{maDichVu}")
    Call<ServiceResponse> getDetail(@Path("maDichVu") String serviceCode);

    @GET("api/dich-vu/tim-kiem")
    Call<List<ServiceResponse>> search(@Query("q") String query);
}
