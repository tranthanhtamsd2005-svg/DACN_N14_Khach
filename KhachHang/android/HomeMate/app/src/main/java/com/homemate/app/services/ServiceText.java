package com.homemate.app.services;

import android.content.Context;

import com.homemate.app.R;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public final class ServiceText {
    private ServiceText() {
    }

    public static String priceRange(Context context, BigDecimal min, BigDecimal max) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        format.setMaximumFractionDigits(2);
        if (min.compareTo(max) == 0) {
            return context.getString(R.string.service_price_single, format.format(min));
        }
        return context.getString(R.string.service_price_range,
                format.format(min), format.format(max));
    }

    public static String duration(Context context, int hours) {
        if (hours == 0) return context.getString(R.string.service_duration_hours, 0);
        if (hours % 24 == 0) return context.getString(R.string.service_duration_days, hours / 24);
        return context.getString(R.string.service_duration_hours, hours);
    }

    public static int errorMessage(ServiceRepository.ErrorKind kind, boolean detail) {
        switch (kind) {
            case NETWORK:
                return R.string.state_network_error;
            case NOT_FOUND:
                return detail
                        ? R.string.service_unavailable : R.string.service_category_unavailable;
            case INVALID_REQUEST:
                return R.string.search_invalid_query;
            case SERVER:
                return R.string.state_server_error;
            case INVALID_RESPONSE:
                return R.string.service_invalid_response;
            default:
                return R.string.state_config_error;
        }
    }
}
