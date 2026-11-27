package com.homemate.app.booking;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;

public interface BookingApi {
    @GET("api/khu-vuc")
    Call<List<Region>> regions();

    @POST("api/don-hang")
    Call<OrderResult> create(
            @Header("Authorization") String bearer, @Body BookingRequest request);
}
