package com.homemate.app.booking;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Test;

import java.util.UUID;

public class BookingContractTest {
    private final Gson gson = new Gson();

    @Test
    public void requestCarriesOnlyServerApprovedFieldsAndStableId() {
        BookingRequest request = new BookingRequest(UUID.randomUUID().toString(), "DV01", "KV01",
                "12 Đường A", "Sửa ổ điện", "DAT_NGAY", null);
        String first = gson.toJson(request);
        String retry = gson.toJson(request);
        assertTrue(first.equals(retry));
        assertTrue(first.contains(request.maYeuCau));
        assertFalse(first.contains("maKhach"));
        assertFalse(first.contains("maTho"));
        assertFalse(first.contains("trangThai"));
        assertFalse(first.contains("giaThapNhat"));
        assertFalse(first.contains("gioHen"));
    }

    @Test
    public void successRequiresMatchingServerOwnedOrder() {
        BookingRequest request = new BookingRequest(UUID.randomUUID().toString(), "DV01", "KV01",
                "12 Đường A", "Sửa ổ điện", "DAT_NGAY", null);
        OrderResult result = valid(request);
        assertTrue(result.matches(request));
        result.trangThai = "DA_NHAN";
        assertFalse(result.matches(request));
        result.trangThai = "CHO_NHAN";
        result.maYeuCau = UUID.randomUUID().toString();
        assertFalse(result.matches(request));
        result.maYeuCau = request.maYeuCau;
        result.diaChiChiTiet = "Địa chỉ khác";
        assertFalse(result.matches(request));
    }

    @Test
    public void scheduledTimeMatchesAcrossTimezoneOffsets() {
        BookingRequest request = new BookingRequest(UUID.randomUUID().toString(), "DV01", "KV01",
                "12 Đường A", "Sửa ổ điện", "HEN_GIO", "2027-01-01T09:00:00+07:00");
        OrderResult result = valid(request);
        result.gioHen = "2027-01-01T02:00:00Z";
        assertTrue(result.matches(request));
        result.gioHen = "2027-01-01T03:00:00Z";
        assertFalse(result.matches(request));
    }

    private static OrderResult valid(BookingRequest request) {
        OrderResult result = new OrderResult();
        result.maDon = "D123";
        result.maYeuCau = request.maYeuCau;
        result.maDichVu = request.maDichVu;
        result.maKhuVuc = request.maKhuVuc;
        result.diaChiChiTiet = request.diaChiChiTiet;
        result.moTa = request.moTa;
        result.hinhThucDat = request.hinhThucDat;
        result.tenDichVu = "Sửa điện";
        result.trangThai = "CHO_NHAN";
        return result;
    }
}

