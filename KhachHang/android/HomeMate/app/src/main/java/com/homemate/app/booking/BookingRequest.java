package com.homemate.app.booking;

import java.util.Objects;

/**
 * Immutable after confirmation: a retry must send the same UUID and content.
 */
public final class BookingRequest {
    public final String maYeuCau;
    public final String maDichVu;
    public final String maKhuVuc;
    public final String diaChiChiTiet;
    public final String moTa;
    public final String hinhThucDat;
    public final String gioHen;

    public BookingRequest(String requestId, String service, String region, String address,
                          String description, String bookingType, String appointment) {
        maYeuCau = Objects.requireNonNull(requestId);
        maDichVu = Objects.requireNonNull(service);
        maKhuVuc = Objects.requireNonNull(region);
        diaChiChiTiet = Objects.requireNonNull(address);
        moTa = Objects.requireNonNull(description);
        hinhThucDat = Objects.requireNonNull(bookingType);
        gioHen = appointment;
    }
}
