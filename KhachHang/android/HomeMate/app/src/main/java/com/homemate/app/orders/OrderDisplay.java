package com.homemate.app.orders;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class OrderDisplay {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy", Locale.forLanguageTag("vi-VN"));

    private OrderDisplay() {
    }

    public static String status(String code) {
        if (code == null) return "Chưa rõ";
        switch (code) {
            case "CHO_NHAN":
                return "Chờ nhận";
            case "DA_NHAN":
                return "Đã nhận";
            case "DANG_LAM":
                return "Đang làm";
            case "HOAN_THANH":
                return "Hoàn thành";
            case "DA_HUY":
                return "Đã hủy";
            default:
                return "Chưa rõ";
        }
    }

    public static String date(String raw) {
        if (raw == null || raw.isBlank()) return "Chưa rõ";
        try {
            return DATE.format(Instant.parse(raw).atZone(ZoneId.systemDefault()));
        } catch (RuntimeException ex) {
            return "Chưa rõ";
        }
    }

    public static String price(BigDecimal value) {
        if (value == null) return "Chưa có";
        NumberFormat format = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        format.setMaximumFractionDigits(2);
        return format.format(value);
    }
}
