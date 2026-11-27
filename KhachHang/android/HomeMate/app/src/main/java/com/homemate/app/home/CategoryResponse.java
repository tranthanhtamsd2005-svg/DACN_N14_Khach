package com.homemate.app.home;

import com.google.gson.annotations.SerializedName;

/**
 * DTO khớp với JSON của GET /api/danh-muc.
 */
public final class CategoryResponse {
    @SerializedName("maDanhMuc")
    private String maDanhMuc;

    @SerializedName("tenDanhMuc")
    private String tenDanhMuc;

    @SerializedName("soDichVu")
    private Long soDichVu;

    public String getMaDanhMuc() {
        return maDanhMuc;
    }

    public String getTenDanhMuc() {
        return tenDanhMuc;
    }

    public Long getSoDichVu() {
        return soDichVu;
    }
}
