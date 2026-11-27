package com.homemate.homemate_api.donhang;

import java.math.BigDecimal;
import java.time.Instant;

public record DonHangResponse(
        String maDon,
        String maYeuCau,
        String maDichVu,
        String tenDichVu,
        String maKhuVuc,
        String diaChiChiTiet,
        String moTa,
        String hinhThucDat,
        Instant gioHen,
        String trangThai,
        BigDecimal giaThapNhatApDung,
        BigDecimal giaCaoNhatApDung,
        Instant ngayTao) { }
