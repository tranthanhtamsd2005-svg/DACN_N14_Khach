package com.homemate.app.booking;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Objects;

public class OrderResult {
    public String maDon;
    public String maYeuCau;
    public String maDichVu;
    public String tenDichVu;
    public String maKhuVuc;
    public String diaChiChiTiet;
    public String moTa;
    public String hinhThucDat;
    public String gioHen;
    public String trangThai;
    public BigDecimal giaThapNhatApDung;
    public BigDecimal giaCaoNhatApDung;
    public String ngayTao;

    public boolean matches(BookingRequest request) {
        if (maDon == null || maDon.isBlank() || maDon.length() > 24
                || !Objects.equals(diaChiChiTiet, request.diaChiChiTiet)
                || !Objects.equals(moTa, request.moTa)
                || !Objects.equals(hinhThucDat, request.hinhThucDat)) return false;
        boolean timeMatches;
        try {
            timeMatches = request.gioHen == null ? gioHen == null
                    : gioHen != null && Instant.parse(gioHen)
                    .equals(OffsetDateTime.parse(request.gioHen).toInstant());
        } catch (RuntimeException ex) {
            return false;
        }
        return timeMatches
                && maYeuCau != null && maYeuCau.equals(request.maYeuCau)
                && maDichVu != null && maDichVu.equals(request.maDichVu)
                && maKhuVuc != null && maKhuVuc.equals(request.maKhuVuc)
                && tenDichVu != null && !tenDichVu.isBlank()
                && "CHO_NHAN".equals(trangThai);
    }
}
