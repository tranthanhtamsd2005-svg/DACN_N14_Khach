package com.homemate.homemate_api.donhang;

import java.time.OffsetDateTime;

/** maYeuCau is a UUID generated once by the client and reused on retries. */
public record TaoDonRequest(
        String maYeuCau,
        String maDichVu,
        String maKhuVuc,
        String diaChiChiTiet,
        String moTa,
        String hinhThucDat,
        OffsetDateTime gioHen) { }
