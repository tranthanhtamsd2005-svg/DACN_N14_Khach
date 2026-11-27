package com.homemate.app.auth;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;

public interface AuthApi {
    @POST("api/auth/yeu-cau-otp")
    Call<OtpRequestResult> requestOtp(@Body OtpRequest body);

    @POST("api/auth/xac-minh-otp")
    Call<VerificationResult> verifyOtp(@Body OtpVerification body);

    @POST("api/auth/dang-ky")
    Call<Tokens> register(@Body CustomerRegistration body);

    @POST("api/auth/lam-moi")
    Call<Tokens> refresh(@Body RefreshRequest body);

    @POST("api/auth/dang-xuat")
    Call<Void> logout(@Header("Authorization") String bearer);

    @GET("api/auth/me")
    Call<Me> me(@Header("Authorization") String bearer);

    final class OtpRequest {
        public final String soDienThoai, mucDich, vaiTro;

        public OtpRequest(String phone, String purpose) {
            soDienThoai = phone;
            mucDich = purpose;
            vaiTro = "KHACH";
        }
    }

    final class OtpRequestResult {
        public long maOtp;
        public int hetHanSauGiay;
    }

    final class OtpVerification {
        public final String soDienThoai, mucDich, vaiTro, otp;

        public OtpVerification(String phone, String purpose, String code) {
            soDienThoai = phone;
            mucDich = purpose;
            vaiTro = "KHACH";
            otp = code;
        }
    }

    final class VerificationResult {
        public Tokens phien;
        public String bangChungDangKy;
    }

    final class CustomerRegistration {
        public final String soDienThoai, bangChungDangKy, hoTen, vaiTro = "KHACH";

        public CustomerRegistration(String phone, String proof, String name) {
            soDienThoai = phone;
            bangChungDangKy = proof;
            hoTen = name;
        }
    }

    final class RefreshRequest {
        public final String refreshToken;

        public RefreshRequest(String token) {
            refreshToken = token;
        }
    }

    final class Tokens {
        public String accessToken, refreshToken, vaiTro;
        public int hetHanSauGiay;
    }

    final class Me {
        public String maTaiKhoan, hoTen, soDienThoai, vaiTro;
    }
}
