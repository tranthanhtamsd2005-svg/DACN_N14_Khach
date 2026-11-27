package com.homemate.homemate_api.dichvu;

import java.math.BigDecimal;

public record DichVuResponse(
        String maDichVu,
        String maDanhMuc,
        String tenDanhMuc,
        String tenDichVu,
        String moTa,
        BigDecimal giaThapNhat,
        BigDecimal giaCaoNhat,
        int baoHanhGio,
        int phanAnhGio,
        String ghiChuGia) {
}
