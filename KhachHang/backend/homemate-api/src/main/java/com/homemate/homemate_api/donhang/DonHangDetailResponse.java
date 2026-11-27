package com.homemate.homemate_api.donhang;

import java.util.List;

public record DonHangDetailResponse(DonHangResponse donHang, List<DonHangRepository.StatusChange> lichSuTrangThai) { }
