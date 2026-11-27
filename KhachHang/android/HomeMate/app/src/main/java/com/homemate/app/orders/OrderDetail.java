package com.homemate.app.orders;

import com.homemate.app.booking.OrderResult;

import java.util.List;

public final class OrderDetail {
    public OrderResult donHang;
    public List<StatusChange> lichSuTrangThai;

    public static final class StatusChange {
        public String trangThaiCu;
        public String trangThaiMoi;
        public String ngayThayDoi;
        public String ghiChu;
    }
}
