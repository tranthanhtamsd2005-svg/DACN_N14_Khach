package com.homemate.app;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.button.MaterialButton;

/**
 * Shared confirmation surface. Dismissal never invokes the destructive action.
 */
final class ConfirmationDialog {
    private ConfirmationDialog() {
    }

    static AlertDialog show(AppCompatActivity host, int title, int message, int positive,
                            int negative, boolean destructive, View content, Runnable action) {
        if (host.isFinishing() || host.isDestroyed()) return null;
        View decor = host.getWindow().getDecorView();
        Object shown = decor.getTag(R.id.dialog_confirm);
        if (shown instanceof AlertDialog && ((AlertDialog) shown).isShowing())
            return (AlertDialog) shown;
        View view = host.getLayoutInflater().inflate(R.layout.dialog_confirmation, null);
        ((TextView) view.findViewById(R.id.dialog_title)).setText(title);
        TextView body = view.findViewById(R.id.dialog_message);
        body.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
        if (message != 0) body.setText(message);
        if (content != null)
            ((FrameLayout) view.findViewById(R.id.dialog_content)).addView(content);
        android.widget.ImageView icon = view.findViewById(R.id.dialog_icon);
        icon.setImageResource(title == R.string.order_cancel_title ? R.drawable.ic_hm_cancel
                : destructive ? R.drawable.ic_hm_logout : R.drawable.ic_hm_orders);
        MaterialButton yes = view.findViewById(R.id.dialog_confirm);
        yes.setText(positive);
        yes.setBackgroundTintList(ColorStateList.valueOf(host.getColor(
                destructive ? R.color.hm_error : R.color.hm_primary)));
        TextView no = view.findViewById(R.id.dialog_stay);
        no.setText(negative);
        AlertDialog dialog = new AlertDialog.Builder(host).setView(view).create();
        DefaultLifecycleObserver observer = new DefaultLifecycleObserver() {
            @Override
            public void onDestroy(LifecycleOwner owner) {
                dialog.dismiss();
            }
        };
        host.getLifecycle().addObserver(observer);
        decor.setTag(R.id.dialog_confirm, dialog);
        dialog.setOnDismissListener(d -> {
            host.getLifecycle().removeObserver(observer);
            decor.setTag(R.id.dialog_confirm, null);
        });
        view.findViewById(R.id.dialog_close).setOnClickListener(v -> dialog.dismiss());
        no.setOnClickListener(v -> dialog.dismiss());
        yes.setOnClickListener(v -> {
            if (!yes.isEnabled() || !dialog.isShowing()) return;
            yes.setEnabled(false);
            dialog.dismiss();
            action.run();
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int available = host.getResources().getDisplayMetrics().widthPixels;
            int width = Math.min(available - (int) (40 * host.getResources().getDisplayMetrics().density),
                    (int) (420 * host.getResources().getDisplayMetrics().density));
            dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setDimAmount(.48f);
        }
        return dialog;
    }
}
