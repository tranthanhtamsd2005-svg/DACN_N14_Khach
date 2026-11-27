package com.homemate.app.orders;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Path;
import retrofit2.http.POST;

public interface OrdersApi {
    @GET("api/don-hang/cua-toi")
    Call<List<OrderItem>> mine(@Header("Authorization") String bearer);

    @GET("api/don-hang/{maDon}")
    Call<OrderDetail> detail(@Header("Authorization") String bearer, @Path("maDon") String id);

    @POST("api/don-hang/{maDon}/huy")
    Call<OrderDetail> cancel(@Header("Authorization") String bearer, @Path("maDon") String id);
}
