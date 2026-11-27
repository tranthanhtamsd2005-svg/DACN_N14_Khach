package com.homemate.app.services;

import java.math.BigDecimal;

final class ServiceResponse {
    private String maDichVu;
    private String maDanhMuc;
    private String tenDanhMuc;
    private String tenDichVu;
    private String moTa;
    private BigDecimal giaThapNhat;
    private BigDecimal giaCaoNhat;
    private Integer baoHanhGio;
    private Integer phanAnhGio;

    ServiceInfo toServiceInfo() {
        if (maDichVu == null || maDichVu.trim().isEmpty()
                || maDanhMuc == null || maDanhMuc.trim().isEmpty()
                || tenDanhMuc == null || tenDanhMuc.trim().isEmpty()
                || tenDichVu == null || tenDichVu.trim().isEmpty()
                || giaThapNhat == null || giaCaoNhat == null
                || giaThapNhat.signum() < 0 || giaCaoNhat.compareTo(giaThapNhat) < 0
                || baoHanhGio == null || baoHanhGio < 0
                || phanAnhGio == null || phanAnhGio < 0) {
            return null;
        }
        return new ServiceInfo(maDichVu, maDanhMuc, tenDanhMuc, tenDichVu, moTa,
                giaThapNhat, giaCaoNhat, baoHanhGio, phanAnhGio);
    }
}
