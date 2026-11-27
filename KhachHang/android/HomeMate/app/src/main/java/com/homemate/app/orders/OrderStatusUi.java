package com.homemate.app.orders;

import android.content.Context;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.homemate.app.R;

public final class OrderStatusUi {
    private OrderStatusUi() {
    }

    public static void apply(TextView badge, String status) {
        Context context = badge.getContext();
        int background;
        int foreground;
        switch (status == null ? "" : status) {
            case "CHO_NHAN":
                background = R.drawable.hm_badge_waiting;
                foreground = R.color.hm_warning;
                break;
            case "DA_NHAN":
                background = R.drawable.hm_badge_accepted;
                foreground = R.color.hm_primary;
                break;
            case "DANG_LAM":
                background = R.drawable.hm_badge_working;
                foreground = R.color.hm_primary_dark;
                break;
            case "HOAN_THANH":
                background = R.drawable.hm_badge_complete;
                foreground = R.color.hm_success;
                break;
            case "DA_HUY":
                background = R.drawable.hm_badge_cancelled;
                foreground = R.color.hm_error;
                break;
            default:
                background = R.drawable.hm_badge_neutral;
                foreground = R.color.hm_text_secondary;
        }
        badge.setBackgroundResource(background);
        badge.setTextColor(ContextCompat.getColor(context, foreground));
        badge.setText(OrderDisplay.status(status));
    }

    public static int description(String status) {
        if (status == null) return R.string.order_status_unknown;
        switch (status) {
            case "CHO_NHAN":
                return R.string.order_status_waiting_description;
            case "DA_NHAN":
                return R.string.order_status_accepted_description;
            case "DANG_LAM":
                return R.string.order_status_working_description;
            case "HOAN_THANH":
                return R.string.order_status_complete_description;
            case "DA_HUY":
                return R.string.order_status_cancelled_description;
            default:
                return R.string.order_status_unknown;
        }
    }
}
